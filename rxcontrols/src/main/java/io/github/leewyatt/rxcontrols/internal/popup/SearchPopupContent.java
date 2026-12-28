package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSearchField.HistoryRow;
import io.github.leewyatt.rxcontrols.RXSearchField.Row;
import io.github.leewyatt.rxcontrols.RXSearchField.SuggestionRow;
import io.github.leewyatt.rxcontrols.RXSearchFieldCell;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import javafx.beans.binding.Bindings;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The content of the search field's popup: one variable-height {@link RXListView} of
 * recent searches and suggestions with a status area under it. The owner shows it in
 * a popup window under the field. Focus stays in the field; the list's selection
 * model is the highlight, and the owner drives it with the keyboard methods. The
 * status area is not a row: it is never highlighted or chosen and does not scroll
 * with the list. The content reports a chosen row, a removed recent search and every
 * highlight change to the owner; it does not write the field or the history itself.
 * Use on the JavaFX Application Thread.
 *
 * <p>The rows are cells of the list: the application's, from its cell factory, or
 * {@link RXSearchFieldCell}. The content adds what the popup needs to each cell it
 * creates and measures the rows with cells from the same factory.
 *
 * <p>CSS: style class {@code search-popup-content}; the rows are the cells of the
 * {@code .rx-list-view}; the status area is {@code .status-slot}.
 *
 * @param <T> the suggestion type
 */
public final class SearchPopupContent<T> extends VBox {

    // ==================== Constants ====================

    private static final int DEFAULT_VISIBLE_ROW_COUNT = 8;

    // ==================== Fields ====================

    private final SearchListView<T> list = new SearchListView<>(this);

    // Hands the text of a row to an application cell that asks the list for it.
    private final StringConverter<Row<T>> rowConverter = new StringConverter<>() {
        @Override
        public String toString(Row<T> row) {
            return rowText(row);
        }

        @Override
        public Row<T> fromString(String text) {
            return null;
        }
    };

    // Measure rows with the popup's styles; unmanaged and invisible beside the list.
    // They come from the same factory as the list's cells, one for each kind of row,
    // so neither swaps its content for every row it measures.
    private RXListCell<Row<T>> historyMeasureCell;
    private RXListCell<Row<T>> suggestionMeasureCell;

    // Under the list: the message, or the application's node in its place.
    private final Label message = new Label();
    private final StackPane statusSlot = new StackPane(message);

    private final RXSkinDisposer disposer = new RXSkinDisposer();
    // The field the popup opens under.
    private final Region anchor;

    private StringConverter<T> converter;
    // The application's factory, or null.
    private Callback<RXListView<Row<T>>, RXListCell<Row<T>>> cellFactory;
    private int visibleRowCount = DEFAULT_VISIBLE_ROW_COUNT;
    // The list skin's vertical scroll bar, found on first use.
    private ScrollBar verticalBar;

    private Consumer<Row<T>> onSubmit;
    private Consumer<String> onRemove;
    private Runnable onHighlightChanged;
    private boolean highlightReportedWithoutCell;

    // ==================== Constructor ====================

    /**
     * Creates the content without rows.
     *
     * @param anchor the field the popup opens under; the rows are measured at its
     *               width until the content has a width of its own
     */
    public SearchPopupContent(Region anchor) {
        this.anchor = Objects.requireNonNull(anchor, "anchor");
        getStyleClass().add("search-popup-content");
        getChildren().addAll(list, statusSlot);

        list.setFocusTraversable(false);
        list.setFixedCellSize(-1.0);
        list.setConverter(rowConverter);
        // Rows are highlighted, never checked. Bound, so a stylesheet cannot give them marks.
        disposer.registerBinding(list.selectionVisualModeProperty(),
                Bindings.createObjectBinding(() -> RXListView.SelectionVisualMode.ROW));
        list.setCellFactory(listCellFactory());
        replaceMeasureCells();
        // Without rows the list takes no room, so a status alone is as tall as itself.
        showList(false);

        message.getStyleClass().add("message");
        statusSlot.getStyleClass().add("status-slot");
        statusSlot.setManaged(false);
        statusSlot.setVisible(false);

        disposer.registerEventHandler(list, MouseEvent.MOUSE_CLICKED, this::onListClicked);
        disposer.registerListener(list.getSelectionModel().selectedIndexProperty(), (obs, oldIndex, newIndex) -> {
            if (onHighlightChanged != null) {
                onHighlightChanged.run();
            }
            highlightReportedWithoutCell = highlightedIndex() >= 0 && highlightedCell() == null;
        });
    }

    // ==================== Dispose ====================

    /**
     * Removes the listeners and drops the rows and the measuring cells; the list's
     * cells show no row any more.
     */
    public void dispose() {
        disposer.dispose();
        list.getItems().clear();
        dropMeasureCells();
        // The application's status node goes back to the application.
        statusSlot.getChildren().clear();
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

    // ==================== Rows and status ====================

    /**
     * Replaces the rows. The highlight is cleared; restore it with
     * {@link #indexOfSameRow(Row)} and {@link #highlight(int)}.
     *
     * @param rows the rows
     */
    public void setRows(List<Row<T>> rows) {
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
     * Returns whether there is nothing to show: no rows and no status.
     *
     * @return whether the content is empty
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
        refreshListCells();
    }

    /**
     * Sets the application's cell factory. Cells from the previous factory are
     * dropped.
     *
     * @param value the factory, or {@code null} for the built-in cells; a factory
     *              that returns {@code null} gets a built-in cell in its place
     */
    public void setCellFactory(Callback<RXListView<Row<T>>, RXListCell<Row<T>>> value) {
        if (value == cellFactory) {
            return;
        }
        cellFactory = value;
        replaceMeasureCells();
        refreshListCells();
    }

    /**
     * Sets how many rows the list shows before it scrolls; values below 1 count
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

    // A row scrolled into view, or a cell rebound to new rows, shows the highlighted
    // row only after the list's layout: report the highlight again once a cell shows it.
    void afterListLayout() {
        if (highlightReportedWithoutCell) {
            highlightReportedWithoutCell = false;
            if (onHighlightChanged != null && highlightedCell() != null) {
                onHighlightChanged.run();
            }
        }
    }

    // ==================== Mouse ====================

    // A click that no node inside the row consumed.
    private void onListClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        RXListCell<Row<T>> cell = enclosingRow(event.getTarget());
        if (cell == null || cell.isEmpty() || cell.getItem() == null) {
            return;
        }
        event.consume();
        if (onSubmit != null) {
            onSubmit.accept(cell.getItem());
        }
    }

    private RXListCell<Row<T>> enclosingRow(Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != list) {
            if (node instanceof RXListCell<?> cell && cell.getListView() == list) {
                @SuppressWarnings("unchecked")
                RXListCell<Row<T>> row = (RXListCell<Row<T>>) cell;
                return row;
            }
            node = node.getParent();
        }
        return null;
    }

    // From a cell: its remove button, or the application's own.
    void removeHistory(String text) {
        if (onRemove != null) {
            onRemove.accept(text);
        }
    }

    // ==================== Height ====================

    // The rows have different heights (a one-line recent search, a two-line book), so
    // the list is as tall as the first visible rows measure.
    double listPrefHeight(double width) {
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
        if (!(outer > 0.0)) {
            outer = anchor.getWidth();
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
        RXListCell<Row<T>> cell = list.getItems().get(index) instanceof SuggestionRow
                ? suggestionMeasureCell : historyMeasureCell;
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

    // A new factory instance makes the list create new cells, which drops the cells
    // of the previous factory and shows the suggestions with the current converter.
    private void refreshListCells() {
        list.setCellFactory(listCellFactory());
        list.requestLayout();
    }

    private Callback<RXListView<Row<T>>, RXListCell<Row<T>>> listCellFactory() {
        return view -> createCell();
    }

    // Every cell of the popup, the measuring ones too: the application's, or the
    // built-in one where there is no factory or the factory returns none.
    private RXListCell<Row<T>> createCell() {
        RXListCell<Row<T>> cell = cellFactory == null ? null : cellFactory.call(list);
        if (cell == null) {
            cell = new RXSearchFieldCell<>();
        }
        // Kept from the list, which would select the row under a press: only the keys
        // move the highlight, so it always matches the text in the field. A click
        // submits without it.
        cell.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
        return cell;
    }

    private void replaceMeasureCells() {
        dropMeasureCells();
        historyMeasureCell = createMeasureCell();
        suggestionMeasureCell = createMeasureCell();
    }

    private RXListCell<Row<T>> createMeasureCell() {
        RXListCell<Row<T>> cell = createCell();
        cell.updateListView(list);
        cell.setManaged(false);
        cell.setVisible(false);
        getChildren().add(cell);
        return cell;
    }

    private void dropMeasureCells() {
        if (historyMeasureCell != null) {
            historyMeasureCell.updateIndex(-1);
            suggestionMeasureCell.updateIndex(-1);
            getChildren().removeAll(historyMeasureCell, suggestionMeasureCell);
            historyMeasureCell = null;
            suggestionMeasureCell = null;
        }
    }
}
