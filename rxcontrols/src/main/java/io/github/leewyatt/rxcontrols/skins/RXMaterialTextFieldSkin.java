package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;

/**
 * Default skin for {@link RXMaterialTextField}. Forwards the control's Material
 * properties to {@link RXMaterialFieldBaseSkin}, which renders the floating
 * label and the activation lines.
 */
public class RXMaterialTextFieldSkin extends RXMaterialFieldBaseSkin {

    /**
     * Creates the skin for the given control.
     *
     * @param control the field being skinned
     */
    public RXMaterialTextFieldSkin(RXMaterialTextField control) {
        super(control,
                control.leadingProperty(),
                control.trailingProperty(),
                control.textPaddingProperty(),
                control.labelTextProperty(),
                control.labelGraphicProperty(),
                control.floatingLabelProperty(),
                control.animatedProperty(),
                control.animationDurationProperty(),
                control.labelFloatScaleProperty(),
                control.labelGapProperty(),
                control.clearableProperty());
    }
}
