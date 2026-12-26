package io.github.leewyatt.rxcontrols.internal.spatial;

import javafx.geometry.Rectangle2D;

import java.util.Arrays;

/**
 * The rectangles of a list of items, copied into arrays so that finding the items in an
 * area does not call application code. The index of a rectangle is the index of its item.
 *
 * <p>Rectangles are half open: two of them meet only when they overlap by a positive
 * length on both axes, so touching edges do not count and an empty rectangle meets nothing.
 */
public final class SpatialGeometry {

    private static final int MIN_RESULT_CAPACITY = 64;

    private double[] minX = new double[0];
    private double[] minY = new double[0];
    private double[] maxX = new double[0];
    private double[] maxY = new double[0];
    private int size;
    private Rectangle2D union;
    private boolean unionValid;

    /**
     * Creates a geometry without rectangles.
     */
    public SpatialGeometry() {
    }

    // ==================== Content ====================

    /**
     * Forgets every rectangle and makes room for another number of items, none of which has
     * a position yet.
     *
     * @param count the number of items
     */
    public void reset(int count) {
        if (count > minX.length || count < minX.length / 4) {
            minX = new double[count];
            minY = new double[count];
            maxX = new double[count];
            maxY = new double[count];
        }
        size = count;
        Arrays.fill(minX, 0, count, Double.NaN);
        unionValid = false;
    }

    /**
     * Sets the rectangle of an item.
     *
     * @param index  the item index
     * @param bounds the rectangle; {@code null} or a rectangle with a coordinate that is not
     *               finite leaves the item without a position
     */
    public void set(int index, Rectangle2D bounds) {
        boolean placed = isUsable(bounds);
        minX[index] = placed ? bounds.getMinX() : Double.NaN;
        minY[index] = placed ? bounds.getMinY() : Double.NaN;
        maxX[index] = placed ? bounds.getMaxX() : Double.NaN;
        maxY[index] = placed ? bounds.getMaxY() : Double.NaN;
        unionValid = false;
    }

    /**
     * Returns whether a rectangle can be used as a position: it is not {@code null} and all of
     * its coordinates are finite.
     *
     * @param bounds the rectangle, or {@code null}
     * @return {@code true} when it can be used
     */
    public static boolean isUsable(Rectangle2D bounds) {
        return bounds != null && Double.isFinite(bounds.getMinX()) && Double.isFinite(bounds.getMinY())
                && Double.isFinite(bounds.getMaxX()) && Double.isFinite(bounds.getMaxY());
    }

    /**
     * Returns the number of items.
     *
     * @return the item count
     */
    public int size() {
        return size;
    }

    /**
     * Returns whether an item has a position.
     *
     * @param index the item index
     * @return {@code true} when it has a usable rectangle
     */
    public boolean isPlaced(int index) {
        return index >= 0 && index < size && !Double.isNaN(minX[index]);
    }

    /**
     * Returns the left edge of an item.
     *
     * @param index the item index
     * @return the edge, or {@code NaN} without a position
     */
    public double minX(int index) {
        return minX[index];
    }

    /**
     * Returns the top edge of an item.
     *
     * @param index the item index
     * @return the edge, or {@code NaN} without a position
     */
    public double minY(int index) {
        return minY[index];
    }

    /**
     * Returns the right edge of an item.
     *
     * @param index the item index
     * @return the edge, or {@code NaN} without a position
     */
    public double maxX(int index) {
        return maxX[index];
    }

    /**
     * Returns the bottom edge of an item.
     *
     * @param index the item index
     * @return the edge, or {@code NaN} without a position
     */
    public double maxY(int index) {
        return maxY[index];
    }

    // ==================== Queries ====================

    /**
     * Returns whether an item overlaps an area.
     *
     * @param index the item index
     * @param x0    the left edge of the area
     * @param y0    the top edge of the area
     * @param x1    the right edge of the area
     * @param y1    the bottom edge of the area
     * @return {@code true} when they overlap by a positive length on both axes
     */
    public boolean intersects(int index, double x0, double y0, double x1, double y1) {
        // An item without a position fails every comparison.
        return minX[index] < x1 && maxX[index] > x0 && minY[index] < y1 && maxY[index] > y0
                && maxX[index] > minX[index] && maxY[index] > minY[index];
    }

    /**
     * Finds the items that overlap an area by looking at every item.
     *
     * @param x0 the left edge of the area
     * @param y0 the top edge of the area
     * @param x1 the right edge of the area
     * @param y1 the bottom edge of the area
     * @return the item indices in ascending order
     */
    public int[] find(double x0, double y0, double x1, double y1) {
        int[] found = new int[Math.min(size, MIN_RESULT_CAPACITY)];
        int count = 0;
        for (int i = 0; i < size; i++) {
            if (intersects(i, x0, y0, x1, y1)) {
                if (count == found.length) {
                    found = Arrays.copyOf(found, Math.min(size, count * 2));
                }
                found[count++] = i;
            }
        }
        return Arrays.copyOf(found, count);
    }

    /**
     * Returns the smallest rectangle around all items that have a position.
     *
     * @return the rectangle, or {@code null} when no item has a position
     */
    public Rectangle2D union() {
        if (!unionValid) {
            unionValid = true;
            union = measureUnion();
        }
        return union;
    }

    private Rectangle2D measureUnion() {
        double x0 = Double.POSITIVE_INFINITY;
        double y0 = Double.POSITIVE_INFINITY;
        double x1 = Double.NEGATIVE_INFINITY;
        double y1 = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < size; i++) {
            if (!Double.isNaN(minX[i])) {
                x0 = Math.min(x0, minX[i]);
                y0 = Math.min(y0, minY[i]);
                x1 = Math.max(x1, maxX[i]);
                y1 = Math.max(y1, maxY[i]);
            }
        }
        return x1 < x0 ? null : new Rectangle2D(x0, y0, x1 - x0, y1 - y0);
    }
}
