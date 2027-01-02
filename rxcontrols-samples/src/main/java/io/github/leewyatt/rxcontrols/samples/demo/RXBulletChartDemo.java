package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXBulletChart;
import io.github.leewyatt.rxcontrols.chart.RXBulletItem;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXBulletChart}: the sales of each channel against their targets.
 */
public class RXBulletChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXBulletChart chart = new RXBulletChart(
                new RXBulletItem("Direct sales", 92, 88),
                new RXBulletItem("Online shop", 82, 76),
                new RXBulletItem("Retail", 68, 83),
                new RXBulletItem("Partners", 56, 62),
                new RXBulletItem("Other", 35, 57));
        chart.setMaxValue(100.0);
        chart.setValueTextFactory(value -> value.intValue() + "%");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 520.0, 340.0));
        stage.setTitle("RXBulletChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
