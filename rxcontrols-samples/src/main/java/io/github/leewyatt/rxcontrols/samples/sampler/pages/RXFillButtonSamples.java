package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAnimationTrigger;
import io.github.leewyatt.rxcontrols.RXFillButton;
import io.github.leewyatt.rxcontrols.animation.fill.FillAnimation;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXFillButton page: every built-in fill animation, colors and a pill shape, what
 * starts the fill, and the side menu of a mailbox.
 */
public final class RXFillButtonSamples {

    private RXFillButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the page lifecycle, which plays the fill animations once
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXFillButton.description"),
                List.of(
                        SampleCard.canvas(example("RXFillButton.fillAnimations.title"),
                                example("RXFillButton.fillAnimations.hint"),
                                animations(life)),
                        SampleCard.medium(example("RXFillButton.colorsAndShapes.title"),
                                example("RXFillButton.colorsAndShapes.hint"),
                                colorsAndShapes()),
                        SampleCard.medium(example("RXFillButton.trigger.title"),
                                example("RXFillButton.trigger.hint"),
                                triggered(ui("RXFillButton.hoverMe"), RXAnimationTrigger.HOVER),
                                triggered(ui("RXFillButton.holdMe"), RXAnimationTrigger.PRESSED),
                                playedByCode()),
                        SampleCard.wide(example("RXFillButton.sideMenu.title"),
                                example("RXFillButton.sideMenu.hint"),
                                sideMenu())),
                ButtonIcons.STYLESHEET);
    }

    // ==================== Fill animations ====================

    private static Node animations(SampleLifecycle life) {
        // With six columns, the first five have their vertical counterparts below them.
        return AnimationGrid.create(life, List.of(
                named(ui("common.leftToRight"), FillAnimation.LEFT_TO_RIGHT, "LEFT_TO_RIGHT"),
                named(ui("common.rightToLeft"), FillAnimation.RIGHT_TO_LEFT, "RIGHT_TO_LEFT"),
                named(ui("common.centerOut"), FillAnimation.CENTER_OUT, "CENTER_OUT"),
                named(ui("common.edgesIn"), FillAnimation.EDGES_IN, "EDGES_IN"),
                named(ui("common.zigzag"), FillAnimation.ZIGZAG, "ZIGZAG"),
                named(ui("common.circle"), FillAnimation.CIRCLE, "CIRCLE"),
                named(ui("RXFillButton.topDown"), FillAnimation.TOP_TO_BOTTOM, "TOP_TO_BOTTOM"),
                named(ui("RXFillButton.bottomUp"), FillAnimation.BOTTOM_TO_TOP, "BOTTOM_TO_TOP"),
                named(ui("RXFillButton.centerOutVertical"), FillAnimation.CENTER_OUT_VERTICAL,
                        "CENTER_OUT_VERTICAL"),
                named(ui("RXFillButton.edgesInVertical"), FillAnimation.EDGES_IN_VERTICAL, "EDGES_IN_VERTICAL"),
                named(ui("RXFillButton.zigzagVertical"), FillAnimation.ZIGZAG_VERTICAL, "ZIGZAG_VERTICAL"),
                named(ui("RXFillButton.cornersIn"), FillAnimation.CORNERS_IN, "CORNERS_IN")));
    }

    private static RXFillButton named(String text, FillAnimation animation, String constant) {
        RXFillButton button = new RXFillButton(text);
        button.setFillAnimation(animation);
        button.setTooltip(new Tooltip(constant));
        return button;
    }

    // ==================== Colors and shapes ====================

    private static Node colorsAndShapes() {
        VBox rows = new VBox(16.0,
                row(styled(ui("RXFillButton.confirm"), "success"), styled(ui("common.retry"), "warning"),
                        styled(ui("RXFillButton.remove"), "danger")),
                row(styled(ui("RXFillButton.subscribe"), "pill"), styled(ui("common.follow"), "pill")));
        rows.setAlignment(Pos.CENTER);
        return rows;
    }

    private static Node row(Node... buttons) {
        RXFlowPane row = new RXFlowPane(16.0, 12.0, buttons);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXFillButton styled(String text, String styleClass) {
        RXFillButton button = new RXFillButton(text);
        button.setFillAnimation(FillAnimation.CENTER_OUT);
        button.getStyleClass().add(styleClass);
        return button;
    }

    // ==================== Trigger ====================

    private static RXFillButton triggered(String text, RXAnimationTrigger trigger) {
        RXFillButton button = new RXFillButton(text);
        button.setAnimationTrigger(trigger);
        return button;
    }

    private static Node playedByCode() {
        RXFillButton button = triggered(ui("RXFillButton.clickMe"), RXAnimationTrigger.NONE);
        button.setOnAction(event -> button.playAnimation());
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
