package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.application.Platform;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The busy callback of the asynchronous operators.
 */
class RXStreamsBusyStateTest extends RXStreamsTestBase {

    private static final long DELAY_MILLIS = 150;

    private final RXSubject<String> input = RXStreams.subject();
    private final Map<String, CompletableFuture<String>> requests = new HashMap<>();
    private final List<String> started = new ArrayList<>();
    /** Busy changes, values and errors in the order in which they were received. */
    private final List<String> log = new ArrayList<>();
    private final List<Boolean> busyOnFxThread = new ArrayList<>();
    private final RXSubscription[] subscription = {RXSubscription.EMPTY};

    private CompletableFuture<String> request(String key) {
        started.add(key);
        return requests.computeIfAbsent(key, k -> new CompletableFuture<>());
    }

    private void onBusy(boolean busy) {
        log.add("busy:" + busy);
        busyOnFxThread.add(Platform.isFxApplicationThread());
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
    void switchReportsBusyBeforeTheTaskAndIdleBeforeTheResult() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        assertEquals(List.of("busy:true"), log);

        complete("a");
        assertEquals(List.of("busy:true", "busy:false", "value:a-result"), log);
        assertFalse(busyOnFxThread.contains(false));
    }

    @Test
    void switchStaysBusyWhenATaskIsReplaced() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
        });
        assertEquals(List.of("busy:true"), log);

        complete("b");
        assertEquals(List.of("busy:true", "busy:false", "value:b-result"), log);
    }

    @Test
    void switchIgnoresATaskThatWasReplacedWhileItsResultWasQueued() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            requests.get("a").complete("a-result");
            input.emit("b");
        });
        flushFx();

        assertEquals(List.of("busy:true"), log);
    }

    @Test
    void anAlreadyCompletedFutureStillReportsBusyAndIdle() {
        onFx(() -> {
            input.switchMapAsync(key -> CompletableFuture.completedFuture(key + "-result"), this::onBusy)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        flushFx();

        assertEquals(List.of("busy:true", "busy:false", "value:a-result"), log);
    }

    @Test
    void aFailedTaskReportsIdleBeforeTheError() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        failInBackground(requests.get("a"), new IllegalStateException("failed"));
        flushFx();

        assertEquals(List.of("busy:true", "busy:false", "error:failed"), log);
    }

    @Test
    void aThrowingMapperReportsIdle() {
        onFx(() -> {
            input.<String>switchMapAsync(key -> {
                throw new IllegalArgumentException("bad");
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertEquals(List.of("busy:true", "busy:false", "error:bad"), log);
    }

    @Test
    void aMapperReturningNullReportsIdle() {
        onFx(() -> {
            input.<String>switchMapAsync(key -> null, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertEquals(List.of("busy:true", "busy:false", "error:mapper returned null"), log);
    }

    @Test
    void aTaskCancelledFromOutsideReportsIdleWithoutAnError() {
        onFx(() -> {
            input.switchMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        runInBackground(() -> requests.get("a").cancel(false));
        flushFx();

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    // ==================== switchMapAsync with a delay ====================

    @Test
    void theDelayCountsAsBusy() {
        onFx(() -> {
            input.switchMapAsync(Duration.millis(DELAY_MILLIS), this::request, this::onBusy)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
        });
        assertEquals(List.of("busy:true"), log);
        assertTrue(started.isEmpty());

        waitUntil(() -> started.contains("b"));
        complete("b");
        assertEquals(List.of("b"), started);
        assertEquals(List.of("busy:true", "busy:false", "value:b-result"), log);
    }

    @Test
    void unsubscribingDuringTheDelayReportsIdle() {
        onFx(() -> {
            subscription[0] = input.switchMapAsync(Duration.millis(DELAY_MILLIS), this::request, this::onBusy)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            subscription[0].unsubscribe();
        });
        sleep(DELAY_MILLIS * 2);
        flushFx();

        assertEquals(List.of("busy:true", "busy:false"), log);
        assertTrue(started.isEmpty());
    }

    // ==================== exhaustMapAsync ====================

    @Test
    void exhaustReportsNothingForIgnoredValues() {
        onFx(() -> {
            input.exhaustMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            input.emit("c");
        });
        assertEquals(List.of("busy:true"), log);

        complete("a");
        assertEquals(List.of("busy:true", "busy:false", "value:a-result"), log);

        onFx(() -> input.emit("d"));
        assertEquals(List.of("a", "d"), started);
        assertEquals(List.of("busy:true", "busy:false", "value:a-result", "busy:true"), log);
    }

    // ==================== flatMapAsync ====================

    @Test
    void flatStaysBusyUntilTheLastTaskHasCompleted() {
        onFx(() -> {
            input.flatMapAsync(this::request, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            input.emit("c");
        });
        complete("b");
        failInBackground(requests.get("c"), new IllegalStateException("failed"));
        flushFx();
        assertEquals(List.of("busy:true", "value:b-result", "error:failed"), log);

        runInBackground(() -> requests.get("a").cancel(false));
        flushFx();
        assertEquals(List.of("busy:true", "value:b-result", "error:failed", "busy:false"), log);
    }

    @Test
    void flatStaysBusyWhenAMapperThrowsWhileAnotherTaskRuns() {
        onFx(() -> {
            input.flatMapAsync(key -> {
                if (key.equals("bad")) {
                    throw new IllegalArgumentException("bad");
                }
                return request(key);
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("bad");
        });
        assertEquals(List.of("busy:true", "error:bad"), log);

        complete("a");
        assertEquals(List.of("busy:true", "error:bad", "busy:false", "value:a-result"), log);
    }

    @Test
    void flatCountsEveryValueEvenWhenTheMapperReturnsTheSameFuture() {
        CompletableFuture<String> shared = new CompletableFuture<>();
        onFx(() -> {
            input.flatMapAsync(key -> shared, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
        });
        completeInBackground(shared, "shared");
        flushFx();

        assertEquals(List.of("busy:true", "value:shared", "busy:false", "value:shared"), log);
    }

    // ==================== Unsubscribing ====================

    @Test
    void unsubscribingWhileBusyReportsIdleOnce() {
        onFx(() -> {
            subscription[0] = input.flatMapAsync(this::request, this::onBusy)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            subscription[0].unsubscribe();
            subscription[0].unsubscribe();
        });
        flushFx();

        assertEquals(List.of("busy:true", "busy:false"), log);
        assertTrue(requests.get("a").isCancelled());
        assertTrue(requests.get("b").isCancelled());
    }

    @Test
    void unsubscribingWhileIdleReportsNothing() {
        onFx(() -> {
            subscription[0] = input.switchMapAsync(this::request, this::onBusy)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        complete("a");
        onFx(() -> subscription[0].unsubscribe());

        assertEquals(List.of("busy:true", "busy:false", "value:a-result"), log);
    }

    @Test
    void everySubscriptionReportsItsOwnState() {
        // A task of its own for every subscription: one shared by both would be cancelled for both.
        RXObservableStream<String> results = input.switchMapAsync(key -> new CompletableFuture<String>(),
                this::onBusy);
        onFx(() -> {
            subscription[0] = results.subscribe(this::onNext, this::onError);
            results.subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        assertEquals(List.of("busy:true", "busy:true"), log);

        onFx(() -> subscription[0].unsubscribe());
        flushFx();
        assertEquals(List.of("busy:true", "busy:true", "busy:false"), log);
    }

    // ==================== Re-entrancy ====================

    @Test
    void aValueEmittedFromTheBusyCallbackReplacesTheValueThatCausedIt() {
        onFx(() -> {
            input.switchMapAsync(this::request, busy -> {
                onBusy(busy);
                if (busy && started.isEmpty()) {
                    input.emit("b");
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertEquals(List.of("b"), started);
        assertEquals(List.of("busy:true"), log);
    }

    @Test
    void aValueEmittedFromTheIdleCallbackMakesTheFinishedTaskObsolete() {
        onFx(() -> {
            input.switchMapAsync(this::request, busy -> {
                onBusy(busy);
                if (!busy) {
                    input.emit("b");
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        complete("a");

        assertEquals(List.of("a", "b"), started);
        assertEquals(List.of("busy:true", "busy:false", "busy:true"), log);
    }

    @Test
    void unsubscribingFromTheBusyCallbackStartsNothing() {
        onFx(() -> {
            subscription[0] = input.switchMapAsync(this::request, busy -> {
                onBusy(busy);
                if (busy) {
                    subscription[0].unsubscribe();
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertTrue(started.isEmpty());
        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void unsubscribingFromTheIdleCallbackDeliversNothing() {
        onFx(() -> {
            subscription[0] = input.switchMapAsync(this::request, busy -> {
                onBusy(busy);
                if (!busy) {
                    subscription[0].unsubscribe();
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        complete("a");

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    // ==================== A failing callback ====================

    @Test
    void aThrowingCallbackDoesNotKeepTheResultFromBeingDelivered() {
        List<Throwable> uncaught = new ArrayList<>();
        UncaughtExceptionHandler[] original = new UncaughtExceptionHandler[1];
        onFx(() -> {
            original[0] = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> uncaught.add(error));
            input.switchMapAsync(this::request, busy -> {
                throw new IllegalArgumentException("callback failed");
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        try {
            complete("a");
        } finally {
            onFx(() -> Thread.currentThread().setUncaughtExceptionHandler(original[0]));
        }

        assertEquals(List.of("a"), started);
        assertEquals(List.of("value:a-result"), log);
        assertEquals(2, uncaught.size());
    }

    @Test
    void aFailingCleanupDoesNotKeepUnsubscribeFromReportingIdle() {
        List<Throwable> uncaught = new ArrayList<>();
        List<String> cleanedUp = new ArrayList<>();
        RXEmitter<String>[] source = newEmitterHolder();
        CompletableFuture<String> stubborn = new CompletableFuture<>() {
            @Override
            public boolean cancel(boolean mayInterruptIfRunning) {
                throw new IllegalStateException("cancel failed");
            }
        };
        onFx(() -> {
            UncaughtExceptionHandler original = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> uncaught.add(error));
            try {
                subscription[0] = RXStreams.<String>create(emitter -> {
                            source[0] = emitter;
                            return () -> {
                                cleanedUp.add("source");
                                throw new IllegalStateException("cleanup failed");
                            };
                        })
                        .switchMapAsync(key -> stubborn, this::onBusy)
                        .subscribe(this::onNext, this::onError);
                source[0].emit("a");
                subscription[0].unsubscribe();
            } finally {
                Thread.currentThread().setUncaughtExceptionHandler(original);
            }
        });

        assertEquals(List.of("busy:true", "busy:false"), log);
        assertEquals(List.of("source"), cleanedUp);
        assertEquals(2, uncaught.size());
    }

    @SuppressWarnings("unchecked")
    private static RXEmitter<String>[] newEmitterHolder() {
        return new RXEmitter[1];
    }

    @Test
    void aThrowingCallbackDoesNotKeepUnsubscribeFromCleaningUp() {
        List<Throwable> uncaught = new ArrayList<>();
        onFx(() -> {
            UncaughtExceptionHandler original = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> uncaught.add(error));
            try {
                subscription[0] = input.switchMapAsync(this::request, busy -> {
                    if (!busy) {
                        throw new IllegalArgumentException("callback failed");
                    }
                }).subscribe(this::onNext, this::onError);
                input.emit("a");
                subscription[0].unsubscribe();
                input.emit("b");
            } finally {
                Thread.currentThread().setUncaughtExceptionHandler(original);
            }
        });

        assertEquals(1, uncaught.size());
        assertTrue(requests.get("a").isCancelled());
        assertEquals(List.of("a"), started);
    }
}
