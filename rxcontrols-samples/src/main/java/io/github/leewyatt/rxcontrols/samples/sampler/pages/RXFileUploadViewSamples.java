package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXImageFit;
import io.github.leewyatt.rxcontrols.RXImagePane;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.layout.RXCol;
import io.github.leewyatt.rxcontrols.layout.RXColSpec;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.samples.support.SimulatedUploads;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXFileUploadView page: the photos of a trip that start uploading each time the page
 * is opened, with one progress ring for all of them, on a card that also takes files and
 * folders of the user; a local image preview; an avatar that changes once its upload is
 * over; and the attachments of a form that uploads when it is submitted. Every upload is
 * simulated: no file leaves the computer, and only pictures are read, to show them.
 */
public final class RXFileUploadViewSamples {

    private static final double CONTENT_MAX_WIDTH = 960.0;
    // The picture and the profile are drop areas of the same size on neighboring cards.
    private static final double DROP_WIDTH = 320.0;
    private static final double DROP_HEIGHT = 180.0;
    private static final long MAX_IMAGE_SIZE = 10_000_000L;
    private static final long SAVE_MILLIS = 700L;
    private static final int MAX_BATCH_FILES = 500;
    private static final Object FAILS_ONCE = new Object();

    private RXFileUploadViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXFileUploadView.description"),
                List.of(example("RXFileUploadView.usage1"),
                        example("RXFileUploadView.usage2")),
                List.of(
                        batch(life),
                        SampleCard.medium(example("RXFileUploadView.singleFile.title"),
                                example("RXFileUploadView.singleFile.hint"),
                                imagePreview()),
                        SampleCard.medium(example("RXFileUploadView.avatar.title"),
                                example("RXFileUploadView.avatar.hint"),
                                avatar(life)),
                        SampleCard.canvas(example("RXFileUploadView.form.title"),
                                example("RXFileUploadView.form.hint"),
                                form(life))),
                NavKit.STYLESHEET);
    }

    // ==================== Batch ====================

    private static SampleCard batch(SampleLifecycle life) {
        SimulatedUploads uploads = simulated();
        RXFileUploadView upload = upload(life, uploads);
        // The video loses the connection once; the next attempt brings it through.
        upload.setUploadHandler(run -> {
            RXFileItem item = run.getItem();
            uploads.setFailureRate(item.getUserData() == FAILS_ONCE ? 1.0 : 0.0);
            item.setUserData(null);
            return uploads.upload(run);
        });
        upload.setMaxConcurrentUploads(3);
        upload.setReorderable(true);
        upload.setFolderDropEnabled(true);
        // A folder can hold any number of files.
        upload.setMaxFiles(MAX_BATCH_FILES);
        upload.setPrefHeight(500.0);
        upload.setMinHeight(500.0);
        HBox.setHgrow(upload, Priority.ALWAYS);
        life.whenShown(() -> uploadTrip(upload));

        HBox content = new HBox(20.0, upload, batchSummary(upload));
        content.setMaxWidth(CONTENT_MAX_WIDTH);
        SampleCard card = SampleCard.canvas(example("RXFileUploadView.batch.title"),
                example("RXFileUploadView.batch.hint"), content);
        upload.setDropTarget(card);
        return card;
    }

    private static void uploadTrip(RXFileUploadView upload) {
        RXFileItem video = new RXFileItem(new SampleFile("boat-trip.mp4", 12_400_000L, null));
        video.setUserData(FAILS_ONCE);
        upload.getItems().setAll(
                new RXFileItem(new SampleFile("lagoon-beach.png", 6_800_000L, "/images/scenery/1.png")),
                new RXFileItem(new SampleFile("maple-bridge.png", 9_400_000L, "/images/scenery/2.png")),
                video,
                new RXFileItem(new SampleFile("river-walk.png", 5_100_000L, "/images/scenery/3.png")),
                new RXFileItem(new SampleFile("cherry-blossoms.png", 8_200_000L, "/images/scenery/4.png")),
                new RXFileItem(new SampleFile("travel-notes.pdf", 2_300_000L, null)));
        upload.uploadAll();
    }

    private static Node batchSummary(RXFileUploadView upload) {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator();
        ring.getStyleClass().add("batch-ring");
        ring.setProgressStrokeWidth(9.0);
        ring.setTrackStrokeWidth(9.0);
        // Rounded down, so it reads 100% only once every file is uploaded.
        ring.setTextFactory(progress -> RXFormat.percent(Math.floor(Math.max(0.0, progress) * 100.0) / 100.0));
        // No file has reported any progress in the first moment; the ring stays at 0% then.
        ring.progressProperty().bind(Bindings.max(0.0, upload.progressProperty()));

        Label uploaded = text("", "copy-strong");
        Label uploading = text("", "copy-strong");
        Label failed = text("", "copy-strong");
        Runnable count = () -> {
            uploaded.setText(count(upload, RXFileItem.State.SUCCEEDED) + " / " + upload.getItems().size());
            uploading.setText(String.valueOf(count(upload, RXFileItem.State.UPLOADING)));
            failed.setText(String.valueOf(count(upload, RXFileItem.State.FAILED)));
        };
        upload.getItems().addListener((InvalidationListener) observable -> count.run());
        whenStateChanges(upload, item -> count.run());
        VBox counts = new VBox(8.0,
                countRow("done", ui("RXFileUploadView.uploaded"), uploaded),
                countRow("busy", ui("RXFileUploadView.uploading"), uploading),
                countRow("broken", ui("RXFileUploadView.failed"), failed));

        RXButton retry = solid(ui("RXFileUploadView.retryFailed"));
        retry.disableProperty().bind(upload.failedCountProperty().isEqualTo(0));
        retry.setOnAction(event -> {
            for (RXFileItem item : upload.getItems()) {
                if (item.getState() == RXFileItem.State.FAILED) {
                    upload.upload(item);
                }
            }
        });
        BooleanBinding busy = upload.checkingProperty().or(upload.uploadingProperty());
        RXButton stopOrRestart = plain("");
        stopOrRestart.textProperty().bind(Bindings.when(busy)
                .then(ui("RXFileUploadView.stop")).otherwise(ui("common.startOver")));
        stopOrRestart.setOnAction(event -> {
            if (busy.get()) {
                upload.cancelAll();
            } else {
                uploadTrip(upload);
            }
        });
        retry.setMaxWidth(Double.MAX_VALUE);
        stopOrRestart.setMaxWidth(Double.MAX_VALUE);

        // The buttons set the width, so no language cuts off their text; the note wraps.
        Label note = wrapped(ui("RXFileUploadView.simulated"), "muted", "centered");
        note.setPrefWidth(190.0);
        VBox summary = new VBox(18.0, ring, counts, spacer(), new VBox(8.0, retry, stopOrRestart), note);
        summary.getStyleClass().addAll("frame", "batch-summary");
        summary.setAlignment(Pos.TOP_CENTER);
        summary.setMinWidth(Region.USE_PREF_SIZE);
        return summary;
    }

    private static long count(RXFileUploadView upload, RXFileItem.State state) {
        return upload.getItems().stream().filter(item -> item.getState() == state).count();
    }

    private static Node countRow(String color, String name, Label number) {
        Region dot = new Region();
        dot.getStyleClass().addAll("count-dot", color);
        RXSizing.lockToPrefSize(dot);
        HBox row = new HBox(8.0, dot, text(name, "copy"), spacer(), number);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ==================== Local image preview ====================

    private static Node imagePreview() {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setMaxFiles(1);
        upload.setMaxFileSize(MAX_IMAGE_SIZE);
        upload.getAcceptedExtensions().addAll("png", "jpg", "jpeg");
        upload.setPromptText(ui("RXFileUploadView.chooseImage"));

        RXImagePane picture = new RXImagePane();
        picture.setImageFit(RXImageFit.COVER);
        picture.setImageRadius(8.0);
        picture.setPrefSize(DROP_WIDTH, DROP_HEIGHT);
        Label change = text(ui("RXFileUploadView.changePhoto"), "picture-hint");
        RXImagePane.setAlignment(change, Pos.BOTTOM_RIGHT);
        RXImagePane.setMargin(change, new Insets(10.0));
        picture.getOverlayChildren().add(change);
        // Without a picture the control shows its own drop area.
        upload.getItems().addListener((InvalidationListener) observable -> {
            boolean empty = upload.getItems().isEmpty();
            picture.setImage(empty ? null : image(upload.getItems().get(0).getFile(), DROP_WIDTH * 2.0));
            upload.setDropContent(empty ? null : picture);
        });
        upload.getItems().add(new RXFileItem(new SampleFile("maple-bridge.png", 940_000L, "/images/scenery/2.png")));
        // As tall without a picture as with one and its row.
        upload.setMinHeight(DROP_HEIGHT + 70.0);

        String formats = String.join(", ", upload.getAcceptedExtensions()).toUpperCase(Locale.ROOT);
        return column(upload, wrapped(ui("RXFileUploadView.imageLimits")
                .formatted(formats, RXFormat.fileSize(upload.getMaxFileSize())), "muted"));
    }

    // ==================== Avatar ====================

    private static Node avatar(SampleLifecycle life) {
        SimulatedUploads uploads = simulated();
        RXAvatar avatar = new RXAvatar();
        avatar.setImage(new Image(resource("/images/avatar.png")));
        avatar.setPrefSize(62.0, 62.0);
        Label status = wrapped(ui("RXFileUploadView.clickOrDropAPhoto"), "muted", "centered");
        // The whole profile takes the photo, so the avatar can be small.
        VBox profile = new VBox(6.0, avatar, text("Alex Lin", "headline"), status);
        VBox.setMargin(avatar, new Insets(0.0, 0.0, 6.0, 0.0));
        profile.getStyleClass().addAll("frame", "profile");
        profile.setAlignment(Pos.CENTER);
        profile.setPrefSize(DROP_WIDTH, DROP_HEIGHT);

        RXFileUploadView upload = upload(life, uploads);
        upload.setMaxFiles(1);
        upload.getAcceptedExtensions().addAll("png", "jpg", "jpeg", "bmp");
        upload.setDropContent(profile);
        upload.setFileListVisible(false);
        upload.setPromptText(ui("RXFileUploadView.changePhoto"));

        RXButton retry = plain(ui("common.retry"));
        retry.setVisible(false);
        retry.setOnAction(event -> upload.upload(upload.getItems().get(0)));
        whenStateChanges(upload, item -> showAvatarState(item, avatar, status, retry));
        return column(upload, footer(failureSwitch(uploads), retry));
    }

    private static void showAvatarState(RXFileItem item, RXAvatar avatar, Label status, Node retry) {
        retry.setVisible(item.getState() == RXFileItem.State.FAILED);
        switch (item.getState()) {
            case UPLOADING -> status.setText(ui("RXFileUploadView.uploadingPhoto"));
            case FAILED -> status.setText(ui("RXFileUploadView.photoNotChanged").formatted(item.getErrorMessage()));
            case SUCCEEDED -> {
                // Only now, so the avatar never shows a photo the server does not have.
                avatar.setImage(image(item.getFile(), 192.0));
                status.setText(ui("RXFileUploadView.photoChanged"));
            }
            default -> status.setText(ui("RXFileUploadView.clickOrDropAPhoto"));
        }
    }

    // ==================== Form ====================

    private static Node form(SampleLifecycle life) {
        SimulatedUploads uploads = simulated();
        RXFileUploadView upload = upload(life, uploads);
        upload.setAutoUpload(false);
        // Attachments the server has already, known to it by their result, and one to upload.
        upload.getItems().addAll(
                RXFileItem.uploaded("contract-2026.pdf", 482_000L, "doc-1"),
                RXFileItem.uploaded("floor-plan.png", 1_240_000L, "doc-2"),
                new RXFileItem(new SampleFile("garden-path.png", 5_100_000L, "/images/scenery/3.png")));
        upload.setMinHeight(300.0);

        RXValidator validator = new RXValidator();
        RXCheck attachments = validator.check(upload.getItems())
                .errorIf(() -> upload.getItems().isEmpty(), ui("RXFileUploadView.attachAtLeastOneFile"));
        Label problem = text("", "error-text");
        RXValidationFeedback feedback = new RXValidationFeedback().show(attachments, upload, problem);

        RXTaskButton submit = new RXTaskButton(ui("RXFileUploadView.submit"));
        submit.getStyleClass().add("solid");
        submit.setPendingText(ui("RXFileUploadView.submitting"));
        submit.setSucceededText(ui("RXFileUploadView.submitted"));
        submit.setFailedText(ui("RXFileUploadView.notSubmitted"));
        submit.setCancellable(false);
        submit.setOnAction(event -> {
            if (validator.validate()) {
                submit.track(upload.uploadAll().thenCompose(uploaded -> {
                    // Checked again: the user may have removed the last file meanwhile.
                    if (!validator.validate()) {
                        return CompletableFuture.failedStage(new IllegalStateException("No attachment left"));
                    }
                    return save(upload.getItems().stream().map(RXFileItem::getResult).toList());
                }));
            } else {
                feedback.focusFirstBlocking(validator);
            }
        });

        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });

        TextArea details = new TextArea(ui("RXFileUploadView.requestDetails"));
        details.setWrapText(true);
        details.setPrefRowCount(5);
        VBox.setVgrow(details, Priority.ALWAYS);
        VBox.setVgrow(upload, Priority.ALWAYS);
        VBox request = new VBox(6.0,
                text(ui("RXFileUploadView.subject"), "copy-strong"),
                new TextField(ui("RXFileUploadView.requestSubject")),
                text(ui("common.details"), "copy-strong"), details);
        VBox.setMargin(request.getChildren().get(2), new Insets(8.0, 0.0, 0.0, 0.0));
        VBox files = new VBox(6.0, text(ui("RXFileUploadView.attachments"), "copy-strong"), upload, problem);

        RXRow fields = new RXRow();
        fields.setHgap(24.0);
        fields.setVgap(16.0);
        fields.setAlign(RXRow.Align.STRETCH);
        for (Node part : List.of(request, files)) {
            RXCol col = new RXCol(part);
            col.setXs(RXColSpec.of(24));
            col.setSm(RXColSpec.of(12));
            fields.getChildren().add(col);
        }
        VBox form = new VBox(16.0, fields, new Separator(), footer(failureSwitch(uploads), submit));
        form.setMaxWidth(CONTENT_MAX_WIDTH);
        return form;
    }

    // Pretends to save the form with the ids of its attachments.
    private static CompletionStage<Void> save(List<Object> attachmentIds) {
        return CompletableFuture.runAsync(() -> {
        }, CompletableFuture.delayedExecutor(SAVE_MILLIS, TimeUnit.MILLISECONDS));
    }

    // ==================== Helpers ====================

    private static SimulatedUploads simulated() {
        return new SimulatedUploads(ui("RXFileUploadView.theConnectionWasLost"));
    }

    // An upload goes on when its control leaves the scene, so the page ends it.
    private static RXFileUploadView upload(SampleLifecycle life, SimulatedUploads uploads) {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setUploadHandler(uploads::upload);
        life.whenHidden(upload::cancelAll);
        return upload;
    }

    // Runs the action when the state of a file in the list changes.
    private static void whenStateChanges(RXFileUploadView upload, Consumer<RXFileItem> action) {
        upload.getItems().addListener((ListChangeListener<RXFileItem>) change -> {
            while (change.next()) {
                for (RXFileItem item : change.getAddedSubList()) {
                    item.stateProperty().addListener((observable, oldState, newState) -> {
                        // Another file may have replaced this one.
                        if (upload.getItems().contains(item)) {
                            action.accept(item);
                        }
                    });
                }
            }
        });
    }

    private static Node failureSwitch(SimulatedUploads uploads) {
        CheckBox fail = new CheckBox(ui("RXFileUploadView.letUploadsFail"));
        fail.selectedProperty().addListener((observable, oldValue, newValue) ->
                uploads.setFailureRate(newValue ? 1.0 : 0.0));
        return fail;
    }

    private static Node footer(Node start, Node end) {
        HBox footer = new HBox(12.0, start, spacer(), end);
        footer.setAlignment(Pos.CENTER_LEFT);
        return footer;
    }

    private static VBox column(Node... children) {
        VBox column = new VBox(12.0, children);
        column.setPrefWidth(DROP_WIDTH);
        column.setMaxWidth(DROP_WIDTH);
        return column;
    }

    private static Image image(File file, double size) {
        return new Image(file.toURI().toString(), size, size, true, true, true);
    }

    private static String resource(String path) {
        return RXFileUploadViewSamples.class.getResource(path).toExternalForm();
    }

    /**
     * A file that is not on the disk, so the samples have something to upload: a name, a
     * size and, for a picture, an image of the samples to show.
     */
    private static final class SampleFile extends File {

        private static final long serialVersionUID = 1L;

        private final long size;
        private final String picture;

        SampleFile(String name, long size, String picture) {
            super(name);
            this.size = size;
            this.picture = picture;
        }

        @Override
        public boolean isFile() {
            return true;
        }

        @Override
        public long length() {
            return size;
        }

        @Override
        public URI toURI() {
            return picture == null ? super.toURI() : URI.create(resource(picture));
        }
    }
}
