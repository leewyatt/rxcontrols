package io.github.leewyatt.rxcontrols.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.prefs.Preferences;

import javafx.beans.InvalidationListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Saves lists of strings in {@link Preferences}, such as the recent searches of an
 * {@code RXSearchField} or the paths of recently opened files.
 *
 * <p>The list {@code name} lives in the child node {@code name} of the given node:
 * entry 0 under the key {@code "0"}, entry 1 under {@code "1"}, and so on. One key
 * per entry keeps every entry within {@link Preferences#MAX_VALUE_LENGTH} and needs
 * no separator. Lists are saved and read back as they are; only entries a
 * preference cannot hold are left out.
 *
 * <pre>{@code
 * Preferences node = Preferences.userNodeForPackage(MyApp.class);
 * search.setHistory(RXPreferences.observableList(node, "search-history"));
 * }</pre>
 *
 * <p>Like any preference change, a saved list reaches the disk later. Call
 * {@code flush()} on the node to write it at once and learn whether writing failed.
 */
public final class RXPreferences {

    private RXPreferences() {
    }

    // ==================== Lists ====================

    /**
     * Reads the list saved as {@code name}: the values of the keys {@code "0"},
     * {@code "1"}, ... of the child node {@code name}, up to the first missing key.
     * Other keys of that node are ignored. No entry is written or removed, but the
     * child node may be created, empty, if it does not exist yet.
     *
     * @param node the node the application keeps its preferences in
     * @param name the name of the list, a relative node path
     * @return the saved entries in order, in a new modifiable list; empty when none
     *         are saved
     * @throws IllegalArgumentException if {@code name} is empty, starts with
     *         {@code '/'} or is not a valid node path
     * @throws IllegalStateException if the node has been removed
     */
    public static List<String> getList(Preferences node, String name) {
        return read(listNode(node, name));
    }

    /**
     * Saves {@code entries} as the list {@code name}, replacing the list saved
     * before. Entries a preference cannot hold are skipped and take no index:
     * {@code null}, longer than {@link Preferences#MAX_VALUE_LENGTH}, or containing a
     * character XML 1.0 cannot hold, that is a code point below U+0020 other than
     * tab, line feed and carriage return, U+FFFE, U+FFFF or an unpaired surrogate.
     * Linux keeps preferences in XML files and could not read such an entry back.
     * Saving the list that is already saved writes nothing.
     *
     * @param node    the node the application keeps its preferences in
     * @param name    the name of the list, a relative node path
     * @param entries the entries in order
     * @throws IllegalArgumentException if {@code name} is empty, starts with
     *         {@code '/'} or is not a valid node path
     * @throws IllegalStateException if the node has been removed
     */
    public static void putList(Preferences node, String name, List<String> entries) {
        Objects.requireNonNull(entries, "entries");
        write(listNode(node, name), entries);
    }

    /**
     * Returns a new observable list holding {@link #getList getList(node, name)}
     * that saves itself with {@link #putList putList} after every change, on the
     * thread that made the change. Creating it writes and removes no entry, but the
     * child node {@code name} may be created, empty, if it does not exist yet.
     * Create one list per name and share it: two lists for the same name overwrite
     * each other. Once the node has been removed, changes are no longer saved.
     *
     * @param node the node the application keeps its preferences in
     * @param name the name of the list, a relative node path
     * @return the list
     * @throws IllegalArgumentException if {@code name} is empty, starts with
     *         {@code '/'} or is not a valid node path
     * @throws IllegalStateException if the node has been removed
     */
    public static ObservableList<String> observableList(Preferences node, String name) {
        Preferences list = listNode(node, name);
        ObservableList<String> entries = FXCollections.observableArrayList(read(list));
        entries.addListener((InvalidationListener) observable -> write(list, entries));
        return entries;
    }

    // ==================== Storage ====================

    private static Preferences listNode(Preferences node, String name) {
        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(name, "name");
        // An empty name would put the entry keys among the application's own keys; a leading '/' would resolve
        // from the root and leave the given node.
        if (name.isEmpty() || name.startsWith("/")) {
            throw new IllegalArgumentException("The list name must be a relative node path: \"" + name + "\"");
        }
        return node.node(name);
    }

    private static List<String> read(Preferences list) {
        List<String> entries = new ArrayList<>();
        for (int index = 0; ; index++) {
            String entry = list.get(Integer.toString(index), null);
            if (entry == null) {
                return entries;
            }
            entries.add(entry);
        }
    }

    // Puts come before removals, and removal starts right after the new list. Preferences may reach the disk
    // between any two calls: a list read back from such a moment is the start of the new list followed by the rest
    // of the old one, and exactly the new list once the first stale key is gone. Stale keys beyond that gap are never
    // read; they are overwritten or removed once the list grows back over them.
    private static void write(Preferences list, List<String> entries) {
        int count = 0;
        for (String entry : entries) {
            if (!storable(entry)) {
                continue;
            }
            String key = Integer.toString(count);
            if (!entry.equals(list.get(key, null))) {
                list.put(key, entry);
            }
            count++;
        }
        for (int index = count; list.get(Integer.toString(index), null) != null; index++) {
            list.remove(Integer.toString(index));
        }
    }

    // The file-based store of Linux keeps each node as an XML 1.0 file. It writes characters XML cannot hold, then
    // fails to read the file back and starts the node over empty, losing every entry; so such entries are skipped
    // on every platform.
    private static boolean storable(String entry) {
        return entry != null
                && entry.length() <= Preferences.MAX_VALUE_LENGTH
                && entry.codePoints().allMatch(RXPreferences::isXmlCharacter);
    }

    // The Char production of XML 1.0. codePoints() gives an unpaired surrogate as its own value, which lies outside
    // these ranges.
    private static boolean isXmlCharacter(int codePoint) {
        return codePoint == '\t' || codePoint == '\n' || codePoint == '\r'
                || codePoint >= 0x20 && codePoint <= 0xD7FF
                || codePoint >= 0xE000 && codePoint <= 0xFFFD
                || codePoint >= 0x10000;
    }
}
