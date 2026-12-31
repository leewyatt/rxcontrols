package io.github.leewyatt.rxcontrols.samples.showcase;


import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import java.util.List;

/**
 * Showcase for {@link RXRadialBarChart}: one bar per ring. The panel covers the maximum, the angle, the
 * bars and what all charts share.
 */
public class RXRadialBarChartShowcase extends ChartShowcase<RXChartItem, RXRadialBarChart> {

    /**
     * Creates the showcase.
     */
    public RXRadialBarChartShowcase() {
        super(new RXRadialBarChart(new RXChartItem("Compute", 86), new RXChartItem("Memory", 72),
                new RXChartItem("Storage", 61), new RXChartItem("Network", 43)), "Values side by side as rings");
    }

    @Override
    List<Section> chartSections() {
        return List.of(section("Rings", createGrid(
                number("Maximum (0 = auto)", chart.maxValueProperty(), 0.0, 200.0, "%.0f"),
                number("Full angle", chart.sweepAngleProperty(), 30.0, 360.0, "%.0f\u00b0"),
                number("Thickness", chart.barThicknessProperty(), 2.0, 40.0, "%.0f px"),
                number("Gap", chart.barGapProperty(), 0.0, 30.0, "%.0f px"),
                row(checkBox("Labels at the start", chart.labelsVisibleProperty())))));
    }

    @Override
    RXChartItem newElement(String name) {
        return newItem(name);
    }

    @Override
    void change(RXChartItem element) {
        changeItem(element);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
