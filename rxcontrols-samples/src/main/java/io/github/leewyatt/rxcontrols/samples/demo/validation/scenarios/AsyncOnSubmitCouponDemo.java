package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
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
 * A server check that runs only when the form is submitted: a coupon code is
 * looked up when the user presses Apply, not while typing
 * ({@code asyncOnDemand}). Apply waits for the answer with
 * {@code validate(onDone)} and is disabled meanwhile; a lookup that takes too
 * long fails with a message the user can act on. The message is written in a
 * label under the field.
 */
public class AsyncOnSubmitCouponDemo extends Application {

    private static final Map<String, Integer> DISCOUNTS = Map.of("SAVE10", 10, "SAVE20", 20);

    private RXValidator validator;
    private RXValidationFeedback feedback;
    // The discount of the last code the server accepted.
    private Integer discount;

    @Override
    public void start(Stage stage) {
        TextField code = new TextField();
        code.setPromptText("Coupon code");
        Label codeMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> codeCheck = validator.check(code.textProperty())
                .rule(text -> !text.isBlank(), "Enter a code")
                .asyncRule(AsyncOnSubmitCouponDemo::lookUp, percent -> {
                    discount = percent;
                    return percent == null ? RXValidationMessage.error("This code is not valid or has expired") : null;
                })
                .asyncOnDemand()
                .asyncTimeout(Duration.seconds(3.0))
                .describeFailure(error -> RXValidationMessage.error(
                        "The code could not be checked. Press Apply to try again."));

        feedback = new RXValidationFeedback()
                .pendingText("Checking the code...")
                .show(codeCheck, code, codeMessage);

        Label result = new Label();
        Button apply = new Button("Apply");
        apply.setDefaultButton(true);
        apply.disableProperty().bind(validator.validatingProperty());
        apply.setOnAction(event -> validator.validate(outcome -> {
            switch (outcome) {
                case PASSED -> result.setText(discount + "% off your order");
                case REJECTED, FAILED -> result.setText("");
                case SUPERSEDED -> {
                    // The code changed while it was being checked; the user applies again.
                }
            }
        }));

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
        feedback.dispose();
        validator.dispose();
    }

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
