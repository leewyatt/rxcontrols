package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart.NodeAlignment;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.link;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXSankeyChart page: energy from its sources to its uses, revenue and what becomes of it, and
 * applications of which some end at every step.
 */
public final class RXSankeyChartSamples {

    private RXSankeyChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXSankeyChart.description"),
                List.of(
                        SampleCard.canvas(example("RXSankeyChart.energy.title"),
                                example("RXSankeyChart.energy.hint"),
                                energy()),
                        SampleCard.medium(example("RXSankeyChart.revenue.title"),
                                example("RXSankeyChart.revenue.hint"),
                                revenue()),
                        SampleCard.medium(example("RXSankeyChart.applications.title"),
                                example("RXSankeyChart.applications.hint"),
                                applications())),
                null));
    }

    private static Node energy() {
        RXSankeyChart chart = new RXSankeyChart(
                link("ChartKit.solar", "ChartKit.electricity", 38), link("ChartKit.wind", "ChartKit.electricity", 52),
                link("ChartKit.gas", "ChartKit.electricity", 34), link("ChartKit.gas", "ChartKit.heat", 46),
                link("ChartKit.oil", "ChartKit.heat", 12), link("ChartKit.oil", "ChartKit.transport", 58),
                link("ChartKit.electricity", "ChartKit.industry", 44),
                link("ChartKit.electricity", "ChartKit.homes", 36),
                link("ChartKit.electricity", "ChartKit.transport", 14),
                link("ChartKit.electricity", "ChartKit.losses", 30),
                link("ChartKit.heat", "ChartKit.homes", 40), link("ChartKit.heat", "ChartKit.industry", 18));
        chart.getNodes().add(new RXChartNode(ui("ChartKit.losses"), Color.web("#8a94a6")));
        chart.setValueTextFactory(value -> Math.round(value.doubleValue()) + " TWh");
        return newValues(sized(chart, 0.0, 380.0), () -> changeSources(chart));
    }

    /** Changes what comes from the sources; behind them the amounts are shared out as before. */
    private static void changeSources(RXSankeyChart chart) {
        Map<String, Double> before = new HashMap<>();
        Map<String, Double> after = new HashMap<>();
        for (RXChartLink link : chart.getData()) {
            double value = link.getValue();
            Double received = before.get(link.getSource());
            link.setValue(received == null ? ChartKit.changed(value)
                    : value * after.get(link.getSource()) / received);
            before.merge(link.getTarget(), value, Double::sum);
            after.merge(link.getTarget(), link.getValue(), Double::sum);
        }
    }

    private static Node revenue() {
        RXSankeyChart chart = new RXSankeyChart(
                link("ChartKit.plans", "common.revenue", 520), link("ChartKit.shop", "common.revenue", 310),
                link("ChartKit.service", "common.revenue", 170), link("common.revenue", "ChartKit.staff", 330),
                link("common.revenue", "ChartKit.materials", 270), link("common.revenue", "ChartKit.profit", 160),
                link("common.revenue", "ChartKit.rent", 90), link("common.revenue", "ChartKit.other", 80),
                link("common.revenue", "ChartKit.taxes", 70));
        chart.setValueTextFactory(value -> "$%,dk".formatted(value.intValue()));
        return sized(chart, 440.0, 340.0);
    }

    private static Node applications() {
        RXSankeyChart chart = new RXSankeyChart(
                link("ChartKit.applications", "ChartKit.interviews", 168),
                link("ChartKit.applications", "ChartKit.rejected", 252),
                link("ChartKit.interviews", "ChartKit.offers", 74),
                link("ChartKit.interviews", "ChartKit.withdrawn", 94),
                link("ChartKit.offers", "ChartKit.hires", 51), link("ChartKit.offers", "ChartKit.declined", 23));
        chart.setNodeAlignment(NodeAlignment.START);
        RXSegmentedControl<NodeAlignment> alignment = new RXSegmentedControl<>();
        alignment.getItems().addAll(Stream.of(NodeAlignment.values())
                .map(value -> RXSegmentedItem.of(value, value.name())).toList());
        alignment.valueProperty().bindBidirectional(chart.nodeAlignmentProperty());
        VBox box = new VBox(12.0, sized(chart, 440.0, 290.0), alignment);
        box.setAlignment(Pos.CENTER);
        return box;
    }
}
