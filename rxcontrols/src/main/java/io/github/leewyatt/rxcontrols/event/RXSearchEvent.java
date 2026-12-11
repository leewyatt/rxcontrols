package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXSearchField;
import javafx.event.Event;
import javafx.event.EventTarget;
import javafx.event.EventType;

/**
 * Event fired when the user submits a search in an {@link RXSearchField}: Enter on
 * the typed text, a click or Enter on a recent search, or a chosen suggestion. One
 * submission fires exactly one {@link #SUBMITTED} event. Install a handler via
 * {@link RXSearchField#setOnSubmitted(javafx.event.EventHandler)} or
 * {@code addEventHandler(RXSearchEvent.submittedType(), ...)}.
 *
 * @param <T> the suggestion type of the search field
 */
public class RXSearchEvent<T> extends Event {

    /**
     * Base type of all search events.
     */
    public static final EventType<RXSearchEvent<?>> ANY = new EventType<>(Event.ANY, "RX_SEARCH");

    /**
     * A search was submitted. Use {@link #submittedType()} to obtain it with the
     * suggestion type bound.
     */
    public static final EventType<RXSearchEvent<?>> SUBMITTED = new EventType<>(ANY, "RX_SEARCH_SUBMITTED");

    private final transient String query;
    private final transient T item;

    /**
     * Creates a submitted event.
     *
     * @param source the event source
     * @param target the event target
     * @param query  the submitted query
     * @param item   the chosen suggestion, or {@code null} when the query was submitted as text
     */
    public RXSearchEvent(Object source, EventTarget target, String query, T item) {
        super(source, target, submittedType());
        this.query = query;
        this.item = item;
    }

    /**
     * Returns the submitted type with the suggestion type bound.
     *
     * @param <T> the suggestion type
     * @return the {@link #SUBMITTED} type viewed as {@code EventType<RXSearchEvent<T>>}
     */
    @SuppressWarnings("unchecked")
    public static <T> EventType<RXSearchEvent<T>> submittedType() {
        return (EventType<RXSearchEvent<T>>) (EventType<?>) SUBMITTED;
    }

    /**
     * Returns the submitted query: the typed text, the recent search, or the text of
     * the chosen suggestion, without leading and trailing white space. Never blank
     * for an event fired by the search field.
     *
     * @return the query
     */
    public String getQuery() {
        return query;
    }

    /**
     * Returns the chosen suggestion, or {@code null} when a query was submitted as
     * text (typed, or a recent search). A {@code String} suggestion is returned as
     * the item too.
     *
     * @return the chosen suggestion, or {@code null}
     */
    public T getItem() {
        return item;
    }
}
