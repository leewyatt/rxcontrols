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
 * <p>The rows of the table's {@link RXTableView#getPinnedTopItems() pinned top} and
 * {@link RXTableView#getPinnedBottomItems() pinned bottom} items come from the same
 * factory. Their {@link #pinnedSideProperty() pinned side} says so, and their index is
 * {@code -1}: read their item with {@link #getItem()}.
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

    // ==================== Pinned Side ====================

    /**
     * Where a row's item comes from.
     */
    public enum PinnedSide {

        /**
         * The table's items, shown in the scrolling body.
         */
        NONE,

        /**
         * The table's pinned top items.
         */
        TOP,

        /**
         * The table's pinned bottom items.
         */
        BOTTOM
    }

    private final ReadOnlyObjectWrapper<PinnedSide> pinnedSide =
            new ReadOnlyObjectWrapper<>(this, "pinnedSide", PinnedSide.NONE);

    /**
     * Whether this row shows one of the table's pinned top or pinned bottom items. A
     * pinned row is never selected or focused, and its index, and that of its cells, is
     * {@code -1}, so an item looked up by index ({@code getItems().get(getIndex())})
     * fails there instead of returning a body item; use {@link #getItem()}.
     *
     * @return the read-only pinned-side property
     */
    public final ReadOnlyObjectProperty<PinnedSide> pinnedSideProperty() {
        return pinnedSide.getReadOnlyProperty();
    }

    /**
     * Returns where this row's item comes from.
     *
     * @return the pinned side, {@link PinnedSide#NONE} for a body row
     */
    public final PinnedSide getPinnedSide() {
        return pinnedSide.get();
    }

    // Binds a pinned row to its item. The index stays -1, so the body's index lookup in
    // updateIndex is skipped.
    void updatePinned(PinnedSide side, S item) {
        pinnedSide.set(side);
        super.updateIndex(-1);
        updateItem(item, false);
        updateSelected(false);
        updateTableFocus(false);
    }

    // ==================== Focus ring ====================

    /**
     * Sets the keyboard focus ring on this row. Intended for the table's skin, which
     * applies it again whenever the row is reused for another index. The ring is on the
     * row while it holds the keyboard cursor and none of its cells does: once the cursor
     * is on a cell (see {@link RXTableView#focusedColumnProperty()}), that cell has the
     * ring instead.
     *
     * @param focused whether the keyboard focus ring is on this row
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
