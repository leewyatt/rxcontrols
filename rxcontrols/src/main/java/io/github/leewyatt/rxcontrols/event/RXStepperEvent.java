package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXStepper;
import javafx.event.Event;
import javafx.event.EventType;

/**
 * Events fired by an {@link RXStepper}. They are fired on the stepper and
 * bubble through its parents.
 */
public class RXStepperEvent extends Event {

    /**
     * Base type for all stepper events.
     */
    public static final EventType<RXStepperEvent> ANY = new EventType<>(Event.ANY, "RX_STEPPER");

    /**
     * Fired once every step has passed after {@link RXStepper#finish()}, or
     * {@link RXStepper#next()} on the last step. It is fired once per run:
     * calling them again while the stepper is finished does nothing.
     */
    public static final EventType<RXStepperEvent> FINISHED = new EventType<>(ANY, "RX_STEPPER_FINISHED");

    private final transient RXStepper stepper;

    /**
     * Creates an event whose source and target are the stepper.
     *
     * @param eventType the event type
     * @param stepper   the stepper firing the event
     */
    public RXStepperEvent(EventType<RXStepperEvent> eventType, RXStepper stepper) {
        super(stepper, stepper, eventType);
        this.stepper = stepper;
    }

    /**
     * Returns the stepper that fired this event.
     *
     * @return the stepper
     */
    public RXStepper getStepper() {
        return stepper;
    }
}
