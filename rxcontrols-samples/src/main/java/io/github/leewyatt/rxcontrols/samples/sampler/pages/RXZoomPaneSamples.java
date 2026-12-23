package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXZoomNavigator;
import io.github.leewyatt.rxcontrols.RXZoomNavigator.PreviewMode;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.RXZoomPane.WheelZoom;
import io.github.leewyatt.rxcontrols.samples.support.ZoomControls;
import io.github.leewyatt.rxcontrols.utils.RXOS;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Line;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/** Shows a zoomable photo and a searchable team chart with a separate overview. */
public final class RXZoomPaneSamples {

    private static final double CARD_WIDTH = 176;
    private static final double CARD_HEIGHT = 68;
    private static final double COLUMN = 196;
    private static final double ROW = 112;
    private static final double TOP = 22;
    private static final double SIDE_BY_SIDE_WIDTH = 700;

    private RXZoomPaneSamples() {
    }

    public static SampleContent create() {
        return new SampleContent(
                example("RXZoomPane.description"),
                List.of(example("RXZoomPane.usage1"),
                        example("RXZoomPane.usage2")),
                List.of(
                        SampleCard.canvas(example("RXZoomPane.photoExplorer.title"),
                                example("RXZoomPane.photoExplorer.hint"),
                                photo()).forType(RXZoomPane.class),
                        SampleCard.canvas(example("RXZoomPane.findATeammate.title"),
                                example("RXZoomPane.findATeammate.hint"),
                                team()).forType(RXZoomNavigator.class)),
                RXZoomPaneSamples.class.getResource("rx-zoom-samples.css").toExternalForm());
    }

    private static ZoomControls zoomControls(RXZoomPane pane) {
        return new ZoomControls(pane, ui("RXZoomPane.zoomOut"), ui("RXZoomPane.zoomIn"),
                ui("RXZoomPane.fit"), ui("RXZoomPane.showAllContent"));
    }

    private static Node photo() {
        List<Image> photos = SampleImages.scenery();
        RXZoomPane pane = new RXZoomPane(new ImageView(photos.get(0)));
        RXZoomNavigator map = new RXZoomNavigator(pane);
        map.setPrefWidth(144);
        StackPane viewport = new StackPane(pane, map);
        viewport.getStyleClass().add("photo-viewport");
        viewport.setPrefHeight(332);
        StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(map, new Insets(12));

        ToggleGroup selection = new ToggleGroup();
        HBox strip = new HBox(6);
        for (Image photo : photos) {
            ImageView thumb = new ImageView(photo);
            thumb.setFitWidth(52);
            thumb.setFitHeight(29);
            ToggleButton select = new ToggleButton(null, thumb);
            select.setAccessibleText(ui("RXZoomPane.photo") + (strip.getChildren().size() + 1));
            select.getStyleClass().add("photo-choice");
            select.setToggleGroup(selection);
            select.setSelected(photo == photos.get(0));
            select.setOnAction(event -> {
                select.setSelected(true);
                pane.setContent(new ImageView(photo));
            });
            strip.getChildren().add(select);
        }
        FlowPane actions = new FlowPane(24, 8, strip, zoomControls(pane));
        actions.setAlignment(Pos.CENTER);
        return new VBox(12, wheelSettings(pane), viewport, actions);
    }

    private static Node wheelSettings(RXZoomPane pane) {
        ComboBox<WheelZoom> wheel = new ComboBox<>();
        wheel.getItems().setAll(WheelZoom.values());
        wheel.setValue(WheelZoom.ALWAYS);
        pane.wheelZoomProperty().bind(wheel.valueProperty());

        Label title = new Label(ui("RXZoomPane.wheelZoom"));
        title.setLabelFor(wheel);
        HBox selector = new HBox(8, title, wheel);
        selector.setAlignment(Pos.CENTER_LEFT);
        Label wheelHint = new Label();
        wheelHint.getStyleClass().add("wheel-hint");
        wheelHint.textProperty().bind(Bindings.createStringBinding(() -> switch (wheel.getValue()) {
            case ALWAYS -> ui("RXZoomPane.scrollOverThePhotoToZoom");
            case SHORTCUT -> ui("RXZoomPane.hold") + (RXOS.isMacOS() ? "Command" : "Ctrl") + ui("RXZoomPane.andScrollToZoom");
            case NEVER -> ui("RXZoomPane.scrollingMovesThePageWithoutZooming");
        }, wheel.valueProperty()));
        return new FlowPane(12, 6, selector, wheelHint);
    }

    private static Node team() {
        Map<String, ToggleButton> cards = new LinkedHashMap<>();
        Pane chart = new Pane();
        chart.setPrefSize(4 * COLUMN, 2 * TOP + 2 * ROW + CARD_HEIGHT);
        chart.getStyleClass().add("team-chart");
        ToggleGroup selection = new ToggleGroup();
        person(chart, cards, selection, 2, 0, "Ada Chen", ui("RXZoomPane.director"), "violet");
        person(chart, cards, selection, 1, 1, "Jon Bell", ui("RXZoomPane.designLead"), "teal");
        person(chart, cards, selection, 3, 1, "Mia Lee", ui("RXZoomPane.productLead"), "blue");
        person(chart, cards, selection, 0.5, 2, "Eli Ross", ui("RXZoomPane.illustration"), "teal");
        person(chart, cards, selection, 1.5, 2, "Sara Kim", ui("RXZoomPane.uxResearch"), "teal");
        person(chart, cards, selection, 2.5, 2, "Sam Ito", ui("common.engineering"), "blue");
        person(chart, cards, selection, 3.5, 2, "Mina Park", ui("common.analytics"), "blue");
        branch(chart, 2, 0, 1);
        branch(chart, 1, 1, 0.5);
        branch(chart, 3, 1, 0.5);

        RXZoomPane pane = new RXZoomPane(chart);
        pane.setPrefHeight(chart.getPrefHeight());
        for (ToggleButton card : cards.values()) {
            card.setOnAction(event -> {
                if (card.isSelected()) {
                    pane.zoomTo(card);
                } else {
                    pane.fitToViewport();
                }
            });
        }
        RXZoomNavigator map = new RXZoomNavigator(pane);
        map.setPrefWidth(168);
        CheckBox snapshot = new CheckBox(ui("RXZoomPane.snapshot"));
        snapshot.setSelected(true);
        Button refresh = new Button(ui("RXZoomPane.refreshMap"));
        refresh.disableProperty().bind(snapshot.selectedProperty().not());
        refresh.setOnAction(event -> map.refreshPreview());
        snapshot.setOnAction(event -> map.setPreviewMode(snapshot.isSelected()
                ? PreviewMode.SNAPSHOT : PreviewMode.OUTLINE));
        Label heading = new Label(ui("common.overview"));
        heading.getStyleClass().add("map-title");
        FlowPane sidebar = new FlowPane(12, 12, heading, map, snapshot, refresh);
        sidebar.setPrefWrapLength(map.getPrefWidth());
        sidebar.getStyleClass().add("team-overview");
        sidebar.setAlignment(Pos.CENTER_LEFT);

        TextField search = new TextField("Mina Park");
        search.setPrefColumnCount(11);
        search.setPromptText(ui("common.name"));
        Button find = new Button(ui("RXZoomPane.find"));
        Label result = new Label();
        result.setVisible(false);
        result.managedProperty().bind(result.visibleProperty());
        find.setOnAction(event -> {
            String query = search.getText().strip().toLowerCase(Locale.ROOT);
            ToggleButton card = cards.entrySet().stream()
                    .filter(entry -> !query.isEmpty() && entry.getKey().contains(query))
                    .map(Map.Entry::getValue).findFirst().orElse(null);
            result.setVisible(card == null);
            if (card == null) {
                result.setText(ui("RXZoomPane.noMatch"));
            } else {
                card.setSelected(true);
                pane.zoomTo(card);
            }
        });
        search.setOnAction(event -> find.fire());
        HBox lookup = new HBox(6, search, find, result);
        lookup.setAlignment(Pos.CENTER_LEFT);
        FlowPane tools = new FlowPane(18, 8, lookup, zoomControls(pane));
        tools.setAlignment(Pos.CENTER_LEFT);
        GridPane body = new GridPane();
        body.setHgap(12);
        body.setVgap(12);
        GridPane.setHgrow(pane, Priority.ALWAYS);
        body.add(pane, 0, 0);
        body.add(sidebar, 0, 1);
        body.widthProperty().addListener((obs, old, width) -> {
            boolean wide = width.doubleValue() >= SIDE_BY_SIDE_WIDTH;
            if (wide != (GridPane.getColumnIndex(sidebar) == 1)) {
                GridPane.setConstraints(sidebar, wide ? 1 : 0, wide ? 0 : 1);
            }
        });
        body.getStyleClass().add("team-directory");
        return new VBox(12, tools, body);
    }

    private static void person(Pane chart, Map<String, ToggleButton> cards, ToggleGroup selection,
                               double column, int row, String name, String role, String color) {
        Label initials = new Label(name.substring(0, 1) + name.charAt(name.indexOf(' ') + 1));
        initials.getStyleClass().addAll("initials", color);
        Label title = new Label(name);
        title.getStyleClass().add("person-name");
        Label detail = new Label(role);
        detail.getStyleClass().add("job");
        HBox info = new HBox(10, initials, new VBox(3, title, detail));
        info.setAlignment(Pos.CENTER_LEFT);
        ToggleButton card = new ToggleButton(null, info);
        card.getStyleClass().add("person");
        card.setAccessibleText(name + ", " + role);
        card.setToggleGroup(selection);
        card.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        card.relocate(column * COLUMN - CARD_WIDTH / 2, TOP + row * ROW);
        chart.getChildren().add(card);
        cards.put(name.toLowerCase(Locale.ROOT), card);
    }

    private static void branch(Pane chart, double column, int row, double span) {
        double x = column * COLUMN;
        double y = TOP + row * ROW;
        double mid = y + (CARD_HEIGHT + ROW) / 2;
        double left = x - span * COLUMN;
        double right = x + span * COLUMN;
        chart.getChildren().addAll(new Line(x, y + CARD_HEIGHT, x, mid), new Line(left, mid, right, mid),
                new Line(left, mid, left, y + ROW), new Line(right, mid, right, y + ROW));
    }
}
