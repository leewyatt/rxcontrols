package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXListSectionHeaderCell;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.control.skin.CellSkinBase;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Default skin for {@link RXListSectionHeaderCell}: the standard {@link CellSkinBase}
 * (Labeled text + graphic) plus, while the header is
 * {@link RXListSectionHeaderCell#isCollapsible() collapsible}, a leading disclosure arrow
 * ({@code .disclosure > .arrow}) that shifts the label content right. The arrow is a
 * shape-backed {@link Region}; its look and its expanded / collapsed orientation are
 * CSS-driven through the cell's {@code :expanded} / {@code :collapsed}
 * pseudo-classes. It is display-only — the whole header row is the toggle, handled
 * by the list view's skin — so it is mouse-transparent. An arrow hidden through CSS
 * ({@code visibility: hidden}) takes no width.
 */
public class RXListSectionHeaderCellSkin extends CellSkinBase<RXListSectionHeaderCell> {

    private final RXSkinDisposer disposer = new RXSkinDisposer();
    private final StackPane disclosure = new StackPane();

    /**
     * Creates the skin and wires the disclosure arrow to the cell's collapsible
     * state.
     *
     * @param cell the cell this skin is attached to
     */
    public RXListSectionHeaderCellSkin(RXListSectionHeaderCell cell) {
        super(cell);
        Region arrow = new Region();
        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        disclosure.getStyleClass().add("disclosure");
        disclosure.getChildren().add(arrow);
        disclosure.setMouseTransparent(true);
        disposer.registerListener(cell.collapsibleProperty(), this::updateChildren);
        // The LabeledSkinBase constructor ran updateChildren() before the disclosure
        // field existed; run it again to attach the arrow.
        updateChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateChildren() {
        super.updateChildren();
        // super.updateChildren() setAll()s the Labeled children, dropping the arrow;
        // the first call comes from the LabeledSkinBase constructor, before the field
        // is initialized.
        if (disclosure != null && getSkinnable().isCollapsible()) {
            getChildren().add(disclosure);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        double arrowWidth = disclosureWidth();
        if (arrowWidth > 0.0) {
            layoutInArea(disclosure, x, y, arrowWidth, h, 0, HPos.CENTER, VPos.CENTER);
        }
        layoutLabelInArea(x + arrowWidth, y, Math.max(0.0, w - arrowWidth), h);
    }

    private boolean showsDisclosure() {
        return getSkinnable().isCollapsible() && disclosure.isVisible();
    }

    private double disclosureWidth() {
        return showsDisclosure() ? snapSizeX(disclosure.prefWidth(-1)) : 0.0;
    }

    // ==================== Measurement ====================

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return super.computeMinWidth(height, topInset, rightInset, bottomInset, leftInset) + disclosureWidth();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return super.computePrefWidth(height, topInset, rightInset, bottomInset, leftInset) + disclosureWidth();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        double label = super.computeMinHeight(width, topInset, rightInset, bottomInset, leftInset);
        return showsDisclosure() ? Math.max(label, topInset + disclosure.minHeight(-1) + bottomInset) : label;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        double label = super.computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
        return showsDisclosure() ? Math.max(label, topInset + disclosure.prefHeight(-1) + bottomInset) : label;
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     *
     * <p>Removes the collapsible-state listener and the disclosure arrow before the
     * standard cell-skin cleanup.
     */
    @Override
    public void dispose() {
        if (getSkinnable() == null) {
            return;
        }
        RXSkinDisposer.disposeInOrder(disposer::dispose, () -> getChildren().remove(disclosure), super::dispose);
    }
}
