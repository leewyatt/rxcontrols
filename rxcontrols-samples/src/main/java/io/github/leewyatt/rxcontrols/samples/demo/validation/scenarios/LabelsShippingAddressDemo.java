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
 * Shows validation messages in a label below each shipping address field. The street
 * address label normally shows an instruction. An error or warning takes its place
 * until the address is corrected, when the instruction returns.
 *
 * <ul>
 *   <li>The postal code format depends on the selected country. The postal code check
 *       watches the country with {@code dependsOn}, so changing the country immediately
 *       checks the code against the new format.</li>
 *   <li>A PO Box in the street address raises a warning and still allows submission.</li>
 * </ul>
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
        Label streetMessage = new Label("Include the house number and street name.");
        streetMessage.setWrapText(true);
        Label cityMessage = new Label();
        Label countryMessage = new Label();
        Label postalCodeMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter the name of the person who receives the parcel");
        // warnIf reports a PO Box as a warning. The label uses the warning color, and submission is allowed.
        RXValueCheck<String> streetCheck = validator.check(street.textProperty())
                .errorIf(String::isBlank, "Enter a street address")
                .warnIf(text -> PO_BOX.matcher(text).find(),
                        "Couriers do not deliver to a PO box; this parcel goes by post");
        RXValueCheck<String> cityCheck = validator.check(city.textProperty())
                .errorIf(String::isBlank, "Enter a city");
        // An empty selection has a null value, so Objects::isNull reports a missing country.
        RXValueCheck<String> countryCheck = validator.check(country.valueProperty())
                .errorIf(Objects::isNull, "Choose a country");
        // The check watches the postal code text. dependsOn adds the country, so selecting a
        // different country reruns the rules. postalCodeProblem returns a country-specific error
        // or null. Use rule for this variable message; errorIf takes a fixed error message.
        RXValueCheck<String> postalCodeCheck = validator.check(postalCode.textProperty())
                .dependsOn(country.valueProperty())
                .errorIf(String::isBlank, "Enter a postal code")
                .rule(text -> postalCodeProblem(country.getValue(), text.strip()));

        // show(check, field, label) writes one message per line. The theme supplies the error
        // and warning colors. show remembers the label's original text and restores the street
        // address instruction when its messages clear.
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
            // validate() reveals every check, updates the labels, and returns whether the form passes.
            if (validator.validate()) {
                result.setText("Address saved (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first field with an error.
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Submit the empty form. Try PO Box 12 for a warning, then 12 Oak Street to restore "
                + "the help text. Change the country to recheck the postal code.");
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

    // Checks the format for the selected country and returns an error for an invalid code,
    // or null for a valid one. If no country is selected, return null and let the country
    // field display "Choose a country".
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
