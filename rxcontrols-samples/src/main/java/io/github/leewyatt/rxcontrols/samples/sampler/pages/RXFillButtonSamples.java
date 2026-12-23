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

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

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
                example("RXFillButton.description"),
                List.of(example("RXFillButton.usage1"),
                        example("RXFillButton.usage2")),
                List.of(
                        SampleCard.wide(example("RXFillButton.sweepDirections.title"),
                                example("RXFillButton.sweepDirections.hint"),
                                fill(ui("common.leftToRight"), FillAnimation.LEFT_TO_RIGHT),
                                fill(ui("common.centerOut"), FillAnimation.CENTER_OUT),
                                fill(ui("common.edgesIn"), FillAnimation.EDGES_IN),
                                fill(ui("common.circle"), FillAnimation.CIRCLE),
                                fill(ui("RXFillButton.cornersIn"), FillAnimation.CORNERS_IN),
                                fill(ui("common.zigzag"), FillAnimation.ZIGZAG)),
                        SampleCard.medium(example("RXFillButton.verticalSweeps.title"),
                                example("RXFillButton.verticalSweeps.hint"),
                                row(fill(ui("RXFillButton.topDown"), FillAnimation.TOP_TO_BOTTOM),
                                        fill(ui("RXFillButton.bottomUp"), FillAnimation.BOTTOM_TO_TOP),
                                        fill(ui("RXFillButton.middle"), FillAnimation.CENTER_OUT_VERTICAL))),
                        SampleCard.medium(example("RXFillButton.colors.title"),
                                example("RXFillButton.colors.hint"),
                                row(colored(ui("RXFillButton.confirm"), "success"), colored(ui("common.retry"), "warning"),
                                        colored(ui("RXFillButton.remove"), "danger"))),
                        SampleCard.medium(example("RXFillButton.pillShape.title"),
                                example("RXFillButton.pillShape.hint"),
                                row(pill(ui("RXFillButton.subscribe"), FillAnimation.CENTER_OUT),
                                        pill(ui("common.follow"), FillAnimation.LEFT_TO_RIGHT))),
                        SampleCard.medium(example("RXFillButton.fillOnPress.title"),
                                example("RXFillButton.fillOnPress.hint"),
                                pressed()),
                        SampleCard.wide(example("RXFillButton.sideMenu.title"),
                                example("RXFillButton.sideMenu.hint"),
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
        RXFillButton button = new RXFillButton(ui("RXFillButton.holdMe"));
        button.setAnimationTrigger(RXAnimationTrigger.PRESSED);
        button.setFillAnimation(FillAnimation.BOTTOM_TO_TOP);
        return button;
    }

    // ==================== Side menu ====================

    private static Node sideMenu() {
        record Folder(String name, String icon, String subject, String snippet) {
        }
        List<Folder> folders = List.of(
                new Folder(ui("common.inbox"), "inbox-icon", ui("common.designReview"), ui("RXFillButton.canWeMeetAt10Tomorrow")),
                new Folder(ui("common.starred"), "star-icon", ui("RXFillButton.trainTickets"),
                        ui("RXFillButton.yourTrainLeavesKyotoAt9")),
                new Folder(ui("common.drafts"), "note-icon", ui("RXFillButton.weekendPlans"), ui("RXFillButton.howAboutAWalkAlongThe")),
                new Folder(ui("common.archive"), "archive-icon", ui("RXFillButton.photoPrints"),
                        ui("RXFillButton.yourPrintsAreReadyForPickup")));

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
