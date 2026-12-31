package io.github.leewyatt.rxcontrols.samples.showcase;


import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart.NodeAlignment;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import java.util.List;

/**
 * Showcase for {@link RXSankeyChart}: energy from its sources to its uses. The panel covers the
 * layers, the nodes and what all charts share.
 */
public class RXSankeyChartShowcase extends LinkChartShowcase<RXSankeyChart> {

    /**
     * Creates the showcase.
     */
    public RXSankeyChartShowcase() {
        super(new RXSankeyChart(
                new RXChartLink("Solar", "Electricity", 38), new RXChartLink("Wind", "Electricity", 52),
                new RXChartLink("Gas", "Electricity", 34), new RXChartLink("Gas", "Heat", 46),
                new RXChartLink("Oil", "Heat", 12), new RXChartLink("Oil", "Transport", 58),
                new RXChartLink("Electricity", "Industry", 44), new RXChartLink("Electricity", "Homes", 36),
                new RXChartLink("Electricity", "Transport", 14), new RXChartLink("Electricity", "Losses", 20),
                new RXChartLink("Heat", "Homes", 40), new RXChartLink("Heat", "Industry", 18)),
                List.of("Solar", "Wind", "Gas", "Oil", "Electricity", "Heat", "Industry", "Homes", "Transport",
                        "Losses"),
                "How amounts flow from stage to stage");
    }

    @Override
    List<Section> chartSections() {
        return List.of(
                section("Layers", createGrid(
                        row("Alignment", choice(chart.nodeAlignmentProperty(), NodeAlignment.values())))),
                nodesSection());
    }

    public static void main(String[] args) {
        launch(args);
    }
}
