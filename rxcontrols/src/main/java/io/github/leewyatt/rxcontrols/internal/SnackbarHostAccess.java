package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXSnackbarHost;

/**
 * Lets the skin of a snackbar host, which lives in another package, report
 * when the enter and exit transitions of the displayed snackbar have
 * finished. Application code must not be able to settle a request while its
 * transition still plays.
 */
public final class SnackbarHostAccess {

    /**
     * What the host class installs.
     */
    public interface Bridge {

        /**
         * Reports that the enter transition has finished.
         *
         * @param host the host
         */
        void notifyShown(RXSnackbarHost host);

        /**
         * Reports that the exit transition has finished.
         *
         * @param host the host
         */
        void notifyDismissed(RXSnackbarHost host);
    }

    private static Bridge bridge;

    private SnackbarHostAccess() {
    }

    /**
     * Installs the bridge. Called once, when the host class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Reports that the enter transition has finished: fires {@code SHOWN}.
     * Does nothing when no enter is in flight.
     *
     * @param host the host
     */
    public static void notifyShown(RXSnackbarHost host) {
        bridge.notifyShown(host);
    }

    /**
     * Reports that the exit transition has finished: settles the leaving
     * request and promotes the next pending one. Does nothing when no exit is
     * in flight.
     *
     * @param host the host
     */
    public static void notifyDismissed(RXSnackbarHost host) {
        bridge.notifyDismissed(host);
    }
}
