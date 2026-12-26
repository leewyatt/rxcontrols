package io.github.leewyatt.rxcontrols.internal.tree;

import io.github.leewyatt.rxcontrols.RXTreeView.DropPosition;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import javafx.scene.control.TreeItem;

import java.util.ArrayList;
import java.util.List;

/**
 * One move of one item. Both places are kept as neighbours and not as numbers: a neighbour still
 * says where the place is after other items were added, removed or loaded.
 *
 * @param <T> the value type of the tree items
 */
final class TreeMove<T> implements ItemMove<T> {

    private final TreeMoves<T> moves;
    private final long number;
    private final TreeItem<T> item;
    private final TreeItem<T> target;
    private final DropPosition position;
    // Kept, as the target may be moved elsewhere later.
    private final TreeItem<T> newParent;

    private TreeItem<T> oldParent;
    private TreeItem<T> oldPrevious;
    private TreeItem<T> oldNext;
    // The last move of the item before this one was made.
    private long numberBefore;
    private boolean made;
    // Whether the new parent had more children when the item was put behind those it has.
    private boolean endUnknown;

    TreeMove(TreeMoves<T> moves, long number, TreeItem<T> item, TreeItem<T> target, DropPosition position) {
        this.moves = moves;
        this.number = number;
        this.item = item;
        this.target = target;
        this.position = position;
        this.newParent = position == DropPosition.INSIDE ? target : target.getParent();
        noteOldPlace();
    }

    private void noteOldPlace() {
        oldParent = item.getParent();
        oldPrevious = item.previousSibling();
        oldNext = item.nextSibling();
        numberBefore = moves.lastMoveOf(item);
    }

    /** {@inheritDoc} */
    @Override
    public TreeItem<T> getItem() {
        return item;
    }

    /** {@inheritDoc} */
    @Override
    public TreeItem<T> getOldParent() {
        return oldParent;
    }

    /** {@inheritDoc} */
    @Override
    public TreeItem<T> getNewParent() {
        return newParent;
    }

    /** {@inheritDoc} */
    @Override
    public TreeItem<T> getTarget() {
        return target;
    }

    /** {@inheritDoc} */
    @Override
    public DropPosition getPosition() {
        return position;
    }

    /** {@inheritDoc} */
    @Override
    public int getIndex() {
        List<TreeItem<T>> siblings = newParent.getChildren();
        int own = siblings.indexOf(item);
        if (made) {
            return own;
        }
        int index = siblings.size();
        if (position != DropPosition.INSIDE) {
            int beside = siblings.indexOf(target);
            if (beside < 0) {
                return -1;
            }
            index = position == DropPosition.AFTER ? beside + 1 : beside;
        }
        return own >= 0 && own < index ? index - 1 : index;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isIndexFinal() {
        return !(made ? endUnknown : isEndUnknown());
    }

    private boolean isEndUnknown() {
        return position == DropPosition.INSIDE && moves.hasMore(newParent);
    }

    /** {@inheritDoc} */
    @Override
    public boolean apply() {
        if (moves.lastMoveOf(item) >= number || !moves.isPossible(item, newParent)
                || position != DropPosition.INSIDE && target.getParent() != newParent) {
            return false;
        }
        // An earlier move may have been made since this one was asked for.
        noteOldPlace();
        int index = getIndex();
        endUnknown = isEndUnknown();
        made = true;
        moves.make(item, newParent, index, number);
        moves.tellMoved(this);
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean undo() {
        if (!made || moves.lastMoveOf(item) != number || item.getParent() != newParent
                || !moves.isReturnPossible(item, oldParent)) {
            return false;
        }
        made = false;
        moves.make(item, oldParent, oldIndex(), numberBefore);
        return true;
    }

    // Next to an old neighbour, wherever that is now; without any, at the end it was closer to.
    private int oldIndex() {
        List<TreeItem<T>> siblings = new ArrayList<>(oldParent.getChildren());
        siblings.remove(item);
        int previous = siblings.indexOf(oldPrevious);
        if (previous >= 0) {
            return previous + 1;
        }
        int next = siblings.indexOf(oldNext);
        if (next >= 0) {
            return next;
        }
        return oldPrevious == null ? 0 : siblings.size();
    }
}
