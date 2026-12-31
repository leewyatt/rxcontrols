package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.item;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXDonutChart page: visitors by source with their total, a pie, a ring with a control in its hole,
 * and one that tells more about the slice that was clicked.
 */
public final class RXDonutChartSamples {

    private RXDonutChartSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXDonutChart.description"),
                List.of(
                        SampleCard.medium(example("RXDonutChart.trafficSources.title"),
                                example("RXDonutChart.trafficSources.hint"),
                                trafficSources()),
                        SampleCard.medium(example("RXDonutChart.pie.title"),
                                example("RXDonutChart.pie.hint"),
                                pie()),
                        SampleCard.medium(example("RXDonutChart.centerContent.title"),
                                example("RXDonutChart.centerContent.hint"),
                                centerContent()),
                        SampleCard.medium(example("RXDonutChart.details.title"),
                                example("RXDonutChart.details.hint"),
                                details())),
                null));
    }

    private static Node trafficSources() {
        RXDonutChart chart = new RXDonutChart(item("ChartKit.direct", 5200), item("common.search", 3300),
                item("ChartKit.social", 2400), item("ChartKit.other", 1600));
        chart.setTotalText(ui("ChartKit.visits"));
        return newValues(sized(chart, 340.0, 300.0), () ->
                chart.getData().forEach(slice -> slice.setValue(ChartKit.changed(slice.getValue()))));
    }

    private static Node pie() {
        RXDonutChart chart = new RXDonutChart(item("common.photos", 48), item("common.videos", 31),
                item("common.music", 12), item("ChartKit.documents", 9));
        chart.setHoleRatio(0.0);
        chart.setSliceGap(3.0);
        chart.setValueTextFactory(value -> value.intValue() + " GB");
        return sized(chart, 340.0, 340.0);
    }

    private static Node centerContent() {
        RXDonutChart chart = new RXDonutChart(item("ChartKit.compute", 62), item("ChartKit.memory", 25),
                item("common.storage", 13));
        chart.setHoleRatio(0.8);
        RXButton details = new RXButton(ui("common.details"));
        chart.setCenterContent(details);
        return sized(chart, 340.0, 320.0);
    }

    private static Node details() {
        RXDonutChart chart = new RXDonutChart(item("ChartKit.staff", 4200), item("ChartKit.materials", 2700),
                item("ChartKit.rent", 1800), item("ChartKit.taxes", 1300));
        chart.setHoleRatio(0.7);
        chart.setSliceGap(8.0);
        chart.setSliceRadius(10.0);
        chart.setValueTextFactory(value -> "$%,d".formatted(value.intValue()));
        Label name = new Label();
        Label cost = new Label();
        cost.setStyle("-fx-font-size: 2em;");
        VBox center = new VBox(2.0, cost, name);
        center.setAlignment(Pos.CENTER);
        chart.setCenterContent(center);
        Consumer<RXChartItem> show = slice -> {
            name.setText(slice.getName());
            cost.setText(chart.getValueTextFactory().apply(slice.getValue()));
        };
        chart.setOnAction(event -> show.accept((RXChartItem) event.getElement()));
        show.accept(chart.getData().get(0));
        return sized(chart, 340.0, 320.0);
    }
}
