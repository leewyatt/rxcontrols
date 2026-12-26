package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import javafx.scene.control.TreeItem;

/**
 * Lets the skin of a hierarchy view, which lives in another package, read its items, publish the
 * keyboard cursor, take the scroll request the view records for the next layout pass, and tell a
 * cell what to show.
 */
public final class HierarchyViewAccess {

    /**
     * What the hierarchy view class installs.
     */
    public interface Bridge {

        /**
         * Returns the shown items of a hierarchy view.
         *
         * @param view the hierarchy view
         * @param <T>  the value type of the tree items
         * @return the rows, one for each shown item, depth first
         */
        <T> TreeRows<T> rows(RXHierarchyView<T> view);

        /**
         * Sets the item holding the keyboard cursor.
         *
         * @param view the hierarchy view
         * @param item the focused item, or {@code null} for none
         * @param <T>  the value type of the tree items
         */
        <T> void setFocusedItem(RXHierarchyView<T> view, TreeItem<T> item);

        /**
         * Returns the item of the scroll request that waits for the next layout pass.
         *
         * @param view the hierarchy view
         * @param <T>  the value type of the tree items
         * @return the item, or {@code null} when no request is pending
         */
        <T> TreeItem<T> pendingScrollItemOf(RXHierarchyView<T> view);

        /**
         * Returns the alignment of the pending scroll request.
         *
         * @param view the hierarchy view
         * @return the alignment, never {@code null}
         */
        RXScrollAlignment pendingScrollAlignmentOf(RXHierarchyView<?> view);

        /**
         * Clears the pending scroll request.
         *
         * @param view the hierarchy view
         */
        void clearPendingScroll(RXHierarchyView<?> view);

        /**
         * Tells a new cell which view it belongs to.
         *
         * @param cell the cell
         * @param view the hierarchy view
         * @param <T>  the value type of the tree items
         */
        <T> void attach(RXHierarchyCell<T> cell, RXHierarchyView<T> view);

        /**
         * Tells a cell where its item is among the shown ones.
         *
         * @param cell     the cell
         * @param index    the index of the item, or {@code -1} once it is not shown anymore
         * @param branch   whether the item has children
         * @param expanded whether the children are shown
         */
        void place(RXHierarchyCell<?> cell, int index, boolean branch, boolean expanded);

        /**
         * Shows an item in a cell, or the new value of the one it shows already.
         *
         * @param cell the cell
         * @param item the item, or {@code null} to empty the cell
         * @param <T>  the value type of the tree items
         */
        <T> void show(RXHierarchyCell<T> cell, TreeItem<T> item);
    }

    private static Bridge bridge;

    private HierarchyViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the hierarchy view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the shown items of a hierarchy view.
     *
     * @param view the hierarchy view
     * @param <T>  the value type of the tree items
     * @return the rows, one for each shown item, depth first
     */
    public static <T> TreeRows<T> rows(RXHierarchyView<T> view) {
        return bridge.rows(view);
    }

    /**
     * Sets the item holding the keyboard cursor.
     *
     * @param view the hierarchy view
     * @param item the focused item, or {@code null} for none
     * @param <T>  the value type of the tree items
     */
    public static <T> void setFocusedItem(RXHierarchyView<T> view, TreeItem<T> item) {
        bridge.setFocusedItem(view, item);
    }

    /**
     * Returns the item of the scroll request that waits for the next layout pass.
     *
     * @param view the hierarchy view
     * @param <T>  the value type of the tree items
     * @return the item, or {@code null} when no request is pending
     */
    public static <T> TreeItem<T> pendingScrollItemOf(RXHierarchyView<T> view) {
        return bridge.pendingScrollItemOf(view);
    }

    /**
     * Returns where the pending scroll request places its item.
     *
     * @param view the hierarchy view
     * @return the alignment, never {@code null}
     */
    public static RXScrollAlignment pendingScrollAlignmentOf(RXHierarchyView<?> view) {
        return bridge.pendingScrollAlignmentOf(view);
    }

    /**
     * Clears the pending scroll request once it has been applied.
     *
     * @param view the hierarchy view
     */
    public static void clearPendingScroll(RXHierarchyView<?> view) {
        bridge.clearPendingScroll(view);
    }

    /**
     * Tells a new cell which view it belongs to.
     *
     * @param cell the cell
     * @param view the hierarchy view
     * @param <T>  the value type of the tree items
     */
    public static <T> void attach(RXHierarchyCell<T> cell, RXHierarchyView<T> view) {
        bridge.attach(cell, view);
    }

    /**
     * Tells a cell where its item is among the shown ones.
     *
     * @param cell     the cell
     * @param index    the index of the item, or {@code -1} once it is not shown anymore
     * @param branch   whether the item has children
     * @param expanded whether the children are shown
     */
    public static void place(RXHierarchyCell<?> cell, int index, boolean branch, boolean expanded) {
        bridge.place(cell, index, branch, expanded);
    }

    /**
     * Shows an item in a cell, or the new value of the one it shows already.
     *
     * @param cell the cell
     * @param item the item, or {@code null} to empty the cell
     * @param <T>  the value type of the tree items
     */
    public static <T> void show(RXHierarchyCell<T> cell, TreeItem<T> item) {
        bridge.show(cell, item);
    }
}
