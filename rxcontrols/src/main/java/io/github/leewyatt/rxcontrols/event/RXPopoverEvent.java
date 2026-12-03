package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXPopover.CloseReason;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;

/**
 * Lifecycle payload delivered to an {@link RXPopover}'s {@code onShown} and
 * {@code onHidden} handlers.
 *
 * <p>{@code RXPopover} is a plain composition object, not a {@code Node} or
 * {@code EventTarget}, so these events are <b>not</b> dispatched through a JavaFX
 * event chain: the popover calls {@code handler.handle(event)} directly. The
 * popover's state is settled before a handler runs, and the event's
 * {@link #getAnchor() anchor} is the one of the opening or closing it reports. An
 * {@code onShown} handler may close the popover. Opening it again from an
 * {@code onHidden} handler is not supported; defer such a call with
 * {@code Platform.runLater}.</p>
 */
public class RXPopoverEvent extends Event {

    /**
     * Base type for all popover lifecycle events.
     */
    public static final EventType<RXPopoverEvent> ANY = new EventType<>(Event.ANY, "RX_POPOVER");

    /**
     * Fired once the popover is shown. After a regular opening, not one on hover,
     * the focus has moved into its content if the content has a focusable node and
     * the popover has not already stepped back.
     */
    public static final EventType<RXPopoverEvent> POPOVER_SHOWN = new EventType<>(ANY, "RX_POPOVER_SHOWN");

    /**
     * Fired once the popover has hidden, carrying the {@link #getReason() reason}.
     */
    public static final EventType<RXPopoverEvent> POPOVER_HIDDEN = new EventType<>(ANY, "RX_POPOVER_HIDDEN");

    private final transient Node anchor;
    private final transient CloseReason reason;

    /**
     * Creates a popover lifecycle event.
     *
     * @param eventType the specific event type
     * @param anchor    the node the popover is (or was) anchored to
     * @param reason    the close reason for {@link #POPOVER_HIDDEN}; {@code null} for
     *                  {@link #POPOVER_SHOWN}
     */
    public RXPopoverEvent(EventType<RXPopoverEvent> eventType, Node anchor, CloseReason reason) {
        super(eventType);
        this.anchor = anchor;
        this.reason = reason;
    }

    /**
     * Returns the node the popover is anchored to on {@link #POPOVER_SHOWN}, or was
     * anchored to on {@link #POPOVER_HIDDEN}.
     *
     * @return the anchor node
     */
    public Node getAnchor() {
        return anchor;
    }

    /**
     * Returns why the popover closed. Meaningful only on {@link #POPOVER_HIDDEN};
     * {@code null} on {@link #POPOVER_SHOWN}.
     *
     * @return the close reason, or {@code null}
     */
    public CloseReason getReason() {
        return reason;
    }
}
