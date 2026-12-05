package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.internal.PasswordMaskSupport;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.List;

/**
 * Skin for {@link RXMaterialPasswordField}: the shared Material decoration of
 * {@link RXMaterialFieldBaseSkin} plus password masking and a built-in reveal
 * (eye) button composed into the trailing slot (before the clear button).
 * <p>
 * Masking works as in {@link RXPasswordFieldSkin}: the rendered text is rebound so
 * {@code revealPassword} and {@code echoChar} apply immediately, falling back to
 * permanent masking if the text node cannot be found. The {@link #maskText(String)}
 * override and the default-masked guard stay here because JavaFX invokes
 * {@code maskText} on the skin (including during {@code super(...)}, before this
 * skin's fields are assigned — hence the null guard).
 */
public class RXMaterialPasswordFieldSkin extends RXMaterialFieldBaseSkin {

    private static final String REVEAL_BUTTON_CLASS = "builtin-reveal-button";
    private static final String REVEAL_ICON_CLASS = "reveal-icon";

    private final Region revealIcon = new Region();
    private final StackPane revealButton = new StackPane(revealIcon);
    private final PasswordMaskSupport maskSupport;

    /**
     * Creates the skin for the given control.
     *
     * @param control the password field being skinned
     */
    public RXMaterialPasswordFieldSkin(RXMaterialPasswordField control) {
        super(control,
                control.leadingProperty(),
                control.trailingProperty(),
                control.textPaddingProperty(),
                control.labelTextProperty(),
                control.labelGraphicProperty(),
                control.helperTextProperty(),
                control.errorTextProperty(),
                control.invalidProperty(),
                control.floatingLabelProperty(),
                control.animatedProperty(),
                control.animationDurationProperty(),
                control.labelFloatScaleProperty(),
                control.labelGapProperty(),
                control.supportingGapProperty(),
                control.clearableProperty());

        revealIcon.getStyleClass().add(REVEAL_ICON_CLASS);
        RXSizing.lockToPrefSize(revealIcon);
        revealIcon.setMouseTransparent(true);
        revealButton.getStyleClass().add(REVEAL_BUTTON_CLASS);

        maskSupport = new PasswordMaskSupport(this, control, this::maskText,
                control.revealPasswordProperty(), control.echoCharProperty());
        // On degradation (text-node discovery / rebind failure) the mask can no
        // longer be lifted; drop the reveal button so the UI stops offering a
        // toggle that cannot change the display.
        maskSupport.setOnDegraded(this::refreshTrailing);
        maskSupport.install();

        disposer.registerEventHandler(revealButton, MouseEvent.MOUSE_CLICKED, this::onRevealClicked);
        shieldFromEditorMouse(revealButton);
        disposer.registerListener(control.revealButtonVisibleProperty(), this::refreshTrailing);
        disposer.registerDisposeTask(maskSupport::dispose);
    }

    /** {@inheritDoc} */
    @Override
    protected List<Node> builtinTrailingAffordances() {
        // Present only when enabled; withheld once the mask support has
        // degraded (the toggle could no longer change the display).
        if (!isRevealButtonVisible() || maskSupport.isFailed()) {
            return List.of();
        }
        return List.of(revealButton);
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutEditor(Runnable editorLayout) {
        if (maskSupport == null) {
            editorLayout.run();
            return;
        }
        maskSupport.layoutEditor(editorLayout);
    }

    /** {@inheritDoc} */
    @Override
    protected String maskText(String txt) {
        txt = (txt == null) ? "" : txt;
        RXMaterialPasswordField field = (RXMaterialPasswordField) getSkinnable();
        Character echo = (field == null) ? null : field.getEchoChar();
        char ch = (echo == null) ? RXMaterialPasswordField.DEFAULT_ECHO_CHAR : echo;
        // Safe by default: before the dynamic binding is installed (including
        // during super(), when maskSupport is not yet assigned), never reveal.
        if (maskSupport == null || !maskSupport.isInstalled() || field == null || !field.isRevealPassword()) {
            return String.valueOf(ch).repeat(txt.length());
        }
        return txt;
    }

    private boolean isRevealButtonVisible() {
        RXMaterialPasswordField field = (RXMaterialPasswordField) getSkinnable();
        return field != null && field.isRevealButtonVisible();
    }

    private void onRevealClicked(MouseEvent event) {
        RXMaterialPasswordField field = (RXMaterialPasswordField) getSkinnable();
        // No-op unless the dynamic binding is live: flipping revealPassword
        // while masked-for-good would switch the eye icon (:revealed) without
        // changing the display — the UI would lie.
        if (field != null && maskSupport != null && maskSupport.isInstalled()) {
            field.setRevealPassword(!field.isRevealPassword());
        }
        event.consume();
    }
}
