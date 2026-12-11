package io.github.leewyatt.rxcontrols.samples.support;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests for {@link SearchHistoryStore} against an in-memory {@link Preferences} node, so the user's real preferences
 * are never read or written.
 */
public class SearchHistoryStoreTest {

    /** What is saved loads back in the same order. */
    @Test
    public void savedSearchesLoadBackInOrder() {
        Preferences node = new MemoryPreferences();
        List<String> searches = List.of("javafx css", "Java records", "virtual threads");

        SearchHistoryStore.save(node, searches);

        assertEquals(searches, SearchHistoryStore.load(node));
        assertEquals("javafx css", node.get("q0", null));
    }

    /** Saving a shorter list removes the keys of the old entries and leaves other keys alone. */
    @Test
    public void savingReplacesTheOldEntries() throws BackingStoreException {
        Preferences node = new MemoryPreferences();
        node.put("query", "not an entry");
        SearchHistoryStore.save(node, List.of("a", "b", "c"));

        SearchHistoryStore.save(node, List.of("d"));

        assertEquals(List.of("d"), SearchHistoryStore.load(node));
        String[] keys = node.keys();
        Arrays.sort(keys);
        assertArrayEquals(new String[] {"q0", "query"}, keys);
    }

    /**
     * Entries a preference cannot hold are skipped and the rest keep consecutive keys: a value one character over
     * the limit, one with U+0000, and {@code null}. A value exactly at the limit is kept.
     */
    @Test
    public void entriesAPreferenceCannotHoldAreSkipped() {
        Preferences node = new MemoryPreferences();
        String longest = "x".repeat(Preferences.MAX_VALUE_LENGTH);
        String tooLong = "y".repeat(Preferences.MAX_VALUE_LENGTH + 1);

        SearchHistoryStore.save(node, Arrays.asList("first", tooLong, "nul\u0000inside", null, longest, "last"));

        assertEquals(List.of("first", longest, "last"), SearchHistoryStore.load(node));
    }

    /** Loading stops at the first missing key. */
    @Test
    public void loadingStopsAtTheFirstMissingKey() {
        Preferences node = new MemoryPreferences();
        node.put("q0", "zero");
        node.put("q1", "one");
        node.put("q3", "three");

        assertEquals(List.of("zero", "one"), SearchHistoryStore.load(node));
    }

    /** A node that cannot be read or written neither throws nor loses what the caller holds. */
    @Test
    public void aFailingNodeDoesNotThrow() throws BackingStoreException {
        Preferences removed = new MemoryPreferences().node("history");
        removed.removeNode();
        assertDoesNotThrow(() -> SearchHistoryStore.save(removed, List.of("java")));
        assertEquals(List.of(), SearchHistoryStore.load(removed));

        MemoryPreferences unreadable = new MemoryPreferences();
        unreadable.put("q0", "kept");
        unreadable.failKeys = true;
        assertDoesNotThrow(() -> SearchHistoryStore.save(unreadable, List.of("java")));
        assertEquals("kept", unreadable.get("q0", null));
        assertNull(unreadable.get("q1", null));
    }

    /** A preferences node held in memory; {@code failKeys} makes listing the keys fail as a broken store would. */
    private static final class MemoryPreferences extends AbstractPreferences {

        private final Map<String, String> values = new HashMap<>();
        private final Map<String, MemoryPreferences> children = new HashMap<>();
        private boolean failKeys;

        MemoryPreferences() {
            this(null, "");
        }

        private MemoryPreferences(MemoryPreferences parent, String name) {
            super(parent, name);
        }

        @Override
        protected void putSpi(String key, String value) {
            values.put(key, value);
        }

        @Override
        protected String getSpi(String key) {
            return values.get(key);
        }

        @Override
        protected void removeSpi(String key) {
            values.remove(key);
        }

        @Override
        protected void removeNodeSpi() {
            values.clear();
        }

        @Override
        protected String[] keysSpi() throws BackingStoreException {
            if (failKeys) {
                throw new BackingStoreException("store unavailable");
            }
            return values.keySet().toArray(new String[0]);
        }

        @Override
        protected String[] childrenNamesSpi() {
            return children.keySet().toArray(new String[0]);
        }

        @Override
        protected AbstractPreferences childSpi(String name) {
            return children.computeIfAbsent(name, child -> new MemoryPreferences(this, child));
        }

        @Override
        protected void syncSpi() {
        }

        @Override
        protected void flushSpi() {
        }
    }
}
