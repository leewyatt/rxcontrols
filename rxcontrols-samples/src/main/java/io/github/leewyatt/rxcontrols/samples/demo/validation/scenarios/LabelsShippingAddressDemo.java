package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A message label under each field: a shipping address that writes what is
 * wrong below the field it belongs to, as most web forms do. The postal code
 * has to fit the chosen country, so its check also depends on the country,
 * and a PO box gets a warning that does not hold the form up.
 */
public class LabelsShippingAddressDemo extends Application {

    private static final Pattern PO_BOX = Pattern.compile("\\bP\\.?\\s*O\\.?\\s*Box\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern FIVE_DIGITS = Pattern.compile("\\d{5}");
    private static final Pattern CANADIAN = Pattern.compile("[A-Za-z]\\d[A-Za-z] ?\\d[A-Za-z]\\d");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField name = new TextField();
        TextField street = new TextField();
        TextField city = new TextField();
        ComboBox<String> country = new ComboBox<>();
        country.getItems().addAll("Canada", "France", "Germany", "United States");
        country.setPromptText("Choose a country");
        country.setMaxWidth(Double.MAX_VALUE);
        TextField postalCode = new TextField();

        Label nameMessage = new Label();
        Label streetMessage = new Label();
        Label cityMessage = new Label();
        Label countryMessage = new Label();
        Label postalCodeMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter the name of the person who receives the parcel");
        RXValueCheck<String> streetCheck = validator.check(street.textProperty())
                .rule(text -> !text.isBlank(), "Enter a street address")
                .rule(text -> PO_BOX.matcher(text).find()
                        ? RXValidationMessage.warning("Couriers do not deliver to a PO box; this parcel goes by post")
                        : null);
        RXValueCheck<String> cityCheck = validator.check(city.textProperty())
                .rule(text -> !text.isBlank(), "Enter a city");
        RXValueCheck<String> countryCheck = validator.check(country.valueProperty())
                .rule(Objects::nonNull, "Choose a country");
        RXValueCheck<String> postalCodeCheck = validator.check(postalCode.textProperty())
                .dependsOn(country.valueProperty())
                .rule(text -> !text.isBlank(), "Enter a postal code")
                .rule(text -> postalCodeProblem(country.getValue(), text.strip()));

        feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameMessage)
                .show(streetCheck, street, streetMessage)
                .show(cityCheck, city, cityMessage)
                .show(countryCheck, country, countryMessage)
                .show(postalCodeCheck, postalCode, postalCodeMessage);

        Label result = new Label();
        Button proceed = new Button("Continue to payment");
        proceed.setDefaultButton(true);
        proceed.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Address saved (nothing was sent)");
            } else {
                result.setText("");
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Continue to payment with empty fields, or try \"PO Box 12\" as the street "
                + "and a postal code of the wrong shape for the country.");
        hint.setWrapText(true);

        VBox page = new VBox(10.0, hint,
                new VBox(4.0, new Label("Full name"), name, nameMessage),
                new VBox(4.0, new Label("Street address"), street, streetMessage),
                new VBox(4.0, new Label("City"), city, cityMessage),
                new VBox(4.0, new Label("Country"), country, countryMessage),
                new VBox(4.0, new Label("Postal code"), postalCode, postalCodeMessage),
                proceed, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 640.0));
        stage.setTitle("Validation - Labels under the fields");
        stage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    private static RXValidationMessage postalCodeProblem(String country, String code) {
        if (country == null) {
            return null;
        }
        if (country.equals("Canada")) {
            return CANADIAN.matcher(code).matches() ? null : RXValidationMessage.error("Enter a code such as K1A 0B1");
        }
        if (country.equals("United States")) {
            return FIVE_DIGITS.matcher(code).matches() ? null : RXValidationMessage.error("Enter a 5-digit ZIP code");
        }
        return FIVE_DIGITS.matcher(code).matches() ? null : RXValidationMessage.error("Enter a 5-digit postal code");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
