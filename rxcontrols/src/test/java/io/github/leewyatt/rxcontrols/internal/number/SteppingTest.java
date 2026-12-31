package io.github.leewyatt.rxcontrols.internal.number;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the arithmetic of {@link Stepping}.
 */
public class SteppingTest {

    @Test
    void addsDecimalsExactly() {
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < 10; i++) {
            sum = Stepping.step(sum, 1, 0.1, null, null);
        }
        assertEquals(new BigDecimal("1"), sum);
        assertEquals(new BigDecimal("-0.75"), Stepping.step(0, -3, 0.25, null, null));
        assertEquals(new BigDecimal("10"), Stepping.step(null, 2, 5, null, null));
    }

    @Test
    void stopsAtTheLimits() {
        assertEquals(new BigDecimal("14"), Stepping.step(11, 1, 5, 2, 14));
        assertEquals(new BigDecimal("9"), Stepping.step(14, -1, 5, 2, 14));
        assertEquals(new BigDecimal("2"), Stepping.step(3, -10, 5, 2, 14));
        assertEquals(new BigDecimal("2"), Stepping.step(null, 1, 1, 2, 14));
        assertEquals(new BigDecimal("2147483648"), Stepping.step(Integer.MAX_VALUE, 1, 1, null, null));
    }

    @Test
    void theMinimumCountsWhenTheLimitsAreCrossed() {
        for (int number : new int[] {5, 15, 25}) {
            assertEquals(new BigDecimal("20"), Stepping.clamp(BigDecimal.valueOf(number), 20, 10));
        }
    }

    @Test
    void aStepThatIsNotPositiveCountsAsOne() {
        for (Number step : new Number[] {null, 0, -5, Double.NaN}) {
            assertEquals(new BigDecimal("8"), Stepping.step(7, 1, step, null, null));
        }
    }

    @Test
    void comparesByValueWhateverTheTypes() {
        assertEquals(0, Stepping.compare(5, new BigDecimal("5.00")));
        assertEquals(1, Stepping.compare(5L, 4.5));
        assertEquals(0, Stepping.compare(5, null), "no limit");

        assertTrue(Stepping.same(5, 5.0));
        assertTrue(Stepping.same(null, null));
        assertFalse(Stepping.same(5, null));
        assertFalse(Stepping.same(Double.NaN, 5));
    }
}
