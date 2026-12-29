package io.github.leewyatt.rxcontrols.bbcode;

/**
 * An address in a text that is not in a tag.
 *
 * @param start where the address begins
 * @param end   where it ends, without the punctuation of the sentence around it
 */
record AutoLink(int start, int end) {

    private static final String[] PREFIXES = {"http://", "https://", "www."};
    private static final String ENDS_ADDRESS = "[]<>\"{}|\\^`\u3001\u3002\uff0c\uff1b\uff1a\uff01\uff1f\uff08\uff09"
            + "\u300a\u300b\u3008\u3009\u300c\u300d\u300e\u300f\u3010\u3011\u201c\u201d\u2018\u2019\u2026"
            + "\u2014\uff5e";
    private static final String TRAILING = ".,;:!?'";
    private static final char FIRST_EAST_ASIAN = '\u2e80';

    /** Returns the first address at or after a position, or {@code null} if there is none. */
    static AutoLink find(String text, int from) {
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != 'h' && c != 'H' && c != 'w' && c != 'W' || i > 0 && isWordPart(text.charAt(i - 1))) {
                continue;
            }
            for (String prefix : PREFIXES) {
                if (text.regionMatches(true, i, prefix, 0, prefix.length())) {
                    int end = endOf(text, i + prefix.length());
                    if (end > i + prefix.length()) {
                        return new AutoLink(i, end);
                    }
                }
            }
        }
        return null;
    }

    String text(String text) {
        return text.substring(start, end);
    }

    private static boolean isWordPart(char c) {
        return c < 0x80 && Character.isLetterOrDigit(c) || c == '/' || c == '@';
    }

    private static int endOf(String text, int start) {
        int end = start;
        int open = 0;
        boolean isInHost = true;
        boolean hasDot = false;
        boolean isLatinLabel = false;
        while (end < text.length()) {
            char c = text.charAt(end);
            // Only isSpaceChar knows the no-break space, which text copied from a web page often has
            if (Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.isISOControl(c)
                    || ENDS_ADDRESS.indexOf(c) >= 0) {
                break;
            }
            if (isInHost) {
                if (c >= FIRST_EAST_ASIAN) {
                    if (hasDot && isLatinLabel) {
                        // The sentence goes on right behind the address, without a space
                        break;
                    }
                    isLatinLabel = false;
                } else if (c == '.') {
                    hasDot = true;
                    isLatinLabel = false;
                } else if (c == '/' || c == '?' || c == '#') {
                    isInHost = false;
                } else if (end == start || text.charAt(end - 1) == '.') {
                    isLatinLabel = true;
                }
            }
            if (c == '(') {
                open++;
            } else if (c == ')' && --open < 0) {
                // Belongs to the sentence
                break;
            }
            end++;
        }
        while (end > start && (TRAILING.indexOf(text.charAt(end - 1)) >= 0
                || text.charAt(end - 1) == '(')) {
            end--;
        }
        return end;
    }
}
