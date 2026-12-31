package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.property.Property;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;

/**
 * Showcase for {@link RXGauge}: a value on an arc of segments or on a continuous one. The panel covers
 * the value and its range, the arc, the colors, the texts and the animation.
 */
public class RXGaugeShowcase extends RXShowcaseApplication {

    private final RXGauge gauge = new RXGauge(76);

    @Override
    protected String title() {
        return "RXGauge";
    }

    @Override
    protected String subtitle() {
        return "A single value on an arc";
    }

    @Override
    protected Node createPreview() {
        gauge.setCaption("Goal reached");
        StackPane preview = new StackPane(gauge);
        preview.setPadding(new Insets(32.0));
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Value", valueGrid()),
                section("Arc", arcGrid()),
                section("Texts", textGrid()),
                section("Animation", animationGrid()));
    }

    private Node valueGrid() {
        HBox jumps = new HBox(8.0);
        for (double value : new double[] {0.0, 25.0, 50.0, 100.0, 130.0}) {
            Button button = new Button(String.format("%.0f", value));
            button.setOnAction(event -> gauge.setValue(value));
            jumps.getChildren().add(button);
        }
        return createGrid(
                row("Go to", jumps),
                number("Value", gauge.valueProperty(), -20.0, 120.0, "%.1f"),
                number("Minimum", gauge.minProperty(), -100.0, 100.0, "%.0f"),
                number("Maximum", gauge.maxProperty(), 0.0, 200.0, "%.0f"));
    }

    private Node arcGrid() {
        ColorPicker low = new ColorPicker(Color.web("#0bab98"));
        low.setOnAction(event -> gauge.setLowColor(low.getValue()));
        ColorPicker high = new ColorPicker(Color.web("#346cdf"));
        high.setOnAction(event -> gauge.setHighColor(high.getValue()));
        return createGrid(
                number("Angle", gauge.sweepAngleProperty(), 60.0, 360.0, "%.0f\u00b0"),
                number("Segments (0 = none)", gauge.segmentCountProperty(), 0.0, 120.0, "%.0f"),
                number("Thickness", gauge.barThicknessProperty(), 2.0, 60.0, "%.0f px"),
                row("Color at the start", low),
                row("Color at the end", high));
    }

    private Node textGrid() {
        TextField caption = new TextField();
        caption.textProperty().bindBidirectional(gauge.captionProperty());
        CheckBox percent = new CheckBox("Values as percent (valueTextFactory)");
        percent.selectedProperty().addListener((obs, was, selected) ->
                gauge.setValueTextFactory(selected ? value -> Math.round(value.doubleValue()) + "%" : null));
        percent.setSelected(true);
        return createGrid(
                row("Caption", caption),
                row(percent),
                row(ChartShowcase.checkBox("Lowest and highest value", gauge.boundLabelsVisibleProperty())));
    }

    private Node animationGrid() {
        Slider duration = createSlider(0.0, 3000.0, gauge.getAnimationDuration().toMillis());
        duration.valueProperty().addListener((obs, old, value) ->
                gauge.setAnimationDuration(Duration.millis(value.doubleValue())));
        Button replay = new Button("Replay the entrance");
        replay.setOnAction(event -> gauge.playEntrance());
        return createGrid(
                row(ChartShowcase.checkBox("Animated", gauge.animatedProperty())),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")),
                row(replay));
    }

    private Node[] number(String label, Property<Number> property, double min, double max, String format) {
        Slider slider = createSlider(min, max, property.getValue().doubleValue());
        slider.valueProperty().addListener((obs, old, value) -> property.setValue(value));
        return row(label, slider, createValueLabel(slider, format));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
