package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Callback;

import java.util.List;
import java.util.function.Consumer;

/**
 * The list of a filter field's history popup: one row for each earlier filter
 * text, every row as tall as the list's fixed cell size. The owner shows it in a
 * popup window under the field. Focus stays in the field; the selection model is
 * the highlight, and the owner moves it with the keyboard methods. The list
 * reports a picked entry, an entry removed with the built-in row's button and
 * every highlight change to the owner; it does not write the field or the history
 * itself. Use on the JavaFX Application Thread.
 *
 * <p>CSS: the built-in row has the style class {@code filter-history-cell} beside
 * the list cell's own; its content is {@code .container}, holding
 * {@code .history-icon}, the {@code .label} and {@code .remove-button > .icon}.
 */
public final class FilterHistoryListView extends RXListView<String> {

    // ==================== Fields ====================

    private final RXSkinDisposer disposer = new RXSkinDisposer();
    private final Callback<RXListView<String>, RXListCell<String>> builtInCellFactory =
            view -> new HistoryCell();

    private int visibleRowCount = RXFilterField.DEFAULT_VISIBLE_ROW_COUNT;
    private Consumer<String> onPick;
    private Consumer<String> onRemove;
    private Runnable onHighlightChanged;
    private boolean highlightReportedWithoutCell;

    // ==================== Constructor ====================

    /**
     * Creates the list without entries, with the built-in rows.
     */
    public FilterHistoryListView() {
        setFocusTraversable(false);
        setCellFactory(builtInCellFactory);
        // Rows are highlighted, never checked. Bound, so a stylesheet cannot give them marks.
        disposer.registerBinding(selectionVisualModeProperty(),
                Bindings.createObjectBinding(() -> SelectionVisualMode.ROW));

        disposer.registerEventHandler(this, MouseEvent.MOUSE_CLICKED, this::onClicked);
        disposer.registerListener(fixedCellSizeProperty(), this::requestLayout);
        disposer.registerListener(getSelectionModel().selectedIndexProperty(), (obs, oldIndex, newIndex) -> {
            if (onHighlightChanged != null) {
                onHighlightChanged.run();
            }
            highlightReportedWithoutCell = highlightedIndex() >= 0 && highlightedCell() == null;
        });
    }

    // ==================== Dispose ====================

    /**
     * Removes the listeners and drops the entries.
     */
    public void dispose() {
        disposer.dispose();
        getItems().clear();
        onPick = null;
        onRemove = null;
        onHighlightChanged = null;
    }

    // ==================== Callbacks ====================

    /**
     * Sets the callback for an entry the user picked with the mouse.
     *
     * @param callback receives the entry, or {@code null}
     */
    public void setOnPick(Consumer<String> callback) {
        onPick = callback;
    }

    /**
     * Sets the callback for an entry removed with the button of its built-in row.
     *
     * @param callback receives the entry, or {@code null}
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

    // ==================== Entries and cells ====================

    /**
     * Replaces the entries. The highlight is cleared.
     *
     * @param entries the entries, most recent first
     */
    public void setEntries(List<String> entries) {
        clearHighlight();
        getItems().setAll(entries);
        clearHighlight();
    }

    /**
     * Sets the application's cell factory.
     *
     * @param value the factory, or {@code null} for the built-in rows
     */
    public void setApplicationCellFactory(Callback<RXListView<String>, RXListCell<String>> value) {
        setCellFactory(value == null ? builtInCellFactory : value);
    }

    /**
     * Sets how many rows the list shows before it scrolls; values below 1 count
     * as 1.
     *
     * @param value the visible row count
     */
    public void setVisibleRowCount(int value) {
        visibleRowCount = value;
        requestLayout();
    }

    // ==================== Size ====================

    /**
     * Returns the height of the visible rows: the entries, up to the visible row
     * count, at the fixed cell size.
     *
     * @param width the width, or {@code -1}
     * @return the preferred height
     */
    @Override
    protected double computePrefHeight(double width) {
        int rows = Math.min(getItems().size(), Math.max(1, visibleRowCount));
        double rowHeight = getFixedCellSize();
        if (!(rowHeight > 0.0)) {
            rowHeight = DEFAULT_FIXED_CELL_SIZE;
        }
        return rows * rowHeight + snappedTopInset() + snappedBottomInset();
    }

    /**
     * Lays the rows out, then reports the highlight again when a cell shows the
     * highlighted row only now: a row scrolled into view, or a cell bound to new
     * entries.
     */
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

    // ==================== Highlight ====================

    /**
     * Returns the index of the highlighted row.
     *
     * @return the index, or {@code -1} for no highlight
     */
    public int highlightedIndex() {
        MultipleSelectionModel<String> model = getSelectionModel();
        return model == null ? -1 : model.getSelectedIndex();
    }

    /**
     * Returns the highlighted entry.
     *
     * @return the entry, or {@code null} for no highlight
     */
    public String highlightedEntry() {
        int index = highlightedIndex();
        return index < 0 || index >= getItems().size() ? null : getItems().get(index);
    }

    /**
     * Returns the cell showing the highlighted row, for a screen reader.
     *
     * @return the cell, or {@code null} when no row is highlighted or no cell shows
     *         the highlighted row yet
     */
    public Node highlightedCell() {
        int index = highlightedIndex();
        if (index < 0 || index >= getItems().size()) {
            return null;
        }
        // Until the next layout, the cell at the index may still show the entry that
        // was there before new entries came.
        Object cell = queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, index);
        return cell instanceof RXListCell<?> row && row.getItem() == getItems().get(index) ? row : null;
    }

    /**
     * Highlights a row and scrolls it into view; an index out of range clears the
     * highlight.
     *
     * @param index the row index
     */
    public void highlight(int index) {
        MultipleSelectionModel<String> model = getSelectionModel();
        if (model == null) {
            return;
        }
        if (index < 0 || index >= getItems().size()) {
            model.clearSelection();
            return;
        }
        model.clearAndSelect(index);
        scrollTo(index);
    }

    /**
     * Clears the highlight.
     */
    public void clearHighlight() {
        MultipleSelectionModel<String> model = getSelectionModel();
        if (model != null) {
            model.clearSelection();
        }
    }

    /**
     * Moves the highlight one row down; from no highlight to the first row, from the
     * last row to no highlight.
     */
    public void moveDown() {
        int current = highlightedIndex();
        highlight(current < 0 ? 0 : current + 1);
    }

    /**
     * Moves the highlight one row up; from no highlight to the last row, from the
     * first row to no highlight.
     */
    public void moveUp() {
        int current = highlightedIndex();
        highlight(current < 0 ? getItems().size() - 1 : current - 1);
    }

    /**
     * Moves the highlight by a page: first to the last (Page Down) or first (Page Up)
     * visible row, then a page further, stopping at either end. From no highlight it
     * goes to the first or the last row.
     *
     * @param direction {@code 1} for Page Down, {@code -1} for Page Up
     */
    public void page(int direction) {
        int count = getItems().size();
        if (count == 0) {
            return;
        }
        int current = highlightedIndex();
        int target;
        if (current < 0) {
            target = direction > 0 ? 0 : count - 1;
        } else {
            VisibleRange range = getVisibleRange();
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
    }

    /**
     * Highlights the row at the index, or the last row when the index is past the
     * end: where the highlight lands after the highlighted entry was removed.
     *
     * @param index the index the removed entry had
     */
    public void highlightNear(int index) {
        highlight(Math.max(0, Math.min(index, getItems().size() - 1)));
    }

    // ==================== Mouse ====================

    private void onClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        RXListCell<?> row = enclosingRow(event.getTarget());
        if (row == null || row.isEmpty() || !(row.getItem() instanceof String entry)) {
            return;
        }
        event.consume();
        if (onPick != null) {
            onPick.accept(entry);
        }
    }

    private RXListCell<?> enclosingRow(Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != this) {
            if (node instanceof RXListCell<?> cell && cell.getListView() == this) {
                return cell;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Built-in row ====================

    /**
     * The built-in row: a history icon, the earlier filter text, and a button that
     * removes the entry. Every sub-node is a field, created once.
     */
    private final class HistoryCell extends RXListCell<String> {

        private final Region historyIcon = new Region();
        private final Label label = new Label();
        private final Region removeIcon = new Region();
        private final StackPane removeButton = new StackPane(removeIcon);
        private final HBox container = new HBox(historyIcon, label, removeButton);

        HistoryCell() {
            getStyleClass().add("filter-history-cell");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

            historyIcon.getStyleClass().add("history-icon");
            RXSizing.lockToPrefSize(historyIcon);
            historyIcon.setMouseTransparent(true);
            label.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(label, Priority.ALWAYS);
            removeIcon.getStyleClass().add("icon");
            RXSizing.lockToPrefSize(removeIcon);
            removeIcon.setMouseTransparent(true);
            removeButton.getStyleClass().add("remove-button");
            removeButton.setAccessibleRole(AccessibleRole.BUTTON);
            container.getStyleClass().add("container");
            container.setAlignment(Pos.CENTER_LEFT);

            // The press and the release stay with the button, so the list does not
            // highlight the row whose button is pressed. The click stays with it too:
            // one that reached the list would pick the entry.
            removeButton.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
            removeButton.addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
            removeButton.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onRemoveButtonClicked);
        }

        // Read as an earlier text, not as plain text.
        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            if (attribute == AccessibleAttribute.TEXT && !isEmpty() && getItem() != null) {
                return Translations.format("RXSearchField.recentSearch", getItem());
            }
            return super.queryAccessibleAttribute(attribute, parameters);
        }

        @Override
        protected void updateItem(String entry, boolean empty) {
            super.updateItem(entry, empty);
            setText(null);
            if (empty || entry == null) {
                setGraphic(null);
                return;
            }
            label.setText(entry);
            removeButton.setAccessibleText(Translations.format("RXSearchField.removeHistory", entry));
            setGraphic(container);
        }

        private void onRemoveButtonClicked(MouseEvent event) {
            event.consume();
            if (event.getButton() == MouseButton.PRIMARY && !isEmpty() && getItem() != null && onRemove != null) {
                onRemove.accept(getItem());
            }
        }
    }
}
