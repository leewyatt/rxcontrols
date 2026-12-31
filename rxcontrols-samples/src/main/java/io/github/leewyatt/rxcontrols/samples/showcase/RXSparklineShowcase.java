package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.Property;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;
import java.util.Random;

/**
 * Showcase for {@link RXSparkline}: a row of numbers in the size of a line of text. The panel covers
 * the data, the shape, the points, the range, the size and the animation.
 */
public class RXSparklineShowcase extends RXShowcaseApplication {

    private final Random random = new Random(4);
    private final RXSparkline sparkline = new RXSparkline(newList(20));
    private final Label pointed = new Label();
    private final Timeline stream = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> moveOn()));

    @Override
    protected String title() {
        return "RXSparkline";
    }

    @Override
    protected String subtitle() {
        return "The course of a row of numbers, in the size of a line of text";
    }

    @Override
    protected Node createPreview() {
        stream.setCycleCount(Animation.INDEFINITE);
        sparkline.setPrefSize(320.0, 80.0);
        sparkline.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        namePointedValue();
        sparkline.dataProperty().addListener(observable -> namePointedValue());
        VBox preview = new VBox(20.0, sparkline, pointed);
        preview.setAlignment(Pos.CENTER);
        preview.setPadding(new Insets(32.0));
        return preview;
    }

    private void namePointedValue() {
        ObservableList<Number> data = sparkline.getData();
        pointed.textProperty().bind(Bindings.createStringBinding(() -> {
            int index = sparkline.getHoveredIndex();
            return index < 0 || index >= data.size() ? "Point at the sparkline"
                    : "Value " + index + ": " + data.get(index);
        }, sparkline.hoveredIndexProperty(), data));
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Data", dataGrid()),
                section("Shape", shapeGrid()),
                section("Range", createGrid(
                        row(ChartShowcase.checkBox("Range of the values (autoRanging)",
                                sparkline.autoRangingProperty())),
                        number("Lower bound", sparkline.lowerBoundProperty(), -100.0, 100.0, "%.0f"),
                        number("Upper bound", sparkline.upperBoundProperty(), 0.0, 200.0, "%.0f"))),
                section("Size", createGrid(
                        number("Width", sparkline.prefWidthProperty(), 20.0, 600.0, "%.0f px"),
                        number("Height", sparkline.prefHeightProperty(), 8.0, 200.0, "%.0f px"))),
                section("Animation", animationGrid()));
    }

    private Node dataGrid() {
        Button change = new Button("New values");
        change.setOnAction(event -> sparkline.getData().replaceAll(value -> next()));
        Button append = new Button("Append");
        append.setOnAction(event -> sparkline.getData().add(next()));
        Button other = new Button("Another list");
        other.setOnAction(event -> sparkline.setData(newList(5 + random.nextInt(40))));
        Button clear = new Button("Clear");
        clear.setOnAction(event -> sparkline.getData().clear());
        ToggleButton move = new ToggleButton("A new value every second");
        move.selectedProperty().addListener((obs, was, selected) -> {
            if (selected) {
                stream.play();
            } else {
                stream.stop();
            }
        });
        // The data stands still while the page is not shown.
        sparkline.sceneProperty().addListener((obs, old, scene) ->
                move.setSelected(move.isSelected() && scene != null));
        return createGrid(
                row(new HBox(8.0, change, append)),
                row(new HBox(8.0, other, clear)),
                row(move));
    }

    private Node shapeGrid() {
        ColorPicker color = new ColorPicker(Color.web("#346cdf"));
        color.setOnAction(event -> sparkline.setColor(color.getValue()));
        CheckBox rightToLeft = new CheckBox("Right to left");
        rightToLeft.selectedProperty().addListener((obs, was, selected) -> sparkline.setNodeOrientation(
                selected ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));
        return createGrid(
                row("Type", ChartShowcase.choice(sparkline.typeProperty(), RXSparkline.Type.values())),
                row(ChartShowcase.checkBox("Smooth", sparkline.smoothProperty())),
                row(ChartShowcase.checkBox("Last value stands out", sparkline.lastPointVisibleProperty())),
                row(ChartShowcase.checkBox("Highest and lowest stand out",
                        sparkline.extremePointsVisibleProperty())),
                row("Color", color),
                row(rightToLeft));
    }

    private Node animationGrid() {
        Slider duration = createSlider(0.0, 3000.0, sparkline.getAnimationDuration().toMillis());
        duration.valueProperty().addListener((obs, old, value) ->
                sparkline.setAnimationDuration(Duration.millis(value.doubleValue())));
        Button replay = new Button("Replay the entrance");
        replay.setOnAction(event -> sparkline.playEntrance());
        return createGrid(
                row(ChartShowcase.checkBox("Animated", sparkline.animatedProperty())),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")),
                row(replay));
    }

    private Node[] number(String label, Property<Number> property, double min, double max, String format) {
        Slider slider = createSlider(min, max, property.getValue().doubleValue());
        slider.valueProperty().addListener((obs, old, value) -> property.setValue(value));
        return row(label, slider, createValueLabel(slider, format));
    }

    // ==================== Data ====================

    private ObservableList<Number> newList(int count) {
        ObservableList<Number> list = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            list.add(next());
        }
        return list;
    }

    private Number next() {
        return random.nextInt(100);
    }

    /** Drops the first value and appends one, as live data does. */
    private void moveOn() {
        if (!sparkline.getData().isEmpty()) {
            sparkline.getData().remove(0);
        }
        sparkline.getData().add(next());
    }

    public static void main(String[] args) {
        launch(args);
    }
}
