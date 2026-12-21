package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXTransitionLabel;

/**
 * Lets the skin of a transition label, which lives in another package, write
 * the label's read-only transitioning state. Only the skin knows when its text
 * transition starts and ends.
 */
public final class TransitionLabelAccess {

    /**
     * What the label class installs.
     */
    public interface Bridge {

        /**
         * Sets whether a text transition is playing.
         *
         * @param label         the label
         * @param transitioning whether a text transition is playing
         */
        void setTransitioning(RXTransitionLabel label, boolean transitioning);
    }

    private static Bridge bridge;

    private TransitionLabelAccess() {
    }

    /**
     * Installs the bridge. Called once, when the label class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets whether a text transition is playing.
     *
     * @param label         the label
     * @param transitioning whether a text transition is playing
     */
    public static void setTransitioning(RXTransitionLabel label, boolean transitioning) {
        bridge.setTransitioning(label, transitioning);
    }
}
