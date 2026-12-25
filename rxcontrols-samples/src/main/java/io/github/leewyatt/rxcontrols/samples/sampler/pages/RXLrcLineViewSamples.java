package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXLrcLineView;
import io.github.leewyatt.rxcontrols.animation.page.AnimBounce;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimFlip;
import io.github.leewyatt.rxcontrols.animation.page.AnimGaussianBlur;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.lrc.LrcLine;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.LYRICS;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.SONG_ARTIST;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.SONG_LENGTH;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.SONG_TITLE;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.iconButton;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.setIcon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleImages.scenery;

/**
 * The RXLrcLineView page: a now-playing bar with one line of lyrics, the same lyrics
 * with four transitions, a desktop lyric and the placeholder for an instrumental. A
 * pretend clock plays the song, since the sampler plays no audio.
 */
public final class RXLrcLineViewSamples {

    private RXLrcLineViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXLrcLineView.description"),
                List.of(example("RXLrcLineView.usage1"),
                        example("RXLrcLineView.usage2")),
                List.of(
                        SampleCard.wide(example("RXLrcLineView.nowPlaying.title"),
                                example("RXLrcLineView.nowPlaying.hint"),
                                nowPlaying(life)),
                        SampleCard.wide(example("RXLrcLineView.transitions.title"),
                                example("RXLrcLineView.transitions.hint"),
                                transitions(life)),
                        SampleCard.large(example("RXLrcLineView.desktopLyric.title"),
                                example("RXLrcLineView.desktopLyric.hint"),
                                desktop(life)),
                        SampleCard.large(example("RXLrcLineView.instrumental.title"),
                                example("RXLrcLineView.instrumental.hint"),
                                instrumental())),
                MediaKit.STYLESHEET);
    }

    // ==================== Now playing ====================

    private static Node nowPlaying(SampleLifecycle life) {
        RXLrcLineView line = lineView(new AnimSlide(Orientation.VERTICAL));
        line.setPrefHeight(28.0);
        line.setMaxWidth(Double.MAX_VALUE);
        PlaybackClock clock = new PlaybackClock(SONG_LENGTH).attach(life, false);
        clock.seek(Duration.seconds(13.0));
        line.currentTimeProperty().bind(clock.timeProperty());

        RXAvatar cover = new RXAvatar(scenery(2));
        cover.setShapeType(RXAvatar.ShapeType.SQUARE);
        cover.setArcWidth(8.0);
        cover.setArcHeight(8.0);
        cover.setPrefSize(48.0, 48.0);

        VBox middle = new VBox(2.0, text(SONG_TITLE + "  ·  " + SONG_ARTIST, "muted"), line);
        HBox.setHgrow(middle, Priority.ALWAYS);

        StackPane play = iconButton("play-icon");
        play.getStyleClass().add("round-button");
        play.setOnMouseClicked(event -> clock.toggle());
        clock.playingProperty().addListener((obs, was, playing) ->
                setIcon(play, playing ? "play-icon" : "pause-icon", playing ? "pause-icon" : "play-icon"));

        StackPane previous = iconButton("previous-icon");
        previous.setOnMouseClicked(event -> jump(line, clock, -1));
        StackPane next = iconButton("next-icon");
        next.setOnMouseClicked(event -> jump(line, clock, 1));

        HBox bar = new HBox(14.0, cover, middle, previous, play, next);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().addAll("panel", "now-playing");
        bar.setPrefWidth(560.0);
        bar.setMaxWidth(Region.USE_PREF_SIZE);
        return bar;
    }

    private static void jump(RXLrcLineView line, PlaybackClock clock, int step) {
        List<LrcLine> lines = line.getDocument().lines();
        int index = Math.max(0, Math.min(lines.size() - 1, line.getCurrentLineIndex() + step));
        clock.seek(lines.get(index).time());
    }

    // ==================== Transitions ====================

    private static Node transitions(SampleLifecycle life) {
        GridPane grid = new GridPane();
        grid.setHgap(18.0);
        grid.setVgap(12.0);
        grid.setAlignment(Pos.CENTER);
        PlaybackClock clock = new PlaybackClock(SONG_LENGTH);
        clock.seek(Duration.seconds(3.0));
        addRow(grid, 0, "AnimFade", new AnimFade(), clock);
        addRow(grid, 1, ui("RXLrcLineView.animslideVertical"), new AnimSlide(Orientation.VERTICAL), clock);
        addRow(grid, 2, ui("RXLrcLineView.animbounceVertical"), new AnimBounce(Orientation.VERTICAL), clock);
        addRow(grid, 3, ui("RXLrcLineView.animflipVertical"), new AnimFlip(Orientation.VERTICAL), clock);
        clock.attach(life, true);
        return grid;
    }

    private static void addRow(GridPane grid, int row, String name, PageAnimation animation, PlaybackClock clock) {
        RXLrcLineView line = lineView(animation);
        line.setPrefSize(340.0, 30.0);
        line.getStyleClass().add("boxed");
        line.currentTimeProperty().bind(clock.timeProperty());
        grid.add(text(name, "code"), 0, row);
        grid.add(line, 1, row);
    }

    // ==================== Desktop lyric ====================

    private static Node desktop(SampleLifecycle life) {
        RXLrcLineView line = lineView(new AnimGaussianBlur());
        line.getStyleClass().add("desktop");
        line.setPrefSize(400.0, 40.0);
        PlaybackClock clock = new PlaybackClock(SONG_LENGTH).attach(life, true);
        clock.seek(Duration.seconds(19.0));
        line.currentTimeProperty().bind(clock.timeProperty());
        StackPane screen = new StackPane(line);
        screen.getStyleClass().addAll("screen", "wallpaper");
        screen.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return screen;
    }

    // ==================== Instrumental ====================

    private static Node instrumental() {
        RXLrcLineView line = new RXLrcLineView();
        line.setPrefSize(240.0, 30.0);
        HBox placeholder = new HBox(8.0, icon("music-icon"), text(ui("RXLrcLineView.instrumentalEnjoyTheMusic"), "muted"));
        placeholder.setAlignment(Pos.CENTER);
        line.setPlaceholder(placeholder);
        StackPane box = new StackPane(line);
        box.getStyleClass().add("panel");
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return box;
    }

    private static RXLrcLineView lineView(PageAnimation animation) {
        RXLrcLineView line = new RXLrcLineView();
        line.setLyrics(LYRICS);
        line.setAnimation(animation);
        return line;
    }
}
