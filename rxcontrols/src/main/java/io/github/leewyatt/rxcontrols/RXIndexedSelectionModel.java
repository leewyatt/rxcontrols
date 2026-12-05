package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * Reusable index-based {@link MultipleSelectionModel} for virtualized,
 * data-driven RX controls (such as {@link RXListView}, {@link RXTileView} and
 * {@link RXMasonryView}). It is bound only to an items property and does not
 * depend on any particular control.
 *
 * <p>The selected indices are kept in a sorted, distinct observable list — the
 * read-only {@link #getSelectedIndices()} view — which fires precise list changes
 * (in {@code MULTIPLE} mode a single-item add for {@code select} and a single-item
 * remove for {@code clearSelection(int)}; in {@code SINGLE} mode {@code select} is
 * one replace; one coalesced replace for {@code clearAndSelect}, {@link #clearAndSelectRange(int, int)},
 * {@link #clearAndSelectIndices(Collection, int)}, {@code selectIndices} and
 * {@code selectAll}). {@link #getSelectedItems()} is derived from the indices.
 * The model maintains the selection as the items list mutates (add/remove shift,
 * permutation re-map, removal drop) and re-resolves the lead on a list swap, all
 * independently of any skin so a headless control selects correctly.
 *
 * <p>{@link #select(Object) select(T)} with an item that is not in the list makes
 * it the {@link #selectedItemProperty() selected item} without a selected index.
 * It is kept only until the next change to the items or a new items list: if that
 * change brings the item into the list, it becomes selected at its index; otherwise
 * it is dropped. When items arrive in batches, call {@code select(T)} again after
 * the batch that contains the item.
 *
 * <p>Focus is not managed here — the skin owns the (internal) focus model and
 * coordinates focus, anchor and scrolling around the selection.
 *
 * @param <T> the item type
 */
public class RXIndexedSelectionModel<T> extends MultipleSelectionModel<T> {

    private final ObservableValue<? extends ObservableList<T>> itemsProperty;

    private final ObservableList<Integer> selectedIndicesBacking = FXCollections.observableArrayList();
    private final ObservableList<Integer> selectedIndicesView =
            FXCollections.unmodifiableObservableList(selectedIndicesBacking);
    private final ObservableList<T> selectedItemsBacking = FXCollections.observableArrayList();
    private final ObservableList<T> selectedItemsView =
            FXCollections.unmodifiableObservableList(selectedItemsBacking);

    private final ListChangeListener<T> itemsContentListener = this::onItemsChanged;
    // One reusable weak wrapper so detach removes the exact instance that was
    // attached (removeListener(raw) would not match a fresh weak wrapper).
    private final WeakListChangeListener<T> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);
    private final InvalidationListener itemsSwapListener;
    private ObservableList<T> observedItems;

    // Set to the removal start that dropped the lead during one items change, so the
    // lead can revert to the prior existing row (mirrors ListView RT-28637) instead
    // of leaving selectedIndex/selectedItem desynced. -1 when no such drop happened.
    private int pendingLeadRevertFrom = -1;

    /**
     * Creates a selection model bound to the given items property. The property is
     * observed for list swaps, and its current value for content mutations.
     *
     * @param itemsProperty the observable items property to track
     */
    public RXIndexedSelectionModel(ObservableValue<? extends ObservableList<T>> itemsProperty) {
        this.itemsProperty = itemsProperty;
        selectedIndicesBacking.addListener((ListChangeListener<Integer>) change -> syncSelectedItems());

        itemsSwapListener = obs -> attachItems(getItems());
        // Weak so a replaced model (setSelectionModel) is not pinned by the live
        // items property / list.
        itemsProperty.addListener(new WeakInvalidationListener(itemsSwapListener));
        attachItems(getItems());
    }

    // ==================== Selected indices / items ====================

    /** {@inheritDoc} */
    @Override
    public ObservableList<Integer> getSelectedIndices() {
        return selectedIndicesView;
    }

    /** {@inheritDoc} */
    @Override
    public ObservableList<T> getSelectedItems() {
        return selectedItemsView;
    }

    private void syncSelectedItems() {
        List<T> items = new ArrayList<>(selectedIndicesBacking.size());
        for (Integer index : selectedIndicesBacking) {
            items.add(getModelItem(index));
        }
        selectedItemsBacking.setAll(items);
    }

    // ==================== Select ====================

    /** {@inheritDoc} */
    @Override
    public void select(int index) {
        if (index < 0) {
            clearSelection();
            return;
        }
        if (index >= getItemCount()) {
            return;
        }
        if (getSelectionMode() == SelectionMode.SINGLE) {
            if (!(selectedIndicesBacking.size() == 1 && selectedIndicesBacking.get(0) == index)) {
                selectedIndicesBacking.setAll(List.of(index));
            }
        } else if (!isSelected(index)) {
            insertSorted(index);
        }
        setSelectedIndex(index);
        setSelectedItem(getModelItem(index));
    }

    /** {@inheritDoc} */
    @Override
    public void select(T obj) {
        ObservableList<T> items = getItems();
        if (items != null) {
            int index = items.indexOf(obj);
            if (index >= 0) {
                select(index);
                return;
            }
        }
        // Not in the list: remember the item so the next items change can re-resolve
        // it. In SINGLE mode select replaces the selection, so drop any prior index —
        // otherwise a surviving index is promoted as the lead ahead of the remembered
        // item when it later appears. (MULTIPLE mode keeps the others, matching
        // select-adds semantics.)
        if (getSelectionMode() == SelectionMode.SINGLE) {
            selectedIndicesBacking.clear();
        }
        setSelectedIndex(-1);
        setSelectedItem(obj);
    }

    /** {@inheritDoc} */
    @Override
    public void selectIndices(int index, int... indices) {
        int itemCount = getItemCount();
        List<Integer> valid = new ArrayList<>();
        addIfInBounds(valid, index, itemCount);
        if (indices != null) {
            for (int i : indices) {
                addIfInBounds(valid, i, itemCount);
            }
        }
        if (valid.isEmpty()) {
            return;
        }
        // The last valid argument leads even when it repeats an earlier one, as in ListView.
        int lead = valid.get(valid.size() - 1);
        if (getSelectionMode() == SelectionMode.SINGLE) {
            if (!(selectedIndicesBacking.size() == 1 && selectedIndicesBacking.get(0) == lead)) {
                selectedIndicesBacking.setAll(List.of(lead));
            }
        } else {
            // Retain existing selection (MultipleSelectionModel contract), merge,
            // and emit one coalesced replace. The sorted set also drops duplicate
            // arguments, so they are not filtered while collecting.
            TreeSet<Integer> merged = new TreeSet<>(selectedIndicesBacking);
            merged.addAll(valid);
            // Merging only adds, so an equal size means every argument was already selected.
            if (merged.size() != selectedIndicesBacking.size()) {
                selectedIndicesBacking.setAll(new ArrayList<>(merged));
            }
        }
        setSelectedIndex(lead);
        setSelectedItem(getModelItem(lead));
    }

    /** {@inheritDoc} */
    @Override
    public void selectAll() {
        if (getSelectionMode() == SelectionMode.SINGLE) {
            return;
        }
        int itemCount = getItemCount();
        if (itemCount == 0) {
            return;
        }
        List<Integer> all = new ArrayList<>(itemCount);
        for (int i = 0; i < itemCount; i++) {
            all.add(i);
        }
        selectedIndicesBacking.setAll(all);
        setSelectedIndex(itemCount - 1);
        setSelectedItem(getModelItem(itemCount - 1));
    }

    /** {@inheritDoc} */
    @Override
    public void selectFirst() {
        if (getItemCount() > 0) {
            select(0);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void selectLast() {
        int itemCount = getItemCount();
        if (itemCount > 0) {
            select(itemCount - 1);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void selectPrevious() {
        int lead = getSelectedIndex();
        if (lead > 0) {
            select(lead - 1);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void selectNext() {
        int lead = getSelectedIndex();
        if (lead >= 0 && lead < getItemCount() - 1) {
            select(lead + 1);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelect(int index) {
        if (index < 0 || index >= getItemCount()) {
            clearSelection();
            return;
        }
        // Set the lead first so observers never see a transient -1, then emit one
        // coalesced replace of the index list.
        setSelectedIndex(index);
        setSelectedItem(getModelItem(index));
        if (!(selectedIndicesBacking.size() == 1 && selectedIndicesBacking.get(0) == index)) {
            selectedIndicesBacking.setAll(List.of(index));
        }
    }

    /**
     * Clears the current selection and selects the range from {@code start}
     * inclusive to {@code end} exclusive in one coalesced list change.
     *
     * <p>The range direction follows {@link #selectRange(int, int)}: when
     * {@code start > end}, indices are selected descending from {@code start}
     * down to the item after {@code end}. The final valid index in that traversal
     * becomes the selection lead.
     *
     * @param start the first index to select
     * @param end   the exclusive range end
     */
    public void clearAndSelectRange(int start, int end) {
        int itemCount = getItemCount();
        int initialCapacity = (int) Math.min(itemCount, Math.abs((long) end - start));
        List<Integer> ordered = new ArrayList<>(initialCapacity);
        if (start < end) {
            for (int i = start; i < end; i++) {
                addIfInBounds(ordered, i, itemCount);
            }
        } else {
            for (int i = start; i > end; i--) {
                addIfInBounds(ordered, i, itemCount);
            }
        }
        if (ordered.isEmpty()) {
            clearSelection();
            return;
        }
        int lead = ordered.get(ordered.size() - 1);
        clearAndSelectIndices(ordered, lead);
    }

    /**
     * Clears the current selection and selects the supplied indices in one
     * coalesced list change.
     *
     * <p>The selected indices are stored sorted and distinct. If {@code lead} is
     * included in the valid indices, it becomes the selected index / item;
     * otherwise the highest valid supplied index is used as the lead.
     *
     * @param indices the indices to select
     * @param lead    the preferred selection lead
     */
    public void clearAndSelectIndices(Collection<Integer> indices, int lead) {
        int itemCount = getItemCount();
        TreeSet<Integer> sorted = new TreeSet<>();
        if (indices != null) {
            for (Integer index : indices) {
                if (index != null && index >= 0 && index < itemCount) {
                    sorted.add(index);
                }
            }
        }
        if (sorted.isEmpty()) {
            clearSelection();
            return;
        }
        int resolvedLead = sorted.contains(lead) ? lead : sorted.last();
        if (getSelectionMode() == SelectionMode.SINGLE) {
            clearAndSelect(resolvedLead);
            return;
        }
        List<Integer> selected = new ArrayList<>(sorted);
        setSelectedIndex(resolvedLead);
        setSelectedItem(getModelItem(resolvedLead));
        if (!selectedIndicesBacking.equals(selected)) {
            selectedIndicesBacking.setAll(selected);
        }
    }

    // ==================== Clear ====================

    /** {@inheritDoc} */
    @Override
    public void clearSelection(int index) {
        int pos = Collections.binarySearch(selectedIndicesBacking, index);
        if (pos >= 0) {
            selectedIndicesBacking.remove(pos);
            if (getSelectedIndex() == index) {
                if (!selectedIndicesBacking.isEmpty()) {
                    // Clearing the lead while other selections survive: promote the
                    // highest survivor, mirroring the items-mutation path.
                    int survivor = selectedIndicesBacking.get(selectedIndicesBacking.size() - 1);
                    setSelectedIndex(survivor);
                    setSelectedItem(getModelItem(survivor));
                } else {
                    setSelectedIndex(-1);
                    setSelectedItem(null);
                }
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearSelection() {
        setSelectedIndex(-1);
        setSelectedItem(null);
        if (!selectedIndicesBacking.isEmpty()) {
            selectedIndicesBacking.clear();
        }
    }

    /** {@inheritDoc} */
    @Override
    public boolean isSelected(int index) {
        return index >= 0 && Collections.binarySearch(selectedIndicesBacking, index) >= 0;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isEmpty() {
        return selectedIndicesBacking.isEmpty();
    }

    // ==================== Items maintenance ====================

    private void attachItems(ObservableList<T> items) {
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
        }
        observedItems = items;
        if (items != null) {
            items.addListener(weakItemsContentListener);
        }
        resolveSelectionForNewList();
    }

    // A list swap invalidates the old indices; re-resolve the lead item against the
    // new list (collapsing any multi-selection to that item), else clear.
    private void resolveSelectionForNewList() {
        boolean hadIndexedLead = getSelectedIndex() >= 0;
        T leadItem = getSelectedItem();
        ObservableList<T> items = getItems();
        int index = (items != null && (leadItem != null || hadIndexedLead)) ? items.indexOf(leadItem) : -1;
        if (index >= 0) {
            setSelectedIndex(index);
            setSelectedItem(getModelItem(index));
            selectedIndicesBacking.setAll(List.of(index));
        } else {
            setSelectedIndex(-1);
            setSelectedItem(null);
            if (!selectedIndicesBacking.isEmpty()) {
                selectedIndicesBacking.clear();
            }
        }
    }

    private void onItemsChanged(ListChangeListener.Change<? extends T> change) {
        IndexedSelectionMutationGuard.enter(this);
        try {
            boolean hadIndexedLead = getSelectedIndex() >= 0;
            ObservableList<T> items = getItems();
            int itemCount = items == null ? 0 : items.size();
            if (itemCount == 0) {
                clearSelection();
                return;
            }
            pendingLeadRevertFrom = -1;
            while (change.next()) {
                if (change.wasPermutated()) {
                    applyPermutation(change);
                } else if (change.wasUpdated()) {
                    syncSelectedItems();
                } else {
                    applyAddOrRemove(change);
                }
            }
            updateLeadAfterItemsChange(hadIndexedLead);
            syncSelectedItems();
        } finally {
            IndexedSelectionMutationGuard.exit(this);
        }
    }

    private void applyPermutation(ListChangeListener.Change<? extends T> change) {
        List<Integer> remapped = new ArrayList<>(selectedIndicesBacking.size());
        for (Integer index : selectedIndicesBacking) {
            if (index >= change.getFrom() && index < change.getTo()) {
                remapped.add(change.getPermutation(index));
            } else {
                remapped.add(index);
            }
        }
        Collections.sort(remapped);
        selectedIndicesBacking.setAll(remapped);

        int lead = getSelectedIndex();
        if (lead >= change.getFrom() && lead < change.getTo()) {
            setSelectedIndex(change.getPermutation(lead));
        }
    }

    private void applyAddOrRemove(ListChangeListener.Change<? extends T> change) {
        int from = change.getFrom();
        int removed = change.getRemovedSize();
        int delta = change.getAddedSize() - removed;
        if (delta == 0 && removed == 0) {
            return;
        }
        List<Integer> shifted = new ArrayList<>(selectedIndicesBacking.size());
        for (Integer index : selectedIndicesBacking) {
            if (index < from) {
                shifted.add(index);
            } else if (index >= from + removed) {
                shifted.add(index + delta);
            }
            // Indices within the removed range are dropped.
        }
        if (shifted.size() != selectedIndicesBacking.size()
                || !shifted.equals(selectedIndicesBacking)) {
            selectedIndicesBacking.setAll(shifted);
        }

        int lead = getSelectedIndex();
        if (lead >= from + removed) {
            setSelectedIndex(lead + delta);
        } else if (lead >= from) {
            // The lead item was removed. Only a pure removal (no replacement) reverts
            // to the prior row; a replace/setAll lets the item re-resolve or clear.
            if (change.getAddedSize() == 0) {
                pendingLeadRevertFrom = from;
            }
            setSelectedIndex(-1);
        }
    }

    // Keep the lead consistent after an items change: re-sync the item for a still
    // valid lead; promote a survivor or revert to the prior row when the lead was
    // removed; otherwise re-resolve a remembered item or clear a dangling one.
    private void updateLeadAfterItemsChange(boolean hadIndexedLead) {
        int itemCount = getItemCount();
        int lead = getSelectedIndex();
        if (lead >= 0 && lead < itemCount) {
            setSelectedItem(getModelItem(lead));
            pendingLeadRevertFrom = -1;
            return;
        }
        // The lead is gone (removed, or shifted out of range).
        if (!selectedIndicesBacking.isEmpty()) {
            // Other selections survive: promote the highest as the new lead.
            int survivor = selectedIndicesBacking.get(selectedIndicesBacking.size() - 1);
            setSelectedIndex(survivor);
            setSelectedItem(getModelItem(survivor));
            pendingLeadRevertFrom = -1;
            return;
        }
        if (pendingLeadRevertFrom >= 0 && itemCount > 0) {
            // The sole selected (lead) item was removed: revert to the prior existing
            // row so selectedIndex/selectedItem stay in sync (ListView RT-28637).
            int prior = RXMath.clamp(pendingLeadRevertFrom - 1, 0, itemCount - 1);
            pendingLeadRevertFrom = -1;
            select(prior);
            return;
        }
        pendingLeadRevertFrom = -1;
        // No selection: re-resolve a remembered item (a prior select(T) miss whose
        // item later appeared), else clear so no removed item dangles on the lead.
        T leadItem = getSelectedItem();
        ObservableList<T> items = getItems();
        if (items != null && (leadItem != null || hadIndexedLead)) {
            int index = items.indexOf(leadItem);
            if (index >= 0) {
                select(index);
                return;
            }
        }
        if (lead != -1) {
            setSelectedIndex(-1);
        }
        setSelectedItem(null);
    }

    // ==================== Helpers ====================

    private void insertSorted(int index) {
        int pos = Collections.binarySearch(selectedIndicesBacking, index);
        if (pos < 0) {
            selectedIndicesBacking.add(-pos - 1, index);
        }
    }

    private static void addIfInBounds(List<Integer> target, int index, int itemCount) {
        if (index >= 0 && index < itemCount) {
            target.add(index);
        }
    }

    private int getItemCount() {
        ObservableList<T> items = getItems();
        return items == null ? 0 : items.size();
    }

    private T getModelItem(int index) {
        ObservableList<T> items = getItems();
        if (items == null || index < 0 || index >= items.size()) {
            return null;
        }
        return items.get(index);
    }

    private ObservableList<T> getItems() {
        return itemsProperty.getValue();
    }
}
