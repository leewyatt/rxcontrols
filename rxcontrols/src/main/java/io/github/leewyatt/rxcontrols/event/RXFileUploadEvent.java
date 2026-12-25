package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import javafx.event.Event;
import javafx.event.EventType;

import java.io.File;
import java.util.List;

/**
 * Events fired by an {@link RXFileUploadView}: one after each addition of files,
 * and one before the user removes a file.
 *
 * <p>Consuming {@link #REMOVE_REQUEST} keeps the file in the list, also in a
 * handler on a parent of the control, which gets a copy of the event:
 * consuming any copy consumes them all.</p>
 */
public class RXFileUploadEvent extends Event {

    /**
     * Base type for all file upload events.
     */
    public static final EventType<RXFileUploadEvent> ANY = new EventType<>(Event.ANY, "RX_FILE_UPLOAD");

    /**
     * Fired once for each addition of files, whether they were dropped, pasted,
     * chosen in the dialog or added in code: after the accepted files are in
     * the list and before their upload starts. Carries the accepted items and
     * the rejected files. An addition with folders is checked in the background
     * and fires the event when that is done; both lists are empty if there was
     * nothing to add in the folders.
     */
    public static final EventType<RXFileUploadEvent> FILES_CHECKED =
            new EventType<>(ANY, "RX_FILE_UPLOAD_FILES_CHECKED");

    /**
     * Fired when the user asks to remove a file; consuming it keeps the file.
     * Changing the item list in code does not fire it.
     */
    public static final EventType<RXFileUploadEvent> REMOVE_REQUEST =
            new EventType<>(ANY, "RX_FILE_UPLOAD_REMOVE_REQUEST");

    /**
     * Why a file was not added.
     */
    public enum Reason {
        /** Its extension is not accepted. */
        TYPE,
        /** It is larger than allowed. */
        SIZE,
        /** There is no room for it in the list; for a folder, not for all of its files. */
        COUNT,
        /** It is in the list already. */
        DUPLICATE,
        /** It is a folder, and folders are not accepted. */
        DIRECTORY,
        /** It does not exist or cannot be read. */
        UNREADABLE
    }

    /**
     * A file or a folder that was not added.
     *
     * @param file   the file or folder
     * @param reason why it was not added
     */
    public record Rejection(File file, Reason reason) {
    }

    private final transient List<RXFileItem> accepted;
    private final transient List<Rejection> rejected;
    private final String message;
    private final transient RXFileItem item;
    // Shared by every dispatched copy (Event.copyFor clones shallowly), so the
    // control can tell after dispatch whether any handler consumed the request.
    private final transient boolean[] consumedFlag = new boolean[1];

    /**
     * Creates a {@link #FILES_CHECKED} event. Source and target are the
     * control.
     *
     * @param upload   the control firing the event
     * @param accepted the items that were added
     * @param rejected the files that were not added
     * @param message  why files were not added, to show, or {@code null}
     */
    public RXFileUploadEvent(RXFileUploadView upload, List<RXFileItem> accepted, List<Rejection> rejected,
                             String message) {
        super(upload, upload, FILES_CHECKED);
        this.accepted = List.copyOf(accepted);
        this.rejected = List.copyOf(rejected);
        this.message = message;
        this.item = null;
    }

    /**
     * Creates a {@link #REMOVE_REQUEST} event. Source and target are the
     * control.
     *
     * @param upload the control firing the event
     * @param item   the item to remove
     */
    public RXFileUploadEvent(RXFileUploadView upload, RXFileItem item) {
        super(upload, upload, REMOVE_REQUEST);
        this.accepted = List.of();
        this.rejected = List.of();
        this.message = null;
        this.item = item;
    }

    /**
     * Returns the items that were added, for {@link #FILES_CHECKED}.
     *
     * @return the added items, unmodifiable; empty for the other events
     */
    public List<RXFileItem> getAccepted() {
        return accepted;
    }

    /**
     * Returns the files that were not added, for {@link #FILES_CHECKED}. A
     * folder that did not fit completely, or could not be read, stands here once
     * for all the files that are missing from it, so the size of the list is not
     * always the number of files that were left out.
     *
     * @return the rejected files with their reasons, unmodifiable; empty for
     *         the other events
     */
    public List<Rejection> getRejected() {
        return rejected;
    }

    /**
     * Returns a summary of the rejected files that can be shown as it is, for
     * {@link #FILES_CHECKED}: the text of the control's
     * {@link RXFileUploadView#rejectionTextFactoryProperty() rejectionTextFactory}, or
     * else a translated one. It also tells that folders contained nothing to add.
     *
     * @return the summary, empty if the factory wants nothing shown, or {@code null}
     *         when every file was added
     */
    public String getMessage() {
        return message;
    }

    /**
     * Returns the item the user asks to remove, for {@link #REMOVE_REQUEST}.
     *
     * @return the item, or {@code null} for the other events
     */
    public RXFileItem getItem() {
        return item;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Consuming a copy of this event consumes the event and all its other
     * copies.</p>
     */
    @Override
    public void consume() {
        super.consume();
        consumedFlag[0] = true;
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code true} if this event or a copy of it has been consumed
     */
    @Override
    public boolean isConsumed() {
        return super.isConsumed() || consumedFlag[0];
    }
}
