package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXRadarChart;
import javafx.scene.control.Slider;

import java.util.List;

/**
 * Showcase for {@link RXRadarChart}: series compared in several respects. The panel covers the grid, the
 * outlines, the categories and what all charts share.
 */
public class RXRadarChartShowcase extends ChartShowcase<RXChartSeries, RXRadarChart> {

    /**
     * Creates the showcase.
     */
    public RXRadarChartShowcase() {
        super(new RXRadarChart(new RXChartSeries("Design A", 92, 68, 82, 64, 90, 70),
                new RXChartSeries("Design B", 55, 88, 55, 82, 48, 88)), "Several things compared in several respects");
        showCategories(6);
    }

    @Override
    List<Section> chartSections() {
        Slider categories = createSlider(3.0, 12.0, 6.0);
        categories.valueProperty().addListener((obs, old, value) -> showCategories(value.intValue()));
        return List.of(
                section("Grid", createGrid(
                        row("Shape", choice(chart.gridShapeProperty(), RXRadarChart.GridShape.values())),
                        number("Rings", chart.ringCountProperty(), 0.0, 10.0, "%.0f"),
                        number("Maximum (0 = auto)", chart.maxValueProperty(), 0.0, 200.0, "%.0f"),
                        row("Categories", categories, createValueLabel(categories, "%.0f")))),
                section("Outlines", createGrid(
                        row(checkBox("Areas", chart.areaVisibleProperty())),
                        row(checkBox("Symbols", chart.symbolsVisibleProperty())))));
    }

    @Override
    RXChartSeries newElement(String name) {
        return new RXChartSeries(name, values(chart.getCategories().size()));
    }

    @Override
    void change(RXChartSeries element) {
        changeSeries(element);
    }

    private void showCategories(int count) {
        if (count == chart.getCategories().size()) {
            return;
        }
        List<String> names = List.of("Speed", "Usability", "Stability", "Growth", "Compatibility", "Upkeep", "Price",
                "Support", "Safety", "Docs", "Size", "Reach");
        chart.getCategories().setAll(names.subList(0, count));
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
