package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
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
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeItem;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/** Shows a zoomable photo and a searchable RXHierarchyView of a team with a separate overview. */
public final class RXZoomPaneSamples {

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
            select.setAccessibleText(ui("RXZoomPane.photo").formatted(strip.getChildren().size() + 1));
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
            case SHORTCUT -> ui("RXZoomPane.holdAndScroll").formatted(RXOS.isMacOS() ? "Command" : "Ctrl");
            case NEVER -> ui("RXZoomPane.scrollingMovesThePageWithoutZooming");
        }, wheel.valueProperty()));
        return new FlowPane(12, 6, selector, wheelHint);
    }

    private static Node team() {
        RXHierarchyView<Person> chart = new RXHierarchyView<>(
                person("Ada Chen", ui("RXZoomPane.director"), "violet",
                        person("Jon Bell", ui("RXZoomPane.designLead"), "teal",
                                person("Eli Ross", ui("RXZoomPane.illustration"), "teal"),
                                person("Sara Kim", ui("RXZoomPane.uxResearch"), "teal")),
                        person("Mia Lee", ui("RXZoomPane.productLead"), "blue",
                                person("Sam Ito", ui("common.engineering"), "blue"),
                                person("Mina Park", ui("common.analytics"), "blue"))));
        chart.setCollapsible(true);
        chart.setCellFactory(view -> new PersonCell());

        RXZoomPane pane = new RXZoomPane(chart);
        pane.setPrefHeight(340);
        pane.setWheelZoom(WheelZoom.ALWAYS);
        chart.setOnAction(event -> zoomTo(pane, chart, event.getTreeItem()));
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
            TreeItem<Person> person = team(chart.getRoot())
                    .filter(item -> !query.isEmpty() && item.getValue().name().toLowerCase(Locale.ROOT).contains(query))
                    .findFirst().orElse(null);
            result.setVisible(person == null);
            if (person == null) {
                result.setText(ui("RXZoomPane.noMatch"));
            } else {
                // First, as it opens the branch that may hide the person.
                zoomTo(pane, chart, person);
                chart.getSelectionModel().select(person);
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

    private static void zoomTo(RXZoomPane pane, RXHierarchyView<Person> chart, TreeItem<Person> person) {
        pane.zoomTo(2);
        chart.scrollTo(person, RXScrollAlignment.CENTER);
    }

    private static Stream<TreeItem<Person>> team(TreeItem<Person> lead) {
        return Stream.concat(Stream.of(lead), lead.getChildren().stream().flatMap(RXZoomPaneSamples::team));
    }

    @SafeVarargs
    private static TreeItem<Person> person(String name, String role, String color, TreeItem<Person>... reports) {
        TreeItem<Person> person = new TreeItem<>(new Person(name, role, color));
        person.getChildren().addAll(List.of(reports));
        person.setExpanded(true);
        return person;
    }

    private record Person(String name, String role, String color) {
    }

    private static final class PersonCell extends RXHierarchyCell<Person> {

        private final Label initials = new Label();
        private final Label name = new Label();
        private final Label role = new Label();
        private final HBox card = new HBox(10, initials, new VBox(3, name, role));
        private String color;

        private PersonCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            card.setAlignment(Pos.CENTER_LEFT);
            initials.getStyleClass().add("initials");
            name.getStyleClass().add("person-name");
            role.getStyleClass().add("job");
        }

        @Override
        protected void updateItem(Person person, boolean empty) {
            super.updateItem(person, empty);
            if (empty || person == null) {
                setAccessibleText(null);
                setGraphic(null);
                return;
            }
            initials.setText(person.name().substring(0, 1) + person.name().charAt(person.name().indexOf(' ') + 1));
            initials.getStyleClass().remove(color);
            color = person.color();
            initials.getStyleClass().add(color);
            name.setText(person.name());
            role.setText(person.role());
            setAccessibleText(person.name() + ", " + person.role());
            setGraphic(card);
        }
    }
}
