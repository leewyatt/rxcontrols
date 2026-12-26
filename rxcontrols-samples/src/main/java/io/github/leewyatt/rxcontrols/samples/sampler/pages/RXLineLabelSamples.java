package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXLineLabel;
import io.github.leewyatt.rxcontrols.animation.line.LineAnimation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.fixedWidth;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.text;

/**
 * The RXLineLabel page: links inside running text, section headings, a footer menu,
 * a choice of line animations and line colors and thickness.
 */
public final class RXLineLabelSamples {

    private RXLineLabelSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXLineLabel.description"),
                List.of(example("RXLineLabel.usage1"),
                        example("RXLineLabel.usage2")),
                List.of(
                        SampleCard.wide(example("RXLineLabel.linksInText.title"),
                                example("RXLineLabel.linksInText.hint"),
                                paragraph()),
                        SampleCard.medium(example("RXLineLabel.sectionHeadings.title"),
                                example("RXLineLabel.sectionHeadings.hint"),
                                headings()),
                        SampleCard.medium(example("RXLineLabel.footerMenu.title"),
                                example("RXLineLabel.footerMenu.hint"),
                                footer()),
                        SampleCard.medium(example("RXLineLabel.lineAnimations.title"),
                                example("RXLineLabel.lineAnimations.hint"),
                                animations()),
                        SampleCard.medium(example("RXLineLabel.colorsAndIcons.title"),
                                example("RXLineLabel.colorsAndIcons.hint"),
                                colors())),
                MediaKit.STYLESHEET);
    }

    // ==================== Links in text ====================

    private static Node paragraph() {
        List<String> links = List.of(ui("RXLineLabel.gettingStartedGuide"), ui("RXLineLabel.componentGallery"),
                ui("RXLineLabel.discussionBoard"), ui("RXLineLabel.changeLog"));
        String[] parts = ui("RXLineLabel.paragraph").split("%s", -1);
        TextFlow flow = new TextFlow();
        for (int i = 0; i < links.size(); i++) {
            flow.getChildren().addAll(plain(parts[i]), link(links.get(i)));
        }
        flow.getChildren().add(plain(parts[links.size()]));
        flow.getStyleClass().add("paragraph");
        flow.setLineSpacing(6.0);
        flow.setPrefWidth(520.0);
        flow.setMaxWidth(520.0);
        return flow;
    }

    private static Text plain(String value) {
        Text text = new Text(value);
        text.getStyleClass().add("flow-text");
        return text;
    }

    private static Node link(String value) {
        RXLineLabel link = new RXLineLabel(value);
        link.getStyleClass().add("inline-link");
        link.setLineAnimation(LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        link.setLineGap(1.0);
        return link;
    }

    // ==================== Footer menu ====================

    private static Node footer() {
        HBox columns = new HBox(36.0,
                column(ui("common.product"), ui("RXLineLabel.features"), ui("common.pricing"), ui("RXLineLabel.updates")),
                column(ui("common.company"), ui("common.about"), ui("RXLineLabel.careers"), ui("RXLineLabel.contact")));
        columns.setAlignment(Pos.TOP_CENTER);
        return columns;
    }

    private static Node column(String title, String... items) {
        VBox column = new VBox(8.0, text(title, "copy-strong"));
        for (String item : items) {
            RXLineLabel link = new RXLineLabel(item);
            link.getStyleClass().add("footer-link");
            link.setLineAnimation(LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
            column.getChildren().add(link);
        }
        return column;
    }

    // ==================== Section headings ====================

    private static Node headings() {
        VBox box = new VBox(16.0, heading("01", ui("common.overview"), "violet"), heading("02", ui("RXLineLabel.installation"), "teal"),
                heading("03", ui("RXLineLabel.examples"), "orange"));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Node heading(String number, String value, String color) {
        RXLineLabel heading = new RXLineLabel(value, text(number, "heading-number"));
        heading.setGraphicTextGap(10.0);
        heading.getStyleClass().addAll("heading-line", color);
        heading.setLineThickness(3.0);
        heading.setLineGap(6.0);
        heading.setLineAnimation(LineAnimation.UNDERLINE_SLIDE_UP);
        return heading;
    }

    // ==================== Line animations ====================

    private static Node animations() {
        GridPane grid = new GridPane();
        grid.setHgap(28.0);
        grid.setVgap(18.0);
        grid.add(line(ui("common.centerOut"), LineAnimation.UNDERLINE_CENTER_OUT), 0, 0);
        grid.add(line(ui("RXLineLabel.fadeIn"), LineAnimation.UNDERLINE_FADE), 1, 0);
        grid.add(line(ui("RXLineLabel.topAndBottom"), LineAnimation.TOP_BOTTOM_CENTER_OUT), 0, 1);
        grid.add(line(ui("RXLineLabel.brackets"), LineAnimation.LEFT_RIGHT_CONVERGE), 1, 1);
        grid.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return grid;
    }

    private static Node line(String value, LineAnimation animation) {
        RXLineLabel label = new RXLineLabel(value);
        label.getStyleClass().add("sample-line");
        label.setLineAnimation(animation);
        return label;
    }

    // ==================== Colors and icons ====================

    private static Node colors() {
        VBox box = new VBox(12.0,
                colored(ui("RXLineLabel.downloadTheReport"), "download-icon", "sky"),
                colored(ui("RXLineLabel.shareWithTheTeam"), "share-icon", "pink"),
                colored(ui("RXLineLabel.openInTheBrowser"), "open-graphic", "lime"));
        box.setAlignment(Pos.CENTER_LEFT);
        return fixedWidth(box, 200.0);
    }

    private static Node colored(String value, String iconClass, String color) {
        RXLineLabel label = new RXLineLabel(value, icon(iconClass, "line-icon"));
        label.getStyleClass().addAll("sample-line", color);
        label.setGraphicTextGap(8.0);
        label.setLineAnimation(LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        return label;
    }
}
