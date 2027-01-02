package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXChartElement;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.List;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.link;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXChordChart page: passengers between cities, messages between teams without a direction, a
 * single city in color, and what a click tells.
 */
public final class RXChordChartSamples {

    private RXChordChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXChordChart.description"),
                List.of(
                        SampleCard.medium(example("RXChordChart.passengers.title"),
                                example("RXChordChart.passengers.hint"),
                                passengers()),
                        SampleCard.medium(example("RXChordChart.messages.title"),
                                example("RXChordChart.messages.hint"),
                                messages()),
                        SampleCard.medium(example("RXChordChart.oneColor.title"),
                                example("RXChordChart.oneColor.hint"),
                                oneColor()),
                        SampleCard.medium(example("RXChordChart.click.title"),
                                example("RXChordChart.click.hint"),
                                click())),
                null));
    }

    private static RXChordChart cities() {
        return new RXChordChart(
                link("ChartKit.paris", "ChartKit.london", 118), link("ChartKit.london", "ChartKit.paris", 104),
                link("ChartKit.paris", "ChartKit.madrid", 62), link("ChartKit.madrid", "ChartKit.paris", 71),
                link("ChartKit.london", "ChartKit.berlin", 55), link("ChartKit.berlin", "ChartKit.london", 48),
                link("ChartKit.berlin", "ChartKit.vienna", 41), link("ChartKit.vienna", "ChartKit.berlin", 36),
                link("ChartKit.rome", "ChartKit.paris", 33), link("ChartKit.madrid", "ChartKit.rome", 24),
                link("ChartKit.vienna", "ChartKit.rome", 19));
    }

    private static Node passengers() {
        RXChordChart chart = cities();
        return newValues(sized(chart, 380.0, 360.0), () ->
                chart.getData().forEach(link -> link.setValue(ChartKit.changed(link.getValue()))));
    }

    private static Node messages() {
        RXChordChart chart = new RXChordChart(
                link("common.design", "common.engineering", 86), link("common.engineering", "common.support", 64),
                link("common.support", "common.sales", 58), link("common.sales", "common.marketing", 72),
                link("common.marketing", "common.design", 45), link("common.design", "common.sales", 18),
                link("common.engineering", "common.marketing", 12));
        chart.setDirected(false);
        return sized(chart, 380.0, 400.0);
    }

    private static Node oneColor() {
        RXChordChart chart = cities();
        Color gray = Color.web("#8a94a6");
        chart.getNodes().add(new RXChartNode(ui("ChartKit.paris"), Color.web("#f0803c")));
        Stream.of("london", "berlin", "madrid", "rome", "vienna")
                .forEach(city -> chart.getNodes().add(new RXChartNode(ui("ChartKit." + city), gray)));
        chart.setLegendVisible(false);
        return sized(chart, 380.0, 360.0);
    }

    private static Node click() {
        RXChordChart chart = cities();
        chart.setNodeWidth(22.0);
        chart.setNodeRadius(6.0);
        chart.setLegendVisible(false);
        Label clicked = new Label();
        chart.setOnAction(event -> clicked.setText(textOf(event.getElement())));
        clicked.setText(textOf(chart.getData().get(0)));
        VBox box = new VBox(12.0, sized(chart, 380.0, 330.0), clicked);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static String textOf(RXChartElement element) {
        return element instanceof RXChartLink link
                ? "%s \u2192 %s: %.0f".formatted(link.getSource(), link.getTarget(), link.getValue())
                : element.getName();
    }
}
