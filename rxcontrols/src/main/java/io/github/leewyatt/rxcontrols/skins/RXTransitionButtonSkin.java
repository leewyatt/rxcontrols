package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXAnimatedButton;
import io.github.leewyatt.rxcontrols.RXTransitionButton;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.RXAnimationTrigger;
import io.github.leewyatt.rxcontrols.event.RXAnimationEvent;
import io.github.leewyatt.rxcontrols.internal.TransitionButtonAccess;
import io.github.leewyatt.rxcontrols.internal.ripple.ArmedRippleTrigger;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleDecoration;
import io.github.leewyatt.rxcontrols.internal.transition.PageTransitionEngine;
import io.github.leewyatt.rxcontrols.internal.transition.TransitionPages;
import io.github.leewyatt.rxcontrols.utils.RXMouse;
import io.github.leewyatt.rxcontrols.utils.RXOS;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Skin for {@link RXTransitionButton}: a ripple layer below a double-page
 * face surface. The front face mirrors the button's own text and graphic in
 * an internal label; the alternate face hosts the
 * {@code alternateContent} node. Face changes are driven by the trigger
 * state and played through the shared {@link TransitionPages} surface.
 *
 * <p>This skin does not extend {@code ButtonSkin} (the faces need to own the
 * text and graphic nodes, which {@code LabeledSkinBase} would compete for),
 * so the standard button behavior is wired here through the public
 * {@code arm()}/{@code disarm()}/{@code fire()} API: mouse arming, SPACE
 * (and ENTER on non-Mac platforms) activation, disarm on focus loss, and
 * the default/cancel button accelerators. Mnemonics and arrow-key focus
 * traversal rely on JavaFX-internal APIs and are not supported.</p>
 *
 * <p>The skin takes the button over when it is installed on the button, not
 * when it is constructed.</p>
 */
public class RXTransitionButtonSkin extends RXSkinBase<RXTransitionButton> {

    private static final boolean MAC = RXOS.isMacOS();
    private static final KeyCombination DEFAULT_BUTTON_COMBO = new KeyCodeCombination(KeyCode.ENTER);
    private static final KeyCombination CANCEL_BUTTON_COMBO = new KeyCodeCombination(KeyCode.ESCAPE);

    // ==================== Nodes ====================

    private final TransitionPages pages = new TransitionPages("page", true);
    private final Label frontCaption = new Label();
    // Created on activation: the decoration registers handlers and listeners
    // on the button as soon as it is constructed.
    private RippleDecoration ripple;
    private ArmedRippleTrigger rippleTrigger;

    // ==================== Behavior state ====================

    private boolean keyDown;
    private boolean activated;
    private boolean disposed;

    private final Runnable defaultButtonRunnable = () -> fireFromAccelerator();
    private final Runnable cancelButtonRunnable = () -> fireFromAccelerator();
    private final InvalidationListener skinListener = observable -> activate();

    // ==================== Constructors ====================

    /**
     * Creates the skin for the given button. The skin starts showing and
     * driving the button once it is installed as the button's skin.
     *
     * @param button the button this skin is attached to
     */
    public RXTransitionButtonSkin(RXTransitionButton button) {
        super(button);

        // Front face: an internal label mirroring the button's Labeled API.
        // mnemonicParsing is deliberately not mirrored: the label would render
        // the mnemonic affordance without firing the button.
        frontCaption.setMnemonicParsing(false);
        frontCaption.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        // setAll drops the built-in .label class. Its text fill and font are
        // bound to the button, so .label rules cannot style it anyway, and the
        // class does harm: .label:disabled dims it a second time inside the
        // disabled button, and it shares JavaFX's style cache with a .label on
        // the alternate page. The bound text fill leaves no cached -fx-text-fill
        // in that shared entry, so once the button is focused the alternate
        // label's text fill resets to black.
        frontCaption.getStyleClass().setAll("front-caption");
        pages.getPageA().getChildren().add(frontCaption);

        // Weak: setSkin drops a skin of the installed class without disposing
        // it, and nothing else may keep such a skin reachable from the button.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        button.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> button.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a
    // second skin of the installed class. Taking the button over only once
    // installed keeps a skin that never gets installed from adding a second
    // face and ripple, taking the alternate content, wiring a second set of
    // handlers and scene accelerators, or being kept reachable by the
    // button; it also runs after the replaced skin has been disposed.
    private void activate() {
        RXTransitionButton button = getSkinnable();
        if (activated || disposed || button == null || button.getSkin() != this) {
            return;
        }
        activated = true;
        ripple = new RippleDecoration(button, button.rippleEnabledProperty(),
                button.stateOverlayEnabledProperty(), button.rippleFillProperty(),
                button::getRippleOpacity, null, button.rippleCornerRadiusProperty());
        rippleTrigger = new ArmedRippleTrigger(button, ripple,
                button::isRippleEnabled, button::isRippleCentered);
        getChildren().addAll(ripple.getLayer(), pages);

        // Registered before the bindings, so it runs after they are released:
        // the alternate content and the button's graphic belong to the
        // button and must not keep this skin's nodes reachable.
        disposer.registerDisposeTask(() -> {
            pages.getPageB().getChildren().clear();
            frontCaption.setGraphic(null);
        });
        bindFrontLabel(button);
        setPageContent(pages.getPageB(), button.getAlternateContent());
        // A skin installed while the trigger is active starts on the
        // alternate face, without playing a transition.
        if (showAlternate()) {
            pages.directCutTo(pages.getPageB());
        }

        wireFaces(button);
        wireBehavior(button);
        wireAccelerators(button);
    }

    private void bindFrontLabel(RXTransitionButton button) {
        disposer.registerBinding(frontCaption.textProperty(), button.textProperty());
        disposer.registerBinding(frontCaption.graphicProperty(), button.graphicProperty());
        disposer.registerBinding(frontCaption.fontProperty(), button.fontProperty());
        disposer.registerBinding(frontCaption.textFillProperty(), button.textFillProperty());
        disposer.registerBinding(frontCaption.ellipsisStringProperty(), button.ellipsisStringProperty());
        disposer.registerBinding(frontCaption.contentDisplayProperty(), button.contentDisplayProperty());
        disposer.registerBinding(frontCaption.graphicTextGapProperty(), button.graphicTextGapProperty());
        disposer.registerBinding(frontCaption.alignmentProperty(), button.alignmentProperty());
        disposer.registerBinding(frontCaption.textAlignmentProperty(), button.textAlignmentProperty());
        disposer.registerBinding(frontCaption.textOverrunProperty(), button.textOverrunProperty());
        disposer.registerBinding(frontCaption.wrapTextProperty(), button.wrapTextProperty());
        disposer.registerBinding(frontCaption.underlineProperty(), button.underlineProperty());
        disposer.registerBinding(frontCaption.lineSpacingProperty(), button.lineSpacingProperty());
        // labelPadding pads the front face's text and graphic, as it pads those
        // of a Button; the label's own labelPadding is settable from CSS only.
        disposer.registerBinding(frontCaption.paddingProperty(), button.labelPaddingProperty());
    }

    private void wireFaces(RXTransitionButton button) {
        disposer.registerListener(button.hoverProperty(), this::updateFace);
        disposer.registerListener(button.armedProperty(), () -> {
            rippleTrigger.handleArmedChanged();
            updateFace();
        });
        disposer.registerListener(button.animationTriggerProperty(), this::updateFace);
        disposer.registerListener(button.alternateContentProperty(),
                (observable, oldContent, newContent) -> {
                    setPageContent(pages.getPageB(), newContent);
                    // Without alternate content the button keeps its front
                    // face, so gaining or losing it may change the face to show.
                    if ((oldContent == null) != (newContent == null)) {
                        updateFace();
                    }
                });
        disposer.registerEventHandler(button, RXAnimationEvent.PLAY_ANIMATION, event -> {
            // Reject events bubbling up from a nested animation host.
            if (event.getTarget() != button) {
                return;
            }
            event.consume();
            playOnce();
        });
    }

    private void wireBehavior(RXTransitionButton button) {
        // Shared ripple pointer tracking (records the press location for the next arm).
        rippleTrigger.installPointerTracking(disposer);
        rippleTrigger.installPlayRipple(disposer);
        disposer.registerEventHandler(button, MouseEvent.MOUSE_PRESSED, this::mousePressed);
        disposer.registerEventHandler(button, MouseEvent.MOUSE_RELEASED, this::mouseReleased);
        disposer.registerEventHandler(button, MouseEvent.MOUSE_ENTERED, this::mouseEntered);
        disposer.registerEventHandler(button, MouseEvent.MOUSE_EXITED, this::mouseExited);
        disposer.registerEventHandler(button, KeyEvent.KEY_PRESSED, this::keyPressed);
        disposer.registerEventHandler(button, KeyEvent.KEY_RELEASED, this::keyReleased);
        // If the key went down but focus left, the button must disarm or it
        // would stay armed forever.
        disposer.registerListener(button.focusedProperty(), () -> {
            if (keyDown && !button.isFocused()) {
                keyDown = false;
                button.disarm();
            }
        });
    }

    private void wireAccelerators(RXTransitionButton button) {
        disposer.registerListener(button.defaultButtonProperty(),
                () -> setAccelerator(button.getScene(), DEFAULT_BUTTON_COMBO,
                        defaultButtonRunnable, button.isDefaultButton()));
        disposer.registerListener(button.cancelButtonProperty(),
                () -> setAccelerator(button.getScene(), CANCEL_BUTTON_COMBO,
                        cancelButtonRunnable, button.isCancelButton()));
        disposer.registerListener(button.sceneProperty(), (observable, oldScene, newScene) -> {
            if (oldScene != null) {
                setAccelerator(oldScene, DEFAULT_BUTTON_COMBO, defaultButtonRunnable, false);
                setAccelerator(oldScene, CANCEL_BUTTON_COMBO, cancelButtonRunnable, false);
            }
            if (newScene != null) {
                setAccelerator(newScene, DEFAULT_BUTTON_COMBO, defaultButtonRunnable,
                        button.isDefaultButton());
                setAccelerator(newScene, CANCEL_BUTTON_COMBO, cancelButtonRunnable,
                        button.isCancelButton());
            }
        });
        setAccelerator(button.getScene(), DEFAULT_BUTTON_COMBO, defaultButtonRunnable,
                button.isDefaultButton());
        setAccelerator(button.getScene(), CANCEL_BUTTON_COMBO, cancelButtonRunnable,
                button.isCancelButton());
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        if (ripple != null) {
            ripple.layout(getSkinnable().getWidth(), getSkinnable().getHeight());
        }
        pages.resizeRelocate(x, y, w, h);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        double h = (height < 0) ? -1 : Math.max(0.0, height - topInset - bottomInset);
        return leftInset + maxFaceWidth(false, h) + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        double w = (width < 0) ? -1 : Math.max(0.0, width - leftInset - rightInset);
        return topInset + maxFaceHeight(false, w) + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        double h = (height < 0) ? -1 : Math.max(0.0, height - topInset - bottomInset);
        return leftInset + maxFaceWidth(true, h) + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        double w = (width < 0) ? -1 : Math.max(0.0, width - leftInset - rightInset);
        return topInset + maxFaceHeight(true, w) + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        // Buttons do not stretch beyond their preferred size, matching
        // LabeledSkinBase: layout panes clamp to this unless the user
        // raises maxWidth explicitly.
        return getSkinnable().prefWidth(height);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return getSkinnable().prefHeight(width);
    }

    // The button keeps a stable size across the face swap: both faces count.
    // The hint flows to both faces so a content-bias face (e.g. wrapText) is
    // measured against the real cross-axis extent; a non-content-bias face
    // ignores the hint and returns its natural size, so forwarding is safe.
    private double maxFaceWidth(boolean min, double height) {
        StackPane pageA = pages.getPageA();
        StackPane pageB = pages.getPageB();
        return min
                ? Math.max(pageA.minWidth(height), pageB.minWidth(height))
                : Math.max(pageA.prefWidth(height), pageB.prefWidth(height));
    }

    private double maxFaceHeight(boolean min, double width) {
        StackPane pageA = pages.getPageA();
        StackPane pageB = pages.getPageB();
        return min
                ? Math.max(pageA.minHeight(width), pageB.minHeight(width))
                : Math.max(pageA.prefHeight(width), pageB.prefHeight(width));
    }

    // ==================== Faces ====================

    private void updateFace() {
        boolean showingAlternate = pages.getCurrentPage() == pages.getPageB();
        if (showAlternate() != showingAlternate) {
            showFace(false);
        }
    }

    // Without alternate content the button keeps its front face, even while
    // the trigger state is active.
    private boolean showAlternate() {
        return isTriggerActive() && getSkinnable().getAlternateContent() != null;
    }

    private boolean isTriggerActive() {
        RXTransitionButton button = getSkinnable();
        return switch (triggerOrDefault(button)) {
            case HOVER -> button.isHover();
            case PRESSED -> button.isArmed();
            case NONE -> false;
        };
    }

    // Shows the face derived from the current state; playOnce shows the
    // alternate face regardless of the trigger, then converges back.
    private void showFace(boolean playOnce) {
        pages.interrupt();
        // The stop notifies transitioning listeners, which may have removed
        // the skin or changed the state the face is derived from, so the
        // target is derived only now.
        if (disposed) {
            return;
        }
        RXTransitionButton button = getSkinnable();
        boolean alternate = showAlternate() || (playOnce && button.getAlternateContent() != null);
        StackPane target = alternate ? pages.getPageB() : pages.getPageA();
        if (target == pages.getCurrentPage()) {
            // Already the shown face. A transition such a listener started
            // is left to run; otherwise the stopped one's pages are settled.
            if (!pages.isTransitioning()) {
                pages.directCutTo(target);
                TransitionButtonAccess.setTransitioning(button, false);
            }
            return;
        }

        PageAnimation animation = button.getAnimation();
        TransitionDirection direction =
                alternate ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD;
        Duration duration = durationOrDefault(button);

        pages.clearEffectsIfChanged(animation, direction, duration);

        boolean animate = button.getAlternateContent() != null
                && PageTransitionEngine.canAnimate(animation, true, 2, duration, false);
        if (!animate) {
            pages.directCutTo(target);
            TransitionButtonAccess.setTransitioning(button, false);
            if (playOnce) {
                updateFace();
            }
            return;
        }

        pages.transitionTo(target, animation, direction, duration,
                () -> TransitionButtonAccess.setTransitioning(button, true),
                () -> {
                    TransitionButtonAccess.setTransitioning(button, false);
                    if (playOnce) {
                        updateFace();
                    }
                },
                () -> TransitionButtonAccess.setTransitioning(button, false));
    }

    // Plays forward once, then converges back to the current trigger state.
    // Per the RXAnimatedButton contract there is no visible effect when the
    // alternate face is already showing, the button is disabled, or the
    // animation cannot play (null alternate content, zero duration).
    private void playOnce() {
        RXTransitionButton button = getSkinnable();
        if (button.isDisabled() || pages.getCurrentPage() == pages.getPageB()) {
            return;
        }
        boolean animate = button.getAlternateContent() != null
                && PageTransitionEngine.canAnimate(button.getAnimation(), true, 2,
                        durationOrDefault(button), false);
        if (!animate) {
            return;
        }
        showFace(true);
    }

    private static void setPageContent(StackPane page, Node content) {
        if (content == null) {
            page.getChildren().clear();
        } else {
            page.getChildren().setAll(content);
        }
    }

    private static RXAnimationTrigger triggerOrDefault(RXTransitionButton button) {
        RXAnimationTrigger trigger = button.getAnimationTrigger();
        return trigger == null ? RXAnimatedButton.DEFAULT_ANIMATION_TRIGGER : trigger;
    }

    // Normalizes the duration per the RXAnimatedButton contract: null,
    // negative or otherwise unusable values fall back to the default and
    // still animate; only Duration.ZERO disables the animation (it fails the
    // engine gate and falls back to a direct cut).
    private static Duration durationOrDefault(RXTransitionButton button) {
        Duration duration = button.getAnimationDuration();
        if (duration == null || duration.isUnknown() || duration.isIndefinite()
                || duration.lessThan(Duration.ZERO) || !Double.isFinite(duration.toMillis())) {
            return RXAnimatedButton.DEFAULT_ANIMATION_DURATION;
        }
        return duration;
    }

    // ==================== Button Behavior ====================

    // All handlers consume their event, matching the auto-consume default of
    // the standard ButtonBehavior input mappings. For activation keys this is
    // load-bearing: scene accelerators only run for unconsumed events, so the
    // focused button must consume ENTER or a default button would also fire.

    private void mousePressed(MouseEvent event) {
        RXTransitionButton button = getSkinnable();
        if (button.isFocusTraversable()) {
            button.requestFocus();
        }
        if (!button.isArmed() && RXMouse.isPlainPrimaryPress(event)) {
            button.arm();
        }
        event.consume();
    }

    private void mouseReleased(MouseEvent event) {
        RXTransitionButton button = getSkinnable();
        if (!keyDown && button.isArmed()) {
            button.fire();
            button.disarm();
        }
        event.consume();
    }

    private void mouseEntered(MouseEvent event) {
        RXTransitionButton button = getSkinnable();
        if (!keyDown && button.isPressed()) {
            button.arm();
        }
        event.consume();
    }

    private void mouseExited(MouseEvent event) {
        RXTransitionButton button = getSkinnable();
        if (!keyDown && button.isArmed()) {
            button.disarm();
        }
        event.consume();
    }

    private void keyPressed(KeyEvent event) {
        // A modified press (e.g. Ctrl+ENTER) is not an activation: it stays
        // unconsumed for application shortcuts.
        if (!isActivationKey(event) || hasModifier(event)) {
            return;
        }
        RXTransitionButton button = getSkinnable();
        if (!button.isPressed() && !button.isArmed()) {
            keyDown = true;
            button.arm();
        }
        event.consume();
    }

    private void keyReleased(KeyEvent event) {
        if (!isActivationKey(event)) {
            return;
        }
        if (keyDown) {
            keyDown = false;
            RXTransitionButton button = getSkinnable();
            if (button.isArmed()) {
                button.disarm();
                button.fire();
            }
            event.consume();
            return;
        }
        // Mirrors keyPressed: a modified release (e.g. Ctrl+ENTER) stays
        // unconsumed, so a shortcut sees both halves of its key stroke.
        if (!hasModifier(event)) {
            event.consume();
        }
    }

    // SPACE always activates; ENTER activates on non-Mac platforms only,
    // matching the standard ButtonBehavior platform split.
    private static boolean isActivationKey(KeyEvent event) {
        return event.getCode() == KeyCode.SPACE
                || (event.getCode() == KeyCode.ENTER && !MAC);
    }

    private static boolean hasModifier(KeyEvent event) {
        return event.isShiftDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown();
    }

    private void fireFromAccelerator() {
        RXTransitionButton button = getSkinnable();
        // A button inside a hidden ancestor (an unselected tab, a collapsed
        // pane) is still in the scene but must not answer ENTER or ESCAPE.
        if (button != null && RXTreeShowingProperty.isTreeShowing(button) && !button.isDisabled()) {
            button.fire();
        }
    }

    private void setAccelerator(Scene scene, KeyCombination combo, Runnable runnable, boolean set) {
        if (scene == null) {
            return;
        }
        if (set) {
            scene.getAccelerators().put(combo, runnable);
        } else if (scene.getAccelerators().get(combo) == runnable) {
            scene.getAccelerators().remove(combo);
        }
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        disposed = true;
        RXTransitionButton button = getSkinnable();
        if (!activated) {
            // Never installed: the animation belongs to the installed skin.
            pages.dispose(null);
            return;
        }
        Scene scene = button.getScene();
        setAccelerator(scene, DEFAULT_BUTTON_COMBO, defaultButtonRunnable, false);
        setAccelerator(scene, CANCEL_BUTTON_COMBO, cancelButtonRunnable, false);
        TransitionButtonAccess.setTransitioning(button, false);
        ripple.dispose();
        pages.dispose(button.getAnimation());
        getChildren().removeAll(ripple.getLayer(), pages);
    }
}
