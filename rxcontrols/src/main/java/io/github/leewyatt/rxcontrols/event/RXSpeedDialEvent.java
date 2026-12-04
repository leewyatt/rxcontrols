package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXSpeedDial;
import javafx.event.Event;
import javafx.event.EventTarget;
import javafx.event.EventType;

import java.io.Serializable;

/**
 * Event fired by {@link RXSpeedDial} across show and close lifecycle
 * transitions. Consuming {@link #CLOSE_REQUEST} keeps the dial open, also in a
 * handler on a parent of the dial, which gets a copy of the event: consuming any
 * copy consumes them all.
 */
public class RXSpeedDialEvent extends Event {

    /**
     * Base type for all speed-dial events.
     */
    public static final EventType<RXSpeedDialEvent> ANY =
            new EventType<>(Event.ANY, "RX_SPEED_DIAL");

    /**
     * Fired before the dial expands.
     */
    public static final EventType<RXSpeedDialEvent> SHOWING =
            new EventType<>(ANY, "RX_SPEED_DIAL_SHOWING");

    /**
     * Fired after the dial has expanded.
     */
    public static final EventType<RXSpeedDialEvent> SHOWN =
            new EventType<>(ANY, "RX_SPEED_DIAL_SHOWN");

    /**
     * Fired before any close proceeds; consuming it aborts the close.
     */
    public static final EventType<RXSpeedDialEvent> CLOSE_REQUEST =
            new EventType<>(ANY, "RX_SPEED_DIAL_CLOSE_REQUEST");

    /**
     * Fired before the dial collapses after close was not vetoed.
     */
    public static final EventType<RXSpeedDialEvent> HIDING =
            new EventType<>(ANY, "RX_SPEED_DIAL_HIDING");

    /**
     * Fired after the dial has collapsed.
     */
    public static final EventType<RXSpeedDialEvent> HIDDEN =
            new EventType<>(ANY, "RX_SPEED_DIAL_HIDDEN");

    /** Why the dial closed; {@code null} for show-path events. */
    private final RXSpeedDial.CloseReason closeReason;
    /**
     * Consumption state shared by the copies JavaFX makes for the handlers of each
     * parent, so a consume on the way up counts for the dial too.
     */
    private final Consumption consumption = new Consumption();

    /**
     * Creates a speed-dial event.
     *
     * @param source      the event source
     * @param target      the event target
     * @param eventType   the specific event type
     * @param closeReason the close reason for close-path events, or {@code null}
     */
    public RXSpeedDialEvent(Object source, EventTarget target,
                            EventType<RXSpeedDialEvent> eventType,
                            RXSpeedDial.CloseReason closeReason) {
        super(source, target, eventType);
        this.closeReason = closeReason;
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
     * Returns the close reason for close-path events.
     *
     * @return the close reason, or {@code null} for show-path events
     */
    public RXSpeedDial.CloseReason getCloseReason() {
        return closeReason;
    }

    private static final class Consumption implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean consumed;
    }
}
