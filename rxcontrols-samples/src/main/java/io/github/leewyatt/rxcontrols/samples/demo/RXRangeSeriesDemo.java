package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import io.github.leewyatt.rxcontrols.chart.RXRangeSeries;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Compact demo for {@link RXRangeSeries} as a band: how long a service took to answer, from the
 * fastest to the slowest tenth of the requests, with the median as a line.
 */
public class RXRangeSeriesDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXRangeSeries band = new RXRangeSeries("P10\u2013P90",
                List.of(42, 40, 39, 41, 48, 62, 78, 84, 73, 66, 58, 47),
                List.of(118, 109, 104, 121, 156, 214, 287, 316, 262, 221, 178, 137));
        band.setShape(RXRangeSeries.Shape.AREA);
        RXLineSeries median = new RXLineSeries("Median", 71, 66, 64, 69, 84, 112, 146, 158, 134, 117, 98, 79);

        RXCartesianChart chart = new RXCartesianChart(band, median);
        chart.getCategories().setAll(IntStream.range(0, 12).mapToObj("%02d:00"::formatted).toList());
        chart.setValueTextFactory(value -> value.intValue() + " ms");
        // The line has the color of the band it belongs to.
        chart.setStyle("-rx-chart-color-2: -rx-chart-color-1;");

        StackPane root = new StackPane(chart);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 720.0, 400.0));
        stage.setTitle("RXRangeSeries");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
