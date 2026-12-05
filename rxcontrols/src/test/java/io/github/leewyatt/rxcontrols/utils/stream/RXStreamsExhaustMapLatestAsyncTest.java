package io.github.leewyatt.rxcontrols.utils.stream;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code exhaustMapLatestAsync}: one task at a time, and the latest value that arrives meanwhile runs next.
 */
class RXStreamsExhaustMapLatestAsyncTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Map<String, CompletableFuture<String>> requests = new HashMap<>();
    private final List<String> started = new ArrayList<>();
    /** Task starts, busy changes, values and errors in the order in which they happened. */
    private final List<String> log = new ArrayList<>();
    private final RXSubscription[] subscription = {RXSubscription.EMPTY};

    private CompletableFuture<String> request(String key) {
        started.add(key);
        log.add("start:" + key);
        return requests.computeIfAbsent(key, k -> new CompletableFuture<>());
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

    private void fail(String key) {
        failInBackground(requests.get(key), new IllegalStateException(key + "-failed"));
        flushFx();
    }

    private void subscribe() {
        subscription[0] = input.exhaustMapLatestAsync(this::request, this::onBusy)
                .subscribe(this::onNext, this::onError);
    }

    // ==================== Strategy ====================

    @Test
    void onlyTheLatestValueRunsAndOnlyAfterTheRunningTask() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::request).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            input.emit("c");
        });
        assertEquals(List.of("start:a"), log);
        assertFalse(requests.get("a").isCancelled());

        complete("a");
        assertEquals(List.of("start:a", "value:a-result", "start:c"), log);

        complete("c");
        assertEquals(List.of("start:a", "value:a-result", "start:c", "value:c-result"), log);
    }

    @Test
    void withoutARetainedValueTheNextValueStartsFromIdle() {
        onFx(() -> {
            subscribe();
            input.emit("a");
        });
        complete("a");
        onFx(() -> input.emit("b"));
        complete("b");

        assertEquals(List.of(
                "busy:true", "start:a", "busy:false", "value:a-result",
                "busy:true", "start:b", "busy:false", "value:b-result"), log);
    }

    @Test
    void theStateStaysBusyFromOneTaskToTheNext() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
        });
        complete("a");
        complete("b");

        assertEquals(List.of(
                "busy:true", "start:a", "value:a-result", "start:b", "busy:false", "value:b-result"), log);
    }

    @Test
    void aValueRetainedDuringTheSecondTaskRunsThird() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
        });
        complete("a");
        onFx(() -> input.emit("c"));
        complete("b");
        complete("c");

        assertEquals(List.of(
                "busy:true", "start:a", "value:a-result", "start:b", "value:b-result", "start:c",
                "busy:false", "value:c-result"), log);
    }

    @Test
    void completedFuturesKeepTheSameOrder() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> {
                log.add("start:" + key);
                return CompletableFuture.completedFuture(key + "-result");
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("b");
            input.emit("c");
        });
        flushFx();
        flushFx();

        assertEquals(List.of(
                "busy:true", "start:a", "value:a-result", "start:c", "busy:false", "value:c-result"), log);
    }

    @Test
    void aNullValueIsRetained() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
            input.emit(null);
        });
        complete("a");

        List<String> expected = new ArrayList<>();
        expected.add("a");
        expected.add(null);
        assertEquals(expected, started);
    }

    @Test
    void anEqualValueIsRetainedAndRunsAgain() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("a");
        });
        complete("a");
        flushFx();

        assertEquals(List.of(
                "busy:true", "start:a", "value:a-result", "start:a", "busy:false", "value:a-result"), log);
    }

    @Test
    void anUpstreamErrorPassesThroughWithoutTouchingTheWork() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
            input.emitError(new IllegalStateException("upstream"));
        });
        complete("a");

        assertEquals(List.of("busy:true", "start:a", "error:upstream", "value:a-result", "start:b"), log);
    }

    // ==================== Failure and cancellation ====================

    @Test
    void theRetainedValueRunsAfterAFailedTask() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
        });
        fail("a");

        assertEquals(List.of("busy:true", "start:a", "error:a-failed", "start:b"), log);
    }

    @Test
    void theRetainedValueRunsAfterATaskCancelledFromOutside() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
        });
        runInBackground(() -> requests.get("a").cancel(false));
        flushFx();

        assertEquals(List.of("busy:true", "start:a", "start:b"), log);
    }

    @Test
    void aMapperThatThrowsForTheRetainedValueLeavesTheOperatorIdle() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> {
                if (key.equals("bad")) {
                    log.add("start:bad");
                    throw new IllegalArgumentException("bad-thrown");
                }
                return request(key);
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("bad");
        });
        complete("a");
        assertEquals(List.of(
                "busy:true", "start:a", "value:a-result", "start:bad", "busy:false", "error:bad-thrown"), log);

        onFx(() -> input.emit("c"));
        assertEquals(List.of("a", "c"), started);
    }

    @Test
    void aMapperThatReturnsNullForTheRetainedValueLeavesTheOperatorIdle() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> key.equals("bad") ? null : request(key), this::onBusy)
                    .subscribe(this::onNext, this::onError);
            input.emit("a");
            input.emit("bad");
        });
        complete("a");
        assertEquals(List.of(
                "busy:true", "start:a", "value:a-result", "busy:false", "error:mapper returned null"), log);

        onFx(() -> input.emit("c"));
        assertEquals(List.of("a", "c"), started);
    }

    @Test
    void aMapperThatEmitsAndThenThrowsIsFollowedByTheEmittedValue() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> {
                if (key.equals("a")) {
                    log.add("start:a");
                    input.emit("b");
                    throw new IllegalArgumentException("a-thrown");
                }
                return request(key);
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertEquals(List.of("busy:true", "start:a", "error:a-thrown", "start:b"), log);
    }

    @Test
    void aChainOfFailingMappersIsWorkedOffInOrder() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> {
                if (key.equals("d")) {
                    return request(key);
                }
                log.add("start:" + key);
                input.emit(String.valueOf((char) (key.charAt(0) + 1)));
                throw new IllegalArgumentException(key + "-thrown");
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertEquals(List.of(
                "busy:true", "start:a", "error:a-thrown", "start:b", "error:b-thrown", "start:c", "error:c-thrown",
                "start:d"), log);
    }

    @Test
    void aValueEmittedFromTheErrorOfAThrowingMapperStartsFromIdle() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> {
                if (key.equals("a")) {
                    log.add("start:a");
                    throw new IllegalArgumentException("a-thrown");
                }
                return request(key);
            }, this::onBusy).subscribe(this::onNext, error -> {
                onError(error);
                input.emit("b");
            });
            input.emit("a");
        });

        assertEquals(List.of(
                "busy:true", "start:a", "busy:false", "error:a-thrown", "busy:true", "start:b"), log);
    }

    // ==================== Re-entrancy ====================

    @Test
    void aValueEmittedFromOnNextReplacesTheRetainedValue() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::request, this::onBusy).subscribe(value -> {
                onNext(value);
                if (value.equals("a-result")) {
                    input.emit("c");
                }
            }, this::onError);
            input.emit("a");
            input.emit("b");
        });
        complete("a");

        assertEquals(List.of("busy:true", "start:a", "value:a-result", "start:c"), log);
    }

    @Test
    void aValueEmittedFromOnErrorReplacesTheRetainedValue() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::request, this::onBusy).subscribe(this::onNext, error -> {
                onError(error);
                input.emit("c");
            });
            input.emit("a");
            input.emit("b");
        });
        fail("a");

        assertEquals(List.of("busy:true", "start:a", "error:a-failed", "start:c"), log);
    }

    @Test
    void unsubscribingFromOnNextDropsTheRetainedValue() {
        onFx(() -> {
            subscription[0] = input.exhaustMapLatestAsync(this::request, this::onBusy).subscribe(value -> {
                onNext(value);
                subscription[0].unsubscribe();
            }, this::onError);
            input.emit("a");
            input.emit("b");
        });
        complete("a");

        assertEquals(List.of("busy:true", "start:a", "value:a-result", "busy:false"), log);
    }

    @Test
    void unsubscribingFromOnErrorDropsTheRetainedValue() {
        onFx(() -> {
            subscription[0] = input.exhaustMapLatestAsync(this::request, this::onBusy)
                    .subscribe(this::onNext, error -> {
                        onError(error);
                        subscription[0].unsubscribe();
                    });
            input.emit("a");
            input.emit("b");
        });
        fail("a");

        assertEquals(List.of("busy:true", "start:a", "error:a-failed", "busy:false"), log);
    }

    @Test
    void unsubscribingFromTheErrorOfAThrowingMapperDropsTheRetainedValue() {
        onFx(() -> {
            subscription[0] = input.exhaustMapLatestAsync(key -> {
                log.add("start:" + key);
                if ("a".equals(key)) {
                    input.emit("b");
                    throw new IllegalArgumentException("a-thrown");
                }
                return new CompletableFuture<String>();
            }, this::onBusy).subscribe(this::onNext, error -> {
                onError(error);
                subscription[0].unsubscribe();
            });
            input.emit("a");
        });

        assertEquals(List.of("busy:true", "start:a", "error:a-thrown", "busy:false"), log);
    }

    @Test
    void aValueEmittedFromTheMapperIsRetained() {
        onFx(() -> {
            input.exhaustMapLatestAsync(key -> {
                if (key.equals("a")) {
                    input.emit("b");
                }
                return request(key);
            }, this::onBusy).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        assertEquals(List.of("busy:true", "start:a"), log);

        complete("a");
        assertEquals(List.of("busy:true", "start:a", "value:a-result", "start:b"), log);
    }

    @Test
    void aValueEmittedFromTheBusyCallbackIsRetained() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::request, busy -> {
                onBusy(busy);
                if (busy) {
                    input.emit("b");
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        assertEquals(List.of("busy:true", "start:a"), log);

        complete("a");
        assertEquals(List.of("busy:true", "start:a", "value:a-result", "start:b"), log);
    }

    @Test
    void aValueEmittedFromTheIdleCallbackStartsBeforeTheOutcomeIsDelivered() {
        onFx(() -> {
            input.exhaustMapLatestAsync(this::request, busy -> {
                onBusy(busy);
                if (!busy && !started.contains("b")) {
                    input.emit("b");
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        complete("a");

        assertEquals(List.of("busy:true", "start:a", "busy:false", "busy:true", "start:b", "value:a-result"), log);
    }

    @Test
    void unsubscribingFromTheBusyCallbackStartsNothing() {
        onFx(() -> {
            subscription[0] = input.exhaustMapLatestAsync(this::request, busy -> {
                onBusy(busy);
                if (busy) {
                    subscription[0].unsubscribe();
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });

        assertEquals(List.of("busy:true", "busy:false"), log);
    }

    @Test
    void unsubscribingFromTheIdleCallbackDeliversNothing() {
        onFx(() -> {
            subscription[0] = input.exhaustMapLatestAsync(this::request, busy -> {
                onBusy(busy);
                if (!busy) {
                    subscription[0].unsubscribe();
                }
            }).subscribe(this::onNext, this::onError);
            input.emit("a");
        });
        complete("a");

        assertEquals(List.of("busy:true", "start:a", "busy:false"), log);
    }

    // ==================== Unsubscribe ====================

    @Test
    void unsubscribeCancelsTheTaskAndDropsTheRetainedValue() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
            subscription[0].unsubscribe();
            subscription[0].unsubscribe();
            input.emit("c");
        });
        flushFx();

        assertTrue(requests.get("a").isCancelled());
        assertEquals(List.of("busy:true", "start:a", "busy:false"), log);
    }

    @Test
    void unsubscribingWhileAnOutcomeIsQueuedDeliversAndStartsNothing() {
        onFx(() -> {
            subscribe();
            input.emit("a");
            input.emit("b");
            requests.get("a").complete("a-result");
            subscription[0].unsubscribe();
        });
        flushFx();

        assertEquals(List.of("busy:true", "start:a", "busy:false"), log);
    }
}
