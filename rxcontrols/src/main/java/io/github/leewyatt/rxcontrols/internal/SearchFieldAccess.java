package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXSearchField;

/**
 * Lets the skin of a search field, which lives in another package, write the
 * field's read-only state: whether the suggestion popup is showing, whether a
 * suggestion request is in flight, and why the current request failed. Only the
 * skin knows these.
 */
public final class SearchFieldAccess {

    /**
     * What the field class installs.
     */
    public interface Bridge {

        /**
         * Sets whether the suggestion popup is showing.
         *
         * @param field   the field
         * @param showing whether the popup is showing
         */
        void setPopupShowing(RXSearchField<?> field, boolean showing);

        /**
         * Sets whether a suggestion request is in flight.
         *
         * @param field   the field
         * @param loading whether a request is in flight
         */
        void setLoading(RXSearchField<?> field, boolean loading);

        /**
         * Sets the failure of the current suggestion request.
         *
         * @param field the field
         * @param error the failure, or {@code null}
         */
        void setError(RXSearchField<?> field, Throwable error);
    }

    private static Bridge bridge;

    private SearchFieldAccess() {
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
     * Sets whether the suggestion popup is showing.
     *
     * @param field   the field
     * @param showing whether the popup is showing
     */
    public static void setPopupShowing(RXSearchField<?> field, boolean showing) {
        bridge.setPopupShowing(field, showing);
    }

    /**
     * Sets whether a suggestion request is in flight.
     *
     * @param field   the field
     * @param loading whether a request is in flight
     */
    public static void setLoading(RXSearchField<?> field, boolean loading) {
        bridge.setLoading(field, loading);
    }

    /**
     * Sets the failure of the current suggestion request.
     *
     * @param field the field
     * @param error the failure, or {@code null}
     */
    public static void setError(RXSearchField<?> field, Throwable error) {
        bridge.setError(field, error);
    }
}
