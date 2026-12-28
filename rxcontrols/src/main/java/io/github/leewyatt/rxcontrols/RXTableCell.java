package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableCellEditEvent;
import io.github.leewyatt.rxcontrols.skins.RXTableCellSkin;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Skin;
import java.util.ArrayList;
import java.util.List;

/**
 * One cell of an {@link RXTableView}: the value of one column for one row. A column's
 * {@link RXTableColumn#cellFactoryProperty() cell factory} creates its cells; override
 * {@link #updateItem(Object, boolean)} to render the value, following the standard
 * {@link javafx.scene.control.Cell} contract: call {@code super.updateItem(item, empty)}
 * first, clear the text and graphic when {@code empty}, and set them otherwise. A plain
 * {@code RXTableCell} renders nothing.
 *
 * <pre>{@code
 * price.setCellFactory(column -> new RXTableCell<>() {
 *     @Override
 *     protected void updateItem(BigDecimal value, boolean empty) {
 *         super.updateItem(value, empty);
 *         setText(empty || value == null ? null : format.format(value));
 *     }
 * });
 * }</pre>
 *
 * <p>The cell takes its value from the column's
 * {@link RXTableColumn#cellValueFactoryProperty() cell value factory} for the row's item
 * and follows later changes of that value. Its {@link #getIndex() index} is the row's
 * index, and {@code -1} in the table's pinned rows, whose items are not in the table's
 * items. To reach the row item, use {@code getTableRow().getItem()}, not an index lookup
 * in the items. A control in the cell that acts on its row, such as a button, reads the
 * item when it acts: when rows were added, removed or sorted between the press and the
 * release, the row shows another item by then.
 *
 * <p>The style classes of the column are added to the cell, so a column's style class
 * styles its cells. The column's inline style becomes the cell's style unless the cell
 * has a style of its own, set or bound elsewhere, as in JavaFX's {@code TableCell}.
 *
 * <p>A plain cell does not edit: its {@link #editableProperty() editable} is {@code false},
 * unlike that of other JavaFX cells, so that a cell without an editor never enters the
 * editing state. A cell that edits sets it to {@code true} in its constructor, overrides
 * {@link #startEdit()} to show its editor once {@code super.startEdit()} has put it in
 * the editing state, calls
 * {@link #commitEdit(Object)} or {@link #cancelEdit()} when the user is done, and
 * overrides {@link #commitValue()} to commit what the editor holds. While the cell is
 * editing, {@code updateItem} is not called, so the editor keeps what was typed; when the
 * edit ends, {@code updateItem} is called with the value read from the model again, and
 * shows it in place of the editor. {@link RXTextFieldTableCell} is such a cell.
 *
 * @param <S> the row item type
 * @param <T> the cell value type
 */
public class RXTableCell<S, T> extends IndexedCell<T> {

    // The skin drives the keyboard focus ring through this pseudo-class. Cells are never
    // focus-traversable, so Cell's own Node-focus listener never writes it.
    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");
    private static final PseudoClass EDITING_PSEUDO_CLASS = PseudoClass.getPseudoClass("editing");

    private ObservableValue<T> observedValue;
    private final InvalidationListener valueListener = observable -> onValueInvalidated();
    private final WeakInvalidationListener weakValueListener = new WeakInvalidationListener(valueListener);

    private final List<String> mirroredStyleClasses = new ArrayList<>();
    private final ListChangeListener<String> columnStyleClassListener = change -> mirrorColumnStyleClasses();
    private final WeakListChangeListener<String> weakColumnStyleClassListener =
            new WeakListChangeListener<>(columnStyleClassListener);
    // The style last taken from a column, so a default cell that moves to another column
    // gives it up, while a style set by other code stays.
    private String mirroredStyle = "";
    private final InvalidationListener columnStyleListener = observable -> mirrorColumnStyle();
    private final WeakInvalidationListener weakColumnStyleListener =
            new WeakInvalidationListener(columnStyleListener);

    /**
     * Creates an empty cell.
     */
    public RXTableCell() {
        getStyleClass().add("rx-table-cell");
        setAccessibleRole(AccessibleRole.TABLE_CELL);
        setFocusTraversable(false);
        // Only a cell with an editor edits; such a subclass turns this on.
        setEditable(false);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTableCellSkin<>(this);
    }

    /**
     * Reports this cell's row index, the index of its column among the table's
     * {@link RXTableView#getVisibleLeafColumns() visible leaf columns} and the selection
     * state of its row to assistive technologies; other attributes defer to the
     * superclass.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case ROW_INDEX -> getIndex();
            case COLUMN_INDEX -> columnIndex();
            case SELECTED -> getTableRow() != null && getTableRow().isSelected();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    // Null for a column the table does not list, such as a built-in one.
    private Integer columnIndex() {
        RXTableColumn<S, T> column = getTableColumn();
        RXTableView<S> table = column == null ? null : column.getTableView();
        int index = table == null ? -1 : table.getVisibleLeafColumns().indexOf(column);
        return index >= 0 ? index : null;
    }

    // ==================== Table Column ====================

    private final ReadOnlyObjectWrapper<RXTableColumn<S, T>> tableColumn =
            new ReadOnlyObjectWrapper<>(this, "tableColumn");

    /**
     * The column this cell shows a value of.
     *
     * @return the read-only table-column property
     */
    public final ReadOnlyObjectProperty<RXTableColumn<S, T>> tableColumnProperty() {
        return tableColumn.getReadOnlyProperty();
    }

    /**
     * Returns the column this cell shows a value of.
     *
     * @return the column, or {@code null} while the cell is not in use
     */
    public final RXTableColumn<S, T> getTableColumn() {
        return tableColumn.get();
    }

    /**
     * Sets the column this cell shows a value of. Intended for the table's skin, which
     * binds the cell to a column and a row before it calls {@link #updateIndex(int)};
     * not for application code.
     *
     * @param value the column, or {@code null} to release the cell
     */
    public final void updateTableColumn(RXTableColumn<S, T> value) {
        RXTableColumn<S, T> old = tableColumn.get();
        if (old == value) {
            return;
        }
        if (isEditing()) {
            cancelEdit();
        }
        if (old != null) {
            old.getStyleClass().removeListener(weakColumnStyleClassListener);
            old.styleProperty().removeListener(weakColumnStyleListener);
        }
        tableColumn.set(value);
        if (value != null) {
            value.getStyleClass().addListener(weakColumnStyleClassListener);
            value.styleProperty().addListener(weakColumnStyleListener);
        }
        mirrorColumnStyleClasses();
        mirrorColumnStyle();
    }

    private void mirrorColumnStyle() {
        // A bound style is the cell's own.
        if (styleProperty().isBound()) {
            return;
        }
        String current = getStyle();
        if (current != null && !current.isEmpty() && !current.equals(mirroredStyle)) {
            return;
        }
        RXTableColumn<S, T> column = tableColumn.get();
        String next = column == null || column.getStyle() == null ? "" : column.getStyle();
        mirroredStyle = next;
        setStyle(next);
    }

    // Replaces exactly the names added for the previous column, so the cell's own style
    // classes stay even when a column shares a name with them.
    private void mirrorColumnStyleClasses() {
        for (String name : mirroredStyleClasses) {
            int at = getStyleClass().lastIndexOf(name);
            if (at >= 0) {
                getStyleClass().remove(at);
            }
        }
        mirroredStyleClasses.clear();
        RXTableColumn<S, T> column = tableColumn.get();
        if (column != null && !column.getStyleClass().isEmpty()) {
            mirroredStyleClasses.addAll(column.getStyleClass());
            getStyleClass().addAll(mirroredStyleClasses);
        }
    }

    // ==================== Table Row ====================

    private final ReadOnlyObjectWrapper<RXTableRow<S>> tableRow = new ReadOnlyObjectWrapper<>(this, "tableRow");

    /**
     * The row this cell is in.
     *
     * @return the read-only table-row property
     */
    public final ReadOnlyObjectProperty<RXTableRow<S>> tableRowProperty() {
        return tableRow.getReadOnlyProperty();
    }

    /**
     * Returns the row this cell is in.
     *
     * @return the row, or {@code null} while the cell is not in use
     */
    public final RXTableRow<S> getTableRow() {
        return tableRow.get();
    }

    /**
     * Sets the row this cell is in. Intended for the table's skin; not for application
     * code.
     *
     * @param value the row, or {@code null} to release the cell
     */
    public final void updateTableRow(RXTableRow<S> value) {
        if (isEditing() && value != tableRow.get()) {
            cancelEdit();
        }
        tableRow.set(value);
    }

    /**
     * Returns the table this cell belongs to, through its row.
     *
     * @return the table, or {@code null} while the cell is not in use
     */
    public final RXTableView<S> getTableView() {
        RXTableRow<S> row = getTableRow();
        return row == null ? null : row.getTableView();
    }

    // ==================== Focus ring ====================

    /**
     * Sets the keyboard focus ring on this cell. Intended for the table's skin, which
     * applies it again whenever the cell is reused for another row or column.
     *
     * @param focused whether this cell holds the keyboard cursor
     */
    public final void updateTableFocus(boolean focused) {
        pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, focused);
    }

    // ==================== Item ====================

    /**
     * {@inheritDoc}
     *
     * <p>Takes the cell value from the column's cell value factory for the row's item
     * and keeps following that value. The cell is empty when its row is empty or it has
     * no row or column. An edit in progress goes on while the cell stays with its row
     * item, and is cancelled when the cell is bound to another item or to none.
     */
    @Override
    public void updateIndex(int i) {
        RXTableRow<S> row = getTableRow();
        if (isEditing() && (i < 0 || row == null || row.isEmpty() || row.getItem() != editingItem)) {
            cancelEdit();
        }
        super.updateIndex(i);
        readValue();
    }

    private void onValueInvalidated() {
        ObservableValue<T> value = observedValue;
        if (value != null && !isEditing()) {
            updateItem(value.getValue(), isEmpty());
        }
    }

    // Follows the value of this cell's column for its row item and shows it, unless an
    // edit is in progress: the editor keeps what was typed until the edit ends.
    private void readValue() {
        RXTableRow<S> row = getTableRow();
        RXTableColumn<S, T> column = getTableColumn();
        boolean empty = row == null || row.isEmpty() || column == null;
        ObservableValue<T> value = empty ? null : column.getCellObservableValue(row.getItem());
        if (value != observedValue) {
            if (observedValue != null) {
                observedValue.removeListener(weakValueListener);
            }
            observedValue = value;
            if (value != null) {
                value.addListener(weakValueListener);
            }
        }
        if (!isEditing()) {
            updateItem(value == null ? null : value.getValue(), empty);
        }
    }

    // ==================== Editing ====================

    // The row item of the edit in progress, which ends when the cell leaves that item.
    private S editingItem;

    /**
     * Starts editing this cell, when the table, the column, the row and the cell are all
     * editable and the cell shows a row of the table's items: the cells of the pinned
     * rows do not edit. An edit of another cell in progress is cancelled first. The
     * column's {@link RXTableColumn#onEditStartProperty() onEditStart} handler is called
     * and the event fired on the table.
     *
     * <p>A subclass calls {@code super.startEdit()} and shows its editor when
     * {@link #isEditing()} then answers {@code true}.
     */
    @Override
    public void startEdit() {
        RXTableView<S> table = getTableView();
        RXTableColumn<S, T> column = getTableColumn();
        RXTableRow<S> row = getTableRow();
        if (isEditing() || !isEditable() || isEmpty() || table == null || column == null || getIndex() < 0
                || !table.isEditable() || !column.isEditable() || !row.isEditable()) {
            return;
        }
        // One cell edits at a time; this also drops a request the table has not started.
        table.edit(-1, null);
        super.startEdit();
        if (!isEditing()) {
            return;
        }
        editingItem = row.getItem();
        pseudoClassStateChanged(EDITING_PSEUDO_CLASS, true);
        table.setEditingCell(new RXTableView.EditingCell<>(getIndex(), column), this);
        fireEditEvent(RXTableCellEditEvent.EDIT_START, editingIndex(table), getItem(), null);
    }

    /**
     * Ends the edit with the given value. The cell leaves the editing state, the column's
     * {@link RXTableColumn#onEditCommitProperty() onEditCommit} handler stores the value,
     * and the event is fired on the table. The cell then shows the value the model holds,
     * which is the old one when the handler stored nothing. The focus returns to the
     * table when it was inside this cell and the handler left it there.
     *
     * @param newValue the value to store
     */
    @Override
    public void commitEdit(T newValue) {
        if (!isEditing()) {
            return;
        }
        T oldValue = getItem();
        super.commitEdit(newValue);
        endEdit(RXTableCellEditEvent.EDIT_COMMIT, oldValue, newValue);
    }

    /**
     * Ends the edit without storing a value. The cell leaves the editing state, the
     * column's {@link RXTableColumn#onEditCancelProperty() onEditCancel} handler is
     * called, and the event is fired on the table. The cell then shows the value the
     * model holds. The focus returns to the table when it was inside this cell and the
     * handler left it there.
     */
    @Override
    public void cancelEdit() {
        if (!isEditing()) {
            return;
        }
        T oldValue = getItem();
        super.cancelEdit();
        endEdit(RXTableCellEditEvent.EDIT_CANCEL, oldValue, null);
    }

    /**
     * Ends the edit in progress with what the editor holds. The table calls this when
     * the focus moves from the editing cell to another node of the window, when the mouse
     * is pressed elsewhere in the table, and from {@link RXTableView#commitEdit()}. This
     * implementation cancels the edit: a
     * cell with an editor overrides it to commit the editor's value, and may still cancel
     * when that value cannot be used.
     */
    public void commitValue() {
        cancelEdit();
    }

    private void endEdit(EventType<RXTableCellEditEvent<?, ?>> type, T oldValue, T newValue) {
        pseudoClassStateChanged(EDITING_PSEUDO_CLASS, false);
        RXTableView<S> table = getTableView();
        Node editorFocus = focusOwnerInside();
        int index = editingIndex(table);
        boolean commit = table != null && type == RXTableCellEditEvent.EDIT_COMMIT;
        if (table != null) {
            index = table.endEditing(index, editingItem);
        }
        try {
            if (commit) {
                table.commitStarted(index, editingItem);
            }
            fireEditEvent(type, index, oldValue, newValue);
            if (commit) {
                table.commitHandled();
            }
        } finally {
            if (commit) {
                table.commitEnded();
            }
            editingItem = null;
            readValue();
            // Unless the handler moved the focus: to the editor of the next cell it
            // edits, for one.
            Scene scene = table == null ? null : table.getScene();
            if (editorFocus != null && scene != null && scene.getFocusOwner() == editorFocus) {
                table.requestFocus();
            }
        }
    }

    // The table moves the position along with the row item at once; this cell gets its new
    // index in the next layout pass.
    private int editingIndex(RXTableView<S> table) {
        RXTableView.EditingCell<S> position = table == null ? null : table.getEditingCell();
        return position == null ? getIndex() : position.index();
    }

    private void fireEditEvent(EventType<RXTableCellEditEvent<?, ?>> type, int index, T oldValue, T newValue) {
        RXTableView<S> table = getTableView();
        RXTableColumn<S, T> column = getTableColumn();
        if (table == null || column == null) {
            return;
        }
        RXTableCellEditEvent<S, T> event =
                new RXTableCellEditEvent<>(table, column, type, index, editingItem, oldValue, newValue);
        EventHandler<RXTableCellEditEvent<S, T>> handler;
        if (type == RXTableCellEditEvent.EDIT_START) {
            handler = column.getOnEditStart();
        } else if (type == RXTableCellEditEvent.EDIT_COMMIT) {
            handler = column.getOnEditCommit();
        } else {
            handler = column.getOnEditCancel();
        }
        if (handler != null) {
            handler.handle(event);
        }
        table.fireEvent(event);
    }

    // The focus owner when it is this cell's editor, or anything else inside the cell.
    private Node focusOwnerInside() {
        Scene scene = getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        Node node = owner;
        while (node != null && node != this) {
            node = node.getParent();
        }
        return node == null ? null : owner;
    }
}
