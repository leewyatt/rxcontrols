package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

/**
 * The controller of {@code project-form.fxml}: it adds the checks for the
 * JavaFX controls the FXML declares and shows them with the default hint card
 * and icons.
 */
public class ProjectFormController {

    private static final int TEAM_PLAN_SEATS = 20;

    @FXML
    private TextField name;
    @FXML
    private ComboBox<String> region;
    @FXML
    private DatePicker start;
    @FXML
    private Spinner<Integer> seats;
    @FXML
    private CheckBox terms;
    @FXML
    private Label result;

    private final RXValidator validator = new RXValidator();
    private RXValidationFeedback feedback;

    @FXML
    private void initialize() {
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter a project name")
                .rule(text -> text.strip().length() <= 40, "Use at most 40 characters");
        RXValueCheck<String> regionCheck = validator.check(region.valueProperty())
                .rule(Objects::nonNull, "Choose where the project's data is kept");
        RXValueCheck<LocalDate> startCheck = validator.check(start.valueProperty())
                .rule(Objects::nonNull, "Pick a start date")
                .rule(date -> !date.isBefore(LocalDate.now()), "The start date cannot be in the past")
                .rule(date -> date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY
                        ? RXValidationMessage.warning("The project starts on a weekend") : null);
        RXValueCheck<Integer> seatsCheck = validator.check(seats.valueProperty())
                .rule(count -> count <= TEAM_PLAN_SEATS ? null
                        : RXValidationMessage.warning("More than " + TEAM_PLAN_SEATS + " seats needs a team plan"));
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .rule(Boolean::booleanValue, "Accept the service terms to continue");

        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(regionCheck, region)
                .show(startCheck, start)
                .show(seatsCheck, seats)
                .show(termsCheck, terms);
    }

    @FXML
    private void create() {
        if (validator.validate()) {
            result.setText("Created " + name.getText().strip() + ". (Nothing was sent.)");
        } else {
            result.setText("");
            feedback.focusFirstBlocking(validator);
        }
    }

    /**
     * Stops observing the form.
     */
    public void dispose() {
        feedback.dispose();
        validator.dispose();
    }
}
