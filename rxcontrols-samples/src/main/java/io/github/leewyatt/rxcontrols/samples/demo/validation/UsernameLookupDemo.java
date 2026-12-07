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
 * A user name that a server checks. The lookup starts after a pause in
 * typing, an answer for a name that was changed meanwhile is dropped, a
 * lookup that takes too long is reported as a failure the user can retry,
 * and the field shows "Checking..." while it waits. The submit button waits
 * for the answer with {@code validate(onDone)}; pressing it again after a
 * failure asks the server again for the same name.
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
        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .rule(text -> !text.isBlank(), "Enter a user name")
                .rule(text -> text.strip().length() >= 3, "Use at least 3 characters")
                .asyncRule(text -> ValidationDemoSupport.isFree(text.strip(), slow.isSelected()),
                        free -> free ? null : RXValidationMessage.error("This name is taken"))
                .asyncDelay(Duration.millis(400.0))
                .asyncTimeout(Duration.seconds(2.0))
                .describeFailure(error -> RXValidationMessage.error(
                        "The name could not be checked. Press Create account to try again."));
        RXValueCheck<String> displayNameCheck = validator.check(displayName.textProperty())
                .rule(text -> !text.isBlank(), "Enter the name others see");
        busy.visibleProperty().bind(Bindings.createBooleanBinding(
                () -> usernameCheck.getStatus() == RXValidationStatus.PENDING, usernameCheck.statusProperty()));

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
            validator.validate(outcome -> {
                if (outcome == RXValidationOutcome.PASSED) {
                    result.setText("Welcome, " + username.getText().strip() + "! (Nothing was sent.)");
                } else {
                    result.setText("");
                    // A superseded attempt ended because the user typed while
                    // it waited: the focus stays where the user is.
                    if (outcome != RXValidationOutcome.SUPERSEDED) {
                        feedback.focusFirstBlocking(validator);
                    }
                }
            });
        });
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
        feedback.dispose();
        validator.dispose();
    }
}
