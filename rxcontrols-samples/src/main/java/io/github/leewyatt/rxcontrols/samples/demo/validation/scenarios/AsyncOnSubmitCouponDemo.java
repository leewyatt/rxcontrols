package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Checks a coupon code with the server when the user clicks Apply. {@code asyncOnDemand}
 * lets the user finish typing before requesting a discount.
 *
 * <p>In {@code AsyncUsernameIconsDemo}, checking as the user types helps them find an available
 * name early. A coupon only needs a lookup once the user decides to apply it.</p>
 *
 * <p>Apply uses {@code validate(onDone)} to wait for the reply. The task button shows progress
 * and prevents duplicate submissions. If the request times out, the label below the field
 * tells the user how to retry.</p>
 */
public class AsyncOnSubmitCouponDemo extends Application {

    private static final Map<String, Integer> DISCOUNTS = Map.of("SAVE10", 10, "SAVE20", 20);

    private RXValidator validator;
    private RXValidationFeedback feedback;
    // The reply handler stores the discount for the last coupon the server accepted.
    private Integer discount;

    @Override
    public void start(Stage stage) {
        TextField code = new TextField();
        code.setPromptText("Coupon code");
        Label codeMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> codeCheck = validator.check(code.textProperty())
                // The two errorIf calls below are equivalent to this rule. Both stop at the first error by default.
                // .rule(text -> {
                //     if (text == null || text.isBlank()) {
                //         return RXValidationMessage.error("Enter a code");
                //     } else if (text.length() < 4) {
                //         return RXValidationMessage.error("Code is too short");
                //     } else {
                //         return null;
                //     }
                // })

                // A blank code fails immediately, before any server lookup.
                .errorIf(text -> text == null || text.isBlank(), "Enter a code")
                .errorIf(text -> text.length() < 4, "Code is too short")
                // lookUp returns a discount percentage, or null for an unknown code. The reply handler runs
                // on the JavaFX thread, so it can store the discount for display after submission.
                // The handler returns null to accept the code or an error message to reject it.
                .asyncRule(AsyncOnSubmitCouponDemo::lookUp, percent -> {
                    discount = percent;
                    return percent == null ? RXValidationMessage.error("This code is not valid or has expired") : null;
                })
                // asyncOnDemand() defers the lookup until the form is validated. Once the synchronous rules
                // pass, the check stays UNVALIDATED until validate() requests a lookup.
                .asyncOnDemand()
                // If the server takes longer than three seconds, the request is cancelled and the check becomes FAILED.
                .asyncTimeout(Duration.seconds(3.0))
                // FAILED means the code could not be checked. The message tells the user to click Apply
                // again, which starts a new lookup.
                .describeFailure(error -> RXValidationMessage.error(
                        "The code could not be checked. Press Apply to try again."));

        // The Apply button shows progress. The label below the field shows validation problems.
        feedback = new RXValidationFeedback().show(codeCheck, code, codeMessage);

        Label result = new Label();
        RXTaskButton apply = new RXTaskButton("Apply");
        apply.setDefaultButton(true);
        apply.setPendingText("Checking…");
        apply.setSucceededText("Applied");
        apply.setFailedText("Not applied");
        apply.setOnAction(event -> {
            result.setText("");
            // Get the handle for this submission first. A synchronous failure can deliver the result
            // before validate returns.
            RXTaskButton.Run run = apply.start();
            validator.validate(outcome -> {
                switch (outcome) {
                    case PASSED -> {
                        result.setText(discount + "% off your order");
                        run.succeed();
                    }
                    // The label below the field explains why the code was rejected or that the lookup timed out.
                    case REJECTED, FAILED -> run.fail();
                    // Editing the code while waiting restores the Apply button so the new code can be submitted immediately.
                    case SUPERSEDED -> run.cancel();
                }
            });
        });

        HBox.setHgrow(code, Priority.ALWAYS);
        HBox codeRow = new HBox(8.0, code, apply);
        codeRow.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label("Type SAVE10 or SAVE20 and press Apply: the server answers after 0.8 seconds. "
                + "Any other code is refused; SLOW takes longer than the 3-second limit.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, new VBox(4.0, new Label("Coupon"), codeRow, codeMessage), result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 400.0, 260.0));
        stage.setTitle("Validation - Server check on submit");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator. Disposing the validator cancels outstanding requests.
        feedback.dispose();
        validator.dispose();
    }

    // The mock server returns the discount on a background thread after 0.8 seconds, or null
    // for an unknown code. SLOW takes five seconds, exceeding the three-second timeout.
    private static CompletableFuture<Integer> lookUp(String code) {
        String key = code.strip().toUpperCase(Locale.ROOT);
        long delay = key.equals("SLOW") ? 5000 : 800;
        return CompletableFuture.supplyAsync(() -> DISCOUNTS.get(key),
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
