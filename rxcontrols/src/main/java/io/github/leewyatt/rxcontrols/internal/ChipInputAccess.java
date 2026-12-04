package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXChipInput;

/**
 * Lets the skin of a chip input, which lives in another package, write the
 * input's read-only popup-showing state. Only the skin knows whether its
 * suggestion popup is showing.
 */
public final class ChipInputAccess {

    /**
     * What the chip input class installs.
     */
    public interface Bridge {

        /**
         * Sets whether the suggestion popup is showing.
         *
         * @param input   the chip input
         * @param showing whether the popup is showing
         */
        void setPopupShowing(RXChipInput<?> input, boolean showing);
    }

    private static Bridge bridge;

    private ChipInputAccess() {
    }

    /**
     * Installs the bridge. Called once, when the chip input class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets whether the suggestion popup is showing.
     *
     * @param input   the chip input
     * @param showing whether the popup is showing
     */
    public static void setPopupShowing(RXChipInput<?> input, boolean showing) {
        bridge.setPopupShowing(input, showing);
    }
}
