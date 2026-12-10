package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXStepperEvent;
import io.github.leewyatt.rxcontrols.internal.StepperAccess;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.RXStepTest.fx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for how {@link RXStepper} validates its steps: with a real
 * {@link RXValidator} whose lookup the test answers by hand, and with a step
 * validation the test drives directly. Covers waiting answers, newer
 * navigations replacing older ones, stopping at a step that no longer passes,
 * finishing, cancelling, and changes of the step list while waiting. Where the
 * focus goes is tested with the skin.
 */
public class RXStepperValidationTest {

    private final List<Form> forms = new ArrayList<>();

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @AfterEach
    public void disposeForms() throws InterruptedException {
        fx(() -> forms.forEach(Form::dispose));
    }

    // ==================== With a real validator ====================

    @Test
    public void nextOnAnInvalidStepStaysAndShowsItsErrors() throws Exception {
        fx(() -> {
            Form form = form("");
            RXStepper stepper = stepper(form.step(), new RXStep("Two"));
            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            assertTrue(form.name.isRevealed());
            assertTrue(StepperAccess.attemptedProperty(stepper.getSteps().get(0)).get());
            assertFalse(StepperAccess.passedProperty(stepper.getSteps().get(0)).get());
            assertEquals(RXValidationStatus.INVALID, form.validator.getStatus());
            assertFalse(stepper.getSteps().get(1).visited.get());
        });
    }

    @Test
    public void nextWaitsForTheAnswerAndTwoCallsMoveOneStep() throws Exception {
        Form[] form = new Form[1];
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            form[0] = form("abc");
            stepper[0] = stepper(form[0].step(), new RXStep("Two"), new RXStep("Three"));
            stepper[0].next();
            stepper[0].next();
            assertEquals(0, stepper[0].getCurrentIndex());
            assertTrue(stepper[0].isValidating());
            assertSame(stepper[0].getSteps().get(0), StepperAccess.validatingStepProperty(stepper[0]).get());
        });
        fx(() -> form[0].answerAll(true));
        fx(() -> {
            assertEquals(1, stepper[0].getCurrentIndex(), "one step, although next was called twice");
            assertFalse(stepper[0].isValidating());
            assertNull(StepperAccess.validatingStepProperty(stepper[0]).get());
        });
    }

    @Test
    public void anEditWhileNextWaitsKeepsTheStepperWhereItIs() throws Exception {
        Form[] form = new Form[1];
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            form[0] = form("abc");
            stepper[0] = stepper(form[0].step(), new RXStep("Two"));
            stepper[0].next();
            assertTrue(stepper[0].isValidating());
            form[0].text.set("abcd");
            assertFalse(stepper[0].isValidating(), "the edit ends the attempt at once");
        });
        fx(() -> form[0].answerAll(true));
        fx(() -> {
            assertEquals(0, stepper[0].getCurrentIndex());
            stepper[0].next();
        });
        fx(() -> form[0].answerAll(true));
        fx(() -> assertEquals(1, stepper[0].getCurrentIndex()));
    }

    @Test
    public void finishWaitsForTheLastAnswerAndFiresOnce() throws Exception {
        Form[] form = new Form[1];
        RXStepper[] stepper = new RXStepper[1];
        List<RXStepperEvent> events = new ArrayList<>();
        fx(() -> {
            form[0] = form("abc");
            stepper[0] = stepper(new RXStep("One"), form[0].step());
            stepper[0].setOnFinished(events::add);
            stepper[0].next();
            assertEquals(1, stepper[0].getCurrentIndex());
            stepper[0].finish();
            assertTrue(stepper[0].isValidating());
            assertTrue(events.isEmpty());
        });
        fx(() -> form[0].answerAll(true));
        fx(() -> {
            assertTrue(stepper[0].isFinished());
            assertEquals(1, events.size());
        });
    }

    // ==================== Stopping on the way forward ====================

    @Test
    public void aStepBeyondOneNeverVisitedIsLeftAlone() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            ManualStepValidation second = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), withValidation(second), new RXStep("Three"));
            stepper.goTo(2);
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(0, first.validateCalls, "nothing is validated");
            assertEquals(0, second.validateCalls);
            assertEquals(0, first.focusCalls);
        });
    }

    @Test
    public void theNextStepIsOutOfReachWhileTheCurrentOneDoesNotPass() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), new RXStep("Two"));
            first.setStatus(RXValidationStatus.INVALID);
            stepper.goTo(1);
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(0, first.validateCalls, "the header is locked; Next shows what is missing");
            first.setStatus(RXValidationStatus.UNVALIDATED);
            assertFalse(StepperAccess.canReach(stepper, 1), "an asynchronous rule not asked yet does not pass");
            first.setStatus(RXValidationStatus.VALID);
            stepper.goTo(1);
            assertEquals(1, stepper.getCurrentIndex());
        });
    }

    @Test
    public void goToOnAStepThatDoesNotPassBehavesLikeNext() throws Exception {
        fx(() -> {
            // The status passes, but the attempt is rejected, as an asynchronous answer may.
            ManualStepValidation first = new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED);
            RXStepper stepper = stepper(withValidation(first), new RXStep("Two"), new RXStep("Three"));
            stepper.goTo(1);
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, first.validateCalls);
            assertEquals(1, first.focusCalls);
            assertTrue(StepperAccess.attemptedProperty(stepper.getSteps().get(0)).get());
            assertFalse(stepper.getSteps().get(1).visited.get());
        });
    }

    @Test
    public void aFailureCountsLikeARejection() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation().answerAtOnce(RXValidationOutcome.FAILED);
            RXStepper stepper = stepper(withValidation(first), new RXStep("Two"));
            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, first.focusCalls);
        });
    }

    @Test
    public void aVisitedStepThatNoLongerPassesIsOutOfReachAgain() throws Exception {
        fx(() -> {
            ManualStepValidation second = new ManualStepValidation();
            RXStepper stepper = stepper(new RXStep("One"), withValidation(second), new RXStep("Three"));
            stepper.next();
            stepper.next();
            stepper.goTo(0);
            second.setStatus(RXValidationStatus.INVALID);
            stepper.goTo(2);
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, second.validateCalls);
            assertEquals(0, second.focusCalls);
        });
    }

    @Test
    public void aVisitedStepThatStopsPassingDuringTheWaitHoldsTheStepperUp() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            ManualStepValidation second = new ManualStepValidation();
            ManualStepValidation third = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), withValidation(second), withValidation(third));
            stepper.next();
            stepper.next();
            assertEquals(2, stepper.getCurrentIndex());

            stepper.goTo(0);
            first.waitForAnswer();
            stepper.goTo(2);
            second.setStatus(RXValidationStatus.INVALID);
            second.answerAtOnce(RXValidationOutcome.REJECTED);
            first.answer(RXValidationOutcome.PASSED);

            assertEquals(1, stepper.getCurrentIndex());
            assertEquals(2, second.validateCalls, "the step that stopped the way is shown again");
            assertEquals(1, second.focusCalls);
            assertEquals(0, third.validateCalls);
        });
    }

    @Test
    public void aStepThatPassesWhenTriedAgainKeepsTheStepperThere() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            ManualStepValidation second = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), withValidation(second), new RXStep("Three"));
            stepper.next();
            stepper.next();
            stepper.goTo(0);
            first.waitForAnswer();
            stepper.goTo(2);
            second.setStatus(RXValidationStatus.UNVALIDATED);
            first.answer(RXValidationOutcome.PASSED);
            assertEquals(1, stepper.getCurrentIndex(), "the stepper stops where it stopped");
            assertEquals(2, second.validateCalls);
            assertEquals(0, second.focusCalls);
            assertTrue(StepperAccess.passedProperty(stepper.getSteps().get(1)).get());
        });
    }

    @Test
    public void reachingTheTargetDoesNotTryItAgain() throws Exception {
        fx(() -> {
            ManualStepValidation third = new ManualStepValidation();
            RXStepper stepper = stepper(new RXStep("One"), new RXStep("Two"), withValidation(third),
                    new RXStep("Four"));
            stepper.next();
            stepper.next();
            stepper.next();
            assertEquals(3, stepper.getCurrentIndex());
            stepper.goTo(0);
            third.setStatus(RXValidationStatus.INVALID);
            int calls = third.validateCalls;
            stepper.goTo(2);
            assertEquals(2, stepper.getCurrentIndex());
            assertEquals(calls, third.validateCalls);
            assertEquals(0, third.focusCalls);
        });
    }

    // ==================== Finishing ====================

    @Test
    public void finishGoesBackToTheFirstStepThatDoesNotPass() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), new RXStep("Two"), new RXStep("Three"));
            List<RXStepperEvent> events = new ArrayList<>();
            stepper.setOnFinished(events::add);
            stepper.next();
            stepper.next();
            first.setStatus(RXValidationStatus.INVALID);
            first.answerAtOnce(RXValidationOutcome.REJECTED);
            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, first.focusCalls);
            assertFalse(stepper.isFinished());
            assertTrue(events.isEmpty());
        });
    }

    @Test
    public void finishValidatesEveryStepOnceWhenAllPass() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            ManualStepValidation second = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), withValidation(second));
            List<RXStepperEvent> events = new ArrayList<>();
            stepper.setOnFinished(events::add);
            stepper.finish();
            assertEquals(1, first.validateCalls);
            assertEquals(1, second.validateCalls);
            assertEquals(0, stepper.getCurrentIndex(), "the current step does not move");
            assertTrue(stepper.isFinished());
            assertEquals(1, events.size());
        });
    }

    @Test
    public void theLastLookCatchesAnEarlierStepThatChangedMeanwhile() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            ManualStepValidation second = new ManualStepValidation();
            RXStepper stepper = stepper(withValidation(first), withValidation(second));
            stepper.next();
            second.waitForAnswer();
            stepper.finish();
            assertTrue(stepper.isValidating());

            first.setStatus(RXValidationStatus.INVALID);
            first.answerAtOnce(RXValidationOutcome.REJECTED);
            second.answer(RXValidationOutcome.PASSED);

            assertFalse(stepper.isFinished());
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, first.focusCalls);
        });
    }

    @Test
    public void notLinearFinishStillValidatesEveryStep() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED);
            RXStepper stepper = stepper(withValidation(first), new RXStep("Two"), new RXStep("Three"));
            stepper.setLinear(false);
            stepper.goTo(2);
            assertEquals(0, first.validateCalls);
            stepper.finish();
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, first.validateCalls);
            assertFalse(stepper.isFinished());
        });
    }

    // ==================== Waiting ====================

    @Test
    public void anAnswerGivenAtOnceNeverSetsValidating() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(withValidation(new ManualStepValidation()),
                    withValidation(new ManualStepValidation()));
            List<Boolean> changes = new ArrayList<>();
            stepper.validatingProperty().addListener((obs, old, value) -> changes.add(value));
            stepper.next();
            stepper.finish();
            assertTrue(stepper.isFinished());
            assertTrue(changes.isEmpty());
        });
    }

    @Test
    public void cancelValidationWhileFinishWaitsFiresNothing() throws Exception {
        fx(() -> {
            ManualStepValidation second = new ManualStepValidation().waitForAnswer();
            RXStepper stepper = stepper(new RXStep("One"), withValidation(second));
            List<RXStepperEvent> events = new ArrayList<>();
            stepper.setOnFinished(events::add);
            stepper.finish();
            assertTrue(stepper.isValidating());

            stepper.cancelValidation();
            assertFalse(stepper.isValidating());
            assertEquals(1, second.cancelCalls);
            assertFalse(second.isWaiting(), "the contract reported SUPERSEDED");
            assertTrue(events.isEmpty());
            assertEquals(0, stepper.getCurrentIndex());
        });
    }

    @Test
    public void anAnswerForAnOlderNavigationIsIgnored() throws Exception {
        fx(() -> {
            ManualStepValidation second = new ManualStepValidation().cancelReports(false);
            RXStepper stepper = stepper(new RXStep("One"), withValidation(second), new RXStep("Three"));
            stepper.next();
            second.waitForAnswer();
            stepper.next();
            Consumer<RXValidationOutcome> late = second.waitingCallback();

            stepper.previous();
            assertEquals(0, stepper.getCurrentIndex());
            assertFalse(stepper.isValidating());
            assertEquals(1, second.cancelCalls);

            late.accept(RXValidationOutcome.PASSED);
            assertEquals(0, stepper.getCurrentIndex());
            assertFalse(StepperAccess.passedProperty(stepper.getSteps().get(1)).get());
        });
    }

    @Test
    public void aChangeOfTheStepListCancelsTheWaitingValidation() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation().waitForAnswer().cancelReports(false);
            RXStepper stepper = stepper(withValidation(first), new RXStep("Two"));
            stepper.next();
            Consumer<RXValidationOutcome> late = first.waitingCallback();
            stepper.getSteps().add(new RXStep("Three"));
            assertFalse(stepper.isValidating());
            assertEquals(1, first.cancelCalls);
            late.accept(RXValidationOutcome.PASSED);
            assertEquals(0, stepper.getCurrentIndex());
        });
    }

    @Test
    public void resetCancelsTheWaitingValidationAndResetsEveryStep() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            ManualStepValidation second = new ManualStepValidation().waitForAnswer();
            RXStepper stepper = stepper(withValidation(first), withValidation(second));
            stepper.next();
            stepper.next();
            assertTrue(stepper.isValidating());
            stepper.reset();
            assertFalse(stepper.isValidating());
            assertEquals(1, second.cancelCalls);
            assertEquals(1, first.resetCalls);
            assertEquals(1, second.resetCalls);
            assertEquals(0, stepper.getCurrentIndex());
        });
    }

    // ==================== Another engine ====================

    @Test
    public void aStepBackedByAnotherEngineUsesTheSameNavigation() throws Exception {
        fx(() -> {
            TextField name = new TextField();
            RXStep.Validation required = new RXStep.Validation() {
                private final ReadOnlyObjectWrapper<RXValidationStatus> status =
                        new ReadOnlyObjectWrapper<>(RXValidationStatus.UNVALIDATED);

                @Override
                public void validate(Consumer<RXValidationOutcome> onDone) {
                    boolean ok = !name.getText().isBlank();
                    status.set(ok ? RXValidationStatus.VALID : RXValidationStatus.INVALID);
                    onDone.accept(ok ? RXValidationOutcome.PASSED : RXValidationOutcome.REJECTED);
                }

                @Override
                public void cancel() {
                }

                @Override
                public ReadOnlyObjectProperty<RXValidationStatus> statusProperty() {
                    return status.getReadOnlyProperty();
                }
            };
            RXStepper stepper = stepper(withValidation(required), new RXStep("Two"));
            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            name.setText("x");
            stepper.next();
            assertEquals(1, stepper.getCurrentIndex());
        });
    }

    // ==================== Helpers ====================

    private static RXStepper stepper(RXStep... steps) {
        return new RXStepper(steps);
    }

    private static RXStep withValidation(RXStep.Validation validation) {
        RXStep step = new RXStep("Validated");
        step.setValidation(validation);
        return step;
    }

    private Form form(String initial) {
        Form form = new Form(initial);
        forms.add(form);
        return form;
    }

    /** One text input with a required rule and a lookup that runs only when the step is validated. */
    private static final class Form {

        final StringProperty text;
        final RXValidator validator = new RXValidator();
        final RXValueCheck<String> name;
        final RXValidationFeedback feedback;
        private final List<CompletableFuture<Boolean>> lookups = new ArrayList<>();

        Form(String initial) {
            text = new SimpleStringProperty(initial);
            TextField field = new TextField();
            new Scene(new VBox(field));
            name = validator.check(text)
                    .rule(value -> !value.isEmpty(), "Required")
                    .asyncRule(value -> {
                        CompletableFuture<Boolean> lookup = new CompletableFuture<>();
                        lookups.add(lookup);
                        return lookup;
                    }, free -> null)
                    .asyncOnDemand();
            feedback = new RXValidationFeedback().show(name, field);
        }

        RXStep step() {
            RXStep step = new RXStep("Account");
            step.setValidation(RXStep.Validation.of(validator, feedback));
            return step;
        }

        void answerAll(boolean free) {
            for (CompletableFuture<Boolean> lookup : List.copyOf(lookups)) {
                lookup.complete(free);
            }
        }

        void dispose() {
            feedback.dispose();
            validator.dispose();
        }
    }
}
