package io.github.leewyatt.rxcontrols.internal.chart;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests the numbers of {@link ChartTexts} and the text colors of {@link ChartColors}. */
public class ChartTextsTest {

    private Locale former;

    @BeforeEach
    public void useEnglish() {
        former = Locale.getDefault();
        Locale.setDefault(Locale.US);
    }

    @AfterEach
    public void restoreLocale() {
        Locale.setDefault(former);
    }

    @Test
    public void numbersKeepTheDecimalsThatMatter() {
        assertEquals("12,500", ChartTexts.number(12500.0));
        assertEquals("0.12", ChartTexts.number(0.1234));
        assertEquals("0.0025", ChartTexts.number(0.0025));
        assertEquals("0", ChartTexts.number(0.0));
    }

    @Test
    public void ticksHaveTheDecimalsOfTheFirstOneAndOfTheirDistance() {
        assertEquals("0.0025", ChartTexts.tick(0.0025, 0.0, 0.0005));
        assertEquals("20", ChartTexts.tick(20.0, 0.0, 5.0));
        assertEquals("37.5", ChartTexts.tick(37.5, 0.0, 12.5));
        assertEquals("0.375", ChartTexts.tick(0.375, 0.0, 0.125));
        assertEquals("5.25", ChartTexts.tick(5.25, 4.25, 1.0));
        assertEquals("0.67", ChartTexts.tick(2.0 / 3.0, 0.0, 1.0 / 3.0), "no end of decimals");
    }

    @Test
    public void countingKeepsTheDecimalsOfTheTarget() {
        assertEquals(37.0, ChartTexts.counting(36.6123, 50.0));
        assertEquals(36.6, ChartTexts.counting(36.6123, 41.5));
        assertEquals(36.6123, ChartTexts.counting(36.6123, 41.123));
        assertEquals("0", ChartTexts.number(ChartTexts.counting(-0.3, -4.0)), "no negative zero");
    }
}
