package io.github.leewyatt.rxcontrols.internal.tree;

import io.github.leewyatt.rxcontrols.RXTreeView.LoadState;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ReadOnlyProperty;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.event.WeakEventHandler;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeItem.TreeModificationEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The shown rows of a tree of {@link TreeItem}s, in order, with the row of each shown item and
 * the status row of each branch that has one. It follows every change of the items through one
 * weak handler on the root.
 *
 * @param <T> the value type of the tree items
 */
public final class TreeRows<T> {

    private final List<TreeRowsListener<T>> listeners = new ArrayList<>();
    private final List<TreeRow<T>> rows = new ArrayList<>();
    private final Map<TreeItem<T>, TreeRow<T>> itemRows = new IdentityHashMap<>();
    private final Map<TreeItem<T>, TreeRow<T>> statusRows = new IdentityHashMap<>();
    private final BranchLoads<T> loads = new BranchLoads<>(this);
    private final TreeFilter<T> filter = new TreeFilter<>();

    private final EventHandler<TreeModificationEvent<T>> itemHandler = this::onItemEvent;
    // Weak: the items belong to the application and may outlive the control.
    private final WeakEventHandler<TreeModificationEvent<T>> weakItemHandler = new WeakEventHandler<>(itemHandler);

    // An item without children changes its expanded property without an event. These are the
    // shown ones that may get children from the loader.
    private final Set<TreeItem<T>> watched = Collections.newSetFromMap(new IdentityHashMap<>());
    private final InvalidationListener expandedListener = this::onExpandedChanged;
    private final WeakInvalidationListener weakExpandedListener = new WeakInvalidationListener(expandedListener);

    // Open branches without their first page, asked for once the rows are complete.
    private final Deque<TreeItem<T>> toLoad = new ArrayDeque<>();
    // While the listeners are told about a page: its branch and what it brought.
    private TreeItem<T> pageBranch;
    private List<TreeItem<T>> pageItems = List.of();
    // While the listeners are told that a branch was closed under a filter, or that something was
    // moved into a closed one: what had a row until then.
    private Set<TreeItem<T>> covered = Set.of();

    private TreeItem<T> root;
    private boolean showRoot;
    // Whether every item is shown, whatever its expanded property says.
    private boolean allOpen;
    // Whether the rows are built anew behind the current changes, so none is followed alone.
    private boolean collecting;
    // Whether an item is on its way to another place. The rows follow it, the listeners are told
    // once it is there.
    private boolean moving;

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

    /** Tells the listeners that something inside of the values has changed. */
    public void refresh() {
        tell(listener -> listener.itemChanged(null));
    }

    private void tell(Consumer<TreeRowsListener<T>> message) {
        for (TreeRowsListener<T> listener : List.copyOf(listeners)) {
            if (listeners.contains(listener)) {
                message.accept(listener);
            }
        }
    }

    private void tellRowsChanged(TreeItem<T> changedBranch) {
        if (moving) {
            return;
        }
        tell(listener -> listener.rowsChanged(changedBranch));
        while (!toLoad.isEmpty()) {
            loads.loadFirst(toLoad.poll());
        }
    }

    // ==================== Lookup ====================

    /**
     * Returns what is known about loading the children of the items.
     *
     * @return the loads
     */
    public BranchLoads<T> loads() {
        return loads;
    }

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
     * @return the item, or {@code null} if the row does not exist or is a status row
     */
    public TreeItem<T> itemAt(int index) {
        TreeRow<T> row = get(index);
        return row == null || !row.isItem() ? null : row.item();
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
     * Returns the index of the status row of a branch.
     *
     * @param branch the branch, or {@code null}
     * @return the row index, or {@code -1} without such a row
     */
    public int statusIndexOf(TreeItem<?> branch) {
        TreeRow<T> row = branch == null ? null : statusRows.get(branch);
        return row == null ? -1 : row.index();
    }

    /**
     * Returns the depth of the rows of the children of an item.
     *
     * @param item an item with a row, or the root
     * @return the depth, {@code 0} below a hidden root
     */
    public int depthBelow(TreeItem<T> item) {
        TreeRow<T> row = itemRows.get(item);
        return row == null ? 0 : row.depth() + 1;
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
     * Returns the root.
     *
     * @return the root, or {@code null}
     */
    public TreeItem<T> root() {
        return root;
    }

    /**
     * Returns whether an item is the root. It may have a parent: a view can show a part of a
     * larger tree.
     *
     * @param item the item
     * @return {@code true} for the root
     */
    public boolean isRoot(TreeItem<T> item) {
        return item == root;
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
     * Returns whether a filter decides which items are shown.
     *
     * @return {@code true} while there is a filter
     */
    public boolean isFiltered() {
        return filter.isSet();
    }

    /**
     * Returns whether an item of the tree has no row because a branch above it was closed, and
     * not because of the filter. Only valid while {@link TreeRowsListener#rowsChanged} runs.
     *
     * @param item the item
     * @return {@code true} if a closed branch covers the item
     */
    public boolean isCovered(TreeItem<T> item) {
        return isFiltered() ? covered.contains(item) : !itemRows.containsKey(item);
    }

    /**
     * Returns whether the children of an item are shown, provided the item itself is. While a
     * filter is set or {@linkplain #setAllOpen(boolean) all items are open}, this has nothing to do
     * with {@link TreeItem#isExpanded()}.
     *
     * @param item the item
     * @return {@code true} if the item is open
     */
    public boolean isOpen(TreeItem<T> item) {
        return allOpen || isHiddenRoot(item) || (isFiltered() ? filter.isOpen(item) : item.isExpanded());
    }

    /**
     * Returns whether an item can be opened.
     *
     * @param item the item
     * @return {@code true} if the item has children or some may still be loaded
     */
    public boolean isBranch(TreeItem<T> item) {
        return !item.isLeaf() || loads.hasMore(item);
    }

    /**
     * Returns whether the arrow of a shown item stands for a request: its first page is on its
     * way, and no status row says so.
     *
     * @param item the item
     * @return {@code true} if the item loads
     */
    public boolean isLoadingAtArrow(TreeItem<T> item) {
        return loads.isLoadingFirstPage(item) && !statusRows.containsKey(item);
    }

    /**
     * Returns the first shown item of the page that has just been put into a branch. Only valid
     * while {@link TreeRowsListener#rowsChanged} runs.
     *
     * @param branch the branch
     * @return the item, or {@code null} if the rows changed for another reason
     */
    public TreeItem<T> firstArrivedIn(TreeItem<T> branch) {
        if (branch == pageBranch) {
            for (TreeItem<T> item : pageItems) {
                if (itemRows.containsKey(item)) {
                    return item;
                }
            }
        }
        return null;
    }

    /**
     * Returns the children of an open branch that have a row.
     *
     * @param branch the branch
     * @return the children, all of them unless a filter is set
     */
    public List<TreeItem<T>> shownChildren(TreeItem<T> branch) {
        return isFiltered() ? branch.getChildren().stream().filter(itemRows::containsKey).toList()
                : branch.getChildren();
    }

    /**
     * Returns the last child of a branch that has a row.
     *
     * @param branch the branch
     * @return the child, or the branch itself if no child is shown
     */
    public TreeItem<T> lastShownChild(TreeItem<T> branch) {
        if (!branch.isLeaf()) {
            List<TreeItem<T>> children = branch.getChildren();
            for (int i = children.size() - 1; i >= 0; i--) {
                if (itemRows.containsKey(children.get(i))) {
                    return children.get(i);
                }
            }
        }
        return branch;
    }

    /**
     * Returns the sibling next to an item, leaving out those without a row.
     *
     * @param item      an item with a parent
     * @param direction {@code 1} for the one below, {@code -1} for the one above
     * @return the sibling, or {@code null}
     */
    public TreeItem<T> shownSibling(TreeItem<T> item, int direction) {
        List<TreeItem<T>> siblings = item.getParent().getChildren();
        int index = siblings.indexOf(item) + direction;
        while (index >= 0 && index < siblings.size() && !itemRows.containsKey(siblings.get(index))) {
            index += direction;
        }
        return index >= 0 && index < siblings.size() ? siblings.get(index) : null;
    }

    /**
     * Returns the item a selection or a cursor goes to that has lost its own one. A filter may
     * hide it, as it may hide any selected item.
     *
     * @param item the item to go to, or {@code null}
     * @return the item itself while a filter is set, else the nearest one with a row
     */
    public TreeItem<T> heirAt(TreeItem<T> item) {
        return isFiltered() && isInTree(item) ? item : nearestShown(item);
    }

    /** Whether an item is the root and has no row. */
    boolean isHiddenRoot(TreeItem<T> item) {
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
     * sibling, else the previous one, else the parent. When a first page took the place of the
     * children and more are to come, it is the parent, as the item may be among those. Only valid
     * while {@link TreeRowsListener#childrenRemoved} runs, as it reads the rows from before the
     * removal.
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
        if (row == null || parent == pageBranch && loads.hasMore(parent)) {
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
        return row.isItem() && row.item().getParent() == parent;
    }

    // ==================== Changes from outside ====================

    /**
     * Shows another tree, or the same one with or without its root.
     *
     * @param root     the root, or {@code null} for no rows
     * @param showRoot whether the root has a row; a hidden root is expanded, unless that is bound
     *                 or {@linkplain #setAllOpen(boolean) all items are open} anyway
     */
    public void setRoot(TreeItem<T> root, boolean showRoot) {
        // The children of a hidden root are shown even if it stays collapsed.
        if (root != null && !showRoot && !allOpen && !root.expandedProperty().isBound()) {
            root.setExpanded(true);
        }
        List<BranchLoads.Branch> stopped = List.of();
        if (this.root != root) {
            if (this.root != null) {
                this.root.removeEventHandler(allEvents(), weakItemHandler);
            }
            this.root = root;
            stopped = loads.stopRequests();
            if (root != null) {
                root.addEventHandler(allEvents(), weakItemHandler);
            }
        }
        this.showRoot = showRoot;
        filter.setRoot(root, showRoot);
        rebuild();
        stopped.forEach(branch -> loads.settleStopped(branch, LoadState.NOT_LOADED));
    }

    /**
     * Shows the children of every item, or only of those that are expanded. The items do not
     * change.
     *
     * @param allOpen {@code true} to show all of them
     */
    public void setAllOpen(boolean allOpen) {
        this.allOpen = allOpen;
        rebuild();
    }

    /**
     * Shows only the items that match a condition and what leads to them. Neither the items nor
     * their {@code expanded} change.
     *
     * @param condition the condition, or {@code null} to show everything again
     */
    public void setFilter(Predicate<? super TreeItem<T>> condition) {
        filter.setCondition(condition);
        rebuild();
    }

    /**
     * Builds the rows anew, after a change that no event tells about.
     */
    void rebuild() {
        buildRows();
        tellRowsChanged(null);
    }

    private void buildRows() {
        List<TreeRow<T>> built = new ArrayList<>();
        if (root != null) {
            if (!showRoot) {
                emitChildren(root, 0, built);
            } else if (!isFiltered() || filter.letsThrough(root)) {
                emit(root, 0, built);
            }
        }
        splice(0, rows.size(), built);
        if (root != null && !showRoot && loads.isUnloaded(root)) {
            toLoad.add(root);
        }
    }

    /**
     * Expands or collapses an item. While a filter is set only the rows change, and only until it
     * is cleared.
     *
     * @param item the item
     * @param open {@code true} to show its children
     */
    public void setOpen(TreeItem<T> item, boolean open) {
        if (!isFiltered()) {
            item.setExpanded(open);
            return;
        }
        TreeRow<T> row = itemRows.get(item);
        filter.setOpen(item, open);
        if (row == null || collecting) {
            return;
        }
        if (!open) {
            covered = itemsFrom(row);
            covered.remove(item);
        }
        try {
            showToggled(item);
        } finally {
            covered = Set.of();
        }
    }

    // The items of a row and of everything shown below it.
    private Set<TreeItem<T>> itemsFrom(TreeRow<T> row) {
        Set<TreeItem<T>> items = Collections.newSetFromMap(new IdentityHashMap<>());
        for (TreeRow<T> shown : rows.subList(row.index(), blockEnd(row))) {
            items.add(shown.item());
        }
        return items;
    }

    /**
     * Moves an item in one change of the rows. What is selected, expanded and loaded at the item
     * and below it stays as it is.
     *
     * @param item   an item of the tree, not the root
     * @param parent the new parent, in the tree and not below the item
     * @param index  the index among the children of the parent once the item has left its old place
     */
    void move(TreeItem<T> item, TreeItem<T> parent, int index) {
        TreeItem<T> oldParent = item.getParent();
        if (oldParent == parent && parent.getChildren().indexOf(item) == index) {
            return;
        }
        tell(listener -> listener.itemMoves(item));
        loads.itemMoves(item, oldParent, parent);
        TreeRow<T> oldRow = itemRows.get(item);
        Set<TreeItem<T>> shown = isFiltered() && oldRow != null ? itemsFrom(oldRow) : Set.of();
        moving = true;
        try {
            oldParent.getChildren().remove(item);
            parent.getChildren().add(index, item);
        } finally {
            moving = false;
        }
        if (isFiltered() && !itemRows.containsKey(item) && filter.canShow(item)) {
            covered = shown;
        }
        try {
            tellRowsChanged(parent);
        } finally {
            covered = Set.of();
        }
    }

    /**
     * Expands an item and its siblings in one change of the rows. Those without their first page
     * stay as they are: one key press is not meant to ask for that many.
     *
     * @param item a shown item
     */
    public void openWithSiblings(TreeItem<T> item) {
        TreeItem<T> parent = item == root ? null : item.getParent();
        collecting = true;
        try {
            for (TreeItem<T> sibling : parent == null ? List.of(item) : List.copyOf(parent.getChildren())) {
                if (isBranch(sibling) && !isOpen(sibling) && !loads.asksWhenOpened(sibling)) {
                    setOpen(sibling, true);
                }
            }
        } finally {
            collecting = false;
            // Also when an item cannot be expanded because that is bound: others have changed before.
            rebuild();
        }
    }

    /**
     * Expands the items above a level and collapses the others, in one change of the rows. What is
     * below an item that was collapsed already stays as it is, as its children may not have been
     * created yet.
     *
     * @param level the deepest level to show, {@code 0} for the root
     */
    public void openToLevel(int level) {
        if (root == null) {
            return;
        }
        collecting = true;
        try {
            List<TreeItem<T>> items = List.of(root);
            for (int depth = 0; !items.isEmpty(); depth++) {
                items = openLevel(items, depth < level);
            }
        } finally {
            collecting = false;
            rebuild();
        }
    }

    // Returns the items of the next level.
    private List<TreeItem<T>> openLevel(List<TreeItem<T>> items, boolean open) {
        List<TreeItem<T>> below = new ArrayList<>();
        for (TreeItem<T> item : items) {
            boolean wasOpen = isHiddenRoot(item) || item.isExpanded();
            if (item.isLeaf() || !open && !wasOpen) {
                continue;
            }
            // Setting a bound property fails, even to the value it has.
            if (wasOpen != open && !isHiddenRoot(item)) {
                item.setExpanded(open);
            }
            below.addAll(item.getChildren());
        }
        return below;
    }

    /**
     * Opens every ancestor of an item, unless the filter hides the item even then.
     *
     * @param item an item of the tree
     */
    public void openAncestors(TreeItem<T> item) {
        if (allOpen) {
            return;
        }
        if (!isFiltered()) {
            expandAncestors(item);
        } else if (itemRows.get(item) == null && filter.canShow(item)) {
            for (TreeItem<T> up = item; up != root; up = up.getParent()) {
                if (!isOpen(up.getParent())) {
                    filter.setOpen(up.getParent(), true);
                }
            }
            rebuild();
        }
    }

    /**
     * Expands every ancestor of an item, for when no filter is set anymore.
     *
     * @param item an item of the tree
     */
    public void expandAncestors(TreeItem<T> item) {
        // From the inside out: only the outermost one that was collapsed changes the rows.
        for (TreeItem<T> up = item; up != root; up = up.getParent()) {
            TreeItem<T> parent = up.getParent();
            if (!parent.isExpanded() && !isHiddenRoot(parent)) {
                parent.setExpanded(true);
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
        } else if (isFiltered() && event.getEventType().equals(TreeItem.valueChangedEvent())
                && filterAnotherValue(item)) {
            tellRowsChanged(null);
        } else if (itemRows.containsKey(item)) {
            // Another value may be one that can have children.
            watch(item);
            tell(listener -> listener.itemChanged(item));
        }
    }

    // Returns whether the rows were filtered again. A branch that is reloaded gives new values to
    // many items, most of which are let through or not as before.
    private boolean filterAnotherValue(TreeItem<T> item) {
        if (item == root) {
            filter.judgeAll();
            buildRows();
            return true;
        }
        if (!isInTree(item)) {
            // A handler that was called before this one took it out.
            return false;
        }
        // What is below and above may be judged by it as well.
        if (!filter.judgeAgain(item) && !filter.ancestorsMatchOtherwise(item)) {
            return false;
        }
        refilter(item.getParent());
        return true;
    }

    private void onExpandedChanged(Observable property) {
        @SuppressWarnings("unchecked")
        TreeItem<T> item = (TreeItem<T>) ((ReadOnlyProperty<?>) property).getBean();
        // With children there is an event as well.
        if (item.isLeaf() && !collecting) {
            branchToggled(item);
        }
    }

    private void branchToggled(TreeItem<T> item) {
        if (!allOpen && !isFiltered() && itemRows.containsKey(item)) {
            showToggled(item);
        }
    }

    private void showToggled(TreeItem<T> item) {
        if (isOpen(item)) {
            createChildren(item);
        }
        int before = rows.size();
        rebuildBranch(item);
        int change = rows.size() - before;
        if (isOpen(item) && loads.asksWhenOpened(item)) {
            toLoad.add(item);
        }
        if (!moving) {
            tell(listener -> listener.branchToggled(item, change));
        }
        tellRowsChanged(item);
    }

    // An item that creates its children on demand does it now, and not as another change while
    // the rows are built.
    private void createChildren(TreeItem<T> item) {
        if (item.isLeaf()) {
            return;
        }
        collecting = true;
        try {
            item.getChildren();
        } finally {
            collecting = false;
        }
    }

    private void childrenChanged(TreeItem<T> parent, TreeModificationEvent<T> event) {
        if (event.wasRemoved()) {
            if (!moving) {
                tell(listener -> listener.childrenRemoved(parent));
            }
            loads.childrenGone(parent);
        }
        if (isFiltered()) {
            event.getAddedChildren().forEach(filter::judge);
            refilter(parent);
            tellRowsChanged(parent);
            return;
        }
        if (!isHiddenRoot(parent) && !itemRows.containsKey(parent)) {
            return;
        }
        if (isOpen(parent) && !spliceAdded(parent, event) && !spliceRemoved(parent, event)) {
            rebuildBranch(parent);
        }
        if (itemRows.containsKey(parent)) {
            // Without children it does not tell anymore when it is closed.
            watch(parent);
        }
        updateStatusRow(parent);
        tellRowsChanged(parent);
    }

    // Judges an item whose children changed and its ancestors again, and shows what that changes.
    private void refilter(TreeItem<T> parent) {
        TreeItem<T> outermost = filter.judgeUpwards(parent);
        if (outermost == null) {
            buildRows();
        } else if (isHiddenRoot(outermost) || itemRows.containsKey(outermost)) {
            rebuildBranch(outermost);
        }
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
        int depth = depthBelow(parent);
        for (TreeItem<T> child : added) {
            emit(child, depth, block);
        }
        splice(at, at, block);
        return true;
    }

    private boolean spliceRemoved(TreeItem<T> parent, TreeModificationEvent<T> event) {
        if (!event.wasRemoved() || event.wasAdded() || event.getRemovedChildren().size() != 1) {
            return false;
        }
        TreeItem<T> removed = event.getRemovedChildren().get(0);
        TreeRow<T> row = itemRows.get(removed);
        if (row == null || removed.getParent() != null || !isBelow(row, parent)) {
            return false;
        }
        splice(row.index(), blockEnd(row), List.of());
        return true;
    }

    // Not so for an item that was added elsewhere before it was removed: its row is there already.
    private boolean isBelow(TreeRow<T> row, TreeItem<T> parent) {
        TreeRow<T> parentRow = itemRows.get(parent);
        int end = parentRow == null ? rows.size() : blockEnd(parentRow);
        return row.depth() == depthBelow(parent) && row.index() > indexOf(parent) && row.index() < end;
    }

    // ==================== Changes of the loads ====================

    /** Shows a new load state of a branch. */
    void loadChanged(TreeItem<T> branch) {
        if (itemRows.containsKey(branch)) {
            watch(branch);
        }
        if (updateStatusRow(branch)) {
            tellRowsChanged(branch);
        } else {
            tell(listener -> listener.itemChanged(branch));
        }
    }

    /** Puts a loaded page behind the children of a branch. */
    void appendChildren(TreeItem<T> branch, List<TreeItem<T>> page) {
        if (!page.isEmpty()) {
            showPage(branch, page, () -> branch.getChildren().addAll(page));
        }
    }

    /** Puts a loaded page in the place of the children of a branch. */
    void replaceChildren(TreeItem<T> branch, List<TreeItem<T>> page) {
        if (!branch.getChildren().equals(page)) {
            showPage(branch, page, () -> branch.getChildren().setAll(page));
        }
    }

    private void showPage(TreeItem<T> branch, List<TreeItem<T>> page, Runnable change) {
        pageBranch = branch;
        pageItems = page;
        try {
            change.run();
        } finally {
            pageBranch = null;
            pageItems = List.of();
        }
    }

    private TreeRow.Kind statusKindOf(TreeItem<T> branch) {
        return loads.statusKindOf(branch);
    }

    // Returns whether the rows changed.
    private boolean updateStatusRow(TreeItem<T> branch) {
        TreeRow<T> row = itemRows.get(branch);
        boolean shown = isHiddenRoot(branch) || row != null;
        TreeRow.Kind kind = shown && isOpen(branch) ? statusKindOf(branch) : null;
        TreeRow<T> old = statusRows.get(branch);
        if (kind == (old == null ? null : old.kind())) {
            return false;
        }
        int end = old != null ? old.index() + 1 : row == null ? rows.size() : blockEnd(row);
        splice(old != null ? old.index() : end, end,
                kind == null ? List.of() : List.of(new TreeRow<>(kind, branch, depthBelow(branch))));
        return true;
    }

    // Weak, as the items may outlive the control.
    private void watch(TreeItem<T> item) {
        if (item.isLeaf() && loads.hasMore(item) && watched.add(item)) {
            item.expandedProperty().addListener(weakExpandedListener);
        }
    }

    // ==================== Building ====================

    // The index behind the row and everything shown below it.
    private int blockEnd(TreeRow<T> row) {
        int end = row.index() + 1;
        while (end < rows.size() && rows.get(end).depth() > row.depth()) {
            end++;
        }
        return end;
    }

    private void rebuildBranch(TreeItem<T> item) {
        TreeRow<T> row = itemRows.get(item);
        List<TreeRow<T>> block = new ArrayList<>();
        if (isOpen(item)) {
            emitChildren(item, depthBelow(item), block);
        }
        splice(indexOf(item) + 1, row == null ? rows.size() : blockEnd(row), block);
    }

    private void emit(TreeItem<T> item, int depth, List<TreeRow<T>> out) {
        out.add(new TreeRow<>(TreeRow.Kind.ITEM, item, depth));
        if (isOpen(item)) {
            emitChildren(item, depth + 1, out);
        }
    }

    private void emitChildren(TreeItem<T> parent, int depth, List<TreeRow<T>> out) {
        // A leaf is not asked for its children: an item that creates them on demand would.
        if (!parent.isLeaf()) {
            for (TreeItem<T> child : parent.getChildren()) {
                if (!isFiltered() || filter.showsChild(parent, child)) {
                    emit(child, depth, out);
                }
            }
        }
        TreeRow.Kind status = statusKindOf(parent);
        if (status != null) {
            out.add(new TreeRow<>(status, parent, depth));
        }
    }

    private void splice(int from, int to, List<TreeRow<T>> added) {
        List<TreeRow<T>> removed = rows.subList(from, to);
        for (TreeRow<T> row : removed) {
            rowMapOf(row).remove(row.item(), row);
            if (row.isItem() && watched.remove(row.item())) {
                row.item().expandedProperty().removeListener(weakExpandedListener);
            }
        }
        removed.clear();
        rows.addAll(from, added);
        for (int i = from; i < rows.size(); i++) {
            rows.get(i).setIndex(i);
        }
        for (TreeRow<T> row : added) {
            rowMapOf(row).put(row.item(), row);
            if (row.isItem()) {
                watch(row.item());
                if (isOpen(row.item()) && loads.isUnloaded(row.item())) {
                    toLoad.add(row.item());
                }
            }
        }
    }

    private Map<TreeItem<T>, TreeRow<T>> rowMapOf(TreeRow<T> row) {
        return row.isItem() ? itemRows : statusRows;
    }
}
