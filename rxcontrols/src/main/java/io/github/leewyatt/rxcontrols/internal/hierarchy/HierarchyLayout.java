package io.github.leewyatt.rxcontrols.internal.hierarchy;

import java.util.Arrays;

/**
 * Where the cards of a hierarchy go, as numbers only: neither the nodes nor a scene are needed.
 *
 * <p>A level is as long as the longest card on it, and the next one starts behind it. A shorter card
 * lies at the start of its level, at its end or in between. Across, every branch is packed against
 * the one before it as closely as the gaps allow, level by level, so a card can go above or below
 * the free space of a deeper neighbor. A parent is centered between the centers of its first and its
 * last child, or stands right above a child that is almost there anyway.
 *
 * <p>All coordinates are independent of the direction the hierarchy grows in: <em>along</em> is
 * the direction from the root to the leaves, <em>across</em> the one of the siblings. See
 * {@link Growth} for what they are on the screen.
 */
public final class HierarchyLayout {

    private static final int NONE = -1;

    // With less than this between them, a parent stands right above a child: a line that jumps
    // aside by a few pixels looks like a mistake.
    private static final double ALIGNED_WITHIN = 8.0;

    private final int size;
    private final int[] parents;
    private final double[] breadths;
    private final double siblingGap;
    private final double branchGap;

    private final int[] firstChild;
    private final int[] nextSibling;
    // First the distance to the center of the parent, in the end the center itself.
    private final double[] across;
    private final double[] along;
    private final double[] levelStarts;
    private final Contour[] contours;
    private double breadth;
    private double length;

    // The siblings being arranged, from the first one.
    private final int[] siblings;
    private final double[] positions;
    private final int[] levels;
    // The last sibling before this one that has more levels, or NONE.
    private final int[] deeper;
    // What a sibling was pushed away from, to be shared by those in between.
    private final double[] pushes;
    private final double[] steps;

    private HierarchyLayout(int[] parents, double[] breadths, double siblingGap, double branchGap) {
        this.size = parents.length;
        this.parents = parents;
        this.breadths = breadths;
        this.siblingGap = siblingGap;
        this.branchGap = branchGap;
        firstChild = new int[size];
        nextSibling = new int[size];
        across = new double[size];
        along = new double[size];
        levelStarts = new double[size];
        contours = new Contour[size];
        siblings = new int[size];
        positions = new double[size];
        levels = new int[size];
        deeper = new int[size];
        pushes = new double[size];
        steps = new double[size];
    }

    /**
     * Arranges the cards of a hierarchy.
     *
     * @param parents    for each card the index of its parent, or {@code -1} without one; a parent
     *                   comes before its children, and siblings are in order
     * @param breadths   the size of each card across
     * @param lengths    the size of each card along
     * @param siblingGap the smallest distance between two neighbors with the same parent
     * @param branchGap  the smallest distance between two neighbors with different parents
     * @param levelGap   the distance between two levels
     * @param alignment  where a card lies on its level: {@code 0} at the start, {@code 1} at the end,
     *                   {@code 0.5} in the middle
     * @return the arrangement
     */
    public static HierarchyLayout of(int[] parents, double[] breadths, double[] lengths,
                                     double siblingGap, double branchGap, double levelGap, double alignment) {
        HierarchyLayout layout = new HierarchyLayout(parents, breadths, siblingGap, branchGap);
        layout.arrangeAcross();
        layout.arrangeAlong(lengths, levelGap, alignment);
        return layout;
    }

    /**
     * Returns the center of a card across.
     *
     * @param card the index of the card
     * @return the distance from the outermost edge of all cards
     */
    public double centerAcross(int card) {
        return across[card];
    }

    /**
     * Returns the edge of a card that faces its parent.
     *
     * @param card the index of the card
     * @return the distance from the edge of the first level
     */
    public double startAlong(int card) {
        return along[card];
    }

    /**
     * Returns the edge of the level of a card that faces the level before.
     *
     * @param card the index of the card
     * @return the distance from the edge of the first level
     */
    public double levelStartAlong(int card) {
        return levelStarts[card];
    }

    /**
     * Returns the size of the whole hierarchy across.
     *
     * @return the size, {@code 0} without a card
     */
    public double breadth() {
        return breadth;
    }

    /**
     * Returns the size of the whole hierarchy along.
     *
     * @return the size, {@code 0} without a card
     */
    public double length() {
        return length;
    }

    // ==================== Along ====================

    private void arrangeAlong(double[] lengths, double levelGap, double alignment) {
        int[] depths = new int[size];
        double[] longest = new double[size];
        int depthCount = 0;
        for (int card = 0; card < size; card++) {
            depths[card] = parents[card] == NONE ? 0 : depths[parents[card]] + 1;
            depthCount = Math.max(depthCount, depths[card] + 1);
            longest[depths[card]] = Math.max(longest[depths[card]], lengths[card]);
        }
        double[] starts = new double[depthCount];
        for (int depth = 1; depth < depthCount; depth++) {
            starts[depth] = starts[depth - 1] + longest[depth - 1] + levelGap;
        }
        for (int card = 0; card < size; card++) {
            levelStarts[card] = starts[depths[card]];
            along[card] = levelStarts[card] + alignment * (longest[depths[card]] - lengths[card]);
        }
        length = depthCount == 0 ? 0.0 : starts[depthCount - 1] + longest[depthCount - 1];
    }

    // ==================== Across ====================

    // No recursion, so a long chain does not overflow the stack: from the last card to the first
    // one, all children come before their parent.
    private void arrangeAcross() {
        if (size == 0) {
            return;
        }
        int firstRoot = linkSiblings();
        for (int card = size - 1; card >= 0; card--) {
            contours[card] = firstChild[card] == NONE ? new Contour() : arrangeSiblings(firstChild[card]);
            contours[card].addParent(breadths[card]);
        }
        Contour all = arrangeSiblings(firstRoot);
        double start = Double.POSITIVE_INFINITY;
        double end = Double.NEGATIVE_INFINITY;
        for (int level = 0; level < all.levels; level++) {
            start = Math.min(start, all.start(level));
            end = Math.max(end, all.end(level));
        }
        for (int card = 0; card < size; card++) {
            across[card] += parents[card] == NONE ? -start : across[parents[card]];
        }
        breadth = end - start;
    }

    private int linkSiblings() {
        Arrays.fill(firstChild, NONE);
        int firstRoot = NONE;
        for (int card = size - 1; card >= 0; card--) {
            int parent = parents[card];
            if (parent == NONE) {
                nextSibling[card] = firstRoot;
                firstRoot = card;
            } else {
                nextSibling[card] = firstChild[parent];
                firstChild[parent] = card;
            }
        }
        return firstRoot;
    }

    // Returns the outline of all of them, seen from the center between the first and the last one.
    private Contour arrangeSiblings(int first) {
        int count = 0;
        for (int card = first; card != NONE; card = nextSibling[card]) {
            siblings[count++] = card;
        }
        Contour outline = contours[first];
        positions[0] = 0.0;
        levels[0] = outline.levels;
        deeper[0] = NONE;
        pushes[0] = 0.0;
        steps[0] = 0.0;
        for (int i = 1; i < count; i++) {
            Contour added = contours[siblings[i]];
            pushes[i] = 0.0;
            steps[i] = 0.0;
            levels[i] = added.levels;
            deeper[i] = i - 1;
            while (deeper[i] != NONE && levels[deeper[i]] <= levels[i]) {
                deeper[i] = deeper[deeper[i]];
            }
            positions[i] = place(outline, added, i);
            added.shift += positions[i];
            outline = outline.join(added);
        }
        sharePushes(count);
        double center = centerOver(count);
        for (int i = 0; i < count; i++) {
            across[siblings[i]] = positions[i] - center;
            contours[siblings[i]] = null;
        }
        outline.shift -= center;
        return outline;
    }

    private double centerOver(int count) {
        double center = (positions[0] + positions[count - 1]) / 2.0;
        for (int i = 1; i < count - 1; i++) {
            if (Math.abs(positions[i] - center) < ALIGNED_WITHIN) {
                return positions[i];
            }
        }
        return center;
    }

    // As close to the ones before as the gaps allow on every level both of them have.
    private double place(Contour before, Contour added, int index) {
        double position = before.end(0) + siblingGap - added.start(0);
        int neighbor = index - 1;
        for (int level = 1; level < Math.min(before.levels, added.levels); level++) {
            while (levels[neighbor] <= level) {
                neighbor = deeper[neighbor];
            }
            double needed = before.end(level) + branchGap - added.start(level);
            if (needed > position) {
                double push = needed - position;
                double step = push / (index - neighbor);
                pushes[index] += push;
                steps[index] -= step;
                steps[neighbor] += step;
                position = needed;
            }
        }
        return position;
    }

    // A sibling that had to keep its distance to one that is not next to it leaves a hole in front
    // of itself. The ones in between move evenly into it; no later sibling touches them, as both
    // ends of the hole have more levels.
    private void sharePushes(int count) {
        double push = 0.0;
        double step = 0.0;
        for (int i = count - 1; i >= 0; i--) {
            positions[i] += push;
            step += steps[i];
            push += pushes[i] + step;
        }
    }

    /**
     * The outline of a branch: where it starts and ends on each level. The deepest level comes
     * first, so that a parent can be added at the end, and all of it moves with one number.
     * Joining two outlines only takes as many steps as the smaller one has levels.
     */
    private static final class Contour {

        private double[] starts = new double[2];
        private double[] ends = new double[2];
        private int levels;
        private double shift;

        private double start(int level) {
            return starts[levels - 1 - level] + shift;
        }

        private double end(int level) {
            return ends[levels - 1 - level] + shift;
        }

        private void addParent(double breadth) {
            if (levels == starts.length) {
                starts = Arrays.copyOf(starts, levels * 2);
                ends = Arrays.copyOf(ends, levels * 2);
            }
            starts[levels] = -breadth / 2.0 - shift;
            ends[levels] = breadth / 2.0 - shift;
            levels++;
        }

        private Contour join(Contour next) {
            if (next.levels > levels) {
                for (int level = 0; level < levels; level++) {
                    next.starts[next.levels - 1 - level] = start(level) - next.shift;
                }
                return next;
            }
            for (int level = 0; level < next.levels; level++) {
                ends[levels - 1 - level] = next.end(level) - shift;
            }
            return this;
        }
    }
}
