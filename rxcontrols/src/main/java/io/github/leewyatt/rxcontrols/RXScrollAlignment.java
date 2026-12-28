package io.github.leewyatt.rxcontrols;

/**
 * Where an item, section or node should land in the viewport when using
 * {@link RXListView}, {@link RXTileView}, {@link RXMasonryView}, {@link RXSpatialView},
 * {@link RXHierarchyView} or {@link RXSmoothScroller}.
 */
public enum RXScrollAlignment {

    /** Align the target to the top or the horizontal leading edge. */
    START,

    /** Center the target range in the viewport. */
    CENTER,

    /** Align the target to the bottom or the horizontal trailing edge. */
    END,

    /**
     * Move the minimum distance needed to reveal the target. For a node larger
     * than the viewport, {@link RXSmoothScroller} moves only until the node
     * spans the viewport on that axis.
     */
    NEAREST
}
