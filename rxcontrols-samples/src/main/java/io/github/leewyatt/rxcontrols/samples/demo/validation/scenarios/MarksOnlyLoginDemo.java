package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Marks empty login fields with a red border when the user leaves them.
 *
 * <p>A missing username or password is apparent from the empty field, so this form omits
 * hint cards and icons. The login button is bound to the validator's state and becomes
 * available once both fields are filled in.</p>
 *
 * <p>This is the shortest demo and a good place to start. It uses one validator, two
 * checks, one feedback instance, and one binding.</p>
 */
public class MarksOnlyLoginDemo extends Application {

    // Keep the validator and feedback as fields so stop() can dispose of them when the window closes.
    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField user = new TextField();
        user.setPromptText("User name or email");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");

        // Create a check for each input and add its rules. check(value) returns an RXValueCheck
        // whose rules receive the value, here the field's text. errorIf reports the given message
        // when its predicate is true. String::isBlank is short for text -> text.isBlank() and
        // matches empty or whitespace-only input.
        validator = new RXValidator();
        RXValueCheck<String> userCheck = validator.check(user.textProperty())
                .errorIf(String::isBlank, "Enter your user name or email");
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .errorIf(String::isEmpty, "Enter your password");

        // Attach the checks to their fields. Disabling hint cards and icons leaves the red
        // error border as the only visible feedback. The error message is still available.
        // The border appears when the check is revealed, after the user pauses typing for a
        // second or leaves the field.
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconVisible(false)
                .show(userCheck, user)
                .show(passwordCheck, password);

        Label result = new Label();
        Button signIn = new Button("Sign in");
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        // Bind the button to statusProperty(), which reflects the current input even before
        // checks are revealed. Initially the button is disabled and the fields have no red
        // borders. Once both checks pass, the status is VALID and the button is enabled.
        // This binding makes a separate validate() call unnecessary.
        signIn.disableProperty().bind(validator.statusProperty().isNotEqualTo(RXValidationStatus.VALID));
        signIn.setOnAction(event -> result.setText("Signed in as " + user.getText().strip() + " (nothing was sent)"));

        Label hint = new Label("Click into a field, then into the other one: the empty field you left turns red. "
                + "Sign in is enabled once both fields are filled in.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, user, password, signIn, result);
        page.setPadding(new Insets(24.0));

        // The library's stylesheet supplies red borders for standard JavaFX controls such as
        // TextField and PasswordField. An RXOverlayPane around the form provides that stylesheet.
        stage.setScene(new Scene(new RXOverlayPane(page), 360.0, 300.0));
        stage.setTitle("Validation - Marks only");
        stage.show();
    }

    @Override
    public void stop() {
        // Disposing of the feedback removes the borders and field listeners. Disposing of the
        // validator releases its input listeners.
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
