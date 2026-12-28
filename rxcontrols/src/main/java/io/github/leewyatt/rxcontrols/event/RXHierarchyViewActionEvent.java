package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXHierarchyView;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.control.TreeItem;

/**
 * Event fired when a card of an {@link RXHierarchyView} is activated — by pressing
 * {@code Enter} on the focused card or double-clicking it. Install a handler via
 * {@link RXHierarchyView#setOnAction(javafx.event.EventHandler)} or
 * {@code addEventHandler(RXHierarchyViewActionEvent.actionType(), ...)}.
 *
 * @param <T> the value type of the tree items
 */
public class RXHierarchyViewActionEvent<T> extends Event {

    /**
     * The single event type for the activation of a card. Use {@link #actionType()} to
     * obtain it with the value type bound.
     */
    public static final EventType<RXHierarchyViewActionEvent<?>> ACTION =
            new EventType<>(Event.ANY, "RX_HIERARCHY_VIEW_ACTION");

    private final transient RXHierarchyView<T> hierarchyView;
    private final transient TreeItem<T> treeItem;

    /**
     * Creates an activation event whose source and target are the hierarchy view.
     *
     * @param source   the hierarchy view firing the event
     * @param treeItem the activated item
     */
    public RXHierarchyViewActionEvent(RXHierarchyView<T> source, TreeItem<T> treeItem) {
        super(source, source, actionType());
        this.hierarchyView = source;
        this.treeItem = treeItem;
    }

    /**
     * Returns the activation event type with the given value type bound.
     *
     * @param <T> the value type of the tree items
     * @return the {@link #ACTION} type viewed as {@code EventType<RXHierarchyViewActionEvent<T>>}
     */
    @SuppressWarnings("unchecked")
    public static <T> EventType<RXHierarchyViewActionEvent<T>> actionType() {
        return (EventType<RXHierarchyViewActionEvent<T>>) (EventType<?>) ACTION;
    }

    /**
     * Returns the hierarchy view that fired this event.
     *
     * @return the source hierarchy view
     */
    public RXHierarchyView<T> getHierarchyView() {
        return hierarchyView;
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
