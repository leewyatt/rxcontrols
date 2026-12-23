package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXLineButton;
import io.github.leewyatt.rxcontrols.animation.line.LineAnimation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXLineButton page: every underline and every two-line animation on text long
 * enough to watch the line travel, a navigation bar, quiet actions at the foot of an
 * article, line color, thickness and gap, and buttons with an icon.
 */
public final class RXLineButtonSamples {

    private RXLineButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXLineButton.description"),
                List.of(example("RXLineButton.usage1"),
                        example("RXLineButton.usage2")),
                List.of(
                        SampleCard.wide(example("RXLineButton.underlines.title"),
                                example("RXLineButton.underlines.hint"),
                                grid(4,
                                        named(ui("RXLineButton.readTheFullStory"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT,
                                                "UNDERLINE_LEFT_TO_RIGHT"),
                                        named(ui("RXLineButton.backToAllArticles"), LineAnimation.UNDERLINE_RIGHT_TO_LEFT,
                                                "UNDERLINE_RIGHT_TO_LEFT"),
                                        named(ui("RXLineButton.exploreTheGallery"), LineAnimation.UNDERLINE_CENTER_OUT,
                                                ui("RXLineButton.underlineCenterOutDefault")),
                                        named(ui("RXLineButton.browseTheArchive"), LineAnimation.UNDERLINE_EDGES_IN,
                                                "UNDERLINE_EDGES_IN"),
                                        named(ui("RXLineButton.subscribeToUpdates"), LineAnimation.UNDERLINE_SLIDE_UP,
                                                "UNDERLINE_SLIDE_UP"),
                                        named(ui("RXLineButton.showMoreDetails"), LineAnimation.UNDERLINE_SLIDE_DOWN,
                                                "UNDERLINE_SLIDE_DOWN"),
                                        named(ui("RXLineButton.learnHowItWorks"), LineAnimation.UNDERLINE_FADE,
                                                "UNDERLINE_FADE"))),
                        SampleCard.medium(example("RXLineButton.twoLines.title"),
                                example("RXLineButton.twoLines.hint"),
                                grid(2,
                                        named(ui("RXLineButton.featuredCollection"), LineAnimation.TOP_BOTTOM_CENTER_OUT,
                                                "TOP_BOTTOM_CENTER_OUT"),
                                        named(ui("RXLineButton.editorSPicks"), LineAnimation.TOP_BOTTOM_CONVERGE,
                                                "TOP_BOTTOM_CONVERGE"),
                                        named(ui("common.chooseAPlan"), LineAnimation.LEFT_RIGHT_CENTER_OUT,
                                                "LEFT_RIGHT_CENTER_OUT"),
                                        named(ui("RXLineButton.startAFreeTrial"), LineAnimation.LEFT_RIGHT_CONVERGE,
                                                "LEFT_RIGHT_CONVERGE"))),
                        SampleCard.medium(example("RXLineButton.navigationBar.title"),
                                example("RXLineButton.navigationBar.hint"),
                                navigation()),
                        SampleCard.medium(example("RXLineButton.articleActions.title"),
                                example("RXLineButton.articleActions.hint"),
                                article()),
                        SampleCard.medium(example("RXLineButton.colorThicknessAndGap.title"),
                                example("RXLineButton.colorThicknessAndGap.hint"),
                                styles()),
                        SampleCard.medium(example("RXLineButton.withAnIcon.title"),
                                example("RXLineButton.withAnIcon.hint"),
                                column(withIcon(ui("RXLineButton.downloadTheInstaller"), "download-icon"),
                                        withIcon(ui("RXLineButton.shareThisPage"), "share-icon")))),
                ButtonIcons.STYLESHEET);
    }

    private static Node grid(int columns, Node... items) {
        GridPane grid = new GridPane();
        grid.setHgap(24.0);
        grid.setVgap(18.0);
        for (int i = 0; i < items.length; i++) {
            grid.add(items[i], i % columns, i / columns);
        }
        grid.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return grid;
    }

    private static Node named(String text, LineAnimation animation, String name) {
        Label caption = new Label(name);
        caption.getStyleClass().add("caption");
        VBox box = new VBox(2.0, line(text, animation), caption);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node column(Node... buttons) {
        VBox box = new VBox(6.0, buttons);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static RXLineButton line(String text, LineAnimation animation) {
        RXLineButton button = new RXLineButton(text);
        button.setLineAnimation(animation);
        return button;
    }

    private static Node navigation() {
        HBox bar = new HBox(2.0);
        for (String item : List.of(ui("common.home"), ui("common.components"), ui("RXLineButton.themes"),
                ui("common.documentation"), ui("common.community"))) {
            bar.getChildren().add(line(item, LineAnimation.UNDERLINE_CENTER_OUT));
        }
        return bar;
    }

    private static Node article() {
        Label title = new Label(ui("common.designingCalmInterfaces"));
        title.getStyleClass().add("post-title");
        String introduction = ui("RXLineButton.quietControlsKeepTheAttentionOn");
        Label body = new Label(introduction);
        body.getStyleClass().add("post-body");
        body.setWrapText(true);

        boolean[] open = {false};
        RXLineButton more = line(ui("RXLineButton.continueReading"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        more.setOnAction(event -> {
            open[0] = !open[0];
            body.setText(open[0] ? introduction + ui("RXLineButton.aLineThatGrowsUnderThe") : introduction);
            more.setText(open[0] ? ui("RXLineButton.showLess") : ui("RXLineButton.continueReading"));
        });
        boolean[] saved = {false};
        RXLineButton save = line(ui("RXLineButton.saveForLater"), LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        save.setOnAction(event -> {
            saved[0] = !saved[0];
            save.setText(saved[0] ? ui("common.saved") : ui("RXLineButton.saveForLater"));
        });

        HBox actions = new HBox(18.0, more, save);
        VBox post = new VBox(8.0, title, body, actions);
        post.getStyleClass().add("text-post");
        post.setPrefWidth(300.0);
        post.setMaxWidth(Region.USE_PREF_SIZE);
        return post;
    }

    private static Node styles() {
        RXLineButton gap = new RXLineButton(ui("RXLineButton.underline6PxBelow"));
        gap.setLineGap(6.0);
        return column(styled(ui("RXLineButton.approveTheRequest"), "success"), styled(ui("common.reportAProblem"), "warning"),
                styled(ui("RXLineButton.boldUnderline4Px"), "thick"), gap);
    }

    private static RXLineButton styled(String text, String styleClass) {
        RXLineButton button = new RXLineButton(text);
        button.getStyleClass().add(styleClass);
        return button;
    }

    private static RXLineButton withIcon(String text, String icon) {
        RXLineButton button = new RXLineButton(text, ButtonIcons.icon(icon));
        button.setLineAnimation(LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        return button;
    }
}
