package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.ToggleButton;
import javafx.util.Duration;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Showcase for {@link RXStreamChart}: the plays of a few music genres over 24 months. The panel
 * covers the names, data that moves on every second, and what all charts share.
 */
public class RXStreamChartShowcase extends ChartShowcase<RXChartSeries, RXStreamChart> {

    private static final int MONTHS = 24;

    private final Timeline stream = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> moveOn()));
    private int last = MONTHS;

    /**
     * Creates the showcase.
     */
    public RXStreamChartShowcase() {
        super(new RXStreamChart(), "How the parts of a whole come and go over time");
        IntStream.rangeClosed(1, MONTHS).forEach(i -> chart.getCategories().add("#" + i));
        List.of("Pop", "Rock", "Electronic", "Hip-hop", "Jazz", "Classical")
                .forEach(genre -> chart.getData().add(newElement(genre)));
        stream.setCycleCount(Animation.INDEFINITE);
    }

    @Override
    List<Section> chartSections() {
        ToggleButton move = new ToggleButton("A new value every second");
        move.selectedProperty().addListener((obs, was, selected) -> {
            if (selected) {
                stream.play();
            } else {
                stream.stop();
            }
        });
        // The data stands still while the page is not shown.
        chart.sceneProperty().addListener((obs, old, scene) -> move.setSelected(move.isSelected() && scene != null));
        return List.of(section("Stream", createGrid(
                row(checkBox("Names in the bands", chart.labelsVisibleProperty())),
                row(checkBox("Category names", chart.categoryLabelsVisibleProperty())),
                row(move))));
    }

    @Override
    RXChartSeries newElement(String name) {
        RXChartSeries series = new RXChartSeries(name);
        change(series);
        return series;
    }

    @Override
    void change(RXChartSeries element) {
        double value = 20 + random.nextInt(60);
        element.getValues().clear();
        for (int i = 0; i < chart.getCategories().size(); i++) {
            element.getValues().add(value);
            value = after(value);
        }
    }

    // A little more or less than the value before, as in real life.
    private double after(double value) {
        return Math.rint(Math.max(4.0, Math.min(100.0, value + 8.0 * random.nextGaussian())));
    }

    private void moveOn() {
        chart.getCategories().remove(0);
        chart.getCategories().add("#" + ++last);
        for (RXChartSeries series : chart.getData()) {
            double next = after(series.getValues().get(series.getValues().size() - 1).doubleValue());
            series.getValues().remove(0);
            series.getValues().add(next);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
