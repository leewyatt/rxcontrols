package io.github.leewyatt.rxcontrols.internal.popup;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Row and history rules of the search field: the comparison key of a query and
 * the default history matcher. Pure functions; no JavaFX thread needed.
 */
public final class SearchRows {

    private SearchRows() {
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
}
