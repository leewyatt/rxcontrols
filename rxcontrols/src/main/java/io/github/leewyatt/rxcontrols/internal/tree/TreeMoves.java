package io.github.leewyatt.rxcontrols.internal.tree;

import io.github.leewyatt.rxcontrols.RXTreeView.DropPosition;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.scene.control.TreeItem;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Tells which moves of the items of a tree are possible, and makes them. Every move has a number,
 * and the last one made of each item is remembered: an answer that comes late never overrides
 * what was done with the item since.
 *
 * @param <T> the value type of the tree items
 */
public final class TreeMoves<T> {

    // The parts of a row that stand for the place before and behind it.
    private static final double EDGE_SHARE = 0.25;

    private final TreeRows<T> rows;
    private final Consumer<ItemMove<T>> onMoved;
    // Weak: an item that is gone takes its number along.
    private final Map<TreeItem<T>, Long> lastMoves = new WeakHashMap<>();
    private long lastNumber;
    private Predicate<ItemMove<T>> validator;

    /**
     * Creates the moves of a tree.
     *
     * @param rows    the rows of the tree
     * @param onMoved told about every move that was proposed and then made
     */
    public TreeMoves(TreeRows<T> rows, Consumer<ItemMove<T>> onMoved) {
        this.rows = rows;
        this.onMoved = onMoved;
    }

    /**
     * Sets what decides about the moves that are possible otherwise.
     *
     * @param validator the validator, or {@code null} to allow all of them
     */
    public void setValidator(Predicate<ItemMove<T>> validator) {
        this.validator = validator;
    }

    // ==================== Proposing ====================

    /**
     * Returns the move that puts an item somewhere, without making it.
     *
     * @param item     an item of the tree
     * @param target   the item to go next to or into
     * @param position where to go, seen from the target
     * @return the move, or {@code null} if it is not possible or not allowed
     */
    public ItemMove<T> propose(TreeItem<T> item, TreeItem<T> target, DropPosition position) {
        boolean inside = position == DropPosition.INSIDE;
        if (!rows.isInTree(target) || !inside && rows.isRoot(target) || inside && !rows.loads().mayHaveChildren(target)
                || !isPossible(item, inside ? target : target.getParent())) {
            return null;
        }
        ItemMove<T> move = new TreeMove<>(this, ++lastNumber, item, target, position);
        return validator == null || validator.test(move) ? move : null;
    }

    /**
     * Returns the move a drop on a row stands for. Below an open branch and below the last child
     * of one or more branches the line between two rows stands for several places; the level
     * tells which one.
     *
     * @param item   an item of the tree
     * @param row    the index of the row; behind the last row it is the end of the root
     * @param height the height in the row, from {@code 0} at its top to {@code 1}
     * @param level  the depth the horizontal position stands for
     * @return the move, or {@code null} if nothing can be dropped there or the item is there already
     */
    public ItemMove<T> proposeAt(TreeItem<T> item, int row, double height, int level) {
        ItemMove<T> move = row >= rows.size() ? propose(item, rows.root(), DropPosition.INSIDE)
                : proposeOn(item, rows.get(row), height, level);
        boolean same = move != null && move.getNewParent() == item.getParent()
                && move.getIndex() == item.getParent().getChildren().indexOf(item);
        return same ? null : move;
    }

    private ItemMove<T> proposeOn(TreeItem<T> item, TreeRow<T> row, double height, int level) {
        if (!row.isItem()) {
            return null;
        }
        TreeItem<T> target = row.item();
        if (isOnRow(height)) {
            ItemMove<T> inside = propose(item, target, DropPosition.INSIDE);
            if (inside != null) {
                return inside;
            }
        }
        if (height < 0.5) {
            return propose(item, target, DropPosition.BEFORE);
        }
        TreeRow<T> next = rows.get(row.index() + 1);
        if (next != null && next.depth() > row.depth()) {
            // The line below an open branch is the one above its first child.
            return next.isItem() ? propose(item, next.item(), DropPosition.BEFORE)
                    : propose(item, target, DropPosition.INSIDE);
        }
        int lowest = Math.max(level, next == null ? rows.depthBelow(rows.root()) : next.depth());
        for (int depth = row.depth(); depth > lowest; depth--) {
            target = target.getParent();
        }
        return propose(item, target, DropPosition.AFTER);
    }

    /**
     * Returns whether a height stands for a row itself and not for the place before or behind it.
     *
     * @param height the height in the row, from {@code 0} at its top to {@code 1}
     * @return {@code true} in the middle of the row
     */
    public static boolean isOnRow(double height) {
        return height >= EDGE_SHARE && height <= 1.0 - EDGE_SHARE;
    }

    /** Whether an item may get another parent, or another place below its own one. */
    boolean isPossible(TreeItem<T> item, TreeItem<T> parent) {
        return !rows.isRoot(item) && rows.isInTree(item) && rows.isInTree(parent) && !isAtOrBelow(parent, item)
                && rows.loads().allowsMove(item.getParent(), parent);
    }

    /** Whether an item may go back to the parent it was moved from. */
    boolean isReturnPossible(TreeItem<T> item, TreeItem<T> oldParent) {
        TreeItem<T> parent = item.getParent();
        return rows.isInTree(parent) && rows.isInTree(oldParent) && !isAtOrBelow(oldParent, item)
                && rows.loads().allowsReturn(parent, oldParent);
    }

    /**
     * Returns whether an item is another one or below it.
     *
     * @param item     the item
     * @param ancestor the item to look for on the way up
     * @param <T>      the value type of the tree items
     * @return {@code true} if it is found
     */
    public static <T> boolean isAtOrBelow(TreeItem<T> item, TreeItem<T> ancestor) {
        TreeItem<T> up = item;
        while (up != null && up != ancestor) {
            up = up.getParent();
        }
        return up != null;
    }

    boolean hasMore(TreeItem<T> item) {
        return rows.loads().hasMore(item);
    }

    // ==================== Making ====================

    /**
     * Moves an item for the application, which is neither asked nor told.
     *
     * @param item   the item
     * @param parent the new parent
     * @param index  the index among the children of the parent once the item has left its old
     *               place; one that is out of range stands for the nearest end
     * @return {@code true} if the item was moved, {@code false} if that is not possible or it is
     *         there already
     */
    public boolean move(TreeItem<T> item, TreeItem<T> parent, int index) {
        if (!isPossible(item, parent)) {
            return false;
        }
        int current = parent.getChildren().indexOf(item);
        int last = parent.getChildren().size() - (current < 0 ? 0 : 1);
        int target = RXMath.clamp(index, 0, last);
        if (target == current) {
            return false;
        }
        make(item, parent, target, ++lastNumber);
        return true;
    }

    /** Moves an item and remembers that move as its last one. */
    void make(TreeItem<T> item, TreeItem<T> parent, int index, long number) {
        lastMoves.put(item, number);
        rows.move(item, parent, index);
    }

    long lastMoveOf(TreeItem<T> item) {
        return lastMoves.getOrDefault(item, 0L);
    }

    void tellMoved(ItemMove<T> move) {
        onMoved.accept(move);
    }
}
