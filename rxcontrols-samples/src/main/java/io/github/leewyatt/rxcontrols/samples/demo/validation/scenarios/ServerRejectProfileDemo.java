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
 * A verdict from the server on save, shown with the default feedback (hint
 * card and icons, nothing configured): a profile form passes its own rules,
 * the pretend server then refuses an email address that another account
 * uses, and {@code reject} puts that refusal on the email field like any
 * other error, until the user changes the address.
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
                .rule(text -> !text.isBlank(), "Enter the name others see");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .rule(text -> !text.isBlank(), "Enter an email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");

        feedback = new RXValidationFeedback()
                .show(displayNameCheck, displayName)
                .show(emailCheck, email);

        Label result = new Label();
        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            if (!validator.validate()) {
                feedback.focusFirstBlocking(validator);
                return;
            }
            save.setDisable(true);
            result.setText("Saving...");
            saveProfile(email.getText().strip()).thenAcceptAsync(accepted -> {
                save.setDisable(false);
                if (accepted) {
                    result.setText("Saved (nothing was sent)");
                } else {
                    result.setText("");
                    emailCheck.reject(RXValidationMessage.error("Another account uses this address"));
                    feedback.focusFirstBlocking(validator);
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
        feedback.dispose();
        validator.dispose();
    }

    private static CompletableFuture<Boolean> saveProfile(String email) {
        return CompletableFuture.supplyAsync(() -> !REGISTERED.contains(email.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(800, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
