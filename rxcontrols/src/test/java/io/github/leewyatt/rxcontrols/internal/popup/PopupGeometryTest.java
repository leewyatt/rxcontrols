package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXPlacement;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless unit tests for the pure {@link PopupGeometry} resolver. No JavaFX
 * toolkit / {@code Screen} is needed: every input is a plain double, so flip,
 * clamp, space-aware direction, width mode, RTL, offset, pixel snapping, and the
 * arrow's side and position are all exercised deterministically.
 */
public class PopupGeometryTest {

    // A 1000x800 screen at the origin, scale 1 unless a test overrides it.
    private static final double SCREEN_MIN_X = 0.0;
    private static final double SCREEN_MIN_Y = 0.0;
    private static final double SCREEN_MAX_X = 1000.0;
    private static final double SCREEN_MAX_Y = 800.0;
    private static final double EPS = 1e-6;
    // Corner radius 4 plus half of a 16-wide arrow base.
    private static final double ARROW_INSET = 12.0;

    private static PopupGeometry.Result resolve(double ax, double ay, double aw, double ah,
                                                  double natW, double natH,
                                                  RXPlacement placement, PopupWidthMode widthMode,
                                                  double offsetX, double offsetY, boolean rtl,
                                                  double scaleX, double scaleY) {
        return PopupGeometry.resolve(ax, ay, aw, ah, natW, natH,
                SCREEN_MIN_X, SCREEN_MIN_Y, SCREEN_MAX_X, SCREEN_MAX_Y,
                placement, widthMode, offsetX, offsetY, rtl, scaleX, scaleY);
    }

    @Test
    public void belowStartWhenRoomBelow() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(100, r.anchorX, EPS, "START aligns the popup left edge to the anchor");
        assertEquals(130, r.anchorY, EPS, "opens just below the anchor (anchorY + anchorH)");
        assertEquals(150, r.width, EPS, "PREF_CONTENT uses the content width");
        assertEquals(120, r.height, EPS, "full natural height when it fits");
        assertEquals(PopupGeometry.USE_COMPUTED_SIZE, r.maxHeight, EPS, "no cap when it fits");
        assertTrue(r.after, "reports the resolved side: below (after)");
    }

    @Test
    public void flipsAboveWhenNoRoomBelowButRoomAbove() {
        // Anchor near the bottom: 120-tall popup does not fit below, fits above.
        PopupGeometry.Result r = resolve(100, 760, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(640, r.anchorY, EPS, "flips above: anchorY - height");
        assertEquals(120, r.height, EPS, "keeps full height above");
        assertTrue(r.anchorY >= SCREEN_MIN_Y, "stays on screen");
        assertEquals(PopupGeometry.USE_COMPUTED_SIZE, r.maxHeight, EPS);
        assertFalse(r.after, "reports the flip: resolved above (not after)");
    }

    @Test
    public void spaceAwareChoosesLargerSideAndCapsWhenNeitherFits() {
        // Anchor mid-screen; a 900-tall popup fits neither side. Below has more room.
        PopupGeometry.Result r = resolve(100, 300, 200, 30, 150, 900,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        double availBelow = SCREEN_MAX_Y - (300 + 30); // 470
        assertEquals(330, r.anchorY, EPS, "opens below (the larger side)");
        assertEquals(availBelow, r.height, EPS, "height capped to available space");
        assertEquals(availBelow, r.maxHeight, EPS, "max-height cap reported to the caller");
        assertTrue(r.after, "space-aware pick is reported as the resolved side");
    }

    @Test
    public void clampsWithinRightEdge() {
        PopupGeometry.Result r = resolve(950, 100, 40, 30, 200, 100,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertTrue(r.anchorX + r.width <= SCREEN_MAX_X + EPS, "right edge stays on screen");
        assertEquals(SCREEN_MAX_X - 200, r.anchorX, EPS, "clamped to maxX - width");
    }

    @Test
    public void clampsWithinLeftEdge() {
        // A negative anchor X (off the left edge) clamps to the screen minimum.
        PopupGeometry.Result r = resolve(-50, 100, 40, 30, 120, 100,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(SCREEN_MIN_X, r.anchorX, EPS, "clamped to minX");
    }

    @Test
    public void preferAnchorWidthUsesAnchorAsLowerBound() {
        PopupGeometry.Result wide = resolve(100, 100, 300, 30, 150, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREFER_ANCHOR_WIDTH, 0, 0, false, 1, 1);
        assertEquals(300, wide.width, EPS, "anchor wider than content -> anchor width");

        PopupGeometry.Result tall = resolve(100, 100, 120, 30, 250, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREFER_ANCHOR_WIDTH, 0, 0, false, 1, 1);
        assertEquals(250, tall.width, EPS, "content wider than anchor -> content width");
    }

    @Test
    public void matchAnchorWidthForcesAnchorWidth() {
        PopupGeometry.Result r = resolve(100, 100, 120, 30, 250, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.MATCH_ANCHOR_WIDTH, 0, 0, false, 1, 1);
        assertEquals(120, r.width, EPS, "forced to anchor width even when content is wider");
    }

    @Test
    public void rtlFlipsStartToAnchorRightEdge() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, true, 1, 1);
        // START under RTL means align to the anchor's right edge: anchorRight - width.
        assertEquals(300 - 150, r.anchorX, EPS);
    }

    @Test
    public void centerAlignmentCentersOnAnchor() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 100, 80,
                RXPlacement.BOTTOM, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(100 + (200 - 100) / 2.0, r.anchorX, EPS, "centered horizontally on the anchor");
    }

    @Test
    public void endAlignmentPinsToAnchorRightEdge() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 120, 80,
                RXPlacement.BOTTOM_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(300 - 120, r.anchorX, EPS, "END aligns popup right edge to anchor right edge");
    }

    @Test
    public void topPlacementPrefersAbove() {
        PopupGeometry.Result r = resolve(100, 400, 200, 30, 150, 100,
                RXPlacement.TOP_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(300, r.anchorY, EPS, "TOP opens above: anchorY - height");
    }

    @Test
    public void offsetYAddsGapBelow() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 8, false, 1, 1);
        assertEquals(138, r.anchorY, EPS, "anchorBottom + offsetY gap");
    }

    @Test
    public void snapsAnchorToDevicePixelGrid() {
        // Fractional anchor X at 2x scale snaps to the half-logical-pixel grid;
        // anchorBottom (100 + 30) is already on the grid and stays put.
        PopupGeometry.Result r = resolve(100.3, 100.0, 200, 30, 150, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 2, 2);
        assertEquals(100.5, r.anchorX, EPS, "x snapped to nearest 0.5 at scale 2");
        assertEquals(130.0, r.anchorY, EPS, "y (anchorBottom) already on grid");
    }

    @Test
    public void overWideContentKeepsNaturalWidthAndPinsLeadingEdge() {
        // Wider than the whole screen: width is not capped, the leading
        // (screen-min-x) edge stays visible, the right side may overflow —
        // matching the JavaFX PopupWindow autofix degradation.
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 1400, 100,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(1400, r.width, EPS, "width keeps the natural content width");
        assertEquals(SCREEN_MIN_X, r.anchorX, EPS, "leading edge pinned to the screen minimum");
    }

    @Test
    public void overWideContentSideFamilyKeepsNaturalWidthAndPinsLeadingEdge() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 1400, 100,
                RXPlacement.RIGHT_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(1400, r.width, EPS, "width keeps the natural content width");
        assertEquals(SCREEN_MIN_X, r.anchorX, EPS, "leading edge pinned to the screen minimum");
    }

    @Test
    public void sideFamilyRightStartPositionsRightOfAnchor() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.RIGHT_START, PopupWidthMode.PREF_CONTENT, 6, 0, false, 1, 1);
        assertEquals(300 + 6, r.anchorX, EPS, "opens to the right of the anchor with the gap");
        assertEquals(100, r.anchorY, EPS, "START aligns the popup top to the anchor top");
    }

    // ==================== Entrance pivot ====================

    @Test
    public void pivotIsTheLeadingTopCornerBelowStart() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(0, r.pivotX, EPS, "START puts the growth origin on the leading edge");
        assertEquals(0, r.pivotY, EPS, "opening below grows from the top edge");
    }

    @Test
    public void pivotIsTheTrailingTopCornerBelowEnd() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 120,
                RXPlacement.BOTTOM_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(r.width, r.pivotX, EPS, "END grows from the trailing edge, not the leading one");
        assertEquals(0, r.pivotY, EPS, "opening below still grows from the top edge");
    }

    @Test
    public void pivotIsTheAnchorCenterUnderCenterAlignment() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 120,
                RXPlacement.BOTTOM, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(75, r.pivotX, EPS, "center alignment grows from the popup center");
    }

    @Test
    public void pivotMirrorsUnderRtl() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, true, 1, 1);
        assertEquals(r.width, r.pivotX, EPS,
                "RTL resolves START to the physical right edge, and the pivot follows it");
    }

    @Test
    public void pivotFollowsTheFlipToTheBottomEdge() {
        // Anchor near the bottom: the popup flips above and must grow downward-up,
        // i.e. from its own bottom edge.
        PopupGeometry.Result r = resolve(100, 760, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertFalse(r.after, "precondition: flipped above");
        assertEquals(r.height, r.pivotY, EPS, "opening above grows from the bottom edge");
    }

    @Test
    public void pivotUsesTheCappedHeightNotTheNaturalOne() {
        // An over-tall menu opening above: the pivot must sit on the truncated
        // bottom edge, which the resolver knows a full layout pass before the node.
        PopupGeometry.Result r = resolve(100, 700, 200, 30, 150, 900,
                RXPlacement.TOP_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(700, r.height, EPS, "precondition: capped to the room above");
        assertEquals(700, r.pivotY, EPS, "pivot is the capped bottom edge, not the natural one");
    }

    @Test
    public void pivotIsOnTheNearVerticalEdgeForTheSideFamily() {
        PopupGeometry.Result right = resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.RIGHT_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(0, right.pivotX, EPS, "opening right grows from the left edge");
        assertEquals(0, right.pivotY, EPS, "START aligns the popup top to the anchor top");

        PopupGeometry.Result left = resolve(500, 100, 200, 30, 150, 80,
                RXPlacement.LEFT_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(left.width, left.pivotX, EPS, "opening left grows from the right edge");
        assertEquals(left.height, left.pivotY, EPS, "END aligns the popup bottom to the anchor bottom");
    }

    @Test
    public void pivotStaysAtTheTriggerWhenTheSideFamilyIsClamped() {
        // A popup wider than the screen is pinned to screen-min-x, so its leading
        // edge is nowhere near the anchor. A fixed 0 origin would grow it out of the
        // screen corner; the projection keeps it on the trigger.
        PopupGeometry.Result r = resolve(250, 100, 200, 30, 1200, 100,
                RXPlacement.RIGHT_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(SCREEN_MIN_X, r.anchorX, EPS, "precondition: clamped to the screen minimum");
        assertEquals(450, r.pivotX, EPS, "pivot projects the anchor right edge into the popup");
    }

    @Test
    public void pivotFollowsTheOffsetRatherThanPinningToTheCorner() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, -10, 0, false, 1, 1);
        assertEquals(90, r.anchorX, EPS, "precondition: the nudge moved the popup left of the anchor");
        assertEquals(10, r.pivotX, EPS, "the pivot tracks the anchor edge, not the popup corner");
    }

    @Test
    public void pivotCollapsesOntoAPointAnchor() {
        // Screen-point (context-menu) mode: a zero-size anchor makes all three
        // secondary reference points coincide with the point itself.
        PopupGeometry.Result start = resolve(400, 300, 0, 0, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(0, start.pivotX, EPS);
        assertEquals(0, start.pivotY, EPS);

        PopupGeometry.Result end = resolve(400, 300, 0, 0, 150, 120,
                RXPlacement.BOTTOM_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(end.width, end.pivotX, EPS, "END puts the point on the popup trailing edge");
        assertEquals(0, end.pivotY, EPS);
    }

    @Test
    public void pivotLandsInsideThePopupWhenTheSecondaryAxisIsClamped() {
        // Anchor hard against the right screen edge: START would put the popup at
        // x=950, so the shift pulls it back to 800 and its leading edge no longer
        // touches the anchor. The pivot must then sit strictly inside the popup.
        PopupGeometry.Result r = resolve(950, 100, 40, 30, 200, 100,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(SCREEN_MAX_X - 200, r.anchorX, EPS, "precondition: shifted left by the clamp");
        assertEquals(150, r.pivotX, EPS, "pivot projects the anchor left edge into the popup");
        assertTrue(r.pivotX > 0 && r.pivotX < r.width,
                "a clamped popup grows from an interior point, not from a corner");
    }

    // ==================== Arrow ====================

    @Test
    public void sideReportsWhereThePopupLandsForEachPlacementFamily() {
        assertEquals(Side.BOTTOM, resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1).side);
        assertEquals(Side.TOP, resolve(100, 400, 200, 30, 150, 80,
                RXPlacement.TOP, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1).side);
        assertEquals(Side.RIGHT, resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.RIGHT_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1).side);
        assertEquals(Side.LEFT, resolve(500, 100, 200, 30, 150, 80,
                RXPlacement.LEFT_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1).side);
    }

    @Test
    public void sideFollowsTheFlip() {
        PopupGeometry.Result above = resolve(100, 760, 200, 30, 150, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(Side.TOP, above.side, "no room below: the popup flips above the anchor");

        PopupGeometry.Result left = resolve(900, 100, 60, 30, 150, 80,
                RXPlacement.RIGHT, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(Side.LEFT, left.side, "no room on the right: the popup flips to the left");
    }

    @Test
    public void sideIsNotMirroredUnderRtl() {
        PopupGeometry.Result r = resolve(100, 100, 200, 30, 150, 80,
                RXPlacement.RIGHT_START, PopupWidthMode.PREF_CONTENT, 0, 0, true, 1, 1);
        assertEquals(Side.RIGHT, r.side, "RIGHT stays physical, like the side family's placement");
    }

    @Test
    public void arrowPointsAtTheMiddleOfTheOverlapForEachAlignment() {
        // An 80-wide anchor under a 200-wide popup: the whole anchor overlaps,
        // so the arrow points at the anchor's center wherever the popup is aligned.
        PopupGeometry.Result start = resolve(300, 100, 80, 30, 200, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(40, arrowX(start, 300, 80), EPS, "START: 40 from the popup's left edge");

        PopupGeometry.Result center = resolve(300, 100, 80, 30, 200, 80,
                RXPlacement.BOTTOM, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(100, arrowX(center, 300, 80), EPS, "CENTER: the middle of the popup");

        PopupGeometry.Result end = resolve(300, 100, 80, 30, 200, 80,
                RXPlacement.BOTTOM_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(160, arrowX(end, 300, 80), EPS, "END: 40 from the popup's right edge");
    }

    @Test
    public void arrowPointsAtTheMiddleOfAPartialOverlap() {
        // A 300-wide anchor over a 200-wide popup aligned at its start: the
        // overlap is the popup's whole width, so the arrow sits in its middle.
        PopupGeometry.Result r = resolve(100, 100, 300, 30, 200, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(100, arrowX(r, 100, 300), EPS);
    }

    @Test
    public void arrowStaysOnTheAnchorAfterTheFlip() {
        PopupGeometry.Result r = resolve(100, 760, 80, 30, 200, 120,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(Side.TOP, r.side, "precondition: flipped above");
        assertEquals(40, arrowX(r, 100, 80), EPS, "the flip changes the edge, not the position along it");
    }

    @Test
    public void arrowFollowsTheAnchorWhenTheShiftMovesThePopup() {
        // The anchor sits at the right screen edge: START would put the popup at
        // x=950, the shift pulls it back to 800, and the arrow keeps pointing at
        // the anchor's center (970), i.e. 170 into the popup.
        PopupGeometry.Result r = resolve(950, 100, 40, 30, 200, 100,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(800, r.anchorX, EPS, "precondition: shifted left by the clamp");
        assertEquals(170, arrowX(r, 950, 40), EPS);
    }

    @Test
    public void arrowClearsTheCornersNearTheEdgeEnds() {
        // An anchor overlapping only the popup's first 6 pixels would put the
        // arrow on the rounded corner; it stops at the inset instead.
        assertEquals(ARROW_INSET, PopupGeometry.arrowCenter(94, 12, 100, 200, ARROW_INSET), EPS);
        assertEquals(200 - ARROW_INSET, PopupGeometry.arrowCenter(294, 12, 100, 200, ARROW_INSET), EPS);
    }

    @Test
    public void arrowTakesTheNearestAllowedPositionWithoutAnOverlap() {
        assertEquals(ARROW_INSET, PopupGeometry.arrowCenter(0, 40, 100, 200, ARROW_INSET), EPS,
                "anchor wholly before the popup: the start end");
        assertEquals(200 - ARROW_INSET, PopupGeometry.arrowCenter(400, 40, 100, 200, ARROW_INSET), EPS,
                "anchor wholly after the popup: the far end");
    }

    @Test
    public void arrowSitsInTheMiddleOfAnEdgeTooShortForTheInsets() {
        assertEquals(10, PopupGeometry.arrowCenter(0, 300, 100, 20, ARROW_INSET), EPS);
    }

    @Test
    public void arrowFollowsTheAnchorAlongTheVerticalEdgeOfTheSideFamily() {
        // A 30-tall anchor next to a 200-tall END-aligned popup: the popup's
        // bottom lines up with the anchor's bottom, and the arrow points at the
        // anchor's middle, 15 above the popup's bottom.
        PopupGeometry.Result r = resolve(100, 300, 200, 30, 150, 200,
                RXPlacement.RIGHT_END, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(185, PopupGeometry.arrowCenter(300, 30, r.anchorY, r.height, ARROW_INSET), EPS);
    }

    @Test
    public void arrowFollowsTheMirroredAlignmentUnderRtl() {
        // RTL resolves START to the anchor's right edge; the arrow is in screen
        // terms, so it points at the anchor's center 40 from the popup's right edge.
        PopupGeometry.Result r = resolve(300, 100, 80, 30, 200, 80,
                RXPlacement.BOTTOM_START, PopupWidthMode.PREF_CONTENT, 0, 0, true, 1, 1);
        assertEquals(180, r.anchorX, EPS, "precondition: aligned to the anchor's right edge (380 - 200)");
        assertEquals(160, arrowX(r, 300, 80), EPS);
    }

    @Test
    public void arrowPointsAtAScreenPoint() {
        PopupGeometry.Result r = resolve(400, 300, 0, 0, 150, 120,
                RXPlacement.BOTTOM, PopupWidthMode.PREF_CONTENT, 0, 0, false, 1, 1);
        assertEquals(75, arrowX(r, 400, 0), EPS, "a zero-size anchor is a point the arrow aims at");
    }

    private static double arrowX(PopupGeometry.Result r, double anchorX, double anchorW) {
        return PopupGeometry.arrowCenter(anchorX, anchorW, r.anchorX, r.width, ARROW_INSET);
    }

    // ==================== Screen choice ====================

    // Two 1000x800 screens side by side; the right one is listed second.
    private static final List<Rectangle2D> SIDE_BY_SIDE = List.of(
            new Rectangle2D(0, 0, 1000, 800), new Rectangle2D(1000, 0, 1000, 800));

    @Test
    public void anchorAcrossTwoScreensUsesTheScreenItOverlapsMost() {
        // 30 px on the first screen, 70 px on the second, and the other way round.
        assertEquals(1, PopupGeometry.screenIndexFor(SIDE_BY_SIDE, 970, 100, 100, 30));
        assertEquals(0, PopupGeometry.screenIndexFor(SIDE_BY_SIDE, 930, 100, 100, 30));
        List<Rectangle2D> stacked = List.of(new Rectangle2D(0, 0, 1000, 800), new Rectangle2D(0, 800, 1000, 800));
        assertEquals(1, PopupGeometry.screenIndexFor(stacked, 100, 790, 200, 30));
    }

    @Test
    public void equalOverlapKeepsTheEarlierScreen() {
        assertEquals(0, PopupGeometry.screenIndexFor(SIDE_BY_SIDE, 950, 100, 100, 30));
    }

    @Test
    public void anchorWithoutOverlapUsesTheNearestScreen() {
        assertEquals(1, PopupGeometry.screenIndexFor(SIDE_BY_SIDE, 2100, 100, 100, 30));
        // A point anchor has no area: the screen that contains it is the nearest.
        assertEquals(1, PopupGeometry.screenIndexFor(SIDE_BY_SIDE, 1500, 400, 0, 0));
    }

    @Test
    public void noScreenGivesNoChoice() {
        assertEquals(-1, PopupGeometry.screenIndexFor(List.of(), 0, 0, 100, 30));
    }
}
