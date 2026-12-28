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
 * {@code exhaustMapAsync} and {@code flatMapAsync}: what happens to a value that arrives while a task is
 * still running.
 */
class RXStreamsAsyncStrategiesTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Map<String, CompletableFuture<String>> requests = new HashMap<>();
    private final List<String> started = new ArrayList<>();
    private final Recorder<String> recorder = new Recorder<>();

    private CompletableFuture<String> request(String key) {
        started.add(key);
        return requests.computeIfAbsent(key, k -> new CompletableFuture<>());
    }

    // ==================== exhaustMapAsync ====================

    @Test
    void exhaustIgnoresValuesWhileATaskIsRunning() {
        onFx(() -> {
            input.exhaustMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("first");
            input.emit("second");
            input.emit("third");
        });
        assertEquals(List.of("first"), started);
        assertFalse(requests.get("first").isCancelled());

        completeInBackground(requests.get("first"), "first-result");
        flushFx();
        assertEquals(List.of("first-result"), recorder.values);
    }

    @Test
    void exhaustAcceptsANewValueOnceTheTaskHasBeenDelivered() {
        onFx(() -> {
            input.exhaustMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("first");
        });
        completeInBackground(requests.get("first"), "first-result");
        flushFx();
        onFx(() -> input.emit("second"));
        completeInBackground(requests.get("second"), "second-result");
        flushFx();

        assertEquals(List.of("first", "second"), started);
        assertEquals(List.of("first-result", "second-result"), recorder.values);
    }

    @Test
    void exhaustAcceptsANewValueAfterAFailure() {
        onFx(() -> {
            input.exhaustMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("first");
        });
        failInBackground(requests.get("first"), new IllegalStateException("failed"));
        flushFx();
        onFx(() -> input.emit("second"));

        assertEquals(1, recorder.errors.size());
        assertEquals(List.of("first", "second"), started);
    }

    @Test
    void exhaustIsNotLeftBusyWhenTheMapperThrows() {
        onFx(() -> {
            input.exhaustMapAsync(key -> {
                if (key.equals("bad")) {
                    throw new IllegalArgumentException("bad");
                }
                return request(key);
            }).subscribe(recorder::onNext, recorder::onError);
            input.emit("bad");
            input.emit("good");
        });

        assertEquals(1, recorder.errors.size());
        assertEquals(List.of("good"), started);
    }

    @Test
    void exhaustIgnoresAValueEmittedFromInsideTheMapper() {
        onFx(() -> {
            input.exhaustMapAsync(key -> {
                if (key.equals("first")) {
                    input.emit("nested");
                }
                return request(key);
            }).subscribe(recorder::onNext, recorder::onError);
            input.emit("first");
        });

        assertEquals(List.of("first"), started);
    }

    // ==================== flatMapAsync ====================

    @Test
    void flatDeliversEveryResultInOrderOfCompletion() {
        onFx(() -> {
            input.flatMapAsync(this::request).subscribe(recorder::onNext, recorder::onError);
            input.emit("a");
            input.emit("b");
            input.emit("c");
        });
        completeInBackground(requests.get("c"), "c-result");
        completeInBackground(requests.get("a"), "a-result");
        failInBackground(requests.get("b"), new IllegalStateException("b failed"));
        flushFx();

        assertEquals(List.of("c-result", "a-result"), recorder.values);
        assertEquals(1, recorder.errors.size());
    }

    @Test
    void flatCancelsAllRunningTasksOnUnsubscribe() {
        onFx(() -> {
            RXSubscription subscription = input.flatMapAsync(this::request)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("a");
            input.emit("b");
            subscription.unsubscribe();
        });
        flushFx();

        assertTrue(requests.get("a").isCancelled());
        assertTrue(requests.get("b").isCancelled());
        assertTrue(recorder.values.isEmpty());
        assertTrue(recorder.errors.isEmpty());
    }
}
