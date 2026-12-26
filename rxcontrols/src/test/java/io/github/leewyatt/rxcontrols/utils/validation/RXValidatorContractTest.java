package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The contracts of the synchronous core under interference: inputs changed
 * from rules and listeners, validation from callbacks, bound properties,
 * rules that throw, outside verdicts, groups in groups and disposal. The
 * JavaFX toolkit is never started in this class.
 */
class RXValidatorContractTest {

    private static final String REQUIRED = "Required";

    @AfterAll
    static void theToolkitWasNeverStarted() {
        assertThrows(IllegalStateException.class, () -> Platform.runLater(() -> {
        }));
    }

    private static List<String> texts(List<RXValidationMessage> messages) {
        return RXValidatorSyncTest.texts(messages);
    }

    // ==================== Inputs changed from rules and listeners ====================

    @Test
    void aRuleThatChangesItsInputIsRunAgainOnTheNewInput() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("");
        List<String> seen = new ArrayList<>();
        RXValueCheck<String> check = group.check(name).rule(text -> {
            seen.add(text);
            if (!text.equals(text.strip())) {
                name.set(text.strip());
            }
            return text.isEmpty() ? RXValidationMessage.error(REQUIRED) : null;
        });
        assertEquals(RXValidationStatus.INVALID, check.getStatus());

        name.set("  ");

        assertEquals("", name.get());
        assertEquals(RXValidationStatus.INVALID, check.getStatus(), "the result belongs to the stripped input");
        assertEquals(List.of(REQUIRED), texts(check.getMessages()));
        assertEquals(List.of("", "  ", ""), seen);
    }

    @Test
    void aListenerThatChangesTheInputLeavesTheNewerResultAndEveryStateAgrees() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("");
        RXValueCheck<String> check = group.check(name).errorIf(String::isEmpty, REQUIRED);
        List<String> mismatches = new ArrayList<>();
        check.statusProperty().addListener((observable, before, now) -> {
            if ((now == RXValidationStatus.INVALID) != !check.getMessages().isEmpty()) {
                mismatches.add(now + " with " + check.getMessages());
            }
            if (now == RXValidationStatus.INVALID) {
                name.set("filled in by a listener");
            }
        });
        check.messagesProperty().addListener((observable, before, now) -> {
            if ((check.getStatus() == RXValidationStatus.INVALID) != !now.isEmpty()) {
                mismatches.add(check.getStatus() + " with " + now);
            }
        });

        name.set("x");
        name.set("");

        assertEquals("filled in by a listener", name.get());
        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertEquals(List.of(), check.getMessages());
        assertEquals(RXValidationStatus.VALID, group.getStatus());
        assertEquals(List.of(), mismatches);
    }

    @Test
    void aCallbackMayChangeAnInputOrValidateAgain() {
        SignUpForm form = new SignUpForm();
        RXValidator validator = new RXValidator();
        form.install(validator);
        List<RXValidationOutcome> outcomes = new ArrayList<>();

        validator.validate(outcome -> {
            outcomes.add(outcome);
            form.username.set("abc");
            form.fillAllButUsername();
            validator.validate(outcomes::add);
        });

        assertEquals(List.of(RXValidationOutcome.REJECTED, RXValidationOutcome.PASSED), outcomes);
        assertEquals(RXValidationStatus.VALID, validator.getStatus());
        assertFalse(validator.isValidating());
    }

    @Test
    void aListenerMayValidateTheGroupWhileACheckPublishes() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("");
        RXValueCheck<String> check = group.check(name).errorIf(String::isEmpty, REQUIRED);
        List<Boolean> answers = new ArrayList<>();
        check.statusProperty().addListener((observable, before, now) -> answers.add(group.validate()));

        name.set("x");
        name.set("");

        assertEquals(List.of(true, false), answers);
        assertTrue(check.isRevealed());
    }

    @Test
    void validateFromAStatusListenerCountsTheCheckThatLearnsOfTheChangeLater() {
        // Pickup needs a store, delivery an address. The store check reads the
        // choice through a binding registered first, so it learns of a change
        // first, and the group passes for a moment.
        BooleanProperty delivery = new SimpleBooleanProperty(false);
        RXValidator group = new RXValidator();
        RXCheck store = group.check(new SimpleStringProperty(""))
                .errorIf(String::isBlank, "Choose a store")
                .when(delivery.not());
        RXCheck address = group.check(new SimpleStringProperty(""))
                .errorIf(String::isBlank, "Enter an address")
                .when(delivery);
        // Both fields are on screen.
        store.getStatus();
        address.getStatus();
        List<Boolean> answers = new ArrayList<>();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.statusProperty().addListener((observable, before, now) -> {
            if (now == RXValidationStatus.VALID) {
                answers.add(group.validate());
                group.validate(outcomes::add);
            }
        });

        delivery.set(true);

        assertEquals(List.of(false), answers, "the address check is brought up to date and counts");
        assertEquals(List.of(RXValidationOutcome.REJECTED), outcomes);
        assertEquals(RXValidationStatus.INVALID, group.getStatus());
    }

    // ==================== Bound and lazy inputs ====================

    @Test
    void aBoundInputAndABindingNobodyReadsAreFollowed() {
        RXValidator group = new RXValidator();
        StringProperty source = new SimpleStringProperty("");
        StringProperty bound = new SimpleStringProperty();
        bound.bind(source);
        StringBinding upper = Bindings.createStringBinding(() -> source.get().toUpperCase(), source);
        RXValueCheck<String> onBound = group.check(bound).errorIf(String::isEmpty, REQUIRED);
        RXValueCheck<String> onBinding = group.check(upper).errorIf(text -> text.equals("X"), "No X");
        assertEquals(RXValidationStatus.INVALID, onBound.getStatus());
        assertEquals(RXValidationStatus.VALID, onBinding.getStatus());

        source.set("x");
        assertEquals(RXValidationStatus.VALID, onBound.getStatus());
        assertEquals(RXValidationStatus.INVALID, onBinding.getStatus());
        source.set("y");
        source.set("x");
        assertEquals(RXValidationStatus.INVALID, onBinding.getStatus(),
                "a binding reports its next change only after it was read; the check reads it every time");
    }

    @Test
    void validateAndResetLeaveABoundRevealedAlone() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("");
        RXValueCheck<String> check = group.check(name).errorIf(String::isEmpty, REQUIRED);
        BooleanProperty showErrors = new SimpleBooleanProperty(false);
        check.revealedProperty().bind(showErrors);

        assertFalse(group.validate());
        assertFalse(check.isRevealed());
        assertEquals(List.of(), check.getVisibleMessages());

        showErrors.set(true);
        assertEquals(List.of(REQUIRED), texts(check.getVisibleMessages()));
        group.reset();
        check.setRevealed(false);
        assertTrue(check.isRevealed());
    }

    @Test
    void validateRunsTheRulesAgainForAnInputThatWasNotDeclared() {
        RXValidator group = new RXValidator();
        StringProperty declared = new SimpleStringProperty("a");
        StringProperty undeclared = new SimpleStringProperty("a");
        RXCheck same = group.check(declared)
                .rule(() -> declared.get().equals(undeclared.get()) ? null : RXValidationMessage.error("Differ"));
        assertEquals(RXValidationStatus.VALID, same.getStatus());

        undeclared.set("b");
        assertEquals(RXValidationStatus.VALID, same.getStatus(), "nothing told the check");

        assertFalse(group.validate());
        assertEquals(RXValidationStatus.INVALID, same.getStatus());
    }

    // ==================== Rules that throw ====================

    @Test
    void aRuleThatThrowsMakesTheCheckFailedUntilItStopsThrowing() {
        RXValidator group = new RXValidator();
        StringProperty number = new SimpleStringProperty("x");
        RXValueCheck<String> check = group.check(number)
                .errorIf(text -> Integer.parseInt(text) <= 0, "Positive")
                .describeFailure(error -> RXValidationMessage.error("Could not read the number"));

        assertEquals(RXValidationStatus.FAILED, check.getStatus());
        assertInstanceOf(NumberFormatException.class, check.getFailure());
        assertEquals(List.of("Could not read the number"), texts(check.getMessages()));
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.validate(outcomes::add);
        assertEquals(List.of(RXValidationOutcome.FAILED), outcomes);
        assertSame(check, group.firstBlockingCheck());

        number.set("5");
        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertNull(check.getFailure());
    }

    @Test
    void anErrorFoundBeforeARuleThrowsKeepsTheCheckInvalid() {
        RXValidator group = new RXValidator();
        StringProperty number = new SimpleStringProperty("");
        RXValueCheck<String> check = group.check(number)
                .reportAll()
                .errorIf(String::isEmpty, REQUIRED)
                .errorIf(text -> Integer.parseInt(text) <= 0, "Positive");

        assertEquals(RXValidationStatus.INVALID, check.getStatus());
        assertEquals(List.of(REQUIRED), texts(check.getMessages()));
        assertNull(check.getFailure());
    }

    // ==================== Configuration after the first read ====================

    @Test
    void aRuleAddedAfterTheCheckWasReadCountsAtOnce() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("abcd");
        RXValueCheck<String> check = group.check(name).errorIf(String::isEmpty, REQUIRED);
        assertEquals(RXValidationStatus.VALID, group.getStatus());

        check.errorIf(text -> text.length() > 3, "Too long");
        assertEquals(RXValidationStatus.INVALID, group.getStatus());

        RXValueCheck<String> late = group.check(new SimpleStringProperty("")).errorIf(text -> true, "Never");
        assertEquals(RXValidationStatus.INVALID, late.getStatus());
    }

    // ==================== Outside verdicts ====================

    @Test
    void aRejectionLastsUntilTheInputChanges() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("abc");
        RXValueCheck<String> check = group.check(name).errorIf(String::isEmpty, REQUIRED);
        assertTrue(group.validate());

        check.reject(RXValidationMessage.error("Taken on the server").withCode("taken"));

        assertEquals(RXValidationStatus.INVALID, check.getStatus());
        assertEquals("taken", check.getMessages().get(0).code());
        assertFalse(group.validate());
        assertSame(check, group.firstBlockingCheck());

        name.set("abd");
        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertEquals(List.of(), check.getMessages());
    }

    @Test
    void aWarningFromOutsideIsAddedAndAnInapplicableCheckIgnoresAVerdict() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("abc");
        BooleanProperty applies = new SimpleBooleanProperty(true);
        RXValueCheck<String> check = group.check(name).when(applies).errorIf(String::isEmpty, REQUIRED);

        check.reject(RXValidationMessage.warning("Similar to an existing name"));
        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertEquals(List.of("Similar to an existing name"), texts(check.getMessages()));

        applies.set(false);
        check.reject(RXValidationMessage.error("Taken"));
        assertEquals(RXValidationStatus.NOT_APPLICABLE, check.getStatus());
        assertEquals(List.of(), check.getMessages());
    }

    // ==================== Groups in groups ====================

    @Test
    void includeRejectsCyclesAndDuplicatesAndCountsAGroupReachedTwiceOnce() {
        RXValidator whole = new RXValidator();
        RXValidator left = new RXValidator();
        RXValidator right = new RXValidator();
        RXValidator shared = new RXValidator();
        RXValueCheck<String> check = shared.check(new SimpleStringProperty("")).errorIf(text -> true, "Never");
        left.include(shared);
        right.include(shared);
        whole.include(left).include(right);

        assertEquals(List.of(check), whole.getChecks());
        assertThrows(IllegalArgumentException.class, () -> whole.include(whole));
        assertThrows(IllegalArgumentException.class, () -> whole.include(left));
        assertThrows(IllegalArgumentException.class, () -> shared.include(whole));
        assertEquals(RXValidationStatus.INVALID, whole.getStatus());
    }

    @Test
    void aChangeInAnIncludedGroupUpdatesTheWholeAndItsChecksComeInOrder() {
        SignUpForm form = new SignUpForm();
        RXValidator step1 = new RXValidator();
        form.install(step1);
        RXValidator step2 = new RXValidator();
        RXValueCheck<String> guardian = step2.check(form.guardian)
                .when(form.guardianRequired)
                .errorIf(String::isBlank, SignUpForm.GUARDIAN_REQUIRED);
        RXValidator whole = new RXValidator().include(step1).include(step2);
        form.username.set("abc");
        form.fillAllButUsername();
        assertEquals(RXValidationStatus.VALID, whole.getStatus());

        form.ageText.set("12");

        assertEquals(RXValidationStatus.INVALID, whole.getStatus());
        assertEquals(RXValidationStatus.VALID, step1.getStatus());
        assertSame(guardian, whole.firstBlockingCheck());
        assertEquals(5, whole.getChecks().size());
        assertSame(form.usernameCheck, whole.getChecks().get(0));
    }

    @Test
    void disposingAnIncludedGroupTakesItOutOfTheWhole() {
        RXValidator whole = new RXValidator();
        RXValidator part = new RXValidator();
        part.check(new SimpleStringProperty("")).errorIf(text -> true, "Never");
        whole.include(part);
        assertEquals(RXValidationStatus.INVALID, whole.getStatus());

        part.dispose();

        assertEquals(RXValidationStatus.VALID, whole.getStatus());
        assertEquals(List.of(), whole.getChecks());
    }

    // ==================== Disposal ====================

    @Test
    void aDisposedGroupDoesNothingAndEndsAnAttemptAtOnce() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("");
        RXValueCheck<String> check = group.check(name).errorIf(String::isEmpty, REQUIRED);
        assertFalse(group.validate());

        group.dispose();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.validate(outcomes::add);
        group.reset();
        name.set("x");

        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
        assertTrue(check.isRevealed(), "reset after dispose does nothing");
        assertEquals(RXValidationStatus.INVALID, check.getStatus(), "the check no longer follows its input");
        assertFalse(group.validate());
    }

    @Test
    void aDisposedGroupCanBeCollectedWhileTheModelLives() throws InterruptedException {
        StringProperty name = new SimpleStringProperty("");
        RXValidator group = new RXValidator();
        group.check(name).errorIf(String::isEmpty, REQUIRED);
        group.validate();
        WeakReference<RXValidator> reference = new WeakReference<>(group);

        group.dispose();
        group = null;

        for (int i = 0; i < 50 && reference.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(reference.get(), "the model must not keep a disposed group alive");
        name.set("still usable");
    }
}
