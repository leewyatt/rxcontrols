package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.scene.control.TreeItem;

/**
 * One shown row of a tree.
 *
 * @param <T> the value type of the tree items
 */
public final class TreeRow<T> {

    private final TreeItem<T> item;
    private final int depth;
    private int index;

    /**
     * Creates a row that has no place yet.
     *
     * @param item  the item the row shows
     * @param depth how many shown ancestors the item has
     */
    TreeRow(TreeItem<T> item, int depth) {
        this.item = item;
        this.depth = depth;
    }

    /**
     * Returns the item this row shows.
     *
     * @return the item, never {@code null}
     */
    public TreeItem<T> item() {
        return item;
    }

    /**
     * Returns the depth of the row, {@code 0} for the topmost level that is shown.
     *
     * @return the depth
     */
    public int depth() {
        return depth;
    }

    /**
     * Returns the current place of this row among all rows.
     *
     * @return the row index
     */
    public int index() {
        return index;
    }

    void setIndex(int index) {
        this.index = index;
    }
}
