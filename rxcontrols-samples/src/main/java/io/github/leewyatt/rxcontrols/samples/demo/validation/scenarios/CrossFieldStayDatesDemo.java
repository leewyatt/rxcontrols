package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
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
 * A check over two values: the dates of a hotel stay. The check-in date has
 * its own check; the stay as a whole is one check that reads both dates
 * ({@code check(a, b)} with rules that read the values themselves) and is
 * shown on the check-out field. A long stay gets a warning. Messages are
 * written in labels under the fields.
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
        RXValueCheck<LocalDate> checkInCheck = validator.check(checkIn.valueProperty())
                .rule(Objects::nonNull, "Choose a check-in date")
                .rule(date -> !date.isBefore(LocalDate.now()), "Check-in cannot be in the past");
        RXCheck stayCheck = validator.check(checkIn.valueProperty(), checkOut.valueProperty())
                .rule(() -> checkOut.getValue() == null
                        ? RXValidationMessage.error("Choose a check-out date") : null)
                .rule(() -> checkIn.getValue() != null && !checkOut.getValue().isAfter(checkIn.getValue())
                        ? RXValidationMessage.error("Check-out must be after check-in") : null)
                .rule(() -> checkIn.getValue() != null && nights(checkIn, checkOut) > MONTHLY_NIGHTS
                        ? RXValidationMessage.warning("Stays over " + MONTHLY_NIGHTS + " nights are billed monthly")
                        : null);

        feedback = new RXValidationFeedback()
                .show(checkInCheck, checkIn, checkInMessage)
                .show(stayCheck, checkOut, checkOutMessage);

        Label result = new Label();
        Button book = new Button("Book");
        book.setDefaultButton(true);
        book.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Booked " + nights(checkIn, checkOut) + " nights (nothing was sent)");
            } else {
                result.setText("");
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
