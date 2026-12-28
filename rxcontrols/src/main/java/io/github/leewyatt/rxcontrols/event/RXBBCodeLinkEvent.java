package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import javafx.event.Event;
import javafx.event.EventType;

/**
 * Event fired when a link in an {@link RXBBCodeView} is clicked, or activated with the keyboard.
 *
 * <p>The view does not open anything by itself. The {@linkplain #getHref() address} has a scheme
 * that the parser of the view allows, but is otherwise what the author of the text wrote.
 */
public class RXBBCodeLinkEvent extends Event {

    /**
     * Base type for all BBCode link events.
     */
    public static final EventType<RXBBCodeLinkEvent> ANY = new EventType<>(Event.ANY, "RX_BBCODE_LINK");

    /**
     * Fired when a link is activated.
     */
    public static final EventType<RXBBCodeLinkEvent> LINK_ACTIVATED =
            new EventType<>(ANY, "RX_BBCODE_LINK_ACTIVATED");

    private final transient RXBBCodeView view;
    private final String href;

    /**
     * Creates a link event whose source and target are the view.
     *
     * @param view      the view the link is in
     * @param eventType the type of the event
     * @param href      the address of the link
     */
    public RXBBCodeLinkEvent(RXBBCodeView view, EventType<RXBBCodeLinkEvent> eventType, String href) {
        super(view, view, eventType);
        this.view = view;
        this.href = href;
    }

    /**
     * Returns the view the link is in.
     *
     * @return the view
     */
    public RXBBCodeView getView() {
        return view;
    }

    /**
     * Returns the address of the link.
     *
     * @return the address, for example {@code https://example.com} or {@code mailto:ada@example.com}
     */
    public String getHref() {
        return href;
    }
}
