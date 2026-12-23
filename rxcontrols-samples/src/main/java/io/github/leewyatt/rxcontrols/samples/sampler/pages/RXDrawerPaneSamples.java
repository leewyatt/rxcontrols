package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXDrawerPane;
import io.github.leewyatt.rxcontrols.RXDrawerPane.DrawerMode;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.iconButton;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.pill;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXDrawerPane page: order details sliding in from the right over a dimmed list,
 * a navigation menu from the left, and the same filter panel twice, once pushing the
 * product grid aside and once sliding over it, and a cross of buttons that opens the
 * drawer from each of the four sides. The first drawers start open; while one is
 * closed, a border beam runs round the button that opens it again.
 */
public final class RXDrawerPaneSamples {

    private static final double FRAME_WIDTH = 440.0;
    private static final double FRAME_HEIGHT = 300.0;
    private static final double SIDE_BUTTON_WIDTH = 90.0;
    private static final Color BEAM_COLOR = Color.web("#8b5cf6");

    private RXDrawerPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXDrawerPane.description"),
                List.of(example("RXDrawerPane.usage1"),
                        example("RXDrawerPane.usage2")),
                List.of(
                        SampleCard.large(example("RXDrawerPane.orderDetails.title"),
                                example("RXDrawerPane.orderDetails.hint"),
                                orders()),
                        SampleCard.large(example("RXDrawerPane.navigationMenu.title"),
                                example("RXDrawerPane.navigationMenu.hint"),
                                menu()),
                        SampleCard.large(example("RXDrawerPane.filtersThatPush.title"),
                                example("RXDrawerPane.filtersThatPush.hint"),
                                filters(DrawerMode.PUSH)).ribbon(ui("common.push")),
                        SampleCard.large(example("RXDrawerPane.filtersThatOverlay.title"),
                                example("RXDrawerPane.filtersThatOverlay.hint"),
                                filters(DrawerMode.OVERLAY)).ribbon(ui("RXDrawerPane.overlay")),
                        SampleCard.canvas(example("RXDrawerPane.fourSides.title"),
                                example("RXDrawerPane.fourSides.hint"),
                                sides())),
                NavKit.STYLESHEET);
    }

    // ==================== Order details ====================

    private static Node orders() {
        String[][] ordersData = {
                {"#1042", ui("common.deskLamp"), ui("RXDrawerPane.price").formatted(39), ui("common.shipped"), "sky"},
                {"#1041", ui("common.woolThrow"), ui("RXDrawerPane.price").formatted(54), ui("common.delivered"), "lime"},
                {"#1040", ui("common.teaSet"), ui("RXDrawerPane.price").formatted(46), ui("RXDrawerPane.processing"), "amber"},
                {"#1039", ui("common.wallClock"), ui("RXDrawerPane.price").formatted(27), ui("common.delivered"), "lime"},
                {"#1038", ui("common.plantPot"), ui("RXDrawerPane.price").formatted(18), ui("common.refunded"), "rose"}};
        RXDrawerPane drawer = new RXDrawerPane();
        drawer.setPrefDrawerWidth(230.0);

        Label number = text("", "page-title");
        Label product = text("", "copy");
        Label total = text("", "headline");
        StackPane status = new StackPane();
        status.setAlignment(Pos.CENTER_LEFT);
        StackPane close = iconButton("close-icon");
        close.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> drawer.close());
        HBox head = new HBox(number, spacer(), close);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox details = new VBox(10.0, head, status, text(ui("RXDrawerPane.item"), "muted"), product,
                text(ui("common.total"), "muted"), total, spacer(), closeButton(drawer));
        details.setPadding(new Insets(14.0, 16.0, 16.0, 16.0));
        drawer.setDrawerContent(details);

        Consumer<String[]> show = order -> {
            number.setText(ui("RXDrawerPane.order").formatted(order[0]));
            product.setText(order[1]);
            total.setText(order[2]);
            status.getChildren().setAll(pill(order[3], order[4]));
        };
        VBox list = new VBox(2.0);
        list.setPadding(new Insets(10.0, 12.0, 10.0, 12.0));
        list.getChildren().add(text(ui("RXDrawerPane.recentOrders"), "headline", "list-title"));
        for (String[] order : ordersData) {
            Runnable open = () -> {
                show.accept(order);
                drawer.show();
            };
            RXButton detailsButton = plain(ui("common.details"));
            detailsButton.setOnAction(event -> open.run());
            VBox item = new VBox(text(order[0], "muted"), text(order[1], "copy"));
            VBox summary = new VBox(text(order[2], "copy"), pill(order[3], order[4]));
            summary.setAlignment(Pos.CENTER_RIGHT);
            HBox row = new HBox(10.0, item, spacer(), summary, detailsButton);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().addAll("list-row", "clickable");
            row.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> open.run());
            list.getChildren().add(row);
        }
        drawer.setContent(list);
        show.accept(ordersData[0]);
        drawer.show();
        return frame(FRAME_WIDTH, FRAME_HEIGHT, drawer);
    }

    // ==================== Navigation menu ====================

    private static Node menu() {
        RXDrawerPane drawer = new RXDrawerPane();
        drawer.setSide(Side.LEFT);
        drawer.setPrefDrawerWidth(200.0);

        Label title = text(ui("common.home"), "page-title");
        StackPane burger = iconButton("menu-icon");
        burger.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> drawer.show());
        HBox bar = new HBox(10.0, beckon(burger, drawer), title);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");
        VBox body = new VBox(8.0, text(ui("RXDrawerPane.choosePage"), "muted"),
                placeholder(260.0), placeholder(200.0), placeholder(230.0));
        body.setPadding(new Insets(14.0, 16.0, 14.0, 16.0));
        BorderPane page = new BorderPane(body);
        page.setTop(bar);
        drawer.setContent(page);

        VBox items = new VBox(2.0);
        items.setPadding(new Insets(12.0, 8.0, 12.0, 8.0));
        Label brand = text("Northwind", "headline", "list-title");
        items.getChildren().add(brand);
        String[][] pages = {{ui("common.home"), "home-icon"}, {ui("common.inbox"), "inbox-icon"}, {ui("common.calendar"),
                "calendar-icon"},
                {ui("common.files"), "folder-icon"}, {ui("common.settings"), "settings-icon"}};
        for (String[] entry : pages) {
            HBox row = new HBox(12.0, icon(entry[1]), text(entry[0], "copy"));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().addAll("menu-row", "clickable");
            row.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                title.setText(entry[0]);
                drawer.close();
            });
            items.getChildren().add(row);
        }
        items.getChildren().addAll(spacer(), closeButton(drawer));
        drawer.setDrawerContent(items);
        drawer.show();
        return frame(FRAME_WIDTH, FRAME_HEIGHT, drawer);
    }

    // ==================== Filters ====================

    // One builder for both filter cards, so they differ in the drawer mode and backdrop
    // alone: a pushed grid stays usable, an overlaid one is dimmed and closes on a click.
    private static Node filters(DrawerMode mode) {
        RXDrawerPane drawer = new RXDrawerPane();
        drawer.setSide(Side.LEFT);
        drawer.setDrawerMode(mode);
        drawer.setBackdropVisible(mode == DrawerMode.OVERLAY);
        drawer.setPrefDrawerWidth(150.0);

        VBox panel = new VBox(10.0, text(ui("common.filters"), "headline"),
                filter(ui("common.inStock")), filter(ui("common.onSale")), filter(ui("common.freeShipping")),
                spacer(), closeButton(drawer));
        panel.setPadding(new Insets(14.0));
        drawer.setDrawerContent(panel);

        String[] colors = {"amber", "sky", "pink", "teal", "violet", "orange", "lime", "indigo"};
        RXButton open = plain(ui("RXDrawerPane.openDrawer"));
        open.setGraphic(icon("tune-icon"));
        open.setOnAction(event -> drawer.show());
        Label count = wrapped(ui("common.products").formatted(colors.length), "headline");
        HBox bar = new HBox(10.0, count, spacer(), beckon(open, drawer));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");

        RXFlowPane grid = new RXFlowPane(10.0, 10.0);
        grid.setPadding(new Insets(12.0));
        for (String color : colors) {
            StackPane tile = new StackPane(icon("photo-icon", "on-color"));
            tile.getStyleClass().addAll("tile", "product-tile", color);
            grid.getChildren().add(tile);
        }
        BorderPane page = new BorderPane(grid);
        page.setTop(bar);
        drawer.setContent(page);
        drawer.show();
        return frame(FRAME_WIDTH, FRAME_HEIGHT, drawer);
    }

    private static RXCheckBox filter(String text) {
        RXCheckBox filter = new RXCheckBox(text);
        filter.setWrapText(true);
        return filter;
    }

    // ==================== Four sides ====================

    private static Node sides() {
        RXDrawerPane drawer = new RXDrawerPane();
        drawer.setPrefDrawerWidth(220.0);
        drawer.setPrefDrawerHeight(120.0);

        Label from = text("", "headline");
        Label property = text("", "muted");
        RXButton close = solid(ui("RXDrawerPane.close"), "indigo");
        close.setOnAction(event -> drawer.close());
        VBox panel = new VBox(8.0, from, property, close);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(14.0));
        drawer.setDrawerContent(panel);

        // The backdrop covers the buttons while the drawer is open, so the side only
        // changes once it has closed.
        GridPane cross = new GridPane();
        cross.setHgap(10.0);
        cross.setVgap(10.0);
        cross.setAlignment(Pos.CENTER);
        cross.add(sideButton(ui("common.top"), Side.TOP, drawer, from, property), 1, 0);
        cross.add(sideButton(ui("common.left"), Side.LEFT, drawer, from, property), 0, 1);
        cross.add(text(ui("RXDrawerPane.pickASide"), "muted"), 1, 1);
        cross.add(sideButton(ui("common.right"), Side.RIGHT, drawer, from, property), 2, 1);
        cross.add(sideButton(ui("common.bottom"), Side.BOTTOM, drawer, from, property), 1, 2);
        for (Node node : cross.getChildren()) {
            GridPane.setHalignment(node, HPos.CENTER);
        }
        drawer.setContent(cross);
        return wideFrame(FRAME_HEIGHT, drawer);
    }

    private static Node sideButton(String name, Side side, RXDrawerPane drawer, Label from, Label property) {
        RXButton button = plain(name);
        button.setPrefWidth(SIDE_BUTTON_WIDTH);
        button.setOnAction(event -> {
            from.setText(switch (side) {
                case TOP -> ui("RXDrawerPane.fromTop");
                case RIGHT -> ui("RXDrawerPane.fromRight");
                case BOTTOM -> ui("RXDrawerPane.fromBottom");
                case LEFT -> ui("RXDrawerPane.fromLeft");
            });
            property.setText("side = " + side.name());
            drawer.setSide(side);
            drawer.show();
        });
        return button;
    }

    // ==================== Shared ====================

    private static RXButton closeButton(RXDrawerPane drawer) {
        RXButton close = solid(ui("RXDrawerPane.close"), "sky");
        close.setMaxWidth(Double.MAX_VALUE);
        close.setOnAction(event -> drawer.close());
        return close;
    }

    // A beam runs round the button that brings the drawer back, only while it is closed.
    private static Node beckon(Node button, RXDrawerPane drawer) {
        RXBorderBeam beam = new RXBorderBeam(button);
        beam.setBeamFill(BEAM_COLOR);
        beam.setBeamSize(30.0);
        beam.setLineWidth(1.5);
        beam.setCycleDuration(Duration.seconds(2.5));
        beam.activeProperty().bind(drawer.showingProperty().not());
        beam.setMinWidth(Region.USE_PREF_SIZE);
        beam.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return beam;
    }

    private static Region placeholder(double width) {
        Region line = new Region();
        line.getStyleClass().add("placeholder-line");
        line.setPrefWidth(width);
        line.setMaxWidth(Region.USE_PREF_SIZE);
        return line;
    }
}
