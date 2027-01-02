package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeWarning;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.SampleColors;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.net.URL;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Showcase application for {@link RXBBCodeView}: the text can be edited, or arrive word by word; the
 * settings of the parser, tags of the application, sizes, fonts and colors can be changed; and the
 * selection, the last link and the mistakes that the parser has found are shown.
 */
public class RXBBCodeViewShowcase extends RXShowcaseApplication {

    private static final String SAMPLE = """
            [h1]Field notes[/h1]
            Text can be [b]bold[/b], [i]italic[/i], [u]underlined[/u], [s]struck out[/s], \
            [color=#e5484d]colored[/color], [size=5]large[/size] or [mark]marked[/mark]. \
            There is H[sub]2[/sub]O, E = mc[sup]2[/sup], [icode]inline code[/icode] and \
            [spoiler]a secret to click on[/spoiler].

            Links are [url=https://openjfx.io]written as a tag[/url] or found in the text: https://example.com

            [quote=Ada]The engine might compose [i]elaborate[/i] pieces of music.
            [quote=Charles]One day.[/quote][/quote]

            [h2]Lists and tables[/h2]
            [list]
            [*]Pack the tent
            [*]Check the weather
            [list=a]
            [*]wind
            [*]rain
            [/list]
            [*]Leave before eight
            [/list]

            [table]
            [tr][th]Day[/th][th]Route[/th][th align=right]Distance[/th][/tr]
            [tr][td]Friday[/td][td]From the station along the river to the old mill[/td][td align=right]12 km[/td][/tr]
            [tr][td]Saturday[/td][td]Over the pass[/td][td align=right]19 km[/td][/tr]
            [/table]

            [h2]Code and images[/h2]
            [code=java]
            RXBBCodeView view = new RXBBCodeView("[b]Hello[/b]");
            view.setOnLinkActivated(event -> getHostServices().showDocument(event.getHref()));
            [/code]

            [img alt="Mountains at a lake"]sample:scenery/2.png[/img]

            [spoiler=How it ended]
            We were back on Sunday, [b]one hour[/b] before the rain.
            [/spoiler]
            [hr]
            [center]That is all.[/center]

            [h2]Tags of the application[/h2]
            The task of [user=ada]Ada[/user] is [status=open], and there is something to read first:
            [note]A [b]note[/b] is a node of the application with the content of the tag.[/note]

            [h2]Not BBCode[/h2]
            Nothing gets lost: int[] a = {1}; a[i] = 2; [unknown]tag[/unknown] [b]not closed
            """;

    private static final String STYLESHEET =
            RXBBCodeViewShowcase.class.getResource("rx-bbcode-view-showcase.css").toExternalForm();
    private static final String SCHEME_OF_SAMPLES = "sample";
    private static final double UNLIMITED = 0.0;

    private RXBBCodeView view;
    private ScrollPane scrollPane;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXBBCodeView";
    }

    @Override
    protected String subtitle() {
        return "Formatted text from BBCode";
    }

    @Override
    protected String windowTitle() {
        return "RXBBCodeView Showcase";
    }

    @Override
    protected double sceneWidth() {
        return 1160.0;
    }

    @Override
    protected double sceneHeight() {
        return 800.0;
    }

    @Override
    protected double controlPaneWidth() {
        return 430.0;
    }

    @Override
    protected String stylesheetPath() {
        return STYLESHEET;
    }

    @Override
    protected Node createPreview() {
        view = createView();
        view.setPlaceholder(new Label("No text"));

        scrollPane = new ScrollPane(view);
        scrollPane.setFitToWidth(true);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        VBox preview = new VBox(scrollPane);
        preview.getStyleClass().add("bbcode-view-preview");
        return preview;
    }

    /**
     * Builds the field notes preview with the bundled photo and custom tags.
     *
     * @return the view sized to its content
     */
    public static RXBBCodeView createSamplePreview() {
        BBCodeParser.Builder builder = BBCodeParser.builder().imageSchemes(SCHEME_OF_SAMPLES);
        registerTags(builder);
        RXBBCodeView view = createView();
        view.getStyleClass().add("bbcode-view-preview");
        view.getStylesheets().add(STYLESHEET);
        view.setParser(builder.build());
        view.setContent(SAMPLE);
        return view;
    }

    private static RXBBCodeView createView() {
        RXBBCodeView view = new RXBBCodeView();
        view.setImageFactory(RXBBCodeViewShowcase::loadImage);
        return view;
    }

    private static Image loadImage(String source) {
        if (!source.startsWith(SCHEME_OF_SAMPLES + ":")) {
            return new Image(source, true);
        }
        URL image = RXBBCodeViewShowcase.class.getResource(
                "/images/" + source.substring(SCHEME_OF_SAMPLES.length() + 1));
        return image == null ? null : new Image(image.toExternalForm(), true);
    }

    private static void registerTags(BBCodeParser.Builder builder) {
        builder.linkTag("user", name -> "https://example.com/members/" + name)
                .inlineTag("status", BBCodeParser.Content.NONE, RXBBCodeViewShowcase::createStatus)
                .blockTag("note", BBCodeParser.Content.MARKUP, RXBBCodeViewShowcase::createNote);
    }

    private static Node createStatus(BBCodeTagContext context) {
        Label status = new Label(context.getTag().value());
        status.getStyleClass().add("status");
        return status;
    }

    private static Node createNote(BBCodeTagContext context) {
        HBox note = new HBox(context.getContent());
        HBox.setHgrow(context.getContent(), Priority.ALWAYS);
        note.getStyleClass().add("note");
        return note;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Content", buildContentGrid()),
                section("Parser", buildParserGrid()),
                section("Display", buildDisplayGrid()),
                section("Selection", buildSelectionGrid()),
                section("Colors", buildColorGrid()),
                section("Read-only", buildReadOnlyGrid()));
    }

    // ==================== Sections ====================

    private Node buildContentGrid() {
        TextArea source = new TextArea(SAMPLE);
        source.setPrefRowCount(10);
        source.setWrapText(true);
        view.contentProperty().bindBidirectional(source.textProperty());

        // Only the block at the end is created anew, so the text can grow while somebody reads or selects it
        String[] words = SAMPLE.split("(?<= )");
        int[] shown = {0};
        Timeline typing = new Timeline(new KeyFrame(Duration.millis(40.0), event -> {
            source.appendText(words[shown[0]++]);
            scrollPane.setVvalue(scrollPane.getVmax());
        }));
        typing.setCycleCount(words.length);
        Button stream = new Button();
        stream.textProperty().bind(Bindings.when(typing.statusProperty().isEqualTo(Animation.Status.RUNNING))
                .then("Stop").otherwise("Word by word"));
        stream.setOnAction(event -> {
            if (typing.getStatus() == Animation.Status.RUNNING) {
                typing.stop();
            } else {
                source.clear();
                shown[0] = 0;
                typing.play();
            }
        });
        Button reset = new Button("Sample");
        reset.setOnAction(event -> {
            typing.stop();
            source.setText(SAMPLE);
        });
        Button clear = new Button("Clear");
        clear.setOnAction(event -> {
            typing.stop();
            source.clear();
        });
        return createGrid(row(source), row(new FlowPane(8.0, 8.0, stream, reset, clear)));
    }

    private Node buildParserGrid() {
        CheckBox autoLinks = createCheckBox("Links without a tag");
        CheckBox webLinks = createCheckBox("Links to the web");
        CheckBox images = createCheckBox("Images");
        CheckBox styles = createCheckBox("Sizes, fonts and colors");
        CheckBox ownTags = createCheckBox("[user], [status] and [note]");

        InvalidationListener update = observable -> {
            BBCodeParser.Builder builder = BBCodeParser.builder().autoLinks(autoLinks.isSelected());
            if (!webLinks.isSelected()) {
                builder.linkSchemes("mailto");
            }
            if (images.isSelected()) {
                builder.imageSchemes("http", "https", SCHEME_OF_SAMPLES);
            } else {
                builder.disable("img");
            }
            if (!styles.isSelected()) {
                builder.disable("size", "font", "color", "mark");
            }
            if (ownTags.isSelected()) {
                registerTags(builder);
            }
            view.setParser(builder.build());
        };
        for (CheckBox box : List.of(autoLinks, webLinks, images, styles, ownTags)) {
            box.selectedProperty().addListener(update);
        }
        update.invalidated(null);
        return createGrid(row(autoLinks), row(webLinks), row(images), row(styles), row(ownTags));
    }

    private Node buildDisplayGrid() {
        Slider spacing = createSlider(0.0, 32.0, view.getParagraphSpacing());
        view.paragraphSpacingProperty().bind(spacing.valueProperty());

        Slider imageWidth = createSlider(UNLIMITED, 600.0, UNLIMITED);
        view.maxImageWidthProperty().bind(limit(imageWidth));
        Slider imageHeight = createSlider(UNLIMITED, 400.0, UNLIMITED);
        view.maxImageHeightProperty().bind(limit(imageHeight));

        ComboBox<String> codeFont = new ComboBox<>();
        codeFont.getItems().addAll("", "Courier New", "Monospaced", "Arial");
        codeFont.setValue("");
        codeFont.setMaxWidth(Double.MAX_VALUE);
        view.codeFontFamilyProperty().bind(Bindings.createStringBinding(
                () -> codeFont.getValue().isEmpty() ? null : codeFont.getValue(), codeFont.valueProperty()));

        TextField spoilerTitle = new TextField(view.getSpoilerTitle());
        view.spoilerTitleProperty().bind(spoilerTitle.textProperty());

        CheckBox rightToLeft = new CheckBox("Right to left");
        rightToLeft.selectedProperty().addListener((observable, oldValue, newValue) ->
                view.setNodeOrientation(newValue ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));

        return createGrid(
                row("Spacing", spacing, createValueLabel(spacing, "%.0f px")),
                row("Image width", imageWidth, createLimitLabel(imageWidth)),
                row("Image height", imageHeight, createLimitLabel(imageHeight)),
                row("Code font", codeFont),
                row("Spoiler title", spoilerTitle),
                row(rightToLeft));
    }

    private Node buildSelectionGrid() {
        CheckBox selectable = createCheckBox("Selectable");
        view.selectableProperty().bind(selectable.selectedProperty());
        CheckBox focusTraversable = new CheckBox("Reachable with the Tab key");
        focusTraversable.selectedProperty().bindBidirectional(view.focusTraversableProperty());

        Button selectAll = new Button("Select all");
        selectAll.setOnAction(event -> view.selectAll());
        Button deselect = new Button("Deselect");
        deselect.setOnAction(event -> view.deselect());
        Button copy = new Button("Copy");
        copy.setOnAction(event -> view.copy());
        copy.disableProperty().bind(view.selectedTextProperty().isEmpty());

        Label selected = createReadout();
        selected.textProperty().bind(Bindings.createStringBinding(
                () -> view.getSelection().getLength() + " of " + view.getLength() + " characters",
                view.selectionProperty(), view.documentProperty()));
        return createGrid(
                row(selectable),
                row(focusTraversable),
                row(new FlowPane(8.0, 8.0, selectAll, deselect, copy)),
                row("Selected", selected));
    }

    private Node buildColorGrid() {
        CheckBox customColors = new CheckBox("Custom colors");
        ColorPicker text = createColorPicker(Color.web("#3b2f2f"), customColors);
        ColorPicker link = createColorPicker(Color.web("#c2410c"), customColors);
        ColorPicker tint = createColorPicker(Color.web("#f59e0b", 0.16), customColors);

        InvalidationListener update = observable -> view.setStyle(customColors.isSelected()
                ? "-rx-on-surface: " + SampleColors.toCss(text.getValue())
                + "; -rx-bbcode-link-color: " + SampleColors.toCss(link.getValue())
                + "; -rx-bbcode-tint-color: " + SampleColors.toCss(tint.getValue()) + ";"
                : "");
        customColors.selectedProperty().addListener(update);
        text.valueProperty().addListener(update);
        link.valueProperty().addListener(update);
        tint.valueProperty().addListener(update);
        return createGrid(
                row(customColors),
                row("Text", text),
                row("Links", link),
                row("Quotes, code", tint));
    }

    private Node buildReadOnlyGrid() {
        Label lastLink = createReadout();
        lastLink.setText("-");
        view.setOnLinkActivated(event -> lastLink.setText(event.getHref()));

        Label warnings = createReadout();
        warnings.textProperty().bind(Bindings.createStringBinding(() -> {
            List<BBCodeWarning> found = view.getDocument().warnings();
            return found.isEmpty() ? "-" : found.stream()
                    .map(warning -> warning.type() + " " + warning.source() + " at " + warning.position())
                    .collect(Collectors.joining("\n"));
        }, view.documentProperty()));
        return createGrid(
                row("Last link", lastLink),
                row("Warnings", warnings));
    }

    // ==================== Helpers ====================

    private static CheckBox createCheckBox(String text) {
        CheckBox box = new CheckBox(text);
        box.setSelected(true);
        return box;
    }

    private static ColorPicker createColorPicker(Color color, CheckBox enabled) {
        ColorPicker picker = new ColorPicker(color);
        picker.setMaxWidth(Double.MAX_VALUE);
        picker.disableProperty().bind(enabled.selectedProperty().not());
        return picker;
    }

    private static Label createReadout() {
        Label label = new Label();
        label.getStyleClass().add("readout");
        label.setWrapText(true);
        return label;
    }

    /** The first value of the slider stands for no limit. */
    private static DoubleBinding limit(Slider slider) {
        return Bindings.createDoubleBinding(
                () -> slider.getValue() <= UNLIMITED ? Region.USE_COMPUTED_SIZE : slider.getValue(),
                slider.valueProperty());
    }

    private static Label createLimitLabel(Slider slider) {
        Label label = new Label();
        label.getStyleClass().add("value-label");
        label.setMinWidth(VALUE_LABEL_MIN_WIDTH);
        label.setAlignment(Pos.CENTER_RIGHT);
        label.textProperty().bind(Bindings.createStringBinding(
                () -> slider.getValue() <= UNLIMITED ? "no limit" : "%.0f px".formatted(slider.getValue()),
                slider.valueProperty()));
        return label;
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
