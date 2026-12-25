package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXTreeView;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.control.TreeItem;

/**
 * Event fired when an item is activated in an {@link RXTreeView} — by pressing
 * {@code Enter} on the focused row or double-clicking it. Install a handler via
 * {@link RXTreeView#setOnAction(javafx.event.EventHandler)} or
 * {@code addEventHandler(RXTreeViewActionEvent.actionType(), ...)}.
 *
 * @param <T> the value type of the tree items
 */
public class RXTreeViewActionEvent<T> extends Event {

    /**
     * The single event type for item activation. Use {@link #actionType()} to
     * obtain it with the value type bound.
     */
    public static final EventType<RXTreeViewActionEvent<?>> ACTION = new EventType<>(Event.ANY, "RX_TREE_VIEW_ACTION");

    private final transient RXTreeView<T> treeView;
    private final transient TreeItem<T> treeItem;

    /**
     * Creates an activation event whose source and target are the tree view.
     *
     * @param source   the tree view firing the event
     * @param treeItem the activated item
     */
    public RXTreeViewActionEvent(RXTreeView<T> source, TreeItem<T> treeItem) {
        super(source, source, actionType());
        this.treeView = source;
        this.treeItem = treeItem;
    }

    /**
     * Returns the activation event type with the given value type bound.
     *
     * @param <T> the value type of the tree items
     * @return the {@link #ACTION} type viewed as {@code EventType<RXTreeViewActionEvent<T>>}
     */
    @SuppressWarnings("unchecked")
    public static <T> EventType<RXTreeViewActionEvent<T>> actionType() {
        return (EventType<RXTreeViewActionEvent<T>>) (EventType<?>) ACTION;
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
     * Returns the activated item.
     *
     * @return the activated item
     */
    public TreeItem<T> getTreeItem() {
        return treeItem;
    }
}
