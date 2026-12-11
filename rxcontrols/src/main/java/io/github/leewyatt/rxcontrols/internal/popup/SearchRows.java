package io.github.leewyatt.rxcontrols.internal.popup;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Row and history rules of the search field: the rows of the popup (recent
 * searches first, then the suggestions), the comparison key of a query, and how a
 * submitted query is recorded. Pure functions over immutable values; no JavaFX
 * thread needed.
 */
public final class SearchRows {

    private SearchRows() {
    }

    // ==================== Row types ====================

    /**
     * One row of the popup's list.
     *
     * @param <T> the suggestion type
     */
    public sealed interface Row<T> permits HistoryRow, SuggestionRow, StatusRow {
    }

    /**
     * A recent search.
     *
     * @param text the stored query
     * @param <T>  the suggestion type
     */
    public record HistoryRow<T>(String text) implements Row<T> {
    }

    /**
     * A suggestion and its index in the suggestion list it came from. Record
     * equality includes the index; {@link #sameRow(Row, Row)} compares only the
     * suggestion.
     *
     * @param item  the suggestion
     * @param index its index among the suggestions
     * @param <T>   the suggestion type
     */
    public record SuggestionRow<T>(T item, int index) implements Row<T> {
    }

    /**
     * A message row that cannot be highlighted or chosen, such as a failed request.
     *
     * @param message the message
     * @param <T>     the suggestion type
     */
    public record StatusRow<T>(String message) implements Row<T> {
    }

    // ==================== Comparison key ====================

    /**
     * Returns the comparison key of a text: folded with NFKC (full-width letters
     * become half-width), stripped of leading and trailing white space and
     * lower-cased with {@link Locale#ROOT}. Used only to compare; stored text keeps
     * its own form.
     *
     * @param text the text, or {@code null}
     * @return the key; {@code ""} for {@code null}
     */
    public static String key(String text) {
        if (text == null) {
            return "";
        }
        if (isAscii(text)) {
            // NFKC leaves ASCII unchanged, and it is the common case for every keystroke.
            return text.strip().toLowerCase(Locale.ROOT);
        }
        // Folded before stripping: NFKC turns a no-break space, which strip() keeps,
        // into a plain space.
        return Normalizer.normalize(text, Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
    }

    private static boolean isAscii(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) >= 0x80) {
                return false;
            }
        }
        return true;
    }

    // ==================== History matching ====================

    /**
     * Returns the default history matcher for a query: an entry matches when its
     * key contains the query's key. {@code null} entries never match.
     *
     * @param query the query, or {@code null}
     * @return the matcher
     */
    public static Predicate<String> containsMatcher(String query) {
        String needle = key(query);
        return entry -> entry != null && key(entry).contains(needle);
    }

    // ==================== Rows ====================

    /**
     * Builds the rows for the current text. A blank text shows every recent search
     * and no suggestions. Otherwise the recent searches the filter accepts are shown,
     * at most {@code historyRowLimit} of them when there is a suggestion source,
     * followed by every suggestion in its own order, without a limit and without
     * removing duplicates among them. Only a {@code String} suggestion whose text has
     * the key of a shown recent search is left out: it would repeat that row. Blank
     * and {@code null} recent searches, and {@code null} suggestions, are skipped.
     *
     * @param text            the field's text, or {@code null}
     * @param history         the recent searches, most recent first, or {@code null}
     * @param filterFactory   maps the stripped query to a history matcher; {@code null},
     *                        or a factory returning {@code null}, uses
     *                        {@link #containsMatcher(String)}
     * @param suggestions     the suggestions, or {@code null}
     * @param historyRowLimit the most recent searches shown above suggestions; values
     *                        below 0 count as 0
     * @param hasSource       whether a suggestion source is configured
     * @param displayText     the text of a suggestion
     * @param <T>             the suggestion type
     * @return the rows: recent searches first, then suggestions
     */
    public static <T> List<Row<T>> rows(String text, List<String> history,
            Function<String, Predicate<String>> filterFactory, List<T> suggestions,
            int historyRowLimit, boolean hasSource, Function<T, String> displayText) {
        String query = text == null ? "" : text.strip();
        List<Row<T>> rows = new ArrayList<>();
        if (query.isEmpty()) {
            if (history != null) {
                for (String entry : history) {
                    if (isShowable(entry)) {
                        rows.add(new HistoryRow<>(entry));
                    }
                }
            }
            return rows;
        }
        Predicate<String> matcher = matcher(filterFactory, query);
        int limit = hasSource ? Math.max(0, historyRowLimit) : Integer.MAX_VALUE;
        Set<String> shown = new HashSet<>();
        if (history != null) {
            for (String entry : history) {
                if (rows.size() >= limit) {
                    break;
                }
                if (isShowable(entry) && matcher.test(entry)) {
                    rows.add(new HistoryRow<>(entry));
                    shown.add(key(entry));
                }
            }
        }
        if (suggestions != null) {
            for (int i = 0; i < suggestions.size(); i++) {
                T item = suggestions.get(i);
                if (item == null) {
                    continue;
                }
                if (!shown.isEmpty() && item instanceof String && shown.contains(key(displayText.apply(item)))) {
                    continue;
                }
                rows.add(new SuggestionRow<>(item, i));
            }
        }
        return rows;
    }

    /**
     * Returns the rows with a status row inserted after the recent searches.
     *
     * @param rows    the rows
     * @param message the status message
     * @param <T>     the suggestion type
     * @return a new list with the status row
     */
    public static <T> List<Row<T>> withStatus(List<Row<T>> rows, String message) {
        int at = 0;
        while (at < rows.size() && rows.get(at) instanceof HistoryRow) {
            at++;
        }
        List<Row<T>> result = new ArrayList<>(rows.size() + 1);
        result.addAll(rows.subList(0, at));
        result.add(new StatusRow<>(message));
        result.addAll(rows.subList(at, rows.size()));
        return result;
    }

    private static Predicate<String> matcher(Function<String, Predicate<String>> filterFactory, String query) {
        Predicate<String> matcher = filterFactory == null ? null : filterFactory.apply(query);
        return matcher == null ? containsMatcher(query) : matcher;
    }

    private static boolean isShowable(String entry) {
        return entry != null && !entry.isBlank();
    }

    // ==================== Same row ====================

    /**
     * Returns whether two rows show the same thing, so a highlight can follow its row
     * into new rows: recent searches with the same text, or suggestions that are
     * {@code equals}, wherever the answer puts them. A status row is never the same
     * as another row.
     *
     * @param a   a row, or {@code null}
     * @param b   another row, or {@code null}
     * @param <T> the suggestion type
     * @return whether the rows show the same thing
     */
    public static <T> boolean sameRow(Row<T> a, Row<T> b) {
        if (a instanceof HistoryRow<T> history && b instanceof HistoryRow<T> other) {
            return history.text().equals(other.text());
        }
        if (a instanceof SuggestionRow<T> suggestion && b instanceof SuggestionRow<T> other) {
            return Objects.equals(suggestion.item(), other.item());
        }
        return false;
    }

    // ==================== Recording ====================

    /**
     * Records a submitted query: the stripped query goes to the front, an entry with
     * the same key is removed (the newer spelling wins), and the list is trimmed from
     * the end to the capacity. {@code null} and blank entries are not compared; they
     * stay where they are and count toward the capacity.
     *
     * @param current  the current recent searches
     * @param query    the submitted query, or {@code null}
     * @param capacity how many entries to keep; values below 0 count as 0
     * @return the new list, or {@code null} when nothing changes: a blank query, a
     *         capacity of 0, or a query already first in the same spelling
     */
    public static List<String> record(List<String> current, String query, int capacity) {
        String stripped = query == null ? "" : query.strip();
        int keep = Math.max(0, capacity);
        if (stripped.isEmpty() || keep == 0) {
            return null;
        }
        String recorded = key(stripped);
        List<String> result = new ArrayList<>(current.size() + 1);
        result.add(stripped);
        for (String entry : current) {
            if (isShowable(entry) && key(entry).equals(recorded)) {
                continue;
            }
            result.add(entry);
        }
        if (result.size() > keep) {
            result.subList(keep, result.size()).clear();
        }
        return result.equals(current) ? null : result;
    }
}
