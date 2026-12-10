package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXStep;
import io.github.leewyatt.rxcontrols.RXStepper;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyObjectProperty;

/**
 * Lets the skin of a stepper, which lives in another package, read the
 * navigation records the stepper keeps for its steps and how the current step
 * changed. Only the stepper writes them, and application code must not be
 * able to.
 */
public final class StepperAccess {

    /**
     * What the stepper class installs.
     */
    public interface Bridge {

        /**
         * Returns whether an attempt to pass the step has ended as passed.
         *
         * @param step the step
         * @return the read-only passed record
         */
        ReadOnlyBooleanProperty passedProperty(RXStep step);

        /**
         * Returns whether an attempt to pass the step has started.
         *
         * @param step the step
         * @return the read-only attempted record
         */
        ReadOnlyBooleanProperty attemptedProperty(RXStep step);

        /**
         * Returns whether the step has been the current step.
         *
         * @param step the step
         * @return the read-only visited record
         */
        ReadOnlyBooleanProperty visitedProperty(RXStep step);

        /**
         * Returns whether {@code goTo} can take the stepper to the step now.
         *
         * @param stepper the stepper
         * @param index the index of the step
         * @return {@code true} if the step can be reached
         */
        boolean canReach(RXStepper stepper, int index);

        /**
         * Returns the step whose attempt the stepper waits for.
         *
         * @param stepper the stepper
         * @return the read-only property, {@code null} while nothing waits
         */
        ReadOnlyObjectProperty<RXStep> validatingStepProperty(RXStepper stepper);

        /**
         * Returns whether the change of the current step being made may be
         * animated: {@code false} while it follows a change of the step list.
         *
         * @param stepper the stepper
         * @return {@code true} to animate the change
         */
        boolean isAnimateChange(RXStepper stepper);

        /**
         * Returns a counter the stepper increments each time it takes the
         * focus after a navigation.
         *
         * @param stepper the stepper
         * @return the read-only counter
         */
        ReadOnlyIntegerProperty focusRequestProperty(RXStepper stepper);
    }

    private static Bridge bridge;

    private StepperAccess() {
    }

    /**
     * Installs the bridge. Called once, when the stepper class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns whether an attempt to pass the step has ended as passed.
     *
     * @param step the step
     * @return the read-only passed record
     */
    public static ReadOnlyBooleanProperty passedProperty(RXStep step) {
        return bridge.passedProperty(step);
    }

    /**
     * Returns whether an attempt to pass the step has started.
     *
     * @param step the step
     * @return the read-only attempted record
     */
    public static ReadOnlyBooleanProperty attemptedProperty(RXStep step) {
        return bridge.attemptedProperty(step);
    }

    /**
     * Returns whether the step has been the current step.
     *
     * @param step the step
     * @return the read-only visited record
     */
    public static ReadOnlyBooleanProperty visitedProperty(RXStep step) {
        return bridge.visitedProperty(step);
    }

    /**
     * Returns whether {@code goTo} can take the stepper to the step now: a
     * header the user cannot reach this way is locked.
     *
     * @param stepper the stepper
     * @param index the index of the step
     * @return {@code true} if the step can be reached
     */
    public static boolean canReach(RXStepper stepper, int index) {
        return bridge.canReach(stepper, index);
    }

    /**
     * Returns the step whose attempt the stepper waits for.
     *
     * @param stepper the stepper
     * @return the read-only property, {@code null} while nothing waits
     */
    public static ReadOnlyObjectProperty<RXStep> validatingStepProperty(RXStepper stepper) {
        return bridge.validatingStepProperty(stepper);
    }

    /**
     * Returns whether the change of the current step being made may be
     * animated. Only meaningful while the current step changes.
     *
     * @param stepper the stepper
     * @return {@code false} while the change follows a change of the step list
     */
    public static boolean isAnimateChange(RXStepper stepper) {
        return bridge.isAnimateChange(stepper);
    }

    /**
     * Returns a counter the stepper increments each time it takes the focus
     * after a navigation, so that the skin puts its focused header on the
     * current step even when the stepper had the focus already.
     *
     * @param stepper the stepper
     * @return the read-only counter
     */
    public static ReadOnlyIntegerProperty focusRequestProperty(RXStepper stepper) {
        return bridge.focusRequestProperty(stepper);
    }
}
