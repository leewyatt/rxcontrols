package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXTransitionButton;

/**
 * Lets the skin of a transition button, which lives in another package, write
 * the button's read-only transitioning state. Only the skin knows when its face
 * transition starts and ends.
 */
public final class TransitionButtonAccess {

    /**
     * What the button class installs.
     */
    public interface Bridge {

        /**
         * Sets whether a face transition is playing.
         *
         * @param button        the button
         * @param transitioning whether a face transition is playing
         */
        void setTransitioning(RXTransitionButton button, boolean transitioning);
    }

    private static Bridge bridge;

    private TransitionButtonAccess() {
    }

    /**
     * Installs the bridge. Called once, when the button class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets whether a face transition is playing.
     *
     * @param button        the button
     * @param transitioning whether a face transition is playing
     */
    public static void setTransitioning(RXTransitionButton button, boolean transitioning) {
        bridge.setTransitioning(button, transitioning);
    }
}
