package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXImagePane;
import io.github.leewyatt.rxcontrols.RXLineButton;
import io.github.leewyatt.rxcontrols.RXTransitionPane;
import io.github.leewyatt.rxcontrols.animation.line.LineAnimExtend;
import io.github.leewyatt.rxcontrols.animation.line.LineAnimation;
import io.github.leewyatt.rxcontrols.animation.line.LineEdges;
import io.github.leewyatt.rxcontrols.animation.line.LineOrigin;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.IntConsumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.roundClip;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleImages.scenery;

/**
 * The RXLineButton page: the navigation of a travel site over a photo, every built-in line
 * animation and a custom one, quiet actions at the foot of an article, and the style of
 * the line.
 */
public final class RXLineButtonSamples {

    private RXLineButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the page lifecycle, which plays the line animations once
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXLineButton.description"),
                List.of(
                        SampleCard.canvas(example("RXLineButton.siteHeader.title"),
                                example("RXLineButton.siteHeader.hint"),
                                siteHeader()),
                        SampleCard.canvas(example("RXLineButton.lineAnimations.title"),
                                example("RXLineButton.lineAnimations.hint"),
                                animations(life)),
                        SampleCard.medium(example("RXLineButton.articleActions.title"),
                                example("RXLineButton.articleActions.hint"),
                                article()),
                        SampleCard.medium(example("RXLineButton.lineStyle.title"),
                                example("RXLineButton.lineStyle.hint"),
                                styles())),
                ButtonIcons.STYLESHEET);
    }

    private static RXLineButton line(String text, LineAnimation animation) {
        RXLineButton button = new RXLineButton(text);
        button.setLineAnimation(animation);
        return button;
    }

    // ==================== Site header ====================

    private static Node siteHeader() {
        List<String> places = List.of(ui("common.mapleBridge"), ui("common.palmBeach"), ui("common.riverWalk"),
                ui("common.blossomPath"));
        List<Node> photos = List.of(new RXImagePane(scenery(2)), new RXImagePane(scenery(1)),
                new RXImagePane(scenery(3)), new RXImagePane(scenery(4)));

        RXTransitionPane photo = new RXTransitionPane(photos.get(0));
        Region shade = new Region();
        shade.getStyleClass().add("shade");
        Label headline = new Label(places.get(0));
        headline.getStyleClass().add("headline");
        int[] current = {0};
        IntConsumer visit = index -> {
            current[0] = index;
            headline.setText(places.get(index));
            photo.setContent(photos.get(index));
        };

        RXFlowPane navigation = new RXFlowPane(6.0, 4.0);
        for (int i = 0; i < places.size(); i++) {
            int index = i;
            RXLineButton place = line(places.get(i), LineAnimation.UNDERLINE_CENTER_OUT);
            place.setOnAction(event -> visit.accept(index));
            navigation.getChildren().add(place);
        }
        RXLineButton nextButton = line(ui("RXLineButton.nextStop"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        nextButton.getStyleClass().add("next-button");
        nextButton.setGraphic(ButtonIcons.icon("chevron-icon"));
        nextButton.setContentDisplay(ContentDisplay.RIGHT);
        nextButton.setOnAction(event -> visit.accept((current[0] + 1) % places.size()));

        BorderPane copy = new BorderPane();
        copy.getStyleClass().add("copy");
        copy.setTop(navigation);
        copy.setBottom(new VBox(4.0, headline, nextButton));
        StackPane header = new StackPane(photo, shade, copy);
        header.getStyleClass().add("site-header");
        header.setMinSize(0.0, 300.0);
        header.setPrefHeight(300.0);
        return roundClip(header, 10.0);
    }

    // ==================== Line animations ====================

    private static Node animations(SampleLifecycle life) {
        return AnimationGrid.create(life, List.of(
                named(ui("common.leftToRight"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT, "UNDERLINE_LEFT_TO_RIGHT"),
                named(ui("common.rightToLeft"), LineAnimation.UNDERLINE_RIGHT_TO_LEFT, "UNDERLINE_RIGHT_TO_LEFT"),
                named(ui("common.centerOut"), LineAnimation.UNDERLINE_CENTER_OUT, "UNDERLINE_CENTER_OUT"),
                named(ui("common.edgesIn"), LineAnimation.UNDERLINE_EDGES_IN, "UNDERLINE_EDGES_IN"),
                named(ui("RXLineButton.slideUp"), LineAnimation.UNDERLINE_SLIDE_UP, "UNDERLINE_SLIDE_UP"),
                named(ui("RXLineButton.slideDown"), LineAnimation.UNDERLINE_SLIDE_DOWN, "UNDERLINE_SLIDE_DOWN"),
                named(ui("common.fade"), LineAnimation.UNDERLINE_FADE, "UNDERLINE_FADE"),
                named(ui("RXLineButton.twoLinesCenterOut"), LineAnimation.TOP_BOTTOM_CENTER_OUT,
                        "TOP_BOTTOM_CENTER_OUT"),
                named(ui("RXLineButton.twoLinesConverge"), LineAnimation.TOP_BOTTOM_CONVERGE, "TOP_BOTTOM_CONVERGE"),
                named(ui("RXLineButton.bracketsCenterOut"), LineAnimation.LEFT_RIGHT_CENTER_OUT,
                        "LEFT_RIGHT_CENTER_OUT"),
                named(ui("RXLineButton.bracketsConverge"), LineAnimation.LEFT_RIGHT_CONVERGE, "LEFT_RIGHT_CONVERGE"),
                named(ui("RXLineButton.custom"), new LineAnimExtend(LineEdges.TOP_BOTTOM, LineOrigin.EDGES),
                        "new LineAnimExtend(LineEdges.TOP_BOTTOM, LineOrigin.EDGES)")));
    }

    private static RXLineButton named(String text, LineAnimation animation, String value) {
        RXLineButton button = line(text, animation);
        button.setTooltip(new Tooltip(value));
        return button;
    }

    // ==================== Article actions ====================

    private static Node article() {
        Label title = new Label(ui("common.designingCalmInterfaces"));
        title.getStyleClass().add("post-title");
        String introduction = ui("RXLineButton.quietControlsKeepTheAttentionOn");
        String article = ui("RXLineButton.fullArticle").formatted(introduction);
        Label body = new Label(introduction);
        body.getStyleClass().add("post-body");
        body.setWrapText(true);

        boolean[] open = {false};
        RXLineButton more = line(ui("RXLineButton.continueReading"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        more.setOnAction(event -> {
            open[0] = !open[0];
            body.setText(open[0] ? article : introduction);
            more.setText(open[0] ? ui("RXLineButton.showLess") : ui("RXLineButton.continueReading"));
        });
        boolean[] saved = {false};
        RXLineButton save = line(ui("RXLineButton.saveForLater"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        save.setOnAction(event -> {
            saved[0] = !saved[0];
            save.setText(saved[0] ? ui("common.saved") : ui("RXLineButton.saveForLater"));
        });

        RXFlowPane actions = new RXFlowPane(18.0, 4.0, more, save);
        VBox post = new VBox(8.0, title, body, actions);
        post.getStyleClass().add("text-post");
        post.setPrefWidth(300.0);
        post.setMaxWidth(Region.USE_PREF_SIZE);
        return post;
    }

    // ==================== Line style ====================

    private static Node styles() {
        RXLineButton approve = styled(ui("RXLineButton.approveTheRequest"), "success");
        approve.setGraphic(ButtonIcons.icon("check-icon"));
        RXLineButton report = styled(ui("common.reportAProblem"), "warning");
        report.setGraphic(ButtonIcons.icon("note-icon"));
        RXLineButton gap = new RXLineButton(ui("RXLineButton.underline6PxBelow"));
        gap.setLineGap(6.0);
        RXFlowPane columns = new RXFlowPane(16.0, 8.0, new VBox(8.0, approve, report),
                new VBox(8.0, styled(ui("RXLineButton.boldUnderline4Px"), "thick"), gap));
        columns.setAlignment(Pos.CENTER);
        return columns;
    }

    private static RXLineButton styled(String text, String styleClass) {
        RXLineButton button = new RXLineButton(text);
        button.getStyleClass().add(styleClass);
        return button;
    }
}
