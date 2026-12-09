package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.regex.Pattern;

/**
 * A sign-up form checked with {@code RXValidator}: required fields, a format,
 * a rule across two fields (the confirmation), a field that applies only to
 * minors ({@code when}), a warning that does not hold the form up, and a
 * check box that must be ticked. Errors appear once the user stops typing in
 * a field or leaves it; the submit button reveals them all and moves the focus to the first field
 * that holds the form up. One hint card follows the focus, and every field
 * with a problem carries an icon whose tooltip says what is wrong.
 */
public class SignUpDemo extends Application {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final int ADULT_AGE = 18;

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        RXTextField username = new RXTextField();
        RXTextField email = new RXTextField();
        RXPasswordField password = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();
        TextField age = new TextField();
        TextField guardian = new TextField();
        CheckBox terms = new CheckBox("I accept the terms of use");

        validator = new RXValidator();
        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .rule(text -> !text.isBlank(), "Enter a user name")
                .rule(text -> text.length() >= 3 && text.length() <= 16, "Use 3 to 16 characters")
                .rule(text -> NAME.matcher(text).matches(), "Use letters, digits and underscores only");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .rule(text -> !text.isBlank(), "Enter an email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");
        // After "required", every missing requirement is listed at once; the
        // symbol is only recommended.
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .rule(text -> !text.isEmpty(), "Enter a password")
                .rule(text -> text.isEmpty() || text.length() >= 8, "Use at least 8 characters")
                .rule(text -> text.isEmpty() || text.chars().anyMatch(Character::isDigit), "Add a digit")
                .rule(text -> text.isEmpty() || text.chars().anyMatch(c -> !Character.isLetterOrDigit(c))
                        ? null : RXValidationMessage.warning("A symbol makes the password stronger"));
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .rule(() -> confirm.getText().equals(password.getText())
                        ? null : RXValidationMessage.error("The passwords do not match"));
        RXValueCheck<String> ageCheck = validator.check(age.textProperty())
                .rule(text -> !text.isBlank(), "Enter your age")
                .rule(text -> parseAge(text) != null, "Enter a whole number from 1 to 120");
        BooleanBinding minor = Bindings.createBooleanBinding(() -> {
            Integer years = parseAge(age.getText());
            return years != null && years < ADULT_AGE;
        }, age.textProperty());
        RXValueCheck<String> guardianCheck = validator.check(guardian.textProperty())
                .when(minor)
                .rule(text -> !text.isBlank(), "Under 18, a parent or guardian signs up with you");
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .rule(Boolean::booleanValue, "Accept the terms to continue");

        feedback = new RXValidationFeedback()
                .show(usernameCheck, username)
                .show(emailCheck, email)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm)
                .show(ageCheck, age)
                .show(guardianCheck, guardian)
                .show(termsCheck, terms);

        VBox guardianRow = ValidationDemoSupport.row("Parent or guardian", guardian);
        guardianRow.visibleProperty().bind(minor);
        guardianRow.managedProperty().bind(minor);

        Label result = new Label();
        result.getStyleClass().add("result");
        Button create = new Button("Create account");
        create.setDefaultButton(true);
        create.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Welcome, " + username.getText() + "! (Nothing was sent.)");
            } else {
                result.setText("");
                feedback.focusFirstBlocking(validator);
            }
        });

        VBox fields = new VBox(14.0,
                ValidationDemoSupport.row("User name", username),
                ValidationDemoSupport.row("Email", email),
                ValidationDemoSupport.row("Password", password),
                ValidationDemoSupport.row("Confirm password", confirm),
                ValidationDemoSupport.row("Age", age),
                guardianRow,
                terms);
        // Room for the icons on the fields' top right corners: the scroll pane
        // cuts off what reaches past its viewport.
        fields.setPadding(new Insets(8.0, 12.0, 8.0, 0.0));
        ScrollPane scroll = new ScrollPane(fields);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox page = new VBox(ValidationDemoSupport.header("Sign-up form",
                "Stop typing in a field or leave it to see what it needs, or press Create account to check them all. "
                        + "An age under 18 asks for a guardian; a password without a symbol only gets a warning."),
                scroll, create, result);

        primaryStage.setScene(ValidationDemoSupport.scene(page, 440.0, 640.0));
        primaryStage.setTitle("RXValidator - Sign-up Form");
        primaryStage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    private static Integer parseAge(String text) {
        try {
            int years = Integer.parseInt(text.strip());
            return years >= 1 && years <= 120 ? years : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
