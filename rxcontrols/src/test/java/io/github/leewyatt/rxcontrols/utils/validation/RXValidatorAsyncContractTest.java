package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The contracts of asynchronous rules and of groups under interference, on the
 * JavaFX Application Thread with the platform's own timers: inputs changed from
 * requests, verdicts, listeners and callbacks, rules and callbacks that throw,
 * outside verdicts, nested groups read from a listener, and the order in which
 * a check's listeners and a waiting callback learn a result. Lookups are
 * answered from the test thread, the way a background thread answers. No
 * window is opened.
 */
class RXValidatorAsyncContractTest {

    private static final long TIMEOUT_SECONDS = 15;
    private static final String TAKEN = "Taken";
    private static final String CHECK_LOGGER = RXCheck.class.getName();

    private final FakeUsernameService service = new FakeUsernameService();
    private final StringProperty name = new SimpleStringProperty("abc");
    private RXValidator group;

    @BeforeAll
    static void startToolkit() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException alreadyStarted) {
            // One toolkit per JVM.
        }
        Platform.setImplicitExit(false);
    }

    @AfterEach
    void disposeGroup() {
        fx(() -> {
            if (group != null) {
                group.dispose();
            }
        });
    }

    private RXValueCheck<String> lookup() {
        return group.check(name).asyncRule(service::isAvailable,
                free -> free ? null : RXValidationMessage.error(TAKEN));
    }

    private void answer(int request, boolean free) {
        service.request(request).answer(free);
        flush();
    }

    // ==================== Starting ====================

    @Test
    void anAsynchronousRuleRunsOnlyAfterTheSynchronousRulesPass() {
        fx(() -> {
            group = new RXValidator();
            RXValueCheck<String> check = lookup().errorIf(String::isEmpty, "Required");
            name.set("");
            assertEquals(RXValidationStatus.INVALID, check.getStatus());
            assertFalse(group.validate());
        });
        assertEquals(List.of(), service.requestedNames());
    }

    @Test
    void anOnDemandRuleWaitsUnvalidatedUntilTheGroupIsValidated() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(lookup().asyncOnDemand());
            assertEquals(RXValidationStatus.UNVALIDATED, check.get().getStatus());
        });
        sleep((long) RXCheck.DEFAULT_ASYNC_DELAY.toMillis() * 2);
        assertEquals(List.of(), service.requestedNames());

        fx(() -> {
            group.validate(outcomes::add);
            assertEquals(RXValidationStatus.PENDING, check.get().getStatus());
        });
        answer(0, true);
        fx(() -> {
            assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);
            name.set("abd");
            assertEquals(RXValidationStatus.UNVALIDATED, check.get().getStatus());
        });
        assertEquals(1, service.requests().size());
    }

    @Test
    void aZeroDelayStartsTheRequestWithTheNewVersion() {
        fx(() -> {
            group = new RXValidator();
            RXValueCheck<String> check = lookup().asyncDelay(Duration.ZERO);
            assertEquals(List.of(), service.requestedNames(), "nothing starts before the check is read");
            check.getStatus();
            assertEquals(List.of("abc"), service.requestedNames());
            name.set("abd");
            assertEquals(List.of("abc", "abd"), service.requestedNames());
            assertTrue(service.request(0).cancelled());
            assertEquals(RXValidationStatus.PENDING, check.getStatus());
        });
    }

    @Test
    void anAnswerThatIsReadyAtOnceIsStillDeliveredLater() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name).asyncDelay(Duration.ZERO)
                    .asyncRule(value -> CompletableFuture.completedFuture(RXValidationMessage.error(TAKEN))));
            assertEquals(RXValidationStatus.PENDING, check.get().getStatus());
        });
        flush();
        fx(() -> assertEquals(RXValidationStatus.INVALID, check.get().getStatus()));
    }

    @Test
    void aWarningFromTheLookupIsShownAndPasses() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name).asyncRule(service::isAvailable,
                    free -> free ? null : RXValidationMessage.warning("Someone has a similar name")));
            group.validate();
        });
        answer(0, false);
        fx(() -> {
            assertEquals(RXValidationStatus.VALID, check.get().getStatus());
            assertEquals(List.of("Someone has a similar name"),
                    RXValidatorSyncTest.texts(check.get().getVisibleMessages()));
            assertTrue(group.validate());
        });
    }

    @Test
    void aCheckHasAtMostOneAsynchronousRule() {
        fx(() -> {
            group = new RXValidator();
            RXValueCheck<String> check = lookup();
            assertThrows(IllegalStateException.class,
                    () -> check.asyncRule(value -> CompletableFuture.completedFuture(null)));
            assertThrows(IllegalArgumentException.class, () -> check.asyncDelay(Duration.millis(-1)));
            assertThrows(IllegalArgumentException.class, () -> check.asyncTimeout(Duration.ZERO));
        });
    }

    // ==================== Inputs changed from inside ====================

    @Test
    void aRequestThatChangesTheInputIsReplacedByTheRequestForTheNewInput() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name).asyncDelay(Duration.ZERO).asyncRule(value -> {
                if (!value.equals(value.strip())) {
                    name.set(value.strip());
                }
                return service.isAvailable(value);
            }, free -> free ? null : RXValidationMessage.error(TAKEN)));
            check.get().getStatus();
            name.set(" abd ");
            assertEquals("abd", name.get());
        });
        // The request for "abd" is made while the one for " abd " is still being made.
        assertEquals(List.of("abc", "abd", " abd "), service.requestedNames());
        assertTrue(service.request(2).cancelled(), "the request for the replaced input is cancelled");
        answer(2, false);
        fx(() -> assertEquals(RXValidationStatus.PENDING, check.get().getStatus()));
        answer(1, true);
        fx(() -> assertEquals(RXValidationStatus.VALID, check.get().getStatus()));
    }

    @Test
    void aVerdictThatChangesTheInputLeavesTheNewInputPending() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name).asyncRule(service::isAvailable, free -> {
                if (!free) {
                    name.set(name.get() + "1");
                }
                return free ? null : RXValidationMessage.error(TAKEN);
            }));
            group.validate();
        });
        answer(0, false);
        fx(() -> {
            assertEquals("abc1", name.get());
            assertEquals(RXValidationStatus.PENDING, check.get().getStatus(), "the answer was for abc");
            assertEquals(List.of(), check.get().getMessages());
        });
    }

    @Test
    void aListenerThatChangesTheInputWhenTheCheckTurnsPendingLeavesOneRequest() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(lookup().asyncDelay(Duration.ZERO));
            check.get().getStatus();
        });
        answer(0, true);
        fx(() -> {
            check.get().statusProperty().addListener((observable, before, now) -> {
                if (now == RXValidationStatus.PENDING && name.get().endsWith(" ")) {
                    name.set(name.get().strip());
                }
            });
            name.set("abd ");
            assertEquals(List.of("abc", "abd"), service.requestedNames());
            assertEquals(RXValidationStatus.PENDING, check.get().getStatus());
        });
    }

    @Test
    void aCallbackMayValidateAgainAndTheNewAttemptUsesTheAnswer() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        fx(() -> {
            group = new RXValidator();
            lookup();
            group.validate(outcome -> {
                outcomes.add(outcome);
                group.validate(outcomes::add);
            });
        });
        answer(0, true);
        fx(() -> assertEquals(List.of(RXValidationOutcome.PASSED, RXValidationOutcome.PASSED), outcomes));
        assertEquals(1, service.requests().size());
    }

    @Test
    void aSubmitFromAListenerThatRunsBeforeTheCheckDoesNotPassAnInputThatWasNotLookedUp() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            // Registered before the check, so it runs before the check hears of the change.
            name.addListener(observable -> group.validate(outcomes::add));
            check.set(lookup());
            group.validate();
        });
        answer(0, true);
        fx(() -> {
            assertEquals(RXValidationStatus.VALID, check.get().getStatus());
            name.set("abd");
            assertFalse(outcomes.contains(RXValidationOutcome.PASSED), "abd was never looked up");
            assertEquals(RXValidationStatus.PENDING, check.get().getStatus());
        });
    }

    @Test
    void anOnDemandInputChangedWhileTheGroupIsValidatedEndsTheAttempt() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        fx(() -> {
            group = new RXValidator();
            name.set("abc ");
            RXValueCheck<String> check = lookup().asyncOnDemand();
            check.statusProperty().addListener((observable, before, now) -> {
                if (now == RXValidationStatus.PENDING && name.get().endsWith(" ")) {
                    name.set(name.get().strip());
                }
            });
            group.validate(outcomes::add);
            assertEquals(RXValidationStatus.UNVALIDATED, check.getStatus());
            assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes, "nothing would answer for abc");
            assertFalse(group.isValidating());
        });
    }

    // ==================== Who learns a result first ====================

    @Test
    void theListenersOfACheckLearnItsResultBeforeAWaitingCallback() {
        List<String> events = new ArrayList<>();
        fx(() -> {
            group = new RXValidator();
            RXValueCheck<String> check = lookup();
            // Adding the listener reads the check, which turns pending at once.
            check.statusProperty().addListener((observable, before, now) -> events.add("status " + now));
            group.validate(outcome -> events.add("done " + outcome));
        });
        answer(0, false);
        fx(() -> assertEquals(List.of("status INVALID", "done REJECTED"), events));
    }

    @Test
    void aListenerOfAnIncludedGroupReadsTheGroupThatIncludesItUpToDate() {
        List<RXValidationStatus> seen = new ArrayList<>();
        fx(() -> {
            RXValidator child = new RXValidator();
            child.check(name).errorIf(text -> text.length() < 3, "Too short");
            group = new RXValidator().include(child);
            assertEquals(RXValidationStatus.VALID, group.getStatus());
            child.statusProperty().addListener((observable, before, now) -> seen.add(group.getStatus()));
            name.set("ab");
            name.set("abc");
            assertEquals(List.of(RXValidationStatus.INVALID, RXValidationStatus.VALID), seen);
        });
    }

    @Test
    void aCheckAddedToAnIncludedGroupCountsInTheGroupThatIsWatched() {
        fx(() -> {
            RXValidator child = new RXValidator();
            group = new RXValidator().include(child);
            assertEquals(RXValidationStatus.VALID, group.getStatus());
            child.check(name).errorIf(text -> text.length() <= 5, "Too short");
            assertEquals(RXValidationStatus.INVALID, group.getStatus());
        });
    }

    // ==================== What throws ====================

    @Test
    void aRequestThatThrowsFailsTheCheckAndValidateTriesAgain() {
        List<String> calls = new ArrayList<>();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name).asyncRule(value -> {
                calls.add(value);
                if (calls.size() == 1) {
                    throw new IllegalStateException("not signed in");
                }
                return service.isAvailable(value);
            }, free -> free ? null : RXValidationMessage.error(TAKEN)));
            group.validate(outcomes::add);
            assertEquals(List.of(RXValidationOutcome.FAILED), outcomes);
            assertInstanceOf(IllegalStateException.class, check.get().getFailure());
            group.validate(outcomes::add);
        });
        answer(0, true);
        fx(() -> assertEquals(List.of(RXValidationOutcome.FAILED, RXValidationOutcome.PASSED), outcomes));
    }

    @Test
    void aVerdictThatThrowsFailsTheCheckWithADescription() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name)
                    .asyncRule(service::isAvailable, free -> {
                        throw new IllegalArgumentException("unexpected answer");
                    })
                    .describeFailure(error -> RXValidationMessage.error("Could not check: " + error.getMessage())));
            group.validate();
        });
        List<LogRecord> records = logged(() -> answer(0, true));
        fx(() -> {
            assertEquals(RXValidationStatus.FAILED, check.get().getStatus());
            assertEquals(List.of("Could not check: unexpected answer"),
                    RXValidatorSyncTest.texts(check.get().getMessages()));
        });
        assertEquals(1, records.size());
    }

    @Test
    void aFailureDescriptionThatThrowsLeavesTheCheckFailedWithoutOne() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        List<LogRecord> records = logged(() -> fx(() -> {
            group = new RXValidator();
            RXValueCheck<String> check = group.check(name)
                    .rule(text -> {
                        throw new IllegalStateException("broken rule");
                    })
                    .describeFailure(error -> {
                        throw new IllegalArgumentException("broken description");
                    });
            group.validate(outcomes::add);
            assertEquals(RXValidationStatus.FAILED, check.getStatus());
            assertEquals(List.of(), check.getMessages());
            assertTrue(check.isRevealed());
        }));
        assertEquals(List.of(RXValidationOutcome.FAILED), outcomes);
        assertEquals(List.of("broken rule", "broken description"),
                records.stream().map(record -> record.getThrown().getMessage()).toList());
    }

    @Test
    void aRuleThatStartsThrowingIsLoggedOnce() {
        List<LogRecord> records = logged(() -> fx(() -> {
            group = new RXValidator();
            RXValueCheck<String> check = group.check(name).errorIf(String::isBlank, "Required");
            check.getStatus();
            name.set(null);
            name.set("abd");
            name.set(null);
            assertEquals(RXValidationStatus.FAILED, check.getStatus());
        }));
        assertEquals(2, records.size(), "each time the rule starts throwing");
        assertInstanceOf(NullPointerException.class, records.get(0).getThrown());
        assertEquals(Level.WARNING, records.get(0).getLevel());
    }

    @Test
    void aCallbackThatThrowsGoesToTheUncaughtHandlerAndTheOtherGroupsStillEnd() {
        List<Throwable> uncaught = new ArrayList<>();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        AtomicReference<Thread.UncaughtExceptionHandler> previous = new AtomicReference<>();
        AtomicReference<RXValidator> child = new AtomicReference<>();
        fx(() -> {
            Thread thread = Thread.currentThread();
            previous.set(thread.getUncaughtExceptionHandler());
            thread.setUncaughtExceptionHandler((t, e) -> uncaught.add(e));
            child.set(new RXValidator());
            child.get().check(name).asyncRule(service::isAvailable,
                    free -> free ? null : RXValidationMessage.error(TAKEN));
            group = new RXValidator().include(child.get());
            child.get().validate(outcome -> {
                throw new IllegalStateException("callback");
            });
            group.validate(outcomes::add);
        });
        try {
            answer(0, true);
            fx(() -> {
                assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);
                assertFalse(child.get().isValidating());
            });
            assertEquals(1, uncaught.size());
            assertEquals("callback", uncaught.get(0).getMessage());
        } finally {
            fx(() -> Thread.currentThread().setUncaughtExceptionHandler(previous.get()));
        }
    }

    @Test
    void aCancelThatThrowsGoesToTheUncaughtHandlerAndTheChangeGoesOn() {
        List<Throwable> uncaught = new ArrayList<>();
        fx(() -> {
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((t, e) -> uncaught.add(e));
            try {
                group = new RXValidator();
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
        });
    }

    @Test
    void aStageThatCannotBeCancelledStillHasItsLateAnswerDropped() {
        CompletableFuture<RXValidationMessage> source = new CompletableFuture<>();
        AtomicReference<CompletionStage<RXValidationMessage>> next =
                new AtomicReference<>(source.minimalCompletionStage());
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(group.check(name).asyncDelay(Duration.ZERO)
                    .asyncRule(value -> next.getAndSet(new CompletableFuture<>())));
            check.get().getStatus();
            name.set("abd");
        });
        source.complete(RXValidationMessage.error(TAKEN));
        flush();
        fx(() -> assertEquals(RXValidationStatus.PENDING, check.get().getStatus()));
    }

    @Test
    void aDisposedGroupIsNotKeptByARequestThatCannotBeCancelled() throws InterruptedException {
        // The server keeps the request and never answers before the end.
        CompletableFuture<RXValidationMessage> source = new CompletableFuture<>();
        AtomicReference<WeakReference<RXValidator>> reference = new AtomicReference<>();
        fx(() -> {
            RXValidator disposed = new RXValidator();
            disposed.check(new SimpleStringProperty("abd")).asyncDelay(Duration.ZERO)
                    .asyncRule(value -> source.minimalCompletionStage());
            disposed.validate(outcome -> {
            });
            disposed.dispose();
            reference.set(new WeakReference<>(disposed));
        });

        collect(reference.get());

        assertNull(reference.get().get(), "a request that cannot be cancelled must not keep a disposed group");
        // Used after the collection, so that the request stays reachable all along.
        source.complete(null);
        flush();
    }

    @Test
    void anAttemptOfAGroupNobodyHoldsIsStillAnswered() throws InterruptedException {
        CompletableFuture<RXValidationMessage> source = new CompletableFuture<>();
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        AtomicReference<WeakReference<RXValidator>> reference = new AtomicReference<>();
        fx(() -> {
            // A group for one submit, over a copy of the input, that nobody keeps.
            RXValidator once = new RXValidator();
            once.check(new SimpleStringProperty("abd")).asyncDelay(Duration.ZERO)
                    .asyncRule(value -> source.minimalCompletionStage());
            once.validate(outcomes::add);
            reference.set(new WeakReference<>(once));
        });

        collect(reference.get());
        source.complete(null);
        flush();

        assertEquals(List.of(RXValidationOutcome.PASSED), outcomes);
    }

    // ==================== Time-out ====================

    @Test
    void aCallbackOfATimedOutLookupMayOpenADialogAndWait() {
        AtomicReference<Boolean> nestedLoopAllowed = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            lookup().asyncTimeout(Duration.millis(100));
            // What showAndWait does: JavaFX refuses a nested loop in an animation pulse.
            group.validate(outcome -> {
                Object key = new Object();
                Platform.runLater(() -> {
                    if (Platform.isNestedLoopRunning()) {
                        Platform.exitNestedEventLoop(key, null);
                    }
                });
                try {
                    Platform.enterNestedEventLoop(key);
                    nestedLoopAllowed.set(true);
                } catch (IllegalStateException inAPulse) {
                    nestedLoopAllowed.set(false);
                }
            });
        });
        waitFor("the lookup times out", () -> nestedLoopAllowed.get() != null);
        assertTrue(nestedLoopAllowed.get(), "showAndWait is not allowed in an animation pulse");
        assertTrue(service.request(0).cancelRequested());
    }

    // ==================== Outside verdicts and reset ====================

    @Test
    void anErrorFromOutsideOutranksTheLookupAndAWarningDoesNot() {
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(lookup());
            group.validate();
            check.get().reject(RXValidationMessage.warning("Check the spelling"));
            assertEquals(RXValidationStatus.PENDING, check.get().getStatus());
            check.get().reject(RXValidationMessage.error("Refused by the server"));
            assertEquals(RXValidationStatus.INVALID, check.get().getStatus());
            assertFalse(group.validate());
        });
        assertEquals(1, service.requests().size(), "the lookup is not asked to contradict the server");

        answer(0, true);
        fx(() -> {
            assertEquals(RXValidationStatus.INVALID, check.get().getStatus(), "the answer does not lift the refusal");
            check.get().reject(RXValidationMessage.warning("Check the spelling"));
            assertEquals(RXValidationStatus.VALID, check.get().getStatus(), "a later verdict replaces the refusal");
            assertEquals(List.of("Check the spelling"), RXValidatorSyncTest.texts(check.get().getMessages()));
        });
    }

    @Test
    void resetEndsTheAttemptButKeepsTheRequestAndItsAnswer() {
        List<RXValidationOutcome> outcomes = new ArrayList<>();
        AtomicReference<RXValueCheck<String>> check = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            check.set(lookup());
            group.validate(outcomes::add);
            group.reset();
            assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
            assertFalse(check.get().isRevealed());
        });
        assertTrue(service.request(0).open());
        answer(0, false);
        fx(() -> {
            assertEquals(RXValidationStatus.INVALID, check.get().getStatus());
            assertEquals(List.of(), check.get().getVisibleMessages());
            assertEquals(List.of(RXValidationOutcome.SUPERSEDED), outcomes);
        });
    }

    @Test
    void theGroupReportsTheMostUrgentStateOfItsChecks() {
        StringProperty a = new SimpleStringProperty("a");
        StringProperty b = new SimpleStringProperty("b");
        StringProperty c = new SimpleStringProperty("c");
        StringProperty d = new SimpleStringProperty("d");
        AtomicReference<RXCheck> failing = new AtomicReference<>();
        fx(() -> {
            group = new RXValidator();
            group.check(a).asyncOnDemand().asyncRule(service::isAvailable, free -> null);
            group.check(b).asyncDelay(Duration.ZERO).asyncRule(service::isAvailable, free -> null);
            failing.set(group.check(c).errorIf(text -> Integer.parseInt(text) <= 0, "Positive"));
            group.check(d).errorIf(text -> text.equals("d"), "No d");
            assertEquals(RXValidationStatus.INVALID, group.getStatus());
            d.set("e");
            assertEquals(RXValidationStatus.FAILED, group.getStatus());
            assertSame(failing.get(), group.firstBlockingCheck());
            c.set("1");
            assertEquals(RXValidationStatus.PENDING, group.getStatus());
        });
        answer(0, true);
        fx(() -> assertEquals(RXValidationStatus.UNVALIDATED, group.getStatus()));
    }

    // ==================== Helpers ====================

    private static List<LogRecord> logged(Runnable action) {
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                synchronized (records) {
                    records.add(record);
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(CHECK_LOGGER);
        boolean parentHandlers = logger.getUseParentHandlers();
        logger.addHandler(handler);
        logger.setUseParentHandlers(false);
        try {
            action.run();
        } finally {
            logger.removeHandler(handler);
            logger.setUseParentHandlers(parentHandlers);
        }
        synchronized (records) {
            return List.copyOf(records);
        }
    }

    private static void fx(Runnable action) {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("The FX thread did not respond");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        Throwable thrown = failure.get();
        if (thrown instanceof Error error) {
            throw error;
        }
        if (thrown instanceof RuntimeException runtime) {
            throw runtime;
        }
    }

    private static <T> T call(Supplier<T> supplier) {
        AtomicReference<T> result = new AtomicReference<>();
        fx(() -> result.set(supplier.get()));
        return result.get();
    }

    // An answer given on the test thread is posted to the FX thread before
    // the answer call returns; two rounds also take what that delivery posts.
    private static void flush() {
        fx(() -> {
        });
        fx(() -> {
        });
    }

    private static void collect(WeakReference<?> reference) throws InterruptedException {
        for (int i = 0; i < 50 && reference.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
    }

    private static void waitFor(String what, BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            if (call(condition::getAsBoolean)) {
                return;
            }
            sleep(10);
        }
        throw new AssertionError("Not reached within " + TIMEOUT_SECONDS + " s: " + what);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
