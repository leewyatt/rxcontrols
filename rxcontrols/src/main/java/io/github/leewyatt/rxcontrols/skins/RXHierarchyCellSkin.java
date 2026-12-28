package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.internal.HierarchyViewAccess;
import io.github.leewyatt.rxcontrols.internal.hierarchy.Growth;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.TreeItem;
import javafx.scene.control.skin.CellSkinBase;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Skin for {@link RXHierarchyCell}: the text and the graphic of the cell, and a button that
 * expands or collapses the item. The button sits on the middle of the edge the children are on,
 * half of it outside of the card.
 *
 * @param <T> the value type of the tree items
 */
public class RXHierarchyCellSkin<T> extends CellSkinBase<RXHierarchyCell<T>> {

    private final RXSkinDisposer disposer = new RXSkinDisposer();
    private final Region arrow = new Region();
    private final StackPane arrowButton = new StackPane(arrow);

    /**
     * Creates the skin and wires the button.
     *
     * @param cell the cell this skin is attached to
     */
    public RXHierarchyCellSkin(RXHierarchyCell<T> cell) {
        super(cell);
        arrow.getStyleClass().add("arrow");
        arrow.setMouseTransparent(true);
        RXSizing.lockToPrefSize(arrow);
        arrowButton.getStyleClass().add("arrow-button");
        arrowButton.setManaged(false);
        // The arrow is turned to a direction on the screen. Not set on the arrow itself, because
        // JavaFX mirrors a node inside of its rotation.
        arrowButton.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        disposer.registerEventHandler(arrowButton, MouseEvent.MOUSE_PRESSED, this::onArrowPressed);
        disposer.registerEventHandler(arrowButton, MouseEvent.MOUSE_CLICKED, this::onArrowClicked);
        // The first pass ran in the base constructor, before the button was there.
        updateChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateChildren() {
        super.updateChildren();
        // Null guard: the first call comes from the LabeledSkinBase constructor.
        if (arrowButton != null) {
            getChildren().add(arrowButton);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void dispose() {
        if (getSkinnable() == null) {
            return;
        }
        disposer.dispose();
        getChildren().remove(arrowButton);
        super.dispose();
    }

    // ==================== Arrow ====================

    private boolean isArrowShown() {
        RXHierarchyView<T> view = getSkinnable().getHierarchyView();
        TreeItem<T> item = getSkinnable().getTreeItem();
        return view != null && item != null && view.isCollapsible() && HierarchyViewAccess.rows(view).isBranch(item);
    }

    /**
     * Returns how far the button sticks out of the card.
     *
     * @return the distance, {@code 0} without a button
     */
    double arrowOverhang() {
        if (!isArrowShown()) {
            return 0.0;
        }
        Growth growth = HierarchyContent.growthOf(getSkinnable().getHierarchyView());
        return growth.length(arrowButton.prefWidth(-1), arrowButton.prefHeight(-1)) / 2.0;
    }

    // Consumed, so a press on the button neither selects the card nor starts dragging the view.
    private void onArrowPressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY || !isArrowShown()) {
            return;
        }
        event.consume();
        RXHierarchyView<T> view = getSkinnable().getHierarchyView();
        if (view.isFocusTraversable()) {
            view.requestFocus();
        }
        TreeRows<T> rows = HierarchyViewAccess.rows(view);
        TreeItem<T> item = getSkinnable().getTreeItem();
        rows.setOpen(item, !rows.isOpen(item));
    }

    // Two quick clicks on the button toggle twice; they are not a double-click on the card.
    private void onArrowClicked(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY) {
            event.consume();
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        super.layoutChildren(x, y, w, h);
        boolean shown = isArrowShown();
        arrowButton.setVisible(shown);
        if (!shown) {
            return;
        }
        Growth growth = HierarchyContent.growthOf(getSkinnable().getHierarchyView());
        double width = getSkinnable().getWidth();
        double height = getSkinnable().getHeight();
        double buttonWidth = snapSizeX(arrowButton.prefWidth(-1));
        double buttonHeight = snapSizeY(arrowButton.prefHeight(-1));
        double half = growth.length(width, height) / 2.0;
        arrowButton.resizeRelocate(
                snapPositionX(width / 2.0 + growth.x(0.0, half) - buttonWidth / 2.0),
                snapPositionY(height / 2.0 + growth.y(0.0, half) - buttonHeight / 2.0),
                buttonWidth, buttonHeight);
    }
}
