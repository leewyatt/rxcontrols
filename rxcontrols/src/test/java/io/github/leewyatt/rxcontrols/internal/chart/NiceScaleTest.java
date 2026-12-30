package io.github.leewyatt.rxcontrols.internal.chart;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the ranges and round ticks of {@link NiceScale}. */
public class NiceScaleTest {

    private static final double EPSILON = 1e-9;

    @ParameterizedTest
    @CsvSource({
            "12, 96, true, 0, 100, 20",
            "0, 109, true, 0, 125, 25",
            "0, 12, true, 0, 15, 5",
            "-14, 20, true, -20, 20, 10",
            "-30, -5, true, -30, 0, 10",
            "95, 103, false, 94, 104, 2",
            "0, 0.7, true, 0, 0.8, 0.2",
            "0, 100, true, 0, 100, 20",
            "0, 7300000, true, 0, 8000000, 2000000"
    })
    public void coversTheValuesWithRoundTicks(double min, double max, boolean zero, double lower, double upper,
                                              double unit) {
        NiceScale scale = NiceScale.of(min, max, zero, 5);
        assertEquals(lower, scale.lower(), EPSILON);
        assertEquals(upper, scale.upper(), EPSILON);
        assertEquals(unit, scale.unit(), EPSILON);
    }

    @Test
    public void neverHasAnEmptyRange() {
        assertEquals(new NiceScale(0.0, 1.0, 0.2), NiceScale.of(Double.NaN, Double.NaN, true, 5));
        assertEquals(new NiceScale(0.0, 1.0, 0.2), NiceScale.of(0.0, 0.0, true, 5));
        NiceScale one = NiceScale.of(40.0, 40.0, false, 5);
        assertTrue(one.lower() < 40.0 && one.upper() > 40.0);
    }

    @Test
    public void aRangeShorterThanTheDistanceOfTheTicksHasNoInterval() {
        assertEquals(0, new NiceScale(0.0, 80.0, 100.0).intervals());
        assertEquals(1, new NiceScale(0.0, 100.0, 100.0).intervals());
        assertEquals(3, new NiceScale(0.1, 0.4, 0.1).intervals());
    }

    @Test
    public void tickValuesAreFreeOfRoundingNoise() {
        NiceScale scale = NiceScale.of(0.0, 0.7, true, 5);
        assertEquals(0.6, scale.tick(3));
        assertEquals(4, scale.intervals());
        assertEquals(1_000_000_000.0, NiceScale.of(0.0, 1.4e9, true, 5).tick(2));
    }

    // ==================== Aligned scales ====================

    @ParameterizedTest
    @CsvSource({"0, 38, 5", "0, 1, 4", "0, 7.3, 6", "0, 99999, 3"})
    public void alignedScaleHasTheGivenIntervals(double min, double max, int intervals) {
        NiceScale scale = NiceScale.aligned(min, max, true, intervals, 0);
        assertEquals(intervals, scale.intervals());
        assertEquals(0.0, scale.lower());
        assertTrue(scale.upper() >= max);
    }

    @ParameterizedTest
    @CsvSource({"-10, 10", "-10, 20", "-3, 500", "-0.2, 0.7"})
    public void oneIntervalCoversBothSidesOfZero(double min, double max) {
        NiceScale scale = NiceScale.aligned(min, max, true, 1, 0);
        assertEquals(1, scale.intervals());
        assertTrue(scale.lower() <= min && scale.upper() >= max, scale.toString());
        assertTrue(scale.unit() < 2.0 * (max - min), scale.toString());
    }

    @Test
    public void alignedScaleKeepsZeroOnTheSameGridLine() {
        NiceScale scale = NiceScale.aligned(0.0, 38.0, true, 4, 2);
        assertEquals(4, scale.intervals());
        assertEquals(0.0, scale.tick(2));
        assertTrue(scale.upper() >= 38.0);
    }

    @Test
    public void alignedScaleCoversNegativeValuesTheOtherAxisDoesNotHave() {
        NiceScale scale = NiceScale.aligned(-12.0, 30.0, true, 5, 0);
        assertEquals(5, scale.intervals());
        assertTrue(scale.lower() <= -12.0 && scale.upper() >= 30.0);
    }
}
