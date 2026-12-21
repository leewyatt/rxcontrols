package io.github.leewyatt.rxcontrols.animation.page;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.util.Duration;

/**
 * Cross-fade transition. The current page fades out while the next page
 * fades in simultaneously.
 */
public class AnimFade extends PageAnimationBase {

    private Interpolator interpolator = Interpolator.EASE_BOTH;

    /**
     * Creates a cross-fade transition.
     */
    public AnimFade() {
    }

    /**
     * Returns the interpolator used for the fade animation.
     *
     * @return the interpolator
     */
    public Interpolator getInterpolator() {
        return interpolator;
    }

    /**
     * Sets the interpolator used for the fade animation.
     *
     * @param interpolator the interpolator
     */
    public void setInterpolator(Interpolator interpolator) {
        this.interpolator = interpolator;
    }

    /** {@inheritDoc} */
    @Override
    public Animation getAnimation(TransitionContext context) {
        Node currentPage = context.getCurrentPage();
        Node nextPage = context.getNextPage();
        Duration duration = context.getDuration();

        if (nextPage != null) {
            nextPage.setOpacity(0);
            nextPage.setVisible(true);
            nextPage.toFront();
        }

        DoubleProperty progress = new SimpleDoubleProperty(0);
        boolean fadeCurrent = currentPage != null && nextPage != null;
        double currentStart = fadeCurrent ? currentPage.getOpacity() : 0.0;
        ChangeListener<Number> progressListener = (obs, oldVal, newVal) -> {
            double p = newVal.doubleValue();
            if (fadeCurrent) {
                currentPage.setOpacity(currentStart * (1.0 - p));
            }
            if (nextPage != null) {
                nextPage.setOpacity(p);
            }
        };

        Runnable finish = () -> {
            progress.removeListener(progressListener);
            if (currentPage != null) {
                currentPage.setOpacity(1.0);
                currentPage.setVisible(false);
            }
            if (nextPage != null) {
                nextPage.setOpacity(1.0);
                nextPage.setVisible(true);
            }
        };
        setFinishAction(finish);

        Timeline timeline = new Timeline();
        if (nextPage != null) {
            progress.addListener(progressListener);
            timeline.getKeyFrames().add(new KeyFrame(duration,
                    new KeyValue(progress, 1.0, interpolator)));
        }

        timeline.setOnFinished(e -> finish.run());

        setCurrentAnimation(timeline);
        return timeline;
    }

    /** {@inheritDoc} */
    @Override
    public void clearEffects(TransitionContext context) {
        super.clearEffects(context);
        for (Node child : context.getContentPane().getChildren()) {
            child.setOpacity(1.0);
        }
    }
}
