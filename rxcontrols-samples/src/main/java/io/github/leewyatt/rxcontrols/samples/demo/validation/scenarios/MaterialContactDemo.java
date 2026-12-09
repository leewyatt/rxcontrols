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
 * Material fields with the message under them, where Material puts its
 * supporting text: a contact form of floating-label fields. The fields have
 * no error text of their own; the feedback marks them, which turns their
 * outline and label red, and writes the message into a label below each.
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
        Label nameMessage = new Label();
        Label emailMessage = new Label();
        Label subjectMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter your name");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .rule(text -> !text.isBlank(), "Enter your email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");
        RXValueCheck<String> subjectCheck = validator.check(subject.textProperty())
                .rule(text -> text.strip().length() >= 5, "Say in a few words what it is about");

        feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameMessage)
                .show(emailCheck, email, emailMessage)
                .show(subjectCheck, subject, subjectMessage);

        Label result = new Label();
        Button send = new Button("Send");
        send.setDefaultButton(true);
        send.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Message sent (nothing was sent)");
            } else {
                result.setText("");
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

        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 420.0));
        stage.setTitle("Validation - Material fields");
        stage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
