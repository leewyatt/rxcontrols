package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.scene.Node;

/**
 * Lets validation feedback, which lives in another package, reach what an
 * overlay pane keeps to itself: the search for the pane a field's hint card
 * and icon show in, the pane's hint layers, and the wording of the warning
 * for a missing pane.
 */
public final class ValidationFeedbackAccess {

    /**
     * What the overlay pane class installs.
     */
    public interface Bridge {

        /**
         * Returns the overlay pane a field's hint card and icon show in.
         *
         * @param field the field
         * @return the nearest overlay pane above the field in its own window,
         *         or {@code null}
         */
        RXOverlayPane hostOf(Node field);

        /**
         * Returns the hint layer of the pane for a field, creating it on first
         * use: the one above the content for a field in the content, the one
         * above the dialogs for a field in a dialog or another overlay.
         *
         * @param pane  the overlay pane
         * @param field the field
         * @return the hint layer
         */
        ValidationHintLayer layerFor(RXOverlayPane pane, Node field);

        /**
         * Returns the library's wording for a request that found no overlay
         * pane.
         *
         * @param request what was requested
         * @param role    the role of the node the search started from
         * @return the message
         */
        String missingPaneMessage(String request, String role);
    }

    private static Bridge bridge;

    static {
        // The pane installs the bridge when its class is initialized, and a form
        // may look for a pane before any pane exists.
        try {
            Class.forName(RXOverlayPane.class.getName(), true, RXOverlayPane.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private ValidationFeedbackAccess() {
    }

    /**
     * Installs the bridge. Called once, when the overlay pane class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the overlay pane a field's hint card and icon show in.
     *
     * @param field the field
     * @return the overlay pane, or {@code null}
     */
    public static RXOverlayPane hostOf(Node field) {
        return bridge.hostOf(field);
    }

    /**
     * Returns the hint layer of the pane for a field, creating it on first use.
     *
     * @param pane  the overlay pane
     * @param field the field
     * @return the hint layer
     */
    public static ValidationHintLayer layerFor(RXOverlayPane pane, Node field) {
        return bridge.layerFor(pane, field);
    }

    /**
     * Returns the library's wording for a request that found no overlay pane.
     *
     * @param request what was requested
     * @param role    the role of the node the search started from
     * @return the message
     */
    public static String missingPaneMessage(String request, String role) {
        return bridge.missingPaneMessage(request, role);
    }
}
