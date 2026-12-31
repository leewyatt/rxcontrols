package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Random;

/**
 * Minimal {@link RXNumberFlow} demo: the revenue of the day goes up with every sale, and
 * the label after it moves along as the number gets wider.
 */
public class RXNumberFlowDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        RXNumberFlow revenue = new RXNumberFlow(9_640);
        revenue.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
        revenue.setStyle("-fx-font-size: 40px; -fx-font-weight: bold;");

        Random random = new Random();
        Timeline sales = new Timeline(new KeyFrame(Duration.seconds(1.5), event ->
                revenue.setValue(revenue.getValue().doubleValue() + random.nextInt(12_000) / 100.0)));
        sales.setCycleCount(Animation.INDEFINITE);
        sales.play();

        HBox line = new HBox(8.0, revenue, new Label("today"));
        line.setAlignment(Pos.BASELINE_CENTER);
        VBox root = new VBox(line);
        root.setAlignment(Pos.CENTER);
        primaryStage.setScene(new Scene(root, 460.0, 220.0));
        primaryStage.setTitle("RXNumberFlow Demo");
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
