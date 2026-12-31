package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Minimal {@link RXNumberSpinner} demo: a parcel form with a whole and a decimal number,
 * and the price for both. Click a button, hold it, or click the number and type.
 */
public class RXNumberSpinnerDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        RXNumberSpinner parcels = new RXNumberSpinner(1, 50, 2);
        parcels.setNumberFormat(NumberFormat.getIntegerInstance());

        RXNumberSpinner weight = new RXNumberSpinner(0.25, 20, 1.5);
        weight.setStep(0.25);
        weight.setNumberFormat(new DecimalFormat("0.00 kg"));

        RXNumberFlow price = new RXNumberFlow();
        price.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
        price.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");
        price.valueProperty().bind(Bindings.createObjectBinding(
                () -> parcels.getValue().intValue() * (4.2 + 1.3 * weight.getValue().doubleValue()),
                parcels.valueProperty(), weight.valueProperty()));

        RXFormPane form = new RXFormPane(
                new RXFormItem("Parcels", parcels),
                new RXFormItem("Weight each", weight),
                new RXFormItem("Price", price));
        VBox root = new VBox(form);
        root.setPadding(new Insets(24.0));
        primaryStage.setScene(new Scene(root, 420.0, 220.0));
        primaryStage.setTitle("RXNumberSpinner Demo");
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
