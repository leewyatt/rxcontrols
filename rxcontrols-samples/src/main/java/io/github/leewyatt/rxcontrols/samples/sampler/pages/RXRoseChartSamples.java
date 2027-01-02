package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXRoseChart;
import javafx.scene.Node;
import javafx.scene.paint.Color;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXRoseChart page: the rain of a year with a dry month, the days of a week with their total,
 * the hours of a day in two colors, and a wind rose.
 */
public final class RXRoseChartSamples {

    private static final int[] RAIN = {52, 41, 60, 38, 24, 11, 0, 9, 31, 66, 78, 63};
    private static final int[] VISITS = {43, 59, 48, 76, 68, 89, 34};
    private static final int[] GUESTS = {8, 6, 5, 5, 7, 12, 24, 46, 58, 41, 38, 52, 84, 88, 57, 40, 43, 55, 82, 90, 86,
            53, 30, 15};
    private static final int BUSY = 80;
    private static final int[] WIND = {62, 48, 55, 71, 96, 158, 141, 89};

    private RXRoseChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXRoseChart.description"),
                List.of(
                        SampleCard.medium(example("RXRoseChart.months.title"),
                                example("RXRoseChart.months.hint"),
                                months()),
                        SampleCard.medium(example("RXRoseChart.total.title"),
                                example("RXRoseChart.total.hint"),
                                total()),
                        SampleCard.medium(example("RXRoseChart.hours.title"),
                                example("RXRoseChart.hours.hint"),
                                hours()),
                        SampleCard.medium(example("RXRoseChart.wind.title"),
                                example("RXRoseChart.wind.hint"),
                                wind())),
                null));
    }

    private static Node months() {
        RXRoseChart chart = rose(ChartKit.months(RAIN.length), RAIN);
        chart.setSliceGap(3.0);
        chart.setValueTextFactory(value -> value.intValue() + " mm");
        return sized(chart, 340.0, 360.0);
    }

    private static Node total() {
        RXRoseChart chart = rose(ChartKit.weekdays(), VISITS);
        chart.setHoleRatio(0.4);
        chart.setTotalText(ui("ChartKit.visits"));
        return newValues(sized(chart, 340.0, 320.0), () ->
                chart.getData().forEach(day -> day.setValue(ChartKit.changed(day.getValue()))));
    }

    private static Node hours() {
        RXRoseChart chart = new RXRoseChart();
        for (int i = 0; i < GUESTS.length; i++) {
            RXChartItem hour = new RXChartItem("%02d:00".formatted(i), GUESTS[i]);
            hour.setColor(Color.web(GUESTS[i] >= BUSY ? "#f08c3c" : "#5b8def"));
            chart.getData().add(hour);
        }
        chart.setHoleRatio(0.3);
        chart.setTotalText(ui("ChartKit.visits"));
        chart.setSliceGap(2.0);
        chart.setLegendVisible(false);
        return sized(chart, 340.0, 340.0);
    }

    private static Node wind() {
        RXRoseChart chart = new RXRoseChart();
        for (int i = 0; i < WIND.length; i++) {
            RXChartItem direction = new RXChartItem(i * 45 + "\u00b0", WIND[i]);
            direction.setColor(Color.web("#8fd3c8").interpolate(Color.web("#0b7285"), (WIND[i] - 48) / 110.0));
            chart.getData().add(direction);
        }
        chart.setStartAngle(112.5);
        chart.setSliceGap(4.0);
        chart.setSliceRadius(8.0);
        chart.setLegendVisible(false);
        chart.setValueTextFactory(value -> value.intValue() + " h");
        return sized(chart, 340.0, 340.0);
    }

    private static RXRoseChart rose(List<String> names, int[] values) {
        RXRoseChart chart = new RXRoseChart();
        for (int i = 0; i < values.length; i++) {
            chart.getData().add(new RXChartItem(names.get(i), values[i]));
        }
        return chart;
    }
}
