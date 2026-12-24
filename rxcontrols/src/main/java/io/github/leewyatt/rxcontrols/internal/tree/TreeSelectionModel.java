package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.collections.FXCollections;
import javafx.collections.ModifiableObservableListBase;
import javafx.collections.ObservableList;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Selects the items of a tree and not its rows: rows that come or go elsewhere never change
 * what is selected, only the row numbers of it.
 *
 * <p>The indices of the model are row numbers, the same ones the cells carry. A row that
 * shows no item cannot be selected. The selected indices are in ascending order, the
 * selected items in the order they were selected. An item that a filter hides stays selected
 * without an index; what the user selects next starts from the shown items.</p>
 *
 * @param <T> the value type of the tree items
 */
public final class TreeSelectionModel<T> extends MultipleSelectionModel<TreeItem<T>> {

    private final TreeRows<T> rows;
    private final Set<TreeItem<T>> chosen = new LinkedHashSet<>();
    private final HeldList<TreeItem<T>> items = new HeldList<>();
    private final HeldList<Integer> indices = new HeldList<>();
    private final ObservableList<TreeItem<T>> itemsView = FXCollections.unmodifiableObservableList(items);
    private final ObservableList<Integer> indicesView = FXCollections.unmodifiableObservableList(indices);
    // Counts the publications, so that one started by a listener ends the one it interrupted.
    private int publications;
    private TreeItem<T> root;

    /**
     * Creates an empty model in single selection mode.
     *
     * @param rows the rows of the tree
     */
    public TreeSelectionModel(TreeRows<T> rows) {
        this.rows = rows;
        this.root = rows.root();
        rows.addListener(new RowsFollower());
    }

    // ==================== State ====================

    /** {@inheritDoc} */
    @Override
    public ObservableList<Integer> getSelectedIndices() {
        return indicesView;
    }

    /** {@inheritDoc} */
    @Override
    public ObservableList<TreeItem<T>> getSelectedItems() {
        return itemsView;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isEmpty() {
        return chosen.isEmpty();
    }

    /** {@inheritDoc} */
    @Override
    public boolean isSelected(int index) {
        TreeItem<T> item = rows.itemAt(index);
        return item != null && chosen.contains(item);
    }

    // The lists and the properties change only when their own value does. All of it is in place
    // before anyone hears of the lists or of the selected item.
    private void publish(TreeItem<T> lead) {
        int publication = ++publications;
        List<TreeItem<T>> newItems = List.copyOf(chosen);
        List<Integer> newIndices = new ArrayList<>(chosen.size());
        for (TreeItem<T> item : chosen) {
            int index = rows.indexOf(item);
            if (index >= 0) {
                newIndices.add(index);
            }
        }
        newIndices.sort(null);
        items.hold();
        indices.hold();
        if (!items.equals(newItems)) {
            items.setAll(newItems);
        }
        if (!indices.equals(newIndices)) {
            indices.setAll(newIndices);
        }
        setSelectedIndex(rows.indexOf(lead));
        if (publication == publications) {
            setSelectedItem(lead);
        }
        items.release();
        indices.release();
    }

    /** A list that tells nobody about its changes while it is held. */
    private static final class HeldList<E> extends ModifiableObservableListBase<E> {

        private final List<E> elements = new ArrayList<>();

        private void hold() {
            beginChange();
        }

        private void release() {
            endChange();
        }

        @Override
        public E get(int index) {
            return elements.get(index);
        }

        @Override
        public int size() {
            return elements.size();
        }

        // The inherited one takes the elements out one by one from the front.
        @Override
        public boolean setAll(Collection<? extends E> all) {
            beginChange();
            List<E> old = List.copyOf(elements);
            elements.clear();
            elements.addAll(all);
            nextReplace(0, elements.size(), old);
            modCount++;
            endChange();
            return true;
        }

        @Override
        protected void doAdd(int index, E element) {
            elements.add(index, element);
        }

        @Override
        protected E doSet(int index, E element) {
            return elements.set(index, element);
        }

        @Override
        protected E doRemove(int index) {
            return elements.remove(index);
        }
    }

    private void replaceWith(Collection<TreeItem<T>> selected, TreeItem<T> lead) {
        chosen.clear();
        chosen.addAll(selected);
        publish(lead);
    }

    // The lead stays while it is selected, else the one selected last takes over.
    private TreeItem<T> remainingLead() {
        TreeItem<T> lead = getSelectedItem();
        if (lead != null && chosen.contains(lead)) {
            return lead;
        }
        TreeItem<T> last = null;
        for (TreeItem<T> item : chosen) {
            last = item;
        }
        return last;
    }

    // ==================== Selecting ====================

    /** {@inheritDoc} */
    @Override
    public void select(int index) {
        TreeItem<T> item = rows.itemAt(index);
        if (item != null) {
            add(item);
        }
    }

    /**
     * Selects an item of the tree and expands its ancestors, as {@code TreeView} does. An item
     * the filter hides is selected without a row. Nothing changes for an item that is not in the
     * tree.
     *
     * @param item the item, or {@code null} to clear the selection
     */
    @Override
    public void select(TreeItem<T> item) {
        if (item == null) {
            clearSelection();
        } else if (rows.isInTree(item)) {
            rows.openAncestors(item);
            add(item);
        }
    }

    private void add(TreeItem<T> item) {
        if (getSelectionMode() == SelectionMode.SINGLE) {
            chosen.clear();
        }
        chosen.add(item);
        publish(item);
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelect(int index) {
        TreeItem<T> item = rows.itemAt(index);
        if (item != null) {
            replaceWith(List.of(item), item);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void selectIndices(int index, int... more) {
        List<TreeItem<T>> added = new ArrayList<>();
        addShown(index, added);
        for (int other : more) {
            addShown(other, added);
        }
        selectItems(added, true);
    }

    /** {@inheritDoc} */
    @Override
    public void selectAll() {
        if (getSelectionMode() == SelectionMode.SINGLE || rows.size() == 0) {
            return;
        }
        List<TreeItem<T>> shown = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            addShown(i, shown);
        }
        if (shown.isEmpty()) {
            return;
        }
        TreeItem<T> lead = getSelectedItem();
        replaceWith(shown, rows.rowOf(lead) != null ? lead : shown.get(shown.size() - 1));
    }

    /**
     * Selects the item of a row, or deselects it, for the user: items without a row, which the
     * user cannot see, are not selected anymore.
     *
     * @param row the row of an item
     */
    public void toggle(int row) {
        TreeItem<T> item = rows.itemAt(row);
        boolean select = !chosen.contains(item);
        if (select && getSelectionMode() == SelectionMode.SINGLE) {
            chosen.clear();
        }
        chosen.removeIf(other -> rows.rowOf(other) == null);
        if (select) {
            chosen.add(item);
        } else {
            chosen.remove(item);
        }
        publish(select ? item : remainingLead());
    }

    /**
     * Selects the items of a range of rows in one change, for the user; the last one becomes the
     * lead. Items without a row are not selected anymore.
     *
     * @param from       the row the range starts at
     * @param to         the row the range ends at, before or behind {@code from}
     * @param keepOthers {@code true} to keep the other rows that are selected already
     */
    public void selectRows(int from, int to, boolean keepOthers) {
        List<TreeItem<T>> range = new ArrayList<>();
        int step = to >= from ? 1 : -1;
        for (int i = from; i != to + step; i += step) {
            addShown(i, range);
        }
        if (!range.isEmpty()) {
            chosen.removeIf(item -> rows.rowOf(item) == null);
        }
        selectItems(range, keepOthers);
    }

    private void addShown(int index, List<TreeItem<T>> out) {
        TreeItem<T> item = rows.itemAt(index);
        if (item != null) {
            out.add(item);
        }
    }

    private void selectItems(List<TreeItem<T>> added, boolean keepOthers) {
        if (added.isEmpty()) {
            return;
        }
        TreeItem<T> lead = added.get(added.size() - 1);
        if (getSelectionMode() == SelectionMode.SINGLE) {
            replaceWith(List.of(lead), lead);
            return;
        }
        if (!keepOthers) {
            chosen.clear();
        }
        chosen.addAll(added);
        publish(lead);
    }

    /** {@inheritDoc} */
    @Override
    public void clearSelection(int index) {
        TreeItem<T> item = rows.itemAt(index);
        if (item != null && chosen.remove(item)) {
            publish(remainingLead());
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearSelection() {
        chosen.clear();
        publish(null);
    }

    // ==================== Beside the lead ====================

    /** {@inheritDoc} */
    @Override
    public void selectPrevious() {
        selectFrom(getSelectedIndex() < 0 ? rows.size() - 1 : getSelectedIndex() - 1, -1);
    }

    /** {@inheritDoc} */
    @Override
    public void selectNext() {
        selectFrom(getSelectedIndex() + 1, 1);
    }

    /** {@inheritDoc} */
    @Override
    public void selectFirst() {
        selectFrom(0, 1);
    }

    /** {@inheritDoc} */
    @Override
    public void selectLast() {
        selectFrom(rows.size() - 1, -1);
    }

    private void selectFrom(int start, int step) {
        for (int i = start; i >= 0 && i < rows.size(); i += step) {
            if (rows.itemAt(i) != null) {
                select(i);
                return;
            }
        }
    }

    // ==================== Changes of the rows ====================

    private final class RowsFollower implements TreeRowsListener<T> {

        // Takes over when the selected item has just been removed from the tree.
        private TreeItem<T> successor;

        @Override
        public void childrenRemoved(TreeItem<T> parent) {
            TreeItem<T> lead = getSelectedItem();
            if (lead != null && !rows.isInTree(lead)) {
                successor = rows.successorOf(lead, parent);
            }
        }

        @Override
        public void rowsChanged(TreeItem<T> changedBranch) {
            TreeItem<T> next = successor;
            successor = null;
            boolean anotherTree = root != rows.root();
            root = rows.root();
            if (chosen.isEmpty()) {
                return;
            }
            if (anotherTree) {
                replaceWith(List.of(), null);
                return;
            }
            TreeItem<T> lead = getSelectedItem();
            chosen.removeIf(item -> !rows.isInTree(item) || rows.isCovered(item));
            TreeItem<T> heir = null;
            if (rows.isInTree(lead)) {
                // Collapsing an item over the selected one selects the collapsed item.
                heir = rows.isCovered(lead) ? rows.nearestShown(lead) : null;
            } else if (chosen.isEmpty()) {
                heir = rows.heirAt(next != null ? next : changedBranch);
            }
            if (heir != null) {
                chosen.add(heir);
            }
            publish(heir != null ? heir : remainingLead());
        }
    }
}
