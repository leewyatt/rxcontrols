package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXCascaderView;
import javafx.beans.property.ReadOnlyIntegerProperty;

/**
 * Lets the skin of a cascader view, which lives in another package, read the
 * two counters the view keeps for it: one tells the skin to rebuild its
 * columns, the other to scroll them to the selection.
 */
public final class CascaderViewAccess {

    /**
     * What the cascader view class installs.
     */
    public interface Bridge {

        /**
         * Returns the counter that grows whenever the columns should change.
         *
         * @param view the cascader view
         * @return the columns revision
         */
        ReadOnlyIntegerProperty columnsRevisionOf(RXCascaderView<?> view);

        /**
         * Returns the counter that grows with each reveal of the selection.
         *
         * @param view the cascader view
         * @return the reveal revision
         */
        int scrollToSelectionRevisionOf(RXCascaderView<?> view);
    }

    private static Bridge bridge;

    private CascaderViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the cascader view class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the counter that grows whenever the rendered columns should
     * change: navigation, a finished load, or a new root or loader.
     *
     * @param view the cascader view
     * @return the columns revision
     */
    public static ReadOnlyIntegerProperty columnsRevisionOf(RXCascaderView<?> view) {
        return bridge.columnsRevisionOf(view);
    }

    /**
     * Returns the counter that grows with each reveal of the selected path;
     * the skin scrolls its columns to the selection when it advances.
     *
     * @param view the cascader view
     * @return the reveal revision
     */
    public static int scrollToSelectionRevisionOf(RXCascaderView<?> view) {
        return bridge.scrollToSelectionRevisionOf(view);
    }
}
