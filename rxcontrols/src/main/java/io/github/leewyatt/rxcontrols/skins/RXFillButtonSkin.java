package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXFillButton;
import io.github.leewyatt.rxcontrols.internal.fill.FillLayer;

/**
 * Skin for {@link RXFillButton}: the {@link RXButtonSkin} plus a fill layer
 * ({@code .fill-layer}) between the button background and the ripple layer. The
 * {@code :filling} pseudo-class is active on the button while any fill is
 * visible.
 */
public class RXFillButtonSkin extends RXButtonSkin {

    private final FillLayer fillLayer;

    /**
     * Creates the skin and wires the fill layer.
     *
     * @param button the button this skin is attached to
     */
    public RXFillButtonSkin(RXFillButton button) {
        super(button);
        fillLayer = new FillLayer(button,
                button.fillAnimationProperty(),
                button.animationTriggerProperty(),
                button.animationDurationProperty(),
                button.fillInsetsProperty(),
                button.fillCornerRadiusProperty());
        updateChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateChildren() {
        super.updateChildren();
        // The first calls come from superclass constructors, before this
        // skin's fields are initialized.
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
     * fill listeners before the {@link RXButtonSkin} cleanup runs.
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
