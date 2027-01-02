package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXStreamChart}: the plays of a few music genres over a year.
 */
public class RXStreamChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXStreamChart chart = new RXStreamChart(
                new RXChartSeries("Pop", 28, 36, 52, 74, 92, 84, 60, 44, 30, 38, 62, 90),
                new RXChartSeries("Rock", 40, 52, 46, 34, 26, 30, 48, 66, 56, 40, 32, 28),
                new RXChartSeries("Electronic", 12, 16, 26, 44, 68, 90, 96, 72, 40, 26, 20, 16),
                new RXChartSeries("Hip-hop", 30, 26, 22, 28, 40, 44, 36, 28, 30, 44, 70, 66),
                new RXChartSeries("Jazz", 10, 14, 20, 18, 14, 12, 18, 28, 30, 24, 18, 14),
                new RXChartSeries("Classical", 26, 20, 14, 10, 8, 8, 10, 12, 14, 20, 30, 48));
        chart.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun",
                "Jul", "Aug", "Sep", "Oct", "Nov", "Dec");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 720.0, 420.0));
        stage.setTitle("RXStreamChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
