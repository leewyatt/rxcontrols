package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.layout.RXFormItem;

import java.util.List;

/**
 * Lets validation feedback, which lives in another package, write what the checks of an
 * input say into the form item of the input.
 */
public final class FormItemAccess {

    /**
     * What the form item class installs.
     */
    public interface Bridge {

        /**
         * Shows the lines of one source under the content of an item. The sources of an
         * item come in the order of their first call.
         *
         * @param item   the item
         * @param source what the lines belong to
         * @param lines  the lines, or {@code null} to forget the source
         */
        void show(RXFormItem item, Object source, List<ValidationMessages.Line> lines);
    }

    private static Bridge bridge;

    private FormItemAccess() {
    }

    /**
     * Installs the bridge. Called once, when the form item class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Shows the lines of one source under the content of an item.
     *
     * @param item   the item
     * @param source what the lines belong to
     * @param lines  the lines, or {@code null} to forget the source
     */
    public static void show(RXFormItem item, Object source, List<ValidationMessages.Line> lines) {
        bridge.show(item, source, lines);
    }
}
