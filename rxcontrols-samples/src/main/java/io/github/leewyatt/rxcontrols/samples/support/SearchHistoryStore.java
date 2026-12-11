package io.github.leewyatt.rxcontrols.samples.support;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Keeps the recent searches of an {@code RXSearchField} in a {@link Preferences} node, one key per entry:
 * {@code q0} holds the most recent search, {@code q1} the one before, and so on. One key per entry keeps every
 * value under the 8192-character limit of a preference value, however many searches are kept.
 *
 * <p>The demo loads the list once and saves it whenever it changes:
 * <pre>{@code
 * Preferences node = Preferences.userNodeForPackage(MyApp.class).node("search-history");
 * ObservableList<String> history = FXCollections.observableArrayList(SearchHistoryStore.load(node));
 * history.addListener((ListChangeListener<String>) change -> SearchHistoryStore.save(node, history));
 * search.setHistory(history);
 * }</pre>
 * A search field records a submission as one change of the list, so each search is saved once.
 */
public final class SearchHistoryStore {

    private static final String KEY_PREFIX = "q";

    private static final Logger LOGGER = Logger.getLogger(SearchHistoryStore.class.getName());

    private SearchHistoryStore() {
    }

    /**
     * Reads the saved searches, most recent first: {@code q0}, {@code q1} and so on up to the first missing key.
     * A node that cannot be read gives the entries read so far.
     *
     * @param node the node the searches are saved in
     * @return the saved searches, a new list
     */
    public static List<String> load(Preferences node) {
        List<String> entries = new ArrayList<>();
        try {
            for (int i = 0; ; i++) {
                String entry = node.get(KEY_PREFIX + i, null);
                if (entry == null) {
                    break;
                }
                entries.add(entry);
            }
        } catch (IllegalStateException removed) {
            LOGGER.warning(() -> "Could not read the recent searches: " + removed);
        }
        return entries;
    }

    /**
     * Replaces the saved searches with the given ones. The old entry keys are removed first, then each entry is put
     * under the next free key; {@code null} entries, entries longer than {@link Preferences#MAX_VALUE_LENGTH} and
     * entries that contain the character U+0000 are skipped, since a preference cannot hold them. A node that cannot
     * be written is logged and left as far as it got; the search field keeps its list either way.
     *
     * @param node    the node to save the searches in
     * @param entries the searches, most recent first
     */
    public static void save(Preferences node, List<String> entries) {
        try {
            for (String key : node.keys()) {
                if (isEntryKey(key)) {
                    node.remove(key);
                }
            }
            int index = 0;
            for (String entry : entries) {
                if (entry == null || entry.length() > Preferences.MAX_VALUE_LENGTH || entry.indexOf('\u0000') >= 0) {
                    continue;
                }
                node.put(KEY_PREFIX + index, entry);
                index++;
            }
        } catch (BackingStoreException | IllegalArgumentException | IllegalStateException failure) {
            LOGGER.warning(() -> "Could not save the recent searches: " + failure);
        }
    }

    private static boolean isEntryKey(String key) {
        if (!key.startsWith(KEY_PREFIX) || key.length() == KEY_PREFIX.length()) {
            return false;
        }
        for (int i = KEY_PREFIX.length(); i < key.length(); i++) {
            if (key.charAt(i) < '0' || key.charAt(i) > '9') {
                return false;
            }
        }
        return true;
    }
}
