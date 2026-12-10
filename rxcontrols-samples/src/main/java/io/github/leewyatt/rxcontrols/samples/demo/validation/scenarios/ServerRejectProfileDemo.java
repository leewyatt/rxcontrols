package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Handles a server rejection when saving a profile. The form passes its local rules,
 * but the mock server finds that another account already uses the email address.
 *
 * <p>Only the server can detect this conflict. {@code reject(...)} attaches its reply
 * to the email check. The error appears with the same border, hint card, and icon as
 * a local error and stays visible until the email changes.</p>
 *
 * <p>This example uses the default hint card and icon settings.</p>
 */
public class ServerRejectProfileDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Set<String> REGISTERED = Set.of("ann@company.com", "ben@company.com");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXTextField displayName = new RXTextField("Ann");
        RXTextField email = new RXTextField("ann@company.com");

        validator = new RXValidator();
        RXValueCheck<String> displayNameCheck = validator.check(displayName.textProperty())
                .errorIf(String::isBlank, "Enter the name others see");
        // The form can check the email format locally. Only the server can check availability
        // when saving. Keep the email check so the reply handler can call reject on it.
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter an email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");

        // Default feedback shows messages in the hint card that follows focus and in each field icon's tooltip.
        feedback = new RXValidationFeedback()
                .show(displayNameCheck, displayName)
                .show(emailCheck, email);

        Label result = new Label();
        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            // Run the local rules before contacting the server. If they fail, focus the first field
            // with an error. validate() also reveals all checks so a later rejection will be visible.
            if (!validator.validate()) {
                feedback.focusFirstBlocking(validator);
                return;
            }
            save.setDisable(true);
            result.setText("Saving...");
            // Remember the submitted address because the server's reply applies to that value.
            String sent = email.getText().strip();
            // saveProfile completes on a background thread. thenAcceptAsync(..., Platform::runLater)
            // runs the reply handler on the JavaFX thread, as required for UI updates and reject().
            saveProfile(sent).thenAcceptAsync(accepted -> {
                save.setDisable(false);
                if (accepted) {
                    result.setText("Saved (nothing was sent)");
                } else if (sent.equals(email.getText().strip())) {
                    // The email stays editable while saving. The check has no way to identify the address
                    // the server evaluated, so call reject only if the field still contains the submitted address.
                    result.setText("");
                    // reject(message) records a result supplied outside the rules. An error makes the check
                    // INVALID and is displayed like a rule error. Editing the email clears the rejection
                    // automatically and reruns the rules.
                    emailCheck.reject(RXValidationMessage.error("Another account uses this address"));
                    // Focus the email field to show its hint card below it.
                    feedback.focusFirstBlocking(validator);
                } else {
                    // The server rejected the earlier address. Prompt the user to save again with the new one.
                    result.setText("Not saved: the email changed while saving. Press Save again.");
                }
            }, Platform::runLater);
        });

        Label hint = new Label("Press Save: the fields pass, but the server says another account uses "
                + "ann@company.com (or ben@company.com). Change the address and the error goes away.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint,
                new VBox(4.0, new Label("Display name"), displayName),
                new VBox(4.0, new Label("Email"), email),
                save, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 400.0, 340.0));
        stage.setTitle("Validation - Server refuses on save");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator to release their field and input listeners.
        feedback.dispose();
        validator.dispose();
    }

    // The mock server replies on a background thread after 0.8 seconds. It returns false
    // when the address is already registered.
    private static CompletableFuture<Boolean> saveProfile(String email) {
        return CompletableFuture.supplyAsync(() -> !REGISTERED.contains(email.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(800, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
