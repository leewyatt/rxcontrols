package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.PathElement;

import java.util.Arrays;
import java.util.List;

/**
 * Builds the parts of a path through a row of points.
 */
final class LineShapes {

    /** Points per pixel from which only the extremes of each pixel are drawn. */
    private static final double DENSE = 2.0;

    private LineShapes() {
    }

    /** Whether there are so many points that only the extremes of each pixel need drawing. */
    static boolean isDense(double[] c) {
        return c.length > 4 && c.length > DENSE * Math.max(1.0, c[c.length - 1] - c[0]);
    }

    /** Adds the way from the first point to the last. */
    static void curve(CartesianFrame frame, double[] c, double[] v, double[] slopes, int count, boolean smooth,
                      List<PathElement> elements) {
        for (int i = 1; i < count; i++) {
            if (smooth) {
                double third = (c[i] - c[i - 1]) / 3.0;
                double c1 = c[i - 1] + third;
                double v1 = v[i - 1] + slopes[i - 1] * third;
                double c2 = c[i] - third;
                double v2 = v[i] - slopes[i] * third;
                elements.add(new CubicCurveTo(frame.x(c1, v1), frame.y(c1, v1), frame.x(c2, v2), frame.y(c2, v2),
                        frame.x(c[i], v[i]), frame.y(c[i], v[i])));
            } else {
                elements.add(new LineTo(frame.x(c[i], v[i]), frame.y(c[i], v[i])));
            }
        }
    }

    /**
     * Adds the outline of the area between two curves over the same positions.
     *
     * @param frame       the frame
     * @param c           the positions
     * @param first       the values of one curve
     * @param firstSlopes its slopes
     * @param other       the values of the other curve
     * @param otherSlopes its slopes
     * @param count       the number of points
     * @param smooth      whether they are curves, or lines from point to point
     * @param elements    takes the outline
     */
    static void area(CartesianFrame frame, double[] c, double[] first, double[] firstSlopes, double[] other,
                     double[] otherSlopes, int count, boolean smooth, List<PathElement> elements) {
        double[] back = reversed(c, count);
        double[] values = reversed(other, count);
        elements.add(new MoveTo(frame.x(c[0], first[0]), frame.y(c[0], first[0])));
        curve(frame, c, first, firstSlopes, count, smooth, elements);
        elements.add(new LineTo(frame.x(back[0], values[0]), frame.y(back[0], values[0])));
        curve(frame, back, values, reversed(otherSlopes, count), count, smooth, elements);
        elements.add(new ClosePath());
    }

    private static double[] reversed(double[] row, int count) {
        double[] reversed = Arrays.copyOf(row, count);
        reverse(reversed, count);
        return reversed;
    }

    /** Joins the ranges of each pixel to one from the lowest to the highest value, in place. */
    static int join(double[] c, double[] high, double[] low) {
        int kept = 0;
        for (int i = 0; i < c.length; i++) {
            if (kept > 0 && Math.floor(c[i]) == Math.floor(c[kept - 1])) {
                high[kept - 1] = Math.max(high[kept - 1], high[i]);
                low[kept - 1] = Math.min(low[kept - 1], low[i]);
            } else {
                c[kept] = c[i];
                high[kept] = high[i];
                low[kept] = low[i];
                kept++;
            }
        }
        return kept;
    }

    /**
     * Joins the values of each pixel to their average, in place.
     *
     * @param c    the positions
     * @param rows the rows of values over these positions
     * @return the number of positions that are left
     */
    static int average(double[] c, List<double[]> rows) {
        int kept = 0;
        int from = 0;
        while (from < c.length) {
            int to = from + 1;
            while (to < c.length && Math.floor(c[to]) == Math.floor(c[from])) {
                to++;
            }
            // The first and the last position stay at the edges.
            c[kept] = from == 0 ? c[0] : c[to - 1];
            for (double[] row : rows) {
                row[kept] = Arrays.stream(row, from, to).average().orElse(0.0);
            }
            kept++;
            from = to;
        }
        return kept;
    }

    /** Turns the first entries of a row around, in place. */
    static void reverse(double[] row, int count) {
        for (int i = 0; i < count / 2; i++) {
            double other = row[i];
            row[i] = row[count - 1 - i];
            row[count - 1 - i] = other;
        }
    }

    /** Keeps the first, lowest, highest and last point of each pixel, in place. */
    static int thin(double[] c, double[] v, double[] b) {
        int kept = 0;
        int from = 0;
        while (from < c.length) {
            int to = from;
            int low = from;
            int high = from;
            double pixel = Math.floor(c[from]);
            while (to < c.length && Math.floor(c[to]) == pixel) {
                low = v[to] < v[low] ? to : low;
                high = v[to] > v[high] ? to : high;
                to++;
            }
            int last = -1;
            for (int index : new int[] {from, Math.min(low, high), Math.max(low, high), to - 1}) {
                if (index > last) {
                    c[kept] = c[index];
                    v[kept] = v[index];
                    b[kept] = b[index];
                    kept++;
                    last = index;
                }
            }
            from = to;
        }
        return kept;
    }
}
