package io.github.leewyatt.rxcontrols.animation.page;

import javafx.animation.Animation;
import javafx.beans.value.ChangeListener;
import javafx.scene.layout.StackPane;

/**
 * Base class for page animations that provides a {@code finishAction} template.
 *
 * <p>Subclasses set a {@link Runnable} via {@link #setFinishAction(Runnable)} that
 * captures the animation's end state. This action is shared between the animation's
 * {@code onFinished} handler and {@link #jumpToEnd()}, ensuring both paths produce
 * the same visual result. Subclasses should also register the playing animation
 * via {@link #setCurrentAnimation(Animation)} so {@link #jumpToEnd()} can stop it.</p>
 */
public abstract class PageAnimationBase implements PageAnimation {

    private Animation currentAnimation;
    private Runnable finishAction;
    private ChangeListener<Number> resizeListener;
    private StackPane resizeGuardPane;

    /**
     * Constructor for subclasses to call.
     */
    protected PageAnimationBase() {
    }

    /**
     * Sets the action to execute when the animation finishes or is jumped to the end.
     *
     * @param action the finish action
     */
    protected void setFinishAction(Runnable action) {
        this.finishAction = action;
    }

    /**
     * Stores a reference to the currently playing animation so it can be stopped
     * by {@link #jumpToEnd()}.
     *
     * @param animation the current animation
     */
    protected void setCurrentAnimation(Animation animation) {
        this.currentAnimation = animation;
    }

    /**
     * Returns the currently playing animation, or {@code null} if none.
     *
     * @return the current animation
     */
    protected Animation getCurrentAnimation() {
        return currentAnimation;
    }

    /** {@inheritDoc} */
    @Override
    public void jumpToEnd() {
        if (currentAnimation != null) {
            currentAnimation.stop();
            currentAnimation = null;
        }
        if (finishAction != null) {
            finishAction.run();
            finishAction = null;
        }
    }

    /**
     * Does nothing by default; subclasses that leave visual side effects
     * behind override this to remove them.
     */
    @Override
    public void clearEffects(TransitionContext context) {
    }

    /**
     * Installs a resize guard on the given content pane. If the pane is resized
     * while the animation registered with {@link #setCurrentAnimation(Animation)}
     * is running or paused, {@link #jumpToEnd()} is called automatically; a resize
     * before that animation starts or after it has stopped is ignored.
     *
     * <p>This is intended for animations that are not resize-safe (e.g. snapshot-based
     * animations). Call {@link #removeResizeGuard()} in the finish action, clearEffects,
     * and dispose methods.</p>
     *
     * @param contentPane the content pane to monitor
     */
    protected void installResizeGuard(StackPane contentPane) {
        removeResizeGuard();
        resizeGuardPane = contentPane;
        // A finished animation keeps its finish action until the next transition
        // sets one; a resize before that transition plays must not run it again.
        resizeListener = (obs, oldVal, newVal) -> {
            if (currentAnimation != null && currentAnimation.getStatus() != Animation.Status.STOPPED) {
                jumpToEnd();
            }
        };
        contentPane.widthProperty().addListener(resizeListener);
        contentPane.heightProperty().addListener(resizeListener);
    }

    /**
     * Removes a previously installed resize guard.
     */
    protected void removeResizeGuard() {
        if (resizeListener != null && resizeGuardPane != null) {
            resizeGuardPane.widthProperty().removeListener(resizeListener);
            resizeGuardPane.heightProperty().removeListener(resizeListener);
            resizeListener = null;
            resizeGuardPane = null;
        }
    }

    /** {@inheritDoc} */
    @Override
    public void dispose() {
        if (currentAnimation != null) {
            currentAnimation.stop();
            currentAnimation = null;
        }
        removeResizeGuard();
        finishAction = null;
    }
}
