package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.chart.RXGauge;
import javafx.application.Application;
import javafx.beans.InvalidationListener;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Slider;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXGauge}: the progress towards a goal, which the slider changes.
 */
public class RXGaugeDemo extends Application {

    @Override
    public void start(Stage stage) {
        RXGauge gauge = new RXGauge(76);
        gauge.setCaption("Goal reached");
        gauge.setValueTextFactory(value -> value.intValue() + "%");

        Slider slider = new Slider(0.0, 100.0, 76.0);
        // While the thumb is dragged the gauge waits, then its arc moves to the new value.
        InvalidationListener update = observable -> {
            if (!slider.isValueChanging()) {
                gauge.setValue(slider.getValue());
            }
        };
        slider.valueProperty().addListener(update);
        slider.valueChangingProperty().addListener(update);

        VBox root = new VBox(16.0, gauge, slider);
        root.setPadding(new Insets(24.0));
        VBox.setVgrow(gauge, Priority.ALWAYS);
        stage.setScene(new Scene(root, 380.0, 380.0));
        stage.setTitle("RXGauge");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
