package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXDialog;

/**
 * Lets the skin of a dialog, which lives in another package, tell the dialog
 * that its hide transition has finished. Application code must not be able to
 * complete a close while the transition still plays.
 */
public final class DialogAccess {

    /**
     * What the dialog class installs.
     */
    public interface Bridge {

        /**
         * Completes the close in flight once the hide transition has finished.
         *
         * @param dialog the dialog
         */
        void hideCompleted(RXDialog<?> dialog);
    }

    private static Bridge bridge;

    private DialogAccess() {
    }

    /**
     * Installs the bridge. Called once, when the dialog class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Completes the close in flight once the hide transition has finished:
     * fires {@code HIDDEN}, delivers the result and detaches the dialog from
     * its overlay layer. Does nothing when no close is in flight.
     *
     * @param dialog the dialog
     */
    public static void hideCompleted(RXDialog<?> dialog) {
        bridge.hideCompleted(dialog);
    }
}
