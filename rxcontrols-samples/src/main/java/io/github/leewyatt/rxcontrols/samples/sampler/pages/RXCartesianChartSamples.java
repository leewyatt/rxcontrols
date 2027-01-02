package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.chart.RXBarSeries;
import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXCartesianSeries;
import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import io.github.leewyatt.rxcontrols.chart.RXRangeSeries;
import io.github.leewyatt.rxcontrols.chart.RXWaterfallSeries;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.months;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.weekdays;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXCartesianChart page: two months compared, stacked areas, ranges, bars with a line that has an axis of
 * its own, bars that stand or lie, a band of response times with the median, the steps from the sales to the
 * profit, and data that moves on every second.
 */
public final class RXCartesianChartSamples {

    private RXCartesianChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page, which the live data follows
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXCartesianChart.description"),
                List.of(
                        SampleCard.canvas(example("RXCartesianChart.trend.title"),
                                example("RXCartesianChart.trend.hint"),
                                trend()),
                        SampleCard.medium(example("RXCartesianChart.stackedAreas.title"),
                                example("RXCartesianChart.stackedAreas.hint"),
                                stackedAreas()),
                        SampleCard.medium(example("RXCartesianChart.ranges.title"),
                                example("RXCartesianChart.ranges.hint"),
                                ranges()),
                        SampleCard.medium(example("RXCartesianChart.barsAndLine.title"),
                                example("RXCartesianChart.barsAndLine.hint"),
                                barsAndLine()),
                        SampleCard.medium(example("RXCartesianChart.groupedBars.title"),
                                example("RXCartesianChart.groupedBars.hint"),
                                groupedBars()),
                        SampleCard.canvas(example("RXCartesianChart.responseTimes.title"),
                                example("RXCartesianChart.responseTimes.hint"),
                                responseTimes()),
                        SampleCard.canvas(example("RXCartesianChart.waterfall.title"),
                                example("RXCartesianChart.waterfall.hint"),
                                waterfall()),
                        SampleCard.canvas(example("RXCartesianChart.liveData.title"),
                                example("RXCartesianChart.liveData.hint"),
                                liveData(life))),
                null));
    }

    private static RXCartesianChart chart(List<String> categories, RXCartesianSeries... series) {
        RXCartesianChart chart = new RXCartesianChart(series);
        chart.getCategories().setAll(categories);
        return chart;
    }

    private static Node trend() {
        RXLineSeries current = new RXLineSeries(ui("ChartKit.thisMonth"),
                32, 45, 39, 56, 71, 53, 62, 86, 72, 95, 88, 109, 98);
        current.setAreaVisible(true);
        RXLineSeries former = new RXLineSeries(ui("ChartKit.lastMonth"),
                16, 24, 21, 35, 29, 42, 33, 54, 49, 64, 50, 70, 69);
        former.setDashed(true);
        return sized(chart(IntStream.rangeClosed(1, 13).mapToObj(String::valueOf).toList(), current, former),
                0.0, 300.0);
    }

    private static Node barsAndLine() {
        RXBarSeries visits = new RXBarSeries(ui("ChartKit.visits"), 43, 59, 48, 76, 68, 89, 82, 64, 79, 93);
        RXLineSeries rate = new RXLineSeries(ui("ChartKit.conversion"), 11, 23, 19, 27, 21, 32, 27, 35, 29, 38);
        rate.setSecondaryAxis(true);
        rate.setSymbolsVisible(true);
        rate.setValueTextFactory(ChartKit::percent);
        return sized(chart(months(10), visits, rate), 440.0, 300.0);
    }

    private static Node groupedBars() {
        RXCartesianChart chart = chart(weekdays(),
                new RXBarSeries(ui("ChartKit.newVisitors"), 45, 69, 57, 87, 73, 96, 83),
                new RXBarSeries(ui("ChartKit.returningVisitors"), 29, 42, 36, 51, 58, 60, 47));
        RXSegmentedControl<Orientation> orientation = new RXSegmentedControl<>();
        orientation.getItems().addAll(List.of(
                RXSegmentedItem.of(Orientation.VERTICAL, ui("ChartKit.upright")),
                RXSegmentedItem.of(Orientation.HORIZONTAL, ui("ChartKit.lying"))));
        orientation.valueProperty().bindBidirectional(chart.orientationProperty());
        VBox box = new VBox(12.0, sized(chart, 440.0, 260.0), orientation);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node stackedAreas() {
        return sized(chart(months(12),
                stacked("ChartKit.plans", 22, 18, 24, 19, 31, 29, 37, 34, 45, 48, 42, 55),
                stacked("ChartKit.shop", 9, 16, 15, 28, 19, 28, 22, 20, 29, 24, 36, 31),
                stacked("ChartKit.service", 10, 16, 11, 16, 17, 11, 10, 23, 17, 10, 14, 22)), 440.0, 300.0);
    }

    private static RXLineSeries stacked(String key, Number... values) {
        RXLineSeries series = new RXLineSeries(ui(key), values);
        series.setAreaVisible(true);
        series.setStackGroup("revenue");
        return series;
    }

    private static Node ranges() {
        RXRangeSeries temperature = new RXRangeSeries(ui("ChartKit.temperature"),
                List.of(8, 9, 12, 11, 7, 10, 13), List.of(17, 21, 24, 19, 15, 22, 26));
        temperature.setValueTextFactory(value -> value.intValue() + " \u00b0C");
        return sized(chart(weekdays(), temperature), 440.0, 300.0);
    }

    private static Node responseTimes() {
        RXRangeSeries band = new RXRangeSeries("P10\u2013P90",
                List.of(42, 40, 39, 41, 48, 62, 78, 84, 73, 66, 58, 47),
                List.of(118, 109, 104, 121, 156, 214, 287, 316, 262, 221, 178, 137));
        band.setShape(RXRangeSeries.Shape.AREA);
        RXLineSeries median = new RXLineSeries(ui("ChartKit.median"),
                71, 66, 64, 69, 84, 112, 146, 158, 134, 117, 98, 79);
        RXCartesianChart chart = chart(IntStream.range(0, 12).mapToObj("%02d:00"::formatted).toList(), band, median);
        chart.setValueTextFactory(value -> value.intValue() + " ms");
        // The line has the color of the band it belongs to.
        chart.setStyle("-rx-chart-color-2: -rx-chart-color-1;");
        return sized(chart, 0.0, 280.0);
    }

    private static Node waterfall() {
        RXWaterfallSeries profit = new RXWaterfallSeries(ui("ChartKit.profit"),
                820, 145, null, -240, -190, -62, null, 38, -95, null);
        // Sales, the revenue, the operating result and the profit are totals.
        profit.getTotalIndices().addAll(List.of(0, 2, 6, 9));
        profit.setValueLabelsVisible(true);
        RXCartesianChart chart = chart(List.of(ui("ChartKit.shop"), ui("ChartKit.service"), ui("common.revenue"),
                ui("ChartKit.materials"), ui("ChartKit.staff"), ui("ChartKit.rent"), ui("ChartKit.result"),
                ui("ChartKit.interest"), ui("ChartKit.taxes"), ui("ChartKit.profit")), profit);
        chart.setLegendVisible(false);
        return sized(chart, 0.0, 300.0);
    }

    private static Node liveData(SampleLifecycle life) {
        Random random = new Random(9);
        RXLineSeries load = new RXLineSeries(ui("ChartKit.load"));
        load.setAreaVisible(true);
        RXCartesianChart chart = chart(List.of(), load);
        chart.setLegendVisible(false);
        chart.getValueAxis().setAutoRanging(false);
        chart.getValueAxis().setUpperBound(100.0);
        chart.setValueTextFactory(ChartKit::percent);
        // A second of time per point; the names are the times.
        DateTimeFormatter format = DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM);
        LocalTime now = LocalTime.now();
        for (int i = 29; i >= 0; i--) {
            chart.getCategories().add(format.format(now.minusSeconds(i)));
            load.getValues().add(30 + random.nextInt(50));
        }
        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> {
            chart.getCategories().remove(0);
            chart.getCategories().add(format.format(LocalTime.now()));
            load.getValues().remove(0);
            load.getValues().add(30 + random.nextInt(50));
        }));
        clock.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(clock);
        return sized(chart, 0.0, 240.0);
    }
}
