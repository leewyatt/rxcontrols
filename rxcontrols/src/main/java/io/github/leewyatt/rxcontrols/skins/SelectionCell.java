package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.internal.TableViewAccess;
import javafx.beans.InvalidationListener;
import javafx.event.ActionEvent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;

/**
 * A cell of the table's selection column: a check box that shows whether the row is
 * selected. Clicks and keys reach the table, whose own handling changes the selection;
 * when a screen reader presses the check box, the press is handed to the table's skin.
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
        checkBox.addEventHandler(ActionEvent.ACTION, event -> pressed());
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

    // The skin is looked up at the press, not kept: a removed cell stays reachable from
    // its former parent until the next pulse, and must not keep a disposed skin with it.
    private void pressed() {
        RXTableView<S> table = getTableView();
        if (table != null && table.getSkin() instanceof RXTableViewSkin<?> skin && !isEmpty() && getIndex() >= 0) {
            // The row as it shows: the items may have changed since it was bound.
            TableViewAccess.setPressedRow(table, getTableRow());
            skin.pressRowCheckBox(TableViewAccess.pressedIndexOf(table));
        }
        showRowState();
    }

    @Override
    protected void updateItem(Object item, boolean empty) {
        super.updateItem(item, empty);
        setText(null);
        // A pinned row, whose index is -1, cannot be selected.
        setGraphic(empty || getIndex() < 0 ? null : checkBox);
    }
}
