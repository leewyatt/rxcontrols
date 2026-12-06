package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.beans.InvalidationListener;
import javafx.event.ActionEvent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;

/**
 * A cell of the table's selection column: a check box that shows whether the row is
 * selected. Clicks and keys reach the table, whose own handling changes the selection;
 * the check box only acts when a screen reader presses it.
 *
 * @param <S> the row item type
 */
final class SelectionCell<S> extends RXTableCell<S, Object> {

    private final CheckBox checkBox = new CheckBox();
    private RXTableRow<S> watchedRow;
    private final InvalidationListener rowListener = observable -> watchRow();
    private final InvalidationListener selectedListener = observable -> showRowState();

    SelectionCell() {
        checkBox.setFocusTraversable(false);
        checkBox.setMouseTransparent(true);
        // Not bound to the row: pressing a check box sets its own state first.
        checkBox.addEventHandler(ActionEvent.ACTION, event -> toggleRow());
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        tableRowProperty().addListener(rowListener);
    }

    // A check box that shows the state without a row, for measuring the column.
    void showUnbound() {
        setGraphic(checkBox);
    }

    private void watchRow() {
        RXTableRow<S> row = getTableRow();
        if (row == watchedRow) {
            return;
        }
        if (watchedRow != null) {
            watchedRow.selectedProperty().removeListener(selectedListener);
        }
        watchedRow = row;
        if (row != null) {
            row.selectedProperty().addListener(selectedListener);
        }
        showRowState();
    }

    private void showRowState() {
        checkBox.setSelected(watchedRow != null && watchedRow.isSelected());
    }

    // What Space does on the row: toggles it in multiple selection, selects it in single.
    private void toggleRow() {
        RXTableView<S> table = getTableView();
        MultipleSelectionModel<S> sm = table == null ? null : table.getSelectionModel();
        int index = getIndex();
        if (sm != null && !isEmpty() && index >= 0) {
            if (sm.getSelectionMode() == SelectionMode.SINGLE) {
                sm.clearAndSelect(index);
            } else if (sm.isSelected(index)) {
                sm.clearSelection(index);
            } else {
                sm.select(index);
            }
        }
        showRowState();
    }

    @Override
    protected void updateItem(Object item, boolean empty) {
        super.updateItem(item, empty);
        setText(null);
        setGraphic(empty ? null : checkBox);
    }
}
