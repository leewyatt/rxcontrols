package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXDualPane;

/**
 * Lets the skin of a dual pane, which lives in another package, write the
 * pane's read-only transitioning state. Only the skin knows when its flip
 * transition starts and ends.
 */
public final class DualPaneAccess {

    /**
     * What the pane class installs.
     */
    public interface Bridge {

        /**
         * Sets whether a flip transition is playing.
         *
         * @param pane          the pane
         * @param transitioning whether a flip transition is playing
         */
        void setTransitioning(RXDualPane pane, boolean transitioning);
    }

    private static Bridge bridge;

    private DualPaneAccess() {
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
     * Sets whether a flip transition is playing.
     *
     * @param pane          the pane
     * @param transitioning whether a flip transition is playing
     */
    public static void setTransitioning(RXDualPane pane, boolean transitioning) {
        bridge.setTransitioning(pane, transitioning);
    }
}
