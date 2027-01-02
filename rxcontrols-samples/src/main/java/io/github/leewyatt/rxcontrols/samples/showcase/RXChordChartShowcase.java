package io.github.leewyatt.rxcontrols.samples.showcase;


import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import java.util.List;

/**
 * Showcase for {@link RXChordChart}: the passengers between cities. The panel covers the direction
 * of the links, the nodes and what all charts share.
 */
public class RXChordChartShowcase extends LinkChartShowcase<RXChordChart> {

    /**
     * Creates the showcase.
     */
    public RXChordChartShowcase() {
        super(new RXChordChart(
                new RXChartLink("Paris", "London", 118), new RXChartLink("London", "Paris", 104),
                new RXChartLink("Paris", "Madrid", 62), new RXChartLink("Madrid", "Paris", 71),
                new RXChartLink("London", "Berlin", 55), new RXChartLink("Berlin", "London", 48),
                new RXChartLink("Berlin", "Vienna", 41), new RXChartLink("Vienna", "Berlin", 36),
                new RXChartLink("Rome", "Paris", 33), new RXChartLink("Madrid", "Rome", 24),
                new RXChartLink("Vienna", "Rome", 19)),
                List.of("Paris", "London", "Berlin", "Madrid", "Rome", "Vienna"),
                "How strongly a few nodes are connected with each other");
    }

    @Override
    List<Section> chartSections() {
        return List.of(
                section("Ring and ribbons", createGrid(
                        row(checkBox("Directed", chart.directedProperty())),
                        number("Start angle", chart.startAngleProperty(), 0.0, 360.0, "%.0f\u00b0"))),
                nodesSection());
    }

    public static void main(String[] args) {
        launch(args);
    }
}
