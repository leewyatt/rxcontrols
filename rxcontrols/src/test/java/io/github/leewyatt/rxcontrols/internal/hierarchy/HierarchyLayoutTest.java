package io.github.leewyatt.rxcontrols.internal.hierarchy;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HierarchyLayoutTest {

    private static final double SIBLING_GAP = 24.0;
    private static final double BRANCH_GAP = 40.0;
    private static final double LEVEL_GAP = 56.0;
    private static final double EPSILON = 1.0e-6;

    // R -> [A, B], A -> [A1, A2], B -> [B1, B2], depth first.
    private static final int[] TWO_LEVELS = {-1, 0, 1, 1, 0, 4, 4};

    private static HierarchyLayout layout(int[] parents, double[] breadths, double[] lengths) {
        return layout(parents, breadths, lengths, 0.0);
    }

    private static HierarchyLayout layout(int[] parents, double[] breadths, double[] lengths, double alignment) {
        return HierarchyLayout.of(parents, breadths, lengths, SIBLING_GAP, BRANCH_GAP, LEVEL_GAP, alignment);
    }

    private static double[] filled(int count, double value) {
        double[] values = new double[count];
        Arrays.fill(values, value);
        return values;
    }

    private static void assertCenters(HierarchyLayout layout, double... expected) {
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], layout.centerAcross(i), EPSILON, "card " + i);
        }
    }

    // ==================== Known hierarchies ====================

    @Test
    void cardsOfOneSizeAreEvenlySpaced() {
        HierarchyLayout layout = layout(TWO_LEVELS, filled(7, 140.0), filled(7, 56.0));

        // 140 + 24 + 140 + 40 + 140 + 24 + 140
        assertEquals(648.0, layout.breadth(), EPSILON);
        assertEquals(3 * 56.0 + 2 * LEVEL_GAP, layout.length(), EPSILON);
        assertCenters(layout, 324.0, 152.0, 70.0, 234.0, 496.0, 414.0, 578.0);
        assertEquals(0.0, layout.startAlong(0), EPSILON);
        assertEquals(112.0, layout.startAlong(1), EPSILON);
        assertEquals(224.0, layout.startAlong(5), EPSILON);
    }

    @Test
    void cardsOfDifferentSizesKeepTheirDistanceAndTheirLevel() {
        double[] widths = {132, 96, 190, 76, 230, 108, 202};
        double[] heights = {56, 44, 62, 40, 86, 110, 48};

        HierarchyLayout down = layout(TWO_LEVELS, widths, heights);
        HierarchyLayout right = layout(TWO_LEVELS, heights, widths);

        assertValid(TWO_LEVELS, widths, heights, down);
        assertValid(TWO_LEVELS, heights, widths, right);
        // 190 + 24 + 76 + 40 + 108 + 24 + 202
        assertEquals(664.0, down.breadth(), EPSILON);
        assertEquals(56 + 56 + 86 + 56 + 110, down.length(), EPSILON);
        assertEquals(132 + 56 + 230 + 56 + 202, right.length(), EPSILON);
    }

    @Test
    void aShorterCardLiesWhereItIsAlignedOnItsLevel() {
        double[] heights = {56, 44, 62, 40, 86, 110, 48};
        // The levels: 56, then 86 from 112 on, then 110 from 254 on.
        double[] levels = {0, 112, 254, 254, 112, 254, 254};
        double[] room = {0, 42, 48, 70, 0, 0, 62};
        for (double alignment : new double[]{0.0, 0.5, 1.0}) {
            HierarchyLayout layout = layout(TWO_LEVELS, filled(7, 100.0), heights, alignment);

            assertEquals(364.0, layout.length(), EPSILON);
            for (int card = 0; card < 7; card++) {
                assertEquals(levels[card], layout.levelStartAlong(card), EPSILON, "level of " + card);
                assertEquals(levels[card] + alignment * room[card], layout.startAlong(card), EPSILON,
                        "card " + card + " aligned at " + alignment);
            }
        }
    }

    @Test
    void anOnlyChildIsStraightBelowItsParent() {
        HierarchyLayout layout = layout(new int[]{-1, 0, 1}, new double[]{30, 200, 50}, filled(3, 20.0));

        assertCenters(layout, 100.0, 100.0, 100.0);
        assertEquals(200.0, layout.breadth(), EPSILON);
    }

    @Test
    void aBranchUsesTheRoomBesideAShorterOne() {
        // The second branch is a single narrow card, the wide children of the first go below it.
        int[] parents = {-1, 0, 1, 1, 1, 0};
        double[] widths = {100, 100, 100, 100, 100, 100};

        HierarchyLayout layout = layout(parents, widths, filled(6, 40.0));

        assertCenters(layout, 236.0, 174.0, 50.0, 174.0, 298.0, 298.0);
        assertEquals(348.0, layout.breadth(), EPSILON);
    }

    @Test
    void theCardsInBetweenShareTheRoomTwoWideBranchesNeed() {
        // Two branches with three children each, and two single cards between them.
        int[] parents = {-1, 0, 1, 1, 1, 0, 0, 0, 7, 7, 7};

        HierarchyLayout layout = layout(parents, filled(11, 100.0), filled(11, 40.0));

        double first = layout.centerAcross(1);
        double step = layout.centerAcross(5) - first;
        assertEquals((layout.centerAcross(7) - first) / 3.0, step, EPSILON);
        assertEquals(step, layout.centerAcross(6) - layout.centerAcross(5), EPSILON);
        assertTrue(step > 100.0 + SIBLING_GAP);
        assertValid(parents, filled(11, 100.0), filled(11, 40.0), layout);
    }

    @Test
    void aParentStandsRightAboveAChildThatIsAlmostInTheMiddle() {
        double[] widths = {100, 100, 60, 90};
        HierarchyLayout almost = layout(new int[]{-1, 0, 0, 0}, widths, filled(4, 40.0));
        assertEquals(almost.centerAcross(2), almost.centerAcross(0), EPSILON);

        widths[3] = 60;
        HierarchyLayout apart = layout(new int[]{-1, 0, 0, 0}, widths, filled(4, 40.0));
        assertEquals((apart.centerAcross(1) + apart.centerAcross(3)) / 2.0, apart.centerAcross(0), EPSILON);
        assertEquals(10.0, Math.abs(apart.centerAcross(2) - apart.centerAcross(0)), EPSILON);
    }

    @Test
    void severalRootsStandNextToEachOther() {
        HierarchyLayout layout = layout(new int[]{-1, 0, 0, -1, -1}, filled(5, 100.0), filled(5, 40.0));

        assertValid(new int[]{-1, 0, 0, -1, -1}, filled(5, 100.0), filled(5, 40.0), layout);
        assertEquals(layout.startAlong(0), layout.startAlong(3), EPSILON);
        assertEquals(layout.centerAcross(0) + 100.0 + SIBLING_GAP, layout.centerAcross(3), EPSILON);
    }

    @Test
    void withoutCardsThereIsNothing() {
        HierarchyLayout layout = layout(new int[0], new double[0], new double[0]);

        assertEquals(0.0, layout.breadth());
        assertEquals(0.0, layout.length());
    }

    // ==================== Any hierarchy ====================

    @Test
    void randomHierarchiesNeverOverlap() {
        Random random = new Random(42);
        for (int run = 0; run < 400; run++) {
            int count = 1 + random.nextInt(60);
            int[] parents = randomTree(random, count, 1 + random.nextInt(8), run % 5 == 0);
            double[] breadths = random.doubles(count, 1.0, 300.0).map(Math::rint).toArray();
            double[] lengths = random.doubles(count, 1.0, 120.0).map(Math::rint).toArray();

            double alignment = run % 3 / 2.0;
            assertValid(parents, breadths, lengths, layout(parents, breadths, lengths, alignment), alignment);
        }
    }

    // Depth first, as a tree is shown: the parent of a card is on the path to the card before it.
    private static int[] randomTree(Random random, int count, int maxDepth, boolean severalRoots) {
        int[] parents = new int[count];
        int[] depths = new int[count];
        parents[0] = -1;
        for (int i = 1; i < count; i++) {
            int parent = i - 1;
            while (parent > 0 && (depths[parent] >= maxDepth || random.nextInt(3) == 0)) {
                parent = Math.max(0, parents[parent]);
            }
            boolean root = severalRoots && parent == 0 && random.nextInt(3) == 0;
            parents[i] = root ? -1 : parent == 0 && severalRoots ? lastRoot(parents, i) : parent;
            depths[i] = parents[i] < 0 ? 0 : depths[parents[i]] + 1;
        }
        return parents;
    }

    private static int lastRoot(int[] parents, int before) {
        int card = before - 1;
        while (parents[card] >= 0) {
            card--;
        }
        return card;
    }

    private static void assertValid(int[] parents, double[] breadths, double[] lengths, HierarchyLayout layout) {
        assertValid(parents, breadths, lengths, layout, 0.0);
    }

    private static void assertValid(int[] parents, double[] breadths, double[] lengths, HierarchyLayout layout,
                                    double alignment) {
        int count = parents.length;
        int[] depths = new int[count];
        int[] lastOnLevel = new int[count];
        Arrays.fill(lastOnLevel, -1);
        double[] firstChild = filled(count, Double.NaN);
        double[] lastChild = new double[count];
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            int parent = parents[i];
            depths[i] = parent < 0 ? 0 : depths[parent] + 1;
            double start = layout.centerAcross(i) - breadths[i] / 2.0;
            int before = lastOnLevel[depths[i]];
            if (before >= 0) {
                double gap = start - layout.centerAcross(before) - breadths[before] / 2.0;
                double smallest = parents[before] == parent ? SIBLING_GAP : BRANCH_GAP;
                assertTrue(gap >= smallest - EPSILON, "gap " + gap + " between " + before + " and " + i
                        + " of " + Arrays.toString(parents));
                assertEquals(layout.startAlong(before) + alignment * lengths[before],
                        layout.startAlong(i) + alignment * lengths[i], EPSILON);
            }
            lastOnLevel[depths[i]] = i;
            if (parent >= 0) {
                assertTrue(layout.startAlong(i) >= layout.startAlong(parent) + lengths[parent] + LEVEL_GAP - EPSILON);
                firstChild[parent] = Double.isNaN(firstChild[parent]) ? layout.centerAcross(i) : firstChild[parent];
                lastChild[parent] = layout.centerAcross(i);
            }
            low = Math.min(low, start);
            high = Math.max(high, start + breadths[i]);
            assertTrue(layout.startAlong(i) + lengths[i] <= layout.length() + EPSILON);
        }
        assertEquals(0.0, low, EPSILON);
        assertEquals(layout.breadth(), high, EPSILON);
        for (int i = 0; i < count; i++) {
            if (!Double.isNaN(firstChild[i])) {
                assertTrue(Math.abs((firstChild[i] + lastChild[i]) / 2.0 - layout.centerAcross(i)) < 8.0);
            }
        }
    }

    // ==================== Size ====================

    @Test
    void largeHierarchiesAreArrangedQuickly() {
        int count = 100_000;
        int[] chain = new int[count];
        int[] flat = new int[count];
        int[] comb = new int[count];
        for (int i = 0; i < count; i++) {
            chain[i] = i - 1;
            flat[i] = i == 0 ? -1 : 0;
            // A long chain with a single card beside each link: 0 -> [1, 2], 2 -> [3, 4] ...
            comb[i] = i == 0 ? -1 : (i - 1) / 2 * 2;
        }
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            for (int[] parents : new int[][]{chain, flat, comb}) {
                layout(parents, filled(count, 100.0), filled(count, 40.0));
            }
        });
    }
}
