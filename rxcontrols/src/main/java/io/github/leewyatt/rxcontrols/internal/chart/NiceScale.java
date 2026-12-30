package io.github.leewyatt.rxcontrols.internal.chart;

import java.util.stream.DoubleStream;

/**
 * The range of a value axis with round ticks.
 *
 * @param lower the lowest value
 * @param upper the highest value
 * @param unit  the distance between two ticks
 */
public record NiceScale(double lower, double upper, double unit) {

    private static final double[] STEPS = {1.0, 2.0, 2.5, 5.0, 10.0};
    private static final double[] ALIGNED_STEPS = {1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0};

    /** The usual number of intervals. */
    static final int INTERVALS = 5;

    /** Rounding noise, as a part of a step. */
    private static final double NOISE = 1e-9;

    /**
     * Finds a range that covers the values with ticks at 1, 2, 2.5 or 5 times a power of ten.
     *
     * @param min       the lowest value, {@code NaN} if there is none
     * @param max       the highest value, {@code NaN} if there is none
     * @param zero      whether the range includes zero
     * @param intervals the wanted number of intervals between ticks
     * @return the scale
     */
    public static NiceScale of(double min, double max, boolean zero, int intervals) {
        double[] range = widen(min, max, zero);
        double unit = roundUp((range[1] - range[0]) / Math.max(1, intervals), STEPS);
        return new NiceScale(Math.floor(range[0] / unit + NOISE) * unit, Math.ceil(range[1] / unit - NOISE) * unit,
                unit);
    }

    /**
     * Finds a range that covers the values with a fixed number of intervals, so that its
     * ticks fall on the grid of another axis.
     *
     * @param min       the lowest value, {@code NaN} if there is none
     * @param max       the highest value, {@code NaN} if there is none
     * @param zero      whether the range includes zero
     * @param intervals the number of intervals
     * @param below     the number of these intervals below zero, which keeps the zero lines of both
     *                  axes on one height, or {@code -1} if that does not matter
     * @return the scale
     */
    public static NiceScale aligned(double min, double max, boolean zero, int intervals, int below) {
        int count = Math.max(1, intervals);
        double[] range = widen(min, max, zero);
        boolean lowerFits = below > 0 || below == 0 && range[0] >= 0.0;
        boolean upperFits = below < count || range[1] <= 0.0;
        if (lowerFits && upperFits) {
            double need = Math.max(below > 0 ? -range[0] / below : 0.0,
                    below < count ? range[1] / (count - below) : 0.0);
            double unit = roundUp(need > 0.0 ? need : 1.0, ALIGNED_STEPS);
            return new NiceScale(-below * unit, (count - below) * unit, unit);
        }
        if (count == 1 && range[0] < 0.0 && range[1] > 0.0) {
            // Zero lies inside the only interval, so its ends cannot be multiples of its length.
            NiceScale ends = of(range[0], range[1], zero, INTERVALS);
            return new NiceScale(ends.lower, ends.upper, ends.upper - ends.lower);
        }
        double unit = roundUp((range[1] - range[0]) / count, ALIGNED_STEPS);
        double lower = Math.floor(range[0] / unit + NOISE) * unit;
        while (lower + count * unit < range[1] - unit * NOISE) {
            unit = roundUp(unit * 1.01, ALIGNED_STEPS);
            lower = Math.floor(range[0] / unit + NOISE) * unit;
        }
        return new NiceScale(lower, lower + count * unit, unit);
    }

    /**
     * Returns the value at the full length of a bar.
     *
     * @param set    the value set by the application
     * @param values the values to cover if that is not positive
     * @return the set value, or a round one above the highest value
     */
    static double maximum(double set, DoubleStream values) {
        return set > 0.0 && Double.isFinite(set) ? set : of(0.0, values.max().orElse(0.0), true, INTERVALS).upper();
    }

    /**
     * Returns the number of intervals between the ticks.
     *
     * @return the number, 0 if the range is shorter than the distance between two ticks
     */
    public int intervals() {
        return (int) Math.floor((upper - lower) / unit + 1e-6);
    }

    /**
     * Returns the value of a tick.
     *
     * @param index the position of the tick, from the lowest value on
     * @return the value, free of rounding noise
     */
    public double tick(int index) {
        double value = lower + index * unit;
        double digits = Math.max(1.0, Math.pow(10.0, 6.0 - Math.floor(Math.log10(unit))));
        double rounded = Math.rint(value * digits) / digits;
        return Double.isFinite(rounded) ? rounded + 0.0 : value;
    }

    private static double[] widen(double min, double max, boolean zero) {
        double low = Double.isFinite(min) ? min : 0.0;
        double high = Double.isFinite(max) ? max : 0.0;
        if (zero) {
            low = Math.min(0.0, low);
            high = Math.max(0.0, high);
        }
        if (high - low <= 0.0) {
            double half = low == 0.0 ? 0.0 : Math.abs(low) / 2.0;
            return low == 0.0 ? new double[] {0.0, 1.0} : new double[] {low - half, low + half};
        }
        return new double[] {low, high};
    }

    private static double roundUp(double step, double[] steps) {
        double power = Math.pow(10.0, Math.floor(Math.log10(step)));
        for (double candidate : steps) {
            // Between whole numbers, 2.5 would label halves: 0, 2.5, 5.
            boolean halves = candidate == 2.5 && power == 1.0;
            if (!halves && candidate * power >= step * (1.0 - NOISE)) {
                return candidate * power;
            }
        }
        return 10.0 * power;
    }
}
