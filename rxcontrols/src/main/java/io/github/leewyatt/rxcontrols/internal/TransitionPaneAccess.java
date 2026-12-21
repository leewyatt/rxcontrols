package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXTransitionPane;

/**
 * Lets the skin of a transition pane, which lives in another package, write the
 * pane's read-only transitioning state. Only the skin knows when its content
 * transition starts and ends.
 */
public final class TransitionPaneAccess {

    /**
     * What the pane class installs.
     */
    public interface Bridge {

        /**
         * Sets whether a content transition is playing.
         *
         * @param pane          the pane
         * @param transitioning whether a content transition is playing
         */
        void setTransitioning(RXTransitionPane pane, boolean transitioning);
    }

    private static Bridge bridge;

    private TransitionPaneAccess() {
    }

    /**
     * Installs the bridge. Called once, when the pane class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets whether a content transition is playing.
     *
     * @param pane          the pane
     * @param transitioning whether a content transition is playing
     */
    public static void setTransitioning(RXTransitionPane pane, boolean transitioning) {
        bridge.setTransitioning(pane, transitioning);
    }
}
