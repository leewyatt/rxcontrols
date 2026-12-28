package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXTileSection;
import io.github.leewyatt.rxcontrols.RXTileView;

/**
 * Lets the skin of a tile view, which lives in another package, write the
 * view's read-only layout state and take the scroll request the view records
 * for the next layout pass. Only the skin lays the tiles out and moves the
 * keyboard cursor.
 */
public final class TileViewAccess {

    /**
     * What the tile view class installs.
     */
    public interface Bridge {

        /**
         * Sets the column count resolved by the last layout.
         *
         * @param view  the tile view
         * @param count the column count
         */
        void setActualColumnCount(RXTileView<?> view, int count);

        /**
         * Sets the index of the item holding the keyboard cursor.
         *
         * @param view  the tile view
         * @param index the focused index, or {@code -1} for none
         */
        void setFocusedIndex(RXTileView<?> view, int index);

        /**
         * Sets the number of visual rows laid out by the last layout.
         *
         * @param view  the tile view
         * @param count the row count
         */
        void setRowCount(RXTileView<?> view, int count);

        /**
         * Sets the range realized in the viewport.
         *
         * @param view  the tile view
         * @param range the visible range, never {@code null}
         */
        void setVisibleRange(RXTileView<?> view, RXTileView.VisibleRange range);

        /**
         * Sets the section at the top of the viewport.
         *
         * @param view    the tile view
         * @param section the section, or {@code null} for none
         */
        void setVisibleSection(RXTileView<?> view, RXTileSection section);

        /**
         * Returns whether a scroll request waits for the next layout pass.
         *
         * @param view the tile view
         * @return {@code true} if a scroll request is pending
         */
        boolean hasPendingScroll(RXTileView<?> view);

        /**
         * Returns the item index of the pending scroll request.
         *
         * @param view the tile view
         * @return the item index, or {@code -1}
         */
        int pendingScrollIndexOf(RXTileView<?> view);

        /**
         * Returns the section index of the pending scroll request.
         *
         * @param view the tile view
         * @return the section index, or {@code -1}
         */
        int pendingScrollSectionIndexOf(RXTileView<?> view);

        /**
         * Returns the pixel delta of the pending scroll request.
         *
         * @param view the tile view
         * @return the pixel delta
         */
        double pendingScrollDeltaOf(RXTileView<?> view);

        /**
         * Returns the alignment of the pending scroll request.
         *
         * @param view the tile view
         * @return the alignment, never {@code null}
         */
        RXScrollAlignment pendingScrollAlignmentOf(RXTileView<?> view);

        /**
         * Clears the pending scroll request.
         *
         * @param view the tile view
         */
        void clearPendingScroll(RXTileView<?> view);
    }

    private static Bridge bridge;

    private TileViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the tile view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets the column count resolved by the last layout.
     *
     * @param view  the tile view
     * @param count the column count
     */
    public static void setActualColumnCount(RXTileView<?> view, int count) {
        bridge.setActualColumnCount(view, count);
    }

    /**
     * Sets the index of the item holding the keyboard cursor.
     *
     * @param view  the tile view
     * @param index the focused index, or {@code -1} for none
     */
    public static void setFocusedIndex(RXTileView<?> view, int index) {
        bridge.setFocusedIndex(view, index);
    }

    /**
     * Sets the number of visual rows laid out by the last layout.
     *
     * @param view  the tile view
     * @param count the row count
     */
    public static void setRowCount(RXTileView<?> view, int count) {
        bridge.setRowCount(view, count);
    }

    /**
     * Sets the range realized in the viewport.
     *
     * @param view  the tile view
     * @param range the visible range, never {@code null}
     */
    public static void setVisibleRange(RXTileView<?> view, RXTileView.VisibleRange range) {
        bridge.setVisibleRange(view, range);
    }

    /**
     * Sets the section at the top of the viewport.
     *
     * @param view    the tile view
     * @param section the section, or {@code null} for none
     */
    public static void setVisibleSection(RXTileView<?> view, RXTileSection section) {
        bridge.setVisibleSection(view, section);
    }

    /**
     * Returns whether a scroll request waits for the next layout pass.
     *
     * @param view the tile view
     * @return {@code true} if a scroll request is pending
     */
    public static boolean hasPendingScroll(RXTileView<?> view) {
        return bridge.hasPendingScroll(view);
    }

    /**
     * Returns the item index of the pending scroll request, or {@code -1} when
     * the request scrolls by a pixel delta.
     *
     * @param view the tile view
     * @return the item index, or {@code -1}
     */
    public static int pendingScrollIndexOf(RXTileView<?> view) {
        return bridge.pendingScrollIndexOf(view);
    }

    /**
     * Returns the section index of the pending scroll request, or {@code -1}
     * when it does not target a section. A section index takes priority over
     * the item index.
     *
     * @param view the tile view
     * @return the section index, or {@code -1}
     */
    public static int pendingScrollSectionIndexOf(RXTileView<?> view) {
        return bridge.pendingScrollSectionIndexOf(view);
    }

    /**
     * Returns the pixel delta the pending scroll request has accumulated; only
     * meaningful when the item index is {@code -1}.
     *
     * @param view the tile view
     * @return the pixel delta
     */
    public static double pendingScrollDeltaOf(RXTileView<?> view) {
        return bridge.pendingScrollDeltaOf(view);
    }

    /**
     * Returns where the pending scroll request places its target.
     *
     * @param view the tile view
     * @return the alignment, never {@code null}
     */
    public static RXScrollAlignment pendingScrollAlignmentOf(RXTileView<?> view) {
        return bridge.pendingScrollAlignmentOf(view);
    }

    /**
     * Clears the pending scroll request once it has been applied.
     *
     * @param view the tile view
     */
    public static void clearPendingScroll(RXTileView<?> view) {
        bridge.clearPendingScroll(view);
    }
}
