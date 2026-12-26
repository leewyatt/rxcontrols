package io.github.leewyatt.rxcontrols;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Skin;
import javafx.scene.control.skin.CellSkinBase;

/**
 * Cell of an {@link RXSpatialView}. It fills the rectangle of its item and is used again for
 * another item once the first one is far from the visible area.
 *
 * <p>Override {@link #updateItem(Object, boolean)} to show an item, and install the cell
 * through {@link RXSpatialView#cellFactoryProperty() cellFactory}. Create the nodes once, as
 * fields of the cell, and only change their state in {@code updateItem}:
 *
 * <pre>{@code
 * final class DeviceCell extends RXSpatialCell<Device> {
 *     private final Label state = new Label();
 *     private final VBox card = new VBox(4, state);
 *
 *     DeviceCell() {
 *         setContentDisplay(ContentDisplay.GRAPHIC_ONLY); // the card fills the cell
 *     }
 *
 *     @Override
 *     protected void updateItem(Device device, boolean empty) {
 *         super.updateItem(device, empty);
 *         if (empty || device == null) {
 *             setGraphic(null);
 *         } else {
 *             state.setText(device.getState());
 *             setGraphic(card);
 *         }
 *     }
 * }
 * }</pre>
 *
 * <p>A few rules follow from the reuse:
 * <ul>
 * <li>{@code updateItem} runs again whenever the cell gets another item, its item is replaced
 * or {@linkplain RXSpatialView#refresh(Object) refreshed}, and, as in every JavaFX cell, when
 * the item is selected or no longer selected. It does not run when only the
 * {@link #indexProperty() index} changes, so do not show anything derived from the index.</li>
 * <li>Remove listeners from the old item when the cell becomes empty or shows another one.</li>
 * <li>When an image or another result arrives later, check that the cell still shows the item
 * it was requested for.</li>
 * <li>A text field that saves on losing the focus still finds its item in {@link #getItem()},
 * also when the item was removed; the item may no longer be in the list then. Do not change the
 * list at that point.</li>
 * </ul>
 *
 * <p>A press on a label or on the surface of the cell can start dragging the view. Most other
 * controls keep the mouse to themselves, also those that only display something, such as a
 * progress bar; make these {@linkplain Node#setMouseTransparent(boolean) mouse transparent}.
 * To drag a cell itself, for example with drag and drop, consume its {@code MOUSE_DRAGGED}
 * events, so that they do not move the view.
 *
 * <p>The themes keep one pixel around the content of a cell for the ring of a selected one. Items
 * that touch, such as the tiles of a map, therefore show a seam; {@code -fx-border-width: 0} for
 * {@code .rx-spatial-cell} removes it. The ring is gone then, too, so the content has to show
 * itself whether the cell is selected.
 *
 * <p>The view owns the position, size, order and visibility of its cells. Do not bind those
 * properties, and do not change the state of the view from listeners on them.
 *
 * @param <T> the item type
 */
public class RXSpatialCell<T> extends IndexedCell<T> {

    /**
     * Creates an empty cell.
     */
    public RXSpatialCell() {
        // Themes draw the text fields and drop-downs in a ".cell" without a frame, to fit a row of
        // a list. A card is a surface of its own, on which they need their frame.
        getStyleClass().remove("cell");
        getStyleClass().add("rx-spatial-cell");
        setAccessibleRole(AccessibleRole.LIST_ITEM);
        // The view and the controls inside a card are Tab stops, the card itself is not.
        setFocusTraversable(false);
    }

    // ==================== Accessibility ====================

    /**
     * Reports the index and the selection state of this cell to assistive technologies.
     *
     * @param attribute  the requested attribute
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

    // ==================== Spatial View ====================

    private final ReadOnlyObjectWrapper<RXSpatialView<T>> spatialView =
            new ReadOnlyObjectWrapper<>(this, "spatialView");

    /**
     * The view this cell belongs to.
     *
     * @return the read-only spatial-view property
     */
    public final ReadOnlyObjectProperty<RXSpatialView<T>> spatialViewProperty() {
        return spatialView.getReadOnlyProperty();
    }

    /**
     * Returns the view this cell belongs to.
     *
     * @return the spatial view, or {@code null} for a cell that was not created by a view
     */
    public final RXSpatialView<T> getSpatialView() {
        return spatialView.get();
    }

    void attach(RXSpatialView<T> view) {
        spatialView.set(view);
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

    void show(T item) {
        updateItem(item, false);
    }

    void clear() {
        updateIndex(-1);
        updateItem(null, true);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new CellSkinBase<>(this);
    }
}
