package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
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

/**
 * A server check shown with icons: a user name that a pretend server looks up
 * after a pause in typing. While it waits the field carries a turning icon,
 * then a check mark when the name is free or an error when it is taken. The
 * check mark is turned on for this field only, because whether a name is free
 * is what the user cannot know without asking.
 */
public class AsyncUsernameIconsDemo extends Application {

    private static final Set<String> TAKEN = Set.of("admin", "bob", "root");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXTextField userName = new RXTextField();
        userName.setPromptText("Choose a user name");

        validator = new RXValidator();
        RXValueCheck<String> userNameCheck = validator.check(userName.textProperty())
                .rule(text -> text.strip().length() >= 3, "Use at least 3 characters")
                .rule(text -> text.strip().matches("[a-z0-9_]*"), "Use lowercase letters, digits and underscores")
                .asyncRule(AsyncUsernameIconsDemo::isFree,
                        free -> free ? null : RXValidationMessage.error("This name is taken"));

        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .pendingText("Checking whether the name is free...")
                .show(userNameCheck, userName)
                .validIconVisible(userName, true);

        Label result = new Label();
        Button proceed = new Button("Continue");
        proceed.setDefaultButton(true);
        proceed.disableProperty().bind(validator.validatingProperty());
        proceed.setOnAction(event -> validator.validate(outcome -> {
            if (outcome == RXValidationOutcome.PASSED) {
                result.setText(userName.getText().strip() + " is yours (nothing was sent)");
            } else {
                result.setText("");
            }
        }));

        Label hint = new Label("Type a name and pause. The server takes 1.5 seconds: a turning icon shows meanwhile, "
                + "then a check mark, or an error for admin, bob and root. Point at the icon to read it.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, new VBox(4.0, new Label("User name"), userName), proceed, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 280.0));
        stage.setTitle("Validation - Server check with icons");
        stage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    private static CompletableFuture<Boolean> isFree(String name) {
        return CompletableFuture.supplyAsync(() -> !TAKEN.contains(name.strip().toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(1500, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
