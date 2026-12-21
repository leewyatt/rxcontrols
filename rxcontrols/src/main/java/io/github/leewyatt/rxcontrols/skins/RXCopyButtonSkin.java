package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.internal.FeedbackSignals;
import io.github.leewyatt.rxcontrols.internal.feedback.AccessibleNames;
import io.github.leewyatt.rxcontrols.internal.feedback.CaptionBinding;
import io.github.leewyatt.rxcontrols.internal.feedback.ClickBehavior;
import io.github.leewyatt.rxcontrols.internal.feedback.FeedbackDurations;
import io.github.leewyatt.rxcontrols.internal.feedback.IndicatorFace;
import io.github.leewyatt.rxcontrols.internal.ripple.ArmedRippleTrigger;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleDecoration;
import io.github.leewyatt.rxcontrols.internal.transition.PageTransitionEngine;
import io.github.leewyatt.rxcontrols.internal.transition.TransitionPages;
import javafx.animation.PauseTransition;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAttribute;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Skin for {@link RXCopyButton}: a ripple layer below two faces. The normal
 * face shows a copy indicator next to the button's own text and graphic; the
 * feedback face shows a check indicator next to the copied text and graphic.
 * The button is sized to the larger of the two faces, so swapping faces never
 * changes its size.
 *
 * <p>The skin owns the feedback state: it swaps to the feedback face and sets
 * the {@code copied} pseudo-class on the button after a successful copy, and
 * a single timer swaps back. Swaps play the button's animation when one is
 * set and cut directly otherwise.</p>
 *
 * <p>This skin does not extend {@code ButtonSkin} (the faces own the text and
 * graphic nodes), so the standard button behavior is wired here through the
 * public {@code arm()}/{@code disarm()}/{@code fire()} API: mouse arming,
 * SPACE (and ENTER on non-Mac platforms) activation, disarm on focus loss,
 * and the default/cancel button accelerators. Mnemonics are not supported.</p>
 */
public class RXCopyButtonSkin extends RXSkinBase<RXCopyButton> {

    private static final PseudoClass COPIED = PseudoClass.getPseudoClass("copied");

    // ==================== Nodes ====================

    private final TransitionPages pages = new TransitionPages("page", true);
    private final IndicatorFace copyFace;
    private final IndicatorFace copiedFace;
    private final RippleDecoration ripple;
    private final ArmedRippleTrigger rippleTrigger;

    // ==================== Feedback state ====================

    private final PauseTransition feedbackTimer = new PauseTransition();

    // ==================== Constructors ====================

    /**
     * Creates the skin for the given button.
     *
     * @param button the button this skin is attached to
     */
    public RXCopyButtonSkin(RXCopyButton button) {
        super(button);

        ripple = new RippleDecoration(button, button.rippleEnabledProperty(),
                button.stateOverlayEnabledProperty(), button.rippleFillProperty(),
                button::getRippleOpacity, null, button.rippleCornerRadiusProperty());
        rippleTrigger = new ArmedRippleTrigger(button, ripple,
                button::isRippleEnabled, button::isRippleCentered);
        copyFace = new IndicatorFace(button, "copy-face");
        copiedFace = new IndicatorFace(button, "copied-face");
        pages.getPageA().getChildren().add(copyFace);
        pages.getPageB().getChildren().add(copiedFace);
        getChildren().addAll(ripple.getLayer(), pages);

        // Registered first, so it runs last: by then the result listener and
        // the timer are gone and nothing can swap the face again.
        disposer.registerDisposeTask(() -> {
            // A direct cut: disposing must not start a transition.
            pages.interrupt();
            pages.directCutTo(pages.getPageA());
            button.pseudoClassStateChanged(COPIED, false);
            pages.dispose(button.getAnimation());
            // Only this skin's nodes: a replacement skin may already have
            // added its own children to the control.
            getChildren().removeAll(ripple.getLayer(), pages);
        });

        bindCaptions(button);
        wireBehavior(button);
        wireFeedback(button);
    }

    private void bindCaptions(RXCopyButton button) {
        Label normal = copyFace.getCaption();
        disposer.registerBinding(normal.textProperty(), button.textProperty());
        disposer.registerBinding(normal.graphicProperty(), button.graphicProperty());
        CaptionBinding.bindAppearance(disposer, normal, button);

        // The feedback face has its own graphic: the button graphic cannot be
        // parented by both faces.
        Label copied = copiedFace.getCaption();
        disposer.registerBinding(copied.textProperty(), button.copiedTextProperty());
        disposer.registerBinding(copied.graphicProperty(), button.copiedGraphicProperty());
        CaptionBinding.bindAppearance(disposer, copied, button);

        // labelPadding pads the whole indicator-and-caption block, as it pads
        // the text and graphic of a standard button.
        disposer.registerBinding(copyFace.paddingProperty(), button.labelPaddingProperty());
        disposer.registerBinding(copiedFace.paddingProperty(), button.labelPaddingProperty());

        // The gap between indicator and caption is laid out by the faces.
        disposer.registerListener(button.graphicTextGapProperty(), () -> {
            copyFace.requestLayout();
            copiedFace.requestLayout();
        });
    }

    private void wireBehavior(RXCopyButton button) {
        // Shared ripple pointer tracking (records the press location for the next arm).
        rippleTrigger.installPointerTracking(disposer);
        rippleTrigger.installPlayRipple(disposer);
        disposer.registerListener(button.armedProperty(), rippleTrigger::handleArmedChanged);
        // Every activation copies, so the behavior is never refused.
        new ClickBehavior(button, () -> Boolean.TRUE).install(disposer);
    }

    private void wireFeedback(RXCopyButton button) {
        feedbackTimer.setOnFinished(event -> showFace(false));
        disposer.registerDisposeTask(feedbackTimer::stop);
        // A result posted before this skin existed is stale: start on the normal face.
        button.getProperties().remove(FeedbackSignals.COPY_RESULT);
        disposer.registerListener(button.getProperties(), this::consumeCopyResult);
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        ripple.layout(getSkinnable().getWidth(), getSkinnable().getHeight());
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

    // ==================== Feedback ====================

    // Every posted result is the outcome of the latest activation, so it
    // replaces whatever feedback is showing: the timer always stops, and the
    // feedback face only comes back for a successful copy with a positive
    // duration.
    private void consumeCopyResult() {
        // Null for unrelated keys and for the notification of this removal.
        Object result = getSkinnable().getProperties().remove(FeedbackSignals.COPY_RESULT);
        if (result == null) {
            return;
        }
        feedbackTimer.stop();
        Duration duration = feedbackDurationOrDefault();
        boolean feedback = Boolean.TRUE.equals(result) && duration.greaterThan(Duration.ZERO);
        showFace(feedback);
        // An indefinite duration keeps the feedback until the next result.
        if (feedback && !duration.isIndefinite()) {
            feedbackTimer.setDuration(duration);
            feedbackTimer.playFromStart();
        }
    }

    private void showFace(boolean copied) {
        StackPane target = copied ? pages.getPageB() : pages.getPageA();
        if (pages.getCurrentPage() == target) {
            return;
        }
        RXCopyButton button = getSkinnable();
        // Latest wins: a running swap jumps to its end before the next one.
        pages.interrupt();
        PageAnimation animation = button.getAnimation();
        TransitionDirection direction =
                copied ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD;
        Duration duration = animationDurationOrDefault();
        pages.clearEffectsIfChanged(animation, direction, duration);
        if (PageTransitionEngine.canAnimate(animation, true, 2, duration, false)) {
            pages.transitionTo(target, animation, direction, duration, null, null, null);
        } else {
            pages.directCutTo(target);
        }
        button.pseudoClassStateChanged(COPIED, copied);
        button.notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
    }

    private Duration feedbackDurationOrDefault() {
        return FeedbackDurations.orDefault(getSkinnable().getFeedbackDuration(),
                RXCopyButton.DEFAULT_FEEDBACK_DURATION);
    }

    // Only Duration.ZERO turns the animation off (it fails the engine gate and
    // falls back to a direct cut); unusable values still animate.
    private Duration animationDurationOrDefault() {
        return FeedbackDurations.finiteOrDefault(getSkinnable().getAnimationDuration(),
                RXCopyButton.DEFAULT_ANIMATION_DURATION);
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.TEXT) {
            // A null or empty copied text is a visual choice (indicator-only
            // feedback); the button still needs a name.
            IndicatorFace face = pages.getCurrentPage() == pages.getPageB() ? copiedFace : copyFace;
            return AccessibleNames.resolve(getSkinnable(), face.getCaption().getText());
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        ripple.dispose();
    }
}
