package io.github.leewyatt.rxcontrols.utils;

import io.github.leewyatt.rxcontrols.utils.MemoryPreferences.Stopped;
import javafx.collections.ObservableList;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link RXPreferences} against an in-memory preferences tree: lists read
 * back as saved, what is skipped, that opening and unchanged saves write nothing, a
 * save stopped part way, and invalid names and removed nodes.
 */
public class RXPreferencesTest {

    // ==================== Round trip ====================

    @Test
    public void listsReadBackAsSavedWhenTheyGrowShrinkAndEmpty() throws BackingStoreException {
        MemoryPreferences root = new MemoryPreferences();

        RXPreferences.putList(root, "history", List.of("a", "b", "c"));
        assertEquals(List.of("a", "b", "c"), RXPreferences.getList(root, "history"));

        RXPreferences.putList(root, "history", List.of("v", "w", "x", "y", "z"));
        assertEquals(List.of("v", "w", "x", "y", "z"), RXPreferences.getList(root, "history"));

        RXPreferences.putList(root, "history", List.of("q"));
        assertEquals(List.of("q"), RXPreferences.getList(root, "history"));
        assertEquals(List.of("0"), sortedKeys(root.node("history")), "the longer list's keys are removed");

        RXPreferences.putList(root, "history", List.of());
        assertEquals(List.of(), RXPreferences.getList(root, "history"));
        assertEquals(List.of(), sortedKeys(root.node("history")));
    }

    @Test
    public void aNameNeverSavedReadsAsANewEmptyListAndWritesNothing() {
        MemoryPreferences root = new MemoryPreferences();

        List<String> entries = RXPreferences.getList(root, "never");

        assertEquals(List.of(), entries);
        assertDoesNotThrow(() -> entries.add("modifiable"));
        assertEquals(0, root.puts());
        assertEquals(0, root.removes());
    }

    @Test
    public void entriesAPreferenceCannotHoldAreSkippedAndTakeNoIndex() {
        MemoryPreferences root = new MemoryPreferences();
        String longest = "x".repeat(Preferences.MAX_VALUE_LENGTH);
        String tooLong = "y".repeat(Preferences.MAX_VALUE_LENGTH + 1);
        String emoji = "emoji 😀 中文";

        RXPreferences.putList(root, "history", Arrays.asList("rec␞sep", null, "line\nbreak", "k=v\\back",
                tooLong, "", emoji, "nul\u0000char", "   ", "MixedCase Key", longest));

        assertEquals(List.of("rec␞sep", "line\nbreak", "k=v\\back", "", emoji, "   ", "MixedCase Key", longest),
                RXPreferences.getList(root, "history"));
    }

    @Test
    public void entriesWithCharactersXmlCannotHoldAreSkippedAndTheRestKept() {
        MemoryPreferences root = new MemoryPreferences();
        List<String> kept = List.of("previous", "tab\there", "cr\rhere", "del\u007Fhere", "nel\u0085here", "next");

        RXPreferences.putList(root, "history", List.of("previous", "form\ffeed", "tab\there", "\u001B[31mred",
                "cr\rhere", "start\u0001", "del\u007Fhere", "nel\u0085here", "non￾char", "non￿char",
                "lone\uD800surrogate", "next"));

        assertEquals(kept, RXPreferences.getList(root, "history"));
    }

    @Test
    public void onlyKeysFromZeroUpToTheFirstGapAreRead() {
        MemoryPreferences root = new MemoryPreferences();
        Preferences list = root.node("history");
        list.put("0", "a");
        list.put("1", "b");
        list.put("3", "d");
        list.put("other", "x");

        assertEquals(List.of("a", "b"), RXPreferences.getList(root, "history"));
    }

    // ==================== Writes ====================

    @Test
    public void openingASavedListWritesNothing() {
        MemoryPreferences root = new MemoryPreferences();
        List<String> saved = IntStream.range(0, 35).mapToObj(i -> "search " + i).collect(Collectors.toList());
        RXPreferences.putList(root, "history", saved);
        root.resetCounts();

        ObservableList<String> list = RXPreferences.observableList(root, "history");

        assertEquals(saved, list, "every saved entry is read; there is no capacity here");
        assertEquals(0, root.puts());
        assertEquals(0, root.removes());
    }

    @Test
    public void settingTheSameContentWritesNothing() {
        MemoryPreferences root = new MemoryPreferences();
        RXPreferences.putList(root, "history", List.of("a", "b", "c"));
        ObservableList<String> list = RXPreferences.observableList(root, "history");
        root.resetCounts();

        list.setAll("a", "b", "c");
        RXPreferences.putList(root, "history", List.of("a", "b", "c"));

        assertEquals(0, root.puts());
        assertEquals(0, root.removes());
    }

    @Test
    public void everyChangeOfTheObservableListIsSaved() {
        MemoryPreferences root = new MemoryPreferences();
        RXPreferences.putList(root, "history", List.of("a", "b", "c"));
        ObservableList<String> list = RXPreferences.observableList(root, "history");
        root.resetCounts();

        list.setAll("d", "a", "b", "c");
        assertEquals(List.of("d", "a", "b", "c"), RXPreferences.getList(root, "history"));
        assertEquals(4, root.puts(), "one save for the one change");
        assertEquals(0, root.removes());

        list.remove("a");
        assertEquals(List.of("d", "b", "c"), RXPreferences.getList(root, "history"));

        list.clear();
        assertEquals(List.of(), RXPreferences.getList(root, "history"));
    }

    @Test
    public void aSaveStoppedPartWayLeavesAConsecutiveListAndTheNextSaveIsExact() throws BackingStoreException {
        List<List<String>> readAfterWrites = List.of(
                List.of("x", "b", "c", "d", "e"),
                List.of("x", "y", "c", "d", "e"),
                List.of("x", "y"),
                List.of("x", "y"),
                List.of("x", "y"));
        for (int writes = 1; writes <= readAfterWrites.size(); writes++) {
            MemoryPreferences root = new MemoryPreferences();
            RXPreferences.putList(root, "history", List.of("a", "b", "c", "d", "e"));

            // Saving [x, y] over [a, b, c, d, e] takes two puts and three removes.
            root.stopAfter(writes);
            if (writes < readAfterWrites.size()) {
                assertThrows(Stopped.class, () -> RXPreferences.putList(root, "history", List.of("x", "y")));
            } else {
                RXPreferences.putList(root, "history", List.of("x", "y"));
            }
            assertEquals(readAfterWrites.get(writes - 1), RXPreferences.getList(root, "history"),
                    "read after " + writes + " writes");

            root.stopAfter(-1);
            RXPreferences.putList(root, "history", List.of("p", "q", "x", "y"));
            assertEquals(List.of("p", "q", "x", "y"), RXPreferences.getList(root, "history"));
            assertEquals(List.of("0", "1", "2", "3"), sortedKeys(root.node("history")),
                    "keys left beyond the gap are gone once the list grows over them");
        }
    }

    // ==================== Invalid input ====================

    @Test
    public void namesMustBeNonEmptyRelativePaths() {
        MemoryPreferences root = new MemoryPreferences();
        for (String name : List.of("", "/history")) {
            assertThrows(IllegalArgumentException.class, () -> RXPreferences.getList(root, name));
            assertThrows(IllegalArgumentException.class, () -> RXPreferences.putList(root, name, List.of("a")));
            assertThrows(IllegalArgumentException.class, () -> RXPreferences.observableList(root, name));
        }
        assertEquals(List.of("a"), putAndGet(root, "search/books"), "a relative path with several parts is fine");

        assertThrows(NullPointerException.class, () -> RXPreferences.getList(null, "history"));
        assertThrows(NullPointerException.class, () -> RXPreferences.getList(root, null));
        assertThrows(NullPointerException.class, () -> RXPreferences.putList(root, "history", null));
    }

    @Test
    public void aRemovedNodeThrowsAndAListOnItStopsSaving() throws BackingStoreException {
        MemoryPreferences root = new MemoryPreferences();
        Preferences app = root.node("app");
        ObservableList<String> list = RXPreferences.observableList(app, "history");
        app.removeNode();

        assertThrows(IllegalStateException.class, () -> RXPreferences.getList(app, "history"));
        assertThrows(IllegalStateException.class, () -> RXPreferences.putList(app, "history", List.of("a")));

        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler handler = thread.getUncaughtExceptionHandler();
        List<Throwable> uncaught = new ArrayList<>();
        thread.setUncaughtExceptionHandler((t, e) -> uncaught.add(e));
        try {
            list.add("java");
        } finally {
            thread.setUncaughtExceptionHandler(handler);
        }
        assertEquals(List.of("java"), list, "the change itself goes through");
        assertEquals(1, uncaught.size());
        assertInstanceOf(IllegalStateException.class, uncaught.get(0));
    }

    // ==================== Helpers ====================

    private static List<String> putAndGet(Preferences node, String name) {
        RXPreferences.putList(node, name, List.of("a"));
        return RXPreferences.getList(node, name);
    }

    private static List<String> sortedKeys(Preferences node) throws BackingStoreException {
        List<String> keys = new ArrayList<>(Arrays.asList(node.keys()));
        Collections.sort(keys);
        return keys;
    }
}
