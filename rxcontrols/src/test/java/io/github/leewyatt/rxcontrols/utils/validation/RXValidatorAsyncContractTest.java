package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The contracts of asynchronous rules under interference: inputs changed from
 * requests, verdicts, listeners and callbacks, rules that throw, outside
 * verdicts, configuration changed later, and the precedence of the states in
 * a group. Runs with a clock the test moves.
 */
class RXValidatorAsyncContractTest {

    private static final long DELAY = (long) RXCheck.DEFAULT_ASYNC_DELAY.toMillis();
    private static final String TAKEN = "Taken";

    private final ManualClock clock = new ManualClock();
    private final FakeUsernameService service = new FakeUsernameService();
    private final RXValidator group = new RXValidator(clock);
    private final StringProperty name = new SimpleStringProperty("abc");

    private RXValueCheck<String> lookup() {
        return group.check(name).asyncRule(service::isAvailable,
                free -> free ? null : RXValidationMessage.error(TAKEN));
    }

    private void answer(int request, boolean free) {
        service.request(request).answer(free);
        clock.runQueued();
    }

    // ==================== Starting ====================

    @Test
    void aRequestWaitsForTheQuietPeriodAndValidateStartsItAtOnce() {
        RXValueCheck<String> check = lookup();
        assertEquals(RXValidationStatus.PENDING, check.getStatus());
        clock.advance(DELAY - 1);
        assertEquals(List.of(), service.requestedNames());
        clock.advance(1);
        assertEquals(List.of("abc"), service.requestedNames());

        name.set("abd");
        assertFalse(group.validate(), "a pending rule does not pass");
        assertEquals(List.of("abc", "abd"), service.requestedNames());
        assertFalse(group.validate());
        assertEquals(2, service.requests().size(), "a request in flight for the same inputs is kept");
        assertEquals(0, clock.timerCount());
    }

    @Test
    void anAsynchronousRuleRunsOnlyAfterTheSynchronousRulesPass() {
        RXValueCheck<String> check = lookup().rule(text -> !text.isEmpty(), "Required");
        name.set("");
        assertEquals(RXValidationStatus.INVALID, check.getStatus());
        assertFalse(group.validate());
        clock.advance(DELAY);
        assertEquals(List.of(), service.requestedNames());
    }

    @Test
    void anOnDemandRuleWaitsUnvalidatedUntilTheGroupIsValidated() {
        RXValueCheck<String> check = lookup().asyncOnDemand();
        assertEquals(RXValidationStatus.UNVALIDATED, check.getStatus());
        clock.advance(DELAY * 10);
        assertEquals(List.of(), service.requestedNames());

        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.validate(outcomes::add);
        assertEquals(RXValidationStatus.PENDING, check.getStatus());
        answer(0, true);
        assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);

        name.set("abd");
        assertEquals(RXValidationStatus.UNVALIDATED, check.getStatus());
        assertEquals(1, service.requests().size());
    }

    @Test
    void aZeroDelayStartsTheRequestWithTheNewVersion() {
        RXValueCheck<String> check = lookup().asyncDelay(Duration.ZERO);
        assertEquals(List.of(), service.requestedNames(), "nothing starts before the check is read");
        check.getStatus();
        assertEquals(List.of("abc"), service.requestedNames());
        name.set("abd");
        assertEquals(List.of("abc", "abd"), service.requestedNames());
        assertTrue(service.request(0).cancelled());
        assertEquals(RXValidationStatus.PENDING, check.getStatus());
    }

    @Test
    void anAnswerThatIsReadyAtOnceIsStillDeliveredOnTheFxThread() {
        RXValueCheck<String> check = group.check(name).asyncDelay(Duration.ZERO)
                .asyncRule(value -> CompletableFuture.completedFuture(RXValidationMessage.error(TAKEN)));
        assertEquals(RXValidationStatus.PENDING, check.getStatus());
        assertEquals(1, clock.queuedCount());
        clock.runQueued();
        assertEquals(RXValidationStatus.INVALID, check.getStatus());
    }

    @Test
    void aWarningFromTheLookupIsShownAndPasses() {
        RXValueCheck<String> check = group.check(name).asyncRule(service::isAvailable,
                free -> free ? null : RXValidationMessage.warning("Someone has a similar name"));
        group.validate();
        answer(0, false);
        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertEquals(List.of("Someone has a similar name"), RXValidatorSyncTest.texts(check.getVisibleMessages()));
        assertTrue(group.validate());
    }

    // ==================== Configuration ====================

    @Test
    void aCheckHasAtMostOneAsynchronousRule() {
        RXValueCheck<String> check = lookup();
        assertThrows(IllegalStateException.class,
                () -> check.asyncRule(value -> CompletableFuture.completedFuture(null)));
        assertThrows(IllegalArgumentException.class, () -> check.asyncDelay(Duration.millis(-1)));
        assertThrows(IllegalArgumentException.class, () -> check.asyncTimeout(Duration.ZERO));
    }

    @Test
    void changingTheDelayAfterTheCheckWasReadStartsANewVersion() {
        RXValueCheck<String> check = lookup();
        check.getStatus();
        clock.advance(DELAY / 2);

        check.asyncDelay(Duration.seconds(1));
        clock.advance(DELAY);
        assertEquals(List.of(), service.requestedNames());
        clock.advance(1000);
        assertEquals(List.of("abc"), service.requestedNames());
        assertEquals(1, clock.timerCount() + service.requests().size());
    }

    // ==================== Inputs changed from inside ====================

    @Test
    void aRequestThatChangesTheInputIsReplacedByTheRequestForTheNewInput() {
        RXValueCheck<String> check = group.check(name).asyncDelay(Duration.ZERO).asyncRule(value -> {
            if (!value.equals(value.strip())) {
                name.set(value.strip());
            }
            return service.isAvailable(value);
        }, free -> free ? null : RXValidationMessage.error(TAKEN));
        check.getStatus();
        name.set(" abd ");

        assertEquals("abd", name.get());
        // The request for "abd" is made while the one for " abd " is still being made.
        assertEquals(List.of("abc", "abd", " abd "), service.requestedNames());
        assertTrue(service.request(2).cancelled(), "the request for the replaced input is cancelled");
        answer(2, false);
        assertEquals(RXValidationStatus.PENDING, check.getStatus());
        answer(1, true);
        assertEquals(RXValidationStatus.VALID, check.getStatus());
    }

    @Test
    void aVerdictThatChangesTheInputLeavesTheNewInputPending() {
        RXValueCheck<String> check = group.check(name).asyncRule(service::isAvailable, free -> {
            if (!free) {
                name.set(name.get() + "1");
            }
            return free ? null : RXValidationMessage.error(TAKEN);
        });
        group.validate();

        answer(0, false);

        assertEquals("abc1", name.get());
        assertEquals(RXValidationStatus.PENDING, check.getStatus(), "the answer was for abc");
        assertEquals(List.of(), check.getMessages());
    }

    @Test
    void aListenerThatChangesTheInputWhenTheCheckTurnsPendingLeavesOneRequest() {
        RXValueCheck<String> check = lookup().asyncDelay(Duration.ZERO);
        check.getStatus();
        answer(0, true);
        check.statusProperty().addListener((observable, before, now) -> {
            if (now == RXValidationStatus.PENDING && name.get().endsWith(" ")) {
                name.set(name.get().strip());
            }
        });

        name.set("abd ");

        assertEquals(List.of("abc", "abd"), service.requestedNames());
        assertEquals(RXValidationStatus.PENDING, check.getStatus());
    }

    @Test
    void aCallbackThatChangesTheInputIsNotCalledAgain() {
        lookup();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.validate(outcome -> {
            outcomes.add(outcome);
            name.set("abd");
        });
        answer(0, true);
        assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);
        clock.advance(DELAY);
        answer(1, true);
        assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);
    }

    @Test
    void aCallbackMayValidateAgainAndTheNewAttemptUsesTheAnswer() {
        lookup();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.validate(outcome -> {
            outcomes.add(outcome);
            group.validate(outcomes::add);
        });
        answer(0, true);
        assertEquals(List.of(RXValidationOutcome.PASSED, RXValidationOutcome.PASSED), outcomes);
        assertEquals(1, service.requests().size());
    }

    // ==================== Rules that throw ====================

    @Test
    void aRequestThatThrowsFailsTheCheckAndValidateTriesAgain() {
        List<String> calls = new ArrayList<>();
        RXValueCheck<String> check = group.check(name).asyncRule(value -> {
            calls.add(value);
            if (calls.size() == 1) {
                throw new IllegalStateException("not signed in");
            }
            return service.isAvailable(value);
        }, free -> free ? null : RXValidationMessage.error(TAKEN));
        List<RXValidationOutcome> outcomes = new ArrayList<>();

        group.validate(outcomes::add);
        assertEquals(List.of(RXValidationOutcome.FAILED), outcomes);
        assertInstanceOf(IllegalStateException.class, check.getFailure());

        group.validate(outcomes::add);
        answer(0, true);
        assertEquals(List.of(RXValidationOutcome.FAILED, RXValidationOutcome.PASSED), outcomes);
    }

    @Test
    void aVerdictThatThrowsFailsTheCheckWithADescription() {
        RXValueCheck<String> check = group.check(name)
                .asyncRule(service::isAvailable, free -> {
                    throw new IllegalArgumentException("unexpected answer");
                })
                .describeFailure(error -> RXValidationMessage.error("Could not check: " + error.getMessage()));
        group.validate();
        answer(0, true);
        assertEquals(RXValidationStatus.FAILED, check.getStatus());
        assertEquals(List.of("Could not check: unexpected answer"), RXValidatorSyncTest.texts(check.getMessages()));
    }

    @Test
    void aCancelThatThrowsGoesToTheUncaughtHandlerAndTheChangeGoesOn() {
        List<Throwable> uncaught = new ArrayList<>();
        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, e) -> uncaught.add(e));
        try {
            RXValueCheck<String> check = group.check(name).asyncDelay(Duration.ZERO)
                    .asyncRule(value -> new CompletableFuture<RXValidationMessage>() {
                        @Override
                        public boolean cancel(boolean mayInterruptIfRunning) {
                            throw new UnsupportedOperationException("no cancel");
                        }
                    });
            check.getStatus();
            name.set("abd");
            assertEquals(1, uncaught.size());
            assertEquals(RXValidationStatus.PENDING, check.getStatus());
        } finally {
            thread.setUncaughtExceptionHandler(previous);
        }
    }

    @Test
    void aStageThatCannotBeCancelledStillHasItsLateAnswerDropped() {
        CompletableFuture<RXValidationMessage> source = new CompletableFuture<>();
        CompletionStage<RXValidationMessage> minimal = source.minimalCompletionStage();
        AtomicReference<CompletionStage<RXValidationMessage>> next = new AtomicReference<>(minimal);
        RXValueCheck<String> check = group.check(name).asyncDelay(Duration.ZERO)
                .asyncRule(value -> next.getAndSet(new CompletableFuture<>()));
        check.getStatus();
        name.set("abd");

        source.complete(RXValidationMessage.error(TAKEN));
        clock.runQueued();

        assertEquals(RXValidationStatus.PENDING, check.getStatus());
    }

    // ==================== Outside verdicts, reset and dispose ====================

    @Test
    void anErrorFromOutsideOutranksTheLookupAndAWarningDoesNot() {
        RXValueCheck<String> check = lookup();
        group.validate();

        check.reject(RXValidationMessage.warning("Check the spelling"));
        assertEquals(RXValidationStatus.PENDING, check.getStatus());

        check.reject(RXValidationMessage.error("Refused by the server"));
        assertEquals(RXValidationStatus.INVALID, check.getStatus());
        assertFalse(group.validate());
        assertEquals(1, service.requests().size(), "the lookup is not asked to contradict the server");

        answer(0, true);
        assertEquals(RXValidationStatus.INVALID, check.getStatus(), "the answer does not lift the refusal");

        check.reject(RXValidationMessage.warning("Check the spelling"));
        assertEquals(RXValidationStatus.VALID, check.getStatus(), "a later verdict replaces the refusal");
        assertEquals(List.of("Check the spelling"), RXValidatorSyncTest.texts(check.getMessages()));
    }

    @Test
    void resetEndsTheAttemptButKeepsTheRequestAndItsAnswer() {
        RXValueCheck<String> check = lookup();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        group.validate(outcomes::add);

        group.reset();
        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
        assertFalse(check.isRevealed());
        assertTrue(service.request(0).open());

        answer(0, false);
        assertEquals(RXValidationStatus.INVALID, check.getStatus());
        assertEquals(List.of(), check.getVisibleMessages());
        assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
    }

    @Test
    void disposeStopsTheTimersAndCancelsTheRequest() {
        RXValueCheck<String> check = lookup().asyncTimeout(Duration.seconds(5));
        check.getStatus();
        StringProperty other = new SimpleStringProperty("x");
        RXValueCheck<String> waiting = group.check(other).asyncRule(service::isAvailable, free -> null);
        waiting.getStatus();
        clock.advance(DELAY);
        other.set("y");
        assertEquals(2, clock.timerCount(), "a timeout and a quiet period");

        group.dispose();

        assertEquals(0, clock.timerCount());
        assertTrue(service.request(0).cancelled());
        assertTrue(service.request(1).cancelled());
        clock.runQueued();
        assertEquals(RXValidationStatus.PENDING, check.getStatus(), "a disposed check keeps its last state");
    }

    // ==================== Group summary ====================

    @Test
    void theGroupReportsTheMostUrgentStateOfItsChecks() {
        RXValidator summary = new RXValidator(clock);
        StringProperty a = new SimpleStringProperty("a");
        StringProperty b = new SimpleStringProperty("b");
        StringProperty c = new SimpleStringProperty("c");
        StringProperty d = new SimpleStringProperty("d");
        summary.check(a).asyncOnDemand().asyncRule(service::isAvailable, free -> null);
        RXValueCheck<String> pending = summary.check(b).asyncRule(service::isAvailable, free -> null);
        RXValueCheck<String> failing = summary.check(c).rule(text -> Integer.parseInt(text) > 0, "Positive");
        RXValueCheck<String> invalid = summary.check(d).rule(text -> !text.equals("d"), "No d");
        assertEquals(RXValidationStatus.INVALID, summary.getStatus());

        d.set("e");
        assertEquals(RXValidationStatus.FAILED, summary.getStatus());
        assertSame(failing, summary.firstBlockingCheck());
        c.set("1");
        assertEquals(RXValidationStatus.PENDING, summary.getStatus());
        assertEquals(RXValidationStatus.PENDING, pending.getStatus());
        clock.advance(DELAY);
        answer(0, true);
        assertEquals(RXValidationStatus.UNVALIDATED, summary.getStatus());
        assertEquals(RXValidationStatus.VALID, invalid.getStatus());
    }
}
