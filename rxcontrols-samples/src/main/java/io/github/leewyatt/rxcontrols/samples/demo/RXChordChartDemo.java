package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXChordChart}: the passengers between four cities, in both directions.
 */
public class RXChordChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXChordChart chart = new RXChordChart(
                new RXChartLink("Paris", "London", 118),
                new RXChartLink("London", "Paris", 104),
                new RXChartLink("Paris", "Madrid", 62),
                new RXChartLink("Madrid", "Paris", 71),
                new RXChartLink("London", "Berlin", 55),
                new RXChartLink("Berlin", "London", 48),
                new RXChartLink("Berlin", "Madrid", 27),
                new RXChartLink("Madrid", "London", 39));

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 480.0, 480.0));
        stage.setTitle("RXChordChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
