package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code switchMapAsync}: the latest value wins, and the task of an earlier value is cancelled and its
 * outcome dropped.
 */
class RXStreamsSwitchMapAsyncTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Map<String, CompletableFuture<String>> requests = new HashMap<>();
    private final List<String> started = new ArrayList<>();
    private final Recorder<String> recorder = new Recorder<>();

    private CompletableFuture<String> request(String query) {
        started.add(query);
        return requests.computeIfAbsent(query, key -> new CompletableFuture<>());
    }

    private CompletableFuture<String> stubbornRequest(String query) {
        started.add(query);
        return requests.computeIfAbsent(query, key -> uncancellable());
    }

    // ==================== Latest result wins ====================

    @Test
    void onlyTheLatestResultIsDeliveredWhenTasksCompleteOutOfOrder() {
        onFx(() -> {
            input.switchMapAsync(this::stubbornRequest).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            input.emit("B");
        });
        completeInBackground(requests.get("B"), "B-result");
        completeInBackground(requests.get("A"), "A-result");
        flushFx();

        assertEquals(List.of("B-result"), recorder.values);
        assertTrue(recorder.errors.isEmpty());
    }

    @Test
    void aResultAlreadyQueuedForDeliveryIsDroppedWhenANewValueArrives() {
        onFx(() -> {
            input.switchMapAsync(query -> query.equals("A")
                            ? stubbornRequest(query)
                            : CompletableFuture.completedFuture("B-result"))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            // A completes now: its hand-over is queued behind this very FX task.
            completeInBackground(requests.get("A"), "A-result");
            input.emit("B");
        });
        flushFx();

        assertEquals(List.of("B-result"), recorder.values);
    }

    @Test
    void aLateErrorOfAnObsoleteTaskIsDropped() {
        onFx(() -> {
            input.switchMapAsync(this::stubbornRequest).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            input.emit("B");
        });
        failInBackground(requests.get("A"), new IllegalStateException("A failed"));
        completeInBackground(requests.get("B"), "B-result");
        flushFx();

        assertEquals(List.of("B-result"), recorder.values);
        assertTrue(recorder.errors.isEmpty());
    }

    @Test
    void thePreviousTaskIsCancelledWhenANewValueArrives() {
        onFx(() -> {
            input.switchMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            input.emit("B");
        });

        assertTrue(requests.get("A").isCancelled());
        assertFalse(requests.get("B").isCancelled());
        flushFx();
        assertTrue(recorder.errors.isEmpty(), "cancelling an obsolete task is not an error");
    }

    @Test
    void checkingShortInputInsideTheMapperReplacesTheRunningTask() {
        onFx(() -> {
            input.switchMapAsync(query -> query.length() < 3
                            ? CompletableFuture.completedFuture("too short")
                            : stubbornRequest(query))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("abc");
            input.emit("");
        });
        completeInBackground(requests.get("abc"), "result-for-abc");
        flushFx();

        assertEquals(List.of("too short"), recorder.values);
    }

    // ==================== Delivery ====================

    @Test
    void resultsAndErrorsAreDeliveredOnTheFxThread() {
        onFx(() -> {
            input.switchMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
        });
        completeInBackground(requests.get("A"), "A-result");
        flushFx();
        onFx(() -> input.emit("B"));
        failInBackground(requests.get("B"), new IllegalStateException("B failed"));
        flushFx();

        assertEquals(List.of("A-result"), recorder.values);
        assertEquals(1, recorder.errors.size());
        assertEquals(List.of(true, true), recorder.onFxThread);
    }

    @Test
    void anAlreadyCompletedFutureIsDeliveredAfterTheCurrentFxTask() {
        List<String> duringEmit = new ArrayList<>();
        onFx(() -> {
            input.switchMapAsync(query -> CompletableFuture.completedFuture(query + "-result"))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            duringEmit.addAll(recorder.values);
        });
        flushFx();

        assertTrue(duringEmit.isEmpty());
        assertEquals(List.of("A-result"), recorder.values);
    }

    @Test
    void theCauseOfAFailedTaskIsUnwrapped() {
        onFx(() -> {
            input.<String>switchMapAsync(query -> CompletableFuture.supplyAsync(() -> {
                throw new IllegalStateException("network down");
            })).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
        });
        waitUntil(() -> !recorder.errors.isEmpty());

        assertInstanceOf(IllegalStateException.class, recorder.errors.get(0));
        assertEquals("network down", recorder.errors.get(0).getMessage());
    }

    @Test
    void anErrorDoesNotEndTheStream() {
        onFx(() -> {
            input.switchMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
        });
        failInBackground(requests.get("A"), new IllegalStateException("A failed"));
        flushFx();
        onFx(() -> input.emit("B"));
        completeInBackground(requests.get("B"), "B-result");
        flushFx();

        assertEquals(1, recorder.errors.size());
        assertEquals(List.of("B-result"), recorder.values);
    }

    @Test
    void cancellingTheCurrentTaskFromOutsideIsSilent() {
        onFx(() -> {
            input.switchMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            requests.get("A").cancel(true);
        });
        flushFx();
        onFx(() -> input.emit("B"));
        completeInBackground(requests.get("B"), "B-result");
        flushFx();

        assertTrue(recorder.errors.isEmpty());
        assertEquals(List.of("B-result"), recorder.values);
    }

    // ==================== Mapper failures and re-entrancy ====================

    @Test
    void anExceptionThrownByTheMapperGoesToOnErrorAndTheStreamContinues() {
        onFx(() -> {
            input.switchMapAsync(query -> {
                if (query.equals("bad")) {
                    throw new IllegalArgumentException("bad query");
                }
                return request(query);
            }).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            input.emit("bad");
        });
        assertTrue(requests.get("A").isCancelled(), "the failing value still replaced the running task");
        onFx(() -> input.emit("B"));
        completeInBackground(requests.get("B"), "B-result");
        flushFx();

        assertEquals(1, recorder.errors.size());
        assertInstanceOf(IllegalArgumentException.class, recorder.errors.get(0));
        assertEquals(List.of("B-result"), recorder.values);
    }

    @Test
    void aMapperReturningNullIsReportedAsAnError() {
        onFx(() -> {
            input.<String>switchMapAsync(query -> null).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
        });

        assertEquals(1, recorder.errors.size());
        assertInstanceOf(NullPointerException.class, recorder.errors.get(0));
    }

    @Test
    void aValueEmittedFromInsideTheMapperSupersedesTheOuterOne() {
        onFx(() -> {
            input.switchMapAsync(query -> {
                if (query.equals("A")) {
                    input.emit("B");
                }
                return request(query);
            }).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
        });

        assertTrue(requests.get("A").isCancelled(), "the task of the superseded value is cancelled");
        assertFalse(requests.get("B").isCancelled());
        completeInBackground(requests.get("B"), "B-result");
        flushFx();
        assertEquals(List.of("B-result"), recorder.values);

        // The newer task must still be the one that the next value replaces.
        onFx(() -> input.emit("C"));
        completeInBackground(requests.get("C"), "C-result");
        flushFx();
        assertEquals(List.of("B-result", "C-result"), recorder.values);
    }

    // ==================== Unsubscribing ====================

    @Test
    void nothingIsDeliveredAfterUnsubscribeEvenIfTheResultWasAlreadyQueued() {
        onFx(() -> {
            RXSubscription subscription = input.switchMapAsync(this::stubbornRequest)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            completeInBackground(requests.get("A"), "A-result");
            subscription.unsubscribe();
        });
        flushFx();

        assertTrue(recorder.values.isEmpty());
        assertTrue(recorder.errors.isEmpty());
    }

    @Test
    void unsubscribeCancelsTheRunningTask() {
        onFx(() -> {
            RXSubscription subscription = input.switchMapAsync(this::request)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            subscription.unsubscribe();
            subscription.unsubscribe();
        });
        flushFx();

        assertTrue(requests.get("A").isCancelled());
        assertTrue(recorder.errors.isEmpty());
    }

    // ==================== With a delay ====================

    @Test
    void withADelayTheTaskStartsOnlyAfterTheQuietPeriod() {
        onFx(() -> {
            input.switchMapAsync(Duration.millis(200), this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("a");
            input.emit("ab");
            input.emit("abc");
        });
        assertTrue(started.isEmpty(), "no task is started while values keep arriving");

        waitUntil(() -> !started.isEmpty());
        assertEquals(List.of("abc"), started);
    }

    @Test
    void withADelayTheRunningTaskIsInvalidatedAsSoonAsANewValueArrives() {
        onFx(() -> {
            input.switchMapAsync(Duration.millis(300), this::stubbornRequest)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("abc");
        });
        waitUntil(() -> started.contains("abc"));

        // The user keeps typing; the old request returns inside the quiet period of the new input.
        onFx(() -> input.emit("abcd"));
        completeInBackground(requests.get("abc"), "result-for-abc");
        flushFx();
        assertTrue(recorder.values.isEmpty(), "a result for outdated input must not be shown");

        waitUntil(() -> started.contains("abcd"));
        completeInBackground(requests.get("abcd"), "result-for-abcd");
        flushFx();
        assertEquals(List.of("result-for-abcd"), recorder.values);
    }

    @Test
    void withADelayUnsubscribeStopsThePendingStart() {
        onFx(() -> {
            RXSubscription subscription = input.switchMapAsync(Duration.millis(100), this::request)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("abc");
            subscription.unsubscribe();
        });
        sleep(300);
        flushFx();

        assertTrue(started.isEmpty());
    }
}
