package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXCarousel;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;

/**
 * Lets the skin of a carousel, which lives in another package, write the
 * carousel's read-only auto-play progress and transitioning state, and read
 * how the page change being made should be played. Only the skin runs the
 * countdown and the transitions.
 */
public final class CarouselAccess {

    /**
     * What the carousel class installs.
     */
    public interface Bridge {

        /**
         * Sets the progress of the auto-play countdown.
         *
         * @param carousel the carousel
         * @param progress the progress, from 0.0 to 1.0
         */
        void setAutoPlayProgress(RXCarousel carousel, double progress);

        /**
         * Sets whether a page transition is playing.
         *
         * @param carousel      the carousel
         * @param transitioning whether a page transition is playing
         */
        void setTransitioning(RXCarousel carousel, boolean transitioning);

        /**
         * Returns whether the page change being made should be animated.
         *
         * @param carousel the carousel
         * @return {@code true} to animate the change
         */
        boolean isAnimateTransition(RXCarousel carousel);

        /**
         * Returns the direction of the page change being made.
         *
         * @param carousel the carousel
         * @return the direction, or {@code null} to derive it from the indices
         */
        TransitionDirection directionHintOf(RXCarousel carousel);
    }

    private static Bridge bridge;

    private CarouselAccess() {
    }

    /**
     * Installs the bridge. Called once, when the carousel class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets the progress of the auto-play countdown.
     *
     * @param carousel the carousel
     * @param progress the progress, from 0.0 to 1.0
     */
    public static void setAutoPlayProgress(RXCarousel carousel, double progress) {
        bridge.setAutoPlayProgress(carousel, progress);
    }

    /**
     * Sets whether a page transition is playing.
     *
     * @param carousel      the carousel
     * @param transitioning whether a page transition is playing
     */
    public static void setTransitioning(RXCarousel carousel, boolean transitioning) {
        bridge.setTransitioning(carousel, transitioning);
    }

    /**
     * Returns whether the page change being made should be animated. Only
     * meaningful while the selected index changes; {@code true} otherwise.
     *
     * @param carousel the carousel
     * @return {@code true} to animate the change
     */
    public static boolean isAnimateTransition(RXCarousel carousel) {
        return bridge.isAnimateTransition(carousel);
    }

    /**
     * Returns the direction of the page change being made: forward for
     * {@code next()}, backward for {@code previous()}. Only meaningful while
     * the selected index changes; {@code null} otherwise.
     *
     * @param carousel the carousel
     * @return the direction, or {@code null} to derive it from the indices
     */
    public static TransitionDirection directionHintOf(RXCarousel carousel) {
        return bridge.directionHintOf(carousel);
    }
}
