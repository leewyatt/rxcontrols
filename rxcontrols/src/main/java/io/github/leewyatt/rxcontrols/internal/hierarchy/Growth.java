package io.github.leewyatt.rxcontrols.internal.hierarchy;

import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;

/**
 * The direction a hierarchy grows in, as seen in the coordinates of the view. It translates
 * between {@code x} and {@code y} and the two directions of a {@link HierarchyLayout}: along, from
 * the root to the leaves, and across. Everything that depends on the direction goes through here,
 * so the four directions cannot differ in anything else.
 */
public enum Growth {

    /** The root is at the top. */
    DOWN(true, 1.0),

    /** The root is at the bottom. */
    UP(true, -1.0),

    /** The root is on the left. */
    RIGHT(false, 1.0),

    /** The root is on the right. */
    LEFT(false, -1.0);

    private final boolean vertical;
    private final double sign;

    Growth(boolean vertical, double sign) {
        this.vertical = vertical;
        this.sign = sign;
    }

    /**
     * Returns the growth for a direction on the screen.
     *
     * @param direction   the direction
     * @param rightToLeft whether the coordinates of the view run from right to left
     * @return the growth in the coordinates of the view
     */
    public static Growth of(Direction direction, boolean rightToLeft) {
        return switch (direction) {
            case TOP_TO_BOTTOM -> DOWN;
            case BOTTOM_TO_TOP -> UP;
            case LEFT_TO_RIGHT -> rightToLeft ? LEFT : RIGHT;
            case RIGHT_TO_LEFT -> rightToLeft ? RIGHT : LEFT;
        };
    }

    /**
     * Returns whether the levels lie one above the other.
     *
     * @return {@code true} for {@link #DOWN} and {@link #UP}
     */
    public boolean isVertical() {
        return vertical;
    }

    /**
     * Returns whether the root is at the far end of the coordinates.
     *
     * @return {@code true} for {@link #UP} and {@link #LEFT}
     */
    public boolean isReversed() {
        return sign < 0.0;
    }

    /**
     * Returns the part of a point or a size that lies across.
     *
     * @param x the horizontal part
     * @param y the vertical part
     * @return the part across
     */
    public double across(double x, double y) {
        return vertical ? x : y;
    }

    /**
     * Returns how far along a point is. It grows from the root to the leaves in every direction,
     * so it is negative where the coordinates run the other way.
     *
     * @param x the horizontal coordinate
     * @param y the vertical coordinate
     * @return the coordinate along
     */
    public double along(double x, double y) {
        return sign * (vertical ? y : x);
    }

    /**
     * Returns the part of a size that lies along.
     *
     * @param width  the width
     * @param height the height
     * @return the length
     */
    public double length(double width, double height) {
        return vertical ? height : width;
    }

    /**
     * Returns the horizontal coordinate of a point.
     *
     * @param across the coordinate across
     * @param along  the coordinate along
     * @return the horizontal coordinate
     */
    public double x(double across, double along) {
        return vertical ? across : sign * along;
    }

    /**
     * Returns the vertical coordinate of a point.
     *
     * @param across the coordinate across
     * @param along  the coordinate along
     * @return the vertical coordinate
     */
    public double y(double across, double along) {
        return vertical ? sign * along : across;
    }
}
