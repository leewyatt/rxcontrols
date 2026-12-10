package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXStep}: its defaults, the styleable members, the owner
 * back-pointer, and the {@link RXStep.Validation#of} adapter forwarding every
 * call to its validator and feedback.
 */
public class RXStepTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    public void defaults() throws Exception {
        fx(() -> {
            RXStep step = new RXStep();
            assertNull(step.getTitle());
            assertNull(step.getDescription());
            assertFalse(step.isOptional());
            assertNull(step.getGraphic());
            assertNull(step.getContent());
            assertNull(step.getValidation());
            assertNull(step.getStepper());
            assertEquals(List.of("step"), step.getStyleClass());
            assertEquals("RXStep", step.getTypeSelector());
            assertNull(step.getStyleableParent());
            assertNull(step.getId());
            assertNull(step.getStyle());
            assertTrue(step.getCssMetaData().isEmpty());
            assertTrue(step.getPseudoClassStates().isEmpty());
            assertTrue(step.passesNow(), "a step without validation always passes");
        });
    }

    @Test
    public void constructorsSetTitleAndContent() throws Exception {
        fx(() -> {
            Label content = new Label("Form");
            RXStep step = new RXStep("Account", content);
            assertEquals("Account", step.getTitle());
            assertSame(content, step.getContent());
            assertEquals("Profile", new RXStep("Profile").getTitle());
        });
    }

    @Test
    public void theOwningStepperIsTheStyleableParent() throws Exception {
        fx(() -> {
            RXStep step = new RXStep("One");
            RXStepper stepper = new RXStepper(step);
            assertSame(stepper, step.getStepper());
            assertSame(stepper, step.getStyleableParent());
            stepper.getSteps().clear();
            assertNull(step.getStepper());
        });
    }

    @Test
    public void passesNowFollowsTheStatus() throws Exception {
        fx(() -> {
            ManualStepValidation validation = new ManualStepValidation();
            RXStep step = new RXStep("One");
            step.setValidation(validation);
            for (RXValidationStatus status : RXValidationStatus.values()) {
                validation.setStatus(status);
                assertEquals(status.passes(), step.passesNow(), status.name());
            }
            validation.setStatus(null);
            assertFalse(step.passesNow(), "a missing status does not pass");
        });
    }

    // ==================== Validation.of ====================

    @Test
    public void ofRejectsNullArguments() throws Exception {
        fx(() -> {
            RXValidator validator = new RXValidator();
            RXValidationFeedback feedback = new RXValidationFeedback();
            assertThrows(NullPointerException.class, () -> RXStep.Validation.of(null, feedback));
            assertThrows(NullPointerException.class, () -> RXStep.Validation.of(validator, null));
            feedback.dispose();
            validator.dispose();
        });
    }

    @Test
    public void ofForwardsValidateStatusResetAndFocus() throws Exception {
        fx(() -> {
            StringProperty name = new SimpleStringProperty("");
            RXValidator validator = new RXValidator();
            RXValueCheck<String> check = validator.check(name).rule(text -> !text.isEmpty(), "Required");
            TextField field = new TextField();
            TextField other = new TextField();
            Scene scene = new Scene(new VBox(other, field));
            RXValidationFeedback feedback = new RXValidationFeedback().show(check, field);
            RXStep.Validation validation = RXStep.Validation.of(validator, feedback);

            assertSame(validator.statusProperty(), validation.statusProperty());

            List<RXValidationOutcome> outcomes = new ArrayList<>();
            validation.validate(outcomes::add);
            assertEquals(List.of(RXValidationOutcome.REJECTED), outcomes, "reported before validate returns");
            assertTrue(check.isRevealed());

            other.requestFocus();
            validation.focusFirstBlocking();
            assertSame(field, scene.getFocusOwner());

            validation.reset();
            assertFalse(check.isRevealed(), "reset hides the messages again");

            name.set("abc");
            outcomes.clear();
            validation.validate(outcomes::add);
            assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);

            feedback.dispose();
            validator.dispose();
        });
    }

    @Test
    public void ofForwardsCancel() throws Exception {
        CompletableFuture<Boolean> lookup = new CompletableFuture<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        fx(() -> {
            StringProperty name = new SimpleStringProperty("abc");
            validator.set(new RXValidator());
            validator.get().check(name).asyncRule(value -> lookup, free -> null).asyncOnDemand();
            RXValidationFeedback feedback = new RXValidationFeedback();
            RXStep.Validation validation = RXStep.Validation.of(validator.get(), feedback);
            validation.validate(outcomes::add);
            assertTrue(outcomes.isEmpty(), "the lookup has not answered");
            assertTrue(validator.get().isValidating());
            validation.cancel();
            assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
            assertFalse(validator.get().isValidating());
            feedback.dispose();
        });
        lookup.complete(true);
        fx(() -> {
            assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes, "a late answer is not reported again");
            validator.get().dispose();
        });
    }

    // ==================== Helpers ====================

    static void fx(Runnable body) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX thread did not run the test body");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
