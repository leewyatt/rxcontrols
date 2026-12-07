package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXTableCellSkin;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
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
 * in the items.
 *
 * <p>The style classes of the column are added to the cell, so a column's style class
 * styles its cells. The column's inline style becomes the cell's style unless the cell
 * has a style of its own, set or bound elsewhere, as in JavaFX's {@code TableCell}.
 *
 * @param <S> the row item type
 * @param <T> the cell value type
 */
public class RXTableCell<S, T> extends IndexedCell<T> {

    // The skin drives the keyboard focus ring through this pseudo-class. Cells are never
    // focus-traversable, so Cell's own Node-focus listener never writes it.
    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");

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
     * no row or column.
     */
    @Override
    public void updateIndex(int i) {
        super.updateIndex(i);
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
        updateItem(value == null ? null : value.getValue(), empty);
    }

    private void onValueInvalidated() {
        ObservableValue<T> value = observedValue;
        if (value != null) {
            updateItem(value.getValue(), isEmpty());
        }
    }
}
