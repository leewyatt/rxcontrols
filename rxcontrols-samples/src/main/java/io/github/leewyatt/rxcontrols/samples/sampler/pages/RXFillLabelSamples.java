package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAnimationTrigger;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXFillLabel;
import io.github.leewyatt.rxcontrols.RXImagePane;
import io.github.leewyatt.rxcontrols.animation.fill.FillAnimation;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.roundClip;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleImages.scenery;

/**
 * Shows fill animations on topic tags, a photo caption, section headings and a changing value.
 */
public final class RXFillLabelSamples {

    private RXFillLabelSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXFillLabel.description"),
                List.of(example("RXFillLabel.usage1"),
                        example("RXFillLabel.usage2")),
                List.of(
                        SampleCard.wide(example("RXFillLabel.topicTags.title"),
                                example("RXFillLabel.topicTags.hint"),
                                tags()),
                        SampleCard.medium(example("RXFillLabel.photoCaption.title"),
                                example("RXFillLabel.photoCaption.hint"),
                                photoCaption()),
                        SampleCard.medium(example("RXFillLabel.sectionHeadings.title"),
                                example("RXFillLabel.sectionHeadings.hint"),
                                headings()),
                        SampleCard.medium(example("RXFillLabel.sweepDirections.title"),
                                example("RXFillLabel.sweepDirections.hint"),
                                directions()),
                        SampleCard.medium(example("RXFillLabel.flashFromCode.title"),
                                example("RXFillLabel.flashFromCode.hint"),
                                flash())),
                MediaKit.STYLESHEET);
    }

    // ==================== Topic tags ====================

    private static Node tags() {
        String[][] tagsData = {
                {"JavaFX", "indigo"}, {ui("common.design"), "pink"}, {ui("common.animation"), "violet"},
                        {ui("common.openSource"), "teal"},
                {ui("common.performance"), "orange"}, {ui("common.accessibility"), "sky"}, {ui("RXFillLabel.testing"),
                        "lime"}, {ui("RXFillLabel.releaseNotes"), "rose"}};
        RXFlowPane flow = new RXFlowPane(10.0, 10.0);
        flow.setAlignment(Pos.CENTER);
        flow.setPrefWrapLength(450.0);
        flow.setMaxWidth(Region.USE_PREF_SIZE);
        for (String[] tag : tagsData) {
            RXFillLabel label = new RXFillLabel("#" + tag[0]);
            label.getStyleClass().addAll("tag", tag[1]);
            label.setFillAnimation(FillAnimation.CENTER_OUT);
            flow.getChildren().add(label);
        }
        return flow;
    }

    // ==================== Photo caption ====================

    private static Node photoCaption() {
        RXFillLabel caption = new RXFillLabel(ui("RXFillLabel.cherryBlossomSeason"));
        caption.getStyleClass().add("photo-caption");
        caption.setMaxWidth(Double.MAX_VALUE);
        caption.setAlignment(Pos.CENTER);
        RXImagePane.setAlignment(caption, Pos.BOTTOM_CENTER);

        RXImagePane photo = new RXImagePane(scenery(4));
        photo.setPrefSize(280.0, 156.0);
        photo.getOverlayChildren().add(caption);
        return roundClip(photo, 10.0);
    }

    // ==================== Section headings ====================

    private static Node headings() {
        VBox box = new VBox(14.0, heading(ui("common.gettingStarted"), "orange"), heading(ui("common.components"), "teal"),
                heading(ui("RXFillLabel.theming"), "violet"));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Node heading(String value, String color) {
        RXFillLabel heading = new RXFillLabel(value);
        heading.getStyleClass().addAll("heading-fill", color);
        heading.setFillAnimation(FillAnimation.BOTTOM_TO_TOP);
        return heading;
    }

    // ==================== Sweep directions ====================

    private static Node directions() {
        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setVgap(10.0);
        grid.add(direction(ui("common.leftToRight"), FillAnimation.LEFT_TO_RIGHT, "sky"), 0, 0);
        grid.add(direction(ui("common.circle"), FillAnimation.CIRCLE, "pink"), 1, 0);
        grid.add(direction(ui("common.edgesIn"), FillAnimation.EDGES_IN, "amber"), 0, 1);
        grid.add(direction(ui("common.zigzag"), FillAnimation.ZIGZAG, "lime"), 1, 1);
        grid.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return grid;
    }

    private static Node direction(String value, FillAnimation animation, String color) {
        RXFillLabel label = new RXFillLabel(value);
        label.getStyleClass().addAll("tag", "square", color);
        label.setFillAnimation(animation);
        label.setPrefWidth(120.0);
        label.setWrapText(true);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setAlignment(Pos.CENTER);
        return label;
    }

    // ==================== Flash from code ====================

    private static Node flash() {
        int[] count = {24};
        String template = ui("RXFillLabel.ordersToday");
        RXFillLabel orders = new RXFillLabel(template.formatted(count[0]));
        orders.getStyleClass().addAll("tag", "square", "lime");
        orders.setAnimationTrigger(RXAnimationTrigger.NONE);
        orders.setFillAnimation(FillAnimation.CENTER_OUT);
        RXButton order = new RXButton(ui("RXFillLabel.simulateAnOrder"));
        order.setOnAction(event -> {
            count[0]++;
            orders.setText(template.formatted(count[0]));
            orders.playAnimation();
        });
        VBox box = new VBox(14.0, orders, order);
        box.setAlignment(Pos.CENTER);
        return box;
    }
}
