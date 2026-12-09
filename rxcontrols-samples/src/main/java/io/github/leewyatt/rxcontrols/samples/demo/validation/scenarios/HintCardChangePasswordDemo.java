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
 * Hint card only: a change-password form that says what is wrong in one card
 * that follows the keyboard focus, with no icons. The new password must differ
 * from the current one and the confirmation must match the new one: rules
 * that also read another field, declared with {@code dependsOn} so that they
 * run again when that field changes.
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
                .rule(text -> !text.isEmpty(), "Enter your current password");
        RXValueCheck<String> newCheck = validator.check(newPassword.textProperty())
                .dependsOn(current.textProperty())
                .rule(text -> text.length() >= 8, "Use at least 8 characters")
                .rule(text -> !text.equals(current.getText()), "Use a password other than the current one");
        RXValueCheck<String> confirmCheck = validator.check(confirm.textProperty())
                .dependsOn(newPassword.textProperty())
                .rule(text -> text.equals(newPassword.getText()), "The passwords do not match");

        feedback = new RXValidationFeedback()
                .iconVisible(false)
                .show(currentCheck, current)
                .show(newCheck, newPassword)
                .show(confirmCheck, confirm);

        Label result = new Label();
        Button change = new Button("Change password");
        change.setDefaultButton(true);
        change.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Password changed (nothing was sent)");
            } else {
                result.setText("");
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
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
