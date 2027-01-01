package io.github.leewyatt.rxcontrols.skins;

import javafx.animation.AnimationTimer;
import javafx.util.Duration;

import java.util.function.BooleanSupplier;

/**
 * Repeats a step while a button is held, at a growing rate. It takes one step per frame at
 * most, and the steps missed while the application was busy are dropped rather than made up
 * for.
 */
final class StepRepeater extends AnimationTimer {

    private static final double NANOS_PER_MILLI = 1_000_000.0;
    // The rate grows to this many times the first one within this time.
    private static final double TOP_RATE = 3.0;
    private static final double SPEED_UP_MILLIS = 1600.0;

    private BooleanSupplier step;
    private double repeatDelay;
    private double firstDue;
    private double due;
    private boolean running;

    /**
     * Starts repeating a step, unless the delays turn that off.
     *
     * @param step         takes the step; returns {@code false} to end it
     * @param initialDelay the time until the first repetition
     * @param repeatDelay  the time between the first repetitions
     */
    void start(BooleanSupplier step, Duration initialDelay, Duration repeatDelay) {
        stop();
        if (!isFinite(initialDelay) || !isFinite(repeatDelay) || repeatDelay.toMillis() <= 0.0) {
            return;
        }
        this.step = step;
        this.repeatDelay = repeatDelay.toMillis();
        firstDue = now() + initialDelay.toMillis();
        due = firstDue;
        running = true;
        start();
    }

    /** {@inheritDoc} */
    @Override
    public void stop() {
        running = false;
        super.stop();
    }

    /** {@inheritDoc} */
    @Override
    public void handle(long frame) {
        // A timer stopped by the callback of another animation is still called once more
        // in the same frame.
        double now = now();
        if (!running || now < due) {
            return;
        }
        if (!step.getAsBoolean()) {
            stop();
            return;
        }
        double interval = interval(due - firstDue);
        due += interval;
        if (due <= now) {
            due = now + interval;
        }
    }

    private double interval(double repeating) {
        return repeatDelay / (1.0 + (TOP_RATE - 1.0) * Math.min(1.0, repeating / SPEED_UP_MILLIS));
    }

    private static boolean isFinite(Duration duration) {
        return duration != null && !duration.isUnknown() && !duration.isIndefinite();
    }

    private static double now() {
        return System.nanoTime() / NANOS_PER_MILLI;
    }
}
