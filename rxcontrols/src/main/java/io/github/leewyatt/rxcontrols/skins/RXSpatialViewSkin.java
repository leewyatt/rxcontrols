package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXSpatialView;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;

/**
 * Default skin of {@link RXSpatialView}.
 *
 * @param <T> the item type
 */
public class RXSpatialViewSkin<T> extends RXSkinBase<RXSpatialView<T>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");
    private static final double PREF_CONTENT_WIDTH = 400;
    private static final double PREF_CONTENT_HEIGHT = 300;

    private final InvalidationListener skinListener = observable -> activate();
    private final StackPane placeholderRegion = new StackPane();
    // Created once the skin is installed, null before.
    private SpatialViewport<T> viewport;

    /**
     * Creates the skin. It does nothing to the control until it is installed.
     *
     * @param control the spatial view
     */
    public RXSpatialViewSkin(RXSpatialView<T> control) {
        super(control);
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    private void activate() {
        RXSpatialView<T> control = getSkinnable();
        if (viewport != null || control == null || control.getSkin() != this) {
            return;
        }
        viewport = new SpatialViewport<>(control, this::itemsChanged);
        placeholderRegion.getStyleClass().add("placeholder");
        placeholderRegion.setVisible(false);
        getChildren().addAll(viewport, placeholderRegion);

        disposer.registerBinding(viewport.snapToPixelProperty(), control.snapToPixelProperty());
        disposer.registerListener(control.itemsProperty(), viewport::attachItems);
        disposer.registerListener(control.itemBoundsFactoryProperty(), viewport::invalidateGeometry);
        disposer.registerListener(control.cellFactoryProperty(), viewport::invalidateCells);
        disposer.registerListener(control.worldBoundsProperty(), viewport::requestLayout);
        disposer.registerListener(control.placeholderProperty(), control::requestLayout);
        disposer.registerListener(control.sceneProperty(), viewport::observeScene);
        viewport.attachItems();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        if (viewport != null) {
            viewport.dispose();
            placeholderRegion.getChildren().clear();
            getChildren().removeAll(viewport, placeholderRegion);
            getSkinnable().pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, false);
        }
    }

    // ==================== Placeholder ====================

    private void itemsChanged() {
        RXSpatialView<T> control = getSkinnable();
        boolean empty = viewport.isEmpty();
        control.pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, empty);
        if (empty != placeholderRegion.isVisible()) {
            control.requestLayout();
        }
    }

    /**
     * Shows or hides the placeholder. This waits for the layout pass, so clearing a list and
     * filling it again does not take the focus out of a cell.
     */
    private void updatePlaceholder() {
        Node placeholder = viewport.isEmpty() ? getSkinnable().getPlaceholder() : null;
        Node shown = placeholderRegion.getChildren().isEmpty() ? null : placeholderRegion.getChildren().get(0);
        if (placeholder == shown) {
            return;
        }
        if (holdsFocus(shown == null ? viewport : placeholderRegion)) {
            getSkinnable().requestFocus();
        }
        if (placeholder == null) {
            placeholderRegion.getChildren().clear();
        } else {
            placeholderRegion.getChildren().setAll(placeholder);
        }
        placeholderRegion.setVisible(placeholder != null);
        viewport.setVisible(placeholder == null);
        // The styles of this frame were resolved before the layout pass.
        placeholderRegion.applyCss();
    }

    private boolean holdsFocus(Node ancestor) {
        Node node = getSkinnable().getScene() == null ? null : getSkinnable().getScene().getFocusOwner();
        while (node != null && node != ancestor) {
            node = node.getParent();
        }
        return node != null;
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double top, double right, double bottom, double left) {
        return left + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double top, double right, double bottom, double left) {
        return top + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double top, double right, double bottom, double left) {
        return left + PREF_CONTENT_WIDTH + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        return top + PREF_CONTENT_HEIGHT + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double width, double height) {
        if (viewport == null) {
            return;
        }
        updatePlaceholder();
        placeholderRegion.resizeRelocate(x, y, width, height);
        viewport.resizeRelocate(x, y, width, height);
        // The control asks for its own layout when it has recorded a request for the viewport.
        viewport.requestLayout();
    }
}
