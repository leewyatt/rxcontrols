package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXPagedPane;
import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXStatePane;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.VPos;

/**
 * Default skin for {@link RXPagedPane}: the pane's state pane on top and its pagination bar
 * under it.
 *
 * <p>The two nodes, what they show and the loading belong to the pane, so another skin of
 * the pane shows the same view; this skin only places them.</p>
 */
public class RXPagedPaneSkin extends RXSkinBase<RXPagedPane<?>> {

    // ==================== State ====================

    private boolean activated;
    private boolean disposed;
    private final InvalidationListener skinListener = observable -> activate();

    // ==================== Constructor ====================

    /**
     * Creates the default skin for the given pane. The skin takes the pane's nodes once it is
     * installed as the pane's skin.
     *
     * @param control the paged pane
     */
    public RXPagedPaneSkin(RXPagedPane<?> control) {
        super(control);
        // Weak: setSkin drops a skin of the installed class without disposing it, and
        // nothing else may keep such a skin reachable from the pane.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a second skin of
    // the installed class. Taking the nodes only once installed keeps a skin that never gets
    // installed from pulling them out of the skin that shows them.
    private void activate() {
        RXPagedPane<?> control = getSkinnable();
        if (activated || disposed || control == null || control.getSkin() != this) {
            return;
        }
        activated = true;
        disposer.registerListener(control.paginationHalignmentProperty(), control::requestLayout);
        getChildren().addAll(control.getStatePane(), control.getPagination());
        control.requestLayout();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        disposed = true;
        if (!activated) {
            return;
        }
        // SkinBase leaves its nodes in the control; the next skin adds them itself.
        RXPagedPane<?> control = getSkinnable();
        getChildren().removeAll(control.getStatePane(), control.getPagination());
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        RXPagedPane<?> control = getSkinnable();
        RXPagination pagination = control.getPagination();
        double barHeight = Math.min(contentHeight, snapSizeY(barHeight(control, false)));
        layoutInArea(control.getStatePane(), contentX, contentY, contentWidth, contentHeight - barHeight,
                -1.0, HPos.CENTER, VPos.CENTER);
        if (pagination.isManaged()) {
            HPos halignment = control.getPaginationHalignment();
            // The bar keeps its preferred width instead of stretching.
            layoutInArea(pagination, contentX, contentY + contentHeight - barHeight, contentWidth, barHeight,
                    -1.0, Insets.EMPTY, false, true,
                    halignment == null ? RXPagedPane.DEFAULT_PAGINATION_HALIGNMENT : halignment, VPos.CENTER);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        RXPagedPane<?> control = getSkinnable();
        double inner = inner(height, topInset, bottomInset + barHeight(control, false));
        return leftInset + Math.max(control.getStatePane().minWidth(inner), barWidth(control, true)) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        RXPagedPane<?> control = getSkinnable();
        double inner = inner(height, topInset, bottomInset + barHeight(control, false));
        return leftInset + Math.max(control.getStatePane().prefWidth(inner), barWidth(control, false)) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        RXPagedPane<?> control = getSkinnable();
        double inner = inner(width, leftInset, rightInset);
        return topInset + control.getStatePane().minHeight(inner) + barHeight(control, true) + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        RXPagedPane<?> control = getSkinnable();
        double inner = inner(width, leftInset, rightInset);
        return topInset + control.getStatePane().prefHeight(inner) + barHeight(control, false) + bottomInset;
    }

    // The state pane's share of a size the parent gives, which content whose height depends on
    // its width needs; -1 when the parent asks without one.
    private static double inner(double size, double before, double after) {
        return size == -1 ? -1 : Math.max(0.0, size - before - after);
    }

    private static double barWidth(RXPagedPane<?> control, boolean minimum) {
        RXPagination pagination = control.getPagination();
        if (!pagination.isManaged()) {
            return 0.0;
        }
        double min = pagination.minWidth(-1);
        return minimum ? min : bounded(min, pagination.prefWidth(-1), pagination.maxWidth(-1));
    }

    private static double barHeight(RXPagedPane<?> control, boolean minimum) {
        RXPagination pagination = control.getPagination();
        if (!pagination.isManaged()) {
            return 0.0;
        }
        double min = pagination.minHeight(-1);
        return minimum ? min : bounded(min, pagination.prefHeight(-1), pagination.maxHeight(-1));
    }

    // The size a JavaFX container gives a child that keeps its preferred size: the minimum
    // wins over the preferred size and over the maximum.
    private static double bounded(double min, double pref, double max) {
        return Math.min(Math.max(pref, min), Math.max(min, max));
    }
}
