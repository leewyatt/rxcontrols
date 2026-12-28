package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.beans.property.ReadOnlyIntegerProperty;

/**
 * Lets the skin of a navigation menu, which lives in another package, reach
 * what the menu and its overlay pane keep to themselves: the pane the panel
 * shows in and its navigation layer, the read-only open item, the count of
 * {@code show} calls, and the menu's warn-once flag for a missing pane.
 */
public final class NavigationMenuAccess {

    /**
     * What the menu class installs.
     */
    public interface Bridge {

        /**
         * Returns the overlay pane the menu's panel shows in.
         *
         * @param menu the menu
         * @return the nearest overlay pane above the menu in its own window,
         *         or {@code null}
         */
        RXOverlayPane hostOf(RXNavigationMenu menu);

        /**
         * Returns the pane's navigation layer, creating it on first use.
         *
         * @param pane the overlay pane
         * @return the navigation layer of the pane
         */
        NavigationPanelLayer layerOf(RXOverlayPane pane);

        /**
         * Sets the menu's open item.
         *
         * @param menu the menu
         * @param item the open item, or {@code null} when closed
         */
        void setActiveItem(RXNavigationMenu menu, RXNavigationMenuItem item);

        /**
         * Returns the count of accepted {@code show} calls of the menu, which
         * grows by one with each.
         *
         * @param menu the menu
         * @return the count of show requests
         */
        ReadOnlyIntegerProperty showRequestsOf(RXNavigationMenu menu);

        /**
         * Logs that the menu has no overlay pane, once for the menu.
         *
         * @param menu the menu
         */
        void warnNoHost(RXNavigationMenu menu);
    }

    private static Bridge bridge;

    private NavigationMenuAccess() {
    }

    /**
     * Installs the bridge. Called once, when the menu class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the overlay pane the menu's panel shows in.
     *
     * @param menu the menu
     * @return the overlay pane, or {@code null}
     */
    public static RXOverlayPane hostOf(RXNavigationMenu menu) {
        return bridge.hostOf(menu);
    }

    /**
     * Returns the pane's navigation layer, creating it on first use.
     *
     * @param pane the overlay pane
     * @return the navigation layer
     */
    public static NavigationPanelLayer layerOf(RXOverlayPane pane) {
        return bridge.layerOf(pane);
    }

    /**
     * Sets the menu's open item.
     *
     * @param menu the menu
     * @param item the open item, or {@code null} when closed
     */
    public static void setActiveItem(RXNavigationMenu menu, RXNavigationMenuItem item) {
        bridge.setActiveItem(menu, item);
    }

    /**
     * Returns the count of accepted {@code show} calls of the menu.
     *
     * @param menu the menu
     * @return the count of show requests
     */
    public static ReadOnlyIntegerProperty showRequestsOf(RXNavigationMenu menu) {
        return bridge.showRequestsOf(menu);
    }

    /**
     * Logs that the menu has no overlay pane, once for the menu.
     *
     * @param menu the menu
     */
    public static void warnNoHost(RXNavigationMenu menu) {
        bridge.warnNoHost(menu);
    }
}
