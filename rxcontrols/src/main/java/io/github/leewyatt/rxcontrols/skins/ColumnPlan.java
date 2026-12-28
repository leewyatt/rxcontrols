package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Immutable column geometry of a table: the shown leaf columns in display order, their
 * widths and offsets, and the layout of the header cells. The {@link Structure} part
 * depends only on the column tree and is shared by every plan built from it; the widths
 * and the segments also depend on the column width properties and the available width.
 * Scrolling never rebuilds a plan.
 *
 * <p>Leaves fall into three segments, start, center and end; offsets count from the
 * start of their own segment. Only the center segment scrolls. The frozen leaves form the
 * start and end segments, unless they leave no room for the center: then the plan
 * scrolls the end leaves with the center ones, and if that is not enough, the start
 * leaves too. The leaf order does not change, so the dropped leaves stay at their end of
 * the center segment.
 */
final class ColumnPlan {

    // Leftover width below this many pixels is not shared out again.
    private static final double GROW_EPSILON = 1.0e-6;

    final Structure structure;
    // The leaves of each segment after the overflow rule: [0, startCount) is the start
    // segment, then centerCount center leaves, then endCount end leaves.
    final int startCount;
    final int centerCount;
    final int endCount;
    // Snapped widths and segment-relative offsets, by plan leaf index.
    final double[] widths;
    final double[] offsets;
    final double startWidth;
    final double centerWidth;
    final double endWidth;
    // The width of all leaves before flex growth; overflow exists exactly when it is
    // larger than the available width.
    final double baseWidth;
    // The widths of the frozen segments as declared, before flex growth and the overflow
    // rule; the rule compares them with the available width.
    private final double frozenStartWidth;
    private final double frozenEndWidth;
    // Whether any leaf grows into leftover width, which makes the widths depend on the
    // available width.
    final boolean flexible;
    final double available;

    private ColumnPlan(Structure structure, int startCount, int endCount, double[] widths, double[] offsets,
                       double startWidth, double centerWidth, double endWidth, double baseWidth,
                       double frozenStartWidth, double frozenEndWidth, boolean flexible, double available) {
        this.structure = structure;
        this.startCount = startCount;
        this.endCount = endCount;
        this.centerCount = structure.leaves.size() - startCount - endCount;
        this.widths = widths;
        this.offsets = offsets;
        this.startWidth = startWidth;
        this.centerWidth = centerWidth;
        this.endWidth = endWidth;
        this.baseWidth = baseWidth;
        this.frozenStartWidth = frozenStartWidth;
        this.frozenEndWidth = frozenEndWidth;
        this.flexible = flexible;
        this.available = available;
    }

    // ==================== Building ====================

    /**
     * Lays the leaves of a structure out for the given available width.
     *
     * @param structure the leaf order and header layout
     * @param available the width the columns may fill
     * @param snap      snaps a position to the pixel grid
     * @return the plan
     */
    static ColumnPlan build(Structure structure, double available, DoubleUnaryOperator snap) {
        List<RXTableColumn<?, ?>> leaves = structure.leaves;
        int count = leaves.size();
        double[] raw = new double[count];
        double[] max = new double[count];
        double[] grow = new double[count];
        boolean flexible = false;
        double total = 0.0;
        for (int i = 0; i < count; i++) {
            RXTableColumn<?, ?> column = leaves.get(i);
            double min = nonNegative(column.getMinWidth(), 0.0);
            max[i] = Math.max(min, nonNegative(column.getMaxWidth(), Double.MAX_VALUE));
            raw[i] = clampWidth(column, column.getPrefWidth());
            double flexGrow = column.getFlexGrow();
            grow[i] = Double.isFinite(flexGrow) && flexGrow > 0.0 ? flexGrow : 0.0;
            flexible |= grow[i] > 0.0;
            total += raw[i];
        }
        int frozenStart = structure.frozenStartCount;
        int frozenEnd = structure.frozenEndCount;
        // Measured on the frozen segments as declared, before growth, so the base width and
        // the overflow rule do not depend on the available width.
        double[] declared = snappedEdges(raw, snap);
        double frozenStartWidth = declared[frozenStart];
        double frozenEndWidth = declared[count] - declared[count - frozenEnd];
        double baseWidth = declared[count];
        if (flexible && Double.isFinite(available) && available > total) {
            grow(raw, max, grow, available - total);
        }
        int startCount = keepsStart(structure, frozenStartWidth, available) ? frozenStart : 0;
        int endCount = keepsEnd(structure, frozenStartWidth, frozenEndWidth, available) ? frozenEnd : 0;
        int centerEnd = count - endCount;
        // The segments are cut from one run of snapped edges, so together they are exactly
        // as wide as the snapped total: rounding each segment on its own could leave one
        // device pixel to scroll, or a gap, when every column fits.
        double[] edges = snappedEdges(raw, snap);
        double[] widths = new double[count];
        double[] offsets = new double[count];
        for (int i = 0; i < count; i++) {
            int segmentStart = i < startCount ? 0 : i < centerEnd ? startCount : centerEnd;
            widths[i] = edges[i + 1] - edges[i];
            offsets[i] = edges[i] - edges[segmentStart];
        }
        double startWidth = edges[startCount];
        double centerWidth = edges[centerEnd] - edges[startCount];
        double endWidth = edges[count] - edges[centerEnd];
        return new ColumnPlan(structure, startCount, endCount, widths, offsets, startWidth, centerWidth, endWidth,
                baseWidth, frozenStartWidth, frozenEndWidth, flexible, available);
    }

    // The overflow rule: the end segment stays frozen while both frozen segments leave
    // room for the center; the start segment while it alone does.
    private static boolean keepsEnd(Structure structure, double frozenStartWidth, double frozenEndWidth,
                                    double available) {
        return structure.frozenEndCount > 0 && frozenStartWidth + frozenEndWidth < available;
    }

    private static boolean keepsStart(Structure structure, double frozenStartWidth, double available) {
        return structure.frozenStartCount > 0 && frozenStartWidth < available;
    }

    // Whether a resize or a fit may write the column's width: both set prefWidth and
    // clear flexGrow, and a bound property cannot be set.
    static boolean widthSettable(RXTableColumn<?, ?> column) {
        return !column.prefWidthProperty().isBound() && !column.flexGrowProperty().isBound();
    }

    // A width within the column's limits, as a plan lays the column out; the minimum wins
    // over a smaller maximum.
    static double clampWidth(RXTableColumn<?, ?> column, double width) {
        double min = nonNegative(column.getMinWidth(), 0.0);
        double max = Math.max(min, nonNegative(column.getMaxWidth(), Double.MAX_VALUE));
        return Math.max(min, Math.min(nonNegative(width, 0.0), max));
    }

    private static double nonNegative(double value, double fallback) {
        if (Double.isNaN(value)) {
            return fallback;
        }
        return Math.max(0.0, value);
    }

    // Shares the leftover out by flex-grow; a column that reaches its max hands what it
    // cannot take to the others in the next round.
    private static void grow(double[] widths, double[] max, double[] grow, double leftover) {
        boolean[] capped = new boolean[widths.length];
        double remaining = leftover;
        while (remaining > GROW_EPSILON) {
            double totalGrow = 0.0;
            for (int i = 0; i < widths.length; i++) {
                if (!capped[i]) {
                    totalGrow += grow[i];
                }
            }
            if (totalGrow <= 0.0) {
                return;
            }
            double handed = 0.0;
            boolean anyCapped = false;
            for (int i = 0; i < widths.length; i++) {
                if (capped[i] || grow[i] <= 0.0) {
                    continue;
                }
                double share = remaining * grow[i] / totalGrow;
                double room = max[i] - widths[i];
                if (share >= room) {
                    widths[i] = max[i];
                    capped[i] = true;
                    anyCapped = true;
                    handed += room;
                } else {
                    widths[i] += share;
                    handed += share;
                }
            }
            remaining -= handed;
            if (!anyCapped) {
                return;
            }
        }
    }

    // The snapped edge before each leaf and after the last one. Snapping the running
    // position rather than each width makes the snapped widths add up to the snapped
    // total, so the header and the rows land on the same pixels.
    private static double[] snappedEdges(double[] raw, DoubleUnaryOperator snap) {
        double[] edges = new double[raw.length + 1];
        double position = 0.0;
        for (int i = 0; i < raw.length; i++) {
            position += raw[i];
            edges[i + 1] = snap.applyAsDouble(position);
        }
        return edges;
    }

    /**
     * Whether this plan is also the plan for another available width.
     *
     * @param width the available width
     * @return {@code true} when building for {@code width} would give the same plan
     */
    boolean fits(double width) {
        if (width == available) {
            return true;
        }
        if (keepsStart(structure, frozenStartWidth, width) != (startCount > 0)
                || keepsEnd(structure, frozenStartWidth, frozenEndWidth, width) != (endCount > 0)) {
            return false;
        }
        if (!flexible) {
            return true;
        }
        // Without leftover width nothing grows, whatever the width.
        return width <= baseWidth && available <= baseWidth;
    }

    // ==================== Queries ====================

    int leafCount() {
        return structure.leaves.size();
    }

    boolean isCenterLeaf(int leaf) {
        return leaf >= startCount && leaf < startCount + centerCount;
    }

    /**
     * The first center leaf whose right edge lies past {@code x}, in center-segment
     * coordinates; the last center leaf when {@code x} lies past all of them.
     *
     * @param x a position in the center segment
     * @return the plan leaf index, or {@code -1} when the center segment is empty
     */
    int centerLeafAt(double x) {
        int low = startCount;
        int high = startCount + centerCount - 1;
        if (high < low) {
            return -1;
        }
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (offsets[mid] + widths[mid] <= x) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    /**
     * The width the given column is laid out at: a leaf's own width, a group's the sum
     * of its leaves.
     *
     * @param span a header span of this plan's structure
     * @return the width
     */
    double spanWidth(HeaderSpan span) {
        return offsets[span.lastLeaf()] + widths[span.lastLeaf()] - offsets[span.firstLeaf()];
    }

    // ==================== Structure ====================

    /**
     * The width-independent part of a plan: which leaves are shown, in which order, which
     * of them are frozen, and where each header cell sits in the header grid.
     */
    static final class Structure {

        static final Structure EMPTY = new Structure(Collections.emptyList(), 0, 0,
                Collections.emptyList(), 0);

        final List<RXTableColumn<?, ?>> leaves;
        // The leaves of the root columns frozen at the start come first, those frozen at
        // the end last.
        final int frozenStartCount;
        final int frozenEndCount;
        final List<HeaderSpan> spans;
        // The number of header rows.
        final int depth;

        private Structure(List<RXTableColumn<?, ?>> leaves, int frozenStartCount, int frozenEndCount,
                          List<HeaderSpan> spans, int depth) {
            this.leaves = leaves;
            this.frozenStartCount = frozenStartCount;
            this.frozenEndCount = frozenEndCount;
            this.spans = spans;
            this.depth = depth;
        }

        /**
         * Builds the structure of a column tree. A leaf is a column without children; it
         * is shown when it and all of its groups are visible. A group without shown
         * leaves is left out. Root columns frozen at the start come first and those
         * frozen at the end last, each in list order.
         *
         * @param roots the root columns
         * @return the structure
         */
        static Structure of(List<? extends RXTableColumn<?, ?>> roots) {
            int depth = depthOf(roots);
            List<RXTableColumn<?, ?>> leaves = new ArrayList<>();
            List<HeaderSpan> spans = new ArrayList<>();
            collect(rootsAt(roots, RXTableColumn.FrozenSide.START), 0, depth, leaves, spans);
            int frozenStartCount = leaves.size();
            collect(rootsAt(roots, RXTableColumn.FrozenSide.NONE), 0, depth, leaves, spans);
            int centerEnd = leaves.size();
            collect(rootsAt(roots, RXTableColumn.FrozenSide.END), 0, depth, leaves, spans);
            return new Structure(Collections.unmodifiableList(leaves), frozenStartCount, leaves.size() - centerEnd,
                    Collections.unmodifiableList(spans), depth);
        }

        // The root columns frozen at the given side; null counts as NONE.
        private static List<RXTableColumn<?, ?>> rootsAt(List<? extends RXTableColumn<?, ?>> roots,
                                                         RXTableColumn.FrozenSide side) {
            List<RXTableColumn<?, ?>> result = new ArrayList<>();
            for (RXTableColumn<?, ?> root : roots) {
                RXTableColumn.FrozenSide own = root.getFrozenSide();
                if ((own == null ? RXTableColumn.FrozenSide.NONE : own) == side) {
                    result.add(root);
                }
            }
            return result;
        }

        private static int depthOf(List<? extends RXTableColumn<?, ?>> columns) {
            int depth = 0;
            for (RXTableColumn<?, ?> column : columns) {
                if (!column.isVisible()) {
                    continue;
                }
                if (column.getColumns().isEmpty()) {
                    depth = Math.max(depth, 1);
                } else {
                    int below = depthOf(column.getColumns());
                    if (below > 0) {
                        depth = Math.max(depth, below + 1);
                    }
                }
            }
            return depth;
        }

        private static void collect(List<? extends RXTableColumn<?, ?>> columns, int level, int depth,
                                    List<RXTableColumn<?, ?>> leaves, List<HeaderSpan> spans) {
            for (RXTableColumn<?, ?> column : columns) {
                if (!column.isVisible()) {
                    continue;
                }
                if (column.getColumns().isEmpty()) {
                    int leaf = leaves.size();
                    leaves.add(column);
                    spans.add(new HeaderSpan(column, level, depth - level, leaf, leaf, false));
                } else {
                    int first = leaves.size();
                    collect(column.getColumns(), level + 1, depth, leaves, spans);
                    if (leaves.size() > first) {
                        spans.add(new HeaderSpan(column, level, 1, first, leaves.size() - 1, true));
                    }
                }
            }
        }

        /**
         * The header span of a column, or {@code null} when the column is not shown.
         *
         * @param column a leaf or group column
         * @return the span, or {@code null}
         */
        HeaderSpan spanOf(RXTableColumn<?, ?> column) {
            for (HeaderSpan span : spans) {
                if (span.column() == column) {
                    return span;
                }
            }
            return null;
        }
    }

    /**
     * Where one header cell sits: its header row, how many rows it spans downward and
     * which leaves it covers.
     *
     * @param column    the leaf or group column
     * @param level     the header row of its top edge, {@code 0} for the top row
     * @param rowSpan   the number of header rows it covers
     * @param firstLeaf the first plan leaf index it covers
     * @param lastLeaf  the last plan leaf index it covers
     * @param group     whether the column is a group
     */
    record HeaderSpan(RXTableColumn<?, ?> column, int level, int rowSpan, int firstLeaf, int lastLeaf,
                      boolean group) {
    }
}
