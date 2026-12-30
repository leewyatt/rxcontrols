package io.github.leewyatt.rxcontrols.internal.chart;

import java.util.Arrays;
import java.util.function.IntToDoubleFunction;

/**
 * The shown values of a series, each on its way like a {@link Tween}. Index 0 is the first
 * category; negative indexes are the {@link #lead} categories that have just left the data
 * and move out of the chart. {@code NaN} is a missing value.
 */
final class TweenRow {

    private double[] from = {};
    private double[] to = {};
    private double[] aim = {};
    private int lead;

    /**
     * Sets the next targets, which take effect with {@link #commit}.
     *
     * @param targets the values of the categories
     * @return whether they differ from the current targets
     */
    boolean aim(double[] targets) {
        aim = targets;
        return !Arrays.equals(targets, Arrays.copyOfRange(to, lead, to.length));
    }

    /**
     * Starts towards the next targets from the values shown now.
     *
     * @param shift    how many categories left the data at its start since the last commit
     * @param newLead  how many of them stay visible for now
     * @param progress the progress of each category, by its former index
     * @param absent   the start of a value that had no category before, {@code NaN} to show it at once
     */
    void commit(int shift, int newLead, IntToDoubleFunction progress, double absent) {
        double[] nextFrom = new double[newLead + aim.length];
        double[] nextTo = new double[newLead + aim.length];
        for (int i = -newLead; i < aim.length; i++) {
            int former = i + shift;
            boolean known = former >= -lead && former < to.length - lead;
            double shown = known ? at(former, progress.applyAsDouble(former)) : absent;
            nextFrom[newLead + i] = shown;
            nextTo[newLead + i] = i < 0 ? shown : aim[i];
        }
        from = nextFrom;
        to = nextTo;
        lead = newLead;
    }

    /**
     * Starts all values from the given ones.
     *
     * @param values the start value of each index
     */
    void startFrom(IntToDoubleFunction values) {
        for (int i = 0; i < from.length; i++) {
            from[i] = values.applyAsDouble(i - lead);
        }
    }

    /**
     * Drops the categories that have moved out.
     */
    void trim() {
        from = Arrays.copyOfRange(from, lead, from.length);
        to = Arrays.copyOfRange(to, lead, to.length);
        lead = 0;
    }

    double at(int index, double progress) {
        double start = from[lead + index];
        double end = to[lead + index];
        return progress >= 1.0 || Double.isNaN(start) ? end : start + (end - start) * progress;
    }

    double target(int index) {
        return to[lead + index];
    }

    /** Whether every category has a missing value for its target. */
    boolean isEmpty() {
        return Arrays.stream(to, lead, to.length).allMatch(Double::isNaN);
    }

    /** The next target. */
    double aimed(int index) {
        return aim[index];
    }
}
