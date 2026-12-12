package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXFilterField;

/**
 * Lets the skin of a filter field, which lives in another package, write the
 * field's read-only state: whether the history popup is showing. Only the skin
 * knows it.
 */
public final class FilterFieldAccess {

    /**
     * What the field class installs.
     */
    public interface Bridge {

        /**
         * Sets whether the history popup is showing.
         *
         * @param field   the field
         * @param showing whether the popup is showing
         */
        void setPopupShowing(RXFilterField field, boolean showing);
    }

    private static Bridge bridge;

    private FilterFieldAccess() {
    }

    /**
     * Installs the bridge. Called once, when the field class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets whether the history popup is showing.
     *
     * @param field   the field
     * @param showing whether the popup is showing
     */
    public static void setPopupShowing(RXFilterField field, boolean showing) {
        bridge.setPopupShowing(field, showing);
    }
}
