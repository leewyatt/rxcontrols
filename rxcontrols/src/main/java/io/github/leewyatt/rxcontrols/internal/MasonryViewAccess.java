package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXMasonryView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;

/**
 * Lets the skin of a masonry view, which lives in another package, write the
 * view's read-only layout state and take the scroll request the view records
 * for the next layout pass. Only the skin lays the items out and moves the
 * keyboard cursor.
 */
public final class MasonryViewAccess {

    /**
     * What the masonry view class installs.
     */
    public interface Bridge {

        /**
         * Sets the breakpoint resolved from the content width.
         *
         * @param view       the masonry view
         * @param breakpoint the breakpoint, or {@code null} for none
         */
        void setActiveBreakpoint(RXMasonryView<?> view, RXBreakpoint breakpoint);

        /**
         * Sets the column count resolved by the last layout.
         *
         * @param view  the masonry view
         * @param count the column count
         */
        void setActualColumnCount(RXMasonryView<?> view, int count);

        /**
         * Sets the index of the item holding the keyboard cursor.
         *
         * @param view  the masonry view
         * @param index the focused index, or {@code -1} for none
         */
        void setFocusedIndex(RXMasonryView<?> view, int index);

        /**
         * Sets the index bounds realized in the viewport.
         *
         * @param view   the masonry view
         * @param bounds the bounds, never {@code null}
         */
        void setVisibleBounds(RXMasonryView<?> view, RXMasonryView.VisibleBounds bounds);

        /**
         * Sets the lowest item index realized in the viewport.
         *
         * @param view  the masonry view
         * @param index the first visible index, or {@code -1} for none
         */
        void setFirstVisibleIndex(RXMasonryView<?> view, int index);

        /**
         * Sets the highest item index realized in the viewport.
         *
         * @param view  the masonry view
         * @param index the last visible index, or {@code -1} for none
         */
        void setLastVisibleIndex(RXMasonryView<?> view, int index);

        /**
         * Returns whether a scroll request waits for the next layout pass.
         *
         * @param view the masonry view
         * @return {@code true} if a scroll request is pending
         */
        boolean hasPendingScroll(RXMasonryView<?> view);

        /**
         * Returns the item index of the pending scroll request.
         *
         * @param view the masonry view
         * @return the item index, or {@code -1}
         */
        int pendingScrollIndexOf(RXMasonryView<?> view);

        /**
         * Returns the pixel delta of the pending scroll request.
         *
         * @param view the masonry view
         * @return the pixel delta
         */
        double pendingScrollDeltaOf(RXMasonryView<?> view);

        /**
         * Returns the alignment of the pending scroll request.
         *
         * @param view the masonry view
         * @return the alignment, never {@code null}
         */
        RXScrollAlignment pendingScrollAlignmentOf(RXMasonryView<?> view);

        /**
         * Clears the pending scroll request.
         *
         * @param view the masonry view
         */
        void clearPendingScroll(RXMasonryView<?> view);
    }

    private static Bridge bridge;

    private MasonryViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the masonry view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets the breakpoint resolved from the content width.
     *
     * @param view       the masonry view
     * @param breakpoint the breakpoint, or {@code null} for none
     */
    public static void setActiveBreakpoint(RXMasonryView<?> view, RXBreakpoint breakpoint) {
        bridge.setActiveBreakpoint(view, breakpoint);
    }

    /**
     * Sets the column count resolved by the last layout.
     *
     * @param view  the masonry view
     * @param count the column count
     */
    public static void setActualColumnCount(RXMasonryView<?> view, int count) {
        bridge.setActualColumnCount(view, count);
    }

    /**
     * Sets the index of the item holding the keyboard cursor.
     *
     * @param view  the masonry view
     * @param index the focused index, or {@code -1} for none
     */
    public static void setFocusedIndex(RXMasonryView<?> view, int index) {
        bridge.setFocusedIndex(view, index);
    }

    /**
     * Sets the index bounds realized in the viewport.
     *
     * @param view   the masonry view
     * @param bounds the bounds, never {@code null}
     */
    public static void setVisibleBounds(RXMasonryView<?> view, RXMasonryView.VisibleBounds bounds) {
        bridge.setVisibleBounds(view, bounds);
    }

    /**
     * Sets the lowest item index realized in the viewport.
     *
     * @param view  the masonry view
     * @param index the first visible index, or {@code -1} for none
     */
    public static void setFirstVisibleIndex(RXMasonryView<?> view, int index) {
        bridge.setFirstVisibleIndex(view, index);
    }

    /**
     * Sets the highest item index realized in the viewport.
     *
     * @param view  the masonry view
     * @param index the last visible index, or {@code -1} for none
     */
    public static void setLastVisibleIndex(RXMasonryView<?> view, int index) {
        bridge.setLastVisibleIndex(view, index);
    }

    /**
     * Returns whether a scroll request waits for the next layout pass.
     *
     * @param view the masonry view
     * @return {@code true} if a scroll request is pending
     */
    public static boolean hasPendingScroll(RXMasonryView<?> view) {
        return bridge.hasPendingScroll(view);
    }

    /**
     * Returns the item index of the pending scroll request, or {@code -1} when
     * the request scrolls by a pixel delta.
     *
     * @param view the masonry view
     * @return the item index, or {@code -1}
     */
    public static int pendingScrollIndexOf(RXMasonryView<?> view) {
        return bridge.pendingScrollIndexOf(view);
    }

    /**
     * Returns the pixel delta the pending scroll request has accumulated; only
     * meaningful when the item index is {@code -1}.
     *
     * @param view the masonry view
     * @return the pixel delta
     */
    public static double pendingScrollDeltaOf(RXMasonryView<?> view) {
        return bridge.pendingScrollDeltaOf(view);
    }

    /**
     * Returns where the pending scroll request places its target.
     *
     * @param view the masonry view
     * @return the alignment, never {@code null}
     */
    public static RXScrollAlignment pendingScrollAlignmentOf(RXMasonryView<?> view) {
        return bridge.pendingScrollAlignmentOf(view);
    }

    /**
     * Clears the pending scroll request once it has been applied.
     *
     * @param view the masonry view
     */
    public static void clearPendingScroll(RXMasonryView<?> view) {
        bridge.clearPendingScroll(view);
    }
}
