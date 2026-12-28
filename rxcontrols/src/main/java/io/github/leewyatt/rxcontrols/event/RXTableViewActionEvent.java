package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.event.Event;
import javafx.event.EventType;

/**
 * Event fired when a row is activated in an {@link RXTableView}: by pressing
 * {@code Enter} on the focused row or by double-clicking a row. Install a handler via
 * {@link RXTableView#setOnAction(javafx.event.EventHandler)} or
 * {@code addEventHandler(RXTableViewActionEvent.actionType(), ...)}.
 *
 * @param <S> the row item type of the owning table
 */
public class RXTableViewActionEvent<S> extends Event {

    /**
     * The single event type for row activation. Use {@link #actionType()} to obtain it
     * with the item type bound.
     */
    public static final EventType<RXTableViewActionEvent<?>> ACTION =
            new EventType<>(Event.ANY, "RX_TABLE_VIEW_ACTION");

    private final transient RXTableView<S> tableView;
    private final transient S item;
    private final int index;

    /**
     * Creates a row activation event whose source and target are the table.
     *
     * @param source the table firing the event
     * @param item   the activated row item, possibly {@code null}
     * @param index  the activated row's index in the items list
     */
    public RXTableViewActionEvent(RXTableView<S> source, S item, int index) {
        super(source, source, actionType());
        this.tableView = source;
        this.item = item;
        this.index = index;
    }

    /**
     * Returns the activation event type with the given item type bound.
     *
     * @param <S> the row item type
     * @return the {@link #ACTION} type viewed as {@code EventType<RXTableViewActionEvent<S>>}
     */
    @SuppressWarnings("unchecked")
    public static <S> EventType<RXTableViewActionEvent<S>> actionType() {
        return (EventType<RXTableViewActionEvent<S>>) (EventType<?>) ACTION;
    }

    /**
     * Returns the table that fired this event.
     *
     * @return the source table
     */
    public RXTableView<S> getTableView() {
        return tableView;
    }

    /**
     * Returns the activated row item.
     *
     * @return the row item, possibly {@code null}
     */
    public S getItem() {
        return item;
    }

    /**
     * Returns the activated row's index in the items list.
     *
     * @return the row index
     */
    public int getIndex() {
        return index;
    }
}
