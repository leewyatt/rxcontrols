package io.github.leewyatt.rxcontrols.internal.chart;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * Divides a rectangle into tiles with areas in proportion to values, as close to squares as
 * the squarified treemap algorithm gets them (Bruls, Huizing, van Wijk: Squarified Treemaps,
 * 2000).
 */
final class Squarify {

    private Squarify() {
    }

    /**
     * Computes the tiles, the largest one at the top left.
     *
     * @param values the values, 0 or higher
     * @param width  the width of the rectangle
     * @param height the height of the rectangle
     * @return the x and y position, width and height of each value; empty for a value of 0
     */
    static double[][] tiles(double[] values, double width, double height) {
        double[][] tiles = new double[values.length][4];
        double sum = Arrays.stream(values).sum();
        if (sum <= 0.0 || width <= 0.0 || height <= 0.0) {
            return tiles;
        }
        int[] order = IntStream.range(0, values.length).filter(i -> values[i] > 0.0).boxed()
                .sorted((a, b) -> Double.compare(values[b], values[a])).mapToInt(Integer::intValue).toArray();
        double scale = width * height / sum;
        double x = 0.0;
        double y = 0.0;
        double freeWidth = width;
        double freeHeight = height;
        int from = 0;
        while (from < order.length) {
            double side = Math.min(freeWidth, freeHeight);
            double first = values[order[from]] * scale;
            double area = first;
            int to = from + 1;
            while (to < order.length) {
                double last = values[order[to]] * scale;
                double former = worst(first, values[order[to - 1]] * scale, area, side);
                if (worst(first, last, area + last, side) > former) {
                    break;
                }
                area += last;
                to++;
            }
            // The row fills the shorter side of the free rectangle.
            boolean column = freeWidth >= freeHeight;
            double thickness = side > 0.0 ? area / side : 0.0;
            double offset = 0.0;
            for (int i = from; i < to; i++) {
                double length = thickness > 0.0 ? values[order[i]] * scale / thickness : 0.0;
                tiles[order[i]] = column ? new double[] {x, y + offset, thickness, length}
                        : new double[] {x + offset, y, length, thickness};
                offset += length;
            }
            if (column) {
                x += thickness;
                freeWidth = Math.max(0.0, freeWidth - thickness);
            } else {
                y += thickness;
                freeHeight = Math.max(0.0, freeHeight - thickness);
            }
            from = to;
        }
        return tiles;
    }

    /** The worst ratio of the sides in a row of tiles, given its largest and smallest area. */
    private static double worst(double largest, double smallest, double area, double side) {
        double square = side * side;
        return Math.max(square * largest / (area * area), area * area / (square * smallest));
    }
}
