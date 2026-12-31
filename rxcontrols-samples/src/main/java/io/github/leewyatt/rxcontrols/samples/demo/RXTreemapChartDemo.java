package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXTreemapChart}: the share of each region in the sales.
 */
public class RXTreemapChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXTreemapChart chart = new RXTreemapChart(
                new RXChartItem("East", 40),
                new RXChartItem("South", 24),
                new RXChartItem("North", 16),
                new RXChartItem("West", 10),
                new RXChartItem("Center", 6),
                new RXChartItem("Other", 4));
        chart.setValueTextFactory(value -> value.intValue() + "%");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 520.0, 360.0));
        stage.setTitle("RXTreemapChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
