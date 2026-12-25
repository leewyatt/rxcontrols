package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.internal.FileUploadViewAccess;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake;
import io.github.leewyatt.rxcontrols.skins.RXFileUploadViewSkin;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.event.EventHandler;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Callback;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Takes files from the user and uploads them: a drop area that also opens the
 * file dialog, and the list of the files with the state of each upload. Each
 * file is an {@link RXFileItem}.
 *
 * <p><b>Adding files.</b> Files that are dropped, pasted, chosen in the dialog
 * or passed to {@link #addFiles(List)} go through the same check: folders,
 * files of another {@link #getAcceptedExtensions() type}, unreadable files,
 * files above {@link #maxFileSizeProperty() maxFileSize}, files that are in the
 * list already and files beyond {@link #maxFilesProperty() maxFiles} are not
 * added. The others are added together, and one
 * {@link RXFileUploadEvent#FILES_CHECKED} event reports both. With a
 * {@code maxFiles} of 1 the control holds a single file, and a new one replaces
 * it. Items the application writes into the list itself are not checked. With
 * {@link #folderDropEnabledProperty() folderDropEnabled} the files of a folder are
 * added in its place, after a check in the background.</p>
 *
 * <p><b>Uploading.</b> The control transfers nothing itself. It calls the
 * {@link #uploadHandlerProperty() uploadHandler} of the application once for
 * each attempt and follows the stage the handler returns. At most
 * {@link #maxConcurrentUploadsProperty() maxConcurrentUploads} attempts run at
 * a time; the other files wait in the order of the list. With
 * {@link #autoUploadProperty() autoUpload} the files of an addition are queued
 * at once, otherwise {@link #upload(RXFileItem)} and {@link #uploadAll()} do
 * it. Without a handler the control only collects files: it reads their names
 * and sizes, and the content only to show a thumbnail of an image.</p>
 *
 * <p>A handler that sends the file with the HTTP client of the JDK. It lets the
 * stage fail when the server refuses the file, reports the progress, and stops the
 * request when the upload is cancelled:</p>
 *
 * <pre>{@code
 * upload.setUploadHandler(this::send);
 *
 * CompletionStage<String> send(RXFileUploadView.Run run) {
 *     BodyPublisher file;
 *     try {
 *         file = BodyPublishers.ofFile(run.getItem().getFile().toPath());
 *     } catch (FileNotFoundException e) {
 *         return CompletableFuture.failedFuture(e);
 *     }
 *     HttpRequest request = HttpRequest.newBuilder(URI.create("https://example.com/upload"))
 *             .PUT(new ProgressBody(file, run::updateProgress))
 *             .build();
 *     CompletableFuture<HttpResponse<String>> response =
 *             client.sendAsync(request, BodyHandlers.ofString());
 *     // Cancelling the stage returned below would not stop the request.
 *     run.setCancelHandler(() -> response.cancel(true));
 *     return response.thenApply(answer -> {
 *         if (answer.statusCode() / 100 != 2) {
 *             throw new IllegalStateException("The server answered " + answer.statusCode());
 *         }
 *         return answer.body();
 *     });
 * }
 *
 * // Passes the content on and reports how much of it the client has taken.
 * record ProgressBody(BodyPublisher body, DoubleConsumer progress) implements BodyPublisher {
 *     public long contentLength() {
 *         return body.contentLength();
 *     }
 *
 *     public void subscribe(Flow.Subscriber<? super ByteBuffer> subscriber) {
 *         body.subscribe(new Flow.Subscriber<ByteBuffer>() {
 *             private long sent;
 *
 *             public void onSubscribe(Flow.Subscription subscription) {
 *                 subscriber.onSubscribe(subscription);
 *             }
 *
 *             public void onNext(ByteBuffer bytes) {
 *                 sent += bytes.remaining();
 *                 subscriber.onNext(bytes);
 *                 progress.accept((double) sent / contentLength());
 *             }
 *
 *             public void onError(Throwable error) {
 *                 subscriber.onError(error);
 *             }
 *
 *             public void onComplete() {
 *                 subscriber.onComplete();
 *             }
 *         });
 *     }
 * }
 * }</pre>
 *
 * <p>A form that uploads its attachments when it is submitted, here with an
 * {@link RXTaskButton}. It checks the list again before it saves, because the user
 * may have removed files while the others were uploading:</p>
 *
 * <pre>{@code
 * upload.setAutoUpload(false);
 * submit.setOnAction(event -> submit.track(upload.uploadAll().thenCompose(uploaded -> {
 *     if (upload.getItems().isEmpty()) {
 *         return CompletableFuture.failedStage(new IllegalStateException("No attachment"));
 *     }
 *     return save(upload.getItems().stream().map(RXFileItem::getResult).toList());
 * })));
 * }</pre>
 *
 * <p>Uploads go on when the control leaves the scene, and a control that is
 * uploading is not garbage collected. Call {@link #cancelAll()} when the user
 * leaves the page and the uploads should stop.</p>
 *
 * <p>An item belongs to one control at a time. {@code null} items, and the same
 * item twice in the list, are not supported. The methods of the control must be
 * called on the JavaFX application thread.</p>
 */
public class RXFileUploadView extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-file-upload-view";

    private static final int DEFAULT_MAX_FILES = 0;
    private static final long DEFAULT_MAX_FILE_SIZE = 0L;
    private static final boolean DEFAULT_AUTO_UPLOAD = true;
    private static final int DEFAULT_MAX_CONCURRENT_UPLOADS = 3;
    private static final boolean DEFAULT_FILE_LIST_VISIBLE = true;
    private static final boolean DEFAULT_THUMBNAILS_VISIBLE = true;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);

    private static final PseudoClass EMPTY_PSEUDO = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass SINGLE_PSEUDO = PseudoClass.getPseudoClass("single");
    private static final PseudoClass FULL_PSEUDO = PseudoClass.getPseudoClass("full");
    private static final PseudoClass UPLOADING_PSEUDO = PseudoClass.getPseudoClass("uploading");
    private static final PseudoClass CHECKING_PSEUDO = PseudoClass.getPseudoClass("checking");

    static {
        FileUploadViewAccess.install(new FileUploadViewAccess.Bridge() {
            @Override
            public boolean receive(RXFileUploadView upload, List<File> files) {
                return upload.queue.receive(files);
            }

            @Override
            public void remove(RXFileUploadView upload, RXFileItem item) {
                upload.queue.remove(item);
            }
        });
    }

    private final FileUploadQueue queue = new FileUploadQueue(this);

    // ==================== Constructors ====================

    /**
     * Creates a control without files, limits or upload.
     */
    public RXFileUploadView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // The drop area and the file list take the focus, not the control.
        setFocusTraversable(false);
        items.addListener((Observable observable) -> {
            updateListPseudoClasses();
            queue.itemsChanged();
        });
        updateListPseudoClasses();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXFileUploadViewSkin(this);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Always {@link Orientation#HORIZONTAL}: the texts can wrap, so the
     * height depends on the width.</p>
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    // ==================== Items ====================

    private final ObservableList<RXFileItem> items = FXCollections.observableArrayList();

    /**
     * The files, in the order they are shown. The application may change the
     * list: items it adds are not checked against the limits. Items are told
     * apart by identity, so sorting the list, or setting the same items in
     * another order, removes none of them. An item that leaves the list while it
     * is queued or uploading is cancelled; adding it again does not resume it.
     * {@code Collections.swap} and other methods that set one item after the
     * other take items out for a moment: to move items that are uploading, sort
     * the list or use {@code setAll}.
     *
     * <p>That cancellation changes the state of the item and may change
     * {@link #uploadingProperty() uploading} while the list is still reporting
     * its own change. Changing the list from a listener of these properties is
     * not supported then; use {@code Platform.runLater}, for example to remove
     * the uploaded files once {@code uploading} turns {@code false}.</p>
     *
     * @return the items
     */
    public final ObservableList<RXFileItem> getItems() {
        return items;
    }

    // ==================== Max Files ====================

    private final IntegerProperty maxFiles = new SimpleIntegerProperty(this, "maxFiles", DEFAULT_MAX_FILES) {
        @Override
        protected void invalidated() {
            updateListPseudoClasses();
        }
    };

    /**
     * How many files the list may hold; 0 or a negative value for no limit. Once
     * the list is full, further files are not added. Items the application put
     * into the list count too. Lowering the value removes no items. Initial
     * value is 0.
     *
     * <p>With 1 the control holds a single file: the dialog lets the user choose
     * one file, a new file replaces the one in the list, and dropping several
     * files at once adds none of them.</p>
     *
     * @return the max files property
     */
    public final IntegerProperty maxFilesProperty() {
        return maxFiles;
    }

    /**
     * Returns how many files the list may hold.
     *
     * @return the limit; 0 or negative for no limit
     */
    public final int getMaxFiles() {
        return maxFiles.get();
    }

    /**
     * Sets how many files the list may hold.
     *
     * @param value the limit; 0 or negative for no limit
     */
    public final void setMaxFiles(int value) {
        maxFiles.set(value);
    }

    // ==================== Max File Size ====================

    private final LongProperty maxFileSize = new SimpleLongProperty(this, "maxFileSize", DEFAULT_MAX_FILE_SIZE);

    /**
     * The largest file that is added, in bytes; 0 or a negative value for no
     * limit. Initial value is 0.
     *
     * @return the max file size property
     */
    public final LongProperty maxFileSizeProperty() {
        return maxFileSize;
    }

    /**
     * Returns the largest file that is added.
     *
     * @return the size in bytes; 0 or negative for no limit
     */
    public final long getMaxFileSize() {
        return maxFileSize.get();
    }

    /**
     * Sets the largest file that is added.
     *
     * @param value the size in bytes; 0 or negative for no limit
     */
    public final void setMaxFileSize(long value) {
        maxFileSize.set(value);
    }

    // ==================== Accepted Extensions ====================

    private final ObservableList<String> acceptedExtensions = FXCollections.observableArrayList();

    /**
     * The file name extensions that are added, each written as {@code "csv"},
     * {@code ".csv"} or {@code "*.csv"}, in any case; {@code "tar.gz"} works
     * too. Leave the list empty to add files of any type.
     *
     * @return the accepted extensions
     */
    public final ObservableList<String> getAcceptedExtensions() {
        return acceptedExtensions;
    }

    // ==================== Extension Filter Description ====================

    private final StringProperty extensionFilterDescription =
            new SimpleStringProperty(this, "extensionFilterDescription",
                    Translations.text("RXFileUploadView.filterDescription"));

    /**
     * What the file dialog of {@link #browse()} calls the files with one of the
     * {@link #getAcceptedExtensions() acceptedExtensions}, for example
     * {@code "Images"}; without such extensions the dialog has no filter. Read
     * each time the dialog opens. Initial value is {@code "Accepted files"},
     * translated for the default locale when the control is created. {@code null}
     * and an empty text use the built-in text, in the language of the default
     * locale at that moment, since a filter has to have a description.
     *
     * @return the extension filter description property
     */
    public final StringProperty extensionFilterDescriptionProperty() {
        return extensionFilterDescription;
    }

    /**
     * Returns the extension filter description.
     *
     * @return the extension filter description, or {@code null}
     */
    public final String getExtensionFilterDescription() {
        return extensionFilterDescription.get();
    }

    /**
     * Sets the extension filter description.
     *
     * @param value the extension filter description, or {@code null} for the built-in one
     */
    public final void setExtensionFilterDescription(String value) {
        extensionFilterDescription.set(value);
    }

    // ==================== Folder Drop Enabled ====================

    private final BooleanProperty folderDropEnabled = new SimpleBooleanProperty(this, "folderDropEnabled");

    /**
     * Whether the files of a folder are added in its place, with those of its
     * subfolders, each folder in the order of the names. Otherwise folders are not
     * added. Has no effect with a {@link #maxFilesProperty() maxFiles} of 1. Initial
     * value is {@code false}.
     *
     * <p>Set {@code maxFiles} too: nothing else keeps a user from dropping a folder
     * with a hundred thousand files. Once the list is full, the control stops looking
     * for more. Hidden files and subfolders, symbolic links and files of a type that is
     * not accepted are left out without being reported. That is about what a folder
     * contains: a folder that was dropped or added itself is looked into even if it is
     * hidden or a symbolic link.</p>
     *
     * <p>Looking into folders happens in the background, and
     * {@link #checkingProperty() checking} is {@code true} until the files are in the
     * list. Files added in the meantime, with or without folders, wait for their turn.
     * The limits that count are those of the moment the check of an addition
     * starts.</p>
     *
     * @return the folder drop enabled property
     */
    public final BooleanProperty folderDropEnabledProperty() {
        return folderDropEnabled;
    }

    /**
     * Returns whether the files of a folder are added in its place.
     *
     * @return {@code true} if they are
     */
    public final boolean isFolderDropEnabled() {
        return folderDropEnabled.get();
    }

    /**
     * Sets whether the files of a folder are added in its place.
     *
     * @param value {@code true} to add them
     */
    public final void setFolderDropEnabled(boolean value) {
        folderDropEnabled.set(value);
    }

    // ==================== Upload Handler ====================

    private final ObjectProperty<Function<Run, CompletionStage<?>>> uploadHandler =
            new SimpleObjectProperty<>(this, "uploadHandler");

    /**
     * Uploads one file. The control calls it on the JavaFX application thread
     * for each attempt, and follows the stage it returns: a normal completion
     * marks the item as uploaded and becomes its {@link RXFileItem#getResult()
     * result}, an exceptional one marks it as failed. The handler must not
     * block; it starts the transfer and returns. Progress, a failure with a
     * message for the user, and the reaction to a cancellation go through the
     * {@link Run} it receives.
     *
     * <p>When the server refuses the file, the stage must complete
     * exceptionally, or the item is shown as uploaded. The HTTP client of the
     * JDK completes normally for every status, so check the status code.</p>
     *
     * <p>{@code null} means the control does not upload. Setting a handler does
     * not start files that are in the list already. Initial value is
     * {@code null}.</p>
     *
     * @return the upload handler property
     */
    public final ObjectProperty<Function<Run, CompletionStage<?>>> uploadHandlerProperty() {
        return uploadHandler;
    }

    /**
     * Returns what uploads a file.
     *
     * @return the handler, or {@code null}
     */
    public final Function<Run, CompletionStage<?>> getUploadHandler() {
        return uploadHandler.get();
    }

    /**
     * Sets what uploads a file.
     *
     * @param value the handler, or {@code null} for no upload
     */
    public final void setUploadHandler(Function<Run, CompletionStage<?>> value) {
        uploadHandler.set(value);
    }

    // ==================== Auto Upload ====================

    private final BooleanProperty autoUpload = new SimpleBooleanProperty(this, "autoUpload", DEFAULT_AUTO_UPLOAD);

    /**
     * Whether the files of an addition are uploaded right after it: once the
     * handlers of its {@link RXFileUploadEvent#FILES_CHECKED} event have
     * returned, the files that are still in the list are queued. This is the
     * only moment it applies to: items the application writes into the list, and
     * files added before the property was turned on, wait for
     * {@link #upload(RXFileItem)} or {@link #uploadAll()}. Initial value is
     * {@code true}.
     *
     * @return the auto upload property
     */
    public final BooleanProperty autoUploadProperty() {
        return autoUpload;
    }

    /**
     * Returns whether the files of an addition are uploaded right after it.
     *
     * @return {@code true} if they are
     */
    public final boolean isAutoUpload() {
        return autoUpload.get();
    }

    /**
     * Sets whether the files of an addition are uploaded right after it.
     *
     * @param value {@code true} to upload them
     */
    public final void setAutoUpload(boolean value) {
        autoUpload.set(value);
    }

    // ==================== Max Concurrent Uploads ====================

    private final IntegerProperty maxConcurrentUploads =
            new SimpleIntegerProperty(this, "maxConcurrentUploads", DEFAULT_MAX_CONCURRENT_UPLOADS) {
                @Override
                protected void invalidated() {
                    queue.advance();
                }
            };

    /**
     * How many files are uploaded at a time; values below 1 act as 1. Raising
     * it starts waiting files at once, lowering it cancels none. Initial value
     * is 3.
     *
     * @return the max concurrent uploads property
     */
    public final IntegerProperty maxConcurrentUploadsProperty() {
        return maxConcurrentUploads;
    }

    /**
     * Returns how many files are uploaded at a time.
     *
     * @return the limit
     */
    public final int getMaxConcurrentUploads() {
        return maxConcurrentUploads.get();
    }

    /**
     * Sets how many files are uploaded at a time.
     *
     * @param value the limit
     */
    public final void setMaxConcurrentUploads(int value) {
        maxConcurrentUploads.set(value);
    }

    // ==================== Checking (read-only) ====================

    private final ReadOnlyBooleanWrapper checking = new ReadOnlyBooleanWrapper(this, "checking") {
        @Override
        protected void invalidated() {
            pseudoClassStateChanged(CHECKING_PSEUDO, get());
        }
    };

    /**
     * Whether the control is looking for files in folders, or added files are waiting
     * for that to end; see {@link #folderDropEnabledProperty() folderDropEnabled}. Turns
     * {@code false} after the last {@link RXFileUploadEvent#FILES_CHECKED} event. Such
     * files are not in the list yet and do not count as {@link #uploadingProperty()
     * uploading}; a form can disable its submit button meanwhile. {@link #cancelAll()}
     * ends the check.
     *
     * @return the read-only checking property
     */
    public final ReadOnlyBooleanProperty checkingProperty() {
        return checking.getReadOnlyProperty();
    }

    /**
     * Returns whether added files are still being checked.
     *
     * @return {@code true} while there are any
     */
    public final boolean isChecking() {
        return checking.get();
    }

    void setChecking(boolean value) {
        checking.set(value);
    }

    // ==================== Uploading (read-only) ====================

    private final ReadOnlyBooleanWrapper uploading = new ReadOnlyBooleanWrapper(this, "uploading") {
        @Override
        protected void invalidated() {
            pseudoClassStateChanged(UPLOADING_PSEUDO, get());
        }
    };

    /**
     * Whether a file is being uploaded or waiting for it. Stays {@code true}
     * from the first to the last file of an addition. A listener that changes
     * the {@link #getItems() items} must do so in {@code Platform.runLater}.
     *
     * @return the read-only uploading property
     */
    public final ReadOnlyBooleanProperty uploadingProperty() {
        return uploading.getReadOnlyProperty();
    }

    /**
     * Returns whether a file is being uploaded or waiting for it.
     *
     * @return {@code true} while there is one
     */
    public final boolean isUploading() {
        return uploading.get();
    }

    void setUploading(boolean value) {
        uploading.set(value);
    }

    // ==================== Progress (read-only) ====================

    private final ReadOnlyDoubleWrapper progress = new ReadOnlyDoubleWrapper(this, "progress");

    /**
     * How much of all files is uploaded, from 0 to 1. Files count by their
     * size; an uploaded file counts in full, a file that is not being uploaded
     * not at all. Items without a local file are left out. -1 while files are
     * being uploaded and none has reported any progress or finished; 0 without
     * local files.
     *
     * @return the read-only progress property
     */
    public final ReadOnlyDoubleProperty progressProperty() {
        return progress.getReadOnlyProperty();
    }

    /**
     * Returns how much of all files is uploaded.
     *
     * @return the progress, from 0 to 1, or -1 when indeterminate
     */
    public final double getProgress() {
        return progress.get();
    }

    void setProgress(double value) {
        progress.set(value);
    }

    // ==================== Failed Count (read-only) ====================

    private final ReadOnlyIntegerWrapper failedCount = new ReadOnlyIntegerWrapper(this, "failedCount");

    /**
     * How many files in the list are in the state
     * {@link RXFileItem.State#FAILED FAILED}.
     *
     * @return the read-only failed count property
     */
    public final ReadOnlyIntegerProperty failedCountProperty() {
        return failedCount.getReadOnlyProperty();
    }

    /**
     * Returns how many files in the list have failed.
     *
     * @return the number of failed files
     */
    public final int getFailedCount() {
        return failedCount.get();
    }

    void setFailedCount(int value) {
        failedCount.set(value);
    }

    // ==================== Drop Content ====================

    private final ObjectProperty<Node> dropContent = new SimpleObjectProperty<>(this, "dropContent");

    /**
     * What the drop area shows, for example the current picture of a profile.
     * {@code null} shows the built-in icon and the {@link #promptTextProperty()
     * promptText}. A click on the content opens the file dialog too, except on
     * controls inside it that use the click themselves.
     *
     * @return the drop content property
     */
    public final ObjectProperty<Node> dropContentProperty() {
        return dropContent;
    }

    /**
     * Returns what the drop area shows.
     *
     * @return the content, or {@code null} for the built-in one
     */
    public final Node getDropContent() {
        return dropContent.get();
    }

    /**
     * Sets what the drop area shows.
     *
     * @param value the content, or {@code null} for the built-in one
     */
    public final void setDropContent(Node value) {
        dropContent.set(value);
    }

    // ==================== Drop Target ====================

    private final ObjectProperty<Node> dropTarget = new SimpleObjectProperty<>(this, "dropTarget");

    /**
     * Another node that takes dropped files for this control, such as the card or
     * the page around it. It does so only while the control is showing and not
     * disabled. {@code null} leaves only the control itself.
     *
     * @return the drop target property
     */
    public final ObjectProperty<Node> dropTargetProperty() {
        return dropTarget;
    }

    /**
     * Returns the other node that takes dropped files.
     *
     * @return the node, or {@code null}
     */
    public final Node getDropTarget() {
        return dropTarget.get();
    }

    /**
     * Sets the other node that takes dropped files.
     *
     * @param value the node, or {@code null}
     */
    public final void setDropTarget(Node value) {
        dropTarget.set(value);
    }

    // ==================== Prompt Text ====================

    private final StringProperty promptText = new SimpleStringProperty(this, "promptText");

    /**
     * The text of the built-in drop area. {@code null} uses a translated text
     * that asks for a file or for files, depending on {@link #maxFilesProperty()
     * maxFiles}. With a {@link #dropContentProperty() dropContent} the text is
     * not shown, but screen readers still read it as the name of the drop area.
     *
     * @return the prompt text property
     */
    public final StringProperty promptTextProperty() {
        return promptText;
    }

    /**
     * Returns the text of the built-in drop area.
     *
     * @return the text, or {@code null} for the built-in one
     */
    public final String getPromptText() {
        return promptText.get();
    }

    /**
     * Sets the text of the built-in drop area.
     *
     * @param value the text, or {@code null} for the built-in one
     */
    public final void setPromptText(String value) {
        promptText.set(value);
    }

    // ==================== Rejection Text Factory ====================

    private final ObjectProperty<Function<RejectionContext, String>> rejectionTextFactory =
            new SimpleObjectProperty<>(this, "rejectionTextFactory");

    /**
     * Puts into words why files are not added. The control shows the text below the
     * drop area after an addition, and in place of the prompt while files are dragged
     * over it of which none can be added; {@link RejectionContext#dragging()} tells the
     * two apart. After an addition the text is also the
     * {@linkplain RXFileUploadEvent#getMessage() message} of the event.
     *
     * <p>{@code null}, for the factory or as its result, uses the translated text of the
     * control; return it whenever there is no text for a case. An empty text shows
     * nothing; during a drag the prompt stays. The factory is not called when every file
     * was added.</p>
     *
     * <pre>{@code
     * upload.setRejectionTextFactory(context -> {
     *     // Nothing is rejected either when the folders of an addition were empty.
     *     if (context.dragging() || context.rejected().isEmpty()) {
     *         return null;
     *     }
     *     return "Some files were not added. Ask us for more space.";
     * });
     * }</pre>
     *
     * @return the rejection text factory property
     */
    public final ObjectProperty<Function<RejectionContext, String>> rejectionTextFactoryProperty() {
        return rejectionTextFactory;
    }

    /**
     * Returns the function that puts into words why files are not added.
     *
     * @return the factory, or {@code null} for the built-in texts
     */
    public final Function<RejectionContext, String> getRejectionTextFactory() {
        return rejectionTextFactory.get();
    }

    /**
     * Sets the function that puts into words why files are not added.
     *
     * @param value the factory, or {@code null} for the built-in texts
     */
    public final void setRejectionTextFactory(Function<RejectionContext, String> value) {
        rejectionTextFactory.set(value);
    }

    // ==================== File List Visible ====================

    private final BooleanProperty fileListVisible = new StyleableBooleanProperty(DEFAULT_FILE_LIST_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.FILE_LIST_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXFileUploadView.this;
        }

        @Override
        public String getName() {
            return "fileListVisible";
        }
    };

    /**
     * Whether the list of the files is shown. Hide it when the application shows
     * the files itself, for example as the picture in the drop area. Initial
     * value is {@code true}.
     *
     * @return the file list visible property
     */
    public final BooleanProperty fileListVisibleProperty() {
        return fileListVisible;
    }

    /**
     * Returns whether the list of the files is shown.
     *
     * @return {@code true} if the list is shown
     */
    public final boolean isFileListVisible() {
        return fileListVisible.get();
    }

    /**
     * Sets whether the list of the files is shown.
     *
     * @param value {@code true} to show the list
     */
    public final void setFileListVisible(boolean value) {
        fileListVisible.set(value);
    }

    // ==================== Reorderable ====================

    private final BooleanProperty reorderable = new SimpleBooleanProperty(this, "reorderable");

    /**
     * Whether the user can change the order of the files: by dragging a file with the
     * mouse, or with Alt and the up or down arrow key, which moves the current file by
     * one place. The {@link #getItems() items} change once for each move, when the file
     * is dropped, and report it as a single permutation; a change of the items during a
     * drag ends it. Uploads go on, and the files that are waiting start in the new
     * order. Initial value is {@code false}.
     *
     * @return the reorderable property
     */
    public final BooleanProperty reorderableProperty() {
        return reorderable;
    }

    /**
     * Returns whether the user can change the order of the files.
     *
     * @return {@code true} if the user can
     */
    public final boolean isReorderable() {
        return reorderable.get();
    }

    /**
     * Sets whether the user can change the order of the files.
     *
     * @param value {@code true} to let the user change it
     */
    public final void setReorderable(boolean value) {
        reorderable.set(value);
    }

    // ==================== Thumbnails Visible ====================

    private final BooleanProperty thumbnailsVisible = new StyleableBooleanProperty(DEFAULT_THUMBNAILS_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.THUMBNAILS_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXFileUploadView.this;
        }

        @Override
        public String getName() {
            return "thumbnailsVisible";
        }
    };

    /**
     * Whether image files show a thumbnail instead of a file icon. The control
     * reads the image files for it. Initial value is {@code true}.
     *
     * @return the thumbnails visible property
     */
    public final BooleanProperty thumbnailsVisibleProperty() {
        return thumbnailsVisible;
    }

    /**
     * Returns whether image files show a thumbnail.
     *
     * @return {@code true} if thumbnails are shown
     */
    public final boolean isThumbnailsVisible() {
        return thumbnailsVisible.get();
    }

    /**
     * Sets whether image files show a thumbnail.
     *
     * @param value {@code true} to show thumbnails
     */
    public final void setThumbnailsVisible(boolean value) {
        thumbnailsVisible.set(value);
    }

    // ==================== Description Text Factory ====================

    private final ObjectProperty<Function<RXFileItem, String>> descriptionTextFactory =
            new SimpleObjectProperty<>(this, "descriptionTextFactory");

    /**
     * Makes the text below the name of a file, which otherwise tells its size and
     * state, or why its upload failed. Screen readers read it after the name.
     *
     * <p>{@code null}, for the factory or as its result, uses the translated text of the
     * control, so a factory can replace the text of a single state. An empty text shows
     * nothing. The factory is called again whenever the state or the progress of the
     * item changes, but not when its {@link RXFileItem#userDataProperty() userData}
     * does; for texts that follow other values use an
     * {@link #itemContentFactoryProperty() itemContentFactory}.</p>
     *
     * <pre>{@code
     * upload.setDescriptionTextFactory(item -> switch (item.getState()) {
     *     // The progress is negative while it is not known.
     *     case UPLOADING -> item.getProgress() < 0.0 ? null : RXFormat.percent(item.getProgress());
     *     case FAILED -> "Not sent. Try again.";
     *     default -> null;
     * });
     * }</pre>
     *
     * @return the description text factory property
     */
    public final ObjectProperty<Function<RXFileItem, String>> descriptionTextFactoryProperty() {
        return descriptionTextFactory;
    }

    /**
     * Returns the function that makes the text below the name of a file.
     *
     * @return the factory, or {@code null} for the built-in texts
     */
    public final Function<RXFileItem, String> getDescriptionTextFactory() {
        return descriptionTextFactory.get();
    }

    /**
     * Sets the function that makes the text below the name of a file.
     *
     * @param value the factory, or {@code null} for the built-in texts
     */
    public final void setDescriptionTextFactory(Function<RXFileItem, String> value) {
        descriptionTextFactory.set(value);
    }

    // ==================== Item Content Factory ====================

    private final ObjectProperty<Callback<RXFileItem, Node>> itemContentFactory =
            new SimpleObjectProperty<>(this, "itemContentFactory");

    /**
     * Creates what a row shows between the thumbnail and the buttons, in place of the
     * name and the text below it. {@code null}, for the factory or as its result, shows
     * the built-in labels.
     *
     * <p>The factory is called once for each row and has to return a new node each time.
     * The row keeps the node until its item leaves the list; bind the node to the item to
     * follow its changes. The factory must not change the control or its items. Screen
     * readers still read the name and the
     * {@linkplain #descriptionTextFactoryProperty() description} of the file.</p>
     *
     * <ul>
     *   <li>The node gets the width that is left in the row, which can be less than its
     *       minimum width, and all rows are as tall as the tallest one. Prefer texts that
     *       get shorter to texts that wrap.</li>
     *   <li>Rows that are scrolled out of view are invisible. Pause endless animations
     *       while they are.</li>
     *   <li>A control inside the node that takes the focus has the keys to itself, and
     *       dragging on it does not move the row. A control that is not focus traversable
     *       leaves the focus to the list, as the built-in buttons do: Enter and Delete
     *       then still act on the row.</li>
     * </ul>
     *
     * @return the item content factory property
     */
    public final ObjectProperty<Callback<RXFileItem, Node>> itemContentFactoryProperty() {
        return itemContentFactory;
    }

    /**
     * Returns the factory of the content of the rows.
     *
     * @return the factory, or {@code null} for the built-in labels
     */
    public final Callback<RXFileItem, Node> getItemContentFactory() {
        return itemContentFactory.get();
    }

    /**
     * Sets the factory of the content of the rows.
     *
     * @param value the factory, or {@code null} for the built-in labels
     */
    public final void setItemContentFactory(Callback<RXFileItem, Node> value) {
        itemContentFactory.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXFileUploadView.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether the control animates: files that are added, removed or moved in the
     * list, thumbnails that appear, and the progress of an upload. When {@code
     * false}, everything takes its final place at once. The items and the events
     * never wait for an animation. Initial value is {@code true}.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the control animates.
     *
     * @return {@code true} if animated
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the control animates.
     *
     * @param value {@code true} to animate
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXFileUploadView.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long the files take to appear, disappear and move in the list; a
     * thumbnail fades in within three quarters of it. {@code null}, zero,
     * negative, unknown and indefinite durations change the list at once. Initial
     * value is 200 ms.
     *
     * @return the animation duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the animation duration.
     *
     * @return the duration, or {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the animation duration.
     *
     * @param value the duration
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== On Files Checked ====================

    private ObjectProperty<EventHandler<RXFileUploadEvent>> onFilesChecked;

    /**
     * The handler of {@link RXFileUploadEvent#FILES_CHECKED}, called once for
     * each addition of files.
     *
     * <p>For dropped files it runs while the drop is still being handled, and
     * the program the files come from waits for that. To show a dialog and wait
     * for the user, for example with {@code showAndWait()}, defer it with
     * {@code Platform.runLater}. For files that had to wait for the
     * {@linkplain #checkingProperty() check} of a folder it runs later, when that is
     * done.</p>
     *
     * <p>The control also says itself, below the drop area, why files were not
     * added. To show that in another way, hide the built-in line in a style
     * sheet: {@code .rx-file-upload-view > .message { visibility: hidden; }}. To change
     * only the words, set a {@link #rejectionTextFactoryProperty() rejectionTextFactory}.</p>
     *
     * <p>To keep an added file from being uploaded, remove it from
     * {@link #getItems() items} here.</p>
     *
     * @return the on-files-checked property
     */
    public final ObjectProperty<EventHandler<RXFileUploadEvent>> onFilesCheckedProperty() {
        if (onFilesChecked == null) {
            onFilesChecked = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXFileUploadEvent.FILES_CHECKED, get());
                }

                @Override
                public Object getBean() {
                    return RXFileUploadView.this;
                }

                @Override
                public String getName() {
                    return "onFilesChecked";
                }
            };
        }
        return onFilesChecked;
    }

    /**
     * Returns the handler of {@link RXFileUploadEvent#FILES_CHECKED}.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXFileUploadEvent> getOnFilesChecked() {
        return onFilesChecked == null ? null : onFilesChecked.get();
    }

    /**
     * Sets the handler of {@link RXFileUploadEvent#FILES_CHECKED}.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnFilesChecked(EventHandler<RXFileUploadEvent> value) {
        onFilesCheckedProperty().set(value);
    }

    // ==================== On Remove Request ====================

    private ObjectProperty<EventHandler<RXFileUploadEvent>> onRemoveRequest;

    /**
     * The handler of {@link RXFileUploadEvent#REMOVE_REQUEST}, called when the
     * user asks to remove a file. Consuming the event keeps the file; the handler
     * can ask the user first and then remove the item itself.
     *
     * @return the on-remove-request property
     */
    public final ObjectProperty<EventHandler<RXFileUploadEvent>> onRemoveRequestProperty() {
        if (onRemoveRequest == null) {
            onRemoveRequest = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXFileUploadEvent.REMOVE_REQUEST, get());
                }

                @Override
                public Object getBean() {
                    return RXFileUploadView.this;
                }

                @Override
                public String getName() {
                    return "onRemoveRequest";
                }
            };
        }
        return onRemoveRequest;
    }

    /**
     * Returns the handler of {@link RXFileUploadEvent#REMOVE_REQUEST}.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXFileUploadEvent> getOnRemoveRequest() {
        return onRemoveRequest == null ? null : onRemoveRequest.get();
    }

    /**
     * Sets the handler of {@link RXFileUploadEvent#REMOVE_REQUEST}.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnRemoveRequest(EventHandler<RXFileUploadEvent> value) {
        onRemoveRequestProperty().set(value);
    }

    // ==================== Adding Files ====================

    /**
     * Opens the file dialog of the platform and adds the files the user
     * chooses, as {@link #addFiles(List)} does. Waits until the dialog is
     * closed; closing it without a choice does nothing.
     *
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final void browse() {
        checkFxThread();
        FileIntake.Limits limits = limits();
        FileChooser chooser = new FileChooser();
        List<String> patterns = limits.dialogPatterns();
        if (!patterns.isEmpty()) {
            String description = getExtensionFilterDescription();
            if (description == null || description.isEmpty()) {
                description = Translations.text("RXFileUploadView.filterDescription");
            }
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(description, patterns));
        }
        Scene scene = getScene();
        Window owner = scene == null ? null : scene.getWindow();
        if (limits.single()) {
            File file = chooser.showOpenDialog(owner);
            if (file != null) {
                queue.receive(List.of(file));
            }
        } else {
            List<File> files = chooser.showOpenMultipleDialog(owner);
            if (files != null) {
                queue.receive(files);
            }
        }
    }

    /**
     * Adds files as if the user had dropped them: checks them, adds the
     * accepted ones to the {@link #getItems() items}, fires one
     * {@link RXFileUploadEvent#FILES_CHECKED} event and, with
     * {@link #autoUploadProperty() autoUpload}, queues them. Does nothing for an
     * empty list. Works without a skin and outside a window too.
     *
     * <p>With {@link #folderDropEnabledProperty() folderDropEnabled}, the method
     * returns before the files are in the list if there is a folder among them, or if
     * the control is still {@linkplain #checkingProperty() checking} files that were
     * added before.</p>
     *
     * @param files the files
     * @throws NullPointerException  if the list or a file is {@code null}
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final void addFiles(List<File> files) {
        checkFxThread();
        queue.receive(List.copyOf(files));
    }

    /** The limits as they are now. */
    FileIntake.Limits limits() {
        return FileIntake.Limits.of(getMaxFiles(), getMaxFileSize(), acceptedExtensions, isFolderDropEnabled());
    }

    private static void checkFxThread() {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException("RXFileUploadView must be used on the JavaFX application thread");
        }
    }

    // ==================== Uploading Files ====================

    /**
     * Queues a file for upload, also one that has failed or was cancelled. Does
     * nothing if the item is not in the list, has no local file, is queued,
     * uploading or uploaded already, or if there is no
     * {@link #uploadHandlerProperty() uploadHandler}.
     *
     * @param item the item
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final void upload(RXFileItem item) {
        checkFxThread();
        if (getUploadHandler() != null) {
            queue.enqueue(List.of(item));
        }
    }

    /**
     * Queues every file that is not uploaded yet, including the failed and the
     * cancelled ones, and returns a stage for the outcome. A form can wait for
     * it before it saves.
     *
     * <p>The stage completes on the JavaFX application thread, once no file is
     * queued or uploading any more; that includes files that were uploading
     * before the call and files added since. It completes normally if every item
     * of the list is uploaded then, or if the list is empty, and exceptionally
     * otherwise. The error is an {@link IllegalStateException}; callbacks such as
     * {@code whenComplete} receive it as the cause of a
     * {@link CompletionException}. The user may change the list while the uploads
     * run, so check once more what the form needs, for example that there is a
     * file at all, before saving.</p>
     *
     * <p>Files that were added before the call and are still being
     * {@linkplain #checkingProperty() checked} belong to it: they are uploaded once they
     * are in the list, whatever {@link #autoUploadProperty() autoUpload} says, and the
     * stage waits for them. The stage also waits for the check of files added after the
     * call, but whether those are uploaded is up to {@code autoUpload}. If
     * {@link #cancelAll()} ends the check, the stage completes exceptionally.</p>
     *
     * <p>If there are files to upload but no
     * {@link #uploadHandlerProperty() uploadHandler}, nothing starts and the
     * returned stage has already failed in the same way.
     * The stage cannot be used to cancel the uploads; see
     * {@link #cancelAll()}.</p>
     *
     * @return the stage
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final CompletionStage<Void> uploadAll() {
        checkFxThread();
        return queue.uploadAll();
    }

    /**
     * Cancels the upload of a file that is queued or uploading; does nothing for
     * any other. The item stays in the list in the state
     * {@link RXFileItem.State#CANCELLED CANCELLED}. The handler set with
     * {@link Run#setCancelHandler(Runnable)} is called, and the stage of the
     * attempt is cancelled if it can be.
     *
     * @param item the item
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final void cancel(RXFileItem item) {
        checkFxThread();
        queue.cancel(item);
    }

    /**
     * Cancels every file that is queued or uploading, as
     * {@link #cancel(RXFileItem)} does. Files that are still being
     * {@linkplain #checkingProperty() checked} are given up: they are not added to the
     * list, and no {@link RXFileUploadEvent#FILES_CHECKED} event is fired for them.
     *
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final void cancelAll() {
        checkFxThread();
        queue.cancelAll();
    }

    // ==================== Pseudo-classes ====================

    private void updateListPseudoClasses() {
        FileIntake.Limits limits = limits();
        pseudoClassStateChanged(EMPTY_PSEUDO, items.isEmpty());
        pseudoClassStateChanged(SINGLE_PSEUDO, limits.single());
        pseudoClassStateChanged(FULL_PSEUDO, limits.full(items.size()));
    }

    // ==================== Run ====================

    /**
     * What a {@link #rejectionTextFactoryProperty() rejectionTextFactory} puts into words.
     *
     * @param rejected the files and folders with the reasons, unmodifiable. Empty if the
     *                 folders of an addition contained nothing to add. During a drag, all
     *                 the files that are dragged, with the one reason that keeps them all
     *                 out; the check after a drop can find other reasons
     * @param dragging {@code true} while the files are only dragged over the control,
     *                 {@code false} after an addition
     */
    public record RejectionContext(List<RXFileUploadEvent.Rejection> rejected, boolean dragging) {

        /**
         * Creates a context.
         *
         * @param rejected the files and folders with the reasons
         * @param dragging whether the files are only dragged over the control
         */
        public RejectionContext {
            rejected = List.copyOf(rejected);
        }
    }

    /**
     * One attempt to upload a file, given to the
     * {@link RXFileUploadView#uploadHandlerProperty() uploadHandler}. It reports the
     * progress of the attempt and tells the application when to stop.
     *
     * <p>A handle is good for its own attempt only. Once the attempt has ended,
     * was cancelled, or its item has left the list, reports made through the
     * handle do nothing, even if the same item is being uploaded again. All
     * methods can be called from any thread.</p>
     */
    public static final class Run {

        private final RXFileItem item;
        private final Object lock = new Object();

        // The latest progress waiting to be applied on the JavaFX application
        // thread; null when no hand-over is queued.
        private final AtomicReference<Double> queuedProgress = new AtomicReference<>();

        // Not null exactly while the attempt goes on, which also keeps the control
        // alive for that time. Written on the JavaFX application thread.
        private volatile FileUploadQueue queue;

        // Guarded by the lock: another thread may set the handler while the
        // attempt is being cancelled.
        private boolean cancelled;
        private Runnable cancelHandler;

        // Used on the JavaFX application thread only.
        private CompletionStage<?> stage;

        Run(FileUploadQueue queue, RXFileItem item) {
            this.queue = queue;
            this.item = item;
        }

        /**
         * Returns the item to upload; {@link RXFileItem#getFile()} is its file.
         *
         * @return the item
         */
        public RXFileItem getItem() {
            return item;
        }

        /**
         * Reports how much of the file is uploaded. May be called as often as
         * the transfer likes: reports from other threads are merged, and only
         * the latest one is applied.
         *
         * @param value the progress from 0 to 1; a negative value or {@code NaN}
         *              for indeterminate, above 1 counts as 1
         */
        public void updateProgress(double value) {
            if (Platform.isFxApplicationThread()) {
                applyProgress(value);
            } else if (isCurrent() && queuedProgress.getAndSet(value) == null) {
                Platform.runLater(() -> applyProgress(queuedProgress.getAndSet(null)));
            }
        }

        /**
         * Sets what stops the transfer. It is called on the JavaFX application
         * thread when the control cancels the attempt: the user or the
         * application cancels it, or the item leaves the list. If that has
         * happened already, the handler is called at once, so a transfer that
         * gets its connection late still learns about it. It is not called for
         * an attempt that has ended by itself.
         *
         * @param handler the handler, or {@code null}
         */
        public void setCancelHandler(Runnable handler) {
            synchronized (lock) {
                if (queue != null) {
                    cancelHandler = handler;
                    return;
                }
                if (!cancelled || handler == null) {
                    return;
                }
            }
            onFxThread(() -> runReporting(handler));
        }

        /**
         * Returns whether the attempt still goes on. A transfer that cannot be
         * interrupted can ask between two steps. Read from another thread, the
         * answer may be out of date the moment it is returned.
         *
         * @return {@code true} until the attempt has ended or is cancelled
         */
        public boolean isCurrent() {
            return queue != null;
        }

        /**
         * Ends the attempt as failed with a message for the user, which the
         * control shows in place of its own text. A row has one line for it, so keep it
         * short. What the stage of the attempt reports afterwards is ignored.
         *
         * @param message the message, or {@code null} for the text of the control
         */
        public void fail(String message) {
            if (isCurrent()) {
                onFxThread(() -> {
                    FileUploadQueue owner = queue;
                    if (owner != null) {
                        owner.failed(this, null, message);
                    }
                });
            }
        }

        void follow(CompletionStage<?> source) {
            stage = source;
            // Refers to the control through this handle only, which lets go of it
            // when the attempt ends, even if the stage never completes.
            source.whenComplete((value, error) -> {
                if (isCurrent()) {
                    onFxThread(() -> stageCompleted(value, error));
                }
            });
        }

        void end(boolean byCancel) {
            synchronized (lock) {
                queue = null;
                cancelled = byCancel;
                if (!byCancel) {
                    cancelHandler = null;
                    stage = null;
                }
            }
        }

        void notifyCancelled() {
            Runnable handler;
            synchronized (lock) {
                handler = cancelHandler;
                cancelHandler = null;
            }
            CompletionStage<?> source = stage;
            stage = null;
            if (handler != null) {
                runReporting(handler);
            }
            if (source != null) {
                cancelStage(source);
            }
        }

        static void cancelStage(CompletionStage<?> source) {
            runReporting(() -> {
                try {
                    // true: some futures only abort their work when asked to interrupt.
                    source.toCompletableFuture().cancel(true);
                } catch (UnsupportedOperationException ex) {
                    // A stage need not be convertible to a future; it then cannot be cancelled.
                }
            });
        }

        private void applyProgress(double value) {
            FileUploadQueue owner = queue;
            if (owner != null) {
                owner.progressed(this, value);
            }
        }

        private void stageCompleted(Object value, Throwable error) {
            FileUploadQueue owner = queue;
            if (owner != null) {
                owner.completed(this, value, error);
            }
        }

        // Code of the application that must not keep the control from finishing its work.
        static void runReporting(Runnable action) {
            try {
                action.run();
            } catch (Exception e) {
                Thread thread = Thread.currentThread();
                thread.getUncaughtExceptionHandler().uncaughtException(thread, e);
            }
        }

        private static void onFxThread(Runnable action) {
            if (Platform.isFxApplicationThread()) {
                action.run();
            } else {
                Platform.runLater(action);
            }
        }
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXFileUploadView, Boolean> FILE_LIST_VISIBLE =
                new CssMetaData<>("-rx-file-list-visible", BooleanConverter.getInstance(), DEFAULT_FILE_LIST_VISIBLE) {
                    @Override
                    public boolean isSettable(RXFileUploadView control) {
                        return !control.fileListVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFileUploadView control) {
                        return (StyleableProperty<Boolean>) control.fileListVisibleProperty();
                    }
                };

        private static final CssMetaData<RXFileUploadView, Boolean> THUMBNAILS_VISIBLE =
                new CssMetaData<>("-rx-thumbnails-visible",
                        BooleanConverter.getInstance(), DEFAULT_THUMBNAILS_VISIBLE) {
                    @Override
                    public boolean isSettable(RXFileUploadView control) {
                        return !control.thumbnailsVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFileUploadView control) {
                        return (StyleableProperty<Boolean>) control.thumbnailsVisibleProperty();
                    }
                };

        private static final CssMetaData<RXFileUploadView, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXFileUploadView control) {
                        return !control.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFileUploadView control) {
                        return (StyleableProperty<Boolean>) control.animatedProperty();
                    }
                };

        private static final CssMetaData<RXFileUploadView, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration",
                        DurationConverter.getInstance(), DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXFileUploadView control) {
                        return !control.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXFileUploadView control) {
                        return (StyleableProperty<Duration>) control.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(FILE_LIST_VISIBLE);
            styleables.add(THUMBNAILS_VISIBLE);
            styleables.add(ANIMATED);
            styleables.add(ANIMATION_DURATION);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata list
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
