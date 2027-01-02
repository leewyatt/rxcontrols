package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXRadialBarChart}: how much of each resource of a server is in use.
 */
public class RXRadialBarChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXRadialBarChart chart = new RXRadialBarChart(
                new RXChartItem("Compute", 86),
                new RXChartItem("Memory", 72),
                new RXChartItem("Storage", 61),
                new RXChartItem("Network", 43));
        chart.setValueTextFactory(value -> value.intValue() + "%");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 420.0, 360.0));
        stage.setTitle("RXRadialBarChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
