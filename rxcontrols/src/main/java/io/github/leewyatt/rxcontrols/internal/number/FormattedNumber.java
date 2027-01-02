package io.github.leewyatt.rxcontrols.internal.number;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.AttributedCharacterIterator;
import java.text.AttributedCharacterIterator.Attribute;
import java.text.Bidi;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The text of a number together with the pieces it is made of. The pieces come from the
 * fields the format reports, so grouping separators, currencies, percent signs and
 * compact suffixes are told apart in every locale without parsing the text.
 *
 * @param text  the text the format gives for the number, never {@code null}
 * @param parts the pieces in reading order, without characters nothing is drawn for
 */
public record FormattedNumber(String text, List<NumberPart> parts) {

    private static final FormattedNumber EMPTY = new FormattedNumber("", List.of());

    /**
     * Formats a number.
     *
     * @param value  the number; {@code null} gives an empty text
     * @param format the format; {@code null} writes all decimals with a point and no
     *               grouping
     * @return the text and its pieces
     */
    public static FormattedNumber of(Number value, NumberFormat format) {
        if (value == null) {
            return EMPTY;
        }
        if (format == null) {
            BigDecimal decimal = Decimals.toDecimal(value);
            return plain(decimal == null ? value.toString() : decimal.toPlainString());
        }
        return split(format.formatToCharacterIterator(formattable(value)));
    }

    /**
     * Returns the pieces from the leftmost one to the rightmost one. This differs from
     * the reading order only when the text has right-to-left characters. A label, too,
     * leaves any other text in reading order.
     *
     * @param rightToLeft whether the surrounding text runs from right to left
     * @return the pieces in the order they are drawn
     */
    public List<NumberPart> partsOnScreen(boolean rightToLeft) {
        if (!Bidi.requiresBidi(text.toCharArray(), 0, text.length())) {
            return parts;
        }
        Bidi bidi = new Bidi(text, rightToLeft ? Bidi.DIRECTION_RIGHT_TO_LEFT : Bidi.DIRECTION_LEFT_TO_RIGHT);
        byte[] levels = new byte[parts.size()];
        for (int i = 0; i < levels.length; i++) {
            NumberPart part = parts.get(i);
            levels[i] = (byte) bidi.getLevelAt(part.start() + firstDrawn(part.text()));
        }
        NumberPart[] ordered = parts.toArray(new NumberPart[0]);
        Bidi.reorderVisually(levels, 0, ordered, 0, ordered.length);
        return List.of(ordered);
    }

    // The text of a decimal without a format: a sign, digits and a point. The names of
    // the non-finite numbers are single symbols.
    private static FormattedNumber plain(String text) {
        if (!Character.isDigit(text.charAt(text.length() - 1))) {
            return new FormattedNumber(text, List.of(NumberPart.symbol(text, 0, 0)));
        }
        List<NumberPart> parts = new ArrayList<>(text.length());
        int point = text.indexOf('.');
        int integerEnd = point < 0 ? text.length() : point;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c)) {
                parts.add(NumberPart.digit(i < integerEnd ? integerEnd - 1 - i : integerEnd - i, c, i));
            } else {
                parts.add(NumberPart.symbol(String.valueOf(c), 0, i));
            }
        }
        return new FormattedNumber(text, parts);
    }

    private static FormattedNumber split(AttributedCharacterIterator iterator) {
        StringBuilder text = new StringBuilder();
        int integers = 0;
        for (char c = iterator.first(); c != AttributedCharacterIterator.DONE; c = iterator.next()) {
            text.append(c);
            integers += Character.isDigit(c) && field(iterator) == NumberFormat.Field.INTEGER ? 1 : 0;
        }

        List<NumberPart> parts = new ArrayList<>(text.length());
        Map<String, Integer> seen = new HashMap<>();
        int place = integers;
        int fraction = 0;
        iterator.first();
        int offset = iterator.getBeginIndex();
        while (iterator.getIndex() < iterator.getEndIndex()) {
            int start = iterator.getIndex() - offset;
            Attribute field = field(iterator);
            char c = iterator.current();
            if (Character.isDigit(c) && (field == NumberFormat.Field.INTEGER || field == NumberFormat.Field.FRACTION)) {
                parts.add(NumberPart.digit(field == NumberFormat.Field.INTEGER ? --place : --fraction, c, start));
                iterator.next();
                continue;
            }
            int end = iterator.getRunLimit() - offset;
            iterator.setIndex(end + offset);
            String run = text.substring(start, end);
            if (firstDrawn(run) < 0) {
                continue;
            }
            // Separators move with the digits they stand between; other symbols are told
            // apart by what they look like.
            int at = field == NumberFormat.Field.GROUPING_SEPARATOR ? place : seen.merge(run, 1, Integer::sum) - 1;
            parts.add(NumberPart.symbol(run, at, start));
        }
        return new FormattedNumber(text.toString(), parts);
    }

    // The attribute that says what the current character is. A grouping separator is also
    // marked as part of the integer, and the digits of an exponent are not places.
    private static Attribute field(AttributedCharacterIterator iterator) {
        Map<Attribute, Object> attributes = iterator.getAttributes();
        if (attributes.containsKey(NumberFormat.Field.GROUPING_SEPARATOR)) {
            return NumberFormat.Field.GROUPING_SEPARATOR;
        }
        if (attributes.containsKey(NumberFormat.Field.INTEGER)) {
            return NumberFormat.Field.INTEGER;
        }
        return attributes.containsKey(NumberFormat.Field.FRACTION) ? NumberFormat.Field.FRACTION : null;
    }

    // DecimalFormat only splits the number types it knows.
    private static Number formattable(Number value) {
        return Decimals.isWhole(value) || value instanceof BigDecimal || value instanceof BigInteger
                || value instanceof Double || value instanceof Float ? value : value.doubleValue();
    }

    // Directional marks and other format characters take part in the order only.
    private static int firstDrawn(String run) {
        for (int i = 0; i < run.length(); i++) {
            if (Character.getType(run.charAt(i)) != Character.FORMAT) {
                return i;
            }
        }
        return -1;
    }
}
