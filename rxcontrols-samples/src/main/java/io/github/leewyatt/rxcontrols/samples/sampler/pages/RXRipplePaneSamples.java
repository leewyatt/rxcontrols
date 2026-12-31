package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXRipplePane;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.fixedWidth;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.iconBadge;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.wrapped;

/**
 * The RXRipplePane page: project cards, settings rows, colored quick-action tiles,
 * round player buttons with centered ripples and a card that ripples from code.
 */
public final class RXRipplePaneSamples {

    private RXRipplePaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXRipplePane.description"),
                List.of(
                        SampleCard.wide(example("RXRipplePane.projectCards.title"),
                                example("RXRipplePane.projectCards.hint"),
                                projects(life)),
                        SampleCard.medium(example("RXRipplePane.settingsRows.title"),
                                example("RXRipplePane.settingsRows.hint"),
                                settings()),
                        SampleCard.medium(example("RXRipplePane.quickActions.title"),
                                example("RXRipplePane.quickActions.hint"),
                                quickActions()),
                        SampleCard.medium(example("RXRipplePane.roundButtons.title"),
                                example("RXRipplePane.roundButtons.hint"),
                                player()),
                        SampleCard.medium(example("RXRipplePane.rippleFromCode.title"),
                                example("RXRipplePane.rippleFromCode.hint"),
                                inbox())),
                MotionKit.STYLESHEET);
    }

    // ==================== Project cards ====================

    private static Node projects(SampleLifecycle life) {
        Label status = text(ui("RXRipplePane.pickAProjectToOpenIt"), "muted");
        List<RXRipplePane> cards = List.of(
                project(ui("common.websiteRedesign"), ui("RXRipplePane.12TasksDueFriday"), "palette-icon", "rose", status),
                project(ui("common.mobileApp"), ui("RXRipplePane.28TasksInReview"), "phone-icon", "teal", status),
                project(ui("common.paymentsApi"), ui("RXRipplePane.7TasksOnTrack"), "code-icon", "indigo", status));
        HBox row = new HBox(14.0);
        row.setAlignment(Pos.CENTER);
        Timeline preview = new Timeline();
        Duration start = Duration.millis(400.0);
        for (RXRipplePane card : cards) {
            row.getChildren().add(card);
            preview.getKeyFrames().add(new KeyFrame(start, event -> card.playRipple()));
            start = start.add(Duration.millis(120.0));
        }
        life.whenShown(preview::playFromStart);
        life.whenHidden(preview::stop);

        VBox box = new VBox(12.0, row, status);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static RXRipplePane project(String name, String detail, String iconClass, String color, Label status) {
        VBox content = new VBox(10.0, iconBadge(iconClass, color), text(name, "copy-strong"), text(detail, "muted"));
        RXRipplePane card = new RXRipplePane(content);
        card.getStyleClass().addAll("project-card", color);
        card.setPrefWidth(170.0);
        card.setOnMouseClicked(event -> status.setText(ui("RXRipplePane.opened").formatted(name)));
        return card;
    }

    // ==================== Settings rows ====================

    private static Node settings() {
        Label status = text(ui("RXRipplePane.pickASettingToOpenIt"), "muted");
        VBox list = new VBox(
                row(ui("common.notifications"), ui("RXRipplePane.soundsAndBadges"), "bell-icon", "rose", status),
                row(ui("common.privacy"), ui("RXRipplePane.whoCanSeeYourProfile"), "lock-icon", "teal", status),
                row(ui("common.storage"), ui("RXRipplePane.184GbOf50Gb"), "cloud-icon", "sky", status),
                row(ui("common.appearance"), ui("RXRipplePane.lightDarkOrAutomatic"), "palette-icon", "violet", status));
        list.getStyleClass().add("settings-list");
        VBox box = new VBox(12.0, list, status);
        box.setAlignment(Pos.CENTER);
        return fixedWidth(box, 250.0);
    }

    private static Node row(String title, String detail, String iconClass, String color, Label status) {
        Region chevron = icon("chevron-icon");
        HBox content = new HBox(10.0, iconBadge(iconClass, color),
                new VBox(1.0, text(title, "copy"), text(detail, "muted")), spacer(), chevron);
        content.setAlignment(Pos.CENTER_LEFT);
        RXRipplePane row = new RXRipplePane(content);
        row.getStyleClass().add("settings-row");
        row.setOnMouseClicked(event -> status.setText(ui("RXRipplePane.opened").formatted(title)));
        return row;
    }

    // ==================== Quick actions ====================

    private static Node quickActions() {
        Label status = text(ui("common.pickAnAction"), "muted");
        TilePane tiles = new TilePane(10.0, 10.0,
                tile(ui("RXRipplePane.scan"), "scan-icon", "sky", status),
                tile(ui("RXRipplePane.pay"), "card-icon", "violet", status),
                tile(ui("RXRipplePane.transfer"), "swap-icon", "orange", status),
                tile(ui("RXRipplePane.topUp"), "plus-icon", "lime", status));
        tiles.setPrefColumns(2);
        tiles.setMaxWidth(Region.USE_PREF_SIZE);
        VBox box = new VBox(12.0, tiles, status);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node tile(String name, String iconClass, String color, Label status) {
        VBox content = new VBox(6.0, icon(iconClass, "on-color"), text(name, "on-color-text"));
        content.setAlignment(Pos.CENTER_LEFT);
        RXRipplePane tile = new RXRipplePane(content);
        tile.getStyleClass().addAll("action-tile", color);
        tile.setPrefSize(112.0, 76.0);
        tile.setOnMouseClicked(event -> status.setText(ui("RXRipplePane.picked").formatted(name)));
        return tile;
    }

    // ==================== Round buttons ====================

    private static Node player() {
        Label status = text(ui("RXRipplePane.pressPlay"), "muted");
        RXRipplePane play = roundButton("play-icon", "big");
        boolean[] playing = {false};
        play.setOnMouseClicked(event -> {
            playing[0] = !playing[0];
            Node glyph = play.getContent();
            glyph.getStyleClass().removeAll("play-icon", "pause-icon");
            glyph.getStyleClass().add(playing[0] ? "pause-icon" : "play-icon");
            status.setText(playing[0] ? ui("RXRipplePane.playing") : ui("common.paused"));
        });
        RXRipplePane previous = roundButton("previous-icon", "small");
        previous.setOnMouseClicked(event -> status.setText(ui("RXRipplePane.previousSong")));
        RXRipplePane next = roundButton("next-icon", "small");
        next.setOnMouseClicked(event -> status.setText(ui("RXRipplePane.nextSong")));
        HBox controls = new HBox(16.0, previous, play, next);
        controls.setAlignment(Pos.CENTER);
        VBox box = new VBox(12.0, text("Paper Boats", "headline"), text("The Quiet Hours", "muted"), controls,
                status);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static RXRipplePane roundButton(String iconClass, String size) {
        Region glyph = icon(iconClass);
        glyph.setMouseTransparent(true);
        RXRipplePane button = new RXRipplePane(glyph);
        button.getStyleClass().addAll("round-button", size);
        button.setRippleCentered(true);
        button.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return button;
    }

    // ==================== Ripple from code ====================

    private static Node inbox() {
        int[] unread = {2};
        Label count = text(ui("RXRipplePane.unread").formatted(unread[0]), "muted");
        Label preview = wrapped(ui("RXRipplePane.leeWyattTheCabinIsBooked"), "copy");
        HBox content = new HBox(10.0, iconBadge("mail-icon", "amber"), new VBox(2.0, text(ui("common.inbox"), "copy-strong"),
                count, preview));
        content.setAlignment(Pos.TOP_LEFT);
        RXRipplePane card = new RXRipplePane(content);
        card.getStyleClass().add("message-card");

        String[] messages = {ui("RXRipplePane.miaChenCanYouSendThe"), ui("RXRipplePane.samOrtizLunchAt1At"),
            ui("RXRipplePane.leeWyattBringTheBlueTent")};
        RXButton simulate = plain(ui("RXRipplePane.simulateANewMessage"));
        simulate.setOnAction(event -> {
            preview.setText(messages[unread[0] % messages.length]);
            unread[0]++;
            count.setText(ui("RXRipplePane.unread").formatted(unread[0]));
            card.playRipple();
        });
        VBox box = new VBox(14.0, card, simulate);
        box.setAlignment(Pos.CENTER);
        return fixedWidth(box, 250.0);
    }
}
