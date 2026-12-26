package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;

import java.io.File;
import java.util.List;

/**
 * Lets the skin of a file upload control, which lives in another package, hand
 * over what the user does where the public methods do not tell or do enough.
 */
public final class FileUploadViewAccess {

    /**
     * What the control class installs.
     */
    public interface Bridge {

        /**
         * Adds files as {@link RXFileUploadView#addFiles(List)} does.
         *
         * @param upload the control
         * @param files the files
         * @return {@code true} if at least one of them was added, or if that is decided
         *         later
         */
        boolean receive(RXFileUploadView upload, List<File> files);

        /**
         * Takes an item off the list, cancelling its upload first.
         *
         * @param upload the control
         * @param item the item
         */
        void remove(RXFileUploadView upload, RXFileItem item);
    }

    private static Bridge bridge;

    private FileUploadViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the control class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Adds files as {@link RXFileUploadView#addFiles(List)} does, and tells whether
     * the source of a drop may take them as copied.
     *
     * @param upload the control
     * @param files the files
     * @return {@code true} if at least one of them was added, or if that is decided later
     *         because folders have to be looked into first
     */
    public static boolean receive(RXFileUploadView upload, List<File> files) {
        return bridge.receive(upload, files);
    }

    /**
     * Takes an item off the list, cancelling its upload first. Unlike an item
     * the application removes, it is cancelled before the list changes: a
     * listener of the upload state can change the list then. Does nothing if the
     * item is not in the list.
     *
     * @param upload the control
     * @param item the item
     */
    public static void remove(RXFileUploadView upload, RXFileItem item) {
        bridge.remove(upload, item);
    }
}
