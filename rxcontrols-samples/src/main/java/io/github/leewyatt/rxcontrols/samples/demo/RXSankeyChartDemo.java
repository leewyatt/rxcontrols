package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXSankeyChart}: the way of energy from its sources to its uses. The layers
 * and the order of the nodes follow from the links.
 */
public class RXSankeyChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXSankeyChart chart = new RXSankeyChart(
                new RXChartLink("Solar", "Electricity", 38),
                new RXChartLink("Wind", "Electricity", 52),
                new RXChartLink("Gas", "Electricity", 34),
                new RXChartLink("Gas", "Heat", 46),
                new RXChartLink("Oil", "Heat", 12),
                new RXChartLink("Oil", "Transport", 58),
                new RXChartLink("Electricity", "Industry", 44),
                new RXChartLink("Electricity", "Homes", 36),
                new RXChartLink("Electricity", "Transport", 14),
                new RXChartLink("Electricity", "Losses", 30),
                new RXChartLink("Heat", "Homes", 40),
                new RXChartLink("Heat", "Industry", 18));
        chart.setValueTextFactory(value -> value.intValue() + " TWh");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 820.0, 480.0));
        stage.setTitle("RXSankeyChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
