package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXLineLabel;
import io.github.leewyatt.rxcontrols.internal.line.LineLayer;
import javafx.scene.control.skin.LabelSkin;

/**
 * Skin for {@link RXLineLabel}: the standard {@link LabelSkin} plus a line layer
 * ({@code .line-layer} holding {@code .line} bars) below the text. The
 * {@code :line-showing} pseudo-class is active on the label while any line is
 * visible.
 *
 * <p>The line reference box is the union of the text and graphic bounds,
 * recomputed every layout pass (content changes always trigger a layout);
 * with no visible content it falls back to the padded content area.</p>
 */
public class RXLineLabelSkin extends LabelSkin {

    private final LineLayer lineLayer;

    /**
     * Creates the skin and wires the line layer.
     *
     * @param label the label this skin is attached to
     */
    public RXLineLabelSkin(RXLineLabel label) {
        super(label);
        lineLayer = new LineLayer(label,
                label.lineAnimationProperty(),
                label.animationTriggerProperty(),
                label.animationDurationProperty(),
                label.lineThicknessProperty(),
                label.lineGapProperty());
        updateChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateChildren() {
        super.updateChildren();
        // The first call comes from the LabeledSkinBase constructor, before
        // this skin's fields are initialized.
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
     * line listeners before the standard {@link LabelSkin} cleanup runs.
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
