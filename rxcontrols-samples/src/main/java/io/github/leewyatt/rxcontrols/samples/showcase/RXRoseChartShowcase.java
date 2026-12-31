package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXRoseChart;

/**
 * Showcase for {@link RXRoseChart}: petals of the same angle whose areas show the values. The panel
 * is the one of the donut chart; the total shows once the hole is large enough.
 */
public class RXRoseChartShowcase extends RXDonutChartShowcase {

    /**
     * Creates the showcase.
     */
    public RXRoseChartShowcase() {
        super(new RXRoseChart(new RXChartItem("Mon", 43), new RXChartItem("Tue", 59),
                new RXChartItem("Wed", 48), new RXChartItem("Thu", 76), new RXChartItem("Fri", 68),
                new RXChartItem("Sat", 89), new RXChartItem("Sun", 34)), "Amounts as petals of the same angle");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
