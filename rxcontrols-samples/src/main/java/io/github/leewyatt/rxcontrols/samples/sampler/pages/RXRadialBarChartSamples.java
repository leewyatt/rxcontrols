package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import javafx.scene.Node;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.item;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXRadialBarChart page: the resources of a server, and thin full rings.
 */
public final class RXRadialBarChartSamples {

    private RXRadialBarChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXRadialBarChart.description"),
                List.of(
                        SampleCard.medium(example("RXRadialBarChart.resources.title"),
                                example("RXRadialBarChart.resources.hint"),
                                resources()),
                        SampleCard.medium(example("RXRadialBarChart.fullRings.title"),
                                example("RXRadialBarChart.fullRings.hint"),
                                fullRings())),
                null));
    }

    private static Node resources() {
        RXRadialBarChart chart = new RXRadialBarChart(item("ChartKit.compute", 86), item("ChartKit.memory", 72),
                item("common.storage", 61), item("ChartKit.network", 43));
        chart.setValueTextFactory(ChartKit::percent);
        return newValues(sized(chart, 400.0, 300.0), () ->
                chart.getData().forEach(bar -> bar.setValue(Math.min(100.0, ChartKit.changed(bar.getValue())))));
    }

    private static Node fullRings() {
        RXRadialBarChart chart = new RXRadialBarChart(item("common.photos", 48), item("common.videos", 31),
                item("common.music", 12));
        chart.setSweepAngle(360.0);
        chart.setBarThickness(10.0);
        chart.setBarGap(6.0);
        chart.setMaxValue(0.0);
        chart.setLabelsVisible(false);
        chart.setLegendVisible(true);
        chart.setValueTextFactory(value -> value.intValue() + " GB");
        return sized(chart, 340.0, 340.0);
    }
}
