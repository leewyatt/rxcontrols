package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXFillLabel;
import io.github.leewyatt.rxcontrols.internal.fill.FillLayer;
import javafx.scene.control.skin.LabelSkin;

/**
 * Skin for {@link RXFillLabel}: the standard {@link LabelSkin} plus a fill layer
 * ({@code .fill-layer}) below the text. The {@code :filling} pseudo-class is
 * active on the label while any fill is visible.
 */
public class RXFillLabelSkin extends LabelSkin {

    private final FillLayer fillLayer;

    /**
     * Creates the skin and wires the fill layer.
     *
     * @param label the label this skin is attached to
     */
    public RXFillLabelSkin(RXFillLabel label) {
        super(label);
        fillLayer = new FillLayer(label,
                label.fillAnimationProperty(),
                label.animationTriggerProperty(),
                label.animationDurationProperty(),
                label.fillInsetsProperty(),
                label.fillCornerRadiusProperty());
        updateChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateChildren() {
        super.updateChildren();
        // The first call comes from the LabeledSkinBase constructor, before
        // this skin's fields are initialized.
        if (fillLayer != null) {
            getChildren().add(0, fillLayer);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        super.layoutChildren(x, y, w, h);
        fillLayer.layoutOverHost(getSkinnable().getWidth(), getSkinnable().getHeight());
    }

    /**
     * Stops the fill animation, removes the fill layer and unregisters all
     * fill listeners before the standard {@link LabelSkin} cleanup runs.
     */
    @Override
    public void dispose() {
        if (getSkinnable() == null) {
            return;
        }
        RXSkinDisposer.disposeInOrder(this::disposeFill, super::dispose);
    }

    private void disposeFill() {
        fillLayer.dispose();
        getChildren().remove(fillLayer);
    }
}
