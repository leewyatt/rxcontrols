package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXSeekBar;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXSeekBar page: a video player with buffering and a time preview, a compact music
 * player, buffered against played progress, chapter names in the preview bubble and
 * colored bars.
 */
public final class RXSeekBarSamples {

    private static final double VIDEO_SECONDS = 754.0;
    private static final double SONG_SECONDS = 214.0;

    private RXSeekBarSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXSeekBar.description"),
                List.of(example("RXSeekBar.usage1"),
                        example("RXSeekBar.usage2")),
                List.of(
                        SampleCard.wide(example("RXSeekBar.videoPlayer.title"),
                                example("RXSeekBar.videoPlayer.hint"),
                                videoPlayer(life)),
                        SampleCard.large(example("RXSeekBar.musicPlayer.title"),
                                example("RXSeekBar.musicPlayer.hint"),
                                musicPlayer()),
                        SampleCard.large(example("RXSeekBar.bufferedProgress.title"),
                                example("RXSeekBar.bufferedProgress.hint"),
                                buffering()),
                        SampleCard.large(example("RXSeekBar.chapterPreview.title"),
                                example("RXSeekBar.chapterPreview.hint"),
                                chapters()),
                        SampleCard.large(example("RXSeekBar.colors.title"),
                                example("RXSeekBar.colors.hint"),
                                colors())),
                SelectionIcons.STYLESHEET);
    }

    private static Node videoPlayer(SampleLifecycle life) {
        final double radius = 12.0;
        RXImageView frame = new RXImageView(SampleImages.scenery(2));
        frame.setPrefSize(520.0, 240.0);
        frame.setImageRadius(radius);
        FallingLeaves leaves = new FallingLeaves(8, radius);

        RXSeekBar seek = new RXSeekBar(0.18);
        seek.setSecondaryProgress(0.42);
        seek.setIndicatorTextFactory(p -> time(p * VIDEO_SECONDS));
        HBox.setHgrow(seek, Priority.ALWAYS);

        Label elapsed = text("", "player-time");
        elapsed.textProperty().bind(Bindings.createStringBinding(
                () -> time(seek.getProgress() * VIDEO_SECONDS) + " / " + time(VIDEO_SECONDS),
                seek.progressProperty()));
        elapsed.setMinWidth(Region.USE_PREF_SIZE);

        Region glyph = icon("play-icon");
        glyph.setMouseTransparent(true);
        StackPane play = new StackPane(glyph);
        play.getStyleClass().add("icon-button");

        Timeline playback = new Timeline();
        playback.setCycleCount(Animation.INDEFINITE);
        Runnable pause = () -> {
            playback.pause();
            leaves.pause();
            showIcon(glyph, "play-icon");
        };
        playback.getKeyFrames().add(new KeyFrame(Duration.millis(250.0), event -> {
            if (!seek.isSeeking()) {
                seek.setProgress(Math.min(1.0, seek.getProgress() + 0.25 / VIDEO_SECONDS * 4.0));
            }
            seek.setSecondaryProgress(Math.min(1.0, Math.max(seek.getSecondaryProgress(),
                    seek.getProgress()) + 0.002));
            if (seek.getProgress() >= 1.0) {
                pause.run();
            }
        }));
        play.setOnMouseClicked(event -> {
            if (playback.getStatus() == Animation.Status.RUNNING) {
                pause.run();
                return;
            }
            if (seek.getProgress() >= 1.0) {
                seek.setProgress(0.0);
            }
            playback.play();
            leaves.play();
            showIcon(glyph, "pause-icon");
        });
        life.whenHidden(pause);

        HBox controls = new HBox(12.0, play, seek, elapsed);
        controls.getStyleClass().add("player-controls");
        controls.setAlignment(Pos.CENTER_LEFT);
        StackPane.setAlignment(controls, Pos.BOTTOM_CENTER);
        controls.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane player = new StackPane(frame, leaves, controls);
        player.getStyleClass().add("video-player");
        player.setMaxWidth(Region.USE_PREF_SIZE);
        return player;
    }

    private static void showIcon(Region glyph, String iconClass) {
        glyph.getStyleClass().removeAll("play-icon", "pause-icon");
        glyph.getStyleClass().add(iconClass);
    }

    private static Node musicPlayer() {
        RXSeekBar seek = new RXSeekBar(0.37);
        seek.getStyleClass().add("pink");
        Label elapsed = text("", "value");
        elapsed.textProperty().bind(Bindings.createStringBinding(
                () -> time(seek.getProgress() * SONG_SECONDS), seek.progressProperty()));
        Label remaining = text("", "value");
        remaining.textProperty().bind(Bindings.createStringBinding(
                () -> "-" + time((1.0 - seek.getProgress()) * SONG_SECONDS), seek.progressProperty()));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox times = new HBox(elapsed, spacer, remaining);

        Region cover = new Region();
        cover.getStyleClass().add("album-cover");
        VBox titles = new VBox(2.0, text("Paper Lanterns", "body"), text("The Quiet Hours", "hint"));
        HBox head = new HBox(12.0, cover, titles);
        head.setAlignment(Pos.CENTER_LEFT);

        HBox buttons = new HBox(18.0, transport("previous-icon"), transport("pause-icon"), transport("next-icon"));
        buttons.setAlignment(Pos.CENTER);

        VBox player = new VBox(10.0, head, new VBox(4.0, seek, times), buttons);
        player.getStyleClass().add("form-panel");
        player.setPrefWidth(300.0);
        player.setMaxWidth(Region.USE_PREF_SIZE);
        return player;
    }

    private static Node transport(String iconClass) {
        Region glyph = icon(iconClass);
        glyph.setMouseTransparent(true);
        StackPane button = new StackPane(glyph);
        button.getStyleClass().add("icon-button");
        return button;
    }

    private static Node buffering() {
        RXSeekBar loading = new RXSeekBar(0.2);
        loading.setSecondaryProgress(0.35);
        RXSeekBar ahead = new RXSeekBar(0.75);
        ahead.setSecondaryProgress(0.5);
        VBox box = new VBox(8.0,
                text(ui("RXSeekBar.played20Loaded35"), "hint"), loading,
                text(ui("RXSeekBar.jumpedTo75Loaded50"), "hint"), ahead);
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node chapters() {
        String[] chaptersData = {ui("common.intro"), ui("common.gettingStarted"), ui("RXSeekBar.layouts"),
                ui("common.styling"), ui("common.wrapUp")};
        RXSeekBar seek = new RXSeekBar(0.3);
        seek.setSecondaryProgress(0.6);
        seek.setIndicatorTextFactory(p -> chaptersData[Math.min(chaptersData.length - 1, (int) (p * chaptersData.length))]);
        seek.getStyleClass().add("teal");
        Label current = text("", "body");
        current.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXSeekBar.now").formatted(chaptersData[Math.min(chaptersData.length - 1,
                        (int) (seek.getProgress() * chaptersData.length))]),
                seek.progressProperty()));
        VBox box = new VBox(10.0, current, seek, text(ui("RXSeekBar.hoverTheBarToSeeEach"), "hint"));
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node colors() {
        VBox box = new VBox(6.0,
                text(ui("RXSeekBar.podcast"), "hint"), colored("orange", 0.25),
                text(ui("RXSeekBar.audiobook"), "hint"), colored("sky", 0.5),
                text(ui("RXSeekBar.lecture"), "hint"), colored("violet", 0.8));
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXSeekBar colored(String color, double progress) {
        RXSeekBar seek = new RXSeekBar(progress);
        seek.setSecondaryProgress(Math.min(1.0, progress + 0.2));
        seek.getStyleClass().add(color);
        return seek;
    }

    private static String time(double seconds) {
        long total = Math.round(seconds);
        return String.format("%d:%02d", total / 60, total % 60);
    }
}
