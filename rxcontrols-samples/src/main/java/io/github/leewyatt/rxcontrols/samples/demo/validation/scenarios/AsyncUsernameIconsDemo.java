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
 * Shows the result of a username availability check with an icon. The mock server checks the
 * name after the user pauses typing.
 *
 * <p>A spinning arc marks a pending lookup. A check mark means the name is available, and an
 * error icon means it is taken. Only this field enables the success icon because availability
 * is something the user can learn only from the server.</p>
 *
 * <p>An asynchronous rule produces its result later, as this server lookup does.</p>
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
        // The two synchronous rules run first. A name that is too short or contains invalid
        // characters fails locally, avoiding a server lookup.
        RXValueCheck<String> userNameCheck = validator.check(userName.textProperty())
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                .errorIf(text -> !text.strip().matches("[a-z0-9_]*"), "Use lowercase letters, digits and underscores")
                // asyncRule takes a request function and a reply handler. Here, isFree takes the current
                // name and returns a CompletableFuture. The handler runs on the JavaFX thread and turns
                // the reply into a message, returning null when the name is available.
                // By default the name must stay unchanged for 300 ms before the request starts. Use
                // asyncDelay to change that delay. The check is PENDING while awaiting a reply. If the
                // name changes, the old request is cancelled and its reply is ignored.
                .asyncRule(AsyncUsernameIconsDemo::isFree,
                        free -> free ? null : RXValidationMessage.error("This name is taken"));

        // hintCardVisible(false) leaves feedback to the icons. The spinning icon's tooltip shows pendingText.
        // validIconVisible enables a check mark for this field when all its checks pass. It is off by default.
        // Only one icon is visible at a time, in priority order: error, pending, warning, then success.
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .pendingText("Checking whether the name is free...")
                .show(userNameCheck, userName)
                .validIconVisible(userName, true);

        Label result = new Label();
        Button proceed = new Button("Continue");
        proceed.setDefaultButton(true);
        // validatingProperty() stays true while validate(onDone) awaits a result. Disable the button
        // during that time to prevent duplicate submissions.
        proceed.disableProperty().bind(validator.validatingProperty());
        // validate(onDone) reveals every check and delivers one result when the outcome is known.
        // Continue only for PASSED. The other outcomes are REJECTED, FAILED, and SUPERSEDED.
        // If the reply is already available, the callback runs immediately without a second lookup.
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

        // Place the page inside an RXOverlayPane so it can draw the icons over the fields.
        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 280.0));
        stage.setTitle("Validation - Server check with icons");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator. Disposing the validator cancels outstanding requests.
        feedback.dispose();
        validator.dispose();
    }

    // After 1.5 seconds the mock server replies on a background thread. A name is available
    // if it is absent from TAKEN.
    private static CompletableFuture<Boolean> isFree(String name) {
        return CompletableFuture.supplyAsync(() -> !TAKEN.contains(name.strip().toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(1500, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
