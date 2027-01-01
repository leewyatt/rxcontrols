package io.github.leewyatt.rxcontrols.internal.number;

import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.util.function.Supplier;

/**
 * {@link BigDecimal} converter for decimal fields. With a {@code null}
 * {@link NumberFormat} it renders {@link BigDecimal#toPlainString()} and
 * parses plain decimal text; a non-null format drives both rendering and
 * commit parsing.
 */
public final class DecimalFieldConverter extends StringConverter<BigDecimal> {

    private final Supplier<NumberFormat> numberFormat;

    /**
     * Creates a converter reading the active format from the given supplier.
     *
     * @param numberFormat supplies the current format; may supply {@code null}
     *                     for plain decimal rendering and parsing
     */
    public DecimalFieldConverter(Supplier<NumberFormat> numberFormat) {
        this.numberFormat = numberFormat;
    }

    @Override
    public String toString(BigDecimal value) {
        if (value == null) {
            return "";
        }
        NumberFormat nf = numberFormat.get();
        return nf == null ? value.toPlainString() : nf.format(value);
    }

    @Override
    public BigDecimal fromString(String text) {
        if (text == null) {
            return null;
        }
        String raw = text.trim();
        if (raw.isEmpty()) {
            return null;
        }

        NumberFormat source = numberFormat.get();
        if (source == null) {
            return NumberParsing.parsePlainDecimal(raw);
        }

        if (source instanceof DecimalFormat df) {
            DecimalFormat parser = (DecimalFormat) df.clone();
            parser.setParseBigDecimal(true);
            return parseDecimal(parser, raw);
        }

        ParsePosition pp = new ParsePosition(0);
        Number n = source.parse(raw, pp);
        if (n == null || pp.getIndex() != raw.length()) {
            throw new NumberFormatException("Unparseable number: " + raw);
        }
        return new BigDecimal(n.toString());
    }

    /**
     * Parses {@code raw} with a big-decimal-configured {@link DecimalFormat}.
     * A strict parse is tried first; on failure the parse retries leniently so
     * the converter accepts exactly what {@link DecimalFieldChangeFilter}
     * lets through. The filter treats the format's affix as optional (it strips
     * the affix before validating the numeric body), so a bare body such as
     * {@code "75"} under a percent format or {@code "100"} under a currency
     * format must still commit rather than be silently dropped. The retry
     * re-attaches the format's own positive affix around the sign-stripped body
     * and re-parses, which preserves DecimalFormat semantics (grouping,
     * decimals, and the percent multiplier); the sign is applied afterward.
     */
    private static BigDecimal parseDecimal(DecimalFormat parser, String raw) {
        BigDecimal strict = strictParse(parser, raw);
        if (strict != null) {
            return strict;
        }

        String posPrefix = parser.getPositivePrefix();
        String posSuffix = parser.getPositiveSuffix();
        String negPrefix = parser.getNegativePrefix();
        String negSuffix = parser.getNegativeSuffix();

        boolean negative = false;
        String body = raw;
        // Mirror the edit filter's affix order: a longer negative affix first (so
        // "-x" is not cut to "x"), otherwise the positive affix first, so a format
        // whose positive and negative affix coincide (percent's "%", suffix
        // currencies) does not misread an explicit "+" as a negative suffix.
        // Each strip records its sign evidence (+1 positive, -1 negative, 0 none
        // or ambiguous): a stripped affix is sign-ambiguous when the format's
        // positive and negative affix on that side are the same literal.
        int prefixSign = 0;
        int suffixSign = 0;
        if (negPrefix.length() > posPrefix.length() && body.startsWith(negPrefix)) {
            body = body.substring(negPrefix.length());
            negative = true;
            prefixSign = -1;
        } else if (!posPrefix.isEmpty() && body.startsWith(posPrefix)) {
            body = body.substring(posPrefix.length());
            prefixSign = posPrefix.equals(negPrefix) ? 0 : 1;
        } else if (!negPrefix.isEmpty() && body.startsWith(negPrefix)) {
            body = body.substring(negPrefix.length());
            negative = true;
            prefixSign = -1;
        }
        if (negSuffix.length() > posSuffix.length() && body.endsWith(negSuffix)) {
            body = body.substring(0, body.length() - negSuffix.length());
            negative = true;
            suffixSign = -1;
        } else if (!posSuffix.isEmpty() && body.endsWith(posSuffix)) {
            body = body.substring(0, body.length() - posSuffix.length());
            suffixSign = posSuffix.equals(negSuffix) ? 0 : 1;
        } else if (!negSuffix.isEmpty() && body.endsWith(negSuffix)) {
            body = body.substring(0, body.length() - negSuffix.length());
            negative = true;
            suffixSign = -1;
        }
        // Definite, opposite sign evidence on the two sides is a malformed entry,
        // not a lenient half-typed affix: under an accounting format
        // ("$#,##0.00;($#,##0.00)") the input "$123)" must roll back, never
        // silently commit as -123. One-sided or ambiguous strips stay lenient.
        if (prefixSign * suffixSign < 0) {
            throw new NumberFormatException("Mismatched positive/negative affixes: " + raw);
        }

        DecimalFormatSymbols symbols = parser.getDecimalFormatSymbols();
        char minusSign = symbols.getMinusSign();
        if (!body.isEmpty()) {
            char first = body.charAt(0);
            boolean bodySign = first == '-' || first == minusSign || first == '+';
            // A stripped negative affix already carries the sign: a second one
            // ("--5", "-$-5") is malformed, never a lenient double negative.
            if (bodySign && (prefixSign < 0 || suffixSign < 0)) {
                throw new NumberFormatException("Duplicate sign: " + raw);
            }
            if (first == '-' || first == minusSign) {
                negative = true;
                body = body.substring(1);
            } else if (first == '+') {
                body = body.substring(1);
            }
        }
        // Grouping separators are cosmetic and the edit filter admits them in any
        // position; drop them so a filter-accepted body such as a trailing "5,"
        // re-parses instead of failing the DecimalFormat full-consume check.
        char groupSep = NumberParsing.groupingSeparator(parser);
        if (body.indexOf(groupSep) >= 0) {
            body = body.replace(String.valueOf(groupSep), "");
        }
        if (body.isEmpty()) {
            // Affix / sign only ("$", "%", "-"): an incomplete entry, not a cleared
            // field (empty text already returned null above). Throw so the commit
            // path reverts to the last valid value instead of dropping it to null.
            throw new NumberFormatException("Incomplete number: " + raw);
        }

        BigDecimal magnitude = strictParse(parser, posPrefix + body + posSuffix);
        if (magnitude == null) {
            throw new NumberFormatException("Unparseable number: " + raw);
        }
        return negative ? magnitude.negate() : magnitude;
    }

    private static BigDecimal strictParse(DecimalFormat parser, String text) {
        ParsePosition pp = new ParsePosition(0);
        Number parsed = parser.parse(text, pp);
        if (parsed == null || pp.getIndex() != text.length()) {
            return null;
        }
        // Even with setParseBigDecimal(true), DecimalFormat returns NaN and the
        // infinities as Double; treat them as a parse failure (a bound text
        // property can feed the infinity symbol past the edit filter).
        return parsed instanceof BigDecimal decimal ? decimal : null;
    }
}
