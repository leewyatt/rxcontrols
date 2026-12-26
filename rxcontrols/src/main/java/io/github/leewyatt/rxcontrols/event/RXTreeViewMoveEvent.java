package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXTreeView;
import javafx.event.Event;
import javafx.event.EventType;

/**
 * Event of an {@link RXTreeView} about a move of one of its items by the user, or about one that
 * {@linkplain RXTreeView.ItemMove#apply() was applied} later.
 *
 * <p>A {@link #MOVE_REQUEST} comes before the move. Consuming it, on the view or on any parent of
 * it, leaves the item where it is: {@link #isConsumed()} reports a consumption made on any
 * dispatched copy. The application can keep the {@linkplain #getMove() move} and apply it once it
 * is confirmed. {@link #MOVED} comes after the move. It cannot be vetoed anymore, but the move can
 * be {@linkplain RXTreeView.ItemMove#undo() undone}.</p>
 *
 * @param <T> the value type of the tree items
 */
public class RXTreeViewMoveEvent<T> extends Event {

    /**
     * Common supertype of the move events. Use {@link #anyType()} to obtain it with the value
     * type bound.
     */
    public static final EventType<RXTreeViewMoveEvent<?>> ANY = new EventType<>(Event.ANY, "RX_TREE_VIEW_MOVE");

    /**
     * An item is about to be moved; consuming the event prevents it. Use
     * {@link #moveRequestType()} to obtain the type with the value type bound.
     */
    public static final EventType<RXTreeViewMoveEvent<?>> MOVE_REQUEST =
            new EventType<>(ANY, "RX_TREE_VIEW_MOVE_REQUEST");

    /**
     * An item was moved. Use {@link #movedType()} to obtain the type with the value type bound.
     */
    public static final EventType<RXTreeViewMoveEvent<?>> MOVED = new EventType<>(ANY, "RX_TREE_VIEW_MOVED");

    private final transient RXTreeView<T> treeView;
    private final transient RXTreeView.ItemMove<T> move;
    // Shared by every dispatched copy (Event.copyFor clones shallowly), so the view can tell
    // after dispatch whether any handler consumed the request; the copies' own consumed flags
    // never reach the original event.
    private final transient boolean[] consumedFlag = new boolean[1];

    /**
     * Creates a move event whose source and target are the tree view.
     *
     * @param eventType {@link #moveRequestType()} or {@link #movedType()}
     * @param source    the tree view firing the event
     * @param move      the move
     */
    public RXTreeViewMoveEvent(EventType<RXTreeViewMoveEvent<T>> eventType, RXTreeView<T> source,
                               RXTreeView.ItemMove<T> move) {
        super(source, source, eventType);
        this.treeView = source;
        this.move = move;
    }

    /**
     * Returns the common supertype with the given value type bound.
     *
     * @param <T> the value type of the tree items
     * @return the {@link #ANY} type viewed as {@code EventType<RXTreeViewMoveEvent<T>>}
     */
    public static <T> EventType<RXTreeViewMoveEvent<T>> anyType() {
        return bound(ANY);
    }

    /**
     * Returns the request event type with the given value type bound.
     *
     * @param <T> the value type of the tree items
     * @return the {@link #MOVE_REQUEST} type viewed as {@code EventType<RXTreeViewMoveEvent<T>>}
     */
    public static <T> EventType<RXTreeViewMoveEvent<T>> moveRequestType() {
        return bound(MOVE_REQUEST);
    }

    /**
     * Returns the event type of a move that was made with the given value type bound.
     *
     * @param <T> the value type of the tree items
     * @return the {@link #MOVED} type viewed as {@code EventType<RXTreeViewMoveEvent<T>>}
     */
    public static <T> EventType<RXTreeViewMoveEvent<T>> movedType() {
        return bound(MOVED);
    }

    @SuppressWarnings("unchecked")
    private static <T> EventType<RXTreeViewMoveEvent<T>> bound(EventType<RXTreeViewMoveEvent<?>> type) {
        return (EventType<RXTreeViewMoveEvent<T>>) (EventType<?>) type;
    }

    /**
     * Returns the tree view that fired this event.
     *
     * @return the source tree view
     */
    public RXTreeView<T> getTreeView() {
        return treeView;
    }

    /**
     * Returns the move. It stays valid after the event, to be applied or undone later.
     *
     * @return the move
     */
    public RXTreeView.ItemMove<T> getMove() {
        return move;
    }

    /**
     * Marks this event as consumed, which vetoes a requested move.
     */
    @Override
    public void consume() {
        super.consume();
        if (consumedFlag != null) {
            consumedFlag[0] = true;
        }
    }

    /**
     * Returns whether this event, or any copy of it dispatched to a handler, was consumed.
     *
     * @return {@code true} if consumed
     */
    @Override
    public boolean isConsumed() {
        return super.isConsumed() || consumedFlag != null && consumedFlag[0];
    }
}
