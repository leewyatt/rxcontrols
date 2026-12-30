package io.github.leewyatt.rxcontrols.internal.chart;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests that {@link SmoothCurve} never leaves the range between two neighboring points, and that two of them do not cross. */
public class SmoothCurveTest {

    @Test
    public void straightLineStaysStraight() {
        assertArrayEquals(new double[] {2.0, 2.0, 2.0},
                SmoothCurve.slopes(new double[] {0.0, 1.0, 3.0}, new double[] {1.0, 3.0, 7.0}, 3), 1e-9);
    }

    @Test
    public void extremesAreFlat() {
        double[] slopes = SmoothCurve.slopes(new double[] {0.0, 1.0, 2.0, 3.0}, new double[] {0.0, 5.0, 1.0, 1.0}, 4);
        assertEquals(0.0, slopes[1]);
        assertEquals(0.0, slopes[2]);
    }

    @Test
    public void curveNeverOvershoots() {
        Random random = new Random(7);
        int count = 60;
        double[] x = new double[count];
        double[] y = new double[count];
        for (int i = 0; i < count; i++) {
            x[i] = (i == 0 ? 0.0 : x[i - 1]) + 0.2 + random.nextDouble() * 5.0;
            y[i] = random.nextGaussian() * 100.0;
        }
        double[] slopes = SmoothCurve.slopes(x, y, count);
        for (int i = 1; i < count; i++) {
            double run = x[i] - x[i - 1];
            for (double t = 0.05; t < 1.0; t += 0.05) {
                double value = hermite(y[i - 1], y[i], slopes[i - 1] * run, slopes[i] * run, t);
                assertTrue(value >= Math.min(y[i - 1], y[i]) - 1e-6 && value <= Math.max(y[i - 1], y[i]) + 1e-6,
                        "segment " + i + " at " + t);
            }
        }
    }

    @Test
    public void curvesThatAreKeptApartNeitherCrossNorOvershoot() {
        Random random = new Random(11);
        int count = 400;
        double[] x = new double[count];
        double[] upper = new double[count];
        double[] lower = new double[count];
        for (int i = 0; i < count; i++) {
            x[i] = (i == 0 ? 0.0 : x[i - 1]) + 0.2 + random.nextDouble() * 5.0;
            lower[i] = random.nextGaussian() * 100.0;
            // Many narrow places, some without any distance.
            upper[i] = lower[i] + (random.nextInt(4) == 0 ? 0.0 : Math.pow(random.nextDouble(), 4.0) * 100.0);
        }
        double[] rises = SmoothCurve.slopes(x, upper, count);
        double[] slopes = SmoothCurve.slopes(x, lower, count);
        SmoothCurve.keepApart(x, upper, lower, rises, slopes, count);
        for (int i = 1; i < count; i++) {
            double run = x[i] - x[i - 1];
            for (double t = 0.05; t < 1.0; t += 0.05) {
                double high = hermite(upper[i - 1], upper[i], rises[i - 1] * run, rises[i] * run, t);
                double low = hermite(lower[i - 1], lower[i], slopes[i - 1] * run, slopes[i] * run, t);
                String place = "segment " + i + " at " + t;
                assertTrue(high >= low - 1e-6, place);
                assertTrue(high >= Math.min(upper[i - 1], upper[i]) - 1e-6
                        && high <= Math.max(upper[i - 1], upper[i]) + 1e-6, place);
                assertTrue(low >= Math.min(lower[i - 1], lower[i]) - 1e-6
                        && low <= Math.max(lower[i - 1], lower[i]) + 1e-6, place);
            }
        }
    }

    @Test
    public void curvesWithRoomBetweenThemKeepTheirSlopes() {
        double[] x = {0.0, 1.0, 2.0};
        double[] rises = {4.0, 4.0, 4.0};
        double[] slopes = {-1.0, -1.0, -1.0};
        SmoothCurve.keepApart(x, new double[] {10.0, 14.0, 18.0}, new double[] {5.0, 4.0, 3.0}, rises, slopes, 3);
        assertArrayEquals(new double[] {4.0, 4.0, 4.0}, rises);
        assertArrayEquals(new double[] {-1.0, -1.0, -1.0}, slopes);
    }

    @Test
    public void oneAndTwoPointsWork() {
        assertArrayEquals(new double[] {0.0}, SmoothCurve.slopes(new double[] {1.0}, new double[] {5.0}, 1));
        assertArrayEquals(new double[] {4.0, 4.0},
                SmoothCurve.slopes(new double[] {0.0, 1.0}, new double[] {0.0, 4.0}, 2), 1e-9);
    }

    private static double hermite(double from, double to, double startSlope, double endSlope, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return (2.0 * t3 - 3.0 * t2 + 1.0) * from + (t3 - 2.0 * t2 + t) * startSlope
                + (-2.0 * t3 + 3.0 * t2) * to + (t3 - t2) * endSlope;
    }
}
