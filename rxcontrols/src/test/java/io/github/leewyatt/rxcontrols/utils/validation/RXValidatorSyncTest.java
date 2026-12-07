package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Forms with synchronous rules only, on the account rules of a sign-up form.
 * The JavaFX toolkit is never started in this class.
 */
class RXValidatorSyncTest {

    private SignUpForm form;
    private RXValidator validator;

    @BeforeEach
    void setUp() {
        validator = new RXValidator();
        form = new SignUpForm().install(validator);
    }

    @AfterAll
    static void theToolkitWasNeverStarted() {
        assertThrows(IllegalStateException.class, () -> Platform.runLater(() -> {
        }), "a form with synchronous rules only must not need the JavaFX toolkit");
    }

    static List<String> texts(List<RXValidationMessage> messages) {
        return messages.stream().map(RXValidationMessage::text).toList();
    }

    @Test
    void anUntouchedFormIsInvalidButShowsNothingUntilItIsValidated() {
        assertEquals(RXValidationStatus.INVALID, validator.getStatus());
        assertEquals(List.of(SignUpForm.USERNAME_REQUIRED), texts(form.usernameCheck.getMessages()));
        assertEquals(List.of(), form.usernameCheck.getVisibleMessages());

        assertFalse(validator.validate());

        assertEquals(List.of(SignUpForm.USERNAME_REQUIRED), texts(form.usernameCheck.getVisibleMessages()));
        assertEquals(List.of(SignUpForm.PASSWORD_REQUIRED), texts(form.passwordCheck.getVisibleMessages()));
        assertEquals(List.of(SignUpForm.AGE_REQUIRED), texts(form.ageCheck.getVisibleMessages()));
    }

    @Test
    void aCheckReportsItsFirstErrorOnlyAndReportAllReportsTheWholeChecklist() {
        form.username.set("a b c d");
        assertEquals(List.of(SignUpForm.USERNAME_LENGTH), texts(form.usernameCheck.getMessages()));

        form.username.set("a b");
        assertEquals(List.of(SignUpForm.USERNAME_FORMAT), texts(form.usernameCheck.getMessages()));

        form.password.set("abc");
        assertEquals(List.of(SignUpForm.PASSWORD_LENGTH, SignUpForm.PASSWORD_DIGIT, SignUpForm.PASSWORD_SYMBOL),
                texts(form.passwordCheck.getMessages()));
    }

    @Test
    void lengthCountsCodePointsAndThePasswordIsNotTrimmed() {
        // Three characters, six chars: each emoji is a surrogate pair.
        form.username.set("😀😀😀");
        assertEquals(List.of(SignUpForm.USERNAME_FORMAT), texts(form.usernameCheck.getMessages()));

        form.password.set("        ");
        assertEquals(List.of(SignUpForm.PASSWORD_LETTER, SignUpForm.PASSWORD_DIGIT, SignUpForm.PASSWORD_SYMBOL),
                texts(form.passwordCheck.getMessages()));

        form.password.set(" Pa5s w! ");
        assertEquals(RXValidationStatus.VALID, form.passwordCheck.getStatus());
    }

    @Test
    void aCheckOverTwoInputsRunsAgainWhenEitherChangesAndReportsOnItself() {
        form.password.set("Passw0rd!");
        form.confirm.set("Passw0rd!");
        assertEquals(RXValidationStatus.VALID, form.confirmCheck.getStatus());

        form.password.set("Passw0rd!!");

        assertEquals(List.of(SignUpForm.CONFIRM_MISMATCH), texts(form.confirmCheck.getMessages()));
        assertEquals(RXValidationStatus.VALID, form.passwordCheck.getStatus());
    }

    @Test
    void anAgeThatIsNotANumberIsADifferentErrorFromAMissingAge() {
        assertEquals(List.of(SignUpForm.AGE_REQUIRED), texts(form.ageCheck.getMessages()));
        form.ageText.set("12a");
        assertEquals(List.of(SignUpForm.AGE_NOT_A_NUMBER), texts(form.ageCheck.getMessages()));
        form.ageText.set(" 12 ");
        assertEquals(RXValidationStatus.VALID, form.ageCheck.getStatus());
    }

    @Test
    void aCheckThatStopsApplyingDropsItsErrorAtOnce() {
        RXValidator profile = new RXValidator();
        RXValueCheck<String> guardian = profile.check(form.guardian)
                .when(form.guardianRequired)
                .rule(text -> !text.isBlank(), SignUpForm.GUARDIAN_REQUIRED);

        form.ageText.set("12");
        assertFalse(profile.validate());
        assertEquals(List.of(SignUpForm.GUARDIAN_REQUIRED), texts(guardian.getVisibleMessages()));

        form.ageText.set("30");

        assertEquals(RXValidationStatus.NOT_APPLICABLE, guardian.getStatus());
        assertEquals(List.of(), guardian.getVisibleMessages());
        assertEquals(RXValidationStatus.VALID, profile.getStatus());
        assertTrue(profile.validate());

        form.ageText.set("12");
        assertEquals(RXValidationStatus.INVALID, guardian.getStatus());
    }

    @Test
    void validatePassesOnlyWhenEveryCheckPassesAndPointsAtTheFirstBlockingCheck() {
        form.fillAllButUsername();
        form.confirm.set("different");
        form.ageText.set("");

        assertFalse(validator.validate());
        assertSame(form.usernameCheck, validator.firstBlockingCheck());

        RXValidator single = new RXValidator();
        StringProperty name = new SimpleStringProperty("");
        RXValueCheck<String> required = single.check(name).rule(text -> !text.isBlank(), "Required");
        assertFalse(single.validate());
        assertSame(required, single.firstBlockingCheck());
        name.set("x");
        assertTrue(single.validate());
        assertNull(single.firstBlockingCheck());
    }

    @Test
    void aWarningIsShownButDoesNotBlock() {
        RXValidator group = new RXValidator();
        StringProperty password = new SimpleStringProperty("Passw0rd!");
        RXValueCheck<String> strength = group.check(password)
                .rule(text -> text.length() >= 12 ? null : RXValidationMessage.warning("Longer is safer"));

        assertTrue(group.validate());
        assertEquals(RXValidationStatus.VALID, strength.getStatus());
        assertEquals(List.of("Longer is safer"), texts(strength.getVisibleMessages()));
    }

    @Test
    void resetHidesTheMessagesAgainAndDisposeStopsObserving() {
        assertFalse(validator.validate());
        assertFalse(form.ageCheck.getVisibleMessages().isEmpty());

        validator.reset();
        assertEquals(List.of(), form.ageCheck.getVisibleMessages());
        assertEquals(RXValidationStatus.INVALID, form.ageCheck.getStatus());

        validator.dispose();
        form.ageText.set("30");
        assertEquals(RXValidationStatus.INVALID, form.ageCheck.getStatus());
        assertFalse(validator.validate());
    }

    @Test
    void anAttemptOfASynchronousFormEndsBeforeValidateReturns() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();

        validator.validate(outcomes::add);
        assertEquals(List.of(RXValidationOutcome.REJECTED), outcomes);
        assertFalse(validator.isValidating());

        form.username.set("abc");
        form.fillAllButUsername();
        validator.validate(outcomes::add);
        assertEquals(List.of(RXValidationOutcome.REJECTED, RXValidationOutcome.PASSED), outcomes);
    }

    @Test
    void aMessageCarriesAnOptionalCode() {
        RXValidator group = new RXValidator();
        StringProperty name = new SimpleStringProperty("bob");
        RXValueCheck<String> check = group.check(name)
                .rule(text -> "bob".equals(text) ? RXValidationMessage.error("Taken").withCode("taken") : null);

        RXValidationMessage message = check.getMessages().get(0);
        assertEquals("taken", message.code());
        assertEquals("Taken", message.text());
        assertTrue(message.isError());
        assertNull(RXValidationMessage.warning("x").code());
    }
}
