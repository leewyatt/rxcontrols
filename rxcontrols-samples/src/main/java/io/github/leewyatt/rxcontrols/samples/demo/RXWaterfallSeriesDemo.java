package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXWaterfallSeries;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXWaterfallSeries}: the steps from the sales to the profit.
 */
public class RXWaterfallSeriesDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXWaterfallSeries profit = new RXWaterfallSeries("Profit", 820, -240, -190, 110, -95, null);
        // The first bar stands for all sales and the last one for what is left of them.
        profit.getTotalIndices().add(0);
        profit.getTotalIndices().add(5);
        profit.setValueLabelsVisible(true);

        RXCartesianChart chart = new RXCartesianChart(profit);
        chart.getCategories().setAll("Sales", "Material", "Staff", "Services", "Taxes", "Profit");
        chart.setLegendVisible(false);

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 620.0, 380.0));
        stage.setTitle("RXWaterfallSeries");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
