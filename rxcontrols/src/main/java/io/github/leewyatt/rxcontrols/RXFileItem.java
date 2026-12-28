package io.github.leewyatt.rxcontrols;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleObjectProperty;

import java.io.File;
import java.util.Objects;

/**
 * One file of an {@link RXFileUploadView}: a non-{@code Node} model holding the
 * file's name and size and, once it is uploaded, the state, progress and
 * outcome of the upload.
 *
 * <p>The control creates an item for each file it accepts. An application
 * creates items itself for files that are already there, for example the
 * attachments a form was saved with: {@link #uploaded(String, long, Object)}.</p>
 *
 * <p>The state, progress, result and error are written by the control only,
 * on the JavaFX application thread. An item belongs to one control at a time
 * and appears in its {@link RXFileUploadView#getItems() items} at most once.</p>
 */
public class RXFileItem {

    static final double INDETERMINATE_PROGRESS = -1.0;

    private static final long UNKNOWN_SIZE = -1L;

    /**
     * What has happened to the file.
     */
    public enum State {
        /** In the list; not uploaded, and not waiting to be. */
        READY,
        /** Waiting for a free upload slot. */
        QUEUED,
        /** Being uploaded. */
        UPLOADING,
        /** Uploaded. */
        SUCCEEDED,
        /** The upload failed; it can be started again. */
        FAILED,
        /** The upload was cancelled; it can be started again. */
        CANCELLED
    }

    private final File file;
    private final String name;
    private final long size;

    // ==================== Constructors ====================

    /**
     * Creates an item for a local file, in the state {@link State#READY}. The
     * name and the size are read from the file now; the size is unknown when
     * there is no such file.
     *
     * @param file the local file
     * @throws NullPointerException if the file is {@code null}
     */
    public RXFileItem(File file) {
        this(file, file.isFile() ? file.length() : UNKNOWN_SIZE);
    }

    /**
     * Creates an item for a local file whose size is already known.
     *
     * @param file the local file
     * @param size the size in bytes, or -1 when unknown
     */
    RXFileItem(File file, long size) {
        this(file, file.getName(), size, State.READY, 0.0, null);
    }

    private RXFileItem(File file, String name, long size, State state, double progress, Object result) {
        this.file = file;
        this.name = name;
        this.size = size;
        this.state = new ReadOnlyObjectWrapper<>(this, "state", state);
        this.progress = new ReadOnlyDoubleWrapper(this, "progress", progress);
        this.result = new ReadOnlyObjectWrapper<>(this, "result", result);
    }

    /**
     * Creates an item for a file that is already on the server, in the state
     * {@link State#SUCCEEDED}. It has no local file, so it is never uploaded.
     *
     * @param name   the file name to show
     * @param size   the size in bytes, or a negative value when unknown
     * @param result what identifies the file for the application, returned by
     *               {@link #getResult()}; may be {@code null}
     * @return the item
     * @throws NullPointerException if the name is {@code null}
     */
    public static RXFileItem uploaded(String name, long size, Object result) {
        Objects.requireNonNull(name, "name");
        return new RXFileItem(null, name, Math.max(UNKNOWN_SIZE, size), State.SUCCEEDED, 1.0, result);
    }

    // ==================== File ====================

    /**
     * Returns the file name.
     *
     * @return the name
     */
    public final String getName() {
        return name;
    }

    /**
     * Returns the size of the file when the item was created.
     *
     * @return the size in bytes, or -1 when unknown
     */
    public final long getSize() {
        return size;
    }

    /**
     * Returns the local file.
     *
     * @return the file, or {@code null} for an item that is already on the
     *         server
     */
    public final File getFile() {
        return file;
    }

    // ==================== State (read-only) ====================

    private final ReadOnlyObjectWrapper<State> state;

    /**
     * What has happened to the file. The progress, the result and the error
     * are written before the state changes, so a listener on the state can
     * read them.
     *
     * @return the read-only state property
     */
    public final ReadOnlyObjectProperty<State> stateProperty() {
        return state.getReadOnlyProperty();
    }

    /**
     * Returns what has happened to the file.
     *
     * @return the state
     */
    public final State getState() {
        return state.get();
    }

    // ==================== Progress (read-only) ====================

    private final ReadOnlyDoubleWrapper progress;

    /**
     * How much of the file is uploaded: 0 before the upload, a value from 0
     * to 1 during it, or -1 while the upload has not reported any, and 1 once
     * the file is uploaded. A failed or cancelled upload keeps the last
     * reported value, 0 if there was none.
     *
     * @return the read-only progress property
     */
    public final ReadOnlyDoubleProperty progressProperty() {
        return progress.getReadOnlyProperty();
    }

    /**
     * Returns how much of the file is uploaded.
     *
     * @return the progress, from 0 to 1, or -1 when indeterminate
     */
    public final double getProgress() {
        return progress.get();
    }

    // ==================== Result (read-only) ====================

    private final ReadOnlyObjectWrapper<Object> result;

    /**
     * What the upload returned: the value its stage completed with, or the
     * one given to {@link #uploaded(String, long, Object)}. {@code null}
     * until the file is uploaded.
     *
     * @return the read-only result property
     */
    public final ReadOnlyObjectProperty<Object> resultProperty() {
        return result.getReadOnlyProperty();
    }

    /**
     * Returns what the upload returned.
     *
     * @return the result, or {@code null}
     */
    public final Object getResult() {
        return result.get();
    }

    // ==================== Error (read-only) ====================

    private final ReadOnlyObjectWrapper<Throwable> error = new ReadOnlyObjectWrapper<>(this, "error");

    /**
     * Why the last upload failed, or {@code null}. It is also {@code null}
     * when the application reported the failure with a message; see
     * {@link #errorMessageProperty() errorMessage}.
     *
     * @return the read-only error property
     */
    public final ReadOnlyObjectProperty<Throwable> errorProperty() {
        return error.getReadOnlyProperty();
    }

    /**
     * Returns why the last upload failed.
     *
     * @return the error, or {@code null}
     */
    public final Throwable getError() {
        return error.get();
    }

    // ==================== Error Message (read-only) ====================

    private final ReadOnlyStringWrapper errorMessage = new ReadOnlyStringWrapper(this, "errorMessage");

    /**
     * The message the application gave for the failure of the last upload
     * with {@link RXFileUploadView.Run#fail(String)}, or {@code null}. The
     * control shows it instead of its own text while the {@link #stateProperty()
     * state} is {@link State#FAILED}. It stays until the next upload starts, also
     * while the file waits for it.
     *
     * @return the read-only error message property
     */
    public final ReadOnlyStringProperty errorMessageProperty() {
        return errorMessage.getReadOnlyProperty();
    }

    /**
     * Returns the message the application gave for the failure.
     *
     * @return the message, or {@code null}
     */
    public final String getErrorMessage() {
        return errorMessage.get();
    }

    // ==================== User Data ====================

    private final ObjectProperty<Object> userData = new SimpleObjectProperty<>(this, "userData");

    /**
     * Any object the application wants to keep with the item. The control
     * does not use it.
     *
     * @return the user data property
     */
    public final ObjectProperty<Object> userDataProperty() {
        return userData;
    }

    /**
     * Returns the user data.
     *
     * @return the user data, or {@code null}
     */
    public final Object getUserData() {
        return userData.get();
    }

    /**
     * Sets the user data.
     *
     * @param value the user data, or {@code null}
     */
    public final void setUserData(Object value) {
        userData.set(value);
    }

    // ==================== Upload ====================

    // Written by the control's upload queue. The state is always written last.

    /**
     * Puts the item back to where it was before it was queued.
     */
    void toReady() {
        progress.set(0.0);
        state.set(State.READY);
    }

    /**
     * Makes the item wait for an upload slot.
     */
    void toQueued() {
        progress.set(0.0);
        state.set(State.QUEUED);
    }

    /**
     * Forgets the outcome of the last upload before a new one starts.
     */
    void prepareUpload() {
        progress.set(INDETERMINATE_PROGRESS);
        result.set(null);
        error.set(null);
        errorMessage.set(null);
    }

    /**
     * Marks the item as being uploaded.
     */
    void toUploading() {
        state.set(State.UPLOADING);
    }

    /**
     * Writes the progress the application reported.
     *
     * @param value the reported value: negative or {@code NaN} for
     *              indeterminate, above 1 for 1
     */
    void updateProgress(double value) {
        progress.set(value >= 0.0 ? Math.min(1.0, value) : INDETERMINATE_PROGRESS);
    }

    /**
     * Marks the item as uploaded.
     *
     * @param value what the upload returned
     */
    void toSucceeded(Object value) {
        result.set(value);
        progress.set(1.0);
        state.set(State.SUCCEEDED);
    }

    /**
     * Marks the upload of the item as failed.
     *
     * @param cause   the error, or {@code null}
     * @param message the message of the application, or {@code null}
     */
    void toFailed(Throwable cause, String message) {
        error.set(cause);
        errorMessage.set(message);
        keepReportedProgress();
        state.set(State.FAILED);
    }

    /**
     * Marks the upload of the item as cancelled.
     */
    void toCancelled() {
        keepReportedProgress();
        state.set(State.CANCELLED);
    }

    private void keepReportedProgress() {
        if (getProgress() < 0.0) {
            progress.set(0.0);
        }
    }
}
