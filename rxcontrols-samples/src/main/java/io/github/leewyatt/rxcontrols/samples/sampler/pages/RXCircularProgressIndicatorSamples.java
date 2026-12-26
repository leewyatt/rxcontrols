package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXCircularProgressIndicator page: a file upload list, activity rings with icons,
 * a storage meter that changes color, tracks wider and narrower than the arc,
 * indeterminate spinners in three sizes and a counter-clockwise resend countdown.
 */
public final class RXCircularProgressIndicatorSamples {

    private static final int RESEND_SECONDS = 30;

    private RXCircularProgressIndicatorSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXCircularProgressIndicator.description"),
                List.of(example("RXCircularProgressIndicator.usage1"),
                        example("RXCircularProgressIndicator.usage2")),
                List.of(
                        SampleCard.large(example("RXCircularProgressIndicator.fileUpload.title"),
                                example("RXCircularProgressIndicator.fileUpload.hint"),
                                uploads()),
                        SampleCard.large(example("RXCircularProgressIndicator.activityRings.title"),
                                example("RXCircularProgressIndicator.activityRings.hint"),
                                goals()),
                        SampleCard.large(example("RXCircularProgressIndicator.storage.title"),
                                example("RXCircularProgressIndicator.storage.hint"),
                                storage()),
                        SampleCard.large(example("RXCircularProgressIndicator.trackAndArcWidths.title"),
                                example("RXCircularProgressIndicator.trackAndArcWidths.hint"),
                                widths()),
                        SampleCard.large(example("RXCircularProgressIndicator.indeterminate.title"),
                                example("RXCircularProgressIndicator.indeterminate.hint"),
                                spinners()),
                        SampleCard.large(example("RXCircularProgressIndicator.resendCountdown.title"),
                                example("RXCircularProgressIndicator.resendCountdown.hint"),
                                countdown())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== File upload ====================

    private static Node uploads() {
        List<RXCircularProgressIndicator> rings = new ArrayList<>();
        VBox list = new VBox(0.0,
                fileRow("holiday-video.mp4", 84, 1.0, rings),
                fileRow("site-photos.zip", 36, 0.64, rings),
                fileRow("contract.pdf", 2, 0.0, rings));
        list.getStyleClass().add("sample-panel");
        list.setPrefWidth(380.0);
        list.setMaxWidth(Region.USE_PREF_SIZE);

        RXButton upload = solid(ui("RXCircularProgressIndicator.uploadAll"), "teal");
        upload.setGraphic(icon("upload-icon"));
        upload.setOnAction(event -> {
            Timeline timeline = new Timeline();
            for (int i = 0; i < rings.size(); i++) {
                RXCircularProgressIndicator ring = rings.get(i);
                ring.setProgress(0.0);
                timeline.getKeyFrames().add(new KeyFrame(Duration.seconds(1.4 + i * 0.9),
                        new KeyValue(ring.progressProperty(), 1.0, Interpolator.EASE_OUT)));
            }
            upload.setDisable(true);
            timeline.setOnFinished(done -> upload.setDisable(false));
            timeline.play();
        });
        VBox box = new VBox(16.0, list, upload);
        FocusHandOff.onDisable(upload, box);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node fileRow(String name, int megabytes, double progress, List<RXCircularProgressIndicator> rings) {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(progress);
        ring.setPrefSize(28.0, 28.0);
        ring.setTrackStrokeWidth(3.0);
        ring.setProgressStrokeWidth(3.0);
        ring.setProgressTransitionDuration(Duration.ZERO);
        ring.setTextFactory(value -> "");
        rings.add(ring);

        Label state = text("", "muted");
        state.textProperty().bind(Bindings.createStringBinding(() -> {
            double value = ring.getProgress();
            if (value >= 1.0) {
                return ui("common.done");
            }
            return value <= 0.0 ? ui("RXCircularProgressIndicator.waiting")
                    : ui("RXCircularProgressIndicator.percent").formatted(Math.round(value * 100));
        }, ring.progressProperty()));
        state.setMinWidth(54.0);
        state.setAlignment(Pos.CENTER_RIGHT);

        VBox names = new VBox(2.0, text(name, "copy"),
                text(ui("RXCircularProgressIndicator.megabytes").formatted(megabytes), "muted"));
        HBox row = new HBox(12.0, icon("file-icon"), names, spacer(), state, ring);
        row.getStyleClass().add("panel-row");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ==================== Activity rings ====================

    private static Node goals() {
        HBox row = new HBox(30.0,
                goal("walk-icon", ui("RXCircularProgressIndicator.steps"), ui("RXCircularProgressIndicator.7240Of10000"), 0.72, "rose"),
                goal("drop-icon", ui("RXCircularProgressIndicator.water"), ui("RXCircularProgressIndicator.12Of2L"), 0.6, "sky"),
                goal("moon-icon", ui("RXCircularProgressIndicator.sleep"), ui("RXCircularProgressIndicator.7HOf8H"), 0.88, "violet"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node goal(String iconClass, String name, String detail, double progress, String color) {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(progress);
        ring.getStyleClass().addAll(color, "large-text");
        ring.setPrefSize(96.0, 96.0);
        ring.setTrackStrokeWidth(9.0);
        ring.setProgressStrokeWidth(9.0);
        ring.setGraphic(icon(iconClass));
        VBox box = new VBox(4.0, ring, text(name, "copy"), text(detail, "muted"));
        box.setAlignment(Pos.CENTER);
        VBox.setMargin(ring, new Insets(0, 0, 6.0, 0));
        return box;
    }

    // ==================== Storage ====================

    private static Node storage() {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(0.68);
        ring.getStyleClass().addAll("amber", "large-text");
        ring.setPrefSize(132.0, 132.0);
        ring.setTrackStrokeWidth(12.0);
        ring.setProgressStrokeWidth(12.0);
        ring.setProgressTransitionDuration(Duration.millis(600.0));
        ring.setTextFactory(value -> ui("RXCircularProgressIndicator.gigabytes").formatted(Math.round(value * 100)));
        ring.progressProperty().addListener((obs, oldValue, newValue) -> {
            boolean full = newValue.doubleValue() > 0.9;
            ring.getStyleClass().removeAll("amber", "rose");
            ring.getStyleClass().add(full ? "rose" : "amber");
        });

        Label used = text("", "copy");
        used.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXCircularProgressIndicator.gbOf100GbUsed").formatted(Math.round(ring.getProgress() * 100)),
                ring.progressProperty()));
        RXButton add = plain(ui("RXCircularProgressIndicator.addVideos"));
        add.setOnAction(event -> ring.setProgress(Math.min(0.97, ring.getProgress() + 0.12)));
        RXButton clean = plain(ui("RXCircularProgressIndicator.freeUpSpace"));
        clean.setOnAction(event -> ring.setProgress(Math.max(0.2, ring.getProgress() - 0.25)));
        RXFlowPane actions = new RXFlowPane(8.0, 8.0, add, clean);
        actions.setPrefWrapLength(250.0);
        VBox side = new VBox(10.0, text(ui("RXCircularProgressIndicator.cloudStorage"), "headline"), used, actions);
        side.setAlignment(Pos.CENTER_LEFT);

        HBox row = new HBox(28.0, ring, side);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    // ==================== Track and arc widths ====================

    private static Node widths() {
        HBox row = new HBox(36.0,
                widthRing(0.62, "teal", "wide-track", ui("RXCircularProgressIndicator.track14Arc6")),
                widthRing(0.45, "indigo", "thin-track", ui("RXCircularProgressIndicator.track2Arc10")),
                widthRing(0.8, "pink", "hairline-track", ui("RXCircularProgressIndicator.track1FlatEnds")));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    // The widths and the line cap come from the style class alone.
    private static Node widthRing(double progress, String color, String styleClass, String caption) {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(progress);
        ring.getStyleClass().addAll(color, styleClass, "large-text");
        ring.setPrefSize(96.0, 96.0);
        Label label = text(caption, "muted");
        label.setWrapText(true);
        label.setTextAlignment(TextAlignment.CENTER);
        VBox box = new VBox(10.0, ring, label);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Indeterminate ====================

    private static Node spinners() {
        HBox row = new HBox(40.0,
                spinner(24.0, 3.0, "teal", "24 px"),
                spinner(40.0, 4.0, "indigo", "40 px"),
                spinner(64.0, 6.0, "pink", "64 px"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node spinner(double size, double stroke, String color, String caption) {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator();
        ring.getStyleClass().add(color);
        ring.setPrefSize(size, size);
        ring.setTrackStrokeWidth(stroke);
        ring.setProgressStrokeWidth(stroke);
        VBox box = new VBox(10.0, ring, text(caption, "muted"));
        box.setAlignment(Pos.BOTTOM_CENTER);
        return box;
    }

    // ==================== Resend countdown ====================

    private static Node countdown() {
        RXCircularProgressIndicator ring = new RXCircularProgressIndicator(0.0);
        ring.getStyleClass().add("orange");
        ring.setPrefSize(60.0, 60.0);
        ring.setClockwise(false);
        ring.setProgressTransitionDuration(Duration.ZERO);
        ring.setTextFactory(value -> value <= 0.0 ? ui("RXCircularProgressIndicator.ready")
                : ui("RXCircularProgressIndicator.s").formatted((int) Math.ceil(value * RESEND_SECONDS)));

        TextField code = new TextField();
        code.setPromptText(ui("RXCircularProgressIndicator.6DigitCode"));
        code.setPrefColumnCount(10);
        RXButton resend = plain(ui("RXCircularProgressIndicator.resendCode"));
        FocusHandOff.onDisable(resend, code);
        resend.setOnAction(event -> {
            resend.setDisable(true);
            Timeline timeline = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(ring.progressProperty(), 1.0)),
                    new KeyFrame(Duration.seconds(RESEND_SECONDS),
                            new KeyValue(ring.progressProperty(), 0.0, Interpolator.LINEAR)));
            timeline.setOnFinished(done -> resend.setDisable(false));
            timeline.play();
        });
        HBox actions = new HBox(10.0, code, resend);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox texts = new VBox(8.0, text(ui("RXCircularProgressIndicator.checkYourEmail"), "headline"),
                text(ui("RXCircularProgressIndicator.codeSentTo").formatted(SampleAuthor.EMAIL), "muted"), actions);

        HBox row = new HBox(22.0, ring, texts);
        row.setAlignment(Pos.CENTER);
        return row;
    }
}
