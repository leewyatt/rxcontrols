package io.github.leewyatt.rxcontrols;

import javafx.event.ActionEvent;
import javafx.scene.control.CheckBox;
import javafx.util.Callback;

/**
 * A table cell that shows a boolean value as a check box and toggles it. A click on the
 * check box, {@code F2} or {@code Enter} on the cell under the keyboard cursor, or one of
 * the table's other gestures that start an edit, commits the opposite value through the
 * column's {@link RXTableColumn#onEditCommitProperty() onEditCommit} handler: an edit
 * that starts and ends at once. The rows therefore need no {@code BooleanProperty}; a
 * handler can store the value in any model.
 *
 * <pre>{@code
 * table.setEditable(true);
 * done.setCellFactory(RXCheckBoxTableCell.forTableColumn());
 * }</pre>
 *
 * <p>The check box is disabled where the cell cannot be edited: in a table, column or row
 * that is not editable, and in the pinned rows. A {@code null} value shows as unchecked.
 *
 * @param <S> the row item type
 */
public class RXCheckBoxTableCell<S> extends RXTableCell<S, Boolean> {

    private final CheckBox checkBox = new CheckBox();

    /**
     * Creates the cell.
     */
    public RXCheckBoxTableCell() {
        getStyleClass().add("rx-check-box-table-cell");
        setEditable(true);
        checkBox.setFocusTraversable(false);
        checkBox.addEventHandler(ActionEvent.ACTION, event -> onCheckBoxAction());
    }

    /**
     * Returns a cell factory that creates check box cells.
     *
     * @param <S> the row item type
     * @return the cell factory
     */
    public static <S> Callback<RXTableColumn<S, Boolean>, RXTableCell<S, Boolean>> forTableColumn() {
        return column -> new RXCheckBoxTableCell<>();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateItem(Boolean item, boolean empty) {
        super.updateItem(item, empty);
        setText(null);
        if (empty) {
            setGraphic(null);
        } else {
            checkBox.setSelected(Boolean.TRUE.equals(item));
            checkBox.setDisable(!canEdit());
            setGraphic(checkBox);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>Commits the opposite of the cell's value at once.
     */
    @Override
    public void startEdit() {
        super.startEdit();
        if (isEditing()) {
            commitEdit(!Boolean.TRUE.equals(getItem()));
        }
    }

    private boolean canEdit() {
        RXTableView<S> table = getTableView();
        RXTableColumn<S, Boolean> column = getTableColumn();
        return table != null && column != null && getIndex() >= 0 && isEditable() && table.isEditable()
                && column.isEditable() && getTableRow().isEditable();
    }

    private void onCheckBoxAction() {
        RXTableView<S> table = getTableView();
        RXTableColumn<S, Boolean> column = getTableColumn();
        if (table != null && column != null) {
            if (!checkBox.isArmed()) {
                // Fired without a press, by a key or an assistive technology: the action
                // is on the row of this cell, as a press on it would be. A click has the
                // row it was pressed on, which a layout pass since may have taken from
                // this cell.
                table.setPressedRow(getTableRow());
            }
            // As a press on any other cell does: the table takes the focus, which commits
            // an edit of another cell, and then edits this one.
            if (table.isFocusTraversable()) {
                table.requestFocus();
            }
            // Where that row is now: ending the edit of another cell or taking the focus
            // may have moved the rows.
            int index = table.pressedIndex();
            if (index >= 0) {
                table.edit(index, column);
            }
        }
        // The check box toggled itself; it shows the model, which the edit has changed or
        // is about to.
        checkBox.setSelected(Boolean.TRUE.equals(getItem()));
    }
}
