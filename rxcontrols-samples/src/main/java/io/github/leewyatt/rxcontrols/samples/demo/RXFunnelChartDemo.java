package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXFunnelChart}: how many visitors of a shop get as far as an order.
 */
public class RXFunnelChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXFunnelChart chart = new RXFunnelChart(
                new RXChartItem("Visits", 12000),
                new RXChartItem("Product pages", 8640),
                new RXChartItem("Carts", 4210),
                new RXChartItem("Checkouts", 2380),
                new RXChartItem("Orders", 1905));

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 560.0, 380.0));
        stage.setTitle("RXFunnelChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
