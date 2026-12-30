package io.github.leewyatt.rxcontrols.internal.chart;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the values of a series on their way to new ones, also while its categories move on. */
public class TweenRowTest {

    @Test
    public void newTargetsStartFromTheShownValues() {
        TweenRow row = row(0.0, 10.0);
        row.aim(new double[] {10.0, 30.0});
        row.commit(0, 0, index -> 1.0, Double.NaN);
        assertEquals(5.0, row.at(0, 0.5));
        assertEquals(20.0, row.at(1, 0.5));

        row.aim(new double[] {0.0, 0.0});
        row.commit(0, 0, index -> 0.5, Double.NaN);
        assertEquals(5.0, row.at(0, 0.0));
        assertEquals(20.0, row.at(1, 0.0));
    }

    @Test
    public void aMovingWindowKeepsTheValuesOfItsCategories() {
        TweenRow row = row(1.0, 2.0, 3.0);
        assertTrue(row.aim(new double[] {2.0, 3.0, 4.0}));
        row.commit(1, 1, index -> 1.0, Double.NaN);
        assertEquals(1.0, row.at(-1, 0.3), "the category that left");
        assertEquals(2.0, row.at(0, 0.3));
        assertEquals(3.0, row.at(1, 0.3));
        assertEquals(4.0, row.at(2, 0.3), "the new category");
        assertFalse(row.aim(new double[] {2.0, 3.0, 4.0}), "the categories that left do not count");
        row.trim();
        assertEquals(2.0, row.at(0, 1.0));
    }

    @Test
    public void missingValuesAppearAndDisappearAtOnce() {
        TweenRow row = row(Double.NaN, 5.0);
        row.aim(new double[] {8.0, Double.NaN});
        row.commit(0, 0, index -> 1.0, Double.NaN);
        assertEquals(8.0, row.at(0, 0.1));
        assertTrue(Double.isNaN(row.at(1, 0.1)));
    }

    // ==================== Moving windows ====================

    @Test
    public void findsHowFarAWindowMoved() {
        assertEquals(1, CartesianPlot.findShift(List.of("a", "b", "c"), List.of("b", "c", "d")));
        assertEquals(2, CartesianPlot.findShift(List.of("a", "b", "c"), List.of("c", "d", "e")));
        assertEquals(1, CartesianPlot.findShift(List.of("a", "b", "c"), List.of("b", "c")));
        assertEquals(0, CartesianPlot.findShift(List.of("a", "b"), List.of("a", "b", "c")), "only appended");
        assertEquals(0, CartesianPlot.findShift(List.of("a", "b", "c", "d"), List.of("d", "c", "b", "a")), "reversed");
        assertEquals(0, CartesianPlot.findShift(List.of("a", "b"), List.of("x", "y")), "other categories");
        assertEquals(0, CartesianPlot.findShift(List.of(), List.of("x")));
    }

    private static TweenRow row(double... values) {
        TweenRow row = new TweenRow();
        row.aim(values);
        row.commit(0, 0, index -> 1.0, Double.NaN);
        return row;
    }
}
