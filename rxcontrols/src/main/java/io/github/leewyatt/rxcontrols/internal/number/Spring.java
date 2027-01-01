package io.github.leewyatt.rxcontrols.internal.number;

/**
 * A position that follows a target like a critically damped spring: it starts slowly,
 * does not overshoot from rest, and keeps its speed when the target moves on the way.
 */
public final class Spring {

    /**
     * How stiff a spring is that has covered all but a thousandth of the way after one
     * unit of time.
     */
    public static final double SETTLE_STIFFNESS = 9.24;

    private double position;
    private double speed;
    private double target;

    /**
     * Creates a spring at rest.
     *
     * @param position the position, which is also the target
     */
    public Spring(double position) {
        snapTo(position);
    }

    /**
     * Returns the current position.
     *
     * @return the position
     */
    public double position() {
        return position;
    }

    /**
     * Returns the position this spring moves to.
     *
     * @return the target
     */
    public double target() {
        return target;
    }

    /**
     * Moves the target; the position follows with {@link #advance}.
     *
     * @param value the new target
     */
    public void moveTo(double value) {
        target = value;
    }

    /**
     * Moves the position and the target at once and stops.
     *
     * @param value the new position
     */
    public void snapTo(double value) {
        position = value;
        target = value;
        speed = 0.0;
    }

    /**
     * Moves the position and the target by the same distance without changing the speed.
     *
     * @param distance the distance
     */
    public void shift(double distance) {
        position += distance;
        target += distance;
    }

    /**
     * Lets time pass. The result does not depend on how the time is divided into steps.
     *
     * @param time      the time passed
     * @param stiffness the stiffness, per unit of the same time
     */
    public void advance(double time, double stiffness) {
        double distance = position - target;
        double pull = speed + stiffness * distance;
        double decay = Math.exp(-stiffness * time);
        position = target + (distance + pull * time) * decay;
        speed = (speed - stiffness * pull * time) * decay;
    }
}
