package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Checks the relationship between two values, a hotel's check-in and check-out dates.
 *
 * <p>Check-in has its own check. A separate stay check watches both dates with
 * {@code check(a, b)} and reads them inside each rule. Its messages appear below the
 * check-out field, including a warning for a long stay.</p>
 *
 * <p>{@code HintCardChangePasswordDemo} uses {@code check(value).dependsOn(other)} when
 * one value is the subject of a rule and the rule also reads another value. That rule
 * receives the primary value as an argument. With {@code check(a, b)}, the rule takes
 * no arguments and reads the values whose relationship it checks.</p>
 */
public class CrossFieldStayDatesDemo extends Application {

    private static final int MONTHLY_NIGHTS = 14;

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        DatePicker checkIn = new DatePicker();
        checkIn.setMaxWidth(Double.MAX_VALUE);
        DatePicker checkOut = new DatePicker();
        checkOut.setMaxWidth(Double.MAX_VALUE);
        Label checkInMessage = new Label();
        Label checkOutMessage = new Label();

        validator = new RXValidator();
        // Check-in is required and must be today or later. If the first rule fails, evaluation
        // stops, so the second rule always receives a non-null date.
        RXValueCheck<LocalDate> checkInCheck = validator.check(checkIn.valueProperty())
                .errorIf(Objects::isNull, "Choose a check-in date")
                .errorIf(date -> date.isBefore(LocalDate.now()), "Check-in cannot be in the past");
        // The stay check watches both dates and reevaluates its rules when either changes.
        // check(checkIn, checkOut) returns an RXCheck. Its predicates take no arguments, read
        // the values they need, and report an error or warning when they return true.
        // The first rule rejects a missing check-out date, so later rules can assume it exists.
        // They still guard against a missing check-in date, which has its own field and error.
        // A stay longer than 14 nights triggers a warning about monthly rates and still allows booking.
        RXCheck stayCheck = validator.check(checkIn.valueProperty(), checkOut.valueProperty())
                .errorIf(() -> checkOut.getValue() == null, "Choose a check-out date")
                .errorIf(() -> checkIn.getValue() != null && !checkOut.getValue().isAfter(checkIn.getValue()),
                        "Check-out must be after check-in")
                .warnIf(() -> checkIn.getValue() != null && nights(checkIn, checkOut) > MONTHLY_NIGHTS,
                        "Stays over " + MONTHLY_NIGHTS + " nights are billed monthly");

        // A check can be attached to any field. Attaching the stay check to check-out places its
        // messages below that field and makes it the focus target if the stay check blocks submission.
        feedback = new RXValidationFeedback()
                .show(checkInCheck, checkIn, checkInMessage)
                .show(stayCheck, checkOut, checkOutMessage);

        Label result = new Label();
        Button book = new Button("Book");
        book.setDefaultButton(true);
        book.setOnAction(event -> {
            // validate() reveals all checks and returns true if the form has only warnings or no messages.
            if (validator.validate()) {
                result.setText("Booked " + nights(checkIn, checkOut) + " nights (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first field with an error in registration order: check-in first, then the stay.
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Pick a check-out on or before the check-in, or a stay of more than "
                + MONTHLY_NIGHTS + " nights for a warning. Changing either date updates the check-out message.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint,
                new VBox(4.0, new Label("Check-in"), checkIn, checkInMessage),
                new VBox(4.0, new Label("Check-out"), checkOut, checkOutMessage),
                book, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 380.0));
        stage.setTitle("Validation - A check over two fields");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator to release their field and input listeners.
        feedback.dispose();
        validator.dispose();
    }

    private static long nights(DatePicker checkIn, DatePicker checkOut) {
        return ChronoUnit.DAYS.between(checkIn.getValue(), checkOut.getValue());
    }

    public static void main(String[] args) {
        launch(args);
    }
}
