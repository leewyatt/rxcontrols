package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXTour;

/**
 * Lets the skin of a tour, which lives in another package, reach what the
 * tour keeps to itself: the requests the user makes, the end when the tour
 * leaves its window, and the hook that plays the exit animation.
 */
public final class TourAccess {

    /**
     * Plays the exit of a tour: the card and the backdrop fade out, then the
     * tour is told it is over.
     */
    @FunctionalInterface
    public interface ExitAnimator {

        /**
         * Plays the exit and runs {@code done} when it is over; without
         * animation, runs it before returning. A later call replaces the
         * {@code done} of an earlier one still playing.
         *
         * @param animated whether to fade out
         * @param done     what to run once the tour shows nothing
         */
        void exit(boolean animated, Runnable done);
    }

    /**
     * What the tour class installs.
     */
    public interface Bridge {

        /**
         * Asks for another step on the user's behalf: fires a step change
         * request and, unless it is consumed, goes to the step.
         *
         * @param tour  the tour
         * @param index the index of the step asked for
         */
        void requestStep(RXTour tour, int index);

        /**
         * Asks to end the tour on the user's behalf: fires an end request and,
         * unless it is consumed, ends the tour.
         *
         * @param tour   the tour
         * @param reason why the user ends it
         */
        void requestEnd(RXTour tour, RXTour.EndReason reason);

        /**
         * Ends the tour at once because it has left its window, without a
         * request and without an exit animation.
         *
         * @param tour the tour
         */
        void endDetached(RXTour tour);

        /**
         * Sets what plays the tour's exit, or clears it.
         *
         * @param tour     the tour
         * @param animator the exit animator, or {@code null}
         */
        void setExitAnimator(RXTour tour, ExitAnimator animator);
    }

    private static Bridge bridge;

    private TourAccess() {
    }

    /**
     * Installs the bridge. Called once, when the tour class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Asks for another step on the user's behalf.
     *
     * @param tour  the tour
     * @param index the index of the step asked for
     */
    public static void requestStep(RXTour tour, int index) {
        bridge.requestStep(tour, index);
    }

    /**
     * Asks to end the tour on the user's behalf.
     *
     * @param tour   the tour
     * @param reason why the user ends it
     */
    public static void requestEnd(RXTour tour, RXTour.EndReason reason) {
        bridge.requestEnd(tour, reason);
    }

    /**
     * Ends the tour at once because it has left its window.
     *
     * @param tour the tour
     */
    public static void endDetached(RXTour tour) {
        bridge.endDetached(tour);
    }

    /**
     * Sets what plays the tour's exit, or clears it.
     *
     * @param tour     the tour
     * @param animator the exit animator, or {@code null}
     */
    public static void setExitAnimator(RXTour tour, ExitAnimator animator) {
        bridge.setExitAnimator(tour, animator);
    }
}
