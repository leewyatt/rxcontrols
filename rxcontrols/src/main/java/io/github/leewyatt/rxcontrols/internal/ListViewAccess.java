package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXListSection;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;

/**
 * Lets the skin of a list view, which lives in another package, write the
 * view's read-only layout state and take the scroll request the view records
 * for the next layout pass. Only the skin lays the rows out and moves the
 * keyboard cursor.
 */
public final class ListViewAccess {

    /**
     * What the list view class installs.
     */
    public interface Bridge {

        /**
         * Sets the index of the item holding the keyboard cursor.
         *
         * @param view  the list view
         * @param index the focused index, or {@code -1} for none
         */
        void setFocusedIndex(RXListView<?> view, int index);

        /**
         * Sets the number of visual rows laid out by the last layout.
         *
         * @param view  the list view
         * @param count the row count
         */
        void setRowCount(RXListView<?> view, int count);

        /**
         * Sets the range realized in the viewport.
         *
         * @param view  the list view
         * @param range the visible range, never {@code null}
         */
        void setVisibleRange(RXListView<?> view, RXListView.VisibleRange range);

        /**
         * Sets the section at the top of the viewport.
         *
         * @param view    the list view
         * @param section the section, or {@code null} for none
         */
        void setVisibleSection(RXListView<?> view, RXListSection section);

        /**
         * Returns whether a scroll request waits for the next layout pass.
         *
         * @param view the list view
         * @return {@code true} if a scroll request is pending
         */
        boolean hasPendingScroll(RXListView<?> view);

        /**
         * Returns the item index of the pending scroll request.
         *
         * @param view the list view
         * @return the item index, or {@code -1}
         */
        int pendingScrollIndexOf(RXListView<?> view);

        /**
         * Returns the section index of the pending scroll request.
         *
         * @param view the list view
         * @return the section index, or {@code -1}
         */
        int pendingScrollSectionIndexOf(RXListView<?> view);

        /**
         * Returns the pixel delta of the pending scroll request.
         *
         * @param view the list view
         * @return the pixel delta
         */
        double pendingScrollDeltaOf(RXListView<?> view);

        /**
         * Returns the alignment of the pending scroll request.
         *
         * @param view the list view
         * @return the alignment, never {@code null}
         */
        RXScrollAlignment pendingScrollAlignmentOf(RXListView<?> view);

        /**
         * Clears the pending scroll request.
         *
         * @param view the list view
         */
        void clearPendingScroll(RXListView<?> view);
    }

    private static Bridge bridge;

    private ListViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the list view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets the index of the item holding the keyboard cursor.
     *
     * @param view  the list view
     * @param index the focused index, or {@code -1} for none
     */
    public static void setFocusedIndex(RXListView<?> view, int index) {
        bridge.setFocusedIndex(view, index);
    }

    /**
     * Sets the number of visual rows laid out by the last layout.
     *
     * @param view  the list view
     * @param count the row count
     */
    public static void setRowCount(RXListView<?> view, int count) {
        bridge.setRowCount(view, count);
    }

    /**
     * Sets the range realized in the viewport.
     *
     * @param view  the list view
     * @param range the visible range, never {@code null}
     */
    public static void setVisibleRange(RXListView<?> view, RXListView.VisibleRange range) {
        bridge.setVisibleRange(view, range);
    }

    /**
     * Sets the section at the top of the viewport.
     *
     * @param view    the list view
     * @param section the section, or {@code null} for none
     */
    public static void setVisibleSection(RXListView<?> view, RXListSection section) {
        bridge.setVisibleSection(view, section);
    }

    /**
     * Returns whether a scroll request waits for the next layout pass.
     *
     * @param view the list view
     * @return {@code true} if a scroll request is pending
     */
    public static boolean hasPendingScroll(RXListView<?> view) {
        return bridge.hasPendingScroll(view);
    }

    /**
     * Returns the item index of the pending scroll request, or {@code -1} when
     * the request scrolls by a pixel delta.
     *
     * @param view the list view
     * @return the item index, or {@code -1}
     */
    public static int pendingScrollIndexOf(RXListView<?> view) {
        return bridge.pendingScrollIndexOf(view);
    }

    /**
     * Returns the section index of the pending scroll request, or {@code -1}
     * when it does not target a section. A section index takes priority over
     * the item index.
     *
     * @param view the list view
     * @return the section index, or {@code -1}
     */
    public static int pendingScrollSectionIndexOf(RXListView<?> view) {
        return bridge.pendingScrollSectionIndexOf(view);
    }

    /**
     * Returns the pixel delta the pending scroll request has accumulated; only
     * meaningful when the item index is {@code -1}.
     *
     * @param view the list view
     * @return the pixel delta
     */
    public static double pendingScrollDeltaOf(RXListView<?> view) {
        return bridge.pendingScrollDeltaOf(view);
    }

    /**
     * Returns where the pending scroll request places its target.
     *
     * @param view the list view
     * @return the alignment, never {@code null}
     */
    public static RXScrollAlignment pendingScrollAlignmentOf(RXListView<?> view) {
        return bridge.pendingScrollAlignmentOf(view);
    }

    /**
     * Clears the pending scroll request once it has been applied.
     *
     * @param view the list view
     */
    public static void clearPendingScroll(RXListView<?> view) {
        bridge.clearPendingScroll(view);
    }
}
