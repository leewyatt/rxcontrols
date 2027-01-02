package io.github.leewyatt.rxcontrols.internal.number;

/**
 * One piece of a formatted number: a digit, or a symbol such as a sign, a separator or a
 * currency.
 *
 * @param key   says which piece of another text is the same one, so that a digit stays
 *              with its decimal place while digits are added before it
 * @param text  the characters of the piece
 * @param start where the piece starts in the whole text
 * @param zero  for a digit, the zero of its script; {@code 0} for a symbol
 */
public record NumberPart(Key key, String text, int start, char zero) {

    /**
     * The identity of a piece within its text.
     *
     * @param symbol the characters of a symbol, or {@code null} for a digit
     * @param place  for a digit and a grouping separator, the power of ten; for another
     *               symbol, how many equal symbols come before it
     */
    public record Key(String symbol, int place) {
    }

    static NumberPart digit(int place, char c, int start) {
        return new NumberPart(new Key(null, place), String.valueOf(c), start, (char) (c - Character.digit(c, 10)));
    }

    static NumberPart symbol(String text, int place, int start) {
        return new NumberPart(new Key(text, place), text, start, (char) 0);
    }

    /**
     * Returns whether this is a digit.
     *
     * @return {@code true} for a digit, {@code false} for a symbol
     */
    public boolean isDigit() {
        return zero != 0;
    }

    /**
     * Returns the value of a digit.
     *
     * @return the value, 0 to 9
     */
    public int digit() {
        return text.charAt(0) - zero;
    }
}
