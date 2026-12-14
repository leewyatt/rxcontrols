package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.internal.MasonryLayoutEngine.BlockHeight;
import io.github.leewyatt.rxcontrols.internal.MasonryLayoutEngine.Result;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link MasonryLayoutEngine}, locking the shortest-column placement
 * algorithm that both the node-based pane and the virtualized view rely on.
 */
public class MasonryLayoutEngineTest {

    private static final double DELTA = 1.0e-9;

    /**
     * Verifies a single column stacks items top to bottom with one vgap between
     * each, and that the reported content height excludes the trailing vgap.
     */
    @Test
    public void singleColumnStacksWithVgap() {
        Result result = MasonryLayoutEngine.place(1, 5.0,
                new int[]{1, 1, 1}, new double[]{10.0, 20.0, 30.0});

        assertArrayEquals(new int[]{0, 0, 0}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 15.0, 40.0}, result.tops(), DELTA);
        assertEquals(70.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies the canonical shortest-column result: the first three items fill
     * the three empty columns, and the fourth lands in the currently shortest one.
     */
    @Test
    public void placesEachItemInCurrentShortestColumn() {
        Result result = MasonryLayoutEngine.place(3, 0.0,
                new int[]{1, 1, 1, 1}, new double[]{140.0, 220.0, 160.0, 120.0});

        assertArrayEquals(new int[]{0, 1, 2, 0}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 0.0, 0.0, 140.0}, result.tops(), DELTA);
        assertEquals(260.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies that when several columns are equally short, the leftmost one wins,
     * keeping placement deterministic.
     */
    @Test
    public void leftmostColumnWinsTies() {
        Result result = MasonryLayoutEngine.place(3, 0.0,
                new int[]{1, 1, 1, 1}, new double[]{10.0, 10.0, 10.0, 10.0});

        assertArrayEquals(new int[]{0, 1, 2, 0}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 0.0, 0.0, 10.0}, result.tops(), DELTA);
        assertEquals(20.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies the content height of a single item equals its own height, never
     * including a phantom trailing vgap.
     */
    @Test
    public void contentHeightExcludesTrailingVgap() {
        Result result = MasonryLayoutEngine.place(1, 8.0,
                new int[]{1}, new double[]{100.0});

        assertEquals(100.0, result.contentHeight(), DELTA);

        Result multi = MasonryLayoutEngine.place(3, 10.0,
                new int[]{1, 1, 1, 1}, new double[]{140.0, 220.0, 160.0, 120.0});
        assertEquals(270.0, multi.contentHeight(), DELTA);
    }

    /**
     * Verifies an empty run produces empty placement arrays and zero height.
     */
    @Test
    public void emptyInputProducesZeroHeight() {
        Result result = MasonryLayoutEngine.place(3, 5.0, new int[]{}, new double[]{});

        assertArrayEquals(new int[]{}, result.startColumns());
        assertArrayEquals(new double[]{}, result.tops(), DELTA);
        assertEquals(0.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies a span greater than the column count is clamped to the full row,
     * raising every column to the item's bottom.
     */
    @Test
    public void spanClampsToColumnCount() {
        Result result = MasonryLayoutEngine.place(3, 0.0,
                new int[]{5, 1}, new double[]{50.0, 30.0});

        assertArrayEquals(new int[]{0, 0}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 50.0}, result.tops(), DELTA);
        assertEquals(80.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies a multi-column span picks the start window with the smallest
     * maximum height, leftmost on ties, and raises all spanned columns.
     */
    @Test
    public void spanChoosesShortestWindowLeftmost() {
        Result result = MasonryLayoutEngine.place(3, 10.0,
                new int[]{1, 2, 1}, new double[]{100.0, 50.0, 80.0});

        assertArrayEquals(new int[]{0, 1, 1}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 0.0, 60.0}, result.tops(), DELTA);
        assertEquals(140.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies a span below one is treated as a single column.
     */
    @Test
    public void nonPositiveSpanTreatedAsOne() {
        Result result = MasonryLayoutEngine.place(3, 0.0,
                new int[]{0, -1}, new double[]{10.0, 20.0});

        assertArrayEquals(new int[]{0, 1}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 0.0}, result.tops(), DELTA);
        assertEquals(20.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies a non-positive column count is treated as a single column rather
     * than crashing on a zero-length array.
     */
    @Test
    public void nonPositiveColumnsTreatedAsOne() {
        Result result = MasonryLayoutEngine.place(0, 5.0,
                new int[]{1, 1}, new double[]{10.0, 20.0});

        assertArrayEquals(new int[]{0, 0}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 15.0}, result.tops(), DELTA);
        assertEquals(35.0, result.contentHeight(), DELTA);
    }

    /**
     * Verifies the engine rejects malformed input rather than producing garbage.
     */
    @Test
    public void placeRejectsInvalidInput() {
        assertThrows(NullPointerException.class,
                () -> MasonryLayoutEngine.place(3, 0.0, null, new double[]{1.0}));
        assertThrows(NullPointerException.class,
                () -> MasonryLayoutEngine.place(3, 0.0, new int[]{1}, (double[]) null));
        assertThrows(IllegalArgumentException.class,
                () -> MasonryLayoutEngine.place(3, 0.0, new int[]{1, 1}, new double[]{1.0}));
        assertThrows(IllegalArgumentException.class,
                () -> MasonryLayoutEngine.place(3, Double.NaN, new int[]{1}, new double[]{1.0}));
        assertThrows(IllegalArgumentException.class,
                () -> MasonryLayoutEngine.place(3, 0.0, new int[]{1}, new double[]{Double.NaN}));
        assertThrows(IllegalArgumentException.class,
                () -> MasonryLayoutEngine.place(3, 0.0, new int[]{1}, new double[]{-5.0}));
    }

    @Test
    public void placeAcceptsNegativeVgapForOverlap() {
        // A finite negative vgap overlaps items vertically (like HBox/VBox negative
        // spacing): item B sits at 100 + (-20) = 80, content height = 80 + 50 = 130.
        Result result = MasonryLayoutEngine.place(1, -20.0,
                new int[]{1, 1}, new double[]{100.0, 50.0});

        assertArrayEquals(new double[]{0.0, 80.0}, result.tops(), DELTA);
        assertEquals(130.0, result.contentHeight(), DELTA);
    }

    @Test
    public void negativeVgapDoesNotInflateContentHeight() {
        // A single item has no inter-item gap; content height is the item's own
        // height (10), not a phantom |vgap| of 20.
        Result single = MasonryLayoutEngine.place(1, -20.0, new int[]{1}, new double[]{10.0});
        assertEquals(10.0, single.contentHeight(), DELTA, "single item has no phantom gap");

        // Overlap larger than the item height does not inflate the reported height.
        Result pair = MasonryLayoutEngine.place(1, -20.0, new int[]{1, 1}, new double[]{10.0, 10.0});
        assertEquals(10.0, pair.contentHeight(), DELTA, "deep overlap does not inflate height");
    }

    @Test
    public void deepNegativeVgapFloorsTopsAtZero() {
        // A column bottom driven below zero by a deep overlap is floored: the next
        // item starts at 0 rather than rising above the column start. This is a
        // deliberate divergence from VBox negative spacing (which would yield -10).
        Result result = MasonryLayoutEngine.place(1, -20.0,
                new int[]{1, 1, 1}, new double[]{10.0, 10.0, 10.0});

        assertArrayEquals(new double[]{0.0, 0.0, 0.0}, result.tops(), DELTA,
                "deep overlap floors every top at zero");
        assertEquals(10.0, result.contentHeight(), DELTA);
    }

    @Test
    public void spanRespectsNegativeVgapAcrossColumns() {
        // A spanning item lands below the TALLEST spanned column; the negative gap
        // was already folded into that column's bottom by the preceding item.
        Result result = MasonryLayoutEngine.place(2, -10.0,
                new int[]{1, 1, 2}, new double[]{100.0, 40.0, 50.0});

        assertArrayEquals(new int[]{0, 1, 0}, result.startColumns());
        assertArrayEquals(new double[]{0.0, 0.0, 90.0}, result.tops(), DELTA,
                "the span starts at the overlapped bottom of the taller column");
        assertEquals(140.0, result.contentHeight(), DELTA);
    }

    @Test
    public void spanTieBreakPrefersTheLeftmostStart() {
        // Both span-2 starts see the same top (10): the leftmost start must win,
        // keeping placement deterministic even though column 2 alone is empty.
        Result result = MasonryLayoutEngine.place(3, 0.0,
                new int[]{2, 2}, new double[]{10.0, 10.0});

        assertArrayEquals(new int[]{0, 0}, result.startColumns(),
                "equal-top span candidates resolve to the leftmost start");
        assertArrayEquals(new double[]{0.0, 10.0}, result.tops(), DELTA);
    }

    @Test
    public void randomizedPlacementsHoldTheCoreInvariants() {
        // Fixed-seed randomized sweep: every placement must keep tops non-negative,
        // starts in range with the span fitting, and the content height covering
        // every item bottom. Catches drift in the shortest-column bookkeeping that
        // hand-picked cases might miss.
        Random random = new Random(42);
        for (int round = 0; round < 200; round++) {
            int columns = 1 + random.nextInt(6);
            int count = 1 + random.nextInt(30);
            int[] spans = new int[count];
            double[] heights = new double[count];
            for (int i = 0; i < count; i++) {
                spans[i] = 1 + random.nextInt(3);
                heights[i] = 1.0 + random.nextInt(300);
            }
            double vgap = random.nextInt(3) == 0 ? -random.nextInt(40) : random.nextInt(40);

            Result result = MasonryLayoutEngine.place(columns, vgap, spans, heights);

            double maxBottom = 0.0;
            for (int i = 0; i < count; i++) {
                int span = Math.min(spans[i], columns);
                int start = result.startColumns()[i];
                double top = result.tops()[i];
                assertTrue(top >= -DELTA, "tops never go negative");
                assertTrue(start >= 0 && start + span <= columns,
                        "the span fits inside the column range");
                maxBottom = Math.max(maxBottom, top + heights[i]);
            }
            assertEquals(maxBottom, result.contentHeight(), DELTA,
                    "content height covers exactly the deepest item bottom");
        }
    }

    // ==================== Height callback ====================

    /**
     * Verifies the height-callback overload asks each item at its chosen columns, after
     * they are chosen, and places exactly as the array overload fed the same heights.
     */
    @Test
    public void heightCallbackSeesTheChosenColumnsAndMatchesTheArrayOverload() {
        Random random = new Random(7);
        int count = 200;
        int[] spans = new int[count];
        double[] heights = new double[count];
        for (int i = 0; i < count; i++) {
            spans[i] = 1 + random.nextInt(4);
            heights[i] = random.nextInt(120);
        }
        assertHeightCallback(4, 6.0, spans, heights);
        assertHeightCallback(0, -2.0, new int[]{0, 3}, new double[]{1.0, 5.0});
        assertHeightCallback(3, 0.0, new int[0], new double[0]);
    }

    private static void assertHeightCallback(int columns, double vgap, int[] spans, double[] heights) {
        int count = spans.length;
        List<Integer> order = new ArrayList<>();
        int[] askedStart = new int[count];
        int[] askedSpan = new int[count];
        Result byCallback = MasonryLayoutEngine.place(columns, vgap, spans, (index, start, span) -> {
            order.add(index);
            askedStart[index] = start;
            askedSpan[index] = span;
            return heights[index];
        });
        Result byArray = MasonryLayoutEngine.place(columns, vgap, spans, heights);

        assertEquals(IntStream.range(0, count).boxed().toList(), order);
        assertArrayEquals(byArray.startColumns(), byCallback.startColumns());
        assertArrayEquals(byArray.tops(), byCallback.tops(), DELTA);
        assertEquals(byArray.contentHeight(), byCallback.contentHeight(), DELTA);
        assertArrayEquals(byArray.startColumns(), askedStart);
        for (int i = 0; i < count; i++) {
            assertEquals(Math.max(1, Math.min(spans[i], columns)), askedSpan[i]);
        }
    }

    @Test
    public void heightCallbackRejectsInvalidInput() {
        assertThrows(NullPointerException.class,
                () -> MasonryLayoutEngine.place(1, 0.0, new int[]{1}, (BlockHeight) null));
        assertThrows(NullPointerException.class,
                () -> MasonryLayoutEngine.place(1, 0.0, null, (index, start, span) -> 1.0));
        assertThrows(IllegalArgumentException.class, () -> MasonryLayoutEngine.place(
                1, Double.POSITIVE_INFINITY, new int[]{1}, (index, start, span) -> 1.0));
        assertThrows(IllegalArgumentException.class, () -> MasonryLayoutEngine.place(
                1, 0.0, new int[]{1}, (index, start, span) -> Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> MasonryLayoutEngine.place(
                1, 0.0, new int[]{1}, (index, start, span) -> -1.0));
    }
}
