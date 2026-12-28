package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXCommandPalette page: the commands of a small mail client, with sections, icons, key
 * hints and a command with choices, and a list of projects in which each one is a command.
 * Both palettes open from a button inside their own screen and leave the keys of the
 * window alone; the one of the mail client is also open each time the page is shown.
 */
public final class RXCommandPaletteSamples {

    private RXCommandPaletteSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the page lifecycle, which opens the palette of the mail client
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXCommandPalette.description"),
                List.of(
                        SampleCard.canvas(example("RXCommandPalette.mailClient.title"),
                                example("RXCommandPalette.mailClient.hint"),
                                mailClient(life)),
                        SampleCard.canvas(example("RXCommandPalette.switchProject.title"),
                                example("RXCommandPalette.switchProject.hint"),
                                projects())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Mail client ====================

    private static Node mailClient(SampleLifecycle life) {
        Label folder = text(ui("common.inbox"), "copy-strong");
        RXButton open = solid(ui("RXCommandPalette.findACommand"));
        StackPane screen = screen(new VBox(6.0, text(ui("RXCommandPalette.quarterlyReport"), "headline"), folder), open);

        RXCommand reply = command(ui("RXCommandPalette.reply"), ui("RXCommandPalette.message"), "send-icon", "Shortcut+R", open,
                ui("RXCommandPalette.replyingToTheMessage"));
        reply.getKeywords().add("answer");
        RXCommand flag = command(ui("RXCommandPalette.flagMessage"), ui("RXCommandPalette.message"), "star-icon", "Shortcut+L", open,
                ui("RXCommandPalette.messageFlagged"));
        flag.getKeywords().addAll("urgent", "important", "star");
        RXCommand delete = command(ui("RXCommandPalette.deleteMessage"), ui("RXCommandPalette.message"), "delete-icon", null, open,
                ui("RXCommandPalette.messageDeleted"));
        delete.getKeywords().addAll("remove", "trash");

        RXCommand move = new RXCommand(ui("common.moveToFolder"));
        move.setSection(ui("RXCommandPalette.message"));
        move.setGraphic(icon("folder-icon"));
        for (String name : List.of(ui("common.inbox"), ui("RXCommandPalette.invoices"), ui("common.travel"), ui("common.archive"))) {
            move.getChildren().add(new RXCommand(name, event -> folder.setText(name)));
        }

        RXCommand compose = command(ui("RXCommandPalette.newMessage"), ui("RXCommandPalette.mailbox"), "mail-icon",
                "Shortcut+N", open, ui("RXCommandPalette.newMessageStarted"));
        compose.getKeywords().addAll("compose", "write");
        RXCommand snooze = command(ui("RXCommandPalette.muteNotifications"), ui("RXCommandPalette.mailbox"), "bell-icon",
                null, open, ui("RXCommandPalette.notificationsMuted"));
        snooze.getKeywords().addAll("silent", "do not disturb");
        RXCommand offline = command(ui("RXCommandPalette.workOffline"), ui("RXCommandPalette.mailbox"), "cloud-off-icon",
                null, open, ui("RXCommandPalette.workingOffline"));

        RXCommandPalette palette = new RXCommandPalette();
        palette.getCommands().addAll(reply, flag, move, delete, compose, snooze, offline);
        open.setOnAction(event -> palette.show(open));
        // The page is still entering its window here; the palette needs it to be there.
        life.whenShown(() -> Platform.runLater(() -> {
            if (open.getScene() != null) {
                palette.show(open);
            }
        }));
        return screen;
    }

    private static RXCommand command(String text, String section, String iconClass, String keys,
                                     Node owner, String message) {
        RXCommand command = new RXCommand(text, event -> RXSnackbars.show(owner, message));
        command.setSection(section);
        command.setGraphic(icon(iconClass));
        if (keys != null) {
            command.setAccelerator(KeyCombination.valueOf(keys));
        }
        return command;
    }

    // ==================== Projects ====================

    private static Node projects() {
        Label current = text(ui("RXCommandPalette.websiteRelaunch"), "headline");
        Label team = text(ui("common.marketing"), "muted");
        RXButton open = solid(ui("RXCommandPalette.switchProject"));
        StackPane screen = screen(new VBox(6.0, current, team), open);

        RXCommandPalette palette = new RXCommandPalette();
        palette.setPromptText(ui("RXCommandPalette.projectTeamOrShortCode"));
        palette.setRecentCapacity(2);
        String[][] projects = {
                {ui("RXCommandPalette.websiteRelaunch"), ui("common.marketing"), "wr"},
                {ui("RXCommandPalette.mobileBankingApp"), ui("RXCommandPalette.finance"), "mba"},
                {ui("RXCommandPalette.customerSurvey"), ui("common.marketing"), "cs"},
                {ui("RXCommandPalette.warehouseRobots"), ui("common.logistics"), "whr"},
                {ui("RXCommandPalette.annualReport"), ui("RXCommandPalette.finance"), "ar"},
                {ui("RXCommandPalette.deliveryTracking"), ui("common.logistics"), "dt"}};
        for (String[] project : projects) {
            RXCommand command = new RXCommand(project[0], event -> {
                current.setText(project[0]);
                team.setText(project[1]);
            });
            command.getKeywords().addAll(project[1], project[2]);
            palette.getCommands().add(command);
        }
        open.setOnAction(event -> palette.show(open));
        return screen;
    }

    // ==================== Helpers ====================

    // The overlay pane keeps the palette of this content inside its screen.
    private static StackPane screen(VBox copy, RXButton open) {
        copy.setAlignment(Pos.CENTER);
        VBox content = new VBox(20.0, copy, open);
        content.setAlignment(Pos.CENTER);
        content.getStyleClass().add("dialog-playground");
        return FeedbackKit.screen(720.0, 500.0, new RXOverlayPane(content));
    }
}
