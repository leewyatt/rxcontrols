package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import javafx.scene.Node;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.weekdays;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXHeatmapChart page: the rush hours of a shop, and a year of days.
 */
public final class RXHeatmapChartSamples {

    private RXHeatmapChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXHeatmapChart.description"),
                List.of(
                        SampleCard.canvas(example("RXHeatmapChart.openingHours.title"),
                                example("RXHeatmapChart.openingHours.hint"),
                                openingHours()),
                        SampleCard.canvas(example("RXHeatmapChart.year.title"),
                                example("RXHeatmapChart.year.hint"),
                                year())),
                null));
    }

    private static Node openingHours() {
        Random random = new Random(7);
        RXHeatmapChart chart = new RXHeatmapChart();
        for (String day : weekdays()) {
            RXChartSeries row = new RXChartSeries(day);
            for (int hour = 8; hour < 20; hour++) {
                // Busiest around one and six o'clock.
                double rush = Math.exp(-Math.pow(hour - 13, 2) / 6.0) + Math.exp(-Math.pow(hour - 18, 2) / 4.0);
                row.getValues().add(Math.round(rush * 70.0 + random.nextDouble() * 25.0));
            }
            chart.getData().add(row);
        }
        DateTimeFormatter format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT);
        IntStream.range(8, 20).forEach(hour -> chart.getCategories().add(format.format(LocalTime.of(hour, 0))));
        chart.setValueLabelsVisible(true);
        return sized(chart, 0.0, 320.0);
    }

    private static Node year() {
        Random random = new Random(4);
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY).minusWeeks(52);
        RXHeatmapChart chart = new RXHeatmapChart();
        List<String> days = weekdays();
        for (int day = 0; day < days.size(); day++) {
            RXChartSeries row = new RXChartSeries(days.get(day));
            for (int week = 0; week < 53; week++) {
                boolean future = monday.plusWeeks(week).plusDays(day).isAfter(LocalDate.now());
                // A day to come has no cell.
                row.getValues().add(future ? null : Math.max(0, random.nextInt(14) - (day > 4 ? 9 : 3)));
            }
            chart.getData().add(row);
        }
        DateTimeFormatter format = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT);
        IntStream.range(0, 53).forEach(week -> chart.getCategories().add(format.format(monday.plusWeeks(week))));
        chart.setCellGap(3.0);
        chart.setCellRadius(3.0);
        return sized(chart, 0.0, 200.0);
    }
}
