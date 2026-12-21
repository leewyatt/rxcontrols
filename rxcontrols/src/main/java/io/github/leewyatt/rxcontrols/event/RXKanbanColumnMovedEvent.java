package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import javafx.event.Event;
import javafx.event.EventType;

import java.io.Serializable;

/**
 * Event fired when a column is reordered in an {@link RXKanbanView} by dragging
 * its header. Fired <em>before</em> the built-in reorder and vetoable via
 * {@link #consume()}, also in a handler on a parent of the kanban view, which gets a
 * copy of the event: consuming any copy consumes them all. When not consumed the
 * control commits the new order, in which the moved column sits at
 * {@link #getToIndex() toIndex}.
 *
 * <p>Only the <em>visible</em> columns are reordered; hidden columns stay pinned to
 * their absolute slots. A consumer that reproduces the move on its own model should
 * therefore rebuild the order by that rule (reorder the visible columns, keep hidden
 * ones in place) rather than assuming a single-element remove/insert — the two differ
 * once a hidden column sits between the source and the target.
 *
 * @param <T> the card type of the owning kanban view
 */
public class RXKanbanColumnMovedEvent<T> extends Event {

    /**
     * The single event type for a column move. Use {@link #columnMovedType()} to
     * obtain it with the card type bound.
     */
    public static final EventType<RXKanbanColumnMovedEvent<?>> COLUMN_MOVED =
            new EventType<>(Event.ANY, "RX_KANBAN_COLUMN_MOVED");

    private final transient RXKanbanView<T> kanbanView;
    /** Index of the column before the move. */
    private final int fromIndex;
    /** Index of the column after the move. */
    private final int toIndex;
    private final transient RXKanbanColumn<T> column;
    /**
     * Consumption state shared by the copies JavaFX makes for the handlers of each
     * parent, so a consume on the way up counts for the kanban view too.
     */
    private final Consumption consumption = new Consumption();

    /**
     * Creates a column move event whose source and target are the kanban view.
     *
     * @param source    the kanban view firing the event
     * @param fromIndex the column's current index
     * @param toIndex   the column's target index
     * @param column    the column being moved
     */
    public RXKanbanColumnMovedEvent(RXKanbanView<T> source, int fromIndex, int toIndex, RXKanbanColumn<T> column) {
        super(source, source, columnMovedType());
        this.kanbanView = source;
        this.fromIndex = fromIndex;
        this.toIndex = toIndex;
        this.column = column;
    }

    /**
     * Returns the column move event type with the given card type bound.
     *
     * @param <T> the card type
     * @return the {@link #COLUMN_MOVED} type viewed as {@code EventType<RXKanbanColumnMovedEvent<T>>}
     */
    @SuppressWarnings("unchecked")
    public static <T> EventType<RXKanbanColumnMovedEvent<T>> columnMovedType() {
        return (EventType<RXKanbanColumnMovedEvent<T>>) (EventType<?>) COLUMN_MOVED;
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
     * Returns the kanban view that fired this event.
     *
     * @return the source kanban view
     */
    public RXKanbanView<T> getKanbanView() {
        return kanbanView;
    }

    /**
     * Returns the moved column's index in {@code getColumns()} before the reorder.
     *
     * @return the source index
     */
    public int getFromIndex() {
        return fromIndex;
    }

    /**
     * Returns the moved column's index in the committed column order — its final
     * absolute position after the reorder (with hidden columns pinned to their slots).
     *
     * @return the target index
     */
    public int getToIndex() {
        return toIndex;
    }

    /**
     * Returns the column being moved.
     *
     * @return the moved column
     */
    public RXKanbanColumn<T> getColumn() {
        return column;
    }

    private static final class Consumption implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean consumed;
    }
}
