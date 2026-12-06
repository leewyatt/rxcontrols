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
 * pixel snapping of the offsets, the header structure of nested and hidden columns, and
 * the binary search for the center column at a position.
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

    private static ColumnPlan.Structure structure(RXTableColumn<?, ?>... columns) {
        return ColumnPlan.Structure.of(List.of(columns));
    }

    private static RXTableColumn<Object, Object> column(double prefWidth) {
        RXTableColumn<Object, Object> column = new RXTableColumn<>();
        column.setPrefWidth(prefWidth);
        return column;
    }
}
