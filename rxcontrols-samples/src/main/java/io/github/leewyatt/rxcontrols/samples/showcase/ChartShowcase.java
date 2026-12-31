package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChart;
import io.github.leewyatt.rxcontrols.chart.RXChartElement;
import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.Property;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * What the showcases of the charts have in common: the preview with a line that names the last
 * click, and the sections for the data, the legend, the tooltip and the animation.
 *
 * @param <T> the type of the data
 * @param <C> the type of the chart
 */
abstract class ChartShowcase<T extends RXChartElement, C extends RXChart<T>> extends RXShowcaseApplication {

    final C chart;
    final Random random = new Random(11);
    private final String description;
    private final Label status = new Label("Click a mark of the chart");
    private int added;

    ChartShowcase(C chart, String description) {
        this.chart = chart;
        this.description = description;
    }

    @Override
    protected final String title() {
        return chart.getClass().getSimpleName();
    }

    @Override
    protected final String subtitle() {
        return description;
    }

    @Override
    protected double sceneWidth() {
        return 1120.0;
    }

    @Override
    protected double sceneHeight() {
        return 760.0;
    }

    @Override
    protected Node createPreview() {
        chart.setOnAction(event -> {
            RXChartElement element = event.getElement();
            String name = element == null ? "no element" : element.getName();
            if (element instanceof RXChartLink link) {
                name = link.getSource() + " \u2192 " + link.getTarget();
            }
            status.setText("Clicked: " + name + (event.getIndex() < 0 ? "" : ", index " + event.getIndex()));
        });
        VBox preview = new VBox(12.0, chart, status);
        preview.setPadding(new Insets(20.0));
        VBox.setVgrow(chart, Priority.ALWAYS);
        return preview;
    }

    @Override
    protected final List<Section> createSections() {
        List<Section> sections = new ArrayList<>(chartSections());
        sections.add(section("Data", dataGrid()));
        sections.add(section("Title, legend and tooltip", legendGrid()));
        sections.add(section("Animation", animationGrid()));
        return sections;
    }

    /** Returns the sections for the properties of this chart. */
    abstract List<Section> chartSections();

    /** Creates an element to add to the data. */
    abstract T newElement(String name);

    /** Gives an element new values. */
    abstract void change(T element);

    /** Returns whether the chart draws an element in its color. */
    boolean usesElementColors() {
        return true;
    }

    /** Returns whether the legend lists the elements. */
    boolean listsElements() {
        return true;
    }

    // ==================== Shared sections ====================

    private Node dataGrid() {
        Button change = new Button("New values");
        change.setOnAction(event -> chart.getData().forEach(this::change));
        Button add = new Button("Add");
        add.setOnAction(event -> chart.getData().add(newElement("Added " + ++added)));
        Button remove = new Button("Remove last");
        remove.setOnAction(event -> {
            if (!chart.getData().isEmpty()) {
                chart.getData().remove(chart.getData().size() - 1);
            }
        });
        Button first = new Button("Show or hide first");
        first.setOnAction(event -> {
            if (!chart.getData().isEmpty()) {
                chart.getData().get(0).setVisible(!chart.getData().get(0).isVisible());
            }
        });
        ColorPicker color = new ColorPicker(Color.web("#346cdf"));
        color.setOnAction(event -> {
            if (!chart.getData().isEmpty()) {
                chart.getData().get(0).setColor(color.getValue());
            }
        });
        CheckBox units = new CheckBox("Values with a unit (valueTextFactory)");
        units.selectedProperty().addListener((obs, was, selected) ->
                chart.setValueTextFactory(selected ? value -> Math.round(value.doubleValue()) + " kg" : null));
        List<Node[]> rows = new ArrayList<>(List.of(
                row(new HBox(8.0, change, add, remove)),
                row(first),
                row(units)));
        if (usesElementColors()) {
            rows.add(row("Color of first", color));
        }
        return createGrid(rows.toArray(Node[][]::new));
    }

    private Node legendGrid() {
        TextField title = new TextField();
        title.setPromptText("No title");
        chart.titleProperty().bind(title.textProperty());
        List<Node[]> rows = new ArrayList<>(List.of(
                row("Title", title),
                row(checkBox("Legend", chart.legendVisibleProperty())),
                row("Legend side", choice(chart.legendSideProperty(), Side.values()))));
        if (listsElements()) {
            rows.add(row(checkBox("A click on the legend shows or hides", chart.legendToggleEnabledProperty())));
        }
        rows.add(row(checkBox("Tooltip", chart.tooltipVisibleProperty())));
        rows.add(row(rightToLeft()));
        return createGrid(rows.toArray(Node[][]::new));
    }

    private Node rightToLeft() {
        CheckBox checkBox = new CheckBox("Right to left");
        checkBox.selectedProperty().addListener((obs, was, selected) -> chart.setNodeOrientation(
                selected ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));
        return checkBox;
    }

    private Node animationGrid() {
        Slider duration = createSlider(0.0, 3000.0, chart.getAnimationDuration().toMillis());
        duration.valueProperty().addListener((obs, old, value) ->
                chart.setAnimationDuration(Duration.millis(value.doubleValue())));
        Button replay = new Button("Replay the entrance");
        replay.setOnAction(event -> chart.playEntrance());
        return createGrid(
                row(checkBox("Animated", chart.animatedProperty())),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")),
                row(replay));
    }

    // ==================== Controls ====================

    static CheckBox checkBox(String text, BooleanProperty property) {
        CheckBox checkBox = new CheckBox(text);
        checkBox.selectedProperty().bindBidirectional(property);
        return checkBox;
    }

    @SafeVarargs
    static <V> ChoiceBox<V> choice(Property<V> property, V... values) {
        ChoiceBox<V> choice = new ChoiceBox<>();
        choice.getItems().setAll(values);
        choice.valueProperty().bindBidirectional(property);
        return choice;
    }

    /** Returns a row with a slider for a number. */
    final Node[] number(String label, Property<Number> property, double min, double max, String format) {
        Slider slider = createSlider(min, max, property.getValue().doubleValue());
        slider.valueProperty().addListener((obs, old, value) -> property.setValue(value));
        return row(label, slider, createValueLabel(slider, format));
    }

    /** Returns random whole numbers from 10 to 100. */
    final Number[] values(int count) {
        return IntStream.range(0, count).mapToObj(i -> (Number) (10 + random.nextInt(91))).toArray(Number[]::new);
    }

    final RXChartItem newItem(String name) {
        return new RXChartItem(name, 10 + random.nextInt(91));
    }

    final void changeItem(RXChartItem item) {
        item.setValue(10 + random.nextInt(91));
    }

    final void changeSeries(RXChartSeries series) {
        series.getValues().setAll(values(Math.max(1, series.getValues().size())));
    }
}
