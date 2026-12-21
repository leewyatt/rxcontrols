package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTour.EndReason;

import javafx.event.Event;
import javafx.event.EventType;

import java.io.Serializable;

/**
 * Events fired while an {@link RXTour} runs. A typical run:
 *
 * <pre>
 * start(owner)              STARTED, STEP_SHOWN(-1 to 0)
 * the user clicks Next      STEP_CHANGE_REQUEST(0 to 1), STEP_SHOWN(0 to 1)
 * the user clicks Finish    END_REQUEST(FINISHED), the tour fades out, ENDED(FINISHED)
 * </pre>
 *
 * <p>Only what the user does fires a request: the buttons of the card, the
 * arrow keys, the close button, Escape, a click on the backdrop and the
 * {@code advanceOn} event of a step. Consuming {@link #STEP_CHANGE_REQUEST}
 * or {@link #END_REQUEST} keeps the tour where it is, also in a handler on a
 * parent of the tour, which gets a copy of the event: consuming any copy
 * consumes them all. The tour's own methods
 * ({@code next}, {@code previous}, {@code goTo}, {@code end}) fire no request
 * and take effect at once, so a handler can veto a request, finish some work
 * and then call one of them.</p>
 *
 * <p>The events are fired on the tour. While it runs it is inside its overlay
 * pane, so they bubble through the pane and its parents; {@link #ENDED} is
 * fired after the tour has left the pane and reaches the tour only.</p>
 */
public class RXTourEvent extends Event {

    /**
     * Base type for all tour events.
     */
    public static final EventType<RXTourEvent> ANY = new EventType<>(Event.ANY, "RX_TOUR");

    /**
     * Fired when the tour has started, with the tour already showing. The
     * from index is -1 and the to index is the first step's.
     */
    public static final EventType<RXTourEvent> STARTED = new EventType<>(ANY, "RX_TOUR_STARTED");

    /**
     * Fired when the user asks for another step; consuming it keeps the
     * current step.
     */
    public static final EventType<RXTourEvent> STEP_CHANGE_REQUEST =
            new EventType<>(ANY, "RX_TOUR_STEP_CHANGE_REQUEST");

    /**
     * Fired each time the current step changes, at once: the card may still
     * be moving to it. The first step of a run fires it too, from -1.
     */
    public static final EventType<RXTourEvent> STEP_SHOWN = new EventType<>(ANY, "RX_TOUR_STEP_SHOWN");

    /**
     * Fired when the user asks to end the tour; consuming it keeps the tour
     * running. Carries the reason.
     */
    public static final EventType<RXTourEvent> END_REQUEST = new EventType<>(ANY, "RX_TOUR_END_REQUEST");

    /**
     * Fired when the tour has ended: after it has faded out and left its
     * pane. Carries the reason and the last step's index.
     */
    public static final EventType<RXTourEvent> ENDED = new EventType<>(ANY, "RX_TOUR_ENDED");

    private final transient RXTour tour;
    /** Index of the current step before the change, or -1. */
    private final int fromIndex;
    /** Index of the step after the change, or -1. */
    private final int toIndex;
    private final transient EndReason reason;
    /**
     * Consumption state shared by the copies JavaFX makes for the handlers of each
     * parent, so a request consumed on the way up counts for the tour too.
     */
    private final Consumption consumption = new Consumption();

    /**
     * Creates an event without indices or reason. Source and target are the
     * tour.
     *
     * @param eventType the event type
     * @param tour      the tour firing the event
     */
    public RXTourEvent(EventType<RXTourEvent> eventType, RXTour tour) {
        this(eventType, tour, -1, -1, null);
    }

    /**
     * Creates an event. Source and target are the tour.
     *
     * @param eventType the event type
     * @param tour      the tour firing the event
     * @param fromIndex the index of the step before, or -1
     * @param toIndex   the index of the step after, or -1
     * @param reason    why the tour ends, or {@code null} for an event that
     *                  does not end it
     */
    public RXTourEvent(EventType<RXTourEvent> eventType, RXTour tour, int fromIndex, int toIndex,
                       EndReason reason) {
        super(tour, tour, eventType);
        this.tour = tour;
        this.fromIndex = fromIndex;
        this.toIndex = toIndex;
        this.reason = reason;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Consuming a copy of this event consumes the event and all its other
     * copies.</p>
     */
    @Override
    public void consume() {
        super.consume();
        consumption.consumed = true;
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code true} if this event or a copy of it has been consumed
     */
    @Override
    public boolean isConsumed() {
        return super.isConsumed() || consumption.consumed;
    }

    /**
     * Returns the tour that fired this event.
     *
     * @return the tour
     */
    public RXTour getTour() {
        return tour;
    }

    /**
     * Returns the index of the current step before the change: the current
     * step for a request and for the end events, -1 for {@link #STARTED} and
     * the first {@link #STEP_SHOWN} of a run.
     *
     * @return the index before, or -1
     */
    public int getFromIndex() {
        return fromIndex;
    }

    /**
     * Returns the index of the step after the change: the step asked for or
     * shown, the first step for {@link #STARTED}, and -1 for the end events.
     *
     * @return the index after, or -1
     */
    public int getToIndex() {
        return toIndex;
    }

    /**
     * Returns why the tour ends, for {@link #END_REQUEST} and {@link #ENDED};
     * {@code null} for the other events.
     *
     * @return the end reason, or {@code null}
     */
    public EndReason getReason() {
        return reason;
    }

    private static final class Consumption implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean consumed;
    }
}
