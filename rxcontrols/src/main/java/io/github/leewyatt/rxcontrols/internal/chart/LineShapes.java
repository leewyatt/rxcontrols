package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.PathElement;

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
