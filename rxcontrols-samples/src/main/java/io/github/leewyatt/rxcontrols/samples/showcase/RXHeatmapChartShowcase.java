package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Slider;
import javafx.scene.paint.Color;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Showcase for {@link RXHeatmapChart}: a table whose cells are colored by value, up to a year of days.
 * The panel covers the range, the levels, the cells and what all charts share.
 */
public class RXHeatmapChartShowcase extends ChartShowcase<RXChartSeries, RXHeatmapChart> {

    /**
     * Creates the showcase.
     */
    public RXHeatmapChartShowcase() {
        super(new RXHeatmapChart(), "A table of values as colors");
        for (String day : List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) {
            chart.getData().add(new RXChartSeries(day));
        }
        showColumns(14);
    }

    @Override
    List<Section> chartSections() {
        Slider columns = createSlider(1.0, 53.0, 14.0);
        columns.valueProperty().addListener((obs, old, value) -> showColumns(value.intValue()));
        ColorPicker high = new ColorPicker(Color.web("#0bab98"));
        high.setOnAction(event -> chart.setHighColor(high.getValue()));
        return List.of(
                section("Range", createGrid(
                        row(checkBox("Range of the values (autoRanging)", chart.autoRangingProperty())),
                        number("Lower bound", chart.lowerBoundProperty(), 0.0, 100.0, "%.0f"),
                        number("Upper bound", chart.upperBoundProperty(), 0.0, 100.0, "%.0f"),
                        number("Levels", chart.levelCountProperty(), 2.0, 12.0, "%.0f"),
                        row("Highest color", high))),
                section("Cells", createGrid(
                        row("Columns", columns, createValueLabel(columns, "%.0f")),
                        number("Gap", chart.cellGapProperty(), 0.0, 12.0, "%.0f px"),
                        number("Corners", chart.cellRadiusProperty(), 0.0, 16.0, "%.0f px"),
                        row(checkBox("Values in the cells", chart.valueLabelsVisibleProperty())))));
    }

    @Override
    boolean usesElementColors() {
        return false;
    }

    @Override
    boolean listsElements() {
        return false;
    }

    @Override
    RXChartSeries newElement(String name) {
        return new RXChartSeries(name, values(chart.getCategories().size()));
    }

    @Override
    void change(RXChartSeries element) {
        changeSeries(element);
    }

    private void showColumns(int count) {
        if (count == chart.getCategories().size()) {
            return;
        }
        chart.getCategories().setAll(IntStream.rangeClosed(1, count).mapToObj(week -> "W" + week).toList());
        for (RXChartSeries series : chart.getData()) {
            while (series.getValues().size() < count) {
                series.getValues().addAll(values(1));
            }
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
