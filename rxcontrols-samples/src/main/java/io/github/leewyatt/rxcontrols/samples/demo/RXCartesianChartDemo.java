package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXBarSeries;
import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXCartesianChart}: visits as bars and the conversion rate as a line with
 * an axis of its own.
 */
public class RXCartesianChartDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXBarSeries visits = new RXBarSeries("Visits", 43, 59, 48, 76, 68, 89, 82, 64, 79, 93);
        RXLineSeries rate = new RXLineSeries("Conversion", 11, 23, 19, 27, 21, 32, 27, 35, 29, 38);
        rate.setSecondaryAxis(true);
        rate.setSymbolsVisible(true);
        rate.setValueTextFactory(value -> RXFormat.percent(value.doubleValue() / 100.0));

        RXCartesianChart chart = new RXCartesianChart(visits, rate);
        chart.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct");
        chart.getValueAxis().setLabel("Visits (thousands)");
        chart.getSecondaryAxis().setLabel("Conversion (%)");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 640.0, 400.0));
        stage.setTitle("RXCartesianChart");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
