package io.github.leewyatt.rxcontrols.animation.page;

import io.github.leewyatt.rxcontrols.utils.RXMath;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.effect.MotionBlur;
import javafx.util.Duration;

/**
 * Motion blur transition. The current page blurs and fades out to reveal
 * the next page behind it.
 */
public class AnimMotionBlur extends PageAnimationBase {

    private Interpolator interpolator = Interpolator.EASE_BOTH;
    private final MotionBlur motionBlur = new MotionBlur();
    private double radius;

    /**
     * Creates a motion blur animation with default radius (20).
     */
    public AnimMotionBlur() {
        this(20);
    }

    /**
     * Creates a motion blur animation with the given radius.
     *
     * @param radius the maximum blur radius (clamped to 0–63, the JavaFX MotionBlur API limit)
     */
    public AnimMotionBlur(double radius) {
        setRadius(radius);
    }

    /**
     * Returns the interpolator used for the animation.
     *
     * @return the interpolator
     */
    public Interpolator getInterpolator() {
        return interpolator;
    }

    /**
     * Sets the interpolator used for the animation.
     *
     * @param interpolator the interpolator
     */
    public void setInterpolator(Interpolator interpolator) {
        this.interpolator = interpolator;
    }

    /**
     * Returns the blur radius.
     *
     * @return the blur radius
     */
    public double getRadius() {
        return radius;
    }

    /**
     * Sets the blur radius.
     *
     * @param radius the blur radius
     */
    public void setRadius(double radius) {
        this.radius = RXMath.clamp(radius, 0.0, 63.0);
    }

    /** {@inheritDoc} */
    @Override
    public Animation getAnimation(TransitionContext context) {
        Node currentPage = context.getCurrentPage();
        Node nextPage = context.getNextPage();
        Duration duration = context.getDuration();

        DoubleProperty progress = new SimpleDoubleProperty(0);
        ChangeListener<Number> progressListener;
        if (currentPage != null) {
            double opacityStart = currentPage.getOpacity();
            double radiusEnd = radius;
            progressListener = (obs, oldVal, newVal) -> {
                double p = newVal.doubleValue();
                motionBlur.setRadius(radiusEnd * p);
                currentPage.setOpacity(opacityStart * (1.0 - p));
            };
        } else {
            progressListener = null;
        }

        Runnable finish = () -> {
            if (progressListener != null) {
                progress.removeListener(progressListener);
            }
            if (currentPage != null) {
                currentPage.setEffect(null);
                currentPage.setOpacity(1.0);
                currentPage.setVisible(false);
            }
            if (nextPage != null) {
                nextPage.setVisible(true);
            }
        };
        setFinishAction(finish);

        if (currentPage == null) {
            finish.run();
            return new Timeline();
        }

        if (nextPage != null) {
            nextPage.setVisible(true);
        }
        currentPage.toFront();
        currentPage.setEffect(motionBlur);
        motionBlur.setRadius(0);

        progress.addListener(progressListener);
        Timeline timeline = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(progress, 0)),
                new KeyFrame(duration, new KeyValue(progress, 1.0, interpolator))
        );

        timeline.setOnFinished(e -> finish.run());

        setCurrentAnimation(timeline);
        return timeline;
    }

    /** {@inheritDoc} */
    @Override
    public void clearEffects(TransitionContext context) {
        super.clearEffects(context);
        for (Node child : context.getContentPane().getChildren()) {
            child.setEffect(null);
            child.setOpacity(1.0);
        }
    }
}
