package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXFileUploadView.RejectionContext;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.SimulatedUploads;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.beans.binding.Bindings;
import javafx.event.Event;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/**
 * Showcase application for {@link RXFileUploadView}: the limits, automatic and manual
 * uploads with a handler that only simulates them at a chosen speed and failure rate,
 * folders, the drop area with the application's own content, a larger drop target, the
 * file list, its thumbnails and its order, texts and row content of the application, the
 * animations, and a veto on removing files. The read-only states of the control are
 * written under it.
 */
public class RXFileUploadViewShowcase extends RXShowcaseApplication {

    private static final String ANY_TYPE = "Any";
    private static final String IMAGES = "Images";
    private static final String PDF = "PDF";
    private static final String NO_LIMIT = "No limit";
    private static final String ONE_MB = "1 MB";
    private static final String TEN_MB = "10 MB";
    private static final String BUILT_IN = "Built in";
    private static final String AVATAR = "Avatar";

    private final SimulatedUploads uploads = new SimulatedUploads("The connection was lost");
    private final Label outcome = new Label();

    private RXFileUploadView upload;
    private VBox preview;
    private int serverFiles;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXFileUploadView";
    }

    @Override
    protected String subtitle() {
        return "Takes files, checks them and shows their uploads";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-file-upload-view-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        upload = new RXFileUploadView();
        upload.setUploadHandler(uploads::upload);
        upload.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(upload, Priority.ALWAYS);
        // An upload goes on when its control leaves the scene; here nobody would see it.
        upload.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene == null) {
                upload.cancelAll();
            }
        });

        Label readout = new Label();
        readout.getStyleClass().add("readout");
        readout.textProperty().bind(Bindings.createStringBinding(this::describeState,
                upload.checkingProperty(), upload.uploadingProperty(), upload.progressProperty(),
                upload.failedCountProperty()));
        outcome.getStyleClass().add("readout");
        Label note = new Label("Uploads are simulated. No file leaves this computer.");
        note.getStyleClass().add("readout");
        note.setWrapText(true);

        preview = new VBox(12.0, upload, readout, outcome, note);
        preview.getStyleClass().addAll("live-preview", "upload-preview");
        preview.setMaxWidth(Double.MAX_VALUE);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Limits", buildLimitsGrid()),
                section("Upload", buildUploadGrid()),
                section("Drop area", buildDropAreaGrid()),
                section("File list", buildFileListGrid()),
                section("Texts and content", buildContentGrid()),
                section("Animation", buildAnimationGrid()));
    }

    // ==================== Sections ====================

    private Node buildLimitsGrid() {
        Slider maxFiles = wholeNumbers(0.0, 10.0, upload.getMaxFiles());
        maxFiles.valueProperty().addListener((observable, oldValue, newValue) ->
                upload.setMaxFiles((int) Math.round(newValue.doubleValue())));

        ComboBox<String> maxFileSize = choice(value -> upload.setMaxFileSize(switch (value) {
            case ONE_MB -> 1_000_000L;
            case TEN_MB -> 10_000_000L;
            default -> 0L;
        }), NO_LIMIT, ONE_MB, TEN_MB);

        ComboBox<String> extensions = choice(value -> upload.getAcceptedExtensions().setAll(switch (value) {
            case IMAGES -> List.of("png", "jpg", "jpeg", "gif", "bmp");
            case PDF -> List.of("pdf");
            default -> List.of();
        }), ANY_TYPE, IMAGES, PDF);

        TextField filterDescription = new TextField();
        filterDescription.textProperty().bindBidirectional(upload.extensionFilterDescriptionProperty());

        CheckBox folders = new CheckBox();
        folders.setSelected(upload.isFolderDropEnabled());
        upload.folderDropEnabledProperty().bind(folders.selectedProperty());

        return createGrid(
                row("Max files", maxFiles, createValueLabel(maxFiles, "%.0f")),
                row("Max file size", maxFileSize),
                row("Extensions", extensions),
                row("Name in the dialog", filterDescription),
                row("Folders", folders),
                row(hint("0 files is no limit; with 1 a new file replaces the old one. Changing a limit does"
                        + " not remove files that are in the list. A dropped folder gives its files, unless"
                        + " the maximum is 1; set a maximum before dropping a large one. The file dialog"
                        + " shows the name for the extensions once some are chosen.")));
    }

    private Node buildUploadGrid() {
        CheckBox handler = new CheckBox();
        handler.setSelected(true);
        handler.selectedProperty().addListener((observable, oldValue, newValue) ->
                upload.setUploadHandler(newValue ? uploads::upload : null));
        CheckBox autoUpload = new CheckBox();
        autoUpload.setSelected(upload.isAutoUpload());
        upload.autoUploadProperty().bind(autoUpload.selectedProperty());

        Slider concurrent = wholeNumbers(1.0, 6.0, upload.getMaxConcurrentUploads());
        concurrent.valueProperty().addListener((observable, oldValue, newValue) ->
                upload.setMaxConcurrentUploads((int) Math.round(newValue.doubleValue())));

        Slider speed = createSlider(0.1, 10.0, 1.5);
        speed.valueProperty().addListener((observable, oldValue, newValue) ->
                uploads.setBytesPerSecond(newValue.doubleValue() * 1_000_000.0));
        Slider failures = createSlider(0.0, 100.0, 0.0);
        failures.valueProperty().addListener((observable, oldValue, newValue) ->
                uploads.setFailureRate(newValue.doubleValue() / 100.0));

        Button uploadAll = new Button("uploadAll()");
        uploadAll.setOnAction(event -> {
            outcome.setText("uploadAll(): waiting");
            upload.uploadAll().whenComplete((nothing, error) -> outcome.setText(
                    error == null ? "uploadAll(): everything is uploaded" : "uploadAll(): not everything is uploaded"));
        });
        Button cancelAll = new Button("cancelAll()");
        cancelAll.setOnAction(event -> upload.cancelAll());
        Button clearCompleted = new Button("Clear completed");
        clearCompleted.setOnAction(event ->
                upload.getItems().removeIf(item -> item.getState() == RXFileItem.State.SUCCEEDED));
        Button serverFile = new Button("Add a server file");
        serverFile.setOnAction(event -> {
            serverFiles++;
            upload.getItems().add(RXFileItem.uploaded("server-file-" + serverFiles + ".pdf", 350_000L, serverFiles));
        });

        return createGrid(
                row(new FlowPane(8.0, 8.0, uploadAll, cancelAll, clearCompleted, serverFile)),
                row("Upload handler", handler),
                row("Auto upload", autoUpload),
                row("At a time", concurrent, createValueLabel(concurrent, "%.0f")),
                row("Speed", speed, createValueLabel(speed, "%.1f MB/s")),
                row("Failures", failures, createValueLabel(failures, "%.0f%%")),
                row(hint("Auto upload applies to files added from now on. Speed and failures belong to the"
                        + " simulated handler and apply to the next upload of a file.")));
    }

    private Node buildDropAreaGrid() {
        TextField promptText = new TextField();
        promptText.setPromptText("null: the built-in text");
        promptText.textProperty().addListener((observable, oldValue, newValue) ->
                upload.setPromptText(newValue.isEmpty() ? null : newValue));

        ComboBox<String> dropContent = choice(value -> upload.setDropContent(
                AVATAR.equals(value) ? avatar() : null), BUILT_IN, AVATAR);

        CheckBox dropTarget = new CheckBox();
        dropTarget.selectedProperty().addListener((observable, oldValue, newValue) ->
                upload.setDropTarget(newValue ? preview : null));
        CheckBox disabled = new CheckBox();
        upload.disableProperty().bind(disabled.selectedProperty());

        return createGrid(
                row("Prompt text", promptText),
                row("Drop content", dropContent),
                row("Preview takes drops", dropTarget),
                row("Disabled", disabled));
    }

    private Node buildFileListGrid() {
        CheckBox listVisible = new CheckBox();
        listVisible.setSelected(upload.isFileListVisible());
        upload.fileListVisibleProperty().bind(listVisible.selectedProperty());
        CheckBox thumbnails = new CheckBox();
        thumbnails.setSelected(upload.isThumbnailsVisible());
        upload.thumbnailsVisibleProperty().bind(thumbnails.selectedProperty());
        CheckBox reorderable = new CheckBox();
        reorderable.setSelected(upload.isReorderable());
        upload.reorderableProperty().bind(reorderable.selectedProperty());
        CheckBox keep = new CheckBox();
        keep.selectedProperty().addListener((observable, oldValue, newValue) ->
                upload.setOnRemoveRequest(newValue ? Event::consume : null));

        return createGrid(
                row("File list", listVisible),
                row("Thumbnails", thumbnails),
                row("Reorderable", reorderable),
                row("Veto removal", keep));
    }

    private Node buildContentGrid() {
        CheckBox texts = new CheckBox();
        texts.selectedProperty().addListener((observable, oldValue, newValue) -> {
            upload.setDescriptionTextFactory(newValue ? RXFileUploadViewShowcase::describe : null);
            upload.setRejectionTextFactory(newValue ? RXFileUploadViewShowcase::explain : null);
        });
        CheckBox content = new CheckBox();
        content.selectedProperty().addListener((observable, oldValue, newValue) ->
                upload.setItemContentFactory(newValue ? this::createRowContent : null));

        return createGrid(
                row("Own texts", texts),
                row("Own row content", content),
                row(hint("Own texts replace the text below the name of a file, and the reason why files are"
                        + " not added; the built-in texts stay where the application has none. Own row content"
                        + " takes the place of the name and that text: here it adds a field for a note and a"
                        + " button that writes a line below the list.")));
    }

    private Node buildAnimationGrid() {
        CheckBox animated = new CheckBox();
        animated.setSelected(upload.isAnimated());
        upload.animatedProperty().bind(animated.selectedProperty());
        Slider duration = createSlider(0.0, 1000.0, upload.getAnimationDuration().toMillis());
        duration.valueProperty().addListener((observable, oldValue, newValue) ->
                upload.setAnimationDuration(Duration.millis(newValue.doubleValue())));

        return createGrid(
                row("Animated", animated),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")));
    }

    // ==================== Helpers ====================

    private String describeState() {
        double progress = upload.getProgress();
        return "checking " + upload.isChecking()
                + "  ·  uploading " + upload.isUploading()
                + "  ·  progress " + (progress < 0.0 ? "unknown" : RXFormat.percent(progress))
                + "  ·  failedCount " + upload.getFailedCount();
    }

    private static String describe(RXFileItem item) {
        return switch (item.getState()) {
            case UPLOADING -> item.getProgress() < 0.0 ? null : RXFormat.percent(item.getProgress()) + " sent";
            case SUCCEEDED -> "Sent";
            case FAILED -> "Not sent. Try again.";
            default -> null;
        };
    }

    private static String explain(RejectionContext context) {
        if (context.dragging()) {
            return "These files do not fit here";
        }
        return context.rejected().isEmpty() ? null : "Some files were not added. Look at the limits.";
    }

    private Node createRowContent(RXFileItem item) {
        Label name = new Label(item.getName());
        Label state = new Label();
        state.textProperty().bind(item.stateProperty().asString());
        VBox labels = new VBox(name, state);
        HBox.setHgrow(labels, Priority.ALWAYS);
        TextField note = new TextField();
        note.setPromptText("Note");
        note.setPrefColumnCount(8);
        Button details = new Button("Details");
        details.setMinWidth(Button.USE_PREF_SIZE);
        details.setOnAction(event -> outcome.setText(item.getName() + ": " + note.getText()));
        HBox content = new HBox(8.0, labels, note, details);
        content.setAlignment(Pos.CENTER_LEFT);
        return content;
    }

    private static RXAvatar avatar() {
        RXAvatar avatar = new RXAvatar();
        avatar.setText("AL");
        avatar.setPrefSize(96.0, 96.0);
        return avatar;
    }

    private Slider wholeNumbers(double min, double max, double value) {
        Slider slider = createSlider(min, max, value);
        slider.setMajorTickUnit(1.0);
        slider.setMinorTickCount(0);
        slider.setSnapToTicks(true);
        return slider;
    }

    private static ComboBox<String> choice(Consumer<String> onChosen, String... values) {
        ComboBox<String> box = new ComboBox<>();
        box.getItems().setAll(values);
        box.setValue(values[0]);
        box.setMaxWidth(Double.MAX_VALUE);
        box.valueProperty().addListener((observable, oldValue, newValue) -> onChosen.accept(newValue));
        return box;
    }

    private static Label hint(String text) {
        Label hint = new Label(text);
        hint.getStyleClass().add("hint-label");
        hint.setWrapText(true);
        return hint;
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
