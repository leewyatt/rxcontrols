package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXBulletChart;
import io.github.leewyatt.rxcontrols.chart.RXBulletItem;
import javafx.scene.Node;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXBulletChart page: the sales of each channel against their targets.
 */
public final class RXBulletChartSamples {

    private RXBulletChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXBulletChart.description"),
                List.of(
                        SampleCard.canvas(example("RXBulletChart.salesTargets.title"),
                                example("RXBulletChart.salesTargets.hint"),
                                salesTargets())),
                null));
    }

    private static Node salesTargets() {
        RXBulletChart chart = new RXBulletChart(
                target("ChartKit.directSales", 92, 88), target("ChartKit.onlineShop", 82, 76),
                target("ChartKit.retail", 68, 83), target("ChartKit.partners", 56, 62),
                target("ChartKit.other", 35, 57));
        chart.setMaxValue(100.0);
        chart.setValueTextFactory(ChartKit::percent);
        return newValues(sized(chart, 0.0, 260.0), () ->
                chart.getData().forEach(bar -> bar.setValue(Math.min(100.0, ChartKit.changed(bar.getValue())))));
    }

    private static RXBulletItem target(String key, double value, double target) {
        return new RXBulletItem(ui(key), value, target);
    }
}
