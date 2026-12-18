package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.scene.control.FocusModel;
import javafx.scene.control.MultipleSelectionModel;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Reusable index-based focus model for virtualized, data-driven RX controls (such
 * as {@code RXTileView} and {@code RXMasonryView}), owned by the skin and never
 * exposed on the control (those views are a single Tab stop; cells are not
 * focusable). It tracks a {@code focusedIndex} that drives the keyboard focus ring,
 * and shifts that index as the items list mutates so focus follows the same item.
 *
 * <p>It reads the lead from a supplied selection model (rather than a fixed
 * control) so it stays decoupled from any one control and survives selection-model
 * swaps.</p>
 *
 * @param <T> the item type
 */
class IndexedFocusModel<T> extends FocusModel<T> {

    private final ObservableValue<? extends ObservableList<T>> itemsProperty;
    private final Supplier<MultipleSelectionModel<T>> selectionModelSupplier;

    private final ListChangeListener<T> itemsContentListener = this::onItemsChanged;
    private final WeakListChangeListener<T> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);
    private final InvalidationListener itemsSwapListener;
    private final WeakInvalidationListener weakItemsSwapListener;
    private ObservableList<T> observedItems;
    // The selection model observes item mutations before focus; keep the last
    // explicit focus/selection relationship so removals do not infer it afterward.
    private boolean focusedSelectionLead;

    IndexedFocusModel(ObservableValue<? extends ObservableList<T>> itemsProperty,
                        Supplier<MultipleSelectionModel<T>> selectionModelSupplier) {
        this.itemsProperty = itemsProperty;
        this.selectionModelSupplier = selectionModelSupplier;
        itemsSwapListener = obs -> attachItems(getItems());
        weakItemsSwapListener = new WeakInvalidationListener(itemsSwapListener);
        itemsProperty.addListener(weakItemsSwapListener);
        attachItems(getItems());
    }

    @Override
    protected int getItemCount() {
        ObservableList<T> items = getItems();
        return items == null ? 0 : items.size();
    }

    @Override
    protected T getModelItem(int index) {
        ObservableList<T> items = getItems();
        if (items == null || index < 0 || index >= items.size()) {
            return null;
        }
        return items.get(index);
    }

    private void attachItems(ObservableList<T> items) {
        int previousIndex = getFocusedIndex();
        T focusedItem = getFocusedItem();
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
        }
        observedItems = items;
        if (items != null) {
            items.addListener(weakItemsContentListener);
        }
        // Follow the original item if it still exists in the new list.
        int index = items != null && (focusedItem != null || previousIndex >= 0) ? items.indexOf(focusedItem) : -1;
        // Reselecting the same index during a swap fires no index change.
        // Refresh focus only if the new row there is the current selection lead.
        if (index < 0 && items != null && previousIndex >= 0 && previousIndex < items.size()) {
            MultipleSelectionModel<T> model = selectionModelSupplier.get();
            if (model != null && model.getSelectedIndex() == previousIndex
                    && Objects.equals(model.getSelectedItem(), items.get(previousIndex))) {
                index = previousIndex;
            }
        }
        focus(index);
        syncSelectionLeadState();
    }

    void moveItemsObserversToEnd() {
        // Selection owns the lead semantics. Keep focus after it both for the current
        // items list and for future list swaps.
        itemsProperty.removeListener(weakItemsSwapListener);
        itemsProperty.addListener(weakItemsSwapListener);
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
            observedItems.addListener(weakItemsContentListener);
        }
    }

    private void onItemsChanged(ListChangeListener.Change<? extends T> change) {
        int focusedIndex = getFocusedIndex();
        if (focusedIndex < 0) {
            focusedSelectionLead = false;
            return;
        }
        boolean removedFocusWasSelectionLead = focusedSelectionLead;
        int removedFocusedFrom = -1;
        boolean replacedFocused = false;
        int itemCount = getItemCount();
        int previousItemCount = itemCount;
        while (change.next()) {
            if (change.wasPermutated()) {
                if (focusedIndex >= change.getFrom() && focusedIndex < change.getTo()) {
                    focusedIndex = change.getPermutation(focusedIndex);
                }
            } else if (!change.wasUpdated()) {
                int from = change.getFrom();
                int removed = change.getRemovedSize();
                int delta = change.getAddedSize() - removed;
                previousItemCount -= delta;
                if (focusedIndex >= from + removed) {
                    focusedIndex += delta;
                } else if (focusedIndex >= from) {
                    if (removed > 0 && change.getAddedSize() == 0) {
                        removedFocusedFrom = from;
                    } else {
                        replacedFocused = true;
                    }
                    focusedIndex = -1;
                }
            }
        }
        // If the list was empty, an earlier listener set focus on the new items.
        if (previousItemCount == 0) {
            syncSelectionLeadState();
            return;
        }
        if (focusedIndex < 0 && replacedFocused && itemCount > 0) {
            // A replace (e.g. items.setAll) may retain the focused item; re-resolve it
            // by item equality — like attachItems — so the focus ring follows the item,
            // matching the selection model's re-resolution of its lead.
            ObservableList<T> items = getItems();
            int retained = items == null ? -1 : items.indexOf(getFocusedItem());
            if (retained >= 0) {
                focusedIndex = retained;
            }
        }
        if (focusedIndex < 0 && removedFocusedFrom >= 0 && itemCount > 0) {
            int selectionLead = selectionLead();
            if (removedFocusWasSelectionLead && selectionLead >= 0 && selectionLead < itemCount) {
                focusedIndex = selectionLead;
            } else {
                focusedIndex = RXMath.clamp(removedFocusedFrom - 1, 0, itemCount - 1);
            }
        }
        if (focusedIndex != getFocusedIndex()) {
            focus(focusedIndex < 0 || focusedIndex >= itemCount ? -1 : focusedIndex);
        }
        syncSelectionLeadState();
    }

    void syncSelectionLeadState() {
        int focusedIndex = getFocusedIndex();
        focusedSelectionLead = focusedIndex >= 0 && focusedIndex == selectionLead();
    }

    private int selectionLead() {
        MultipleSelectionModel<T> selectionModel = selectionModelSupplier.get();
        return selectionModel == null ? -1 : selectionModel.getSelectedIndex();
    }

    private ObservableList<T> getItems() {
        return itemsProperty.getValue();
    }
}
