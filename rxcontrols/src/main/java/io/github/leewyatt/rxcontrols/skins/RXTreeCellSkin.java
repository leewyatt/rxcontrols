package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.transform.Rotate;

/**
 * Skin for {@link RXTreeCell}: the text and the graphic of the cell behind an indent for its
 * level and an arrow button that expands or collapses the item. The room of the button is kept
 * for an item without children, so the texts of one level start at the same place. While the
 * cell is {@code :loading}, a {@code .loading-indicator} covers the arrow.
 *
 * @param <T> the value type of the tree items
 */
public class RXTreeCellSkin<T> extends RippleCellSkinBase<RXTreeCell<T>> {

    private static final PseudoClass LOADING_PSEUDO_CLASS = PseudoClass.getPseudoClass("loading");

    private final Region arrow = new Region();
    // On top of the rotation that style sheets give the arrow.
    private final Rotate arrowTurn = new Rotate();
    private final StackPane arrowButton = new StackPane(arrow);
    // Only in a cell that has shown a loading item. Not inside the button, whose width it
    // would change.
    private RXCircularProgressIndicator loadingIndicator;

    /**
     * Creates the skin and wires the arrow button and the ripple.
     *
     * @param cell the cell this skin is attached to
     */
    public RXTreeCellSkin(RXTreeCell<T> cell) {
        super(cell, cell.rippleEnabledProperty(), cell.stateOverlayEnabledProperty(),
                cell.rippleFillProperty(), cell::getRippleOpacity);
        arrow.getStyleClass().add("arrow");
        arrow.setMouseTransparent(true);
        RXSizing.lockToPrefSize(arrow);
        arrow.getTransforms().add(arrowTurn);
        arrowButton.getStyleClass().add("arrow-button");
        disposer.registerEventHandler(arrowButton, MouseEvent.MOUSE_PRESSED, this::onArrowPressed);
        disposer.registerEventHandler(arrowButton, MouseEvent.MOUSE_CLICKED, this::onArrowClicked);

        // The base constructor's updateChildren() pass ran before this class's fields were
        // initialized; run it again to attach the button.
        updateChildren();
        disposer.registerListener(cell.getPseudoClassStates(), this::updateLoading);
        updateLoading();
    }

    @Override
    void appendSkinChildren() {
        // Null guard: the first call comes from the LabeledSkinBase constructor.
        if (arrowButton != null) {
            getChildren().add(arrowButton);
        }
        if (loadingIndicator != null) {
            getChildren().add(loadingIndicator);
        }
    }

    // ==================== Arrow ====================

    private void updateLoading() {
        boolean loading = getSkinnable().getPseudoClassStates().contains(LOADING_PSEUDO_CLASS);
        if (loading && loadingIndicator == null) {
            loadingIndicator = new RXCircularProgressIndicator();
            loadingIndicator.getStyleClass().add("loading-indicator");
            loadingIndicator.setMouseTransparent(true);
            RXSizing.lockToPrefSize(loadingIndicator);
            getChildren().add(loadingIndicator);
        }
        arrow.setVisible(!loading);
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(loading);
        }
    }

    /** Returns the angle the arrow is shown at. */
    double arrowAngle() {
        return arrow.getRotate() + arrowTurn.getAngle();
    }

    /**
     * Shows the arrow on its way to the angle that style sheets give it.
     *
     * @param from     the angle it started at
     * @param progress how much of the way is done, {@code 1} for all of it
     */
    void turnArrow(double from, double progress) {
        arrowTurn.setPivotX(arrow.getWidth() / 2.0);
        arrowTurn.setPivotY(arrow.getHeight() / 2.0);
        arrowTurn.setAngle((from - arrow.getRotate()) * (1.0 - progress));
    }

    // Consumed, so a press on the arrow neither selects the row nor starts a ripple.
    private void onArrowPressed(MouseEvent event) {
        RXTreeView<T> view = getSkinnable().getTreeView();
        TreeRow<T> row = row();
        if (event.getButton() != MouseButton.PRIMARY || row == null) {
            return;
        }
        event.consume();
        if (view.isFocusTraversable()) {
            view.requestFocus();
        }
        TreeRows<T> rows = TreeViewAccess.rows(view);
        rows.setOpen(row.item(), !rows.isOpen(row.item()));
    }

    // Two quick clicks on the arrow toggle twice; they are not a double-click on the row.
    private void onArrowClicked(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY) {
            event.consume();
        }
    }

    // ==================== Leading slot ====================

    private TreeRow<T> row() {
        RXTreeCell<T> cell = getSkinnable();
        RXTreeView<T> view = cell.getTreeView();
        return view == null ? null : TreeViewAccess.rows(view).rowOf(cell.getTreeItem());
    }

    private double indentWidth() {
        TreeRow<T> row = row();
        double indent = getSkinnable().getIndent();
        return row == null ? 0.0
                : row.depth() * (Double.isFinite(indent) && indent >= 0.0 ? indent : RXTreeCell.DEFAULT_INDENT);
    }

    @Override
    double layoutLeadingSlot(double x, double y, double h) {
        TreeRow<T> row = row();
        double indentWidth = snapSizeX(indentWidth());
        double buttonWidth = snapSizeX(arrowButton.prefWidth(-1));
        arrowButton.setVisible(row != null && TreeViewAccess.rows(getSkinnable().getTreeView()).isBranch(row.item()));
        layoutInArea(arrowButton, x + indentWidth, y, buttonWidth, h, 0, HPos.CENTER, VPos.CENTER);
        if (loadingIndicator != null) {
            layoutInArea(loadingIndicator, x + indentWidth, y, buttonWidth, h, 0, arrowButton.getInsets(),
                    HPos.CENTER, VPos.CENTER);
        }
        return indentWidth + buttonWidth;
    }

    @Override
    double leadingSlotMinWidth() {
        return indentWidth() + arrowButton.minWidth(-1);
    }

    @Override
    double leadingSlotPrefWidth() {
        return indentWidth() + arrowButton.prefWidth(-1);
    }

    @Override
    double leadingSlotMinHeight() {
        return arrowButton.minHeight(-1);
    }

    @Override
    double leadingSlotPrefHeight() {
        return arrowButton.prefHeight(-1);
    }

    // ==================== Dispose ====================

    @Override
    void disposeSkinExtras() {
        getChildren().removeAll(arrowButton, loadingIndicator);
    }
}
