package io.github.leewyatt.rxcontrols.internal.number;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests how a formatted number is split into digits, which belong to a decimal place, and
 * symbols.
 */
class FormattedNumberTest {

    @Test
    void digitsAreKnownByTheirPlaceAndSymbolsByTheirText() {
        FormattedNumber number = FormattedNumber.of(-1234.5, NumberFormat.getCurrencyInstance(Locale.US));

        assertEquals("-$1,234.50", number.text());
        assertEquals("- $ 3:1 ,@3 2:2 1:3 0:4 . -1:5 -2:0", describe(number.parts()));
    }

    @Test
    void theFormatDecidesWhatIsPartOfTheNumber() {
        assertEquals("1:1 0:2 %", describe(FormattedNumber.of(0.12, NumberFormat.getPercentInstance(Locale.US)).parts()));
        assertEquals("0:2 M", describe(FormattedNumber.of(1_500_000,
                NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT)).parts()));
        // The 2 of the unit is text and not a digit of the number.
        assertEquals("0:7 ' m2'", describe(FormattedNumber.of(7,
                new DecimalFormat("0' m2'", DecimalFormatSymbols.getInstance(Locale.US))).parts()));
        assertEquals("1:0 0:5", describe(FormattedNumber.of(5, new DecimalFormat("00")).parts()));
    }

    @Test
    void withoutAFormatAllDecimalsAreWritten() {
        assertEquals("-1234.0625", FormattedNumber.of(-1234.0625, null).text());
        assertEquals("- 0:0 . -1:1", describe(FormattedNumber.of(-0.1f, null).parts()));
        assertEquals("100", FormattedNumber.of(new BigDecimal("1E2"), null).text());
        assertEquals("1.50", FormattedNumber.of(new BigDecimal("1.50"), null).text());
        assertEquals("NaN", describe(FormattedNumber.of(Double.NaN, null).parts()));
    }

    @Test
    void emptyAndNonFiniteNumbersHaveNoDigits() {
        assertEquals("", FormattedNumber.of(null, NumberFormat.getInstance()).text());
        assertTrue(FormattedNumber.of(null, null).parts().isEmpty());
        assertEquals("- \u221e", describe(FormattedNumber.of(Double.NEGATIVE_INFINITY,
                NumberFormat.getInstance(Locale.US)).parts()));
    }

    @Test
    void largeNumbersKeepAllDigits() {
        String digits = "123456789012345678901234567890";
        NumberFormat format = NumberFormat.getInstance(Locale.US);
        format.setGroupingUsed(false);
        assertEquals(digits, FormattedNumber.of(new BigInteger(digits), format).text());
        assertEquals(digits, FormattedNumber.of(new BigDecimal(digits), null).text());
    }

    @Test
    void everyPieceHasItsOwnKeyInEveryLocale() {
        for (Locale locale : Locale.getAvailableLocales()) {
            for (NumberFormat format : List.of(NumberFormat.getInstance(locale),
                    NumberFormat.getCurrencyInstance(locale), NumberFormat.getPercentInstance(locale),
                    NumberFormat.getCompactNumberInstance(locale, NumberFormat.Style.LONG))) {
                FormattedNumber number = FormattedNumber.of(-1234567.25, format);
                assertEquals(format.format(-1234567.25), number.text(), locale.toString());
                Set<NumberPart.Key> keys = new HashSet<>();
                number.parts().forEach(part -> keys.add(part.key()));
                assertEquals(number.parts().size(), keys.size(), locale + " " + number.text());
                assertEquals(number.parts().size(), number.partsOnScreen(true).size(), locale.toString());
            }
        }
    }

    @Test
    void piecesAreOrderedAsALabelDrawsThem() {
        FormattedNumber english = FormattedNumber.of(-5, NumberFormat.getInstance(Locale.US));
        assertEquals("- 0:5", describe(english.partsOnScreen(true)));

        // The sign and the currency of this locale are on the sides a reader expects.
        FormattedNumber arabic = FormattedNumber.of(-5, NumberFormat.getCurrencyInstance(Locale.forLanguageTag("ar-EG")));
        List<NumberPart> drawn = arabic.partsOnScreen(true);
        assertTrue(drawn.get(0).text().contains("\u062c"), describe(drawn));
        assertEquals("-", drawn.get(drawn.size() - 1).text().replace("\u061c", ""), describe(drawn));
    }

    private static String describe(List<NumberPart> parts) {
        return parts.stream().map(FormattedNumberTest::describe).collect(Collectors.joining(" "));
    }

    private static String describe(NumberPart part) {
        if (part.isDigit()) {
            return part.key().place() + ":" + part.digit();
        }
        String text = part.text().contains(" ") ? "'" + part.text() + "'" : part.text();
        return part.key().place() == 0 ? text : text + "@" + part.key().place();
    }
}
