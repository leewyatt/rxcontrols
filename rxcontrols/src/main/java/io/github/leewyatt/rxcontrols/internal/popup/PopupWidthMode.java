package io.github.leewyatt.rxcontrols.internal.popup;

/**
 * Strategy for sizing an anchored popup's width relative to its anchor.
 */
public enum PopupWidthMode {

    /**
     * Anchor width is a lower bound; the content may grow wider than the anchor
     * (equivalent to the native combo box {@code max(anchorWidth, contentPref)}).
     * The default.
     */
    PREFER_ANCHOR_WIDTH,

    /**
     * The popup is forced to exactly the anchor width.
     */
    MATCH_ANCHOR_WIDTH,

    /**
     * The popup uses its content's preferred width, ignoring the anchor width.
     */
    PREF_CONTENT
}
