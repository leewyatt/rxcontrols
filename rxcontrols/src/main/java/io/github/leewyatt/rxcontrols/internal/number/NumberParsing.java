package io.github.leewyatt.rxcontrols.internal.number;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.FieldPosition;
import java.text.NumberFormat;

/**
 * Shared parsing helpers of the number-field converters and edit filters.
 */
final class NumberParsing {

    private NumberParsing() {
    }

    /**
     * Parses a plain (ASCII, unformatted) decimal string. A sign- or
     * dot-only stub the edit filter admits mid-edit is rejected so the commit
     * path reverts to the last valid value rather than dropping it.
     * Scientific notation is rejected: the edit filters never let an 'e'
     * through, but a bound text property bypasses the filter and would
     * otherwise hand "1e5" straight to {@link BigDecimal}.
     *
     * @param raw the non-empty, trimmed text
     * @return the parsed value
     * @throws NumberFormatException if {@code raw} is an incomplete stub or not a number
     */
    static BigDecimal parsePlainDecimal(String raw) {
        if ("-".equals(raw) || "+".equals(raw) || ".".equals(raw)
                || "-.".equals(raw) || "+.".equals(raw)) {
            throw new NumberFormatException("Incomplete number: " + raw);
        }
        if (raw.indexOf('e') >= 0 || raw.indexOf('E') >= 0) {
            throw new NumberFormatException("Scientific notation is not supported: " + raw);
        }
        return new BigDecimal(raw);
    }

    /**
     * Returns the character a format writes between groups of digits.
     *
     * @param format the format
     * @return its grouping separator
     */
    static char groupingSeparator(DecimalFormat format) {
        DecimalFormatSymbols symbols = format.getDecimalFormatSymbols();
        return isCurrency(format) ? symbols.getMonetaryGroupingSeparator() : symbols.getGroupingSeparator();
    }

    /**
     * Returns the character a format writes before the decimals.
     *
     * @param format the format
     * @return its decimal separator
     */
    static char decimalSeparator(DecimalFormat format) {
        DecimalFormatSymbols symbols = format.getDecimalFormatSymbols();
        return isCurrency(format) ? symbols.getMonetaryDecimalSeparator() : symbols.getDecimalSeparator();
    }

    // Some countries, such as Austria and Switzerland, write prices with other separators
    // than numbers. Only the text a format writes tells which ones it uses: its pattern
    // loses the currency sign together with the affixes, and has a character for every
    // decimal allowed, which can be billions.
    private static boolean isCurrency(DecimalFormat format) {
        DecimalFormatSymbols symbols = format.getDecimalFormatSymbols();
        if (symbols.getDecimalSeparator() == symbols.getMonetaryDecimalSeparator()
                && symbols.getGroupingSeparator() == symbols.getMonetaryGroupingSeparator()) {
            return false;
        }
        symbols.setDecimalSeparator('.');
        symbols.setMonetaryDecimalSeparator(',');
        DecimalFormat sample = (DecimalFormat) format.clone();
        sample.setDecimalFormatSymbols(symbols);
        sample.setDecimalSeparatorAlwaysShown(true);
        FieldPosition separator = new FieldPosition(NumberFormat.Field.DECIMAL_SEPARATOR);
        StringBuffer text = sample.format(1L, new StringBuffer(), separator);
        return text.charAt(separator.getBeginIndex()) == ',';
    }
}
