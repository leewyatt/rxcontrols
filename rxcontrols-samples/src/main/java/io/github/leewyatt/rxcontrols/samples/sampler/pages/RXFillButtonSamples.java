package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAnimationTrigger;
import io.github.leewyatt.rxcontrols.RXFillButton;
import io.github.leewyatt.rxcontrols.animation.fill.FillAnimation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * Shows button sweeps in different directions, colors and shapes, on press and in a mailbox side menu.
 */
public final class RXFillButtonSamples {

    private RXFillButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "An outlined button whose color sweeps in to fill it on hover, in one of twelve directions.",
                List.of("Use a sweep for calls to action on cards or for navigation buttons in a side menu.",
                        "For a quieter link-like action, use RXLineButton."),
                List.of(
                        SampleCard.wide("Sweep directions",
                                "Hover each button; fillAnimation picks how the color enters.",
                                fill("Left to right", FillAnimation.LEFT_TO_RIGHT),
                                fill("Center out", FillAnimation.CENTER_OUT),
                                fill("Edges in", FillAnimation.EDGES_IN),
                                fill("Circle", FillAnimation.CIRCLE),
                                fill("Corners in", FillAnimation.CORNERS_IN),
                                fill("Zigzag", FillAnimation.ZIGZAG)),
                        SampleCard.medium("Vertical sweeps",
                                "The same sweeps run top to bottom, bottom to top or out from the middle line.",
                                row(fill("Top down", FillAnimation.TOP_TO_BOTTOM),
                                        fill("Bottom up", FillAnimation.BOTTOM_TO_TOP),
                                        fill("Middle", FillAnimation.CENTER_OUT_VERTICAL))),
                        SampleCard.medium("Colors",
                                "-rx-fill colors the outline, the text and the sweep in one value.",
                                row(colored("Confirm", "success"), colored("Retry", "warning"),
                                        colored("Remove", "danger"))),
                        SampleCard.medium("Pill shape",
                                "The sweep follows the background radius, so a pill fills as a pill.",
                                row(pill("Subscribe", FillAnimation.CENTER_OUT),
                                        pill("Follow", FillAnimation.LEFT_TO_RIGHT))),
                        SampleCard.medium("Fill on press",
                                "With the PRESSED trigger the sweep plays while the button is held down.",
                                pressed()),
                        SampleCard.wide("Side menu",
                                "Hover a folder to highlight its icon and text together. Click it to preview a message.",
                                sideMenu())),
                ButtonIcons.STYLESHEET);
    }

    private static Node row(Node... buttons) {
        return new HBox(10.0, buttons);
    }

    private static RXFillButton fill(String text, FillAnimation animation) {
        RXFillButton button = new RXFillButton(text);
        button.setFillAnimation(animation);
        return button;
    }

    private static RXFillButton colored(String text, String color) {
        RXFillButton button = new RXFillButton(text);
        button.getStyleClass().add(color);
        return button;
    }

    private static RXFillButton pill(String text, FillAnimation animation) {
        RXFillButton button = fill(text, animation);
        button.getStyleClass().add("pill");
        return button;
    }

    private static Node pressed() {
        RXFillButton button = new RXFillButton("Hold me");
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setFillAnimation(FillAnimation.BOTTOM_TO_TOP);
        return button;
    }

    // ==================== Side menu ====================

    private static Node sideMenu() {
        record Folder(String name, String icon, String subject, String snippet) {
        }
        List<Folder> folders = List.of(
                new Folder("Inbox", "inbox-icon", "Design review", "Can we meet at 10 tomorrow to review the new icons?"),
                new Folder("Starred", "star-icon", "Train tickets", "Your train leaves Kyoto at 9:15 on Saturday."),
                new Folder("Drafts", "note-icon", "Weekend plans", "How about a walk along the river after lunch?"),
                new Folder("Archive", "archive-icon", "Photo prints", "Your prints are ready for pickup at the studio."));

        Label folderName = new Label();
        folderName.getStyleClass().add("folder-name");
        Label subject = new Label();
        subject.getStyleClass().add("subject");
        subject.setWrapText(true);
        Label snippet = new Label();
        snippet.setWrapText(true);
        VBox preview = new VBox(8.0, folderName, subject, snippet);
        preview.getStyleClass().add("preview");
        preview.setAlignment(Pos.CENTER_LEFT);
        preview.setPrefWidth(284.0);
        Consumer<Folder> open = folder -> {
            folderName.setText(folder.name());
            subject.setText(folder.subject());
            snippet.setText(folder.snippet());
        };

        VBox folderMenu = new VBox(2.0);
        folderMenu.getStyleClass().add("folder-menu");
        folderMenu.setPrefWidth(148.0);
        for (Folder folder : folders) {
            RXFillButton button = new RXFillButton(folder.name(), ButtonIcons.icon(folder.icon()));
            button.setAlignment(Pos.CENTER_LEFT);
            button.setGraphicTextGap(10.0);
            button.setMinWidth(Region.USE_PREF_SIZE);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setOnAction(event -> open.accept(folder));
            folderMenu.getChildren().add(button);
        }
        open.accept(folders.get(0));
        HBox mailbox = new HBox(folderMenu, preview);
        mailbox.getStyleClass().add("mailbox");
        return mailbox;
    }
}
