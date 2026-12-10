package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.regex.Pattern;

/**
 * Shows a contact form with floating labels on Material text fields. Validation messages
 * appear below the inputs in the space used for supporting text.
 *
 * <p>Material text fields have no built-in area for error messages. Feedback marks an
 * invalid field's outline and floating label in red. {@code show(check, field, label)}
 * writes the message to a separate label below the field.</p>
 *
 * <p>The validator observes {@code textProperty()}, so these fields use the same rules
 * as standard text fields.</p>
 */
public class MaterialContactDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXMaterialTextField name = new RXMaterialTextField();
        name.setLabelText("Name");
        RXMaterialTextField email = new RXMaterialTextField();
        email.setLabelText("Email");
        RXMaterialTextField subject = new RXMaterialTextField();
        subject.setLabelText("Subject");
        // Feedback writes messages to an initially empty label below each input.
        Label nameMessage = new Label();
        Label emailMessage = new Label();
        Label subjectMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter your name");
        // Check for a missing address before checking its format. Evaluation stops at the first
        // error, so an empty field shows only "Enter your email address".
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter your email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");
        RXValueCheck<String> subjectCheck = validator.check(subject.textProperty())
                .errorIf(text -> text.strip().length() < 5, "Say in a few words what it is about");

        // show(check, field, label) marks the field's outline and floating label and writes the
        // message to the supplied label. This field uses neither a hint card nor an icon.
        feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameMessage)
                .show(emailCheck, email, emailMessage)
                .show(subjectCheck, subject, subjectMessage);

        Label result = new Label();
        Button send = new Button("Send");
        send.setDefaultButton(true);
        send.setOnAction(event -> {
            // validate() reveals all checks and returns whether the form passes.
            if (validator.validate()) {
                result.setText("Message sent (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first input with an error.
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Send with empty fields, or type in a field and pause.");
        hint.setWrapText(true);

        VBox page = new VBox(8.0, hint,
                new VBox(2.0, name, nameMessage),
                new VBox(2.0, email, emailMessage),
                new VBox(2.0, subject, subjectMessage),
                send, result);
        page.setPadding(new Insets(24.0));

        // The theme colors each message label according to its validation state. Placing the
        // labels inside an RXOverlayPane makes the library's stylesheet available to them.
        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 420.0));
        stage.setTitle("Validation - Material fields");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator to release their field and input listeners.
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
