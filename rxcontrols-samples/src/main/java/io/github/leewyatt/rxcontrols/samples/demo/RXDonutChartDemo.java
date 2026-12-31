package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXDonutChart}: where the visitors of a site come from. Click an entry of
 * the legend to leave it out.
 */
public class RXDonutChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXDonutChart chart = new RXDonutChart(
                new RXChartItem("Direct", 5200),
                new RXChartItem("Search", 3300),
                new RXChartItem("Social", 2400),
                new RXChartItem("Other", 1600));
        chart.setTotalText("Visits");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 420.0, 380.0));
        stage.setTitle("RXDonutChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
