package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.TrendBadge;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.util.Duration;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Showcase application for {@link RXNumberFlow}.
 *
 * <p>The large number exercises the value, the formats, wrapping, the font, the color, the
 * alignment and the animation. The badge below it is a composition: its arrow and its
 * background are animated by the sample, its digits by the control, and each can be
 * switched off on its own.</p>
 */
public class RXNumberFlowShowcase extends RXShowcaseApplication {

    private static final String DEFAULT_FORMAT = "Default locale";
    private static final double START = 1234.5;
    private static final double STRETCHED_WIDTH = 360.0;
    private static final List<Double> CHANGES = List.of(0.056, -0.391, 0.003, 0.0, 1.248, -0.05);

    private final Random random = new Random();

    private RXNumberFlow flow;
    private TrendBadge badge;
    private int change;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXNumberFlow";
    }

    @Override
    protected String subtitle() {
        return "A number whose digits roll to the next value";
    }

    @Override
    protected String windowTitle() {
        return "RXNumberFlow Showcase";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-number-flow-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        flow = new RXNumberFlow(START);
        flow.setFont(Font.font(40.0));
        Label neighbor = new Label("neighbor");
        neighbor.getStyleClass().add("muted-label");
        neighbor.setMinWidth(Region.USE_PREF_SIZE);
        HBox line = new HBox(10.0, flow, neighbor);
        line.setAlignment(Pos.BASELINE_CENTER);

        Label readout = new Label();
        readout.getStyleClass().add("muted-label");
        readout.textProperty().bind(Bindings.createStringBinding(
                () -> "value = " + flow.getValue() + ",  text = \"" + flow.getText() + "\"",
                flow.valueProperty(), flow.textProperty()));

        badge = new TrendBadge(CHANGES.get(0));
        VBox preview = new VBox(28.0, line, readout, badge);
        preview.setAlignment(Pos.CENTER);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Value", buildValueGrid()),
                section("Format", buildFormatGrid()),
                section("Text", buildTextGrid()),
                section("Animation", buildAnimationGrid()),
                section("Badge", buildBadgeGrid()));
    }

    // ==================== Sections ====================

    private Node buildValueGrid() {
        HBox steps = new HBox(8.0, add("−1", -1.0), add("+1", 1.0), add("+137", 137.0), add("−1000", -1000.0));
        Button negate = new Button("Change sign");
        negate.setOnAction(event -> flow.setValue(0.0 - current()));
        Button any = new Button("Random");
        any.setOnAction(event -> flow.setValue(random.nextInt(2_000_000) / 100.0));
        Button none = new Button("null");
        none.setOnAction(event -> flow.setValue(null));

        Label hint = new Label("Click quickly: a new value takes over from wherever the digits are.");
        hint.getStyleClass().add("hint-label");
        hint.setWrapText(true);
        return createGrid(row(steps), row(new HBox(8.0, negate, any, none)), row(hint));
    }

    private Button add(String text, double amount) {
        Button button = new Button(text);
        button.setOnAction(event -> flow.setValue(current() + amount));
        return button;
    }

    private double current() {
        return flow.getValue() == null ? 0.0 : flow.getValue().doubleValue();
    }

    private Node buildFormatGrid() {
        Map<String, NumberFormat> formats = new LinkedHashMap<>();
        formats.put(DEFAULT_FORMAT, NumberFormat.getInstance());
        formats.put("US dollars", NumberFormat.getCurrencyInstance(Locale.US));
        formats.put("Euros, Germany", NumberFormat.getCurrencyInstance(Locale.GERMANY));
        formats.put("Percent", NumberFormat.getPercentInstance());
        formats.put("Compact", NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT));
        formats.put("Always a sign", new DecimalFormat("+#,##0.0;−#,##0.0"));
        formats.put("Two digits", new DecimalFormat("00"));
        formats.put("null (all decimals)", null);
        ComboBox<String> formatBox = new ComboBox<>();
        formatBox.getItems().setAll(formats.keySet());
        formatBox.setValue(DEFAULT_FORMAT);
        formatBox.setMaxWidth(Double.MAX_VALUE);
        formatBox.valueProperty().addListener((observable, before, name) ->
                flow.setNumberFormat(formats.get(name)));

        CheckBox wrapBox = new CheckBox("Wrap at 60, like minutes");
        wrapBox.selectedProperty().addListener((observable, was, wrap) -> {
            flow.setWrapAt(wrap ? 60 : 0);
            if (wrap) {
                formatBox.setValue("Two digits");
                flow.setValue(59);
            }
        });
        Button next = new Button("Next minute");
        next.disableProperty().bind(wrapBox.selectedProperty().not());
        next.setOnAction(event -> flow.setValue(((int) current() + 1) % 60));
        Button previous = new Button("Previous minute");
        previous.disableProperty().bind(wrapBox.selectedProperty().not());
        previous.setOnAction(event -> flow.setValue(((int) current() + 59) % 60));

        return createGrid(row("Format", formatBox), row(wrapBox), row(new HBox(8.0, previous, next)));
    }

    private Node buildTextGrid() {
        Slider sizeSlider = createSlider(10.0, 80.0, flow.getFont().getSize());
        sizeSlider.valueProperty().addListener((observable, before, size) ->
                flow.setFont(Font.font(size.doubleValue())));

        ColorPicker fillPicker = new ColorPicker(Color.web("#2563eb"));
        fillPicker.setMaxWidth(Double.MAX_VALUE);
        // Only a picked color replaces the one of the theme.
        fillPicker.setOnAction(event -> flow.setTextFill(fillPicker.getValue()));

        CheckBox stretchBox = new CheckBox("Wider than the number");
        stretchBox.selectedProperty().addListener((observable, was, stretch) -> {
            flow.setMinWidth(stretch ? STRETCHED_WIDTH : Region.USE_COMPUTED_SIZE);
            flow.setPrefWidth(stretch ? STRETCHED_WIDTH : Region.USE_COMPUTED_SIZE);
        });
        ComboBox<Pos> alignmentBox = new ComboBox<>();
        alignmentBox.getItems().setAll(Pos.CENTER_LEFT, Pos.CENTER, Pos.CENTER_RIGHT);
        alignmentBox.setValue(flow.getAlignment());
        alignmentBox.setMaxWidth(Double.MAX_VALUE);
        alignmentBox.disableProperty().bind(stretchBox.selectedProperty().not());
        flow.alignmentProperty().bind(alignmentBox.valueProperty());

        return createGrid(
                row("Font size", sizeSlider, createValueLabel(sizeSlider, "%.0f")),
                row("Text fill", fillPicker),
                row(stretchBox),
                row("Alignment", alignmentBox));
    }

    private Node buildAnimationGrid() {
        CheckBox animatedBox = new CheckBox("Animated");
        animatedBox.selectedProperty().bindBidirectional(flow.animatedProperty());
        Slider durationSlider = createSlider(100.0, 3000.0, flow.getAnimationDuration().toMillis());
        flow.animationDurationProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(durationSlider.getValue()), durationSlider.valueProperty()));
        return createGrid(
                row(animatedBox),
                row("Duration", durationSlider, createValueLabel(durationSlider, "%.0f ms")));
    }

    private Node buildBadgeGrid() {
        CheckBox digitsBox = new CheckBox("Digits roll (RXNumberFlow)");
        digitsBox.selectedProperty().bindBidirectional(badge.getNumber().animatedProperty());
        CheckBox arrowBox = new CheckBox("Arrow turns (sample)");
        arrowBox.setSelected(true);
        arrowBox.selectedProperty().addListener((observable, was, on) -> badge.setArrowAnimated(on));
        CheckBox fillBox = new CheckBox("Background fades (sample)");
        fillBox.setSelected(true);
        fillBox.selectedProperty().addListener((observable, was, on) -> badge.setFillAnimated(on));

        Button next = new Button("Next change");
        next.setOnAction(event -> {
            change = (change + 1) % CHANGES.size();
            badge.setChange(CHANGES.get(change));
        });
        return createGrid(row(next), row(digitsBox), row(arrowBox), row(fillBox));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
