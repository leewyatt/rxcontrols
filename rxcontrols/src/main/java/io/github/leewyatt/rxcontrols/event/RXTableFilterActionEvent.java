package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;

/**
 * Event fired when the filter button in a column header of an {@link RXTableView} is
 * clicked. The table has no filter of its own: the application shows its filter, for
 * example in a popover anchored to {@link #getAnchor()}, and marks the column with
 * {@link RXTableColumn#setFiltered(boolean)} while the filter applies. Install a handler
 * via {@link RXTableView#setOnFilterAction(javafx.event.EventHandler)} or
 * {@code addEventHandler(RXTableFilterActionEvent.filterActionType(), ...)}.
 *
 * @param <S> the row item type of the owning table
 */
public class RXTableFilterActionEvent<S> extends Event {

    /**
     * The single event type for a click on a filter button. Use
     * {@link #filterActionType()} to obtain it with the item type bound.
     */
    public static final EventType<RXTableFilterActionEvent<?>> FILTER_ACTION =
            new EventType<>(Event.ANY, "RX_TABLE_FILTER_ACTION");

    private final transient RXTableView<S> tableView;
    private final transient RXTableColumn<S, ?> column;
    private final transient Node anchor;

    /**
     * Creates a filter action event whose source and target are the table.
     *
     * @param source the table firing the event
     * @param column the column whose filter button was clicked
     * @param anchor the clicked filter button
     */
    public RXTableFilterActionEvent(RXTableView<S> source, RXTableColumn<S, ?> column, Node anchor) {
        super(source, source, filterActionType());
        this.tableView = source;
        this.column = column;
        this.anchor = anchor;
    }

    /**
     * Returns the filter action event type with the given item type bound.
     *
     * @param <S> the row item type
     * @return the {@link #FILTER_ACTION} type viewed as
     *         {@code EventType<RXTableFilterActionEvent<S>>}
     */
    @SuppressWarnings("unchecked")
    public static <S> EventType<RXTableFilterActionEvent<S>> filterActionType() {
        return (EventType<RXTableFilterActionEvent<S>>) (EventType<?>) FILTER_ACTION;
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
     * Returns the column whose filter button was clicked.
     *
     * @return the column
     */
    public RXTableColumn<S, ?> getColumn() {
        return column;
    }

    /**
     * Returns the clicked filter button, to anchor a popup to. It belongs to the table's
     * skin: position things against it, but do not change it.
     *
     * @return the filter button
     */
    public Node getAnchor() {
        return anchor;
    }
}
