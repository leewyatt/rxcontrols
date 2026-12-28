package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.internal.spatial.SpatialScroll;
import javafx.geometry.Rectangle2D;

import java.util.Set;

/**
 * Lets the skin of a spatial view, which lives in another package, keep the position of the
 * view on the control, take the requests recorded for the next layout pass, and tell the
 * cells which item to show.
 */
public final class SpatialViewAccess {

    /**
     * What the spatial view class installs.
     */
    public interface Bridge {

        /**
         * Returns the left edge of the visible area.
         *
         * @param view the spatial view
         * @return the world coordinate
         */
        double viewX(RXSpatialView<?> view);

        /**
         * Returns the top edge of the visible area.
         *
         * @param view the spatial view
         * @return the world coordinate
         */
        double viewY(RXSpatialView<?> view);

        /**
         * Sets the top left corner of the visible area.
         *
         * @param view the spatial view
         * @param x    the left edge
         * @param y    the top edge
         */
        void setViewPosition(RXSpatialView<?> view, double x, double y);

        /**
         * Publishes the visible area.
         *
         * @param view   the spatial view
         * @param bounds the area in world coordinates
         */
        void setVisibleBounds(RXSpatialView<?> view, Rectangle2D bounds);

        /**
         * Returns the pending scroll request and forgets it.
         *
         * @param view the spatial view
         * @return the request, or {@code null}
         */
        SpatialScroll takeScroll(RXSpatialView<?> view);

        /**
         * Returns whether all items were to be refreshed, and forgets it.
         *
         * @param view the spatial view
         * @return {@code true} when every item is read again
         */
        boolean takeRefreshAll(RXSpatialView<?> view);

        /**
         * Returns the single items to refresh, compared by identity, and forgets them.
         *
         * @param view the spatial view
         * @return the items, possibly empty
         */
        Set<Object> takeRefreshedItems(RXSpatialView<?> view);

        /**
         * Tells a new cell its view.
         *
         * @param cell the cell
         * @param view the spatial view
         * @param <T>  the item type
         */
        <T> void attachCell(RXSpatialCell<T> cell, RXSpatialView<T> view);

        /**
         * Shows an item in a cell.
         *
         * @param cell the cell
         * @param item the item
         * @param <T>  the item type
         */
        <T> void showItem(RXSpatialCell<T> cell, T item);

        /**
         * Empties a cell.
         *
         * @param cell the cell
         */
        void clearCell(RXSpatialCell<?> cell);
    }

    private static Bridge bridge;

    private SpatialViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the spatial view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the left edge of the visible area, also between two skins.
     *
     * @param view the spatial view
     * @return the world coordinate
     */
    public static double viewX(RXSpatialView<?> view) {
        return bridge.viewX(view);
    }

    /**
     * Returns the top edge of the visible area, also between two skins.
     *
     * @param view the spatial view
     * @return the world coordinate
     */
    public static double viewY(RXSpatialView<?> view) {
        return bridge.viewY(view);
    }

    /**
     * Sets the top left corner of the visible area.
     *
     * @param view the spatial view
     * @param x    the left edge
     * @param y    the top edge
     */
    public static void setViewPosition(RXSpatialView<?> view, double x, double y) {
        bridge.setViewPosition(view, x, y);
    }

    /**
     * Publishes the visible area. Only changes are reported to the listeners of the view.
     *
     * @param view   the spatial view
     * @param bounds the area in world coordinates
     */
    public static void setVisibleBounds(RXSpatialView<?> view, Rectangle2D bounds) {
        bridge.setVisibleBounds(view, bounds);
    }

    /**
     * Returns the pending scroll request and forgets it.
     *
     * @param view the spatial view
     * @return the request, or {@code null}
     */
    public static SpatialScroll takeScroll(RXSpatialView<?> view) {
        return bridge.takeScroll(view);
    }

    /**
     * Returns whether all items were to be refreshed, and forgets it.
     *
     * @param view the spatial view
     * @return {@code true} when every item is read again
     */
    public static boolean takeRefreshAll(RXSpatialView<?> view) {
        return bridge.takeRefreshAll(view);
    }

    /**
     * Returns the single items to refresh, compared by identity, and forgets them.
     *
     * @param view the spatial view
     * @return the items, possibly empty
     */
    public static Set<Object> takeRefreshedItems(RXSpatialView<?> view) {
        return bridge.takeRefreshedItems(view);
    }

    /**
     * Tells a new cell its view.
     *
     * @param cell the cell
     * @param view the spatial view
     * @param <T>  the item type
     */
    public static <T> void attachCell(RXSpatialCell<T> cell, RXSpatialView<T> view) {
        bridge.attachCell(cell, view);
    }

    /**
     * Shows an item in a cell. The index of the cell is set before.
     *
     * @param cell the cell
     * @param item the item
     * @param <T>  the item type
     */
    public static <T> void showItem(RXSpatialCell<T> cell, T item) {
        bridge.showItem(cell, item);
    }

    /**
     * Empties a cell that has no item any more.
     *
     * @param cell the cell
     */
    public static void clearCell(RXSpatialCell<?> cell) {
        bridge.clearCell(cell);
    }
}
