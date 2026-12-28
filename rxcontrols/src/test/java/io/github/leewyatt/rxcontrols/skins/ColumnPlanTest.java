package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the column plan of the table: width clamping, flex growth with max capping,
 * pixel snapping of the offsets, the header structure of nested and hidden columns,
 * frozen segments and the rule that scrolls them when they are too wide, and the binary
 * search for the center column at a position.
 */
public class ColumnPlanTest {

    private static final DoubleUnaryOperator NO_SNAP = x -> x;

    @Test
    public void prefWidthIsClampedBetweenMinAndMax() {
        RXTableColumn<Object, Object> narrow = column(5);
        narrow.setMinWidth(30);
        RXTableColumn<Object, Object> wide = column(900);
        wide.setMaxWidth(200);
        RXTableColumn<Object, Object> broken = column(Double.NaN);
        ColumnPlan plan = ColumnPlan.build(structure(narrow, wide, broken), 0, NO_SNAP);
        assertArrayEquals(new double[] {30, 200, 10}, plan.widths, 1e-9,
                "a NaN pref width falls back to the min width");
        assertEquals(240, plan.baseWidth, 1e-9);
    }

    @Test
    public void leftoverWidthIsSharedByFlexGrow() {
        RXTableColumn<Object, Object> a = column(100);
        RXTableColumn<Object, Object> b = column(100);
        RXTableColumn<Object, Object> fixed = column(100);
        a.setFlexGrow(1);
        b.setFlexGrow(3);
        ColumnPlan plan = ColumnPlan.build(structure(a, b, fixed), 700, NO_SNAP);
        assertArrayEquals(new double[] {200, 400, 100}, plan.widths, 1e-9);
        assertEquals(300, plan.baseWidth, 1e-9, "the base width ignores growth");
        assertTrue(plan.flexible);
    }

    @Test
    public void aColumnAtItsMaxHandsTheRestToTheOthers() {
        RXTableColumn<Object, Object> capped = column(100);
        capped.setMaxWidth(150);
        capped.setFlexGrow(1);
        RXTableColumn<Object, Object> free = column(100);
        free.setFlexGrow(1);
        ColumnPlan plan = ColumnPlan.build(structure(capped, free), 500, NO_SNAP);
        assertArrayEquals(new double[] {150, 350}, plan.widths, 1e-9);
    }

    @Test
    public void nonPositiveOrNonFiniteFlexGrowDoesNotGrow() {
        RXTableColumn<Object, Object> negative = column(100);
        negative.setFlexGrow(-1);
        RXTableColumn<Object, Object> nan = column(100);
        nan.setFlexGrow(Double.NaN);
        ColumnPlan plan = ColumnPlan.build(structure(negative, nan), 600, NO_SNAP);
        assertArrayEquals(new double[] {100, 100}, plan.widths, 1e-9);
        assertFalse(plan.flexible);
    }

    @Test
    public void snappedWidthsAddUpToTheSnappedTotal() {
        ColumnPlan plan = ColumnPlan.build(structure(column(10.4), column(10.4), column(10.4)), 0,
                Math::round);
        assertArrayEquals(new double[] {0, 10, 21}, plan.offsets, 1e-9);
        assertArrayEquals(new double[] {10, 11, 10}, plan.widths, 1e-9);
        assertEquals(31, plan.centerWidth, 1e-9);
    }

    @Test
    public void frozenSegmentsAddUpToTheSnappedTotal() {
        DoubleUnaryOperator snap = x -> Math.round(x * 1.25) / 1.25;
        RXTableColumn<Object, Object> id = column(90);
        id.setFrozenSide(RXTableColumn.FrozenSide.START);
        RXTableColumn<Object, Object> name = column(120);
        name.setFlexGrow(1);
        RXTableColumn<Object, Object> action = column(50);
        action.setFrozenSide(RXTableColumn.FrozenSide.END);
        ColumnPlan plan = ColumnPlan.build(structure(id, name, column(100), action), 598.4, snap);
        assertEquals(598.4, plan.startWidth + plan.centerWidth + plan.endWidth, 1e-9);
        assertEquals(0.0, plan.offsets[3], 1e-9, "a segment's offsets start at 0");
        assertEquals(plan.endWidth, plan.widths[3], 1e-9);
        assertEquals(plan.centerWidth, plan.offsets[2] + plan.widths[2], 1e-9);
        assertEquals(snap.applyAsDouble(360), plan.baseWidth, 1e-9);
    }

    @Test
    public void planFitsAnotherWidthOnlyWhenNothingWouldGrowDifferently() {
        RXTableColumn<Object, Object> grow = column(100);
        grow.setFlexGrow(1);
        ColumnPlan.Structure structure = structure(grow, column(100));
        ColumnPlan overflowing = ColumnPlan.build(structure, 150, NO_SNAP);
        assertTrue(overflowing.fits(120), "no leftover width either way");
        assertFalse(overflowing.fits(260), "the grow column would take the leftover");
        ColumnPlan fixed = ColumnPlan.build(structure(column(100)), 150, NO_SNAP);
        assertTrue(fixed.fits(900), "a plan without growth fits every width");
    }

    @Test
    public void nestedColumnsSpanTheHeaderRows() {
        RXTableColumn<Object, Object> name = column(80);
        RXTableColumn<Object, Object> street = column(80);
        RXTableColumn<Object, Object> city = column(80);
        RXTableColumn<Object, Object> address = new RXTableColumn<>("Address");
        address.getColumns().addAll(street, city);
        ColumnPlan.Structure structure = ColumnPlan.Structure.of(List.of(name, address));
        assertEquals(2, structure.depth);
        assertEquals(List.of(name, street, city), structure.leaves);
        ColumnPlan.HeaderSpan nameSpan = structure.spanOf(name);
        assertEquals(0, nameSpan.level());
        assertEquals(2, nameSpan.rowSpan(), "a shallow leaf reaches down to the bottom row");
        ColumnPlan.HeaderSpan group = structure.spanOf(address);
        assertTrue(group.group());
        assertEquals(1, group.firstLeaf());
        assertEquals(2, group.lastLeaf());
        assertEquals(1, structure.spanOf(city).level());
        ColumnPlan plan = ColumnPlan.build(structure, 0, NO_SNAP);
        assertEquals(160, plan.spanWidth(group), 1e-9);
    }

    @Test
    public void hiddenColumnsAndGroupsWithoutShownLeavesAreLeftOut() {
        RXTableColumn<Object, Object> shown = column(80);
        RXTableColumn<Object, Object> hiddenLeaf = column(80);
        hiddenLeaf.setVisible(false);
        RXTableColumn<Object, Object> emptyGroup = new RXTableColumn<>("Empty");
        RXTableColumn<Object, Object> onlyChild = column(80);
        onlyChild.setVisible(false);
        emptyGroup.getColumns().add(onlyChild);
        ColumnPlan.Structure structure = ColumnPlan.Structure.of(List.of(shown, hiddenLeaf, emptyGroup));
        assertEquals(List.of(shown), structure.leaves);
        assertEquals(1, structure.depth, "the hidden branch adds no header row");
        assertNull(structure.spanOf(emptyGroup));
    }

    @Test
    public void centerLeafAtFindsTheColumnUnderAPosition() {
        ColumnPlan plan = ColumnPlan.build(structure(column(50), column(30), column(20)), 0, NO_SNAP);
        assertEquals(0, plan.centerLeafAt(0));
        assertEquals(0, plan.centerLeafAt(49.5));
        assertEquals(1, plan.centerLeafAt(50), "a right edge belongs to the next column");
        assertEquals(2, plan.centerLeafAt(99));
        assertEquals(2, plan.centerLeafAt(500), "past the end is the last column");
        ColumnPlan empty = ColumnPlan.build(ColumnPlan.Structure.EMPTY, 0, NO_SNAP);
        assertEquals(-1, empty.centerLeafAt(0));
    }

    @Test
    public void frozenRootsMoveToTheirEdgeAsWholeGroups() {
        RXTableColumn<Object, Object> a = column(10);
        RXTableColumn<Object, Object> end = column(20);
        end.setFrozenSide(RXTableColumn.FrozenSide.END);
        RXTableColumn<Object, Object> group = new RXTableColumn<>();
        RXTableColumn<Object, Object> first = column(30);
        RXTableColumn<Object, Object> second = column(40);
        // A nested column's own side is ignored: the group decides.
        second.setFrozenSide(RXTableColumn.FrozenSide.END);
        group.getColumns().addAll(first, second);
        group.setFrozenSide(RXTableColumn.FrozenSide.START);
        RXTableColumn<Object, Object> unset = column(50);
        unset.setFrozenSide(null);
        ColumnPlan.Structure structure = structure(a, end, group, unset);
        assertEquals(List.of(first, second, a, unset, end), structure.leaves);
        assertEquals(2, structure.frozenStartCount);
        assertEquals(1, structure.frozenEndCount);
        ColumnPlan plan = ColumnPlan.build(structure, 1000, NO_SNAP);
        assertEquals(2, plan.startCount);
        assertEquals(2, plan.centerCount);
        assertEquals(1, plan.endCount);
        assertArrayEquals(new double[] {0, 30, 0, 10, 0}, plan.offsets, 1e-9, "offsets count per segment");
        assertEquals(70, plan.startWidth, 1e-9);
        assertEquals(60, plan.centerWidth, 1e-9);
        assertEquals(20, plan.endWidth, 1e-9);
        assertEquals(70, plan.spanWidth(structure.spanOf(group)), 1e-9);
    }

    @Test
    public void tooWideFrozenSegmentsScrollEndFirstThenStart() {
        RXTableColumn<Object, Object> start = column(100);
        start.setFrozenSide(RXTableColumn.FrozenSide.START);
        RXTableColumn<Object, Object> center = column(100);
        RXTableColumn<Object, Object> end = column(60);
        end.setFrozenSide(RXTableColumn.FrozenSide.END);
        ColumnPlan.Structure structure = structure(start, center, end);

        ColumnPlan roomy = ColumnPlan.build(structure, 161, NO_SNAP);
        assertEquals(1, roomy.startCount);
        assertEquals(1, roomy.endCount);

        ColumnPlan noEnd = ColumnPlan.build(structure, 160, NO_SNAP);
        assertEquals(1, noEnd.startCount);
        assertEquals(0, noEnd.endCount, "the end segment goes first");
        assertEquals(2, noEnd.centerCount);
        assertArrayEquals(new double[] {0, 0, 100}, noEnd.offsets, 1e-9,
                "the end leaf follows the center leaves");
        assertEquals(160, noEnd.centerWidth, 1e-9);

        ColumnPlan noFrozen = ColumnPlan.build(structure, 100, NO_SNAP);
        assertEquals(0, noFrozen.startCount, "then the start segment");
        assertEquals(3, noFrozen.centerCount);
        assertArrayEquals(new double[] {0, 100, 200}, noFrozen.offsets, 1e-9);
        assertEquals(260, noFrozen.baseWidth, 1e-9, "the base width does not depend on the rule");

        assertFalse(roomy.fits(160), "a plan does not serve a width where the rule differs");
        assertFalse(noEnd.fits(100));
        assertTrue(noEnd.fits(120));
        assertTrue(noFrozen.fits(50));
    }

    @Test
    public void growthDoesNotChangeWhereTheRuleApplies() {
        RXTableColumn<Object, Object> start = column(100);
        start.setFrozenSide(RXTableColumn.FrozenSide.START);
        start.setFlexGrow(1);
        RXTableColumn<Object, Object> center = column(50);
        ColumnPlan.Structure structure = structure(start, center);
        ColumnPlan grown = ColumnPlan.build(structure, 400, NO_SNAP);
        assertEquals(350, grown.startWidth, 1e-9);
        assertEquals(1, grown.startCount);
        // The rule compares the frozen width before growth with the available width.
        assertEquals(1, ColumnPlan.build(structure, 101, NO_SNAP).startCount);
        assertFalse(grown.fits(101), "the widths grow differently");
        assertEquals(0, ColumnPlan.build(structure, 100, NO_SNAP).startCount);
    }

    private static ColumnPlan.Structure structure(RXTableColumn<?, ?>... columns) {
        return ColumnPlan.Structure.of(List.of(columns));
    }

    private static RXTableColumn<Object, Object> column(double prefWidth) {
        RXTableColumn<Object, Object> column = new RXTableColumn<>();
        column.setPrefWidth(prefWidth);
        return column;
    }
}
