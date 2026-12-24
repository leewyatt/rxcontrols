package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake;
import io.github.leewyatt.rxcontrols.internal.upload.RejectionTexts;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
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
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Takes files from the user: a drop area that also opens the file dialog, and
 * the list of the files taken so far. Each file is an {@link RXFileItem}.
 *
 * <p><b>Adding files.</b> Files that are dropped, pasted, chosen in the dialog
 * or passed to {@link #addFiles(List)} go through the same check: folders,
 * files of another {@link #getAcceptedExtensions() type}, unreadable files,
 * files above {@link #maxFileSizeProperty() maxFileSize}, files that are in the
 * list already and files beyond {@link #maxFilesProperty() maxFiles} are not
 * added. The others are added together, and one
 * {@link RXFileUploadEvent#FILES_CHECKED} event reports both. With a
 * {@code maxFiles} of 1 the control holds a single file, and a new one replaces
 * it. Items the application writes into the list itself are not checked.</p>
 *
 * <p>The control reads the name and the size of a file, not its content, except
 * to show a thumbnail of an image.</p>
 *
 * <p>An item belongs to one control at a time. {@code null} items, and the same
 * item twice in the list, are not supported. The methods of the control must be
 * called on the JavaFX application thread.</p>
 */
public class RXFileUpload extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-file-upload";

    private static final int DEFAULT_MAX_FILES = 0;
    private static final long DEFAULT_MAX_FILE_SIZE = 0L;
    private static final boolean DEFAULT_FILE_LIST_VISIBLE = true;
    private static final boolean DEFAULT_THUMBNAILS_VISIBLE = true;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);

    private static final PseudoClass EMPTY_PSEUDO = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass SINGLE_PSEUDO = PseudoClass.getPseudoClass("single");
    private static final PseudoClass FULL_PSEUDO = PseudoClass.getPseudoClass("full");

    // ==================== Constructors ====================

    /**
     * Creates a control without files, limits or upload.
     */
    public RXFileUpload() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // The drop area and the file list take the focus, not the control.
        setFocusTraversable(false);
        items.addListener((Observable observable) -> updateListPseudoClasses());
        updateListPseudoClasses();
    }

    // ==================== Items ====================

    private final ObservableList<RXFileItem> items = FXCollections.observableArrayList();

    /**
     * The files, in the order they are shown. The application may change the
     * list: items it adds are not checked against the limits. Items are told
     * apart by identity, so sorting the list, or setting the same items in
     * another order, removes none of them.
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
     * maxFiles}.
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

    // ==================== File List Visible ====================

    private final BooleanProperty fileListVisible = new StyleableBooleanProperty(DEFAULT_FILE_LIST_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.FILE_LIST_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXFileUpload.this;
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

    // ==================== Thumbnails Visible ====================

    private final BooleanProperty thumbnailsVisible = new StyleableBooleanProperty(DEFAULT_THUMBNAILS_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.THUMBNAILS_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXFileUpload.this;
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

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXFileUpload.this;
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
                    return RXFileUpload.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long the files take to appear, disappear and move in the list. {@code
     * null}, zero, negative, unknown and indefinite durations change it at once.
     * Initial value is 200 ms.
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
     * {@code Platform.runLater}.</p>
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
                    return RXFileUpload.this;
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
                    return RXFileUpload.this;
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
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    Translations.text("RXFileUpload.filterDescription"), patterns));
        }
        Scene scene = getScene();
        Window owner = scene == null ? null : scene.getWindow();
        if (limits.single()) {
            File file = chooser.showOpenDialog(owner);
            if (file != null) {
                receive(List.of(file));
            }
        } else {
            List<File> files = chooser.showOpenMultipleDialog(owner);
            if (files != null) {
                receive(files);
            }
        }
    }

    /**
     * Adds files as if the user had dropped them: checks them, adds the
     * accepted ones to the {@link #getItems() items} and fires one
     * {@link RXFileUploadEvent#FILES_CHECKED} event. Does nothing for an empty
     * list. Works without a skin and outside a window too.
     *
     * @param files the files
     * @throws NullPointerException  if the list or a file is {@code null}
     * @throws IllegalStateException if not called on the JavaFX application
     *                               thread
     */
    public final void addFiles(List<File> files) {
        checkFxThread();
        receive(List.copyOf(files));
    }

    private void receive(List<File> files) {
        if (files.isEmpty()) {
            return;
        }
        FileIntake.Limits limits = limits();
        FileIntake.Result result = FileIntake.check(files, limits, localFiles(), items.size());
        List<RXFileItem> accepted = new ArrayList<>();
        for (FileIntake.Accepted file : result.accepted()) {
            accepted.add(new RXFileItem(file.file(), file.size()));
        }
        if (!accepted.isEmpty()) {
            if (limits.single()) {
                items.setAll(accepted);
            } else {
                items.addAll(accepted);
            }
        }
        List<Rejection> rejected = result.rejected();
        fireEvent(new RXFileUploadEvent(this, accepted, rejected, RejectionTexts.summary(rejected, limits)));
    }

    private FileIntake.Limits limits() {
        return FileIntake.Limits.of(getMaxFiles(), getMaxFileSize(), acceptedExtensions);
    }

    private List<File> localFiles() {
        List<File> files = new ArrayList<>();
        for (RXFileItem item : items) {
            if (item.getFile() != null) {
                files.add(item.getFile());
            }
        }
        return files;
    }

    private static void checkFxThread() {
        if (!Platform.isFxApplicationThread()) {
            throw new IllegalStateException("RXFileUpload must be used on the JavaFX application thread");
        }
    }

    // ==================== Pseudo-classes ====================

    private void updateListPseudoClasses() {
        FileIntake.Limits limits = limits();
        pseudoClassStateChanged(EMPTY_PSEUDO, items.isEmpty());
        pseudoClassStateChanged(SINGLE_PSEUDO, limits.single());
        pseudoClassStateChanged(FULL_PSEUDO, limits.full(items.size()));
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXFileUpload, Boolean> FILE_LIST_VISIBLE =
                new CssMetaData<>("-rx-file-list-visible", BooleanConverter.getInstance(), DEFAULT_FILE_LIST_VISIBLE) {
                    @Override
                    public boolean isSettable(RXFileUpload control) {
                        return !control.fileListVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFileUpload control) {
                        return (StyleableProperty<Boolean>) control.fileListVisibleProperty();
                    }
                };

        private static final CssMetaData<RXFileUpload, Boolean> THUMBNAILS_VISIBLE =
                new CssMetaData<>("-rx-thumbnails-visible",
                        BooleanConverter.getInstance(), DEFAULT_THUMBNAILS_VISIBLE) {
                    @Override
                    public boolean isSettable(RXFileUpload control) {
                        return !control.thumbnailsVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFileUpload control) {
                        return (StyleableProperty<Boolean>) control.thumbnailsVisibleProperty();
                    }
                };

        private static final CssMetaData<RXFileUpload, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXFileUpload control) {
                        return !control.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFileUpload control) {
                        return (StyleableProperty<Boolean>) control.animatedProperty();
                    }
                };

        private static final CssMetaData<RXFileUpload, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration",
                        DurationConverter.getInstance(), DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXFileUpload control) {
                        return !control.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXFileUpload control) {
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
