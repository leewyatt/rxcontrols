package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.HeldList;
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
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;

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
 * For a compound list change, it remaps all affected indices before publishing
 * the resulting selection.
 *
 * <p>{@link #select(Object) select(T)} with an item that is not in the list makes
 * it the {@link #selectedItemProperty() selected item} without a selected index.
 * It is kept only until the next change to the items or a new items list: if that
 * change brings the item into the list, it becomes selected at its index; otherwise
 * it is dropped. When items arrive in batches, call {@code select(T)} again after
 * the batch that contains the item.
 *
 * <p>A listener of {@link #getSelectedIndices()} or {@link #getSelectedItems()} must not change
 * the selection or the items. Do that in a listener of {@link #selectedIndexProperty()} or
 * {@link #selectedItemProperty()}.
 *
 * <p>Focus is not managed here — the skin owns the (internal) focus model and
 * coordinates focus, anchor and scrolling around the selection.
 *
 * @param <T> the item type
 */
public class RXIndexedSelectionModel<T> extends MultipleSelectionModel<T> {

    private final ObservableValue<? extends ObservableList<T>> itemsProperty;
    private final boolean selectPreviousOnRemoval;
    // Null for a model that follows rows only.
    private final Function<T, Object> itemKey;

    private final ObservableList<Integer> selectedIndicesBacking = FXCollections.observableArrayList();
    private final ObservableList<Integer> selectedIndicesView;
    private final HeldList<T> selectedItemsBacking = new HeldList<>();
    private final ObservableList<T> selectedItemsView =
            FXCollections.unmodifiableObservableList(selectedItemsBacking);

    private final ListChangeListener<T> itemsContentListener = this::onItemsChanged;
    // One reusable weak wrapper so detach removes the exact instance that was
    // attached (removeListener(raw) would not match a fresh weak wrapper).
    private final WeakListChangeListener<T> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);
    private final InvalidationListener itemsSwapListener;
    private ObservableList<T> observedItems;
    // The rows about to be selected and their lead, while only the lead is set. The rows are null
    // at all other times.
    private List<Integer> upcomingIndices;
    private int upcomingLead;
    // The item at the lead, while only its index is set.
    private boolean leadPending;
    private T pendingItem;

    /**
     * Creates a selection model bound to the given items property. The property is
     * observed for list swaps, and its current value for content mutations.
     * If a removal leaves no selected rows, this model selects the preceding
     * row or the new first row when available. The default model installed
     * by {@link RXSelectBox} instead leaves the selection empty.
     *
     * @param itemsProperty the observable items property to track
     */
    public RXIndexedSelectionModel(ObservableValue<? extends ObservableList<T>> itemsProperty) {
        this(itemsProperty, true);
    }

    RXIndexedSelectionModel(ObservableValue<? extends ObservableList<T>> itemsProperty,
                            boolean selectPreviousOnRemoval) {
        this(itemsProperty, selectPreviousOnRemoval, null);
    }

    /**
     * Creates a model that also recognizes items. A selected item that is replaced, or moved by
     * replacing it, stays selected at the row where an item with an equal key is added in the
     * same change; so do all selected items that are in a new list. An item with a {@code null}
     * key is never recognized. Without {@code itemKey} a replaced row drops out.
     */
    RXIndexedSelectionModel(ObservableValue<? extends ObservableList<T>> itemsProperty,
                            boolean selectPreviousOnRemoval, Function<T, Object> itemKey) {
        this.itemsProperty = itemsProperty;
        this.selectPreviousOnRemoval = selectPreviousOnRemoval;
        this.itemKey = itemKey;
        // A listener of the selected indices already reads the new items. Listeners of the items are
        // called after those of the indices.
        selectedIndicesBacking.addListener((ListChangeListener<Integer>) change -> {
            selectedItemsBacking.hold();
            syncSelectedItems();
        });
        selectedIndicesView = FXCollections.unmodifiableObservableList(selectedIndicesBacking);
        selectedIndicesBacking.addListener((ListChangeListener<Integer>) change -> {
            // A listener may have changed the selection again. The list does not report a change
            // that cancels the one it is reporting.
            syncSelectedItems();
            selectedItemsBacking.release();
        });

        itemsSwapListener = obs -> {
            // A bound ListProperty also reports the changes inside of its list.
            if (getItems() != observedItems) {
                attachItems(getItems());
            }
        };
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
            insertSorted(selectedIndicesBacking, index);
        }
        updateLead(index);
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
        updateLead(-1, obj);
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
        updateLead(lead);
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
        updateLead(itemCount - 1);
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
        replaceSelection(List.of(index), index);
    }

    // Set the lead first so observers never see a transient -1, then emit one
    // coalesced replace of the index list.
    private void replaceSelection(List<Integer> indices, int lead) {
        if (updateLeadOf(indices, lead) && !selectedIndicesBacking.equals(indices)) {
            selectedIndicesBacking.setAll(indices);
        }
    }

    /**
     * Sets the lead of rows that are about to be selected.
     *
     * @return whether the rows still have to be selected
     */
    private boolean updateLeadOf(List<Integer> indices, int lead) {
        upcomingIndices = indices;
        upcomingLead = lead;
        // Null again when a listener of the lead has changed the items: the rows are selected then.
        boolean finish = updateLead(lead) && upcomingIndices == indices;
        upcomingIndices = null;
        return finish;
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
        replaceSelection(new ArrayList<>(sorted), resolvedLead);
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
                    updateLead(survivor);
                } else {
                    replaceSelection(List.of(), -1);
                }
            }
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearSelection() {
        replaceSelection(List.of(), -1);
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
        Map<Object, Boolean> lost = new HashMap<>();
        if (itemKey != null) {
            putSelected(lost);
        }
        upcomingIndices = null;
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
        }
        observedItems = items;
        if (items != null) {
            items.addListener(weakItemsContentListener);
        }
        if (itemKey == null) {
            resolveSelectionForNewList();
        } else {
            findSelectionInNewList(lost);
        }
    }

    private void findSelectionInNewList(Map<Object, Boolean> lost) {
        BitSet added = new BitSet();
        added.set(0, getItemCount());
        List<Integer> indices = new ArrayList<>();
        int lead = findLost(lost, added, indices);
        publish(indices, lead < 0 && !indices.isEmpty() ? indices.get(indices.size() - 1) : lead);
    }

    // A list swap invalidates the old indices; re-resolve the lead item against the
    // new list (collapsing any multi-selection to that item), else clear.
    private void resolveSelectionForNewList() {
        boolean hadIndexedLead = getSelectedIndex() >= 0;
        T leadItem = getLeadItem();
        ObservableList<T> items = getItems();
        int index = (items != null && (leadItem != null || hadIndexedLead)) ? items.indexOf(leadItem) : -1;
        if (index >= 0) {
            List<Integer> indices = List.of(index);
            if (updateLeadOf(indices, index)) {
                // Also for the same row, because the new list may hold another equal item.
                selectedIndicesBacking.setAll(indices);
            }
        } else {
            // A lead listener must choose from the new rows even if it selects
            // the same index. A list listener may already have made that choice.
            if (!selectedIndicesBacking.isEmpty()) {
                selectedIndicesBacking.clear();
            }
            if (selectedIndicesBacking.isEmpty()) {
                updateLead(-1);
            }
        }
    }

    private void onItemsChanged(ListChangeListener.Change<? extends T> change) {
        IndexedSelectionMutationGuard.enter(this);
        try {
            if (getItemCount() == 0) {
                clearSelection();
                return;
            }
            // The source already contains the final rows. A partial remap can point
            // at an unrelated row or past the end during a disjoint removal.
            boolean replacing = isReplacingSelection();
            List<Integer> indices = new ArrayList<>(replacing ? upcomingIndices : selectedIndicesBacking);
            upcomingIndices = null;
            int lead = getSelectedIndex();
            int revertFrom = -1;
            Map<Object, Boolean> lost = new HashMap<>();
            BitSet added = new BitSet();
            if (itemKey != null && !replacing) {
                putAbsent(lost);
            }
            while (change.next()) {
                int from = change.getFrom();
                if (change.wasPermutated()) {
                    int to = change.getTo();
                    indices.replaceAll(i -> i >= from && i < to ? change.getPermutation(i) : i);
                    Collections.sort(indices);
                    if (lead >= from && lead < to) {
                        lead = change.getPermutation(lead);
                    }
                } else if (!change.wasUpdated()) {
                    int end = from + change.getRemovedSize();
                    int delta = change.getAddedSize() - change.getRemovedSize();
                    if (itemKey != null) {
                        for (int i : indices) {
                            if (i >= from && i < end) {
                                putLost(lost, change.getRemoved().get(i - from), i == lead);
                            }
                        }
                        added.set(from, change.getTo());
                    }
                    indices.removeIf(i -> i >= from && i < end);
                    if (delta != 0) {
                        indices.replaceAll(i -> i >= end ? i + delta : i);
                    }
                    if (lead >= end) {
                        lead += delta;
                    } else if (lead >= from) {
                        if (!change.wasAdded()) {
                            revertFrom = from;
                        }
                        lead = -1;
                    }
                }
            }

            int found = findLost(lost, added, indices);
            if (found >= 0) {
                lead = found;
            }
            if (lead < 0) {
                lead = resolveMissingLead(indices, revertFrom);
                if (lead >= 0) {
                    insertSorted(indices, lead);
                }
            }
            publish(indices, lead);
        } finally {
            IndexedSelectionMutationGuard.exit(this);
        }
    }

    private void publish(List<Integer> indices, int lead) {
        if (selectedIndicesBacking.equals(indices)) {
            // A replacement or update can change the items at unchanged indices.
            syncSelectedItems();
        } else {
            selectedIndicesBacking.setAll(indices);
        }
        // A listener on the remapped rows may have chosen another selection.
        if (selectedIndicesBacking.equals(indices)) {
            updateLead(lead);
        }
    }

    /**
     * Returns whether a listener of the lead runs before the other rows of the new selection are
     * set. The items it changes have to be followed from these rows. A listener that has moved the
     * lead elsewhere made a selection of its own.
     */
    private boolean isReplacingSelection() {
        return upcomingIndices != null && getSelectedIndex() == upcomingLead;
    }

    private Object keyOf(T item) {
        return item == null ? null : itemKey.apply(item);
    }

    private void putLost(Map<Object, Boolean> lost, T item, boolean isLead) {
        Object key = keyOf(item);
        if (key != null) {
            lost.putIfAbsent(key, isLead);
        }
    }

    /** Adds everything selected in the list that is about to be left. */
    private void putSelected(Map<Object, Boolean> lost) {
        if (isReplacingSelection()) {
            for (int index : upcomingIndices) {
                putLost(lost, observedItems.get(index), index == getSelectedIndex());
            }
            return;
        }
        putAbsent(lost);
        for (int i = 0; i < selectedIndicesBacking.size(); i++) {
            putLost(lost, selectedItemsBacking.get(i), selectedIndicesBacking.get(i) == getSelectedIndex());
        }
    }

    /** Adds the item that was selected before it was in the list. Once found, it is the lead. */
    private void putAbsent(Map<Object, Boolean> lost) {
        if (getSelectedIndex() < 0) {
            putLost(lost, getLeadItem(), true);
        }
    }

    /**
     * Looks among the added rows for the selected items that were taken out.
     *
     * @param lost    the keys of these items, each with whether it was the lead; emptied as they are found
     * @param added   the added rows
     * @param indices the sorted selected rows, to which the found ones are added
     * @return the new row of the lead, or {@code -1}
     */
    private int findLost(Map<Object, Boolean> lost, BitSet added, List<Integer> indices) {
        if (lost.isEmpty()) {
            return -1;
        }
        int lead = -1;
        for (int i = added.nextSetBit(0); i >= 0 && !lost.isEmpty(); i = added.nextSetBit(i + 1)) {
            Boolean wasLead = lost.remove(keyOf(getModelItem(i)));
            if (wasLead != null) {
                indices.add(i);
                lead = wasLead ? i : lead;
            }
        }
        Collections.sort(indices);
        return lead;
    }

    private int resolveMissingLead(List<Integer> indices, int revertFrom) {
        if (itemKey == null && getSelectedIndex() < 0 && getLeadItem() != null) {
            // An item that was selected before it was in the list joins the rows that stay selected.
            int index = getItems().indexOf(getLeadItem());
            if (index >= 0) {
                return index;
            }
        }
        if (!indices.isEmpty()) {
            return indices.get(indices.size() - 1);
        }
        if (revertFrom >= 0) {
            return selectPreviousOnRemoval ? RXMath.clamp(revertFrom - 1, 0, getItemCount() - 1) : -1;
        }
        if (itemKey != null) {
            // It was looked for by its key already.
            return -1;
        }
        // Re-resolve a replaced item, including an indexed null.
        return getSelectedIndex() >= 0 ? getItems().indexOf(getLeadItem()) : -1;
    }

    // ==================== Helpers ====================

    // Either notification can trigger a new selection. Only finish replacing
    // the indices if the lead still belongs to this operation.
    private boolean updateLead(int index) {
        return updateLead(index, getModelItem(index));
    }

    private boolean updateLead(int index, T item) {
        pendingItem = item;
        leadPending = true;
        setSelectedIndex(index);
        // Not when a listener has changed the items or the selection.
        boolean stillPending = leadPending;
        leadPending = false;
        pendingItem = null;
        if (getSelectedIndex() != index) {
            return false;
        }
        if (index >= 0) {
            setSelectedItem(getModelItem(index));
        } else if (stillPending) {
            setSelectedItem(item);
        }
        return getSelectedIndex() == index;
    }

    // A listener of the selected index runs before the selected item is set.
    private T getLeadItem() {
        return leadPending ? pendingItem : getSelectedItem();
    }

    private static void insertSorted(List<Integer> target, int index) {
        int pos = Collections.binarySearch(target, index);
        if (pos < 0) {
            target.add(-pos - 1, index);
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
