package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Random;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.months;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXStreamChart page: the plays of music genres over a year, the sources of the visits with their
 * names in the bands, and data that moves on every second.
 */
public final class RXStreamChartSamples {

    private RXStreamChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page, which the live data follows
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXStreamChart.description"),
                List.of(
                        SampleCard.canvas(example("RXStreamChart.genres.title"),
                                example("RXStreamChart.genres.hint"),
                                genres()),
                        SampleCard.medium(example("RXStreamChart.names.title"),
                                example("RXStreamChart.names.hint"),
                                names()),
                        SampleCard.medium(example("RXStreamChart.liveData.title"),
                                example("RXStreamChart.liveData.hint"),
                                liveData(life))),
                null));
    }

    private static RXStreamChart chart(List<String> categories, RXChartSeries... series) {
        RXStreamChart chart = new RXStreamChart(series);
        chart.getCategories().setAll(categories);
        return chart;
    }

    private static Node genres() {
        RXStreamChart chart = chart(months(12),
                new RXChartSeries(ui("ChartKit.pop"), 28, 36, 52, 74, 92, 84, 60, 44, 30, 38, 62, 90),
                new RXChartSeries(ui("ChartKit.rock"), 40, 52, 46, 34, 26, 30, 48, 66, 56, 40, 32, 28),
                new RXChartSeries(ui("ChartKit.electronic"), 12, 16, 26, 44, 68, 90, 96, 72, 40, 26, 20, 16),
                new RXChartSeries(ui("ChartKit.hipHop"), 30, 26, 22, 28, 40, 44, 36, 28, 30, 44, 70, 66),
                new RXChartSeries(ui("ChartKit.jazz"), 10, 14, 20, 18, 14, 12, 18, 28, 30, 24, 18, 14),
                new RXChartSeries(ui("ChartKit.classical"), 26, 20, 14, 10, 8, 8, 10, 12, 14, 20, 30, 48));
        return newValues(sized(chart, 0.0, 320.0), () -> chart.getData().forEach(series ->
                series.getValues().replaceAll(value -> ChartKit.changed(value.doubleValue()))));
    }

    private static Node names() {
        RXStreamChart chart = chart(months(8),
                new RXChartSeries(ui("ChartKit.direct"), 42, 45, 51, 49, 44, 47, 55, 61),
                new RXChartSeries(ui("common.search"), 28, 33, 39, 48, 56, 53, 46, 41),
                new RXChartSeries(ui("ChartKit.social"), 52, 44, 35, 28, 30, 38, 45, 48),
                new RXChartSeries(ui("common.mail"), 20, 24, 27, 23, 19, 22, 28, 34));
        chart.setLabelsVisible(true);
        chart.setLegendVisible(false);
        return sized(chart, 440.0, 300.0);
    }

    private static Node liveData(SampleLifecycle life) {
        Random random = new Random(12);
        RXStreamChart chart = chart(List.of(), new RXChartSeries(ui("common.search")),
                new RXChartSeries(ui("common.upload")), new RXChartSeries(ui("common.chat")));
        // A second of time per point; the names are the times.
        DateTimeFormatter format = DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM);
        LocalTime now = LocalTime.now();
        for (int i = 19; i >= 0; i--) {
            chart.getCategories().add(format.format(now.minusSeconds(i)));
            chart.getData().forEach(series -> series.getValues().add(20 + random.nextInt(60)));
        }
        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> {
            chart.getCategories().remove(0);
            chart.getCategories().add(format.format(LocalTime.now()));
            chart.getData().forEach(series -> {
                series.getValues().remove(0);
                series.getValues().add(20 + random.nextInt(60));
            });
        }));
        clock.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(clock);
        return sized(chart, 440.0, 300.0);
    }
}
