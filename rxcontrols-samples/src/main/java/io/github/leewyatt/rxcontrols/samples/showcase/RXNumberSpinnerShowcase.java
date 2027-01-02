package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXNumberSpinner.ButtonLayout;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Showcase application for {@link RXNumberSpinner}: limits, steps and formats, typing,
 * the six button layouts, repeating while a button is held and the animation. The readout
 * counts the changes an application is told about.
 */
public class RXNumberSpinnerShowcase extends RXShowcaseApplication {

    private static final String DEFAULT_FORMAT = "Default locale";
    private static final double STRETCHED_WIDTH = 320.0;

    private final IntegerProperty changes = new SimpleIntegerProperty();

    private RXNumberSpinner spinner;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXNumberSpinner";
    }

    @Override
    protected String subtitle() {
        return "A number with buttons, typing and rolling digits";
    }

    @Override
    protected String windowTitle() {
        return "RXNumberSpinner Showcase";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-number-spinner-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        spinner = new RXNumberSpinner(0, 100, 5);
        spinner.valueProperty().addListener(observable -> changes.set(changes.get() + 1));

        StringBinding state = Bindings.createStringBinding(
                () -> "value = " + spinner.getValue() + ",  changes: " + changes.get(),
                spinner.valueProperty(), changes);
        Label readout = new Label();
        readout.textProperty().bind(state);
        readout.getStyleClass().add("muted-label");
        Button reset = new Button("Back to 5");
        reset.setOnAction(event -> {
            spinner.setValue(5);
            changes.set(0);
        });

        VBox preview = new VBox(20.0, spinner, readout, reset);
        preview.setAlignment(Pos.CENTER);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Value", buildValueGrid()),
                section("Layout", buildLayoutGrid()),
                section("Holding a button", buildHoldGrid()),
                section("Animation", buildAnimationGrid()));
    }

    // ==================== Sections ====================

    private Node buildValueGrid() {
        CheckBox limitsBox = new CheckBox("Limits 0 and 100");
        limitsBox.setSelected(true);
        limitsBox.selectedProperty().addListener((observable, was, limited) -> {
            spinner.setMin(limited ? 0 : null);
            spinner.setMax(limited ? 100 : null);
        });

        ComboBox<BigDecimal> stepBox = new ComboBox<>();
        stepBox.getItems().setAll(new BigDecimal("1"), new BigDecimal("5"), new BigDecimal("0.25"),
                new BigDecimal("0.1"));
        stepBox.setValue(BigDecimal.ONE);
        stepBox.setMaxWidth(Double.MAX_VALUE);
        spinner.stepProperty().bind(stepBox.valueProperty());

        Map<String, NumberFormat> formats = new LinkedHashMap<>();
        formats.put(DEFAULT_FORMAT, NumberFormat.getInstance());
        formats.put("US dollars", NumberFormat.getCurrencyInstance(Locale.US));
        formats.put("Kilograms", new DecimalFormat("0.00 kg"));
        formats.put("Two digits", new DecimalFormat("00"));
        formats.put("null (all decimals)", null);
        ComboBox<String> formatBox = new ComboBox<>();
        formatBox.getItems().setAll(formats.keySet());
        formatBox.setValue(DEFAULT_FORMAT);
        formatBox.setMaxWidth(Double.MAX_VALUE);
        formatBox.valueProperty().addListener((observable, before, name) ->
                spinner.setNumberFormat(formats.get(name)));

        CheckBox editableBox = new CheckBox("Editable");
        editableBox.selectedProperty().bindBidirectional(spinner.editableProperty());
        CheckBox disabledBox = new CheckBox("Disabled");
        spinner.disableProperty().bind(disabledBox.selectedProperty());

        return createGrid(
                row(limitsBox),
                row("Step", stepBox),
                row("Format", formatBox),
                row(new HBox(18.0, editableBox, disabledBox)));
    }

    private Node buildLayoutGrid() {
        ComboBox<ButtonLayout> layoutBox = new ComboBox<>();
        layoutBox.getItems().setAll(ButtonLayout.values());
        layoutBox.valueProperty().bindBidirectional(spinner.buttonLayoutProperty());
        layoutBox.setMaxWidth(Double.MAX_VALUE);

        Slider sizeSlider = createSlider(10.0, 40.0, 13.0);
        sizeSlider.valueProperty().addListener((observable, before, size) ->
                spinner.setStyle("-fx-font-size: " + size + "px;"));

        CheckBox stretchBox = new CheckBox("Wide");
        stretchBox.selectedProperty().addListener((observable, was, stretch) ->
                spinner.setMinWidth(stretch ? STRETCHED_WIDTH : Region.USE_COMPUTED_SIZE));
        CheckBox rtlBox = new CheckBox("Right to left");
        rtlBox.selectedProperty().addListener((observable, was, rtl) ->
                spinner.setNodeOrientation(rtl ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));

        return createGrid(
                row("Buttons", layoutBox),
                row("Font size", sizeSlider, createValueLabel(sizeSlider, "%.0f")),
                row(new HBox(18.0, stretchBox, rtlBox)));
    }

    private Node buildHoldGrid() {
        Slider initialSlider = createSlider(100.0, 1500.0, spinner.getInitialDelay().toMillis());
        spinner.initialDelayProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(initialSlider.getValue()), initialSlider.valueProperty()));
        Slider repeatSlider = createSlider(0.0, 400.0, spinner.getRepeatDelay().toMillis());
        spinner.repeatDelayProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(repeatSlider.getValue()), repeatSlider.valueProperty()));

        Label hint = new Label("The repeat delay is the time between the first repeated steps; it shrinks to a third"
                + " while the button is held. With 0 a press takes one step only.");
        hint.getStyleClass().add("hint-label");
        hint.setWrapText(true);
        return createGrid(
                row("Initial delay", initialSlider, createValueLabel(initialSlider, "%.0f ms")),
                row("Repeat delay", repeatSlider, createValueLabel(repeatSlider, "%.0f ms")),
                row(hint));
    }

    private Node buildAnimationGrid() {
        CheckBox animatedBox = new CheckBox("Animated");
        animatedBox.selectedProperty().bindBidirectional(spinner.animatedProperty());
        Slider durationSlider = createSlider(100.0, 1500.0, spinner.getAnimationDuration().toMillis());
        spinner.animationDurationProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(durationSlider.getValue()), durationSlider.valueProperty()));
        return createGrid(
                row(animatedBox),
                row("Duration", durationSlider, createValueLabel(durationSlider, "%.0f ms")));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
