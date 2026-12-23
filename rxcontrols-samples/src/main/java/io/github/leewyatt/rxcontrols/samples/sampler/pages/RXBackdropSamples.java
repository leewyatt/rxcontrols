package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXImageFit;
import io.github.leewyatt.rxcontrols.RXBackdrop;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.animation.Interpolator;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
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
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXBackdrop page: every card is a small screen with a backdrop over its content,
 * behind a filter panel, a photo preview, a sheet from the bottom, a busy cover and a
 * dialog with a slow fade or none.
 */
public final class RXBackdropSamples {

    private static final Duration SLIDE = Duration.millis(220.0);
    private static final double PANEL_WIDTH = 240.0;

    private RXBackdropSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXBackdrop.description"),
                List.of(example("RXBackdrop.usage1"),
                        example("RXBackdrop.usage2")),
                List.of(
                        SampleCard.canvas(example("RXBackdrop.filterPanel.title"),
                                example("RXBackdrop.filterPanel.hint"),
                                filters()),
                        SampleCard.large(example("RXBackdrop.photoPreview.title"),
                                example("RXBackdrop.photoPreview.hint"),
                                preview()),
                        SampleCard.large(example("RXBackdrop.shareSheet.title"),
                                example("RXBackdrop.shareSheet.hint"),
                                sheet()),
                        SampleCard.large(example("RXBackdrop.busyCover.title"),
                                example("RXBackdrop.busyCover.hint"),
                                busy()),
                        SampleCard.large(example("RXBackdrop.fadeTiming.title"),
                                example("RXBackdrop.fadeTiming.hint"),
                                timing())),
                FeedbackKit.STYLESHEET);
    }

    private static RXBackdrop backdrop() {
        RXBackdrop backdrop = new RXBackdrop();
        backdrop.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        return backdrop;
    }

    // ==================== Filter panel ====================

    private static Node filters() {
        GridPane grid = new GridPane();
        grid.setHgap(12.0);
        grid.setVgap(12.0);
        for (int c = 0; c < 3; c++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / 3.0);
            grid.getColumnConstraints().add(column);
        }
        String[][] products = {
                {ui("common.deskLamp"), ui("common.dollarAmount").formatted(39)},
                {ui("common.woolThrow"), ui("common.dollarAmount").formatted(58)},
                {ui("common.plantPot"), ui("common.dollarAmount").formatted(18)},
                {ui("common.wallClock"), ui("common.dollarAmount").formatted(44)},
                {ui("RXBackdrop.linenPillow"), ui("common.dollarAmount").formatted(26)},
                {ui("RXBackdrop.ceramicMug"), ui("common.dollarAmount").formatted(12)}};
        String[] colors = {"amber", "rose", "lime", "sky", "violet", "teal"};
        for (int i = 0; i < products.length; i++) {
            Region swatch = new Region();
            swatch.getStyleClass().addAll("swatch", colors[i]);
            swatch.setMaxWidth(Double.MAX_VALUE);
            VBox tile = new VBox(6.0, swatch, text(products[i][0], "copy"), text(products[i][1], "muted"));
            tile.getStyleClass().addAll("sample-panel", "padded-small");
            grid.add(tile, i % 3, i / 3);
        }
        RXButton open = solid(ui("common.filters"), "indigo");
        open.setGraphic(icon("tune-icon"));
        HBox toolbar = new HBox(10.0, text(ui("RXBackdrop.homeLiving"), "headline"), spacer(), open);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        VBox page = new VBox(16.0, toolbar, grid);
        page.setPadding(new Insets(20.0));

        RXBackdrop backdrop = backdrop();
        RXButton apply = solid(ui("RXBackdrop.apply"), "indigo");
        VBox panel = new VBox(12.0, text(ui("common.filters"), "headline"),
                new RXCheckBox(ui("common.inStock")), new RXCheckBox(ui("common.freeShipping")), new RXCheckBox(ui("common.onSale")),
                spacerV(), apply);
        panel.getStyleClass().add("side-panel");
        panel.setPrefWidth(PANEL_WIDTH);
        panel.setMaxWidth(PANEL_WIDTH);
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        backdrop.show(false);

        StackPane screen = FeedbackKit.screen(640.0, 380.0, page, backdrop, panel);
        screen.setMaxWidth(720.0);
        open.setOnAction(event -> {
            backdrop.show();
            slide(panel, 0.0);
        });
        Runnable close = () -> {
            backdrop.hide();
            slide(panel, PANEL_WIDTH + 20.0);
        };
        backdrop.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> close.run());
        apply.setOnAction(event -> close.run());
        StackPane canvas = new StackPane(screen);
        canvas.setPadding(new Insets(24.0));
        return canvas;
    }

    private static Region spacerV() {
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private static void slide(Node node, double toX) {
        TranslateTransition transition = new TranslateTransition(SLIDE, node);
        transition.setToX(toX);
        transition.setInterpolator(Interpolator.EASE_BOTH);
        transition.play();
    }

    // ==================== Photo preview ====================

    private static Node preview() {
        RXBackdrop backdrop = backdrop();
        backdrop.getStyleClass().add("dark");
        RXImageView large = new RXImageView();
        large.setImageFit(RXImageFit.CONTAIN);
        large.setMouseTransparent(true);
        large.visibleProperty().bind(backdrop.showingProperty());
        StackPane.setMargin(large, new Insets(20.0));

        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setVgap(10.0);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < 4; i++) {
            Image image = SampleImages.scenery(i + 1);
            RXImageView thumb = new RXImageView(image);
            thumb.setImageFit(RXImageFit.COVER);
            thumb.setImageRadius(8.0);
            thumb.setPrefSize(150.0, 90.0);
            thumb.getStyleClass().addAll("clickable", "thumb");
            thumb.setOnMouseClicked(event -> {
                large.setImage(image);
                backdrop.show();
            });
            grid.add(thumb, i % 2, i / 2);
        }
        backdrop.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> backdrop.hide());
        return FeedbackKit.screen(400.0, 260.0, grid, backdrop, large);
    }

    // ==================== Busy cover ====================

    private static Node busy() {
        TextField name = new TextField(SampleAuthor.NAME);
        TextField handle = new TextField(SampleAuthor.X_HANDLE);
        RXButton send = solid(ui("common.send"), "teal");
        Label state = text("", "muted");
        HBox actions = new HBox(12.0, send, state);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox form = new VBox(8.0, text(ui("common.name"), "muted"), name, text(ui("common.handle"), "muted"), handle, actions);
        form.setMaxSize(260.0, Region.USE_PREF_SIZE);

        RXBackdrop backdrop = backdrop();
        backdrop.getStyleClass().add("light");
        RXDotPulse dots = new RXDotPulse();
        dots.getStyleClass().add("teal");
        dots.setDotSize(10.0);
        Label sending = text(ui("RXBackdrop.sending"), "copy-strong");
        VBox cover = new VBox(12.0, dots, sending);
        cover.setAlignment(Pos.CENTER);
        cover.setMouseTransparent(true);
        cover.visibleProperty().bind(backdrop.showingProperty());

        send.setOnAction(event -> {
            state.setText("");
            backdrop.show();
            PauseTransition wait = new PauseTransition(Duration.seconds(1.8));
            wait.setOnFinished(done -> {
                backdrop.hide();
                state.setText(ui("common.sent"));
            });
            wait.play();
        });
        return FeedbackKit.screen(400.0, 260.0, form, backdrop, cover);
    }

    // ==================== Share sheet ====================

    private static Node sheet() {
        RXButton share = solid(ui("common.share"), "pink");
        share.setGraphic(icon("share-icon"));
        VBox page = new VBox(10.0, text(ui("RXBackdrop.tripToTheCoast"), "headline"),
                text(ui("RXBackdrop.42Photos3Videos"), "muted"), share);
        page.setAlignment(Pos.CENTER);

        RXBackdrop backdrop = backdrop();
        HBox targets = new HBox(18.0, target("link-icon", ui("common.copyLink"), "sky"), target("mail-icon",
                ui("common.email"), "orange"),
                target("chat-icon", ui("common.message"), "lime"), target("more-icon", ui("RXBackdrop.more"), "violet"));
        targets.setAlignment(Pos.CENTER);
        VBox panel = new VBox(14.0, text(ui("RXBackdrop.shareWith"), "copy-strong"), targets);
        panel.getStyleClass().add("bottom-sheet");
        panel.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(panel, Pos.BOTTOM_CENTER);

        StackPane screen = FeedbackKit.screen(400.0, 260.0, page, backdrop, panel);
        panel.translateYProperty().set(200.0);
        share.setOnAction(event -> {
            backdrop.show();
            slideY(panel, 0.0);
        });
        backdrop.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            backdrop.hide();
            slideY(panel, 200.0);
        });
        for (Node node : targets.getChildren()) {
            node.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                backdrop.hide();
                slideY(panel, 200.0);
            });
        }
        return screen;
    }

    private static Node target(String iconClass, String name, String color) {
        StackPane circle = new StackPane(icon(iconClass));
        circle.getStyleClass().addAll("share-target", color);
        circle.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox box = new VBox(6.0, circle, text(name, "muted"));
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("clickable");
        return box;
    }

    private static void slideY(Node node, double toY) {
        TranslateTransition transition = new TranslateTransition(SLIDE, node);
        transition.setToY(toY);
        transition.setInterpolator(Interpolator.EASE_BOTH);
        transition.play();
    }

    // ==================== Fade timing ====================

    private static Node timing() {
        RXButton slow = plain(ui("RXBackdrop.slowFade"));
        RXButton instant = plain(ui("RXBackdrop.noFade"));
        HBox buttons = new HBox(10.0, slow, instant);
        buttons.setAlignment(Pos.CENTER);

        RXBackdrop backdrop = backdrop();
        backdrop.setFadeInDuration(Duration.millis(600.0));
        backdrop.setFadeOutDuration(Duration.millis(400.0));
        Label note = text(ui("RXBackdrop.clickAnywhereToClose"), "copy");
        VBox card = new VBox(6.0, text(ui("RXBackdrop.backdropOn"), "headline"), note);
        card.getStyleClass().addAll("sample-panel", "padded");
        card.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        card.setMouseTransparent(true);
        card.visibleProperty().bind(backdrop.showingProperty());

        slow.setOnAction(event -> backdrop.show());
        instant.setOnAction(event -> backdrop.show(false));
        backdrop.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> backdrop.hide());
        return FeedbackKit.screen(400.0, 260.0, buttons, backdrop, card);
    }
}
