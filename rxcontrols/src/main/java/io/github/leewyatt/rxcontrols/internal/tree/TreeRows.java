package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.event.WeakEventHandler;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeItem.TreeModificationEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The shown rows of a tree of {@link TreeItem}s, in order, with the row of each shown item.
 * It follows every change of the items through one weak handler on the root.
 *
 * @param <T> the value type of the tree items
 */
public final class TreeRows<T> {

    private final List<TreeRowsListener<T>> listeners = new ArrayList<>();
    private final List<TreeRow<T>> rows = new ArrayList<>();
    private final Map<TreeItem<T>, TreeRow<T>> itemRows = new IdentityHashMap<>();

    private final EventHandler<TreeModificationEvent<T>> itemHandler = this::onItemEvent;
    // Weak: the items belong to the application and may outlive the control.
    private final WeakEventHandler<TreeModificationEvent<T>> weakItemHandler = new WeakEventHandler<>(itemHandler);

    private TreeItem<T> root;
    private boolean showRoot;
    // Whether the rows are built anew behind the current changes, so none is followed alone.
    private boolean collecting;

    // ==================== Listeners ====================

    /**
     * Adds a listener. Listeners are told in the order they were added.
     *
     * @param listener the listener
     */
    public void addListener(TreeRowsListener<T> listener) {
        listeners.add(listener);
    }

    /**
     * Removes a listener; it is not told anymore, not even about a change that others are
     * just being told about.
     *
     * @param listener the listener
     */
    public void removeListener(TreeRowsListener<T> listener) {
        listeners.remove(listener);
    }

    private void tell(Consumer<TreeRowsListener<T>> message) {
        for (TreeRowsListener<T> listener : List.copyOf(listeners)) {
            if (listeners.contains(listener)) {
                message.accept(listener);
            }
        }
    }

    // ==================== Lookup ====================

    /**
     * Returns the number of rows.
     *
     * @return the row count
     */
    public int size() {
        return rows.size();
    }

    /**
     * Returns the row at an index.
     *
     * @param index the row index
     * @return the row, or {@code null} if there is no such row
     */
    public TreeRow<T> get(int index) {
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    /**
     * Returns the row that shows an item.
     *
     * @param item the item, or {@code null}
     * @return the row, or {@code null} while the item is hidden or not in the tree
     */
    public TreeRow<T> rowOf(TreeItem<?> item) {
        return item == null ? null : itemRows.get(item);
    }

    /**
     * Returns the item the row at an index shows.
     *
     * @param index the row index
     * @return the item, or {@code null} if the row does not exist or shows no item
     */
    public TreeItem<T> itemAt(int index) {
        TreeRow<T> row = get(index);
        return row == null ? null : row.item();
    }

    /**
     * Returns the index of the row that shows an item.
     *
     * @param item the item, or {@code null}
     * @return the row index, or {@code -1} while the item is hidden or not in the tree
     */
    public int indexOf(TreeItem<?> item) {
        TreeRow<T> row = rowOf(item);
        return row == null ? -1 : row.index();
    }

    /**
     * Returns the level of a shown item below the root, whether the root is shown or not.
     *
     * @param item the item, or {@code null}
     * @return the level, {@code 0} for the root, or {@code -1} without a row
     */
    public int levelOf(TreeItem<?> item) {
        TreeRow<T> row = rowOf(item);
        return row == null ? -1 : row.depth() + (showRoot ? 0 : 1);
    }

    /**
     * Returns whether an item belongs to the tree, shown or not.
     *
     * @param item the item, or {@code null}
     * @return {@code true} if the root is the item or one of its ancestors
     */
    public boolean isInTree(TreeItem<T> item) {
        TreeItem<T> top = item;
        while (top != null && top != root) {
            top = top.getParent();
        }
        return top != null;
    }

    /**
     * Returns whether the children of an item are shown, provided the item itself is.
     *
     * @param item the item
     * @return {@code true} if the item is open
     */
    public boolean isOpen(TreeItem<T> item) {
        return isHiddenRoot(item) || item.isExpanded();
    }

    /**
     * Returns whether an item can be opened.
     *
     * @param item the item
     * @return {@code true} if the item is not a leaf
     */
    public boolean isBranch(TreeItem<T> item) {
        return !item.isLeaf();
    }

    private boolean isHiddenRoot(TreeItem<T> item) {
        return item == root && !showRoot;
    }

    /**
     * Returns the item itself if it has a row, else its nearest ancestor that has one.
     *
     * @param item the item, or {@code null}
     * @return an item with a row, or {@code null}
     */
    public TreeItem<T> nearestShown(TreeItem<T> item) {
        TreeItem<T> shown = item;
        while (shown != null && !itemRows.containsKey(shown)) {
            shown = shown.getParent();
        }
        return shown;
    }

    /**
     * Returns the item that takes the place of one that has just left the tree: the next
     * sibling, else the previous one, else the parent. Only valid while
     * {@link TreeRowsListener#childrenRemoved} runs, as it reads the rows from before the removal.
     *
     * @param item   the item that left, or an item below it
     * @param parent the item the children were removed from
     * @return the item to go to; it may have no row
     */
    public TreeItem<T> successorOf(TreeItem<T> item, TreeItem<T> parent) {
        TreeItem<T> removed = item;
        while (removed.getParent() != null) {
            removed = removed.getParent();
        }
        TreeRow<T> row = itemRows.get(removed);
        if (row == null) {
            return parent;
        }
        int next = blockEnd(row);
        while (next < rows.size() && rows.get(next).depth() == row.depth()) {
            if (isChild(rows.get(next), parent)) {
                return rows.get(next).item();
            }
            next = blockEnd(rows.get(next));
        }
        for (int i = row.index() - 1; i >= 0 && rows.get(i).depth() >= row.depth(); i--) {
            if (rows.get(i).depth() == row.depth() && isChild(rows.get(i), parent)) {
                return rows.get(i).item();
            }
        }
        return parent;
    }

    private boolean isChild(TreeRow<T> row, TreeItem<T> parent) {
        return row.item().getParent() == parent;
    }

    // ==================== Changes from outside ====================

    /**
     * Shows another tree, or the same one with or without its root.
     *
     * @param root     the root, or {@code null} for no rows
     * @param showRoot whether the root has a row; a hidden root is expanded
     */
    public void setRoot(TreeItem<T> root, boolean showRoot) {
        if (root != null && !showRoot) {
            root.setExpanded(true);
        }
        if (this.root != root) {
            if (this.root != null) {
                this.root.removeEventHandler(allEvents(), weakItemHandler);
            }
            this.root = root;
            if (root != null) {
                root.addEventHandler(allEvents(), weakItemHandler);
            }
        }
        this.showRoot = showRoot;
        rebuildAll();
    }

    /**
     * Expands or collapses an item.
     *
     * @param item the item
     * @param open {@code true} to show its children
     */
    public void setOpen(TreeItem<T> item, boolean open) {
        item.setExpanded(open);
    }

    /**
     * Expands an item and its siblings in one change of the rows.
     *
     * @param item a shown item
     */
    public void openWithSiblings(TreeItem<T> item) {
        TreeItem<T> parent = item == root ? null : item.getParent();
        collecting = true;
        try {
            for (TreeItem<T> sibling : parent == null ? List.of(item) : List.copyOf(parent.getChildren())) {
                if (isBranch(sibling) && !isOpen(sibling)) {
                    setOpen(sibling, true);
                }
            }
        } finally {
            collecting = false;
        }
        rebuildAll();
    }

    /**
     * Expands every ancestor of an item.
     *
     * @param item an item of the tree
     */
    public void openAncestors(TreeItem<T> item) {
        // From the inside out: only the outermost one that was collapsed changes the rows.
        for (TreeItem<T> parent = item.getParent(); parent != null; parent = parent.getParent()) {
            if (!isOpen(parent)) {
                setOpen(parent, true);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> EventType<TreeModificationEvent<T>> allEvents() {
        return (EventType<TreeModificationEvent<T>>) (EventType<?>) TreeItem.treeNotificationEvent();
    }

    // ==================== Changes of the items ====================

    private void onItemEvent(TreeModificationEvent<T> event) {
        if (collecting) {
            return;
        }
        TreeItem<T> item = event.getTreeItem();
        if (event.wasExpanded() || event.wasCollapsed()) {
            branchToggled(item);
        } else if (event.wasAdded() || event.wasRemoved() || event.wasPermutated()) {
            childrenChanged(item, event);
        } else if (itemRows.containsKey(item)) {
            tell(TreeRowsListener::itemChanged);
        }
    }

    private void branchToggled(TreeItem<T> item) {
        if (itemRows.containsKey(item)) {
            rebuildBranch(item);
            tell(listener -> listener.rowsChanged(item));
        }
    }

    private void childrenChanged(TreeItem<T> parent, TreeModificationEvent<T> event) {
        if (event.wasRemoved()) {
            tell(listener -> listener.childrenRemoved(parent));
        }
        if (!isHiddenRoot(parent) && !itemRows.containsKey(parent)) {
            return;
        }
        if (isOpen(parent) && !spliceAdded(parent, event) && !spliceRemoved(event)) {
            rebuildBranch(parent);
        }
        tell(listener -> listener.rowsChanged(parent));
    }

    // A page appended to a long branch leaves the rows of the branch as they are. Returns
    // false when the event says something else, or something the rows already contradict: a
    // handler that ran earlier may have changed the children again.
    private boolean spliceAdded(TreeItem<T> parent, TreeModificationEvent<T> event) {
        if (!event.wasAdded() || event.wasRemoved() || event.wasPermutated()) {
            return false;
        }
        List<? extends TreeItem<T>> added = event.getAddedChildren();
        List<TreeItem<T>> children = parent.getChildren();
        int first = children.indexOf(added.get(0));
        if (first < 0 || first + added.size() > children.size()) {
            return false;
        }
        for (int i = 0; i < added.size(); i++) {
            if (children.get(first + i) != added.get(i) || itemRows.containsKey(added.get(i))) {
                return false;
            }
        }
        TreeRow<T> previous = first == 0 ? null : itemRows.get(children.get(first - 1));
        if (first > 0 && previous == null) {
            return false;
        }
        // Behind everything shown below the previous sibling, not directly behind its row.
        int at = previous == null ? indexOf(parent) + 1 : blockEnd(previous);
        List<TreeRow<T>> block = new ArrayList<>();
        int depth = depthOf(parent) + 1;
        for (TreeItem<T> child : added) {
            emit(child, depth, block);
        }
        splice(at, at, block);
        return true;
    }

    private boolean spliceRemoved(TreeModificationEvent<T> event) {
        if (!event.wasRemoved() || event.wasAdded() || event.getRemovedChildren().size() != 1) {
            return false;
        }
        TreeItem<T> removed = event.getRemovedChildren().get(0);
        TreeRow<T> row = itemRows.get(removed);
        if (row == null || removed.getParent() != null) {
            return false;
        }
        splice(row.index(), blockEnd(row), List.of());
        return true;
    }

    // ==================== Building ====================

    // -1 for a hidden root, whose children are the topmost level.
    private int depthOf(TreeItem<T> parent) {
        TreeRow<T> row = itemRows.get(parent);
        return row == null ? -1 : row.depth();
    }

    // The index behind the row and everything shown below it.
    private int blockEnd(TreeRow<T> row) {
        int end = row.index() + 1;
        while (end < rows.size() && rows.get(end).depth() > row.depth()) {
            end++;
        }
        return end;
    }

    private void rebuildAll() {
        List<TreeRow<T>> built = new ArrayList<>();
        if (root != null) {
            if (showRoot) {
                emit(root, 0, built);
            } else {
                emitChildren(root, 0, built);
            }
        }
        splice(0, rows.size(), built);
        tell(listener -> listener.rowsChanged(null));
    }

    private void rebuildBranch(TreeItem<T> item) {
        TreeRow<T> row = itemRows.get(item);
        List<TreeRow<T>> block = new ArrayList<>();
        if (isOpen(item)) {
            emitChildren(item, depthOf(item) + 1, block);
        }
        splice(indexOf(item) + 1, row == null ? rows.size() : blockEnd(row), block);
    }

    private void emit(TreeItem<T> item, int depth, List<TreeRow<T>> out) {
        out.add(new TreeRow<>(item, depth));
        if (isOpen(item)) {
            emitChildren(item, depth + 1, out);
        }
    }

    private void emitChildren(TreeItem<T> parent, int depth, List<TreeRow<T>> out) {
        // A leaf is not asked for its children: an item that creates them on demand would.
        if (!parent.isLeaf()) {
            for (TreeItem<T> child : parent.getChildren()) {
                emit(child, depth, out);
            }
        }
    }

    private void splice(int from, int to, List<TreeRow<T>> added) {
        List<TreeRow<T>> removed = rows.subList(from, to);
        for (TreeRow<T> row : removed) {
            itemRows.remove(row.item(), row);
        }
        removed.clear();
        rows.addAll(from, added);
        for (int i = from; i < rows.size(); i++) {
            rows.get(i).setIndex(i);
        }
        for (TreeRow<T> row : added) {
            itemRows.put(row.item(), row);
        }
    }
}
