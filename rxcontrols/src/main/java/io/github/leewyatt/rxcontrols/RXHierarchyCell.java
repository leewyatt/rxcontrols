package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.HierarchyViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.skins.RXHierarchyCellSkin;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Skin;
import javafx.scene.control.TreeItem;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Card of an {@link RXHierarchyView}. It is as large as its content asks for, within its minimum
 * and maximum size, so cards of different sizes need no settings on the view.
 *
 * <p>Override {@link #updateItem(Object, boolean)} to show an item, and install the cell through
 * {@link RXHierarchyView#cellFactoryProperty() cellFactory}. Create the nodes once, as fields of
 * the cell, and only change their state in {@code updateItem}:
 *
 * <pre>{@code
 * final class EmployeeCell extends RXHierarchyCell<Employee> {
 *     private final Label name = new Label();
 *     private final Label position = new Label();
 *     private final VBox card = new VBox(2, name, position);
 *
 *     EmployeeCell() {
 *         setContentDisplay(ContentDisplay.GRAPHIC_ONLY); // the card fills the cell
 *     }
 *
 *     @Override
 *     protected void updateItem(Employee employee, boolean empty) {
 *         super.updateItem(employee, empty);
 *         if (empty || employee == null) {
 *             setGraphic(null);
 *         } else {
 *             name.setText(employee.name());
 *             position.setText(employee.position());
 *             setGraphic(card);
 *         }
 *     }
 * }
 * }</pre>
 *
 * <p>A cell keeps its item as long as the item is shown, and is used again for another one after
 * that. {@code updateItem} also runs when the value of the item changes, after
 * {@link RXHierarchyView#refresh()} and, as in every JavaFX cell, when the item is selected or no
 * longer selected. Remove listeners from the old item when the cell becomes empty or shows another
 * one.
 *
 * <p>A bare {@code RXHierarchyCell} renders nothing; the default cells of the view show the text
 * and the graphic of the item. The button that expands and collapses the item belongs to the skin
 * and needs no wiring. It is {@code .arrow-button > .arrow}; the cell is {@code :branch} while
 * its item can be collapsed, and {@code :expanded} while its children are shown.
 *
 * <p>A click on a control inside a card, such as a button, does not select the card. This is also
 * true for most controls that only show something, such as an {@link RXAvatar} or a progress bar;
 * make those {@linkplain javafx.scene.Node#mouseTransparentProperty() mouse transparent}. The view
 * owns the position, the size, the opacity and the order of its cells: do not bind those
 * properties, and do not change the state of the view from listeners on them.
 *
 * @param <T> the value type of the tree items
 */
public class RXHierarchyCell<T> extends IndexedCell<T> {

    private static final PseudoClass BRANCH_PSEUDO_CLASS = PseudoClass.getPseudoClass("branch");
    private static final PseudoClass EXPANDED_PSEUDO_CLASS = PseudoClass.getPseudoClass("expanded");

    private boolean branch;
    private boolean expanded;

    /**
     * Creates an empty cell.
     */
    public RXHierarchyCell() {
        // Themes draw the text fields and drop-downs in a ".cell" without a frame, to fit a row of
        // a list. A card is a surface of its own, on which they need their frame.
        getStyleClass().remove("cell");
        getStyleClass().add("rx-hierarchy-cell");
        setAccessibleRole(AccessibleRole.TREE_ITEM);
        // The view and the controls inside a card are Tab stops, the card itself is not.
        setFocusTraversable(false);
    }

    // ==================== Accessibility ====================

    /**
     * Answers for the card as {@link javafx.scene.control.TreeCell} does for a row.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        RXHierarchyView<T> view = getHierarchyView();
        TreeItem<T> item = getTreeItem();
        return switch (attribute) {
            case TREE_ITEM_PARENT -> item == null ? null : cellOf(item.getParent());
            case TREE_ITEM_COUNT -> shownChildren().size();
            case TREE_ITEM_AT_INDEX -> {
                List<TreeItem<T>> children = shownChildren();
                int index = parameters.length > 0 && parameters[0] instanceof Integer number ? number : -1;
                yield index >= 0 && index < children.size() ? cellOf(children.get(index)) : null;
            }
            case LEAF -> item == null || item.isLeaf();
            case EXPANDED -> !shownChildren().isEmpty();
            case INDEX -> getIndex();
            case SELECTED -> isSelected();
            case DISCLOSURE_LEVEL -> view == null || item == null ? 0 : HierarchyViewAccess.rows(view).levelOf(item);
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    private List<TreeItem<T>> shownChildren() {
        RXHierarchyView<T> view = getHierarchyView();
        TreeItem<T> item = getTreeItem();
        if (view == null || item == null) {
            return List.of();
        }
        TreeRows<T> rows = HierarchyViewAccess.rows(view);
        return rows.isBranch(item) && rows.isOpen(item) ? rows.shownChildren(item) : List.of();
    }

    private Object cellOf(TreeItem<T> item) {
        RXHierarchyView<T> view = getHierarchyView();
        int index = view == null ? -1 : HierarchyViewAccess.rows(view).indexOf(item);
        return index < 0 ? null : view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, index);
    }

    /**
     * Expands or collapses the item, or moves the keyboard cursor of the view to it; other
     * actions defer to the superclass.
     *
     * @param action     the action to execute
     * @param parameters optional action parameters
     */
    @Override
    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        RXHierarchyView<T> view = getHierarchyView();
        TreeItem<T> item = getTreeItem();
        switch (action) {
            case EXPAND, COLLAPSE -> {
                if (item != null && view != null && view.isCollapsible()) {
                    HierarchyViewAccess.rows(view).setOpen(item, action == AccessibleAction.EXPAND);
                }
            }
            case REQUEST_FOCUS -> {
                if (item != null && view != null) {
                    HierarchyViewAccess.setFocusedItem(view, item);
                }
            }
            default -> super.executeAccessibleAction(action, parameters);
        }
    }

    // ==================== Hierarchy View ====================

    private final ReadOnlyObjectWrapper<RXHierarchyView<T>> hierarchyView =
            new ReadOnlyObjectWrapper<>(this, "hierarchyView");

    /**
     * The view this cell belongs to.
     *
     * @return the read-only hierarchy-view property
     */
    public final ReadOnlyObjectProperty<RXHierarchyView<T>> hierarchyViewProperty() {
        return hierarchyView.getReadOnlyProperty();
    }

    /**
     * Returns the view this cell belongs to.
     *
     * @return the hierarchy view, or {@code null} for a cell that was not created by a view
     */
    public final RXHierarchyView<T> getHierarchyView() {
        return hierarchyView.get();
    }

    void attach(RXHierarchyView<T> view) {
        hierarchyView.set(view);
    }

    // ==================== Tree Item ====================

    private final ReadOnlyObjectWrapper<TreeItem<T>> treeItem = new ReadOnlyObjectWrapper<>(this, "treeItem");

    /**
     * The tree item this cell shows, or {@code null} while the cell is empty. Its value is the
     * {@link #itemProperty() item} of the cell.
     *
     * @return the read-only tree-item property
     */
    public final ReadOnlyObjectProperty<TreeItem<T>> treeItemProperty() {
        return treeItem.getReadOnlyProperty();
    }

    /**
     * Returns the tree item this cell shows.
     *
     * @return the tree item, or {@code null} while the cell is empty
     */
    public final TreeItem<T> getTreeItem() {
        return treeItem.get();
    }

    // ==================== Item ====================

    /**
     * {@inheritDoc}
     *
     * <p>The base implementation clears the text and the graphic of an empty cell and shows
     * nothing for an item.
     */
    @Override
    protected void updateItem(T item, boolean empty) {
        super.updateItem(item, empty);
        if (empty) {
            setText(null);
            setGraphic(null);
        }
    }

    /**
     * Returns the text the default cell shows for a value: what the
     * {@link RXHierarchyView#converterProperty() converter} of the view returns, or
     * {@code toString()} without one.
     *
     * @param item the value, or {@code null}
     * @return the text, never {@code null}
     */
    protected final String primaryText(T item) {
        RXHierarchyView<T> view = getHierarchyView();
        StringConverter<T> converter = view == null ? null : view.getConverter();
        if (converter != null) {
            String text = converter.toString(item);
            return text == null ? "" : text;
        }
        return item == null ? "" : item.toString();
    }

    void show(TreeItem<T> shown) {
        TreeItem<T> before = getTreeItem();
        if (before != null && before != shown && getGraphic() != null && getGraphic() == before.getGraphic()) {
            // Another cell may show it by now, and a change of the text would take it back.
            setGraphic(null);
        }
        treeItem.set(shown);
        updateItem(shown == null ? null : shown.getValue(), shown == null);
    }

    void place(int index, boolean newBranch, boolean newExpanded) {
        if (getIndex() != index) {
            updateIndex(index);
        }
        if (branch != newBranch) {
            branch = newBranch;
            pseudoClassStateChanged(BRANCH_PSEUDO_CLASS, newBranch);
            // The skin shows or hides the button.
            requestLayout();
        }
        if (expanded != newExpanded) {
            expanded = newExpanded;
            pseudoClassStateChanged(EXPANDED_PSEUDO_CLASS, newExpanded);
            notifyAccessibleAttributeChanged(AccessibleAttribute.EXPANDED);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXHierarchyCellSkin<>(this);
    }
}
