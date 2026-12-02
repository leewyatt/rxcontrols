package io.github.leewyatt.rxcontrols;

/**
 * Where a target should land in the viewport when scrolling to an item or
 * section programmatically — the {@code scrollTo*} methods of the virtualized
 * views ({@link RXListView}, {@link RXTileView}, {@link RXMasonryView}).
 */
public enum RXScrollAlignment {

    /** Bring the target range to the top of the viewport. */
    START,

    /** Center the target range in the viewport. */
    CENTER,

    /** Bring the target range to the bottom of the viewport. */
    END,

    /**
     * Scroll the minimum distance needed to make the target range visible; if
     * it is already visible, do nothing.
     */
    NEAREST
}
