package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.event.Event;
import javafx.event.EventType;

/**
 * Event of a cell edit in an {@link RXTableView}: an edit started, was committed or was
 * cancelled. The handler of the cell's column receives it first
 * ({@link RXTableColumn#onEditStartProperty() onEditStart},
 * {@link RXTableColumn#onEditCommitProperty() onEditCommit},
 * {@link RXTableColumn#onEditCancelProperty() onEditCancel}); it is then fired on the
 * table, so {@code table.addEventHandler(RXTableCellEditEvent.EDIT_COMMIT, ...)} hears
 * the edits of every column, after the column's handler has stored the value.
 *
 * @param <S> the row item type of the owning table
 * @param <T> the cell value type of the column
 */
public class RXTableCellEditEvent<S, T> extends Event {

    /**
     * Common supertype of all cell edit event types.
     */
    public static final EventType<RXTableCellEditEvent<?, ?>> ANY =
            new EventType<>(Event.ANY, "RX_TABLE_CELL_EDIT");

    /**
     * An edit started.
     */
    public static final EventType<RXTableCellEditEvent<?, ?>> EDIT_START =
            new EventType<>(ANY, "RX_TABLE_CELL_EDIT_START");

    /**
     * An edit was committed; {@link #getNewValue()} is the value to store.
     */
    public static final EventType<RXTableCellEditEvent<?, ?>> EDIT_COMMIT =
            new EventType<>(ANY, "RX_TABLE_CELL_EDIT_COMMIT");

    /**
     * An edit was cancelled.
     */
    public static final EventType<RXTableCellEditEvent<?, ?>> EDIT_CANCEL =
            new EventType<>(ANY, "RX_TABLE_CELL_EDIT_CANCEL");

    private final transient RXTableView<S> tableView;
    private final transient RXTableColumn<S, T> tableColumn;
    private final int index;
    private final transient S rowValue;
    private final transient T oldValue;
    private final transient T newValue;

    /**
     * Creates a cell edit event whose source and target are the table.
     *
     * @param source      the table
     * @param tableColumn the column of the edited cell
     * @param eventType   the event type
     * @param index       the row index of the edited cell
     * @param rowValue    the row item of the edited cell
     * @param oldValue    the cell value before the edit
     * @param newValue    the committed value; {@code null} for the other event types
     */
    public RXTableCellEditEvent(RXTableView<S> source, RXTableColumn<S, T> tableColumn,
                                EventType<? extends RXTableCellEditEvent<?, ?>> eventType, int index, S rowValue,
                                T oldValue, T newValue) {
        super(source, source, eventType);
        this.tableView = source;
        this.tableColumn = tableColumn;
        this.index = index;
        this.rowValue = rowValue;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    /**
     * Returns the table of the edited cell.
     *
     * @return the table
     */
    public RXTableView<S> getTableView() {
        return tableView;
    }

    /**
     * Returns the column of the edited cell.
     *
     * @return the column
     */
    public RXTableColumn<S, T> getTableColumn() {
        return tableColumn;
    }

    /**
     * Returns the row index of the edited cell at the time of the event.
     *
     * @return the row index, or {@code -1} when a listener of
     * {@link RXTableView#editingCellProperty()} has taken the row item out of the items
     */
    public int getIndex() {
        return index;
    }

    /**
     * Returns the row item of the edited cell. Write a committed value to this item, not
     * to the item at {@link #getIndex()}: an earlier handler may have changed the items.
     *
     * @return the row item
     */
    public S getRowValue() {
        return rowValue;
    }

    /**
     * Returns the value the cell showed before the edit.
     *
     * @return the old value
     */
    public T getOldValue() {
        return oldValue;
    }

    /**
     * Returns the committed value.
     *
     * @return the new value; {@code null} unless the type is {@link #EDIT_COMMIT}
     */
    public T getNewValue() {
        return newValue;
    }
}
