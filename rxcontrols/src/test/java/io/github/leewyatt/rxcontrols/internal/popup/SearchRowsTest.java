package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.StatusRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.SuggestionRow;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import org.junit.jupiter.api.Test;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the pure row and history rules of the search field: the comparison key, the
 * rows for each combination of input, recent searches and suggestions (recent
 * searches first, suggestions never cut off), and how a submitted query is recorded.
 */
public class SearchRowsTest {

    private static final Function<String, Predicate<String>> DEFAULT_FILTER = SearchRows::containsMatcher;
    private static final int LIMIT = 3;

    private record Book(String title, String isbn) {
    }

    // ==================== Key ====================

    @Test
    public void keyStripsFoldsWidthAndLowerCases() {
        assertEquals("java", SearchRows.key("  Java \t"));
        assertEquals("java", SearchRows.key("ＪＡＶＡ"));
        assertEquals("javafx 验证", SearchRows.key("JavaFX 验证"));
        assertEquals("i", SearchRows.key("I"), "Locale.ROOT: no dotless i");
        assertEquals("", SearchRows.key(null));
        assertEquals("", SearchRows.key("   "));
        assertEquals("java", SearchRows.key("java\u00A0"), "a pasted no-break space");
    }

    @Test
    public void asciiFastPathMatchesTheFullPath() {
        List<String> texts = List.of("Java", " JavaFX Works ", "C++ & C#", "a-b_c.d/e", "MIXED case 123",
                "~!@#$%^&*()");
        for (String text : texts) {
            String full = Normalizer.normalize(text, Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
            assertEquals(full, SearchRows.key(text), text);
        }
    }

    // ==================== History matching ====================

    @Test
    public void defaultMatcherIsSubstringIgnoringCaseAndWidth() {
        assertTrue(SearchRows.containsMatcher("验证").test("javafx验证框架"), "keyword in the middle");
        assertTrue(SearchRows.containsMatcher("WORKS").test("javafx works"));
        assertTrue(SearchRows.containsMatcher("ｆｘ").test("JavaFX"));
        assertFalse(SearchRows.containsMatcher("kotlin").test("javafx works"));
        assertFalse(SearchRows.containsMatcher("java").test(null));
    }

    @Test
    public void filterFactoryReceivesTheStrippedQuery() {
        AtomicReference<String> received = new AtomicReference<>();
        Function<String, Predicate<String>> factory = query -> {
            received.set(query);
            return entry -> true;
        };
        SearchRows.rows("  java  ", List.of("a"), factory, List.of(), LIMIT, true, String::valueOf);
        assertEquals("java", received.get());
    }

    @Test
    public void filterFactoryIsNotAskedForABlankText() {
        AtomicInteger calls = new AtomicInteger();
        Function<String, Predicate<String>> factory = query -> {
            calls.incrementAndGet();
            return entry -> false;
        };
        List<Row<String>> rows = SearchRows.rows("   ", List.of("a", "b"), factory, List.of(), LIMIT, true,
                String::valueOf);
        assertEquals(0, calls.get());
        assertEquals(2, rows.size(), "a blank text shows every recent search");
    }

    @Test
    public void nullFilterOrNullMatcherUsesTheDefault() {
        List<String> history = List.of("javafx works", "kotlin");
        assertEquals(List.of("javafx works"), historyTexts(SearchRows.rows("FX", history, null, List.of(),
                LIMIT, true, String::valueOf)));
        assertEquals(List.of("javafx works"), historyTexts(SearchRows.rows("FX", history, query -> null,
                List.of(), LIMIT, true, String::valueOf)));
    }

    // ==================== Rows: empty input ====================

    @Test
    public void emptyInputWithoutHistoryHasNoRows() {
        assertTrue(stringRows("", List.of(), List.of(), true).isEmpty(), "1a");
    }

    @Test
    public void emptyInputShowsEveryRecentSearchAndNoSuggestions() {
        List<Row<String>> two = stringRows("", List.of("javafx works", "java icons"), words(20), true);
        assertEquals(List.of("javafx works", "java icons"), historyTexts(two), "1b");
        assertEquals(0, suggestionCount(two), "1b: no suggestions for an empty text");

        List<String> twenty = numbered("history", 20);
        List<Row<String>> all = stringRows("", twenty, words(20), true);
        assertEquals(twenty, historyTexts(all), "1c: every stored recent search, most recent first");
        assertEquals(0, suggestionCount(all));

        assertEquals(twenty, historyTexts(stringRows("   ", twenty, words(20), true)), "1d: blank is empty");
    }

    // ==================== Rows: with input ====================

    @Test
    public void matchingHistoryIsLimitedWhileThereIsASource() {
        List<Row<String>> rows = stringRows("java", javaHistory(12), words(20), true);
        assertEquals(javaHistory(12).subList(0, 3), historyTexts(rows), "2: the three most recent matches");
        assertEquals(20, suggestionCount(rows));
        assertEquals(23, rows.size());
        assertInstanceOf(HistoryRow.class, rows.get(2));
        assertInstanceOf(SuggestionRow.class, rows.get(3), "suggestions follow the recent searches");
    }

    @Test
    public void historyDoesNotBorrowRoomFromSuggestions() {
        List<Row<String>> one = stringRows("java", javaHistory(1), words(20), true);
        assertEquals(1, historyTexts(one).size(), "3a");
        assertEquals(20, suggestionCount(one));

        List<Row<String>> few = stringRows("java", javaHistory(12), words(1), true);
        assertEquals(3, historyTexts(few).size(), "3b: still three, not more for fewer suggestions");
        assertEquals(1, suggestionCount(few));
    }

    @Test
    public void withoutASourceEveryMatchingRecentSearchShows() {
        List<Row<String>> rows = stringRows("java", javaHistory(12), List.of(), false);
        assertEquals(javaHistory(12), historyTexts(rows), "4a");
        assertEquals(0, suggestionCount(rows));
    }

    @Test
    public void anEmptyAnswerKeepsTheHistoryRows() {
        List<Row<String>> rows = stringRows("java", javaHistory(12), List.of(), true);
        assertEquals(3, rows.size(), "4a': the source answered nothing");
    }

    @Test
    public void suggestionsAloneAndNothingAtAll() {
        List<Row<String>> suggestions = stringRows("java", List.of("kotlin"), words(20), true);
        assertEquals(0, historyTexts(suggestions).size(), "4b");
        assertEquals(20, suggestionCount(suggestions));
        assertTrue(stringRows("java", List.of("kotlin"), List.of(), true).isEmpty(), "4c");
    }

    @Test
    public void rowsWhileLoadingAndAfterTheAnswer() {
        assertEquals(3, stringRows("java", javaHistory(12), List.of(), true).size(),
                "5a: the first query shows the recent searches at once");
        assertEquals(3 + 20, stringRows("java", javaHistory(12), words(20), true).size(),
                "5a / 5b: the previous or new suggestions follow");
    }

    @Test
    public void aStatusRowGoesAfterTheRecentSearches() {
        List<Row<String>> rows = SearchRows.withStatus(stringRows("java", javaHistory(12), List.of(), true),
                "failed");
        assertEquals(4, rows.size(), "5c");
        assertEquals(new StatusRow<String>("failed"), rows.get(3));
        List<Row<String>> mixed = SearchRows.withStatus(stringRows("java", javaHistory(1), words(2), true), "x");
        assertInstanceOf(HistoryRow.class, mixed.get(0));
        assertInstanceOf(StatusRow.class, mixed.get(1));
        assertInstanceOf(SuggestionRow.class, mixed.get(2));
        assertInstanceOf(StatusRow.class, SearchRows.withStatus(List.<Row<String>>of(), "x").get(0));
    }

    // ==================== Rows: duplicates ====================

    @Test
    public void aWordSuggestionThatRepeatsAShownRecentSearchIsLeftOut() {
        List<String> answer = new ArrayList<>(words(19));
        answer.add(5, "java");
        List<Row<String>> rows = stringRows("java", List.of("Java"), answer, true);
        assertEquals(List.of("Java"), historyTexts(rows), "6a");
        assertEquals(19, suggestionCount(rows));
        assertFalse(suggestionItems(rows).contains("java"));
    }

    @Test
    public void booksNeverRepeatARecentSearch() {
        List<Book> books = books(18);
        books.add(3, new Book("Java", "978-0-01"));
        books.add(7, new Book("Java", "978-0-02"));
        List<Row<Book>> rows = SearchRows.rows("java", List.of("Java"), DEFAULT_FILTER, books, LIMIT, true,
                Book::title);
        assertEquals(1, historyTexts(rows).size(), "6b");
        assertEquals(20, suggestionCount(rows), "both books titled Java stay");
    }

    @Test
    public void inAMixedSearchOnlyTheWordIsLeftOut() {
        List<Object> answer = new ArrayList<>();
        answer.add("Java");
        answer.addAll(books(18));
        answer.add(new Book("Java", "A"));
        answer.add(new Book("Java", "B"));
        Function<Object, String> text = item -> item instanceof Book book ? book.title() : item.toString();
        List<Row<Object>> rows = SearchRows.rows("java", List.of("Java"), DEFAULT_FILTER, answer, LIMIT, true,
                text);
        assertEquals(1, historyTexts(rows).size(), "6c");
        assertEquals(20, suggestionCount(rows), "the word goes, every book stays");
        assertFalse(suggestionItems(rows).contains("Java"));
    }

    @Test
    public void onlyRecentSearchesThatAreShownRemoveWords() {
        // "java" matches, but only one row is allowed: the second recent search is not
        // shown, so a word equal to it stays.
        List<Row<String>> rows = SearchRows.rows("java", List.of("java 17", "java 8"), DEFAULT_FILTER,
                List.of("java 8", "java 17"), 1, true, String::valueOf);
        assertEquals(List.of("java 17"), historyTexts(rows));
        assertEquals(List.of("java 8"), suggestionItems(rows));
    }

    @Test
    public void duplicateSuggestionsAreKept() {
        List<Row<String>> rows = stringRows("java", List.of(), List.of("java", "java", "java"), true);
        assertEquals(3, suggestionCount(rows), "the application's answer is shown as given");
    }

    // ==================== Rows: large answers and null entries ====================

    @Test
    public void tenThousandSuggestionsAreNotCutOff() {
        List<String> answer = numbered("java book", 10_000);
        List<Row<String>> rows = stringRows("java", javaHistory(2), answer, true);
        assertEquals(10_002, rows.size(), "7");
        assertEquals(answer, suggestionItems(rows), "order kept");
        SuggestionRow<?> last = (SuggestionRow<?>) rows.get(rows.size() - 1);
        assertEquals(9_999, last.index(), "a suggestion row knows its index among the suggestions");
    }

    @Test
    public void nullAndBlankEntriesAreSkipped() {
        List<String> history = Arrays.asList("java 17", null, "  ", "java 8");
        assertEquals(List.of("java 17", "java 8"), historyTexts(stringRows("", history, List.of(), true)));
        assertEquals(List.of("java 17", "java 8"), historyTexts(stringRows("java", history, List.of(), false)));
        List<String> answer = Arrays.asList("javafx", null, "javadoc");
        List<Row<String>> rows = stringRows("java", List.of(), answer, true);
        assertEquals(List.of("javafx", "javadoc"), suggestionItems(rows));
        assertEquals(2, ((SuggestionRow<?>) rows.get(1)).index(), "the index skips nothing");
    }

    @Test
    public void nullListsMeanNoRows() {
        assertTrue(SearchRows.<String>rows("", null, DEFAULT_FILTER, null, LIMIT, true, String::valueOf).isEmpty());
        assertTrue(SearchRows.<String>rows("java", null, DEFAULT_FILTER, null, LIMIT, true, String::valueOf).isEmpty());
    }

    @Test
    public void aNegativeLimitCountsAsZero() {
        List<Row<String>> rows = SearchRows.rows("java", javaHistory(5), DEFAULT_FILTER, words(2), -1, true,
                String::valueOf);
        assertEquals(0, historyTexts(rows).size());
        assertEquals(2, suggestionCount(rows));
    }

    // ==================== Same row ====================

    @Test
    public void aSuggestionIsTheSameRowWhereverTheAnswerPutsIt() {
        Book book = new Book("Java", "978-0-01");
        assertTrue(SearchRows.sameRow(new SuggestionRow<>(book, 0),
                new SuggestionRow<>(new Book("Java", "978-0-01"), 7)), "an equal book at another index");
        assertFalse(SearchRows.sameRow(new SuggestionRow<>(book, 0),
                new SuggestionRow<>(new Book("Java", "978-0-02"), 0)), "another edition is another row");
        assertTrue(SearchRows.sameRow(new HistoryRow<Book>("java"), new HistoryRow<Book>("java")));
        assertFalse(SearchRows.sameRow(new HistoryRow<Book>("java"), new HistoryRow<Book>("Java")),
                "a recent search follows its exact text");
        assertFalse(SearchRows.sameRow(new HistoryRow<String>("java"), new SuggestionRow<>("java", 0)));
        assertFalse(SearchRows.sameRow(new StatusRow<String>("x"), new StatusRow<String>("x")));
        assertFalse(SearchRows.sameRow(null, new HistoryRow<String>("java")));
    }

    // ==================== Recording ====================

    @Test
    public void recordPutsTheQueryFirst() {
        assertEquals(List.of("java", "kotlin", "scala"), SearchRows.record(List.of("kotlin", "scala"), "java", 30));
        assertEquals(List.of("scala", "kotlin"), SearchRows.record(List.of("kotlin", "scala"), "scala", 30),
                "a repeated query moves to the front");
    }

    @Test
    public void recordMergesEqualKeysKeepingTheNewSpelling() {
        assertEquals(List.of("Java", "kotlin"), SearchRows.record(List.of("kotlin", "java"), " Java ", 30));
        assertEquals(List.of("ＪＡＶＡ", "kotlin"),
                SearchRows.record(List.of("java", "kotlin"), "ＪＡＶＡ", 30));
    }

    @Test
    public void recordTrimsFromTheEnd() {
        assertEquals(List.of("d", "a", "b"), SearchRows.record(List.of("a", "b", "c"), "d", 3));
        assertEquals(List.of("e", "a"), SearchRows.record(List.of("a", "b", "c", "d"), "e", 2),
                "a lowered capacity trims at the next record");
    }

    @Test
    public void recordChangesNothingForCapacityZeroABlankQueryOrTheSameFront() {
        assertNull(SearchRows.record(List.of("a"), "b", 0));
        assertNull(SearchRows.record(List.of("a"), "b", -5), "negative counts as 0");
        assertNull(SearchRows.record(List.of("a"), "   ", 30));
        assertNull(SearchRows.record(List.of("a"), null, 30));
        assertNull(SearchRows.record(List.of("java", "a"), " java ", 30), "already first in that spelling");
    }

    @Test
    public void recordKeepsNullAndBlankEntriesInPlace() {
        List<String> current = Arrays.asList("a", null, " ", "b");
        assertEquals(Arrays.asList("java", "a", null, " ", "b"), SearchRows.record(current, "java", 30));
        assertEquals(Arrays.asList("java", "a", null), SearchRows.record(current, "java", 3),
                "they count toward the capacity");
    }

    @Test
    public void recordingIsOneListChange() {
        ObservableList<String> history = FXCollections.observableArrayList("kotlin", "java", "scala", "go");
        AtomicInteger changes = new AtomicInteger();
        history.addListener((ListChangeListener<String>) change -> changes.incrementAndGet());
        history.setAll(SearchRows.record(history, "Java", 3));
        assertEquals(1, changes.get());
        assertEquals(List.of("Java", "kotlin", "scala"), history);
    }

    // ==================== Helpers ====================

    private static List<Row<String>> stringRows(String text, List<String> history, List<String> answer,
            boolean hasSource) {
        return SearchRows.rows(text, history, DEFAULT_FILTER, answer, LIMIT, hasSource, String::valueOf);
    }

    private static <T> List<String> historyTexts(List<Row<T>> rows) {
        return rows.stream().filter(row -> row instanceof HistoryRow)
                .map(row -> ((HistoryRow<T>) row).text()).collect(Collectors.toList());
    }

    private static <T> List<T> suggestionItems(List<Row<T>> rows) {
        return rows.stream().filter(row -> row instanceof SuggestionRow)
                .map(row -> ((SuggestionRow<T>) row).item()).collect(Collectors.toList());
    }

    private static <T> long suggestionCount(List<Row<T>> rows) {
        return rows.stream().filter(row -> row instanceof SuggestionRow).count();
    }

    private static List<String> javaHistory(int count) {
        return numbered("java history", count);
    }

    private static List<String> words(int count) {
        return numbered("java word", count);
    }

    private static List<String> numbered(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> prefix + " " + i).collect(Collectors.toList());
    }

    private static List<Book> books(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Book("Java book " + i, "978-" + i))
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
