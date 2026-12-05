package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code switchMap}: only the inner stream of the latest value is forwarded.
 */
class RXStreamsSwitchMapTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Recorder<String> recorder = new Recorder<>();

    @Test
    void onlyTheLatestInnerStreamIsForwarded() {
        RXSubject<String> first = RXStreams.subject();
        RXSubject<String> second = RXStreams.subject();
        onFx(() -> {
            input.switchMap(key -> key.equals("first") ? first : second)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("first");
            first.emit("1a");
            input.emit("second");
            first.emit("1b");
            second.emit("2a");
        });

        assertEquals(List.of("1a", "2a"), recorder.values);
    }

    @Test
    void thePreviousInnerStreamIsUnsubscribed() {
        List<String> cleanedUp = new ArrayList<>();
        onFx(() -> {
            RXSubscription subscription = input
                    .switchMap(key -> RXStreams.<String>create(emitter -> () -> cleanedUp.add(key)))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            input.emit("B");
            assertEquals(List.of("A"), cleanedUp);
            subscription.unsubscribe();
        });

        assertEquals(List.of("A", "B"), cleanedUp);
    }

    @Test
    void anEmptyInnerStreamReplacesThePreviousOneWithoutEmitting() {
        RXSubject<String> inner = RXStreams.subject();
        onFx(() -> {
            input.switchMap(key -> key.isEmpty() ? RXStreams.<String>empty() : inner)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("abc");
            input.emit("");
            inner.emit("late");
        });

        assertTrue(recorder.values.isEmpty());
    }

    @Test
    void aValueEmittedByADownstreamCallbackDuringSubscriptionDoesNotOrphanTheNewerInnerStream() {
        CompletableFuture<String> requestB = uncancellable();
        CompletableFuture<String> requestC = uncancellable();
        onFx(() -> {
            input.switchMap(key -> switch (key) {
                        case "A" -> RXStreams.just("sync-A");
                        case "B" -> RXStreams.fromFuture(requestB);
                        default -> RXStreams.fromFuture(requestC);
                    })
                    .subscribe(value -> {
                        recorder.onNext(value);
                        if (value.equals("sync-A")) {
                            input.emit("B");
                        }
                    }, recorder::onError);
            input.emit("A");
            input.emit("C");
        });
        completeInBackground(requestB, "B-result");
        completeInBackground(requestC, "C-result");
        flushFx();

        assertEquals(List.of("sync-A", "C-result"), recorder.values);
    }

    @Test
    void anExceptionThrownByTheMapperGoesToOnErrorAndTheStreamContinues() {
        onFx(() -> {
            input.switchMap(key -> {
                if (key.equals("bad")) {
                    throw new IllegalArgumentException("bad");
                }
                return RXStreams.just(key + "!");
            }).subscribe(recorder::onNext, recorder::onError);
            input.emit("bad");
            input.emit("good");
        });

        assertEquals(1, recorder.errors.size());
        assertEquals(List.of("good!"), recorder.values);
    }

    @Test
    void aDebounceInsideTheInnerStreamIsStoppedByTheNextValue() {
        onFx(() -> {
            input.switchMap(key -> RXStreams.just(key).debounce(Duration.millis(150)))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("a");
            input.emit("ab");
        });
        waitUntil(() -> !recorder.values.isEmpty());
        sleep(250);
        flushFx();

        assertEquals(List.of("ab"), recorder.values);
    }
}
