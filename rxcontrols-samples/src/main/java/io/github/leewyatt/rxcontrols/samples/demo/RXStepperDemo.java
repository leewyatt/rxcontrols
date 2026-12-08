package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXStep;
import io.github.leewyatt.rxcontrols.RXStepper;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Minimal {@link RXStepper} demo: an order in four steps. The shipping and
 * payment steps are validated before the stepper moves on, and the postcode is
 * checked by a pretend server (postcodes that start with 9 are out of reach).
 * The full property panel lives in
 * {@link io.github.leewyatt.rxcontrols.samples.showcase.RXStepperShowcase}.
 */
public class RXStepperDemo extends Application {

    private final RXValidator shipping = new RXValidator();
    private final RXValidator payment = new RXValidator();
    private final RXValidationFeedback shippingFeedback = new RXValidationFeedback();
    private final RXValidationFeedback paymentFeedback = new RXValidationFeedback();

    @Override
    public void start(Stage primaryStage) {
        RXTextField name = field("Full name");
        RXTextField street = field("Street and number");
        RXTextField postcode = field("Postcode");
        RXCheck nameCheck = shipping.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter the name on the parcel");
        RXCheck streetCheck = shipping.check(street.textProperty())
                .rule(text -> !text.isBlank(), "Enter the street");
        RXCheck postcodeCheck = shipping.check(postcode.textProperty())
                .rule(text -> text.strip().matches("\\d{5}"), "Postcodes have 5 digits")
                .asyncRule(text -> delivers(text.strip()),
                        yes -> yes ? null : RXValidationMessage.error("We do not deliver there yet"))
                .asyncOnDemand();
        shippingFeedback.show(nameCheck, name).show(streetCheck, street).show(postcodeCheck, postcode);

        RXTextField card = field("Card number");
        RXTextField expiry = field("MM/YY");
        RXCheck cardCheck = payment.check(card.textProperty())
                .rule(text -> text.replace(" ", "").matches("\\d{16}"), "Card numbers have 16 digits");
        RXCheck expiryCheck = payment.check(expiry.textProperty())
                .rule(text -> text.strip().matches("(0[1-9]|1[0-2])/\\d{2}"), "Write the date as MM/YY");
        paymentFeedback.show(cardCheck, card).show(expiryCheck, expiry);

        Label summary = new Label();
        summary.setWrapText(true);
        summary.textProperty().bind(Bindings.format("2 items, $72, to %s, %s, %s.",
                name.textProperty(), street.textProperty(), postcode.textProperty()));

        RXStep shippingStep = new RXStep("Shipping", form(name, street, postcode));
        shippingStep.setValidation(RXStep.Validation.of(shipping, shippingFeedback));
        RXStep paymentStep = new RXStep("Payment", form(card, expiry));
        paymentStep.setValidation(RXStep.Validation.of(payment, paymentFeedback));
        RXStepper stepper = new RXStepper(
                new RXStep("Cart", form(new Label("Linen shirt, $48"), new Label("Canvas tote, $24"))),
                shippingStep, paymentStep,
                new RXStep("Review", form(summary)));
        stepper.setContentAnimation(new AnimSlide());

        Button back = new Button("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0).or(stepper.finishedProperty()));
        back.setOnAction(event -> stepper.previous());
        Button next = new Button();
        next.setDefaultButton(true);
        next.textProperty().bind(Bindings.when(stepper.validatingProperty()).then("Checking...")
                .otherwise(Bindings.when(stepper.currentIndexProperty().isEqualTo(3)).then("Place order")
                        .otherwise("Next")));
        next.disableProperty().bind(stepper.finishedProperty());
        next.setOnAction(event -> stepper.next());
        Label placed = new Label("Order placed. (Nothing was sent.)");
        placed.visibleProperty().bind(stepper.finishedProperty());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox buttons = new HBox(8.0, placed, gap, back, next);
        buttons.setAlignment(Pos.CENTER_LEFT);

        BorderPane page = new BorderPane(stepper);
        page.setBottom(buttons);
        page.setPadding(new Insets(24.0));
        BorderPane.setMargin(buttons, new Insets(16.0, 0.0, 0.0, 0.0));
        // The overlay pane carries the hint cards of the validation feedback.
        primaryStage.setScene(new Scene(new RXOverlayPane(page), 620.0, 400.0));
        primaryStage.setTitle("RXStepper Demo");
        primaryStage.show();
    }

    @Override
    public void stop() {
        shippingFeedback.dispose();
        paymentFeedback.dispose();
        shipping.dispose();
        payment.dispose();
    }

    private static RXTextField field(String prompt) {
        RXTextField field = new RXTextField();
        field.setPromptText(prompt);
        return field;
    }

    private static VBox form(Node... children) {
        return new VBox(24.0, children);
    }

    // Answers after a moment, on another thread, like a real server.
    private static CompletableFuture<Boolean> delivers(String postcode) {
        return CompletableFuture.supplyAsync(() -> !postcode.startsWith("9"),
                CompletableFuture.delayedExecutor(700, TimeUnit.MILLISECONDS));
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
