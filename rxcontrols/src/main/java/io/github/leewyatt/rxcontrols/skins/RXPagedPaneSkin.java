package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXPagedPane;
import io.github.leewyatt.rxcontrols.RXPagedPane.PaginationSide;
import io.github.leewyatt.rxcontrols.RXStatePane;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.css.PseudoClass;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * Places the pagination row above or below the state pane and aligns the bar in the space
 * between the two optional slots. The pane owns the nodes and the loading state across
 * skin changes.
 */
public class RXPagedPaneSkin extends RXSkinBase<RXPagedPane<?>> {

    // ==================== Constants ====================

    private static final PseudoClass TOP = PseudoClass.getPseudoClass("top");
    private static final PseudoClass BOTTOM = PseudoClass.getPseudoClass("bottom");

    // ==================== State ====================

    private final Slot leadingSlot = new Slot();
    private final HBox paginationWrapper = new HBox();
    private final Slot trailingSlot = new Slot();
    private final HBox paginationRow = new HBox(leadingSlot, paginationWrapper, trailingSlot);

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
        paginationRow.getStyleClass().add("pagination-row");
        paginationRow.setAlignment(Pos.CENTER_LEFT);
        paginationRow.setFillHeight(false);
        leadingSlot.getStyleClass().add("leading-slot");
        paginationWrapper.getStyleClass().add("pagination-wrapper");
        trailingSlot.getStyleClass().add("trailing-slot");
        trailingSlot.setAlignment(Pos.CENTER_RIGHT);
        HBox.setHgrow(paginationWrapper, Priority.ALWAYS);
        // Without a managed bar the trailing slot still needs to reach the far edge.
        HBox.setHgrow(trailingSlot, Priority.SOMETIMES);

        disposer.registerBinding(leadingSlot.visibleProperty(), leadingSlot.managedProperty());
        disposer.registerBinding(trailingSlot.visibleProperty(), trailingSlot.managedProperty());
        disposer.registerBinding(paginationWrapper.managedProperty(), control.getPagination().managedProperty());
        disposer.registerBinding(paginationWrapper.visibleProperty(), paginationWrapper.managedProperty());
        disposer.registerBinding(paginationRow.managedProperty(), paginationWrapper.managedProperty()
                .or(leadingSlot.managedProperty()).or(trailingSlot.managedProperty()));
        disposer.registerBinding(paginationRow.visibleProperty(), paginationRow.managedProperty());
        disposer.registerListener(control.paginationLeadingProperty(),
                live(() -> updateSlot(leadingSlot, control.getPaginationLeading())));
        disposer.registerListener(control.paginationTrailingProperty(),
                live(() -> updateSlot(trailingSlot, control.getPaginationTrailing())));
        disposer.registerListener(control.paginationHalignmentProperty(), live(this::updateHalignment));
        disposer.registerListener(control.paginationSideProperty(), live(this::updateSide));

        paginationWrapper.getChildren().add(control.getPagination());
        updateSlot(leadingSlot, control.getPaginationLeading());
        updateSlot(trailingSlot, control.getPaginationTrailing());
        updateHalignment();
        getChildren().addAll(control.getStatePane(), paginationRow);
        if (!disposed) {
            updateSide();
        }
    }

    // An earlier listener may have replaced the skin during the same notification.
    private Runnable live(Runnable action) {
        return () -> {
            if (!disposed) {
                action.run();
            }
        };
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        disposed = true;
        if (!activated) {
            return;
        }
        getChildren().removeAll(getSkinnable().getStatePane(), paginationRow);
        paginationWrapper.getChildren().clear();
        updateSlot(leadingSlot, null);
        updateSlot(trailingSlot, null);
    }

    // ==================== Pagination row ====================

    private static final class Slot extends HBox {
        @Override
        protected double computeMinHeight(double width) {
            // A shorter vertical flow can add columns beyond the width reserved by the row.
            return getContentBias() == Orientation.VERTICAL ? prefHeight(width) : super.computeMinHeight(width);
        }
    }

    private static void updateSlot(Slot slot, Node node) {
        slot.managedProperty().unbind();
        if (node == null) {
            slot.setManaged(false);
            slot.getChildren().clear();
        } else {
            slot.managedProperty().bind(node.managedProperty());
            slot.getChildren().setAll(node);
        }
    }

    private void updateHalignment() {
        HPos alignment = getSkinnable().getPaginationHalignment();
        HPos effective = alignment == null ? RXPagedPane.DEFAULT_PAGINATION_HALIGNMENT : alignment;
        paginationWrapper.setAlignment(switch (effective) {
            case LEFT -> Pos.CENTER_LEFT;
            case CENTER -> Pos.CENTER;
            case RIGHT -> Pos.CENTER_RIGHT;
        });
    }

    private boolean isTop() {
        PaginationSide side = getSkinnable().getPaginationSide();
        return (side == null ? RXPagedPane.DEFAULT_PAGINATION_SIDE : side) == PaginationSide.TOP;
    }

    private void updateSide() {
        boolean top = isTop();
        paginationRow.pseudoClassStateChanged(TOP, top);
        paginationRow.pseudoClassStateChanged(BOTTOM, !top);
        // Keep keyboard traversal in visual order without detaching the focused node.
        if (top) {
            paginationRow.toBack();
        } else {
            paginationRow.toFront();
        }
        getSkinnable().requestLayout();
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        RXStatePane statePane = getSkinnable().getStatePane();
        boolean top = isTop();
        double rowHeight = 0;
        if (paginationRow.isManaged()) {
            double available = contentHeight - snapSizeY(statePane.minHeight(contentWidth));
            rowHeight = Math.max(snapSizeY(paginationRow.minHeight(contentWidth)),
                    Math.min(available, snapSizeY(paginationRow.prefHeight(contentWidth))));
            double rowY = top ? contentY : contentY + contentHeight - rowHeight;
            paginationRow.resizeRelocate(contentX, rowY, contentWidth, rowHeight);
        }
        layoutInArea(statePane, contentX, top ? contentY + rowHeight : contentY,
                contentWidth, Math.max(0, contentHeight - rowHeight), -1.0, HPos.CENTER, VPos.CENTER);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        double inner = inner(height, topInset, bottomInset + rowPrefHeight(-1));
        double rowWidth = paginationRow.isManaged() ? paginationRow.minWidth(-1) : 0;
        return leftInset + Math.max(getSkinnable().getStatePane().minWidth(inner), rowWidth) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        double inner = inner(height, topInset, bottomInset + rowPrefHeight(-1));
        double rowWidth = paginationRow.isManaged() ? paginationRow.prefWidth(-1) : 0;
        return leftInset + Math.max(getSkinnable().getStatePane().prefWidth(inner), rowWidth) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        double inner = inner(width, leftInset, rightInset);
        double rowHeight = paginationRow.isManaged() ? paginationRow.minHeight(inner) : 0;
        return topInset + getSkinnable().getStatePane().minHeight(inner) + rowHeight + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        double inner = inner(width, leftInset, rightInset);
        return topInset + getSkinnable().getStatePane().prefHeight(inner) + rowPrefHeight(inner) + bottomInset;
    }

    // The state pane's share of a size the parent gives, which content whose height depends on
    // its width needs; -1 when the parent asks without one.
    private static double inner(double size, double before, double after) {
        return size == -1 ? -1 : Math.max(0.0, size - before - after);
    }

    private double rowPrefHeight(double width) {
        return paginationRow.isManaged() ? paginationRow.prefHeight(width) : 0;
    }
}
