package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXAudioSpectrum;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXDateRange;
import io.github.leewyatt.rxcontrols.RXDateRangeView;
import io.github.leewyatt.rxcontrols.RXDigit;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXKanbanCardCell;
import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import io.github.leewyatt.rxcontrols.RXMasonryCell;
import io.github.leewyatt.rxcontrols.RXMasonryView;
import io.github.leewyatt.rxcontrols.RXTimelineItem;
import io.github.leewyatt.rxcontrols.RXTimelineView;
import io.github.leewyatt.rxcontrols.RXWaveProgressIndicator;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import io.github.leewyatt.rxcontrols.chart.RXLinkChart;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import io.github.leewyatt.rxcontrols.layout.RXCol;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleLifecycle;
import io.github.leewyatt.rxcontrols.samples.support.TrendBadge;
import io.github.leewyatt.rxcontrols.spectrum.VisRadial;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.col;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.glyph;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.HomeKit.wrapped;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The "See them working" tiles of the home page: live, working components in a bento
 * grid, each with a link to its page.
 */
final class HomeTiles {

    private static final List<String> PALETTE = List.of("rose", "orange", "amber", "teal", "sky", "indigo", "violet");
    private static final double WALL_MIN_HEIGHT = 320.0;
    private static final double DIGIT_WIDTH = 24.0;
    private static final double RING_SIZE = 168.0;
    private static final double RING_STROKE = 16.0;
    private static final double RING_GAP = 4.0;
    private static final int RAW_BANDS = 128;
    private static final double MIN_DECIBELS = -60.0;
    private static final double FLOWER_SIZE = 176.0;
    private static final Duration FLOWER_FRAME = Duration.millis(100.0);
    private static final List<Double> CHANGES = List.of(0.056, -0.391, 0.003, 0.0, 1.248, -0.05);
    private static final double CHORD_SIZE = 260.0;
    // One amount per link of the chord chart. Each set has other cities that lead.
    private static final List<List<Integer>> TRIP_SEASONS = List.of(
            List.of(118, 104, 62, 71, 55, 48, 41, 36, 33, 24, 19),
            List.of(40, 30, 120, 96, 20, 26, 24, 18, 110, 88, 64),
            List.of(36, 52, 18, 26, 112, 124, 108, 92, 14, 12, 46),
            List.of(150, 170, 24, 16, 80, 60, 12, 16, 60, 10, 8));
    // One amount per link of the energy diagram, 0 for a link that is not there. What comes in at
    // electricity and at heat goes out again.
    private static final List<List<Integer>> ENERGY_YEARS = List.of(
            List.of(38, 52, 34, 46, 12, 58, 44, 36, 14, 30, 40, 18, 0, 0),
            List.of(96, 30, 12, 14, 6, 40, 50, 24, 44, 14, 8, 12, 40, 46),
            List.of(10, 74, 50, 84, 30, 50, 34, 60, 16, 24, 84, 30, 0, 0),
            List.of(24, 130, 8, 30, 8, 24, 70, 30, 36, 12, 26, 12, 26, 40));

    private record Task(String title, String tag, String owner, int points) {
    }

    private record Photo(int image, double ratio) {
    }

    private HomeTiles() {
    }

    /**
     * Builds the tile grid.
     *
     * @param life     the life of the home page, for the parts that keep running
     * @param openType opens the page of a component, by its simple type name
     * @return the grid
     */
    static RXRow create(SampleLifecycle life, Consumer<String> openType) {
        // The kanban, calendar, tank and clock share the left two thirds, so the photo
        // wall beside them can run the full height of both lines; the tank and the clock
        // stack beside the calendar, which needs the width.
        RXRow left = HomeKit.row(16.0, 16.0);
        left.setAlign(RXRow.Align.STRETCH);
        VBox small = new VBox(16.0,
                tile("RXWaveProgressIndicator", msg("tile.wave"), msg("tile.fill"), wave(), openType),
                tile("RXDigit", "RXDigit", msg("tile.digit"), clock(life), openType));
        small.getChildren().forEach(child -> VBox.setVgrow(child, Priority.ALWAYS));
        left.getChildren().addAll(
                col(tile("RXKanbanView", msg("tile.kanban"), kanban(), openType), 24, 24, 24),
                col(tile("RXDateRangeView", msg("tile.range"), dateRange(), openType),
                        24, 14, 14),
                col(small, 24, 10, 10));

        RXCol wall = col(tile("RXMasonryView", msg("tile.wall"), wall(), openType), 24, 24, 8);
        wall.setMinHeight(WALL_MIN_HEIGHT);

        // The last line mirrors the first one: here the small tiles are on the left, and the
        // Sankey diagram beside them is as high as both.
        VBox numbers = new VBox(16.0,
                tile("RXNumberFlow", msg("tile.number"), change(life), openType),
                tile("RXChordChart", msg("tile.chord"), trips(life), openType));
        VBox.setVgrow(numbers.getChildren().get(1), Priority.ALWAYS);

        RXRow grid = HomeKit.row(16.0, 16.0);
        grid.getStyleClass().add("home-tiles");
        grid.setAlign(RXRow.Align.STRETCH);
        grid.getChildren().addAll(
                col(left, 24, 24, 16),
                wall,
                col(tile("RXTimelineView", msg("tile.timeline"), timeline(), openType),
                        24, 12, 8),
                col(tile("RXCircularProgressIndicator", msg("tile.ring"), rings(),
                        openType), 24, 12, 8),
                col(tile("RXAudioSpectrum", msg("tile.spectrum"), flower(life), openType),
                        24, 24, 8),
                col(numbers, 24, 24, 8),
                col(tile("RXSankeyChart", msg("tile.sankey"), energy(life), openType),
                        24, 24, 16));
        return grid;
    }

    // ==================== Tile ====================

    private static VBox tile(String type, String caption, Node content, Consumer<String> openType) {
        return tile(type, type, caption, content, openType);
    }

    /**
     * A tile: the live component on a stage, and its name and purpose below. Only the
     * Open button opens the component's page.
     */
    private static VBox tile(String type, String title, String caption, Node content, Consumer<String> openType) {
        StackPane stage = new StackPane(content);
        stage.getStyleClass().add("stage");
        VBox.setVgrow(stage, Priority.ALWAYS);

        VBox words = new VBox(2.0, text(title, "title"), wrapped(caption, "caption"));
        words.setMinWidth(0.0);
        HBox.setHgrow(words, Priority.ALWAYS);
        RXButton open = new RXButton(msg("tile.open"), glyph("arrow-right-glyph"));
        open.getStyleClass().add("link-button");
        open.setContentDisplay(ContentDisplay.RIGHT);
        open.setMinWidth(Region.USE_PREF_SIZE);
        open.setTooltip(new Tooltip(msg("tile.openPage", type)));
        open.setAccessibleText(msg("tile.openPage", type));
        open.setOnAction(event -> openType.accept(type));
        HBox footer = new HBox(6.0, words, open);
        footer.getStyleClass().add("footer");
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox tile = new VBox(stage, footer);
        tile.getStyleClass().add("home-tile");
        return tile;
    }

    // ==================== Kanban ====================

    private static Node kanban() {
        RXKanbanView<Task> board = new RXKanbanView<>();
        board.getColumns().addAll(
                column(msg("tile.todo"),
                        new Task(msg("tile.notes"), msg("tile.docs"), "Lee Wyatt", 2),
                        new Task(msg("tile.empty"), msg("tile.design"), "Hana Sato", 3),
                        new Task(msg("tile.export"), msg("tile.feature"), "Mia Chen", 3)),
                column(msg("tile.doing"),
                        new Task(msg("tile.dark"), msg("tile.design"), "Ada Brooks", 5),
                        new Task(msg("tile.login"), msg("tile.security"), "Omar Haddad", 3)),
                column(msg("tile.done"),
                        new Task(msg("tile.fix"), msg("tile.bug"), "Lee Wyatt", 1),
                        new Task(msg("tile.tour"), msg("tile.feature"), "Mia Chen", 8)));
        board.setPrefColumnWidth(150.0);
        board.setColumnsJustify(RXItemsJustify.STRETCH);
        board.setPrefCardHeight(76.0);
        board.setCardCellFactory(view -> new TaskCell());
        board.setPrefHeight(270.0);
        board.setMinHeight(270.0);
        board.setColumnReorderEnabled(true);
        return board;
    }

    @SafeVarargs
    private static <T> RXKanbanColumn<T> column(String title, T... cards) {
        RXKanbanColumn<T> column = new RXKanbanColumn<>(title);
        column.getCards().addAll(cards);
        return column;
    }

    private static final class TaskCell extends RXKanbanCardCell<Task> {

        private final Label tag = text("", "tag");
        private final Label title = text("", "task-title");
        private final Label owner = text("", "initials");
        private final Label points = text("", "points");
        private final VBox card;

        private TaskCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            owner.setAlignment(Pos.CENTER);
            owner.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            owner.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            HBox footer = new HBox(6.0, owner, spacer(), points);
            footer.setAlignment(Pos.CENTER_LEFT);
            Region gap = new Region();
            VBox.setVgrow(gap, Priority.ALWAYS);
            card = new VBox(5.0, tag, title, gap, footer);
        }

        @Override
        protected void updateItem(Task task, boolean empty) {
            super.updateItem(task, empty);
            if (empty || task == null) {
                setText(null);
                setGraphic(null);
            } else {
                tag.setText(task.tag());
                paint(tag, task.tag());
                title.setText(task.title());
                owner.setText(initials(task.owner()));
                paint(owner, task.owner());
                points.setText(msg("tile.points", task.points()));
                setGraphic(card);
            }
        }
    }

    private static void paint(Label label, String key) {
        String color = PALETTE.get(Math.floorMod(key.hashCode(), PALETTE.size()));
        if (!label.getStyleClass().contains(color)) {
            label.getStyleClass().removeAll(PALETTE);
            label.getStyleClass().add(color);
        }
    }

    private static String initials(String name) {
        String[] parts = name.split(" ");
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    // ==================== Masonry ====================

    private static Node wall() {
        double[] ratios = {1.3, 0.75, 1.0, 1.45, 0.8, 1.15, 0.7, 1.25, 0.95, 1.4, 0.85, 1.1};
        List<Image> images = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            images.add(HomeKit.image("/images/scenery/" + i + ".png"));
        }
        ObservableList<Photo> photos = FXCollections.observableArrayList();
        for (int i = 0; i < 24; i++) {
            photos.add(new Photo(i % images.size(), ratios[i % ratios.length]));
        }
        RXMasonryView<Photo> wall = new RXMasonryView<>(photos);
        wall.getStyleClass().add("photo-wall");
        wall.setColumnWidth(110.0);
        wall.setFillWidth(true);
        wall.setHgap(8.0);
        wall.setVgap(8.0);
        wall.setCellHeightProvider(context -> context.cellWidth() * context.item().ratio());
        wall.setCellFactory(view -> new PhotoCell(images));
        // The tile, not the wall, decides the height: the wall scrolls in whatever it gets.
        wall.setMinHeight(0.0);
        wall.setPrefHeight(0.0);
        wall.setMaxHeight(Double.MAX_VALUE);
        return wall;
    }

    private static final class PhotoCell extends RXMasonryCell<Photo> {

        private final List<Image> images;
        private final RXImageView image = new RXImageView();

        private PhotoCell(List<Image> images) {
            this.images = images;
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            image.setImageRadius(8.0);
            image.setMinSize(0.0, 0.0);
            image.prefWidthProperty().bind(widthProperty());
            image.prefHeightProperty().bind(heightProperty());
        }

        @Override
        protected void updateItem(Photo photo, boolean empty) {
            super.updateItem(photo, empty);
            if (empty || photo == null) {
                setGraphic(null);
            } else {
                image.setImage(images.get(photo.image()));
                setGraphic(image);
            }
        }
    }

    // ==================== Date range ====================

    private static Node dateRange() {
        LocalDate first = LocalDate.now().withDayOfMonth(1);
        RXDateRangeView view = new RXDateRangeView(RXDateRange.of(first.plusDays(6), first.plusDays(17)));
        view.getStyleClass().add("violet");
        view.setMonthCount(1);
        view.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return view;
    }

    // ==================== Wave ====================

    private static Node wave() {
        RXWaveProgressIndicator tank = new RXWaveProgressIndicator(0.65);
        tank.setPrefSize(110.0, 110.0);
        tank.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        // A click pours in another tenth, and an empty tank follows a full one.
        tank.setOnMouseClicked(event -> tank.setProgress(tank.getProgress() >= 0.99 ? 0.0
                : Math.min(1.0, tank.getProgress() + 0.1)));
        return tank;
    }

    // ==================== Clock ====================

    private static Node clock(SampleLifecycle life) {
        List<RXDigit> digits = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            RXDigit digit = new RXDigit();
            digit.setPrefSize(DIGIT_WIDTH, DIGIT_WIDTH * 2.0);
            digits.add(digit);
        }
        Region top = glyph("colon-dot");
        Region bottom = glyph("colon-dot");
        VBox colon = new VBox(DIGIT_WIDTH * 0.5, top, bottom);
        colon.setAlignment(Pos.CENTER);
        HBox face = new HBox(5.0, digits.get(0), digits.get(1), colon, digits.get(2), digits.get(3));
        face.setAlignment(Pos.CENTER);
        face.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        Runnable update = () -> {
            LocalTime now = LocalTime.now();
            digits.get(0).setDigit(now.getHour() / 10);
            digits.get(1).setDigit(now.getHour() % 10);
            digits.get(2).setDigit(now.getMinute() / 10);
            digits.get(3).setDigit(now.getMinute() % 10);
            colon.setOpacity(now.getSecond() % 2 == 0 ? 1.0 : 0.25);
        };
        update.run();
        Timeline ticks = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> update.run()));
        ticks.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(ticks);
        return face;
    }

    // ==================== Timeline ====================

    private static Node timeline() {
        RXTimelineView timeline = new RXTimelineView(
                event("09:24", msg("tile.placed"), msg("tile.order"), RXTimelineItem.Type.PRIMARY),
                event("09:31", msg("tile.paid"), msg("tile.payment"), RXTimelineItem.Type.SUCCESS),
                event("13:40", msg("tile.delayed"), msg("tile.hub"), RXTimelineItem.Type.WARNING),
                event("19:15", msg("tile.notified"), msg("tile.email"), RXTimelineItem.Type.INFO));
        timeline.setOppositeContentVisible(true);
        timeline.setItemSpacing(6.0);
        return timeline;
    }

    private static RXTimelineItem event(String time, String title, String description, RXTimelineItem.Type type) {
        RXTimelineItem item = new RXTimelineItem(title);
        item.setDescription(description);
        item.setType(type);
        item.setOppositeContent(text(time, "time"));
        return item;
    }

    // ==================== Rings ====================

    private static Node rings() {
        String[] styleClasses = {"outer-ring", "middle-ring", "inner-ring"};
        double[] progress = {0.72, 0.6, 0.88};
        List<RXCircularProgressIndicator> rings = new ArrayList<>();
        for (int i = 0; i < styleClasses.length; i++) {
            // Each ring fits inside the one around it, a gap apart.
            double size = RING_SIZE - i * 2.0 * (RING_STROKE + RING_GAP);
            RXCircularProgressIndicator ring = new RXCircularProgressIndicator(progress[i]);
            ring.getStyleClass().add(styleClasses[i]);
            ring.setPrefSize(size, size);
            ring.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            ring.setTrackStrokeWidth(RING_STROKE);
            ring.setProgressStrokeWidth(RING_STROKE);
            ring.setTextFactory(value -> "");
            rings.add(ring);
        }
        StackPane stack = new StackPane();
        stack.getChildren().addAll(rings);
        stack.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        // A click moves every ring on by a tenth, and a full ring starts over.
        stack.setOnMouseClicked(event -> rings.forEach(ring -> ring.setProgress(ring.getProgress() >= 0.99 ? 0.0
                : Math.min(1.0, ring.getProgress() + 0.1))));
        return stack;
    }

    // ==================== Spectrum ====================

    private static Node flower(SampleLifecycle life) {
        RXAudioSpectrum spectrum = new RXAudioSpectrum();
        VisRadial radial = new VisRadial();
        radial.setInnerRadiusRatio(0.15);
        spectrum.setVisualization(radial);
        spectrum.setPrefSize(FLOWER_SIZE, FLOWER_SIZE);
        spectrum.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        // The home page plays no audio: a sine wave travelling across the bands turns the
        // petals, louder in the bass. Its height stays the same, so the flower is full
        // whenever the page is looked at.
        float[] frame = new float[RAW_BANDS];
        double[] time = {0.0};
        Runnable feed = () -> {
            time[0] += FLOWER_FRAME.toSeconds();
            for (int i = 0; i < RAW_BANDS; i++) {
                double wave = Math.max(0.0, Math.sin(time[0] * 4.0 + i * 0.25));
                double tilt = 1.0 - 0.6 * i / RAW_BANDS;
                frame[i] = (float) (MIN_DECIBELS * (1.0 - wave * tilt));
            }
            spectrum.updateSpectrum(frame);
        };
        feed.run();
        Timeline frames = new Timeline(new KeyFrame(FLOWER_FRAME, event -> feed.run()));
        frames.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(frames);
        return spectrum;
    }

    // ==================== Change badge ====================

    private static Node change(SampleLifecycle life) {
        TrendBadge badge = new TrendBadge(CHANGES.get(0));
        int[] index = {0};
        Timeline changes = new Timeline(new KeyFrame(Duration.seconds(2.0), event -> {
            index[0] = (index[0] + 1) % CHANGES.size();
            badge.setChange(CHANGES.get(index[0]));
        }));
        changes.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(changes);
        return badge;
    }

    // ==================== Charts ====================

    private static Node trips(SampleLifecycle life) {
        List<RXChartLink> links = List.of(
                link("paris", "london"), link("london", "paris"),
                link("paris", "madrid"), link("madrid", "paris"),
                link("london", "berlin"), link("berlin", "london"),
                link("berlin", "vienna"), link("vienna", "berlin"),
                link("rome", "paris"), link("madrid", "rome"), link("vienna", "rome"));
        RXChordChart chart = new RXChordChart();
        // The names stand at the arcs.
        chart.setLegendVisible(false);
        chart.setPrefSize(CHORD_SIZE, CHORD_SIZE);
        chart.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        playAmounts(chart, links, TRIP_SEASONS, Duration.seconds(4.0), life);
        return chart;
    }

    private static Node energy(SampleLifecycle life) {
        List<RXChartLink> links = List.of(
                link("solar", "electricity"), link("wind", "electricity"),
                link("gas", "electricity"), link("gas", "heat"),
                link("oil", "heat"), link("oil", "transport"),
                link("electricity", "industry"), link("electricity", "homes"),
                link("electricity", "transport"), link("electricity", "losses"),
                link("heat", "homes"), link("heat", "industry"),
                link("hydro", "electricity"), link("electricity", "exports"));
        RXSankeyChart chart = new RXSankeyChart();
        chart.getNodes().addAll(
                new RXChartNode(ui("ChartKit.losses"), Color.web("#8a94a6")),
                new RXChartNode(ui("ChartKit.hydro"), Color.web("#6366f1")),
                new RXChartNode(ui("ChartKit.exports"), Color.web("#e5484d")));
        chart.setValueTextFactory(value -> Math.round(value.doubleValue()) + " TWh");
        chart.setPrefSize(0.0, 380.0);
        // The tiles beside it decide the height; the chart fills what it gets.
        chart.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        playAmounts(chart, links, ENERGY_YEARS, Duration.seconds(3.0), life);
        return chart;
    }

    /** Shows one set of amounts after the other, over and over, while the page is shown. */
    private static void playAmounts(RXLinkChart chart, List<RXChartLink> links, List<List<Integer>> sets,
                                    Duration interval, SampleLifecycle life) {
        showAmounts(chart, links, sets.get(0));
        int[] index = {0};
        Timeline changes = new Timeline(new KeyFrame(interval, event -> {
            // The amounts stand still while they are read.
            if (!chart.isHover()) {
                index[0] = (index[0] + 1) % sets.size();
                showAmounts(chart, links, sets.get(index[0]));
            }
        }));
        changes.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(changes);
    }

    /** Shows the links that have an amount; a node comes and goes with its links. */
    private static void showAmounts(RXLinkChart chart, List<RXChartLink> links, List<Integer> amounts) {
        List<RXChartLink> shown = new ArrayList<>();
        for (int i = 0; i < links.size(); i++) {
            links.get(i).setValue(amounts.get(i));
            if (amounts.get(i) > 0) {
                shown.add(links.get(i));
            }
        }
        chart.getData().setAll(shown);
    }

    private static RXChartLink link(String source, String target) {
        return new RXChartLink(ui("ChartKit." + source), ui("ChartKit." + target), 0.0);
    }
}
