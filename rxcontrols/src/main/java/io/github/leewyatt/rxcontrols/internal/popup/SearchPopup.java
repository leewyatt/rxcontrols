package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.SuggestionRow;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The popup of the search field: one variable-height {@link RXListView} of recent
 * searches and suggestions with a status area under it, anchored under the field
 * by {@link PopupSupport}. Focus stays in the field; the list's selection model is
 * the highlight, and the caller drives it with the keyboard methods. The status
 * area is not a row: it is never highlighted or chosen and does not scroll with the
 * list. The popup reports a chosen row, a removed recent search, every highlight
 * change and every hide to the caller; it does not write the field or the history
 * itself. Use on the JavaFX Application Thread.
 *
 * @param <T> the suggestion type
 */
public final class SearchPopup<T> {

    // ==================== Constants ====================

    private static final String POPUP_STYLE_CLASS = "rx-search-field-popup";
    private static final double POPUP_GAP = 4.0;
    private static final int DEFAULT_VISIBLE_ROW_COUNT = 8;

    private static final PseudoClass HISTORY_PSEUDO_CLASS = PseudoClass.getPseudoClass("history");
    private static final PseudoClass SUGGESTION_PSEUDO_CLASS = PseudoClass.getPseudoClass("suggestion");

    // ==================== Fields ====================

    // Sized when layout asks, so the styles in effect at that moment count.
    private final RXListView<Row<T>> list = new RXListView<>() {
        @Override
        protected double computePrefHeight(double width) {
            return listPrefHeight(width);
        }

        // Rows that wrap are taller in a narrower list: the parent asks for the height
        // at the width it gives, and asks again when the width changes.
        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }

        // A row scrolled into view, or a cell rebound to new rows, shows the highlighted
        // row only after this pass: report the highlight again once a cell shows it.
        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            if (highlightReportedWithoutCell) {
                highlightReportedWithoutCell = false;
                if (onHighlightChanged != null && highlightedCell() != null) {
                    onHighlightChanged.run();
                }
            }
        }
    };

    // Handed to the application's suggestion cells as their list view: the
    // suggestions and the converter, never in a scene.
    private final RXListView<T> shadowList = new RXListView<>();

    // The same for the application's history cells: the recent searches the popup shows.
    private final RXListView<String> historyShadowList = new RXListView<>();

    // Measure rows with the popup's styles; unmanaged and invisible beside the list.
    private final RowCell historyMeasureCell = new RowCell();
    private final RowCell suggestionMeasureCell = new RowCell();

    // Under the list: the message, or the application's node in its place.
    private final Label message = new Label();
    private final StackPane statusSlot = new StackPane(message);

    private final VBox container = new VBox(list, statusSlot, historyMeasureCell, suggestionMeasureCell);
    private final PopupSupport support;
    private final RXSkinDisposer disposer = new RXSkinDisposer();

    private StringConverter<T> converter;
    private Callback<RXListView<T>, RXListCell<T>> suggestionCellFactory;
    private Callback<RXListView<String>, RXListCell<String>> historyCellFactory;
    private int visibleRowCount = DEFAULT_VISIBLE_ROW_COUNT;
    private Node anchor;
    // The list skin's vertical scroll bar, found on first use.
    private ScrollBar verticalBar;

    private Consumer<Row<T>> onSubmit;
    private Consumer<String> onRemove;
    private Runnable onHighlightChanged;
    private boolean highlightReportedWithoutCell;

    // ==================== Constructor ====================

    /**
     * Creates an empty popup of a search field.
     */
    public SearchPopup() {
        this(POPUP_STYLE_CLASS);
    }

    /**
     * Creates an empty popup with a style class of its own on the popup window.
     *
     * @param popupStyleClass the style class of the popup window
     */
    public SearchPopup(String popupStyleClass) {
        list.setFocusTraversable(false);
        list.setFixedCellSize(-1.0);
        list.setCellFactory(rowCellFactory());
        // Without rows the list takes no room, so a status alone is as tall as itself.
        showList(false);

        for (RowCell cell : List.of(historyMeasureCell, suggestionMeasureCell)) {
            cell.updateListView(list);
            cell.setManaged(false);
            cell.setVisible(false);
        }
        message.getStyleClass().add("message");
        statusSlot.getStyleClass().add("status-slot");
        statusSlot.setManaged(false);
        statusSlot.setVisible(false);
        container.getStyleClass().add("container");

        support = new PopupSupport(container);
        support.setPopupStyleClass(Objects.requireNonNull(popupStyleClass, "popupStyleClass"));
        support.setOffset(0.0, POPUP_GAP);
        // Escape is the field's: its key filter closes the popup and consumes the key,
        // so the key does not go on to a dialog's cancel button.
        support.setHideOnEscape(false);

        disposer.registerEventHandler(list, MouseEvent.MOUSE_CLICKED, this::onListClicked);
        disposer.registerListener(list.getSelectionModel().selectedIndexProperty(), (obs, oldIndex, newIndex) -> {
            if (onHighlightChanged != null) {
                onHighlightChanged.run();
            }
            highlightReportedWithoutCell = highlightedIndex() >= 0 && highlightedCell() == null;
        });
    }

    // ==================== Lifecycle ====================

    /**
     * Shows the popup under the anchor.
     *
     * @param anchor the field
     */
    public void show(Node anchor) {
        this.anchor = anchor;
        support.show(anchor);
    }

    /**
     * Hides the popup. The hidden callback runs.
     */
    public void hide() {
        support.hide();
    }

    /**
     * Returns the showing state.
     *
     * @return the read-only showing property
     */
    public ReadOnlyBooleanProperty showingProperty() {
        return support.showingProperty();
    }

    /**
     * Releases the popup window and drops the cells, the application's included.
     */
    public void dispose() {
        disposer.dispose();
        support.dispose();
        list.getItems().clear();
        shadowList.getItems().clear();
        historyShadowList.getItems().clear();
        historyMeasureCell.updateIndex(-1);
        suggestionMeasureCell.updateIndex(-1);
        historyMeasureCell.dropInnerCells();
        suggestionMeasureCell.dropInnerCells();
        // The application's status node goes back to the application.
        statusSlot.getChildren().clear();
        anchor = null;
        onSubmit = null;
        onRemove = null;
        onHighlightChanged = null;
    }

    // ==================== Callbacks ====================

    /**
     * Sets the callback for a row the user chose with the mouse.
     *
     * @param callback the callback, or {@code null}
     */
    public void setOnSubmit(Consumer<Row<T>> callback) {
        onSubmit = callback;
    }

    /**
     * Sets the callback for a recent search removed with its remove button.
     *
     * @param callback receives the recent search's text, or {@code null}
     */
    public void setOnRemove(Consumer<String> callback) {
        onRemove = callback;
    }

    /**
     * Sets the callback run whenever the highlight moves, appears or goes, and again
     * after the next layout when no cell showed the highlighted row yet.
     *
     * @param callback the callback, or {@code null}
     */
    public void setOnHighlightChanged(Runnable callback) {
        onHighlightChanged = callback;
    }

    /**
     * Sets the callback run on every hide, including the popup's own auto-hide.
     *
     * @param callback the callback, or {@code null}
     */
    public void setOnHidden(Runnable callback) {
        support.setOnHidden(callback);
    }

    // ==================== Content ====================

    /**
     * Replaces the rows. The highlight is cleared; restore it with
     * {@link #indexOfSameRow(Row)} and {@link #highlight(int)}.
     *
     * @param rows        the rows
     * @param suggestions the suggestions the suggestion rows index into
     */
    public void setRows(List<Row<T>> rows, List<T> suggestions) {
        shadowList.getItems().setAll(suggestions);
        List<String> recent = new ArrayList<>();
        for (Row<T> row : rows) {
            if (row instanceof HistoryRow<T> history) {
                recent.add(history.text());
            }
        }
        historyShadowList.getItems().setAll(recent);
        clearHighlight();
        list.getItems().setAll(rows);
        clearHighlight();
        showList(!rows.isEmpty());
    }

    private void showList(boolean shown) {
        list.setManaged(shown);
        list.setVisible(shown);
    }

    /**
     * Returns the rows.
     *
     * @return the rows; read only
     */
    public List<Row<T>> rows() {
        return list.getItems();
    }

    /**
     * Shows a message under the rows, or hides the status area.
     *
     * @param text the message, or {@code null} for no status
     */
    public void setStatus(String text) {
        message.setText(text);
        statusSlot.setManaged(text != null);
        statusSlot.setVisible(text != null);
    }

    /**
     * Sets the node the status area shows in place of the message.
     *
     * @param content the node, or {@code null} for the message
     */
    public void setStatusContent(Node content) {
        statusSlot.getChildren().setAll(content == null ? message : content);
    }

    /**
     * Returns whether the popup has nothing to show: no rows and no status.
     *
     * @return whether the popup is empty
     */
    public boolean isEmpty() {
        return list.getItems().isEmpty() && !statusSlot.isManaged();
    }

    /**
     * Sets the converter of the suggestion text.
     *
     * @param value the converter, or {@code null} for {@code toString()}
     */
    public void setConverter(StringConverter<T> value) {
        converter = value;
        shadowList.setConverter(value);
        refreshCells();
    }

    /**
     * Sets the factory of the application's suggestion cells. Cells from the previous
     * factory are dropped.
     *
     * @param value the factory, or {@code null} for the built-in text rows
     */
    public void setSuggestionCellFactory(Callback<RXListView<T>, RXListCell<T>> value) {
        suggestionCellFactory = value;
        refreshCells();
    }

    /**
     * Sets the factory of the application's history cells. A cell draws the recent
     * search between the history icon and the remove button, which stay the popup's.
     * Cells from the previous factory are dropped.
     *
     * @param value the factory, or {@code null} for the built-in text
     */
    public void setHistoryCellFactory(Callback<RXListView<String>, RXListCell<String>> value) {
        historyCellFactory = value;
        refreshCells();
    }

    /**
     * Sets how many rows the popup shows before it scrolls; values below 1 count
     * as 1.
     *
     * @param value the visible row count
     */
    public void setVisibleRowCount(int value) {
        visibleRowCount = value;
        list.requestLayout();
    }

    /**
     * Returns the text a suggestion shows: its converter text, or {@code toString()}.
     *
     * @param item the suggestion
     * @return the text, never {@code null}
     */
    public String displayText(T item) {
        String text = converter != null ? converter.toString(item) : (item == null ? null : item.toString());
        return text == null ? "" : text;
    }

    /**
     * Returns the text of a row: a recent search's text or a suggestion's text.
     *
     * @param row the row
     * @return the text; {@code ""} for {@code null}
     */
    public String rowText(Row<T> row) {
        if (row instanceof HistoryRow<T> history) {
            return history.text();
        }
        if (row instanceof SuggestionRow<T> suggestion) {
            return displayText(suggestion.item());
        }
        return "";
    }

    // ==================== Highlight ====================

    /**
     * Returns the index of the highlighted row.
     *
     * @return the index, or {@code -1} for no highlight
     */
    public int highlightedIndex() {
        MultipleSelectionModel<Row<T>> model = list.getSelectionModel();
        return model == null ? -1 : model.getSelectedIndex();
    }

    /**
     * Returns the highlighted row.
     *
     * @return the row, or {@code null} for no highlight
     */
    public Row<T> highlightedRow() {
        int index = highlightedIndex();
        return index < 0 || index >= list.getItems().size() ? null : list.getItems().get(index);
    }

    /**
     * Returns the cell showing the highlighted row, for a screen reader.
     *
     * @return the cell, or {@code null} when no row is highlighted or no cell shows
     *         the highlighted row yet
     */
    public Node highlightedCell() {
        int index = highlightedIndex();
        if (index < 0) {
            return null;
        }
        // Until the next layout, the cell at the index may still show the row that was
        // there before new rows came.
        Object cell = list.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, index);
        return cell instanceof RXListCell<?> rowCell && rowCell.getItem() == list.getItems().get(index)
                ? rowCell : null;
    }

    /**
     * Highlights a row and scrolls it into view; an index out of range clears the
     * highlight.
     *
     * @param index the row index
     */
    public void highlight(int index) {
        MultipleSelectionModel<Row<T>> model = list.getSelectionModel();
        if (model == null) {
            return;
        }
        if (index < 0 || index >= list.getItems().size()) {
            model.clearSelection();
            return;
        }
        model.clearAndSelect(index);
        list.scrollTo(index);
    }

    /**
     * Clears the highlight.
     */
    public void clearHighlight() {
        MultipleSelectionModel<Row<T>> model = list.getSelectionModel();
        if (model != null) {
            model.clearSelection();
        }
    }

    /**
     * Moves the highlight one row down; from no highlight to the first row, from the
     * last row to no highlight.
     *
     * @return the new index, or {@code -1} for no highlight
     */
    public int moveDown() {
        int current = highlightedIndex();
        highlight(current < 0 ? 0 : current + 1);
        return highlightedIndex();
    }

    /**
     * Moves the highlight one row up; from no highlight to the last row, from the
     * first row to no highlight.
     *
     * @return the new index, or {@code -1} for no highlight
     */
    public int moveUp() {
        int current = highlightedIndex();
        highlight(current < 0 ? list.getItems().size() - 1 : current - 1);
        return highlightedIndex();
    }

    /**
     * Moves the highlight by a page: first to the last (Page Down) or first (Page Up)
     * visible row, then a page further, stopping at either end. From no highlight it
     * goes to the first or the last row.
     *
     * @param direction {@code 1} for Page Down, {@code -1} for Page Up
     * @return the new index, or {@code -1} for no highlight
     */
    public int page(int direction) {
        int count = list.getItems().size();
        if (count == 0) {
            return -1;
        }
        int current = highlightedIndex();
        int target;
        if (current < 0) {
            target = direction > 0 ? 0 : count - 1;
        } else {
            RXListView.VisibleRange range = list.getVisibleRange();
            int visibleRows = range.isEmpty() ? 1 : Math.max(1, range.lastIndex() - range.firstIndex() + 1);
            int step = Math.max(1, visibleRows - 1);
            if (direction > 0) {
                int bottom = range.isEmpty() ? current : range.lastIndex();
                target = current < bottom ? bottom : Math.min(count - 1, current + step);
            } else {
                int top = range.isEmpty() ? current : range.firstIndex();
                target = current > top ? top : Math.max(0, current - step);
            }
        }
        highlight(target);
        return highlightedIndex();
    }

    /**
     * Highlights the row at the index, or the last row when the index is past the
     * end: where the highlight lands after the highlighted row was removed.
     *
     * @param index the index the removed row had
     * @return the new index, or {@code -1} when there is no row
     */
    public int highlightNear(int index) {
        highlight(Math.max(0, Math.min(index, list.getItems().size() - 1)));
        return highlightedIndex();
    }

    /**
     * Returns the index of the row showing the same thing: a recent search with the
     * same text, or a suggestion that {@code equals} it.
     *
     * @param row the row, or {@code null}
     * @return the index, or {@code -1}
     */
    public int indexOfSameRow(Row<T> row) {
        List<Row<T>> rows = list.getItems();
        for (int i = 0; i < rows.size(); i++) {
            if (SearchRows.sameRow(row, rows.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Scrolls the list back to its first row.
     */
    public void scrollToTop() {
        if (!list.getItems().isEmpty()) {
            list.scrollTo(0, RXScrollAlignment.START);
        }
    }

    // ==================== Mouse ====================

    private void onListClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        RowCell cell = enclosingRowCell(event.getTarget());
        if (cell == null || cell.isEmpty() || cell.getItem() == null) {
            return;
        }
        event.consume();
        if (onSubmit != null) {
            onSubmit.accept(cell.getItem());
        }
    }

    private RowCell enclosingRowCell(Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != list) {
            if (node instanceof SearchPopup<?>.RowCell cell && cell.owner() == this) {
                @SuppressWarnings("unchecked")
                RowCell rowCell = (RowCell) cell;
                return rowCell;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Height ====================

    // The rows have different heights (a one-line recent search, a two-line book), so
    // the list is as tall as the first visible rows measure.
    private double listPrefHeight(double width) {
        double rowWidth = measureWidth(width);
        List<Row<T>> rows = list.getItems();
        int limit = Math.max(1, visibleRowCount);
        if (rowWidth > 0.0 && rows.size() > limit) {
            // The list will scroll, and its rows are narrower by the scroll bar.
            rowWidth = Math.max(0.0, rowWidth - scrollBarBreadth());
        }
        boolean firstSuggestionMeasured = false;
        double height = 0.0;
        for (int i = 0; i < rows.size(); i++) {
            Row<T> row = rows.get(i);
            if (i < limit) {
                double rowHeight = measure(i, rowWidth);
                height += list.snapSizeY(rowHeight);
                if (!firstSuggestionMeasured && row instanceof SuggestionRow) {
                    firstSuggestionMeasured = true;
                    updateEstimatedCellSize(rowHeight);
                }
            } else if (row instanceof SuggestionRow) {
                // Nothing further adds height; the first suggestion still sets the estimate.
                if (!firstSuggestionMeasured) {
                    updateEstimatedCellSize(measure(i, rowWidth));
                }
                break;
            }
        }
        historyMeasureCell.updateIndex(-1);
        suggestionMeasureCell.updateIndex(-1);
        return list.snapSizeY(height) + list.snappedTopInset() + list.snappedBottomInset();
    }

    private double measureWidth(double width) {
        double outer = width > 0.0 ? width : list.getWidth();
        if (!(outer > 0.0) && anchor instanceof Region region) {
            outer = region.getWidth();
        }
        return outer > 0.0 ? Math.max(0.0, outer - list.snappedLeftInset() - list.snappedRightInset()) : -1.0;
    }

    private double scrollBarBreadth() {
        if (verticalBar == null || verticalBar.getParent() == null || verticalBar.getParent().getParent() != list) {
            verticalBar = null;
            for (Node node : list.lookupAll(".scroll-bar")) {
                if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL
                        && bar.getParent() != null && bar.getParent().getParent() == list) {
                    verticalBar = bar;
                    break;
                }
            }
        }
        return verticalBar == null ? 0.0 : list.snapSizeX(verticalBar.prefWidth(-1));
    }

    private double measure(int index, double width) {
        RowCell cell = list.getItems().get(index) instanceof SuggestionRow ? suggestionMeasureCell : historyMeasureCell;
        cell.updateIndex(index);
        cell.applyCss();
        return cell.prefHeight(width);
    }

    // Unmeasured suggestions far down the list are sized from this until they scroll
    // into view; the first suggestion is the closest guess for the rest.
    private void updateEstimatedCellSize(double height) {
        if (height > 0.0 && height != list.getEstimatedCellSize()) {
            list.setEstimatedCellSize(height);
        }
    }

    // ==================== Cells ====================

    // A new factory instance makes the list create new cells, which drops the
    // application's cells of the previous factory and re-renders the text rows.
    private void refreshCells() {
        list.setCellFactory(rowCellFactory());
        historyMeasureCell.dropInnerCells();
        suggestionMeasureCell.dropInnerCells();
        list.requestLayout();
    }

    private Callback<RXListView<Row<T>>, RXListCell<Row<T>>> rowCellFactory() {
        return view -> new RowCell();
    }

    /**
     * The application's cell inside one row: created once per row cell and per
     * factory, never per item.
     *
     * @param <E> the item type of the application's cell
     */
    private static final class EmbeddedCell<E> {

        private RXListCell<E> cell;
        private Callback<RXListView<E>, RXListCell<E>> factory;

        // The cell of the factory, created on first use; null without a factory, or
        // when the factory returns none.
        RXListCell<E> resolve(Callback<RXListView<E>, RXListCell<E>> current, RXListView<E> shadow) {
            if (current == null) {
                drop();
                return null;
            }
            if (cell == null || factory != current) {
                drop();
                RXListCell<E> created = current.call(shadow);
                if (created == null) {
                    return null;
                }
                created.updateListView(shadow);
                // The row is the list item: it takes the clicks, hover and the
                // screen reader's focus; the application's cell only draws.
                created.setMouseTransparent(true);
                created.setFocusTraversable(false);
                created.setAccessibleRole(AccessibleRole.NODE);
                if (created.getMaxHeight() == Region.USE_COMPUTED_SIZE) {
                    // The row fills its graphic up to the graphic's maximum height. A
                    // cell's computed maximum is its height for an unlimited width, so
                    // content that wraps at the row's width would be cut to one line.
                    created.setMaxHeight(Double.MAX_VALUE);
                }
                cell = created;
                factory = current;
            }
            return cell;
        }

        RXListCell<E> cell() {
            return cell;
        }

        void release() {
            if (cell != null && cell.getIndex() >= 0) {
                cell.updateIndex(-1);
            }
        }

        void drop() {
            release();
            cell = null;
            factory = null;
        }
    }

    /**
     * One row of the popup. The same cell shows either kind of row as it is reused;
     * every sub-node is a field, created once.
     */
    private final class RowCell extends RXListCell<Row<T>> {

        private final Region historyIcon = new Region();
        private final Label historyLabel = new Label();
        private final Region removeIcon = new Region();
        private final StackPane removeButton = new StackPane(removeIcon);
        private final HBox historyContainer = new HBox(historyIcon, historyLabel, removeButton);

        // The application's cells, each created the first time this row shows a row
        // of its kind.
        private final EmbeddedCell<T> suggestionInner = new EmbeddedCell<>();
        private final EmbeddedCell<String> historyInner = new EmbeddedCell<>();

        RowCell() {
            historyIcon.getStyleClass().add("history-icon");
            RXSizing.lockToPrefSize(historyIcon);
            historyIcon.setMouseTransparent(true);
            historyLabel.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(historyLabel, Priority.ALWAYS);
            removeIcon.getStyleClass().add("icon");
            RXSizing.lockToPrefSize(removeIcon);
            removeIcon.setMouseTransparent(true);
            removeButton.getStyleClass().add("remove-button");
            removeButton.setAccessibleRole(AccessibleRole.BUTTON);
            historyContainer.getStyleClass().add("container");
            historyContainer.setAlignment(Pos.CENTER_LEFT);

            // The row is removed on click, not on press: a press that changed the list
            // would rebind this cell to the next row, and the click would submit it.
            removeButton.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
            removeButton.addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
            removeButton.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onRemoveClicked);
            // Kept from the list, which would select the row under a press: only the keys
            // move the highlight, so it always matches the text in the field. A click
            // submits without it.
            addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
            selectedProperty().addListener((obs, wasSelected, selected) -> {
                RXListCell<?> inner = getItem() instanceof SuggestionRow ? suggestionInner.cell()
                        : getItem() instanceof HistoryRow ? historyInner.cell() : null;
                if (inner != null) {
                    inner.updateSelected(selected);
                }
            });
        }

        SearchPopup<T> owner() {
            return SearchPopup.this;
        }

        // A recent search is read as one, and a suggestion by its converter text, whatever
        // the application's cell draws.
        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            if (attribute == AccessibleAttribute.TEXT && !isEmpty()) {
                Row<T> row = getItem();
                if (row instanceof HistoryRow<T> history) {
                    return Translations.format("RXSearchField.recentSearch", history.text());
                }
                if (row instanceof SuggestionRow<T> suggestion) {
                    return displayText(suggestion.item());
                }
            }
            return super.queryAccessibleAttribute(attribute, parameters);
        }

        @Override
        protected void updateItem(Row<T> row, boolean empty) {
            super.updateItem(row, empty);
            boolean shown = !empty && row != null;
            pseudoClassStateChanged(HISTORY_PSEUDO_CLASS, shown && row instanceof HistoryRow);
            pseudoClassStateChanged(SUGGESTION_PSEUDO_CLASS, shown && row instanceof SuggestionRow);
            if (!(shown && row instanceof SuggestionRow)) {
                suggestionInner.release();
            }
            if (!(shown && row instanceof HistoryRow)) {
                historyInner.release();
            }
            if (!shown) {
                setText(null);
                setGraphic(null);
                return;
            }
            if (row instanceof HistoryRow<T> history) {
                removeButton.setAccessibleText(Translations.format("RXSearchField.removeHistory", history.text()));
                RXListCell<String> inner = historyInner.resolve(historyCellFactory, historyShadowList);
                if (inner == null) {
                    historyLabel.setText(history.text());
                    showHistoryContent(historyLabel);
                } else {
                    // Recent searches come first, so the row's index is its index among them.
                    inner.updateIndex(getIndex());
                    inner.updateSelected(isSelected());
                    showHistoryContent(inner);
                }
                showGraphic(historyContainer);
            } else if (row instanceof SuggestionRow<T> suggestion) {
                RXListCell<T> inner = suggestionInner.resolve(suggestionCellFactory, shadowList);
                if (inner == null) {
                    showText(displayText(suggestion.item()));
                } else {
                    inner.updateIndex(suggestion.index());
                    inner.updateSelected(isSelected());
                    showGraphic(inner);
                }
            }
        }

        private void showText(String text) {
            setGraphic(null);
            setContentDisplay(ContentDisplay.LEFT);
            setText(text);
        }

        private void showGraphic(Node graphic) {
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setGraphic(graphic);
        }

        // Between the history icon and the remove button: the built-in label, or the
        // application's cell in its place, taking the width the two leave.
        private void showHistoryContent(Region content) {
            final int contentIndex = 1;
            if (historyContainer.getChildren().get(contentIndex) != content) {
                if (content.getMaxWidth() == Region.USE_COMPUTED_SIZE) {
                    content.setMaxWidth(Double.MAX_VALUE);
                }
                HBox.setHgrow(content, Priority.ALWAYS);
                historyContainer.getChildren().set(contentIndex, content);
            }
        }

        void dropInnerCells() {
            if (suggestionInner.cell() != null && getGraphic() == suggestionInner.cell()) {
                setGraphic(null);
            }
            showHistoryContent(historyLabel);
            suggestionInner.drop();
            historyInner.drop();
        }

        private void onRemoveClicked(MouseEvent event) {
            event.consume();
            if (event.getButton() == MouseButton.PRIMARY && getItem() instanceof HistoryRow<T> history
                    && onRemove != null) {
                onRemove.accept(history.text());
            }
        }
    }
}
