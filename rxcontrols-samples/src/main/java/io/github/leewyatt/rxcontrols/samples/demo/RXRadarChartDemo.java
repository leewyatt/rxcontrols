package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXRadarChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXRadarChart}: two designs compared in six respects.
 */
public class RXRadarChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXRadarChart chart = new RXRadarChart(
                new RXChartSeries("Design A", 92, 68, 82, 64, 90, 70),
                new RXChartSeries("Design B", 55, 88, 55, 82, 48, 88));
        chart.getCategories().setAll("Speed", "Usability", "Stability", "Growth", "Compatibility", "Upkeep");
        chart.setMaxValue(100.0);

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 460.0, 420.0));
        stage.setTitle("RXRadarChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
