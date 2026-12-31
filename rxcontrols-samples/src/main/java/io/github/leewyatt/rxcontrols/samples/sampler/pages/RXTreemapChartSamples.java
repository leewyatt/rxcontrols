package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.scene.Node;

import java.util.List;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.item;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXTreemapChart page: the sales of six regions, and the many folders of a disk.
 */
public final class RXTreemapChartSamples {

    private RXTreemapChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXTreemapChart.description"),
                List.of(
                        SampleCard.medium(example("RXTreemapChart.regions.title"),
                                example("RXTreemapChart.regions.hint"),
                                regions()),
                        SampleCard.medium(example("RXTreemapChart.diskSpace.title"),
                                example("RXTreemapChart.diskSpace.hint"),
                                diskSpace())),
                null));
    }

    private static Node regions() {
        RXTreemapChart chart = new RXTreemapChart(
                item("ChartKit.east", 40), item("ChartKit.south", 24), item("ChartKit.north", 16),
                item("ChartKit.west", 10), item("common.center", 6), item("ChartKit.other", 4));
        return newValues(sized(chart, 440.0, 280.0), () ->
                chart.getData().forEach(tile -> tile.setValue(ChartKit.changed(tile.getValue()))));
    }

    private static Node diskSpace() {
        RXTreemapChart chart = new RXTreemapChart(item("common.photos", 118), item("common.videos", 96),
                item("common.music", 41), item("ChartKit.documents", 24), item("ChartKit.other", 18));
        IntStream.rangeClosed(1, 16).forEach(i ->
                chart.getData().add(new RXChartItem(ui("ChartKit.folder").formatted(i), 16.0 / i)));
        chart.setTileGap(2.0);
        chart.setTileRadius(2.0);
        chart.setValueTextFactory(value -> RXFormat.fileSize(Math.round(value.doubleValue() * 1e9)));
        return sized(chart, 440.0, 330.0);
    }
}
