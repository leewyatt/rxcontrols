package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXLineButton;
import io.github.leewyatt.rxcontrols.internal.line.LineLayer;

/**
 * Skin for {@link RXLineButton}: the {@link RXButtonSkin} plus a line layer
 * ({@code .line-layer} holding {@code .line} bars) between the button background
 * and the ripple layer. The {@code :line-showing} pseudo-class is active on the
 * button while any line is visible.
 *
 * <p>The line reference box is the union of the text and graphic bounds,
 * recomputed every layout pass (content changes always trigger a layout);
 * with no visible content it falls back to the padded content area.</p>
 */
public class RXLineButtonSkin extends RXButtonSkin {

    private final LineLayer lineLayer;

    /**
     * Creates the skin and wires the line layer.
     *
     * @param button the button this skin is attached to
     */
    public RXLineButtonSkin(RXLineButton button) {
        super(button);
        lineLayer = new LineLayer(button,
                button.lineAnimationProperty(),
                button.animationTriggerProperty(),
                button.animationDurationProperty(),
                button.lineThicknessProperty(),
                button.lineGapProperty());
        updateChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateChildren() {
        super.updateChildren();
        // The first calls come from superclass constructors, before this
        // skin's fields are initialized.
        if (lineLayer != null) {
            getChildren().add(0, lineLayer);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        super.layoutChildren(x, y, w, h);
        lineLayer.layoutOverHost(getSkinnable().getWidth(), getSkinnable().getHeight(),
                LineLayer.contentReferenceOf(getSkinnable(), getChildren(), x, y, w, h));
    }

    /**
     * Stops the line animation, removes the line layer and unregisters all
     * line listeners before the {@link RXButtonSkin} cleanup runs.
     */
    @Override
    public void dispose() {
        if (getSkinnable() == null) {
            return;
        }
        RXSkinDisposer.disposeInOrder(this::disposeLine, super::dispose);
    }

    private void disposeLine() {
        lineLayer.dispose();
        getChildren().remove(lineLayer);
    }
}
