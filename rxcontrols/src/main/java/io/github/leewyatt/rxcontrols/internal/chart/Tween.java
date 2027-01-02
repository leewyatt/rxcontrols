package io.github.leewyatt.rxcontrols.internal.chart;

/**
 * A number on its way from what the chart shows to what the data says. A new target is
 * first aimed at, then committed, so that every number of a chart starts over together.
 */
public final class Tween {

    /** The part of a whole that cannot be seen any more. */
    static final double FADED = 0.01;

    private double from;
    private double to;
    private double aim;

    /**
     * Creates a number at rest.
     *
     * @param value the value
     */
    public Tween(double value) {
        from = value;
        to = value;
        aim = value;
    }

    /**
     * Sets the next target, which takes effect with {@link #commit}.
     *
     * @param target the target
     * @return whether it differs from the current target
     */
    public boolean aim(double target) {
        aim = target;
        return Double.compare(aim, to) != 0;
    }

    /**
     * Starts towards the next target from the value shown now.
     *
     * @param progress the progress of the running transition, from 0 to 1
     */
    public void commit(double progress) {
        from = at(progress);
        to = aim;
    }

    /**
     * Starts towards the current target from the given value.
     *
     * @param value the start value
     */
    public void startFrom(double value) {
        from = value;
    }

    /**
     * Returns the value at a point of the transition.
     *
     * @param progress the progress, from 0 to 1
     * @return the value; without a start value the target, since there is nothing to come from
     */
    public double at(double progress) {
        if (progress >= 1.0 || Double.isNaN(from)) {
            return to;
        }
        return from + (to - from) * progress;
    }

    /**
     * Returns whether an opacity or a share on its way to 0 has all but arrived there.
     *
     * @return whether nothing more can be seen of it
     */
    public boolean isFaded() {
        return to == 0.0 && from < FADED;
    }

    /**
     * Returns the current target.
     *
     * @return the target
     */
    public double target() {
        return to;
    }
}
