package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import javafx.geometry.Orientation;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;

import java.util.List;

/**
 * Showcase for {@link RXFunnelChart}: the stages of a process and how many get to each. The panel
 * covers the stages, the labels, the conversions and what all charts share.
 */
public class RXFunnelChartShowcase extends ChartShowcase<RXChartItem, RXFunnelChart> {

    /**
     * Creates the showcase.
     */
    public RXFunnelChartShowcase() {
        super(new RXFunnelChart(new RXChartItem("Visits", 12000), new RXChartItem("Product pages", 8640),
                new RXChartItem("Carts", 4210), new RXChartItem("Checkouts", 2380),
                new RXChartItem("Orders", 1905)), "The stages of a process, and how many get to each");
    }

    @Override
    List<Section> chartSections() {
        TextField ofPrevious = new TextField();
        ofPrevious.textProperty().bindBidirectional(chart.ofPreviousTextProperty());
        TextField ofFirst = new TextField();
        ofFirst.textProperty().bindBidirectional(chart.ofFirstTextProperty());
        Button zero = new Button("Last stage to 0");
        zero.setOnAction(event -> {
            if (!chart.getData().isEmpty()) {
                chart.getData().get(chart.getData().size() - 1).setValue(0.0);
            }
        });
        return List.of(
                section("Stages", createGrid(
                        row("Orientation", choice(chart.orientationProperty(), Orientation.values())),
                        number("Gap", chart.stageGapProperty(), 0.0, 24.0, "%.0f px"),
                        number("Corners", chart.stageRadiusProperty(), 0.0, 24.0, "%.0f px"),
                        row(checkBox("Smooth", chart.smoothProperty())),
                        row(zero))),
                section("Labels", createGrid(
                        row(checkBox("Names and values", chart.labelsVisibleProperty())),
                        row(checkBox("Conversions", chart.conversionsVisibleProperty())),
                        row("Tooltip: previous", ofPrevious),
                        row("Tooltip: first", ofFirst))));
    }

    @Override
    RXChartItem newElement(String name) {
        int size = chart.getData().size();
        double last = size == 0 ? 10000.0 : chart.getData().get(size - 1).getValue();
        return new RXChartItem(name, share(last));
    }

    // The stages change one after the other, each to a part of the one before.
    @Override
    void change(RXChartItem element) {
        int index = chart.getData().indexOf(element);
        element.setValue(index == 0 ? 5000 + random.nextInt(10000) : share(chart.getData().get(index - 1).getValue()));
    }

    private double share(double value) {
        return Math.rint(value * (0.4 + random.nextDouble() / 2.0));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
