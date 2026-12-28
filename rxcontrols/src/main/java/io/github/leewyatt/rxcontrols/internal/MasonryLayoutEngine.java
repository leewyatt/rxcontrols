package io.github.leewyatt.rxcontrols.internal;

import java.util.Objects;

/**
 * Stateless shortest-column placement engine for masonry / waterfall layouts.
 *
 * <p>Given a fixed number of equal-width columns and the vertical extent each
 * item occupies, {@link #place(int, double, int[], double[])} assigns every item
 * to the currently shortest column (the leftmost column wins ties) in source
 * order. Source order is preserved so the caller's scene-graph, focus traversal
 * and accessibility order stay intact.</p>
 *
 * <p>The {@link #place(int, double, int[], BlockHeight)} overload asks each
 * item's extent only after its columns are chosen, so a caller whose heights depend on
 * the slot width can measure every item at the width it is laid out at. Both
 * RXMasonryPane and the precise RXMasonryView path place through it.</p>
 *
 * <p>The engine is pure arithmetic with no JavaFX dependency, so it can be unit
 * tested directly and shared by both the node-based pane and the virtualized
 * RXMasonryView.</p>
 */
public final class MasonryLayoutEngine {

    private static final double EPSILON = 1.0e-6;

    /**
     * Placement result for a run of items, indexed by source order.
     *
     * @param startColumns  the chosen leftmost column index per item
     * @param tops          the top offset within the content box per item
     * @param contentHeight the total stacked content height
     */
    public record Result(int[] startColumns, double[] tops, double contentHeight) {
    }

    /**
     * Supplies an item's vertical extent once its columns are known, so a caller whose
     * heights depend on the slot width can measure against the columns the item lands in.
     */
    @FunctionalInterface
    public interface BlockHeight {

        /**
         * Returns the vertical extent of an item placed at the given columns.
         *
         * @param index       the item's source index
         * @param startColumn the leftmost column the item occupies
         * @param span        the number of columns the item occupies, already clamped
         * @return the vertical extent, including margins; must be finite and non-negative
         */
        double heightOf(int index, int startColumn, int span);
    }

    private MasonryLayoutEngine() {
    }

    /**
     * Places items into columns using the stable shortest-column strategy.
     *
     * @param columns      the number of columns; values below one are treated as one
     * @param vgap         the vertical gap inserted below each placed item; may be negative to overlap
     * @param spans        the column span per item, each clamped to {@code [1, columns]}
     * @param blockHeights the vertical extent per item, including its margins
     * @return the placement result
     * @throws NullPointerException     if {@code spans} or {@code blockHeights} is {@code null}
     * @throws IllegalArgumentException if the arrays differ in length, {@code vgap} is not
     *                                  finite, or any block height is negative or not finite
     */
    public static Result place(int columns, double vgap, int[] spans, double[] blockHeights) {
        Objects.requireNonNull(spans, "spans cannot be null");
        Objects.requireNonNull(blockHeights, "blockHeights cannot be null");
        if (spans.length != blockHeights.length) {
            throw new IllegalArgumentException("spans and blockHeights must have the same length");
        }
        return place(columns, vgap, spans, (index, startColumn, span) -> blockHeights[index]);
    }

    /**
     * Places items into columns using the stable shortest-column strategy, asking each
     * item's extent only after its columns are chosen. The column choice never depends
     * on the item's own extent, so the result equals the array overload fed the same
     * extents.
     *
     * @param columns      the number of columns; values below one are treated as one
     * @param vgap         the vertical gap inserted below each placed item; may be negative to overlap
     * @param spans        the column span per item, each clamped to {@code [1, columns]}
     * @param blockHeight  the extent per item, asked once per item in source order
     * @return the placement result
     * @throws NullPointerException     if {@code spans} or {@code blockHeight} is {@code null}
     * @throws IllegalArgumentException if {@code vgap} is not finite or any block height
     *                                  is negative or not finite
     */
    public static Result place(int columns, double vgap, int[] spans, BlockHeight blockHeight) {
        Objects.requireNonNull(spans, "spans cannot be null");
        Objects.requireNonNull(blockHeight, "blockHeight cannot be null");
        if (!Double.isFinite(vgap)) {
            throw new IllegalArgumentException("vgap must be finite");
        }
        int columnCount = Math.max(1, columns);
        int itemCount = spans.length;
        int[] startColumns = new int[itemCount];
        double[] tops = new double[itemCount];
        double[] columnBottoms = new double[columnCount];
        double maxItemBottom = 0.0;

        for (int i = 0; i < itemCount; i++) {
            int span = clampSpan(spans[i], columnCount);
            int lastStart = columnCount - span;
            int start = 0;
            double top = Double.POSITIVE_INFINITY;
            for (int candidate = 0; candidate <= lastStart; candidate++) {
                double candidateTop = spanTop(columnBottoms, candidate, span);
                if (candidateTop < top - EPSILON) {
                    top = candidateTop;
                    start = candidate;
                }
            }
            startColumns[i] = start;
            tops[i] = top;
            double itemBottom = top + checkHeight(blockHeight.heightOf(i, start, span));
            if (itemBottom > maxItemBottom) {
                maxItemBottom = itemBottom;
            }
            double newBottom = itemBottom + vgap;
            for (int c = start; c < start + span; c++) {
                columnBottoms[c] = newBottom;
            }
        }

        return new Result(startColumns, tops, maxItemBottom);
    }

    private static double checkHeight(double blockHeight) {
        if (!Double.isFinite(blockHeight) || blockHeight < 0.0) {
            throw new IllegalArgumentException("block heights must be finite and non-negative");
        }
        return blockHeight;
    }

    private static int clampSpan(int span, int columnCount) {
        if (span < 1) {
            return 1;
        }
        if (span > columnCount) {
            return columnCount;
        }
        return span;
    }

    private static double spanTop(double[] columnBottoms, int start, int span) {
        double top = 0.0;
        for (int c = start; c < start + span; c++) {
            if (columnBottoms[c] > top) {
                top = columnBottoms[c];
            }
        }
        return top;
    }
}
