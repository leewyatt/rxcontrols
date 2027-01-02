package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.chart.RXGauge;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Slider;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.newValues;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXGauge page: the progress towards a goal, a half circle for a temperature, a full ring that
 * follows a slider, and three small gauges side by side.
 */
public final class RXGaugeSamples {

    private RXGaugeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXGauge.description"),
                List.of(
                        SampleCard.medium(example("RXGauge.goal.title"),
                                example("RXGauge.goal.hint"),
                                goal()),
                        SampleCard.medium(example("RXGauge.temperature.title"),
                                example("RXGauge.temperature.hint"),
                                temperature()),
                        SampleCard.medium(example("RXGauge.fullCircle.title"),
                                example("RXGauge.fullCircle.hint"),
                                fullCircle()),
                        SampleCard.medium(example("RXGauge.small.title"),
                                example("RXGauge.small.hint"),
                                small("ChartKit.compute", 38), small("ChartKit.memory", 64),
                                small("ChartKit.network", 91))),
                null));
    }

    private static Node goal() {
        RXGauge gauge = new RXGauge(76);
        gauge.setCaption(ui("ChartKit.goalReached"));
        gauge.setValueTextFactory(ChartKit::percent);
        return newValues(sized(gauge, 300.0, 240.0), () ->
                gauge.setValue(Math.min(100.0, ChartKit.changed(gauge.getValue()))));
    }

    private static Node temperature() {
        RXGauge gauge = new RXGauge(21.5);
        gauge.setMin(10.0);
        gauge.setMax(35.0);
        gauge.setSweepAngle(180.0);
        gauge.setSegmentCount(0);
        gauge.setCaption(ui("ChartKit.temperature"));
        gauge.setValueTextFactory(value -> "%.1f\u00b0".formatted(value.doubleValue()));
        gauge.setStyle("-rx-low-color: #3b82f6; -rx-high-color: #ef4444;");
        return sized(gauge, 300.0, 200.0);
    }

    private static Node fullCircle() {
        RXGauge gauge = new RXGauge(40);
        gauge.setSweepAngle(360.0);
        gauge.setSegmentCount(0);
        gauge.setBarThickness(10.0);
        gauge.setBoundLabelsVisible(false);
        gauge.setAnimated(false);
        gauge.setValueTextFactory(ChartKit::percent);
        Slider slider = new Slider(0.0, 100.0, 40.0);
        gauge.valueProperty().bind(slider.valueProperty());
        VBox box = new VBox(16.0, sized(gauge, 220.0, 220.0), slider);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node small(String caption, double value) {
        RXGauge gauge = new RXGauge(value);
        gauge.setSweepAngle(270.0);
        gauge.setSegmentCount(28);
        gauge.setBarThickness(9.0);
        gauge.setBoundLabelsVisible(false);
        gauge.setCaption(ui(caption));
        gauge.setValueTextFactory(ChartKit::percent);
        return sized(gauge, 130.0, 130.0);
    }
}
