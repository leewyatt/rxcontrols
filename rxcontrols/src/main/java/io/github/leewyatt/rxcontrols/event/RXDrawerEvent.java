package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXDrawerPane;

import javafx.event.Event;
import javafx.event.EventType;

import java.io.Serializable;

/**
 * Events fired across the open/close lifecycle of an {@link RXDrawerPane}.
 *
 * <p>The lifecycle is:</p>
 * <pre>
 * OPENING → OPENED        (open)
 * CLOSE_REQUEST → CLOSING → CLOSED   (close; CLOSE_REQUEST may veto)
 * </pre>
 *
 * <p>{@link #CLOSE_REQUEST} is fired before any close proceeds and can be
 * {@link Event#consume() consumed} to abort it — the drawer-equivalent of
 * {@code Stage.setOnCloseRequest} — also in a handler on a parent of the drawer
 * pane, which gets a copy of the event: consuming any copy consumes them all. The
 * other four are pure notifications:
 * {@link #OPENING} / {@link #CLOSING} when the slide starts, {@link #OPENED} /
 * {@link #CLOSED} when it finishes.</p>
 */
public class RXDrawerEvent extends Event {

    /**
     * Base type for all drawer events.
     */
    public static final EventType<RXDrawerEvent> ANY = new EventType<>(Event.ANY, "RX_DRAWER");

    /**
     * Fired when an open slide starts.
     */
    public static final EventType<RXDrawerEvent> OPENING = new EventType<>(ANY, "RX_DRAWER_OPENING");

    /**
     * Fired when an open slide has fully completed.
     */
    public static final EventType<RXDrawerEvent> OPENED = new EventType<>(ANY, "RX_DRAWER_OPENED");

    /**
     * Fired before any close proceeds; {@link Event#consume() consuming} it aborts
     * the close.
     */
    public static final EventType<RXDrawerEvent> CLOSE_REQUEST = new EventType<>(ANY, "RX_DRAWER_CLOSE_REQUEST");

    /**
     * Fired when a close slide starts (the close was not vetoed).
     */
    public static final EventType<RXDrawerEvent> CLOSING = new EventType<>(ANY, "RX_DRAWER_CLOSING");

    /**
     * Fired when a close slide has fully completed.
     */
    public static final EventType<RXDrawerEvent> CLOSED = new EventType<>(ANY, "RX_DRAWER_CLOSED");

    private final transient RXDrawerPane drawer;
    // Shared by the copies JavaFX makes for the handlers of each parent, so a
    // consume on the way up counts for the drawer too.
    private final Consumption consumption = new Consumption();

    /**
     * Creates a drawer event whose source and target are the drawer itself.
     *
     * @param eventType the specific event type
     * @param drawer    the drawer firing the event
     */
    public RXDrawerEvent(EventType<RXDrawerEvent> eventType, RXDrawerPane drawer) {
        super(drawer, drawer, eventType);
        this.drawer = drawer;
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
     * Returns the drawer that fired this event.
     *
     * @return the source drawer
     */
    public RXDrawerPane getDrawer() {
        return drawer;
    }

    private static final class Consumption implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean consumed;
    }
}
