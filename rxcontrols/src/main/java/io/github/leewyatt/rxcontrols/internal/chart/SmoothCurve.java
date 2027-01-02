package io.github.leewyatt.rxcontrols.internal.chart;

import java.util.Arrays;

/**
 * Slopes for a cubic curve through points of increasing position that never overshoots
 * them: between two points the curve only rises or only falls (monotone cubic
 * interpolation).
 */
public final class SmoothCurve {

    private SmoothCurve() {
    }

    /**
     * Returns the slope of the curve in each point.
     *
     * @param x     the positions, increasing
     * @param y     the values
     * @param count the number of points
     * @return the slopes
     */
    public static double[] slopes(double[] x, double[] y, int count) {
        double[] slopes = new double[count];
        if (count < 2) {
            return slopes;
        }
        double[] secants = new double[count - 1];
        for (int i = 0; i < count - 1; i++) {
            double run = x[i + 1] - x[i];
            secants[i] = run > 0.0 ? (y[i + 1] - y[i]) / run : 0.0;
        }
        for (int i = 1; i < count - 1; i++) {
            double before = secants[i - 1];
            double after = secants[i];
            if (before * after > 0.0) {
                double left = x[i] - x[i - 1];
                double right = x[i + 1] - x[i];
                double parabola = (before * right + after * left) / (left + right);
                double limit = 2.0 * Math.min(Math.abs(before), Math.abs(after));
                slopes[i] = Math.signum(before) * Math.min(Math.abs(parabola), limit);
            }
        }
        slopes[0] = end(secants[0], count > 2 ? slopes[1] : secants[0]);
        slopes[count - 1] = end(secants[count - 2], count > 2 ? slopes[count - 2] : secants[count - 2]);
        return slopes;
    }

    /**
     * Makes the slopes of two curves over the same positions suit each other, so that the curves
     * do not cross between two points. Slopes only become flatter, so each curve still rises or
     * falls all the way from point to point.
     *
     * @param x      the positions, increasing
     * @param upper  the values of one curve
     * @param lower  the values of the other one, nowhere above the first
     * @param rises  the slopes of the first curve, changed in place
     * @param slopes the slopes of the second curve, changed in place
     * @param count  the number of points
     */
    static void keepApart(double[] x, double[] upper, double[] lower, double[] rises, double[] slopes, int count) {
        for (int i = 0; i < count; i++) {
            double apart = upper[i] - lower[i];
            // The control points of the distance between the curves stay at 0 or above.
            double most = i > 0 ? steepest(apart, x[i] - x[i - 1]) : Double.POSITIVE_INFINITY;
            double least = i < count - 1 ? -steepest(apart, x[i + 1] - x[i]) : Double.NEGATIVE_INFINITY;
            double difference = rises[i] - slopes[i];
            double allowed = Math.max(least, Math.min(most, difference));
            if (allowed == difference) {
                continue;
            }
            if (rises[i] * slopes[i] <= 0.0) {
                rises[i] *= allowed / difference;
                slopes[i] *= allowed / difference;
            } else if (Math.abs(rises[i]) > Math.abs(slopes[i])) {
                rises[i] = slopes[i] + allowed;
            } else {
                slopes[i] = rises[i] - allowed;
            }
        }
    }

    /**
     * Returns the highest value of a curve between two points that are 1 apart.
     *
     * @param from  the value of the first point
     * @param to    the value of the second point
     * @param rise  the slope in the first point
     * @param slope the slope in the second point
     * @return the highest value
     */
    static double highest(double from, double to, double rise, double slope) {
        // The curve is ((a * t + b) * t + rise) * t + from.
        double a = 2.0 * (from - to) + rise + slope;
        double b = 3.0 * (to - from) - 2.0 * rise - slope;
        double highest = Math.max(from, to);
        double root = b * b - 3.0 * a * rise;
        if (root >= 0.0) {
            // This form of the solutions of 3 * a * t * t + 2 * b * t + rise = 0 also holds for a = 0.
            double q = -(b + Math.copySign(Math.sqrt(root), b));
            for (double t : new double[] {q / (3.0 * a), rise / q}) {
                if (t > 0.0 && t < 1.0) {
                    highest = Math.max(highest, ((a * t + b) * t + rise) * t + from);
                }
            }
        }
        return highest;
    }

    /**
     * Returns the value of a curve at a position; before the first and behind the last point it
     * is flat.
     *
     * @param x      the positions of the points, increasing
     * @param y      the values
     * @param slopes the slopes
     * @param count  the number of points, at least 1
     * @param at     the position
     * @return the value
     */
    static double at(double[] x, double[] y, double[] slopes, int count, double at) {
        int found = Arrays.binarySearch(x, 0, count, at);
        if (found >= 0) {
            return y[found];
        }
        int next = -found - 1;
        if (next == 0 || next == count) {
            return y[next == 0 ? 0 : count - 1];
        }
        double run = x[next] - x[next - 1];
        double t = (at - x[next - 1]) / run;
        double rise = slopes[next - 1] * run;
        double slope = slopes[next] * run;
        double a = 2.0 * (y[next - 1] - y[next]) + rise + slope;
        double b = 3.0 * (y[next] - y[next - 1]) - 2.0 * rise - slope;
        return ((a * t + b) * t + rise) * t + y[next - 1];
    }

    /**
     * Returns the slope of a curve at a position between its first and its last point.
     *
     * @param x      the positions of the points, increasing
     * @param y      the values
     * @param slopes the slopes in the points
     * @param count  the number of points, at least 2
     * @param at     the position
     * @return the slope
     */
    static double slopeAt(double[] x, double[] y, double[] slopes, int count, double at) {
        int found = Arrays.binarySearch(x, 0, count, at);
        if (found >= 0) {
            return slopes[found];
        }
        int next = Math.max(1, Math.min(count - 1, -found - 1));
        double run = x[next] - x[next - 1];
        double t = (at - x[next - 1]) / run;
        double secant = (y[next] - y[next - 1]) / run;
        double middle = 6.0 * t * (1.0 - t);
        return slopes[next - 1] * (1.0 - t) * (1.0 - 3.0 * t) + middle * secant + slopes[next] * t * (3.0 * t - 2.0);
    }

    private static double steepest(double apart, double run) {
        return run > 0.0 ? 3.0 * apart / run : 0.0;
    }

    private static double end(double secant, double inner) {
        double slope = (3.0 * secant - inner) / 2.0;
        return slope * secant <= 0.0 ? 0.0 : slope;
    }
}
