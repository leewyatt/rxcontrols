package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.chart.RXChart;
import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * Category names and helpers shared by the chart pages, among them the entrance on every visit.
 */
final class ChartKit {

    private static final double GAP = 12.0;
    private static final Random RANDOM = new Random(3);

    private ChartKit() {
    }

    /** Returns the short names of the first months in the language of the page. */
    static List<String> months(int count) {
        return Stream.of(Month.values()).limit(count)
                .map(month -> month.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())).toList();
    }

    /** Returns the short names of the days of a week in the language of the page. */
    static List<String> weekdays() {
        return Stream.of(DayOfWeek.values())
                .map(day -> day.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())).toList();
    }

    static RXChartItem item(String key, double value) {
        return new RXChartItem(ui(key), value);
    }

    static RXChartLink link(String sourceKey, String targetKey, double value) {
        return new RXChartLink(ui(sourceKey), ui(targetKey), value);
    }

    /** Formats a number that already is a percentage. */
    static String percent(Number value) {
        return RXFormat.percent(value.doubleValue() / 100.0);
    }

    /** Plays the entrances of the charts on the cards each time the page is shown. */
    static SampleContent withEntrances(SampleLifecycle life, SampleContent content) {
        life.whenShown(() -> content.cards().forEach(ChartKit::playEntrances));
        return content;
    }

    private static void playEntrances(Node node) {
        if (node instanceof RXChart<?> chart) {
            chart.playEntrance();
        } else if (node instanceof RXSparkline sparkline) {
            sparkline.playEntrance();
        } else if (node instanceof RXGauge gauge) {
            gauge.playEntrance();
        } else if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(ChartKit::playEntrances);
        }
    }

    static <R extends Region> R sized(R chart, double width, double height) {
        chart.setPrefSize(width, height);
        return chart;
    }

    /** Puts a button below a chart that gives its data other values. */
    static Node newValues(Region chart, Runnable change) {
        RXButton button = new RXButton(ui("ChartKit.newValues"));
        button.setOnAction(event -> change.run());
        VBox box = new VBox(GAP, chart, button);
        box.setAlignment(Pos.CENTER);
        VBox.setVgrow(chart, Priority.ALWAYS);
        return box;
    }

    /** Returns a whole number that is up to 40 percent higher or lower. */
    static double changed(double value) {
        return Math.max(1.0, Math.rint(value * (0.6 + RANDOM.nextDouble() * 0.8)));
    }
}
