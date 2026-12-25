package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.internal.tree.TreeMoves;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import javafx.scene.control.TreeItem;

/**
 * Lets the skin and the cells of a tree view, some of which live in another package, read
 * its rows and make its moves, publish the keyboard cursor and take the scroll request the
 * view records for the next layout pass.
 */
public final class TreeViewAccess {

    /**
     * What the tree view class installs.
     */
    public interface Bridge {

        /**
         * Returns the rows of a tree view.
         *
         * @param view the tree view
         * @param <T>  the value type of the tree items
         * @return the rows
         */
        <T> TreeRows<T> rows(RXTreeView<T> view);

        /**
         * Returns the moves of the items of a tree view.
         *
         * @param view the tree view
         * @param <T>  the value type of the tree items
         * @return the moves
         */
        <T> TreeMoves<T> moves(RXTreeView<T> view);

        /**
         * Sets the item holding the keyboard cursor.
         *
         * @param view the tree view
         * @param item the focused item, or {@code null} for none
         * @param <T>  the value type of the tree items
         */
        <T> void setFocusedItem(RXTreeView<T> view, TreeItem<T> item);

        /**
         * Returns the item of the scroll request that waits for the next layout pass.
         *
         * @param view the tree view
         * @param <T>  the value type of the tree items
         * @return the item, or {@code null} when no request is pending
         */
        <T> TreeItem<T> pendingScrollItemOf(RXTreeView<T> view);

        /**
         * Returns the alignment of the pending scroll request.
         *
         * @param view the tree view
         * @return the alignment, never {@code null}
         */
        RXScrollAlignment pendingScrollAlignmentOf(RXTreeView<?> view);

        /**
         * Clears the pending scroll request.
         *
         * @param view the tree view
         */
        void clearPendingScroll(RXTreeView<?> view);
    }

    private static Bridge bridge;

    private TreeViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the tree view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the rows of a tree view.
     *
     * @param view the tree view
     * @param <T>  the value type of the tree items
     * @return the rows
     */
    public static <T> TreeRows<T> rows(RXTreeView<T> view) {
        return bridge.rows(view);
    }

    /**
     * Returns the moves of the items of a tree view.
     *
     * @param view the tree view
     * @param <T>  the value type of the tree items
     * @return the moves
     */
    public static <T> TreeMoves<T> moves(RXTreeView<T> view) {
        return bridge.moves(view);
    }

    /**
     * Sets the item holding the keyboard cursor.
     *
     * @param view the tree view
     * @param item the focused item, or {@code null} for none
     * @param <T>  the value type of the tree items
     */
    public static <T> void setFocusedItem(RXTreeView<T> view, TreeItem<T> item) {
        bridge.setFocusedItem(view, item);
    }

    /**
     * Returns the item of the scroll request that waits for the next layout pass.
     *
     * @param view the tree view
     * @param <T>  the value type of the tree items
     * @return the item, or {@code null} when no request is pending
     */
    public static <T> TreeItem<T> pendingScrollItemOf(RXTreeView<T> view) {
        return bridge.pendingScrollItemOf(view);
    }

    /**
     * Returns where the pending scroll request places its item.
     *
     * @param view the tree view
     * @return the alignment, never {@code null}
     */
    public static RXScrollAlignment pendingScrollAlignmentOf(RXTreeView<?> view) {
        return bridge.pendingScrollAlignmentOf(view);
    }

    /**
     * Clears the pending scroll request once it has been applied.
     *
     * @param view the tree view
     */
    public static void clearPendingScroll(RXTreeView<?> view) {
        bridge.clearPendingScroll(view);
    }
}
