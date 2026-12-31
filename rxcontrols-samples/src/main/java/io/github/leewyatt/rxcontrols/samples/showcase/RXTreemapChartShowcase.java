package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import javafx.scene.control.Button;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Showcase for {@link RXTreemapChart}: tiles whose areas compare the items. The panel covers the tiles,
 * their labels and what all charts share.
 */
public class RXTreemapChartShowcase extends ChartShowcase<RXChartItem, RXTreemapChart> {

    /**
     * Creates the showcase.
     */
    public RXTreemapChartShowcase() {
        super(new RXTreemapChart(new RXChartItem("East", 40), new RXChartItem("South", 24),
                new RXChartItem("North", 16), new RXChartItem("West", 10), new RXChartItem("Center", 6),
                new RXChartItem("Other", 4)), "Shares of a whole as tiles");
    }

    @Override
    List<Section> chartSections() {
        Button many = new Button("Add 20 small ones");
        many.setOnAction(event -> IntStream.range(0, 20).forEach(i ->
                chart.getData().add(new RXChartItem("Small " + i, 1 + random.nextInt(8)))));
        return List.of(section("Tiles", createGrid(
                number("Gap", chart.tileGapProperty(), 0.0, 20.0, "%.0f px"),
                number("Corners", chart.tileRadiusProperty(), 0.0, 30.0, "%.0f px"),
                row(checkBox("Labels", chart.labelsVisibleProperty())),
                row(many))));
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
