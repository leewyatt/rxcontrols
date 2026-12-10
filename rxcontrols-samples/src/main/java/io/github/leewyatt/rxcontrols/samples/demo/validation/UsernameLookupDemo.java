package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Checks whether a user name is available using an asynchronous rule ({@code asyncRule}).
 *
 * <p>The server takes time to answer. This form demonstrates how to:</p>
 * <ul>
 *   <li>Wait for a pause in typing before sending a request.</li>
 *   <li>Discard a reply for an earlier name if the user has since changed the input.</li>
 *   <li>Time out a slow request and let the user retry.</li>
 *   <li>Display "Checking..." and a spinner on the right of the field while waiting.</li>
 *   <li>Use {@code validate(onDone)} to decide whether to submit when the answer arrives.
 *       Submitting again after a failed lookup retries the same name.</li>
 * </ul>
 */
public class UsernameLookupDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        RXTextField username = new RXTextField();
        RXCircularProgressIndicator busy = new RXCircularProgressIndicator(-1);
        busy.getStyleClass().add("busy-indicator");
        RXSizing.lockToPrefSize(busy);
        username.setTrailing(busy);
        RXTextField displayName = new RXTextField();
        CheckBox slow = new CheckBox("Slow network: the server takes 3 seconds");

        validator = new RXValidator();
        // The synchronous rules run first. An empty or too-short name does not trigger a server lookup.
        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .errorIf(String::isBlank, "Enter a user name")
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                // asyncRule(request, evaluate) passes the current name to the request and receives a CompletableFuture.
                // The second function runs on the JavaFX thread and turns the Boolean reply into a message,
                // or null if the name is available. The check is PENDING until the reply arrives.
                .asyncRule(text -> ValidationDemoSupport.isFree(text.strip(), slow.isSelected()),
                        free -> free ? null : RXValidationMessage.error("This name is taken"))
                // Wait until the name has stayed the same for 400 ms before sending a request (the default is 300 ms).
                // Changing the name requests cancellation of the outstanding lookup and discards its reply.
                .asyncDelay(Duration.millis(400.0))
                // Give up after two seconds. FAILED means the name could not be checked and blocks submission.
                .asyncTimeout(Duration.seconds(2.0))
                // Give a failed lookup a message so the user can see why submission is blocked.
                // Without a failure description, the failed check adds no message.
                .describeFailure(error -> RXValidationMessage.error(
                        "The name could not be checked. Press Create account to try again."));
        RXValueCheck<String> displayNameCheck = validator.check(displayName.textProperty())
                .errorIf(String::isBlank, "Enter the name others see");
        // Bind the spinner on the right of the field to the check's PENDING status.
        busy.visibleProperty().bind(Bindings.createBooleanBinding(
                () -> usernameCheck.getStatus() == RXValidationStatus.PENDING, usernameCheck.statusProperty()));

        // pendingText supplies the waiting message for a hint card, icon tooltip or message label.
        // By default the waiting indicator has no accompanying text.
        feedback = new RXValidationFeedback()
                .pendingText("Checking...")
                .show(usernameCheck, username)
                .show(displayNameCheck, displayName);

        Label result = new Label();
        result.getStyleClass().add("result");
        Button create = new Button("Create account");
        create.setDefaultButton(true);
        create.setOnAction(event -> {
            result.setText("Checking the form...");
            // validate(onDone) reveals every check and calls back once the outcome is known. A blocking
            // result ends the attempt even if another reply is outstanding. The four outcomes are:
            // - PASSED: every applicable check passed.
            // - REJECTED: a rule rejected the input, for example because the name was taken.
            // - FAILED: a rule could not check the input, for example after a timeout.
            // - SUPERSEDED: this attempt is obsolete, for example because the user changed the input.
            // With only synchronous rules, the callback runs before validate returns.
            validator.validate(outcome -> {
                if (outcome == RXValidationOutcome.PASSED) {
                    result.setText("Welcome, " + username.getText().strip() + "! (Nothing was sent.)");
                } else {
                    result.setText("");
                    // If typing superseded the attempt, leave focus where the user is editing.
                    if (outcome != RXValidationOutcome.SUPERSEDED) {
                        feedback.focusFirstBlocking(validator);
                    }
                }
            });
        });
        // validatingProperty() is true while validate(onDone) waits for an answer.
        // Disable the button during that time to prevent repeated submissions.
        create.disableProperty().bind(validator.validatingProperty());

        Label taken = new Label("Taken names: " + String.join(", ",
                ValidationDemoSupport.TAKEN_NAMES.stream().sorted().toList()));
        taken.getStyleClass().add("hint");
        taken.setWrapText(true);

        VBox page = new VBox(ValidationDemoSupport.header("Slow network and retry",
                "The server answers within a second; the form gives up after two. Keep typing and only the "
                        + "last name is checked. Turn on the slow network to see a check fail, then turn it off "
                        + "and press Create account again."),
                ValidationDemoSupport.row("User name", username),
                ValidationDemoSupport.row("Display name", displayName),
                slow, create, result, taken);

        primaryStage.setScene(ValidationDemoSupport.scene(page, 420.0, 480.0));
        primaryStage.setTitle("RXValidator - Slow Network and Retry");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // Release the feedback and validator to detach their listeners from fields and inputs.
        feedback.dispose();
        validator.dispose();
    }
}
