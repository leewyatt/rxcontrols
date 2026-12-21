package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

import java.util.function.Consumer;

/**
 * A step validation whose answers the test gives by hand. With an answer set
 * it reports at once; without one it waits until {@link #answer} is called.
 * It counts every call the stepper makes, and keeps its status in line with
 * the outcomes it reports.
 */
final class ManualStepValidation implements RXStep.Validation {

    private final ReadOnlyObjectWrapper<RXValidationStatus> status =
            new ReadOnlyObjectWrapper<>(RXValidationStatus.VALID);
    private RXValidationOutcome immediate = RXValidationOutcome.PASSED;
    private Consumer<RXValidationOutcome> waiting;
    private boolean cancelReports = true;
    private Runnable onFocus;

    int validateCalls;
    int cancelCalls;
    int resetCalls;
    int focusCalls;

    /** Reports this outcome before {@code validate} returns; {@code null} makes the next attempts wait. */
    ManualStepValidation answerAtOnce(RXValidationOutcome outcome) {
        immediate = outcome;
        return this;
    }

    /** Makes the next attempts wait for {@link #answer}. */
    ManualStepValidation waitForAnswer() {
        return answerAtOnce(null);
    }

    /** Whether {@code cancel} reports {@code SUPERSEDED} to the waiting attempt, as the contract says. */
    ManualStepValidation cancelReports(boolean value) {
        cancelReports = value;
        return this;
    }

    /** Runs when the stepper asks to focus the first blocking input. */
    ManualStepValidation onFocus(Runnable action) {
        onFocus = action;
        return this;
    }

    /** Sets the status for the inputs as they are now, as an edit would. */
    void setStatus(RXValidationStatus value) {
        status.set(value);
    }

    /** Whether an attempt waits for an answer. */
    boolean isWaiting() {
        return waiting != null;
    }

    /** Answers the waiting attempt. */
    void answer(RXValidationOutcome outcome) {
        Consumer<RXValidationOutcome> callback = waiting;
        waiting = null;
        report(callback, outcome);
    }

    /** The callback of the waiting attempt, kept to answer it after a cancel the contract ignored. */
    Consumer<RXValidationOutcome> waitingCallback() {
        return waiting;
    }

    @Override
    public void validate(Consumer<RXValidationOutcome> onDone) {
        validateCalls++;
        if (immediate != null) {
            report(onDone, immediate);
        } else {
            waiting = onDone;
            status.set(RXValidationStatus.PENDING);
        }
    }

    private void report(Consumer<RXValidationOutcome> callback, RXValidationOutcome outcome) {
        if (outcome == RXValidationOutcome.PASSED) {
            status.set(RXValidationStatus.VALID);
        } else if (outcome == RXValidationOutcome.REJECTED) {
            status.set(RXValidationStatus.INVALID);
        } else if (outcome == RXValidationOutcome.FAILED) {
            status.set(RXValidationStatus.FAILED);
        }
        callback.accept(outcome);
    }

    @Override
    public void cancel() {
        cancelCalls++;
        if (cancelReports && waiting != null) {
            Consumer<RXValidationOutcome> callback = waiting;
            waiting = null;
            callback.accept(RXValidationOutcome.SUPERSEDED);
        }
    }

    @Override
    public ReadOnlyObjectProperty<RXValidationStatus> statusProperty() {
        return status.getReadOnlyProperty();
    }

    @Override
    public void reset() {
        resetCalls++;
    }

    @Override
    public void focusFirstBlocking() {
        focusCalls++;
        if (onFocus != null) {
            onFocus.run();
        }
    }
}
