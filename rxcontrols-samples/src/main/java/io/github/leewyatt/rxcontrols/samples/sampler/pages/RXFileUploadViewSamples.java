package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.samples.support.SimulatedUploads;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXFileUploadView page: a single file the application only takes, an avatar that
 * changes once its upload is over, the attachments of a form that uploads when it is
 * submitted, and a batch upload onto the whole card that also takes folders, lets the
 * files be sorted and has one progress bar for all of them. Every upload is simulated: no file leaves the computer, and only pictures
 * are read, to show them.
 */
public final class RXFileUploadViewSamples {

    private static final double FORM_WIDTH = 380.0;
    private static final double LIST_HEIGHT = 420.0;
    private static final long MAX_IMPORT_SIZE = 10_000_000L;
    private static final long SAVE_MILLIS = 700L;
    private static final int MAX_BATCH_FILES = 500;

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
                        SampleCard.medium(example("RXFileUploadView.singleFile.title"),
                                example("RXFileUploadView.singleFile.hint"),
                                singleFile()),
                        SampleCard.medium(example("RXFileUploadView.avatar.title"),
                                example("RXFileUploadView.avatar.hint"),
                                avatar(life)),
                        SampleCard.large(example("RXFileUploadView.form.title"),
                                example("RXFileUploadView.form.hint"),
                                form(life)),
                        batch(life)),
                NavKit.STYLESHEET);
    }

    // ==================== Single file ====================

    // Without an upload handler the control only takes the file; what to do with it is
    // up to the application.
    private static Node singleFile() {
        RXFileUploadView upload = new RXFileUploadView();
        upload.setMaxFiles(1);
        upload.setMaxFileSize(MAX_IMPORT_SIZE);
        upload.getAcceptedExtensions().add("csv");

        Label chosen = wrapped(ui("RXFileUploadView.noFileYet"), "copy");
        upload.getItems().addListener((InvalidationListener) observable -> {
            if (upload.getItems().isEmpty()) {
                chosen.setText(ui("RXFileUploadView.noFileYet"));
            } else {
                RXFileItem item = upload.getItems().get(0);
                chosen.setText(ui("RXFileUploadView.readyToImport")
                        .formatted(item.getName(), RXFormat.fileSize(item.getSize())));
            }
        });
        return column(300.0, upload, chosen, wrapped(ui("RXFileUploadView.theFileIsNotReadOrSent"), "muted"));
    }

    // ==================== Avatar ====================

    private static Node avatar(SampleLifecycle life) {
        SimulatedUploads uploads = simulated();
        RXAvatar avatar = new RXAvatar();
        avatar.setText("AL");
        avatar.setPrefSize(96.0, 96.0);

        RXFileUploadView upload = upload(life, uploads);
        upload.setMaxFiles(1);
        upload.getAcceptedExtensions().addAll("png", "jpg", "jpeg", "bmp");
        upload.setDropContent(avatar);
        upload.setFileListVisible(false);
        upload.setPromptText(ui("RXFileUploadView.changePhoto"));

        Label status = wrapped(ui("RXFileUploadView.clickOrDropAPhoto"), "copy");
        RXButton retry = plain(ui("common.retry"));
        retry.managedProperty().bind(retry.visibleProperty());
        retry.setVisible(false);
        retry.setOnAction(event -> upload.upload(upload.getItems().get(0)));
        upload.getItems().addListener((ListChangeListener<RXFileItem>) change -> {
            while (change.next()) {
                for (RXFileItem item : change.getAddedSubList()) {
                    item.stateProperty().addListener((observable, oldState, newState) -> {
                        // A newer photo may have replaced this one.
                        if (upload.getItems().contains(item)) {
                            showAvatarState(item, avatar, status, retry);
                        }
                    });
                }
            }
        });
        HBox feedback = new HBox(8.0, status, retry);
        feedback.setAlignment(Pos.CENTER);
        VBox column = column(300.0, upload, feedback, failureSwitch(uploads),
                note("centered"));
        column.setAlignment(Pos.CENTER);
        return column;
    }

    private static void showAvatarState(RXFileItem item, RXAvatar avatar, Label status, Node retry) {
        retry.setVisible(item.getState() == RXFileItem.State.FAILED);
        switch (item.getState()) {
            case UPLOADING -> status.setText(ui("RXFileUploadView.uploadingPhoto"));
            case FAILED -> status.setText(ui("RXFileUploadView.photoNotChanged").formatted(item.getErrorMessage()));
            case SUCCEEDED -> {
                // Only now, so the avatar never shows a photo the server does not have.
                avatar.setImage(new Image(item.getFile().toURI().toString(), 192.0, 192.0, true, true, true));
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
        // Attachments the server has already; the result is what it knows them by.
        upload.getItems().addAll(
                RXFileItem.uploaded("contract-2026.pdf", 482_000L, "doc-1"),
                RXFileItem.uploaded("floor-plan.png", 1_240_000L, "doc-2"));

        RXValidator validator = new RXValidator();
        RXCheck attachments = validator.check(upload.getItems())
                .errorIf(() -> upload.getItems().isEmpty(), ui("RXFileUploadView.attachAtLeastOneFile"));
        Label problem = new Label();
        RXValidationFeedback feedback = new RXValidationFeedback().show(attachments, upload, problem);

        RXTaskButton submit = new RXTaskButton(ui("RXFileUploadView.submit"));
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
        VBox form = column(FORM_WIDTH, upload, problem, submit, failureSwitch(uploads), note());
        form.setMinHeight(LIST_HEIGHT);
        VBox.setVgrow(upload, Priority.ALWAYS);
        return form;
    }

    // Pretends to save the form with the ids of its attachments.
    private static CompletionStage<Void> save(List<Object> attachmentIds) {
        return CompletableFuture.runAsync(() -> {
        }, CompletableFuture.delayedExecutor(SAVE_MILLIS, TimeUnit.MILLISECONDS));
    }

    // ==================== Batch ====================

    private static SampleCard batch(SampleLifecycle life) {
        SimulatedUploads uploads = simulated();
        uploads.setFailureRate(0.3);
        RXFileUploadView upload = upload(life, uploads);
        upload.setMaxConcurrentUploads(3);
        upload.setReorderable(true);
        upload.setFolderDropEnabled(true);
        // A folder can hold any number of files.
        upload.setMaxFiles(MAX_BATCH_FILES);
        upload.setMinHeight(LIST_HEIGHT);

        ProgressBar total = new ProgressBar();
        total.setMaxWidth(Double.MAX_VALUE);
        total.progressProperty().bind(upload.progressProperty());
        HBox.setHgrow(total, Priority.ALWAYS);
        Label percent = text("", "copy");
        // Rounded down, so it reads 100% only once every file is uploaded.
        percent.textProperty().bind(Bindings.createStringBinding(
                () -> RXFormat.percent(Math.floor(Math.max(0.0, upload.getProgress()) * 100.0) / 100.0),
                upload.progressProperty()));

        RXButton retry = plain(ui("RXFileUploadView.retryFailed"));
        retry.disableProperty().bind(upload.failedCountProperty().isEqualTo(0));
        retry.setOnAction(event -> {
            for (RXFileItem item : upload.getItems()) {
                if (item.getState() == RXFileItem.State.FAILED) {
                    upload.upload(item);
                }
            }
        });
        RXButton stop = plain(ui("RXFileUploadView.stop"));
        stop.disableProperty().bind(upload.checkingProperty().or(upload.uploadingProperty()).not());
        stop.setOnAction(event -> upload.cancelAll());
        HBox bar = new HBox(12.0, total, percent);
        bar.setAlignment(Pos.CENTER_LEFT);

        SampleCard card = SampleCard.large(example("RXFileUploadView.batch.title"),
                example("RXFileUploadView.batch.hint"), column(480.0, upload, bar, new HBox(8.0, retry, stop), note()));
        upload.setDropTarget(card);
        return card;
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

    private static Node failureSwitch(SimulatedUploads uploads) {
        RXCheckBox fail = new RXCheckBox(ui("RXFileUploadView.letUploadsFail"));
        fail.selectedProperty().addListener((observable, oldValue, newValue) ->
                uploads.setFailureRate(newValue ? 1.0 : 0.0));
        return fail;
    }

    private static Label note(String... styleClasses) {
        Label note = wrapped(ui("RXFileUploadView.simulated"), "muted");
        note.getStyleClass().addAll(styleClasses);
        return note;
    }

    private static VBox column(double width, Node... children) {
        VBox column = new VBox(12.0, children);
        column.setPrefWidth(width);
        column.setMaxWidth(width);
        return column;
    }
}
