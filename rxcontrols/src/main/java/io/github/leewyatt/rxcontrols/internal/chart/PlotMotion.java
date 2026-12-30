package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.util.Duration;

/**
 * What an animated plot asks its owner about motion.
 */
public interface PlotMotion {

    /**
     * Returns whether the owner is visible in a showing window.
     *
     * @return whether it is
     */
    boolean isShowing();

    /**
     * Returns whether a change may be animated: animation is on, and the owner is showing.
     *
     * @return whether to animate
     */
    boolean canAnimate();

    /**
     * Returns the length of a transition.
     *
     * @return the duration, longer than zero while {@link #canAnimate()} is {@code true}
     */
    Duration animationDuration();
}
