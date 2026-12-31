package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.List;
import java.util.Random;

/**
 * Compact demo for {@link RXHeatmapChart}: how busy a shop is at each hour of the week.
 */
public class RXHeatmapChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        Random random = new Random(7);
        RXHeatmapChart chart = new RXHeatmapChart();
        for (String day : List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) {
            RXChartSeries row = new RXChartSeries(day);
            for (int hour = 8; hour < 22; hour++) {
                // Busiest around one and six o'clock.
                double rush = Math.exp(-Math.pow(hour - 13, 2) / 6.0) + Math.exp(-Math.pow(hour - 18, 2) / 4.0);
                row.getValues().add(Math.round(rush * 70.0 + random.nextDouble() * 25.0));
            }
            chart.getData().add(row);
        }
        for (int hour = 8; hour < 22; hour++) {
            chart.getCategories().add(hour + ":00");
        }

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 620.0, 340.0));
        stage.setTitle("RXHeatmapChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
