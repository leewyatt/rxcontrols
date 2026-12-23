package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.Choice;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.menu;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.picker;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.widthFrame;

/**
 * The RXTilePane page: an app launcher in a resizable frame with menus for the tile size,
 * a column cap and the gap, product tiles with each itemsJustify mode and a filtered
 * project grid whose tiles glide.
 */
public final class RXTilePaneSamples {

    private static final double TILE_SIZE = 92.0;

    private RXTilePaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTilePane.description"),
                List.of(example("RXTilePane.usage1"),
                        example("RXTilePane.usage2")),
                List.of(
                        SampleCard.canvas(example("RXTilePane.appLauncher.title"),
                                example("RXTilePane.appLauncher.hint"),
                                launcher()),
                        SampleCard.canvas(example("RXTilePane.spareWidth.title"),
                                example("RXTilePane.spareWidth.hint"),
                                products()),
                        SampleCard.canvas(example("RXTilePane.filteredProjects.title"),
                                example("RXTilePane.filteredProjects.hint"),
                                projects())),
                LayoutKit.STYLESHEET);
    }

    // ==================== App launcher ====================

    private static Node launcher() {
        String[][] appsData = {
            {ui("common.mail"), "mail-icon", "sky"}, {ui("common.calendar"), "calendar-icon", "rose"},
                    {ui("common.photos"), "image-icon", "amber"},
            {ui("common.music"), "music-icon", "pink"}, {ui("RXTilePane.maps"), "map-icon", "lime"},
                    {ui("RXTilePane.notes"), "note-icon", "orange"},
            {ui("common.files"), "folder-icon", "indigo"}, {ui("RXTilePane.weather"), "sun-icon", "teal"},
                    {ui("RXTilePane.settings"), "settings-icon", "violet"},
            {ui("RXTilePane.camera"), "camera-icon", "rose"}, {ui("RXTilePane.clock"), "clock-icon", "slate"},
                    {ui("common.chat"), "chat-icon", "sky"}};
        RXTilePane tiles = new RXTilePane();
        tiles.setPrefTileWidth(TILE_SIZE);
        tiles.setPrefTileHeight(TILE_SIZE);
        tiles.setHgap(8.0);
        tiles.setVgap(8.0);
        // A fading item is still a child but no longer a target for Remove last.
        ObservableList<Node> apps = FXCollections.observableArrayList();
        int[] next = {0};
        for (; next[0] < appsData.length; next[0]++) {
            apps.add(app(appsData[next[0]]));
        }
        tiles.getChildren().setAll(apps);
        Label columns = text("", "frame-size");
        columns.textProperty().bind(Bindings.createStringBinding(
                () -> count("common.column", tiles.getActualColumnCount()), tiles.actualColumnCountProperty()));
        columns.setMinWidth(Region.USE_PREF_SIZE);

        // Computed sizes every tile by the largest app instead of a fixed square.
        RXMenuButton size = menu(ui("common.tileSize"), 1, value -> {
                    tiles.setPrefTileWidth(value);
                    tiles.setPrefTileHeight(value);
                },
                new Choice<>("72", 72.0), new Choice<>("92", TILE_SIZE), new Choice<>("120", 120.0),
                new Choice<>(ui("RXTilePane.computed"), Region.USE_COMPUTED_SIZE));
        RXMenuButton cap = menu(ui("common.maxColumns"), 0, tiles::setMaxColumns,
                new Choice<>(ui("common.any"), 0), new Choice<>("3", 3), new Choice<>("4", 4), new Choice<>("6", 6));
        RXMenuButton gap = menu(ui("common.gap"), 1, value -> {
                    tiles.setHgap(value);
                    tiles.setVgap(value);
                },
                new Choice<>("0", 0.0), new Choice<>("8", 8.0), new Choice<>("16", 16.0));
        RXCheckBox animate = new RXCheckBox(ui("common.animate"));
        animate.selectedProperty().bindBidirectional(tiles.animatedProperty());

        RXButton add = plain(ui("RXTilePane.addApp"));
        add.setOnAction(event -> {
            Node app = app(appsData[next[0]++ % appsData.length]);
            apps.add(app);
            tiles.addAnimated(app);
        });
        RXButton remove = plain(ui("common.removeLast"));
        remove.setOnAction(event -> tiles.removeAnimated(apps.remove(apps.size() - 1)));
        remove.disableProperty().bind(Bindings.isEmpty(apps));
        FocusHandOff.onDisable(remove, add);
        for (Region region : List.of(add, remove)) {
            region.setMinWidth(Region.USE_PREF_SIZE);
        }

        // The layout choices wrap on a narrow card, being a flow pane themselves.
        RXFlowPane choices = new RXFlowPane(8.0, 8.0, size, cap, gap, animate);
        choices.setAnimated(false);
        HBox.setHgrow(choices, Priority.ALWAYS);
        HBox options = new HBox(8.0, choices, add, remove);
        options.setAlignment(Pos.TOP_LEFT);

        VBox frame = widthFrame(tiles, 220.0, columns);
        frame.getChildren().add(1, options);
        return frame;
    }

    private static Node app(String[] app) {
        return app(app[0], app[1], app[2]);
    }

    private static Node app(String name, String iconClass, String color) {
        StackPane badge = new StackPane(icon(iconClass, "on-color"));
        badge.getStyleClass().addAll("app-icon", color);
        badge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox app = new VBox(6.0, badge, text(name, "copy"));
        app.setAlignment(Pos.CENTER);
        app.getStyleClass().add("app-tile");
        return app;
    }

    // ==================== Spare width ====================

    private static Node products() {
        RXTilePane tiles = new RXTilePane();
        tiles.setPrefTileWidth(150.0);
        tiles.setPrefTileHeight(120.0);
        tiles.setMaxTileWidth(210.0);
        tiles.getChildren().addAll(
                product(ui("common.deskLamp"), 39, "amber"),
                product(ui("common.woolThrow"), 64, "rose"),
                product(ui("common.plantPot"), 18, "lime"),
                product(ui("common.wallClock"), 45, "sky"),
                product(ui("common.teaSet"), 52, "teal"));
        RXSegmentedControl<RXItemsJustify> picker = picker(tiles::setItemsJustify,
                RXItemsJustify.START, RXItemsJustify.CENTER, RXItemsJustify.SPACE_EVENLY, RXItemsJustify.STRETCH);
        VBox box = new VBox(14.0, picker, tiles);
        box.setAlignment(Pos.TOP_CENTER);
        return box;
    }

    private static Node product(String name, int price, String color) {
        Region swatch = new Region();
        swatch.getStyleClass().addAll("product-photo", color);
        swatch.setPrefHeight(60.0);
        HBox meta = new HBox(text(name, "copy"), LayoutKit.spacer(), text(ui("common.dollarAmount").formatted(price), "copy-strong"));
        VBox card = new VBox(8.0, swatch, meta);
        card.getStyleClass().add("product");
        return card;
    }

    // ==================== Filtered projects ====================

    private static Node projects() {
        String[][] items = {
            {ui("common.brandRefresh"), ui("common.design"), "pink"}, {ui("common.paymentsApi"), ui("common.code"), "indigo"},
            {ui("RXTilePane.springAlbum"), ui("common.music"), "amber"}, {ui("RXTilePane.iconSet"), ui("common.design"), "rose"},
            {ui("common.mobileApp"), ui("common.code"), "sky"}, {ui("RXTilePane.podcastIntro"), ui("common.music"), "orange"},
            {ui("RXTilePane.landingPage"), ui("common.design"), "violet"}, {ui("RXTilePane.dataImport"), ui("common.code"), "teal"},
            {ui("RXTilePane.liveSession"), ui("common.music"), "lime"}};
        RXTilePane tiles = new RXTilePane();
        tiles.setPrefTileWidth(150.0);
        tiles.setPrefTileHeight(70.0);
        tiles.setMaxTileWidth(220.0);
        tiles.setItemsJustify(RXItemsJustify.STRETCH);
        for (String[] item : items) {
            Region stripe = new Region();
            stripe.getStyleClass().addAll("project-stripe", item[2]);
            stripe.setPrefWidth(4.0);
            VBox copy = new VBox(2.0, text(item[0], "copy-strong"), text(item[1], "muted"));
            copy.setAlignment(Pos.CENTER_LEFT);
            HBox card = new HBox(10.0, stripe, copy);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("project");
            card.setUserData(item[1]);
            tiles.getChildren().add(card);
        }
        RXSegmentedControl<String> picker = picker(category -> {
            for (Node card : tiles.getChildren()) {
                boolean shown = ui("common.all").equals(category) || category.equals(card.getUserData());
                card.setVisible(shown);
                card.setManaged(shown);
            }
        }, ui("common.all"), ui("common.design"), ui("common.code"), ui("common.music"));
        VBox box = new VBox(14.0, picker, tiles);
        box.setAlignment(Pos.TOP_CENTER);
        box.setMinHeight(Region.USE_PREF_SIZE);
        return box;
    }
}
