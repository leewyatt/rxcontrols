package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.util.Callback;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The list of a suggestion / autocomplete popup. Owns the suggestion data model
 * (a swappable source mirrored into a stable {@link FilteredList}), the highlight
 * the owner moves with the keyboard methods, and mouse selection. The owner shows
 * the list in a popup window and decides what a chosen item does, including
 * whether the window closes, through {@link #setOnSuggestionSelected}.
 *
 * <p>Focus stays on the host editor — the list is not focus-traversable and is
 * never asked to take focus; navigation is expressed through the list's selection
 * model as a highlight cursor. Use on the JavaFX Application Thread.
 *
 * @param <T> suggestion item type
 */
public final class SuggestionListView<T> extends RXListView<T> {

    // ==================== Constants ====================

    /**
     * The style class of the popup window an owner shows the list in.
     */
    public static final String POPUP_STYLE_CLASS = "rx-suggestion-popup";
    private static final int DEFAULT_VISIBLE_ROW_COUNT = 8;

    // ==================== Fields ====================

    private final RXSkinDisposer disposer = new RXSkinDisposer();

    private int visibleRowCount = DEFAULT_VISIBLE_ROW_COUNT;
    private Consumer<T> onSuggestionSelected;
    // Marks items that are shown but not selectable (e.g. already-chosen chips when
    // duplicates are off). null = nothing disabled — the RXAutoCompleteField default.
    private Predicate<T> disabledPredicate;
    private boolean usingDefaultCellFactory = true;
    // When true, the first selectable row is highlighted on every refilter, so Enter
    // commits the top suggestion. Default false: the highlight starts empty and only
    // the arrow keys set it.
    private boolean autoHighlightFirst;

    // ==================== Constructor ====================

    /**
     * Creates an empty suggestion list.
     */
    public SuggestionListView() {
        // Focus stays on the host editor; the list is a passive highlight surface.
        setFocusTraversable(false);
        setItems(filtered);
        setCellFactory(disabledAwareCellFactory());

        disposer.registerListener(filtered, this::onFilteredChanged);
        disposer.registerListener(fixedCellSizeProperty(), this::requestLayout);
        disposer.registerEventHandler(this, MouseEvent.MOUSE_CLICKED, this::handleListClicked);

        // Observe the initial suggestions list too (mirrors RXListView's constructor):
        // a SimpleObjectProperty does not fire invalidated() for its initial value, so
        // without this a getSuggestions() mutation before the first setSuggestions()
        // would not reach the backing/filtered view.
        rebindSuggestions();
    }

    // ==================== Dispose ====================

    /**
     * Removes the listeners, including the one on the suggestion source.
     */
    public void dispose() {
        if (observedSuggestions != null) {
            observedSuggestions.removeListener(weakSuggestionsListener);
            observedSuggestions = null;
        }
        disposer.dispose();
    }

    // ==================== Keyboard bridge ====================

    /**
     * Moves the highlight cursor by {@code delta} rows (clamped to the filtered
     * range) and scrolls it into view. From no highlight, a positive delta lands on
     * the first row and a negative delta on the last. Drives the list's selection
     * model — focus stays on the editor.
     *
     * @param delta signed number of rows to move
     */
    public void moveHighlight(int delta) {
        MultipleSelectionModel<T> model = getSelectionModel();
        int count = filtered.size();
        if (model == null || count == 0) {
            return;
        }
        int step = delta >= 0 ? 1 : -1;
        int current = model.getSelectedIndex();
        int from;
        if (current < 0) {
            from = delta >= 0 ? 0 : count - 1;
        } else {
            from = Math.max(0, Math.min(count - 1, current + delta));
        }
        int next = nextSelectableIndex(from, step, count);
        if (next < 0) {
            // No selectable row in that direction: leave the highlight where it is.
            return;
        }
        model.select(next);
        scrollTo(next);
    }

    /**
     * Sets whether the first selectable row is auto-highlighted on each refilter
     * (default {@code false}). The owner passes whether the list is on screen: a
     * highlight made while it is not would still be there the next time it is
     * shown, even with the option off again, when showing it does not refilter.
     *
     * @param value        the auto-highlight-first flag
     * @param highlightNow whether enabling it also highlights the first selectable
     *                     row at once, if none is highlighted yet
     */
    public void setAutoHighlightFirst(boolean value, boolean highlightNow) {
        autoHighlightFirst = value;
        if (value && highlightNow && highlightedItem() == null) {
            highlightFirstSelectable();
        }
    }

    /** Highlights the first selectable row and scrolls it into view, or clears the highlight if none is selectable. */
    public void highlightFirstSelectable() {
        MultipleSelectionModel<T> model = getSelectionModel();
        if (model == null) {
            return;
        }
        int first = nextSelectableIndex(0, 1, filtered.size());
        if (first >= 0) {
            model.select(first);
            scrollTo(first);
        } else {
            model.clearSelection();
        }
    }

    /** First index at or past {@code from} in the {@code step} direction whose item is
     * selectable (not disabled); {@code -1} if none. */
    private int nextSelectableIndex(int from, int step, int count) {
        for (int i = from; i >= 0 && i < count; i += step) {
            if (!isItemDisabled(filtered.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the currently highlighted item, or {@code null} if none.
     *
     * @return the highlighted item
     */
    public T highlightedItem() {
        MultipleSelectionModel<T> model = getSelectionModel();
        return model == null ? null : model.getSelectedItem();
    }

    /**
     * Commits the currently highlighted item: runs the selection callback.
     *
     * @return the committed item, or {@code null} if nothing was highlighted
     */
    public T selectHighlighted() {
        T item = highlightedItem();
        if (item != null) {
            commit(item);
        }
        return item;
    }

    // ==================== Suggestions ====================

    // FilteredList's source is fixed at construction, so a stable backing list
    // always mirrors the current `suggestions` source; the FilteredList (and thus
    // filteredSuggestions) is never rebuilt, keeping its reference stable across
    // source swaps.
    private final ObservableList<T> backing = FXCollections.observableArrayList();
    private final FilteredList<T> filtered = new FilteredList<>(backing);
    private final ObservableList<T> filteredView = FXCollections.unmodifiableObservableList(filtered);

    private ObservableList<T> observedSuggestions;
    private final ListChangeListener<T> suggestionsListener = change -> syncBacking();
    private final WeakListChangeListener<T> weakSuggestionsListener =
            new WeakListChangeListener<>(suggestionsListener);

    private final ObjectProperty<ObservableList<T>> suggestions =
            new SimpleObjectProperty<>(this, "suggestions", FXCollections.observableArrayList()) {
                @Override
                protected void invalidated() {
                    rebindSuggestions();
                }
            };

    /**
     * The full suggestion source. The list may be replaced wholesale; a
     * {@code null} source is treated as empty. The read-only
     * {@link #getFilteredSuggestions() filtered view} stays reference-stable across
     * swaps.
     *
     * @return the suggestions property
     */
    public ObjectProperty<ObservableList<T>> suggestionsProperty() {
        return suggestions;
    }

    /**
     * Returns the suggestion source.
     *
     * @return the source list, or {@code null}
     */
    public ObservableList<T> getSuggestions() {
        return suggestions.get();
    }

    /**
     * Sets the suggestion source.
     *
     * @param value the source list, or {@code null} for empty
     */
    public void setSuggestions(ObservableList<T> value) {
        suggestions.set(value);
    }

    /**
     * Returns the read-only, reference-stable filtered view of the suggestions.
     *
     * @return the filtered suggestions
     */
    public ObservableList<T> getFilteredSuggestions() {
        return filteredView;
    }

    // ==================== Filter ====================

    private final ObjectProperty<Predicate<T>> filterPredicate =
            new SimpleObjectProperty<>(this, "filterPredicate") {
                @Override
                protected void invalidated() {
                    applyFilter();
                }
            };

    /**
     * The predicate selecting which suggestions are visible. {@code null} shows all.
     *
     * @return the filter-predicate property
     */
    public ObjectProperty<Predicate<T>> filterPredicateProperty() {
        return filterPredicate;
    }

    /**
     * Returns the filter predicate.
     *
     * @return the predicate, or {@code null}
     */
    public Predicate<T> getFilterPredicate() {
        return filterPredicate.get();
    }

    /**
     * Sets the filter predicate.
     *
     * @param value the predicate, or {@code null} to show all
     */
    public void setFilterPredicate(Predicate<T> value) {
        filterPredicate.set(value);
    }

    // ==================== Content config ====================

    /**
     * Sets the application's cell factory. A custom factory renders its own content
     * and is responsible for reflecting {@link #setDisabledPredicate disabled} items
     * visually; non-selectability is still enforced by the list regardless.
     * {@code null} restores the built-in cell, which greys disabled items.
     *
     * @param value the cell factory, or {@code null} for the built-in cell
     */
    public void setApplicationCellFactory(Callback<RXListView<T>, RXListCell<T>> value) {
        usingDefaultCellFactory = value == null;
        setCellFactory(value != null ? value : disabledAwareCellFactory());
    }

    /**
     * Sets the predicate marking items that are shown but not selectable (greyed,
     * skipped by keyboard, ignored by mouse). {@code null} (the default) disables
     * nothing. Call {@link #refreshDisabledState()} after the predicate's inputs change
     * while the list is on screen.
     *
     * @param predicate the disabled predicate, or {@code null} for none
     */
    public void setDisabledPredicate(Predicate<T> predicate) {
        this.disabledPredicate = predicate;
        refreshDisabledState();
    }

    /**
     * Re-evaluates the {@link #setDisabledPredicate disabled} state of the visible
     * cells (the default cell factory only). A no-op under a custom cell factory.
     */
    public void refreshDisabledState() {
        if (usingDefaultCellFactory) {
            // A fresh factory instance forces the list skin to recreate its cells, which
            // re-runs updateItem and thus re-reads the predicate; RXListView has no
            // lighter refresh hook.
            setCellFactory(disabledAwareCellFactory());
        }
    }

    private Callback<RXListView<T>, RXListCell<T>> disabledAwareCellFactory() {
        return view -> new RXListCell<T>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                    setDisable(false);
                } else {
                    setText(primaryText(item));
                    setDisable(isItemDisabled(item));
                }
            }
        };
    }

    private boolean isItemDisabled(T item) {
        return disabledPredicate != null && item != null && disabledPredicate.test(item);
    }

    /**
     * Sets the maximum number of rows shown before the list scrolls. Values below 1
     * are rendered as 1.
     *
     * @param value the visible row count
     */
    public void setVisibleRowCount(int value) {
        visibleRowCount = value;
        requestLayout();
    }

    // ==================== Callback ====================

    /**
     * Sets the callback for a committed suggestion: a clicked row, or the
     * highlighted one through {@link #selectHighlighted()}. A disabled item is
     * never committed.
     *
     * @param callback receives the item, or {@code null}
     */
    public void setOnSuggestionSelected(Consumer<T> callback) {
        onSuggestionSelected = callback;
    }

    // ==================== Size ====================

    /**
     * Returns the height of the visible rows: the filtered suggestions, up to the
     * visible row count, at the fixed cell size. Computed when layout asks, so the
     * CSS padding, border and row height in effect at that moment are what count.
     *
     * @param width the width, or {@code -1}
     * @return the preferred height
     */
    @Override
    protected double computePrefHeight(double width) {
        int count = filtered.size();
        // Empty reserves one row of height so the placeholder-when-empty node has
        // vertical room to render.
        int rows = (count == 0) ? 1 : Math.min(count, Math.max(1, visibleRowCount));
        double cell = getFixedCellSize();
        if (!(cell > 0.0)) {
            cell = DEFAULT_FIXED_CELL_SIZE;
        }
        return rows * cell + snappedTopInset() + snappedBottomInset();
    }

    // ==================== Internal ====================

    private void rebindSuggestions() {
        if (observedSuggestions != null) {
            observedSuggestions.removeListener(weakSuggestionsListener);
        }
        observedSuggestions = suggestions.get();
        if (observedSuggestions != null) {
            observedSuggestions.addListener(weakSuggestionsListener);
        }
        syncBacking();
    }

    private void syncBacking() {
        ObservableList<T> source = suggestions.get();
        if (source == null) {
            backing.clear();
        } else {
            backing.setAll(source);
        }
        afterFilteredSettled();
    }

    private void applyFilter() {
        filtered.setPredicate(filterPredicate.get());
        afterFilteredSettled();
    }

    private void onFilteredChanged() {
        MultipleSelectionModel<T> model = getSelectionModel();
        if (model != null) {
            model.clearSelection();
        }
        requestLayout();
    }

    /**
     * Re-applies the auto-highlight once the filtered list (and the list's own
     * selection-model reset, which fires during the change) has fully settled. Called
     * after {@code setPredicate}/{@code setAll} return, so the highlight is not wiped by
     * that reset.
     */
    private void afterFilteredSettled() {
        if (autoHighlightFirst) {
            highlightFirstSelectable();
        }
    }

    private void commit(T item) {
        if (isItemDisabled(item)) {
            // Single funnel for keyboard and mouse: a disabled item is never committed.
            return;
        }
        if (onSuggestionSelected != null) {
            onSuggestionSelected.accept(item);
        }
    }

    private void handleListClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        RXListCell<T> cell = enclosingCell(event.getTarget());
        if (cell != null && !cell.isEmpty() && !isItemDisabled(cell.getItem())) {
            T item = cell.getItem();
            MultipleSelectionModel<T> model = getSelectionModel();
            if (model != null) {
                model.select(item);
            }
            commit(item);
            event.consume();
        }
    }

    @SuppressWarnings("unchecked")
    private RXListCell<T> enclosingCell(Object target) {
        Node node = (target instanceof Node) ? (Node) target : null;
        while (node != null) {
            if (node instanceof RXListCell) {
                return (RXListCell<T>) node;
            }
            node = node.getParent();
        }
        return null;
    }
}
