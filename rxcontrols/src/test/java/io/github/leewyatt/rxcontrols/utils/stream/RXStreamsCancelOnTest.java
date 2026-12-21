package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.lang.Thread.UncaughtExceptionHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code cancelOn}: a signal that cancels the work of an asynchronous operator without ending the subscription.
 */
class RXStreamsCancelOnTest extends RXStreamsTestBase {

    private static final long DELAY_MILLIS = 150;

    private final RXSubject<String> input = RXStreams.subject();
    private final RXSubject<String> cancel = RXStreams.subject();
    private final Map<String, CompletableFuture<String>> requests = new HashMap<>();
    private final List<String> started = new ArrayList<>();
    /** Busy changes, values and errors in the order in which they were received. */
    private final List<String> log = new ArrayList<>();
    private final RXSubscription[] subscription = {RXSubscription.EMPTY};

    private CompletableFuture<String> request(String key) {
        started.add(key);
        return requests.computeIfAbsent(key, k -> new CompletableFuture<>());
    }

    /** A request that ignores {@code cancel}, so that it can still complete after it has been cancelled. */
    private CompletableFuture<String> stubbornRequest(String key) {
        started.add(key);
        return requests.computeIfAbsent(key, k -> uncancellable());
    }

    private void onBusy(boolean busy) {
        log.add("busy:" + busy);
    }

    private void onNext(String value) {
        log.add("value:" + value);
    }

    private void onError(Throwable error) {
        log.add("error:" + error.getMessage());
    }

    private void complete(String key) {
        completeInBackground(requests.get(key), key + "-result");
        flushFx();
    }

    // ==================== switchMapAsync ====================

    @Test
    void aSignalCancelsTheRunningTaskAndReportsIdle() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
        });

        assertTrue(requests.get("a").isCancelled());
        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void theLateResultOfACancelledTaskIsDropped() {
        onFx(() -> {
            input.switchMapAsync(this::stubbornRequest, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
        });
        complete("a");

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void theLateErrorOfACancelledTaskIsDropped() {
        onFx(() -> {
            input.switchMapAsync(this::stubbornRequest, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
        });
        failInBackground(requests.get("a"), new IllegalStateException("a failed"));
        flushFx();

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void aResultAlreadyQueuedForDeliveryIsDroppedByASignal() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            // The task completes now: its hand-over is queued behind this very FX task.
            completeInBackground(requests.get("a"), "a-result");
            cancel.emit("esc");
        });
        flushFx();

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void aSignalDuringTheDelayDropsTheValueBeforeTheMapperIsCalled() {
        onFx(() -> {
            input.switchMapAsync(Duration.millis(DELAY_MILLIS), this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
        });
        sleep(DELAY_MILLIS * 2);
        flushFx();

        assertTrue(started.isEmpty());
        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void theNextValueStartsWorkAsUsualAfterASignal() {
        onFx(() -> {
            input.switchMapAsync(Duration.millis(DELAY_MILLIS), this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
            input.emit("b");
        });
        waitUntil(() -> started.contains("b"));
        complete("b");

        assertEquals(List.of("b"), started);
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false", "value:b-result"), log);
    }

    @Test
    void aSignalWhileIdleDoesNothing() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            cancel.emit("before the first value");
            input.emit("a");
        });
        complete("a");
        onFx(() -> cancel.emit("after the result"));

        assertEquals(List.of("busy:true", "busy:false", "value:a-result"), log);
    }

    @Test
    void aSignalDoesNotRestartASourceThatEmitsItsCurrentValue() {
        StringProperty text = new SimpleStringProperty("a");
        onFx(() -> {
            RXStreams.values(text, true).switchMapAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            cancel.emit("stop");
        });

        assertEquals(List.of("a"), started);
        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void aValueHeldBackByAnOperatorAboveIsNotCancelled() {
        onFx(() -> {
            input.debounce(Duration.millis(DELAY_MILLIS)).switchMapAsync(this::request, this::onBusy)
                    .cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
        });
        waitUntil(() -> started.contains("a"));

        assertEquals(List.of("busy:true"), log);
    }

    // ==================== The other strategies ====================

    @Test
    void exhaustAcceptsTheNextValueRightAfterASignal() {
        onFx(() -> {
            input.exhaustMapAsync(this::stubbornRequest, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("ignored");
            cancel.emit("cancel button");
            input.emit("b");
        });
        failInBackground(requests.get("a"), new IllegalStateException("a failed late"));
        complete("b");

        assertEquals(List.of("a", "b"), started);
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false", "value:b-result"), log);
    }

    @Test
    void exhaustLatestDropsTheRunningTaskAndTheRetainedValue() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::stubbornRequest, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("retained");
            cancel.emit("discard");
        });
        complete("a");
        assertEquals(List.of("a"), started);
        assertEquals(List.of("busy:true", "busy:false"), log);

        onFx(() -> input.emit("b"));
        complete("b");
        assertEquals(List.of("a", "b"), started);
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false", "value:b-result"), log);
    }

    @Test
    void flatCancelsEveryRunningTask() {
        onFx(() -> {
            input.flatMapAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            cancel.emit("folder changed");
            input.emit("c");
        });

        assertTrue(requests.get("a").isCancelled());
        assertTrue(requests.get("b").isCancelled());
        assertFalse(requests.get("c").isCancelled());
    }

    @Test
    void flatStaysBusyForNewWorkWhileCancelledTasksCompleteLate() {
        onFx(() -> {
            input.flatMapAsync(this::stubbornRequest, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            cancel.emit("folder changed");
            input.emit("c");
        });
        complete("a");
        complete("b");
        assertEquals(List.of("busy:true", "busy:false", "busy:true"), log);

        complete("c");
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false", "value:c-result"), log);
    }

    // ==================== The signal stream ====================

    @Test
    void severalSignalsCanBeChained() {
        RXSubject<Integer> other = RXStreams.subject();
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).cancelOn(cancel).cancelOn(other)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("first signal");
            input.emit("b");
            other.emit(2);
        });

        assertTrue(requests.get("a").isCancelled());
        assertTrue(requests.get("b").isCancelled());
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false"), log);
    }

    @Test
    void theStreamItIsCalledOnIsLeftUnchanged() {
        RXTaskStream<String> results = input.switchMapAsync(this::request);
        onFx(() -> {
            results.cancelOn(cancel);
            results.subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("not a signal of this stream");
        });
        complete("a");

        assertEquals(List.of("value:a-result"), log);
    }

    @Test
    void anErrorOfTheSignalReachesTheSubscriberAndCancelsNothing() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emitError(new IllegalStateException("signal failed"));
        });
        complete("a");

        assertEquals(List.of("busy:true", "error:signal failed", "busy:false", "value:a-result"), log);
    }

    @Test
    void aSignalEmittedOnSubscriptionDoesNotCancelTheWorkStartedOnSubscription() {
        StringProperty text = new SimpleStringProperty("a");
        onFx(() -> RXStreams.values(text, true).switchMapAsync(this::request, this::onBusy)
                .cancelOn(cancel.startWith("emitted on subscription"))
                .subscribe(this::onNext, this::onError));
        complete("a");

        assertEquals(List.of("busy:true", "busy:false", "value:a-result"), log);
    }

    @Test
    void theSignalIsSubscribedAndUnsubscribedWithEverySubscription() {
        List<String> events = new ArrayList<>();
        RXObservableStream<String> signal = RXStreams.create(emitter -> {
            events.add("subscribed");
            return () -> events.add("unsubscribed");
        });
        onFx(() -> {
            RXTaskStream<String> results = input.switchMapAsync(this::request).cancelOn(signal);
            assertTrue(events.isEmpty());

            RXSubscription first = results.subscribe(this::onNext, this::onError);
            RXSubscription second = results.subscribe(this::onNext, this::onError);
            assertEquals(List.of("subscribed", "subscribed"), events);

            first.unsubscribe();
            assertEquals(List.of("subscribed", "subscribed", "unsubscribed"), events);
            second.unsubscribe();
            assertEquals(List.of("subscribed", "subscribed", "unsubscribed", "unsubscribed"), events);
        });
    }

    @Test
    void aNullSignalIsRejected() {
        RXTaskStream<String> results = input.switchMapAsync(this::request);

        assertThrows(NullPointerException.class, () -> results.cancelOn(null));
    }

    // ==================== Re-entrancy ====================

    @Test
    void aSignalFromInsideTheMapperCancelsTheTaskItReturns() {
        onFx(() -> {
            input.switchMapAsync(key -> {
                        cancel.emit("from the mapper");
                        return request(key);
                    }, this::onBusy).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertTrue(requests.get("a").isCancelled());
        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void aSignalFromInsideTheSubscriberKeepsTheRetainedValueFromStarting() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::request, this::onBusy).cancelOn(cancel)
                    .subscribe(value -> {
                        onNext(value);
                        cancel.emit("from the subscriber");
                    }, this::onError);
            input.emit("a");
            input.emit("retained");
        });
        complete("a");

        assertEquals(List.of("a"), started);
        assertEquals(List.of("busy:true", "value:a-result", "busy:false"), log);
    }

    @Test
    void aSignalFromTheIdleCallbackDropsTheOutcomeThatWouldFollow() {
        onFx(() -> {
            input.switchMapAsync(this::request, busy -> {
                        onBusy(busy);
                        if (!busy) {
                            cancel.emit("from the callback");
                        }
                    }).cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        complete("a");

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void aValueEmittedWhileTheTasksAreBeingCancelledIsKept() {
        CompletableFuture<String> emitsWhenCancelled = new CompletableFuture<>() {
            @Override
            public boolean cancel(boolean mayInterruptIfRunning) {
                input.emit("b");
                return super.cancel(mayInterruptIfRunning);
            }
        };
        onFx(() -> {
            input.switchMapAsync(key -> key.equals("a") ? emitsWhenCancelled : request(key), this::onBusy)
                    .cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            cancel.emit("esc");
        });
        complete("b");

        // The state stayed busy from the cancelled task to the one that was started while it was being cancelled.
        assertEquals(List.of("busy:true", "busy:false", "value:b-result"), log);
    }

    @Test
    void aFutureWhoseCancelThrowsDoesNotDisturbTheSignal() {
        List<Throwable> uncaught = new ArrayList<>();
        CompletableFuture<String> failing = new CompletableFuture<>() {
            @Override
            public boolean cancel(boolean mayInterruptIfRunning) {
                throw new IllegalStateException("cancel failed");
            }
        };
        onFx(() -> {
            UncaughtExceptionHandler original = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> uncaught.add(error));
            try {
                input.switchMapAsync(key -> key.equals("a") ? failing : request(key), this::onBusy)
                        .cancelOn(cancel)
                        .subscribe(this::onNext, this::onError);
                input.emit("a");
                cancel.emit("esc");
                input.emit("b");
            } finally {
                Thread.currentThread().setUncaughtExceptionHandler(original);
            }
        });
        complete("b");

        assertEquals(1, uncaught.size());
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false", "value:b-result"), log);
    }

    // ==================== Scenario ====================

    @Test
    void autoCompleteSurvivesEscapeAndAChosenCandidate() {
        onFx(() -> {
            subscription[0] = input.switchMapAsync(Duration.millis(DELAY_MILLIS), this::stubbornRequest, this::onBusy)
                    .cancelOn(cancel)
                    .subscribe(this::onNext, this::onError);
            input.emit("ann");
            cancel.emit("Escape during the delay");
        });
        sleep(DELAY_MILLIS * 2);
        flushFx();
        assertTrue(started.isEmpty());

        onFx(() -> input.emit("an"));
        waitUntil(() -> started.contains("an"));
        onFx(() -> {
            // Choosing a candidate writes its name back into the field before the suggestions are dismissed.
            input.emit("Ann Smith");
            cancel.emit("candidate chosen");
        });
        failInBackground(requests.get("an"), new IllegalStateException("an failed late"));
        sleep(DELAY_MILLIS * 2);
        flushFx();
        assertEquals(List.of("an"), started);
        assertEquals(List.of("busy:true", "busy:false", "busy:true", "busy:false"), log);

        onFx(() -> input.emit("anna"));
        waitUntil(() -> started.contains("anna"));
        complete("anna");
        List<String> expected = List.of("busy:true", "busy:false", "busy:true", "busy:false",
                "busy:true", "busy:false", "value:anna-result");
        assertEquals(expected, log);

        onFx(() -> {
            subscription[0].unsubscribe();
            input.emit("after unsubscribe");
            cancel.emit("after unsubscribe");
        });
        sleep(DELAY_MILLIS * 2);
        flushFx();
        assertEquals(List.of("an", "anna"), started);
        assertEquals(expected, log);
    }
}
