package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXRoseChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXRoseChart}: from where the wind blew in a month. The start angle puts
 * the middle of the first petal at the top, as north on a compass.
 */
public class RXRoseChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXRoseChart chart = new RXRoseChart(
                new RXChartItem("N", 62),
                new RXChartItem("NE", 48),
                new RXChartItem("E", 55),
                new RXChartItem("SE", 71),
                new RXChartItem("S", 96),
                new RXChartItem("SW", 158),
                new RXChartItem("W", 141),
                new RXChartItem("NW", 89));
        chart.setStartAngle(112.5);
        chart.setValueTextFactory(value -> value.intValue() + " h");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 420.0, 420.0));
        stage.setTitle("RXRoseChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
