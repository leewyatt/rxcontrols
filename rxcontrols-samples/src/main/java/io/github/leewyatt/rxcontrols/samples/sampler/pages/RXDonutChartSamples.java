package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDonutChart;
import javafx.scene.Node;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.item;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXDonutChart page: visitors by source with their total, a pie, and a ring with a control in its hole.
 */
public final class RXDonutChartSamples {

    private RXDonutChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXDonutChart.description"),
                List.of(
                        SampleCard.medium(example("RXDonutChart.trafficSources.title"),
                                example("RXDonutChart.trafficSources.hint"),
                                trafficSources()),
                        SampleCard.medium(example("RXDonutChart.pie.title"),
                                example("RXDonutChart.pie.hint"),
                                pie()),
                        SampleCard.medium(example("RXDonutChart.centerContent.title"),
                                example("RXDonutChart.centerContent.hint"),
                                centerContent())),
                null));
    }

    private static Node trafficSources() {
        RXDonutChart chart = new RXDonutChart(item("ChartKit.direct", 5200), item("common.search", 3300),
                item("ChartKit.social", 2400), item("ChartKit.other", 1600));
        chart.setTotalText(ui("ChartKit.visits"));
        return newValues(sized(chart, 340.0, 300.0), () ->
                chart.getData().forEach(slice -> slice.setValue(ChartKit.changed(slice.getValue()))));
    }

    private static Node pie() {
        RXDonutChart chart = new RXDonutChart(item("common.photos", 48), item("common.videos", 31),
                item("common.music", 12), item("ChartKit.documents", 9));
        chart.setHoleRatio(0.0);
        chart.setSliceGap(3.0);
        chart.setValueTextFactory(value -> value.intValue() + " GB");
        return sized(chart, 340.0, 340.0);
    }

    private static Node centerContent() {
        RXDonutChart chart = new RXDonutChart(item("ChartKit.compute", 62), item("ChartKit.memory", 25),
                item("common.storage", 13));
        chart.setHoleRatio(0.8);
        RXButton details = new RXButton(ui("common.details"));
        chart.setCenterContent(details);
        return sized(chart, 340.0, 320.0);
    }
}
