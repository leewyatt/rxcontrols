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
 * An introductory registration form using {@code RXValidator}.
 *
 * <p>The form checks required fields, input formats, matching passwords, a guardian field
 * that applies only to minors, non-blocking warnings and a required check box.</p>
 *
 * <ol>
 *   <li><b>Define the rules.</b> One {@code RXValidator} holds the checks for this form.
 *       Create a check with {@code validator.check(value)} and add rules with methods such
 *       as {@code errorIf(...)}. Changes to the value update the check's status.</li>
 *   <li><b>Display feedback.</b> {@code RXValidationFeedback} connects checks to fields
 *       and shows error and warning borders, a hint card and field icons.</li>
 *   <li><b>Submit the form.</b> The button calls {@code validator.validate()} to reveal
 *       all messages and find out whether the whole form passes.</li>
 * </ol>
 *
 * <p>The form opens without showing errors. A field reveals its errors after a one-second
 * pause in typing or when focus leaves it. Create account reveals all errors and moves
 * focus to the first field with an error. The hint card follows focus, and hovering over
 * the icon in the upper-right corner of a field shows its messages.</p>
 */
public class SignUpDemo extends Application {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final int ADULT_AGE = 18;

    // Keep the validator and feedback so stop() can dispose of them when the window closes.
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

        // ==================== Validation rules ====================

        // All checks in this form belong to one validator.
        validator = new RXValidator();

        // check(textProperty()) returns an RXValueCheck<String> and passes the current text to each rule.
        // errorIf reports the given message when its predicate returns true. String::isBlank is
        // short for text -> text.isBlank() and matches empty or whitespace-only input.
        // An empty text field supplies "".
        // Rules run in order and stop at the first error, so an empty name shows only "Enter a user name".
        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .errorIf(String::isBlank, "Enter a user name")
                .errorIf(text -> text.length() < 3 || text.length() > 16, "Use 3 to 16 characters")
                .errorIf(text -> !NAME.matcher(text).matches(), "Use letters, digits and underscores only");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter an email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");

        // reportAll() lists every unmet requirement. Each later rule starts with !text.isEmpty()
        // so an empty password shows only "Enter a password".
        // warnIf flags a password containing only letters and digits. The warning has its own color
        // and allows submission. For a stable message code or text that depends on the input,
        // return a message or null from rule(...), as in PasswordChecklistDemo.
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .errorIf(String::isEmpty, "Enter a password")
                .errorIf(text -> !text.isEmpty() && text.length() < 8, "Use at least 8 characters")
                .errorIf(text -> !text.isEmpty() && text.chars().noneMatch(Character::isDigit), "Add a digit")
                .warnIf(text -> !text.isEmpty() && text.chars().allMatch(Character::isLetterOrDigit),
                        "A symbol makes the password stronger");

        // check(a, b) accepts any number of inputs and reruns when any of them changes.
        // It returns an RXCheck whose condition reads the values itself and takes no arguments.
        // Here, changing either password causes both entries to be compared again.
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .errorIf(() -> !confirm.getText().equals(password.getText()), "The passwords do not match");

        RXValueCheck<String> ageCheck = validator.check(age.textProperty())
                .errorIf(String::isBlank, "Enter your age")
                .errorIf(text -> parseAge(text) == null, "Enter a whole number from 1 to 120");

        // This binding is true while the age is under 18 and updates when the age changes.
        BooleanBinding minor = Bindings.createBooleanBinding(() -> {
            Integer years = parseAge(age.getText());
            return years != null && years < ADULT_AGE;
        }, age.textProperty());
        // when(minor) applies the check only to minors. Otherwise its status is NOT_APPLICABLE,
        // it shows no messages and the form can pass without a guardian.
        RXValueCheck<String> guardianCheck = validator.check(guardian.textProperty())
                .when(minor)
                .errorIf(String::isBlank, "Under 18, a parent or guardian signs up with you");

        // An unchecked check box supplies false, so selected -> !selected reports an error.
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .errorIf(selected -> !selected, "Accept the terms to continue");

        // ==================== Field feedback ====================

        // show(check, field) attaches the default feedback: an error or warning border, a hint card
        // that follows focus, and messages in the tooltip of the field's upper-right icon.
        // A one-second pause in typing or leaving the field reveals its messages.
        // After a failed submission, focusFirstBlocking can focus the first field with an error.
        feedback = new RXValidationFeedback()
                .show(usernameCheck, username)
                .show(emailCheck, email)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm)
                .show(ageCheck, age)
                .show(guardianCheck, guardian)
                .show(termsCheck, terms);

        // Show the guardian row only for minors. The separate when(minor) condition above
        // determines whether its value is required for validation.
        VBox guardianRow = ValidationDemoSupport.row("Parent or guardian", guardian);
        guardianRow.visibleProperty().bind(minor);
        guardianRow.managedProperty().bind(minor);

        // ==================== Submission ====================

        Label result = new Label();
        result.getStyleClass().add("result");
        Button create = new Button("Create account");
        create.setDefaultButton(true);
        create.setOnAction(event -> {
            // validate() reveals even untouched fields and returns whether the form passes.
            // These rules are synchronous, so the result is available immediately. Warnings allow submission.
            if (validator.validate()) {
                result.setText("Welcome, " + username.getText() + "! (Nothing was sent.)");
            } else {
                result.setText("");
                // Focus the first field with an error in the order the checks were added.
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
        // Field icons extend past the upper-right corner. Leave room above, below and to the right
        // so the scroll pane's viewport does not clip them.
        fields.setPadding(new Insets(8.0, 12.0, 8.0, 0.0));
        ScrollPane scroll = new ScrollPane(fields);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox page = new VBox(ValidationDemoSupport.header("Sign-up form",
                "Stop typing in a field or leave it to see what it needs, or press Create account to check them all. "
                        + "An age under 18 asks for a guardian; a password without a symbol only gets a warning."),
                scroll, create, result);

        // scene(...) wraps the page in the RXOverlayPane that hosts the hint card and icons.
        primaryStage.setScene(ValidationDemoSupport.scene(page, 440.0, 640.0));
        primaryStage.setTitle("RXValidator - Sign-up Form");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // Checks hold strong listeners on their inputs, and the feedback observes the fields.
        // Remove the borders, icons and messages by disposing of the feedback, then dispose of the validator.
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
