package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The six asynchronous situations of a form with a remote user name lookup,
 * replayed with a clock and a lookup service the test controls. "Next" is
 * {@link RXValidator#validate(java.util.function.Consumer)}; a navigation is
 * recorded with the user name it went on with.
 */
class RXValidatorAsyncScenariosTest {

    private static final long DELAY = (long) RXCheck.DEFAULT_ASYNC_DELAY.toMillis();

    private final ManualClock clock = new ManualClock();
    private final FakeUsernameService service = new FakeUsernameService();
    private final SignUpForm form = new SignUpForm();
    private final List<RXValidationOutcome> outcomes = new ArrayList<>();
    private final List<String> navigations = new ArrayList<>();
    private RXValidator step1;

    @BeforeEach
    void setUp() {
        step1 = new RXValidator(clock);
        form.install(step1, service);
        form.fillAllButUsername();
        // A view that shows the checks reads them; that is what starts the rules.
        step1.getStatus();
    }

    private void clickNext() {
        step1.validate(outcome -> {
            outcomes.add(outcome);
            if (outcome == RXValidationOutcome.PASSED) {
                navigations.add(form.username.get());
            }
        });
    }

    private void answer(int request, boolean free) {
        service.request(request).answer(free);
        clock.runQueued();
    }

    private void typeAndVerify(String username) {
        form.username.set(username);
        clock.advance(DELAY);
        answer(service.requests().size() - 1, true);
        assertEquals(RXValidationStatus.VALID, form.usernameCheck.getStatus());
    }

    private static List<String> texts(List<RXValidationMessage> messages) {
        return RXValidatorSyncTest.texts(messages);
    }

    // ==================== 1. A passed, changed to B, Next inside the quiet period ====================

    @Test
    void s1_nextInsideTheQuietPeriodChecksTheNewNameAtOnceAndGoesOnOnlyWithIt() {
        typeAndVerify("abc");

        form.username.set("abd");
        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus());
        assertEquals(RXValidationStatus.PENDING, step1.getStatus());
        assertEquals(List.of("abc"), service.requestedNames(), "still inside the quiet period");

        clickNext();

        assertEquals(List.of("abc", "abd"), service.requestedNames(), "Next does not wait for the quiet period");
        assertEquals(List.of(), navigations);
        assertTrue(step1.isValidating());

        clock.advance(DELAY);
        assertEquals(2, service.requests().size(), "the quiet-period timer was stopped");

        answer(1, true);

        assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);
        assertEquals(List.of("abd"), navigations);
        assertFalse(step1.isValidating());
    }

    @Test
    void s1_aTakenNameRejectsTheAttemptAndShowsTheReason() {
        typeAndVerify("abc");
        form.username.set("abd");
        clickNext();

        answer(1, false);

        assertEquals(List.of(RXValidationOutcome.REJECTED), outcomes);
        assertEquals(List.of(), navigations);
        assertEquals(List.of(SignUpForm.USERNAME_TAKEN), texts(form.usernameCheck.getVisibleMessages()));
        assertSame(form.usernameCheck, step1.firstBlockingCheck());
    }

    // ==================== 2. A late answer for A after the change to B ====================

    @Test
    void s2_theRequestForTheOldNameIsCancelledWhenTheNameChanges() {
        form.username.set("abc");
        clock.advance(DELAY);

        form.username.set("abd");

        assertTrue(service.request(0).cancelled());
    }

    @Test
    void s2_anAnswerForTheOldNameThatCouldNotBeCancelledIsDropped() {
        service.setCancellable(false);
        form.username.set("abc");
        clock.advance(DELAY);
        form.username.set("abd");
        assertTrue(service.request(0).cancelRequested());
        assertFalse(service.request(0).cancelled());

        answer(0, true);

        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus(), "abd has no answer yet");
        clickNext();
        assertEquals(List.of("abc", "abd"), service.requestedNames());
        assertEquals(List.of(), navigations);
    }

    @Test
    void s2_anAnswerAlreadyQueuedForTheFxThreadIsDroppedWhenItIsDelivered() {
        service.setCancellable(false);
        form.username.set("abc");
        clock.advance(DELAY);
        service.request(0).answer(true);
        assertEquals(1, clock.queuedCount(), "the answer waits for the FX thread");

        form.username.set("abd");
        clickNext();
        clock.runQueued();

        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus());
        assertEquals(List.of(), navigations);

        answer(1, false);
        assertEquals(List.of(RXValidationOutcome.REJECTED), outcomes);
    }

    // ==================== 3. A -> B -> A, and an unchanged name under a changed condition ====================

    @Test
    void s3_aNameTypedAgainIsCheckedAgainAndTheFirstAnswerForItIsNotUsed() {
        service.setCancellable(false);
        form.username.set("abc");
        clock.advance(DELAY);
        form.username.set("abd");
        form.username.set("abc");
        clock.advance(DELAY);
        assertEquals(List.of("abc", "abc"), service.requestedNames(), "abd never left the quiet period");

        answer(0, false);
        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus(),
                "the same text, but an answer for an older version of the inputs");

        answer(1, true);
        assertEquals(RXValidationStatus.VALID, form.usernameCheck.getStatus());
    }

    @Test
    void s3_anUnchangedNameUnderAChangedConditionIsNotCoveredByTheOldAnswer() {
        service.setCancellable(false);
        RXValidator group = new RXValidator(clock);
        StringProperty tenant = new SimpleStringProperty("acme");
        StringProperty name = new SimpleStringProperty("abc");
        RXValueCheck<String> unique = group.check(name)
                .dependsOn(tenant)
                .asyncRule(() -> service.isAvailable(tenant.get() + "/" + name.get()),
                        free -> free ? null : RXValidationMessage.error("Taken"));
        group.getStatus();
        clock.advance(DELAY);

        tenant.set("globex");
        clock.advance(DELAY);
        assertEquals(List.of("acme/abc", "globex/abc"), service.requestedNames());

        answer(0, true);
        assertEquals(RXValidationStatus.PENDING, unique.getStatus(),
                "the name did not change, so comparing names would have accepted this answer");

        answer(1, false);
        assertEquals(RXValidationStatus.INVALID, unique.getStatus());
    }

    @Test
    void s3_aRuleThatStopsApplyingDropsItsRequestAndNoLongerHoldsTheStepUp() {
        BooleanProperty invited = new SimpleBooleanProperty(true);
        StringProperty invite = new SimpleStringProperty("X1");
        RXValueCheck<String> inviteCheck = step1.check(invite)
                .when(invited)
                .asyncRule(code -> service.isAvailable("invite:" + code),
                        known -> known ? null : RXValidationMessage.error("Unknown invitation"));
        form.username.set("abc");

        clickNext();
        assertEquals(List.of("abc", "invite:X1"), service.requestedNames());
        answer(0, true);
        assertEquals(List.of(), outcomes, "still waiting for the invitation");

        invited.set(false);

        assertEquals(RXValidationStatus.NOT_APPLICABLE, inviteCheck.getStatus());
        assertTrue(service.request(1).cancelled(), "the request of a rule that no longer applies is cancelled");
        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes, "a condition changed: the attempt ended");
        assertEquals(RXValidationStatus.VALID, step1.getStatus());

        clickNext();
        assertEquals(List.of("abc"), navigations, "the step passes without the invitation");
        assertEquals(2, service.requests().size());
    }

    // ==================== 4. Two clicks, then a change, Back, reset or close ====================

    @Test
    void s4_twoClicksSendOneRequestAndNavigateOnce() {
        form.username.set("abc");

        clickNext();
        clickNext();

        assertEquals(List.of("abc"), service.requestedNames());
        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes, "the first click was replaced");

        answer(0, true);

        assertEquals(List.of(RXValidationOutcome.SUPERSEDED, RXValidationOutcome.PASSED), outcomes);
        assertEquals(List.of("abc"), navigations);
    }

    @Test
    void s4_anEditWhileWaitingEndsTheAttemptAndTheLateAnswerDoesNotNavigate() {
        form.username.set("abc");
        clickNext();

        form.confirm.set("Passw0rd");

        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
        assertFalse(step1.isValidating());

        answer(0, true);
        assertEquals(List.of(), navigations);
        assertEquals(RXValidationStatus.VALID, form.usernameCheck.getStatus(), "the answer itself is still good");

        form.confirm.set("Passw0rd!");
        clickNext();
        assertEquals(List.of("abc"), navigations, "a new click passes at once");
        assertEquals(1, service.requests().size(), "and does not ask again");
    }

    @Test
    void s4_backResetAndCloseEndTheAttemptSoTheLateAnswerDoesNotNavigate() {
        form.username.set("abc");

        clickNext();
        step1.cancelValidation();
        clickNext();
        step1.reset();
        clickNext();
        step1.dispose();

        assertEquals(List.of(RXValidationOutcome.SUPERSEDED, RXValidationOutcome.SUPERSEDED,
                RXValidationOutcome.SUPERSEDED), outcomes);
        assertTrue(service.request(0).cancelled(), "closing cancels the request");
        assertEquals(1, service.requests().size());
        assertEquals(0, clock.timerCount());

        clock.runQueued();
        assertEquals(List.of(), navigations);
    }

    // ==================== 5. Failures, timeouts and partly finished rules ====================

    @Test
    void s5_aFailedLookupIsNotABusinessErrorAndTheNextClickTriesAgain() {
        form.username.set("abc");
        clickNext();

        service.request(0).fail(new IOException("offline"));
        clock.runQueued();

        assertEquals(List.of(RXValidationOutcome.FAILED), outcomes);
        assertEquals(RXValidationStatus.FAILED, form.usernameCheck.getStatus());
        assertInstanceOf(IOException.class, form.usernameCheck.getFailure());
        assertEquals(List.of(SignUpForm.USERNAME_UNCHECKED), texts(form.usernameCheck.getVisibleMessages()),
                "the user is told why the form is held up; the status says it is no verdict on the name");
        assertEquals(List.of(), navigations);

        clickNext();
        assertEquals(List.of("abc", "abc"), service.requestedNames(), "the same name is asked about again");
        assertNull(form.usernameCheck.getFailure());

        answer(1, true);
        assertEquals(List.of("abc"), navigations);
    }

    @Test
    void s5_aLookupWithoutAnAnswerTimesOutAndItsLateAnswerIsDropped() {
        service.setCancellable(false);
        form.usernameCheck.asyncTimeout(Duration.seconds(5));
        form.username.set("abc");
        clickNext();

        clock.advance(5_000);

        assertEquals(List.of(RXValidationOutcome.FAILED), outcomes);
        assertInstanceOf(TimeoutException.class, form.usernameCheck.getFailure());
        assertTrue(service.request(0).cancelRequested(), "the request is cancelled when the time is up");

        answer(0, true);
        assertEquals(RXValidationStatus.FAILED, form.usernameCheck.getStatus());
        assertEquals(List.of(), navigations);
    }

    @Test
    void s5_anErrorOfTheRequestForTheOldNameDoesNotFailTheNewName() {
        service.setCancellable(false);
        form.username.set("abc");
        clock.advance(DELAY);
        form.username.set("abd");
        clock.advance(DELAY);

        service.request(0).fail(new IOException("offline"));
        clock.runQueued();

        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus());
        assertNull(form.usernameCheck.getFailure());
    }

    @Test
    void s5_withTwoLookupsTheAttemptWaitsForBothButARejectionEndsItAtOnce() {
        StringProperty invite = new SimpleStringProperty("X1");
        RXValueCheck<String> inviteCheck = step1.check(invite)
                .asyncRule(code -> service.isAvailable("invite:" + code),
                        known -> known ? null : RXValidationMessage.error("Unknown invitation"));
        form.username.set("abc");

        clickNext();
        assertEquals(List.of("abc", "invite:X1"), service.requestedNames());

        answer(0, true);
        assertEquals(List.of(), outcomes, "one of two answers is not enough");
        assertEquals(RXValidationStatus.PENDING, step1.getStatus());

        answer(1, true);
        assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);

        invite.set("X2");
        form.username.set("abd");
        clickNext();
        answer(3, false);
        assertEquals(RXValidationStatus.INVALID, step1.getStatus(), "an error outranks a pending rule");
        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus());
        assertEquals(RXValidationOutcome.REJECTED, outcomes.get(outcomes.size() - 1));

        int reported = outcomes.size();
        answer(2, true);
        assertEquals(reported, outcomes.size(), "the attempt had already ended");
        assertEquals(RXValidationStatus.INVALID, inviteCheck.getStatus());
        assertEquals(List.of("abc"), navigations);
    }

    // ==================== 6. An earlier field changes while the final submit is waiting ====================

    @Test
    void s6_anEditOfAnEarlierStepWhileTheSubmitWaitsPreventsTheSubmit() {
        ObjectProperty<LocalDate> start = new SimpleObjectProperty<>(LocalDate.of(2026, 1, 1));
        ObjectProperty<LocalDate> end = new SimpleObjectProperty<>(LocalDate.of(2026, 2, 1));
        RXValidator step2 = new RXValidator(clock);
        step2.check(start, end).rule(() -> end.get().isBefore(start.get())
                ? RXValidationMessage.error("The end is before the start") : null);
        RXValidator whole = new RXValidator(clock).include(step1).include(step2);
        List<String> submitted = new ArrayList<>();
        List<RXValidationOutcome> submitOutcomes = new ArrayList<>();
        Runnable clickSubmit = () -> whole.validate(outcome -> {
            submitOutcomes.add(outcome);
            if (outcome == RXValidationOutcome.PASSED) {
                submitted.add(form.username.get() + " / " + form.password.get());
            }
        });

        form.username.set("abc");
        clickSubmit.run();
        assertEquals(List.of("abc"), service.requestedNames());
        assertTrue(whole.isValidating());

        form.password.set("Passw0rd!!");
        form.confirm.set("Passw0rd!!");

        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), submitOutcomes);
        assertFalse(whole.isValidating());

        answer(0, true);
        assertEquals(List.of(), submitted, "nothing is submitted with a password the user was still changing");

        clickSubmit.run();
        assertEquals(List.of("abc / Passw0rd!!"), submitted);
        assertEquals(1, service.requests().size());
    }

    @Test
    void s6_aRefusalByTheServerOnSubmitIsShownOnTheFieldUntilTheFieldChanges() {
        typeAndVerify("abc");

        form.usernameCheck.reject(RXValidationMessage.error(SignUpForm.USERNAME_TAKEN));

        assertEquals(RXValidationStatus.INVALID, step1.getStatus());
        assertSame(form.usernameCheck, step1.firstBlockingCheck());
        clickNext();
        assertEquals(List.of(RXValidationOutcome.REJECTED), outcomes);
        assertEquals(1, service.requests().size(), "the lookup is not asked to contradict the server");

        form.username.set("abd");
        assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus());
        assertEquals(List.of(), form.usernameCheck.getMessages());
    }
}
