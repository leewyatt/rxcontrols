package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXRadarChart;
import javafx.scene.Node;

import java.util.List;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXRadarChart page: two designs compared, and outlines without areas on a round grid.
 */
public final class RXRadarChartSamples {

    private RXRadarChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXRadarChart.description"),
                List.of(
                        SampleCard.medium(example("RXRadarChart.twoDesigns.title"),
                                example("RXRadarChart.twoDesigns.hint"),
                                twoDesigns()),
                        SampleCard.medium(example("RXRadarChart.roundGrid.title"),
                                example("RXRadarChart.roundGrid.hint"),
                                roundGrid())),
                null));
    }

    private static RXRadarChart chart(RXChartSeries... series) {
        RXRadarChart chart = new RXRadarChart(series);
        chart.getCategories().setAll(Stream
                .of("speed", "usability", "stability", "extensibility", "compatibility", "upkeep")
                .map(key -> ui("ChartKit." + key)).toList());
        chart.setMaxValue(100.0);
        return chart;
    }

    private static Node twoDesigns() {
        return sized(chart(new RXChartSeries(ui("ChartKit.designA"), 92, 68, 82, 64, 90, 70),
                new RXChartSeries(ui("ChartKit.designB"), 55, 88, 55, 82, 48, 88)), 400.0, 340.0);
    }

    private static Node roundGrid() {
        RXRadarChart chart = chart(new RXChartSeries(ui("ChartKit.lastMonth"), 48, 60, 52, 40, 66, 58),
                new RXChartSeries(ui("ChartKit.thisMonth"), 74, 82, 70, 63, 78, 85));
        chart.setGridShape(RXRadarChart.GridShape.CIRCLE);
        chart.setAreaVisible(false);
        return sized(chart, 400.0, 340.0);
    }
}
