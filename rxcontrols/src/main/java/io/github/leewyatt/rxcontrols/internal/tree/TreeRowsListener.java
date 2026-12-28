package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.scene.control.TreeItem;

/**
 * Told about the changes of the {@link TreeRows}.
 *
 * @param <T> the value type of the tree items
 */
public interface TreeRowsListener<T> {

    /**
     * Children were removed from an item, but the rows still show them. This is the only
     * moment to ask for the {@linkplain TreeRows#successorOf successor} of a removed item.
     *
     * @param parent the item the children were removed from
     */
    default void childrenRemoved(TreeItem<T> parent) {
    }

    /**
     * An item is about to be moved, but the rows still show it where it was. One
     * {@link #rowsChanged} follows once it is in its new place.
     *
     * @param item the item
     */
    default void itemMoves(TreeItem<T> item) {
    }

    /**
     * A branch was opened or closed, and the rows show that already. The {@link #rowsChanged}
     * for it follows.
     *
     * @param branch the branch
     * @param change the number of rows that came, negative for rows that went
     */
    default void branchToggled(TreeItem<T> branch, int change) {
    }

    /**
     * The rows changed.
     *
     * @param changedBranch the item whose children or state changed them, or {@code null}
     *                      when the tree is shown anew
     */
    default void rowsChanged(TreeItem<T> changedBranch) {
    }

    /**
     * The value or the graphic of a shown item changed; the rows are the same.
     *
     * @param item the item, or {@code null} if it may be any of them
     */
    default void itemChanged(TreeItem<T> item) {
    }
}
