package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;

import java.util.List;

/**
 * Showcase for {@link RXDonutChart}: a ring or a pie of up to a dozen slices. The panel covers its
 * shape, the text in the hole and what all charts share.
 */
public class RXDonutChartShowcase extends ChartShowcase<RXChartItem, RXDonutChart> {

    /**
     * Creates the showcase.
     */
    public RXDonutChartShowcase() {
        this(new RXDonutChart(new RXChartItem("Direct", 52), new RXChartItem("Search", 33),
                new RXChartItem("Social", 24), new RXChartItem("Other", 16)), "Shares of a whole as a ring or a pie");
    }

    RXDonutChartShowcase(RXDonutChart chart, String description) {
        super(chart, description);
        chart.setTotalText("Visits");
    }

    @Override
    List<Section> chartSections() {
        CheckBox own = new CheckBox("Button in the hole (centerContent)");
        own.selectedProperty().addListener((obs, was, selected) ->
                chart.setCenterContent(selected ? new Button("Details") : null));
        return List.of(
                section("Shape", createGrid(
                        number("Hole", chart.holeRatioProperty(), 0.0, 0.95, "%.2f"),
                        number("Gap", chart.sliceGapProperty(), 0.0, 20.0, "%.0f px"),
                        number("Corners", chart.sliceRadiusProperty(), 0.0, 20.0, "%.0f px"),
                        number("Start angle", chart.startAngleProperty(), 0.0, 360.0, "%.0f\u00b0"),
                        row(checkBox("Clockwise", chart.clockwiseProperty())))),
                section("Center", createGrid(
                        row(checkBox("Total", chart.totalVisibleProperty())),
                        row(own))));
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
