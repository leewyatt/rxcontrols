package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.scene.control.TreeItem;

/**
 * One shown row of a tree: an item, or the status row that closes an open branch while
 * children of it are still to come.
 *
 * @param <T> the value type of the tree items
 */
public final class TreeRow<T> {

    /**
     * What a row shows.
     */
    public enum Kind {

        /** An item of the tree. */
        ITEM,

        /** Children of the branch are on their way. */
        LOADING,

        /** The last request for children failed and can be repeated. */
        FAILED,

        /** More children can be asked for. */
        MORE
    }

    private final Kind kind;
    private final TreeItem<T> item;
    private final int depth;
    private int index;

    /**
     * Creates a row that has no place yet.
     *
     * @param kind  what the row shows
     * @param item  the item the row shows, or the branch a status row belongs to
     * @param depth how many shown ancestors the row has
     */
    TreeRow(Kind kind, TreeItem<T> item, int depth) {
        this.kind = kind;
        this.item = item;
        this.depth = depth;
    }

    /**
     * Returns what this row shows.
     *
     * @return the kind
     */
    public Kind kind() {
        return kind;
    }

    /**
     * Returns whether this row shows an item and is no status row.
     *
     * @return {@code true} for an item
     */
    public boolean isItem() {
        return kind == Kind.ITEM;
    }

    /**
     * Returns the item this row shows, or the branch this status row belongs to.
     *
     * @return the item, never {@code null}
     */
    public TreeItem<T> item() {
        return item;
    }

    /**
     * Returns the depth of the row, {@code 0} for the topmost level that is shown. A status
     * row is as deep as the children of its branch.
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
