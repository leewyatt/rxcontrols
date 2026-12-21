package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXCommandPalette page: the commands of a small mail client, with sections, icons, key
 * hints and a command with choices, and a list of projects in which each one is a command.
 * Both palettes open from a button inside their own screen and leave the keys of the
 * window alone.
 */
public final class RXCommandPaletteSamples {

    private RXCommandPaletteSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A searchable list of everything an application can do, opened over the window and driven by the keyboard.",
                List.of("Give users of a large application one place to reach every page, action and setting by name.",
                        "For a handful of commands that belong to one control, use RXMenuButton. To search data, use RXSearchField."),
                List.of(
                        SampleCard.canvas("Mail client",
                                "Type “urgent” to find “Flag message” by a keyword, or pick “Move to folder” for its choices. "
                                        + "What you run comes first the next time.",
                                mailClient()),
                        SampleCard.canvas("Switch project",
                                "One command for each project, found by its name, its team or its short code, such as “wr”.",
                                projects())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Mail client ====================

    private static Node mailClient() {
        Label folder = text("Inbox", "copy-strong");
        RXButton open = solid("Find a command");
        StackPane screen = screen(new VBox(6.0, text("Quarterly report", "headline"), folder), open);

        RXCommand reply = command("Reply", "Message", "send-icon", "Shortcut+R", open, "Replying to the message");
        reply.getKeywords().add("answer");
        RXCommand flag = command("Flag message", "Message", "star-icon", "Shortcut+L", open, "Message flagged");
        flag.getKeywords().addAll("urgent", "important", "star");
        RXCommand delete = command("Delete message", "Message", "delete-icon", null, open, "Message deleted");
        delete.getKeywords().addAll("remove", "trash");

        RXCommand move = new RXCommand("Move to folder");
        move.setSection("Message");
        move.setGraphic(icon("folder-icon"));
        for (String name : List.of("Inbox", "Invoices", "Travel", "Archive")) {
            move.getChildren().add(new RXCommand(name, event -> folder.setText(name)));
        }

        RXCommand compose = command("New message", "Mailbox", "mail-icon", "Shortcut+N", open, "New message started");
        compose.getKeywords().addAll("compose", "write");
        RXCommand snooze = command("Mute notifications", "Mailbox", "bell-icon", null, open, "Notifications muted");
        snooze.getKeywords().addAll("silent", "do not disturb");
        RXCommand offline = command("Work offline", "Mailbox", "cloud-off-icon", null, open, "Working offline");

        RXCommandPalette palette = new RXCommandPalette();
        palette.getCommands().addAll(reply, flag, move, delete, compose, snooze, offline);
        open.setOnAction(event -> palette.show(open));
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
        Label current = text("Website relaunch", "headline");
        Label team = text("Marketing", "muted");
        RXButton open = solid("Switch project");
        StackPane screen = screen(new VBox(6.0, current, team), open);

        RXCommandPalette palette = new RXCommandPalette();
        palette.setPromptText("Project, team or short code");
        palette.setRecentCapacity(2);
        String[][] projects = {
                {"Website relaunch", "Marketing", "wr"},
                {"Mobile banking app", "Finance", "mba"},
                {"Customer survey", "Marketing", "cs"},
                {"Warehouse robots", "Logistics", "whr"},
                {"Annual report", "Finance", "ar"},
                {"Delivery tracking", "Logistics", "dt"}};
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
