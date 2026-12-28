package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXAutoCompleteField;

/**
 * Lets the skin of an auto-complete field, which lives in another package,
 * write the field's read-only popup-showing state. Only the skin knows
 * whether its suggestion dropdown is showing.
 */
public final class AutoCompleteFieldAccess {

    /**
     * What the field class installs.
     */
    public interface Bridge {

        /**
         * Sets whether the suggestion dropdown is showing.
         *
         * @param field   the field
         * @param showing whether the dropdown is showing
         */
        void setPopupShowing(RXAutoCompleteField field, boolean showing);
    }

    private static Bridge bridge;

    private AutoCompleteFieldAccess() {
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
     * Sets whether the suggestion dropdown is showing.
     *
     * @param field   the field
     * @param showing whether the dropdown is showing
     */
    public static void setPopupShowing(RXAutoCompleteField field, boolean showing) {
        bridge.setPopupShowing(field, showing);
    }
}
