package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPasswordField;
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

/**
 * Shows password errors in a single hint card that follows keyboard focus. Icons are disabled.
 *
 * <p>The card appears below the focused field and explains that field's errors. Moving
 * focus to another field moves the card to that field if it has messages.</p>
 *
 * <p>The new password must differ from the current password, and the confirmation must
 * match the new password. Each rule reads another field as well as its own value.
 * {@code dependsOn} reruns the rule when the other field changes.</p>
 */
public class HintCardChangePasswordDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXPasswordField current = new RXPasswordField();
        RXPasswordField newPassword = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();

        validator = new RXValidator();
        RXValueCheck<String> currentCheck = validator.check(current.textProperty())
                .errorIf(String::isEmpty, "Enter your current password");
        // By default a check watches the value passed to check(...). The second rule also reads
        // the current password. Declare it with dependsOn so editing the current password
        // reruns the check's rules and keeps the result up to date.
        RXValueCheck<String> newCheck = validator.check(newPassword.textProperty())
                .dependsOn(current.textProperty())
                .errorIf(text -> text.length() < 8, "Use at least 8 characters")
                .errorIf(text -> text.equals(current.getText()), "Use a password other than the current one");
        // Likewise, editing the new password after entering the confirmation reruns the comparison.
        RXValueCheck<String> confirmCheck = validator.check(confirm.textProperty())
                .dependsOn(newPassword.textProperty())
                .errorIf(text -> !text.equals(newPassword.getText()), "The passwords do not match");

        // Hint cards are enabled by default. With no label passed to show(check, field) and icons
        // disabled by iconVisible(false), the hint card displays the messages. It is drawn on
        // the RXOverlayPane surrounding the page in setScene below.
        feedback = new RXValidationFeedback()
                .iconVisible(false)
                .show(currentCheck, current)
                .show(newCheck, newPassword)
                .show(confirmCheck, confirm);

        Label result = new Label();
        Button change = new Button("Change password");
        change.setDefaultButton(true);
        change.setOnAction(event -> {
            // validate() reveals all checks and returns whether the form currently passes.
            if (validator.validate()) {
                result.setText("Password changed (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first field with an error so its hint card appears below it.
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Type in a field and pause, or press Change password with empty fields. "
                + "The card stands under the focused field; move with Tab to read the next one.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint,
                new VBox(4.0, new Label("Current password"), current),
                new VBox(4.0, new Label("New password"), newPassword),
                new VBox(4.0, new Label("Confirm the new password"), confirm),
                change, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 440.0));
        stage.setTitle("Validation - Hint card only");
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
