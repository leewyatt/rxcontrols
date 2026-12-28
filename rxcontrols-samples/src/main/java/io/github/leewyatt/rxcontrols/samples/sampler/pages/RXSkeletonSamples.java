package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXImageFit;
import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXListView.VisibleRange;
import io.github.leewyatt.rxcontrols.RXSkeleton;
import io.github.leewyatt.rxcontrols.RXSkeleton.Variant;
import io.github.leewyatt.rxcontrols.RXSkeletonPane;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.PauseTransition;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXSkeleton page: a post that loads, an inbox that refreshes, a photo grid whose
 * tiles load one by one and a long list whose rows load as they come into view.
 */
public final class RXSkeletonSamples {

    private static final Duration LOAD_TIME = Duration.seconds(1.6);

    private static final int SONG_COUNT = 200;
    private static final int PAGE_SIZE = 20;
    private static final List<String> ADJECTIVES = List.of("Silver", "Midnight", "Golden", "Quiet", "Electric",
            "Paper", "Distant", "Velvet", "Winter", "Neon", "Lonely", "Crystal", "Burning", "Hidden", "Summer",
            "Broken", "Endless", "Copper", "Gentle", "Wild");
    private static final List<String> NOUNS = List.of("Harbor", "Rain", "Avenue", "Letters", "Horizon", "Garden",
            "Signals", "Mirrors", "River", "Lanterns");
    private static final List<String> ARTISTS = List.of("The Paper Boats", "Nora Vale", "Low Tide Club",
            "Harbor Lights", "Milo & June", "Cassette Weather", "Ivory Static");
    private static final List<Color> COVERS = List.of(Color.web("#8b5cf6"), Color.web("#0ea5e9"), Color.web("#f43f5e"),
            Color.web("#14b8a6"), Color.web("#f97316"), Color.web("#6366f1"));

    private RXSkeletonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSkeleton.description"),
                List.of(
                        SampleCard.large(example("RXSkeleton.post.title"),
                                example("RXSkeleton.post.hint"),
                                post()),
                        SampleCard.large(example("RXSkeleton.inbox.title"),
                                example("RXSkeleton.inbox.hint"),
                                inbox()),
                        SampleCard.large(example("RXSkeleton.photoGrid.title"),
                                example("RXSkeleton.photoGrid.hint"),
                                photos()),
                        SampleCard.large(example("RXSkeleton.songList.title"),
                                example("RXSkeleton.songList.hint"),
                                songs())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Post ====================

    private static Node post() {
        RXSkeleton avatar = new RXSkeleton(Variant.CIRCULAR);
        avatar.setPrefSize(48.0, 48.0);
        avatar.setMaxSize(48.0, 48.0);
        RXSkeleton name = new RXSkeleton();
        name.setPrefSize(130.0, 14.0);
        name.setMaxWidth(130.0);
        RXSkeleton lines = new RXSkeleton(Variant.TEXT);
        lines.setLineCount(3);
        lines.setLineHeight(10.0);
        lines.setLineSpacing(7.0);
        VBox skeletonText = new VBox(10.0, name, lines);
        HBox.setHgrow(skeletonText, Priority.ALWAYS);
        HBox skeleton = new HBox(14.0, avatar, skeletonText);

        RXAvatar realAvatar = new RXAvatar();
        realAvatar.setText("LW");
        realAvatar.getStyleClass().add("teal");
        realAvatar.setPrefSize(48.0, 48.0);
        Label body = text(ui("RXSkeleton.foundAQuietCafeNearThe"), "copy");
        body.setWrapText(true);
        VBox realText = new VBox(4.0, text(SampleAuthor.NAME, "headline"),
                text(ui("RXSkeleton.5Min").formatted(SampleAuthor.X_HANDLE), "muted"), body);
        HBox.setHgrow(realText, Priority.ALWAYS);
        HBox content = new HBox(14.0, realAvatar, realText);

        RXSkeletonPane pane = new RXSkeletonPane(skeleton, content, true);
        pane.getStyleClass().addAll("sample-panel", "padded");
        pane.setPrefWidth(360.0);
        pane.setMaxWidth(Region.USE_PREF_SIZE);

        RXButton load = solid(ui("RXSkeleton.load"), "teal");
        load.setOnAction(event -> reload(pane, load));
        VBox box = new VBox(14.0, pane, load);
        FocusHandOff.onDisable(load, box);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static void reload(RXSkeletonPane pane, RXButton trigger) {
        pane.setLoading(true);
        trigger.setDisable(true);
        PauseTransition wait = new PauseTransition(LOAD_TIME);
        wait.setOnFinished(event -> {
            pane.setLoading(false);
            trigger.setDisable(false);
            trigger.setText(ui("RXSkeleton.reload"));
        });
        wait.play();
    }

    // ==================== Inbox ====================

    private static Node inbox() {
        VBox skeleton = new VBox(0.0, messageSkeleton(0.8), messageSkeleton(0.6), messageSkeleton(0.7));
        VBox content = new VBox(0.0,
                message("P", ui("RXSkeleton.paymentReminder"), ui("RXSkeleton.invoice1042IsReadyForReview"), "orange"),
                message("D", ui("RXSkeleton.designHandoff"), ui("RXSkeleton.threeNewAssetsWereAddedTo"), "violet"),
                message("B", ui("RXSkeleton.buildStatus"), ui("RXSkeleton.theNightlyBuildFinishedCleanly"), "lime"));
        RXSkeletonPane pane = new RXSkeletonPane(skeleton, content, false);
        pane.getStyleClass().add("sample-panel");
        pane.setPrefWidth(360.0);
        pane.setMaxWidth(Region.USE_PREF_SIZE);

        RXButton refresh = plain(ui("common.refresh"));
        refresh.setOnAction(event -> reload(pane, refresh));
        VBox box = new VBox(14.0, pane, refresh);
        FocusHandOff.onDisable(refresh, box);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node messageSkeleton(double widthRatio) {
        RXSkeleton avatar = new RXSkeleton(Variant.CIRCULAR);
        avatar.setPrefSize(36.0, 36.0);
        avatar.setMaxSize(36.0, 36.0);
        RXSkeleton title = new RXSkeleton();
        title.setPrefSize(120.0, 12.0);
        title.setMaxWidth(120.0);
        RXSkeleton summary = new RXSkeleton();
        summary.setPrefSize(260.0 * widthRatio, 10.0);
        summary.setMaxWidth(260.0 * widthRatio);
        VBox texts = new VBox(8.0, title, summary);
        HBox row = new HBox(12.0, avatar, texts);
        row.getStyleClass().add("panel-row");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Node message(String initial, String title, String summary, String color) {
        RXAvatar avatar = new RXAvatar();
        avatar.setText(initial);
        avatar.getStyleClass().add(color);
        avatar.setPrefSize(36.0, 36.0);
        VBox texts = new VBox(2.0, text(title, "copy-strong"), text(summary, "muted"));
        HBox row = new HBox(12.0, avatar, texts);
        row.getStyleClass().add("panel-row");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ==================== Photo grid ====================

    private static Node photos() {
        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setVgap(10.0);
        List<RXSkeletonPane> tiles = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            RXSkeleton skeleton = new RXSkeleton();
            skeleton.setRectangleRadius(10.0);
            RXImageView photo = new RXImageView();
            photo.setImageFit(RXImageFit.COVER);
            photo.setImageRadius(10.0);
            photo.setImage(SampleImages.scenery(i + 1));
            RXSkeletonPane tile = new RXSkeletonPane(skeleton, photo, true);
            tile.setPrefSize(150.0, 92.0);
            tiles.add(tile);
            grid.add(tile, i % 2, i / 2);
        }
        RXButton load = solid(ui("RXSkeleton.loadPhotos"), "sky");
        load.setGraphic(icon("photo-icon"));
        load.setOnAction(event -> {
            load.setDisable(true);
            for (int i = 0; i < tiles.size(); i++) {
                RXSkeletonPane tile = tiles.get(i);
                tile.setLoading(true);
                PauseTransition wait = new PauseTransition(Duration.millis(600.0 + i * 450.0));
                boolean last = i == tiles.size() - 1;
                wait.setOnFinished(done -> {
                    tile.setLoading(false);
                    if (last) {
                        load.setDisable(false);
                    }
                });
                wait.play();
            }
        });
        VBox box = new VBox(14.0, grid, load);
        FocusHandOff.onDisable(load, box);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    // ==================== Song list ====================

    private record Song(String title, String artist, String length) {
    }

    /** A row of the list; its song is {@code null} until the page it is on has arrived. */
    private record SongRow(int index, Song song) {
    }

    private static Node songs() {
        ObservableList<SongRow> rows = FXCollections.observableArrayList(emptyRows());
        RXListView<SongRow> list = new RXListView<>(rows);
        list.setFixedCellSize(52.0);
        list.setCellFactory(view -> new SongCell());
        list.setPrefSize(360.0, 260.0);
        list.setMinHeight(Region.USE_PREF_SIZE);
        list.setMaxWidth(Region.USE_PREF_SIZE);

        // Pretends to ask a server for each page the first time one of its rows comes into view.
        Set<Integer> requested = new HashSet<>();
        IntegerProperty pending = new SimpleIntegerProperty();
        Consumer<VisibleRange> loader = range -> {
            for (int row = range.firstIndex(); !range.isEmpty() && row <= range.lastIndex(); row++) {
                int first = row / PAGE_SIZE * PAGE_SIZE;
                if (requested.add(first)) {
                    pending.set(pending.get() + 1);
                    PauseTransition wait = new PauseTransition(LOAD_TIME);
                    wait.setOnFinished(event -> {
                        for (int index = first; index < first + PAGE_SIZE; index++) {
                            rows.set(index, new SongRow(index, song(index)));
                        }
                        pending.set(pending.get() - 1);
                    });
                    wait.play();
                }
            }
        };
        list.visibleRangeProperty().addListener((obs, old, range) -> loader.accept(range));

        RXButton reload = plain(ui("RXSkeleton.reload"));
        reload.disableProperty().bind(pending.greaterThan(0));
        reload.setOnAction(event -> {
            requested.clear();
            rows.setAll(emptyRows());
            loader.accept(list.getVisibleRange());
        });
        VBox box = new VBox(14.0, list, reload);
        FocusHandOff.onDisable(reload, box);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static List<SongRow> emptyRows() {
        return IntStream.range(0, SONG_COUNT).mapToObj(index -> new SongRow(index, null)).toList();
    }

    // The noun moves on by one with every round of the adjectives, so no title comes twice.
    private static Song song(int index) {
        String title = ADJECTIVES.get(index % ADJECTIVES.size()) + " "
                + NOUNS.get((index + index / ADJECTIVES.size()) % NOUNS.size());
        int seconds = 150 + index * 37 % 140;
        return new Song(title, ARTISTS.get(index % ARTISTS.size()),
                String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60));
    }

    /**
     * A row that shows a skeleton of itself until its song has arrived.
     */
    private static final class SongCell extends RXListCell<SongRow> {

        private final Rectangle cover = new Rectangle(36.0, 36.0);
        private final Label title = text("", "copy-strong");
        private final Label artist = text("", "muted");
        private final Label length = text("", "muted");
        private final RXSkeletonPane row;

        private SongCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            cover.setArcWidth(12.0);
            cover.setArcHeight(12.0);
            length.setMinWidth(Region.USE_PREF_SIZE);
            row = new RXSkeletonPane(
                    line(bone(36.0, 36.0), new VBox(8.0, bone(130.0, 12.0), bone(80.0, 10.0)), bone(28.0, 10.0)),
                    line(new StackPane(cover, icon("song-icon")), new VBox(1.0, title, artist), length));
        }

        private static HBox line(Node cover, VBox texts, Node length) {
            texts.setAlignment(Pos.CENTER_LEFT);
            HBox line = new HBox(12.0, cover, texts, spacer(), length);
            line.setAlignment(Pos.CENTER_LEFT);
            return line;
        }

        private static RXSkeleton bone(double width, double height) {
            RXSkeleton bone = new RXSkeleton();
            bone.setPrefSize(width, height);
            RXSizing.lockToPrefSize(bone);
            return bone;
        }

        @Override
        protected void updateItem(SongRow item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            Song song = item.song();
            row.setLoading(song == null);
            if (song != null) {
                cover.setFill(COVERS.get(item.index() % COVERS.size()));
                title.setText(song.title());
                artist.setText(song.artist());
                length.setText(song.length());
            }
            setGraphic(row);
        }
    }
}
