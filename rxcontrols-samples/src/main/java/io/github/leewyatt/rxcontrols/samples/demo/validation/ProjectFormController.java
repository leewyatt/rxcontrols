package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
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
 * Installs validation on the standard JavaFX controls in {@code project-form.fxml}.
 * The default hint card and icons display their messages.
 *
 * <p>A check observes a value. Pass a control's {@code textProperty()}, {@code valueProperty()}
 * or {@code selectedProperty()} to {@code validator.check(...)}. This works the same way
 * for standard JavaFX controls and this library's controls.</p>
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

    // One validator serves the whole form. It can be created before the controls are injected.
    private final RXValidator validator = new RXValidator();
    private RXValidationFeedback feedback;

    // FXMLLoader calls this after injecting the @FXML fields, so the controls are ready for their checks.
    @FXML
    private void initialize() {
        // An empty text field supplies the string "". errorIf reports its message when the condition
        // is true. Rules run in order and stop at the first error by default.
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter a project name")
                .errorIf(text -> text.strip().length() > 40, "Use at most 40 characters");
        // The combo box value is null until a choice is made. Objects::isNull catches that case.
        RXValueCheck<String> regionCheck = validator.check(region.valueProperty())
                .errorIf(Objects::isNull, "Choose where the project's data is kept");
        // A date picker supplies a LocalDate, or null when empty. A missing date stops the check,
        // so the later rules can read the date directly. warnIf shows a warning for a weekend
        // start date without preventing submission.
        RXValueCheck<LocalDate> startCheck = validator.check(start.valueProperty())
                .errorIf(Objects::isNull, "Pick a start date")
                .errorIf(date -> date.isBefore(LocalDate.now()), "The start date cannot be in the past")
                .warnIf(date -> date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY,
                        "The project starts on a weekend");
        // The spinner supplies an Integer. A team larger than 20 receives a warning and can still submit.
        RXValueCheck<Integer> seatsCheck = validator.check(seats.valueProperty())
                .warnIf(count -> count > TEAM_PLAN_SEATS, "More than " + TEAM_PLAN_SEATS + " seats needs a team plan");
        // The check box supplies a Boolean. An unchecked box fails this check.
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .errorIf(selected -> !selected, "Accept the service terms to continue");

        // show(check, control) marks the control with an error or warning border. Its messages appear in
        // the hint card at the focused field and in the tooltip of the upper-right icon. A one-second
        // pause in typing or leaving the field reveals its messages.
        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(regionCheck, region)
                .show(startCheck, start)
                .show(seatsCheck, seats)
                .show(termsCheck, terms);
    }

    // The button's onAction="#create" in the FXML calls this method.
    @FXML
    private void create() {
        // Reveal every field's messages and test the whole form. Warnings allow submission.
        if (validator.validate()) {
            result.setText("Created " + name.getText().strip() + ". (Nothing was sent.)");
        } else {
            result.setText("");
            // Move focus to the first control with an error.
            feedback.focusFirstBlocking(validator);
        }
    }

    /**
     * Called when the window closes. Disposing the feedback removes the marks, icons and messages.
     * Disposing the validator stops it observing the controls' values.
     */
    public void dispose() {
        feedback.dispose();
        validator.dispose();
    }
}
