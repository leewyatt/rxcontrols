package io.github.leewyatt.rxcontrols.internal.spatial;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import javafx.geometry.Point2D;

/**
 * A request to move a spatial view, kept until the next layout pass: first to an item or a
 * point, when there is one, then by a distance.
 *
 * @param index     the item to show, or {@code -1} for none
 * @param alignment where the item lands on both axes
 * @param center    the point to center, or {@code null} for none
 * @param deltaX    the distance to the right added afterwards
 * @param deltaY    the distance down added afterwards
 */
public record SpatialScroll(int index, RXScrollAlignment alignment, Point2D center, double deltaX, double deltaY) {

    /**
     * Returns a request for an item.
     *
     * @param index     the item index
     * @param alignment where the item lands
     * @return the request
     */
    public static SpatialScroll toItem(int index, RXScrollAlignment alignment) {
        return new SpatialScroll(index, alignment, null, 0, 0);
    }

    /**
     * Returns a request for a point.
     *
     * @param center the point to center
     * @return the request
     */
    public static SpatialScroll toPoint(Point2D center) {
        return new SpatialScroll(-1, RXScrollAlignment.CENTER, center, 0, 0);
    }

    /**
     * Returns the given request followed by a move over a distance.
     *
     * @param before the request to follow, or {@code null} for none
     * @param deltaX the distance to the right
     * @param deltaY the distance down
     * @return the combined request
     */
    public static SpatialScroll by(SpatialScroll before, double deltaX, double deltaY) {
        if (before == null) {
            return new SpatialScroll(-1, RXScrollAlignment.NEAREST, null, deltaX, deltaY);
        }
        return new SpatialScroll(before.index, before.alignment, before.center,
                before.deltaX + deltaX, before.deltaY + deltaY);
    }
}
