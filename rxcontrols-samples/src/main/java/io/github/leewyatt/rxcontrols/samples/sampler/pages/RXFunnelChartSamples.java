package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import javafx.geometry.Orientation;
import javafx.scene.Node;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.item;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXFunnelChart page: the way from a visit to an order, and applications as a smooth funnel that
 * lies on its side.
 */
public final class RXFunnelChartSamples {

    private RXFunnelChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXFunnelChart.description"),
                List.of(
                        SampleCard.medium(example("RXFunnelChart.orders.title"),
                                example("RXFunnelChart.orders.hint"),
                                orders()),
                        SampleCard.medium(example("RXFunnelChart.applications.title"),
                                example("RXFunnelChart.applications.hint"),
                                applications())),
                null));
    }

    private static Node orders() {
        RXFunnelChart chart = new RXFunnelChart(
                item("ChartKit.visits", 12000), item("ChartKit.productPages", 8640), item("ChartKit.carts", 4210),
                item("ChartKit.checkouts", 2380), item("ChartKit.orders", 1905));
        return newValues(sized(chart, 440.0, 300.0), () -> {
            double former = chart.getData().get(0).getValue();
            for (RXChartItem stage : chart.getData()) {
                former = Math.min(former, ChartKit.changed(stage.getValue()));
                stage.setValue(former);
            }
        });
    }

    private static Node applications() {
        RXFunnelChart chart = new RXFunnelChart(
                item("ChartKit.applications", 420), item("ChartKit.interviews", 168), item("ChartKit.offers", 54),
                item("ChartKit.hires", 41));
        chart.setOrientation(Orientation.HORIZONTAL);
        chart.setSmooth(true);
        chart.setStageGap(0.0);
        chart.setStageRadius(0.0);
        return sized(chart, 440.0, 300.0);
    }
}
