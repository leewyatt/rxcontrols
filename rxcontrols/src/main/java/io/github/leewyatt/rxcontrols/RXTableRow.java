package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXTableRowSkin;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Skin;

/**
 * One row of an {@link RXTableView}: a cell that holds a row item and lays the item's
 * column cells out across the columns in view. Rows are created by the table's
 * {@link RXTableView#rowFactoryProperty() row factory} and reused while scrolling.
 *
 * <p>A row's skin must be {@code RXTableRowSkin} or a subclass of it: the table hands
 * that skin the columns in view and the horizontal offset on every layout pass, and it
 * places the cells.
 *
 * @param <S> the row item type
 */
public class RXTableRow<S> extends IndexedCell<S> {

    // The skin drives the keyboard focus ring through this pseudo-class. Rows are never
    // focus-traversable, so Cell's own Node-focus listener never writes it.
    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");

    /**
     * Creates an empty row.
     */
    public RXTableRow() {
        getStyleClass().add("rx-table-row");
        setAccessibleRole(AccessibleRole.TABLE_ROW);
        setFocusTraversable(false);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTableRowSkin<>(this);
    }

    /**
     * Reports this row's index and selection state to assistive technologies; other
     * attributes defer to the superclass.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case INDEX -> getIndex();
            case SELECTED -> isSelected();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    // ==================== Table View ====================

    private final ReadOnlyObjectWrapper<RXTableView<S>> tableView = new ReadOnlyObjectWrapper<>(this, "tableView");

    /**
     * The table this row belongs to.
     *
     * @return the read-only table-view property
     */
    public final ReadOnlyObjectProperty<RXTableView<S>> tableViewProperty() {
        return tableView.getReadOnlyProperty();
    }

    /**
     * Returns the table this row belongs to.
     *
     * @return the owning table, or {@code null} if not attached
     */
    public final RXTableView<S> getTableView() {
        return tableView.get();
    }

    /**
     * Sets the table this row belongs to. Intended for the table's skin, which calls it
     * once when it creates the row; not for application code.
     *
     * @param value the owning table
     */
    public final void updateTableView(RXTableView<S> value) {
        tableView.set(value);
    }

    // ==================== Focus ring ====================

    /**
     * Sets the keyboard focus ring on this row. Intended for the table's skin, which
     * applies it again whenever the row is reused for another index.
     *
     * @param focused whether this row holds the keyboard cursor
     */
    public final void updateTableFocus(boolean focused) {
        pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, focused);
    }

    // ==================== Item ====================

    /**
     * {@inheritDoc}
     *
     * <p>Takes the row item from the table's items at index {@code i}. The row is empty
     * when {@code i} is outside the items; a {@code null} stored in the items is a
     * non-empty {@code null} item.
     */
    @Override
    public void updateIndex(int i) {
        super.updateIndex(i);
        RXTableView<S> view = getTableView();
        ObservableList<S> list = view == null ? null : view.getItems();
        boolean empty = list == null || i < 0 || i >= list.size();
        updateItem(empty ? null : list.get(i), empty);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Clears the selection and focus state when the row becomes empty; the table
     * applies the real state again right after it binds the row to an index.
     */
    @Override
    protected void updateItem(S item, boolean empty) {
        super.updateItem(item, empty);
        if (empty) {
            updateSelected(false);
            updateTableFocus(false);
        }
    }
}
