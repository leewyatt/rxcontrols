package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.scene.Group;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The sources created by {@link RXStreams}: properties, events, fixed values, custom sources, futures and
 * {@link RXSubject}.
 */
class RXStreamsSourcesTest extends RXStreamsTestBase {

    private final Recorder<String> recorder = new Recorder<>();

    // ==================== values ====================

    @Test
    void valuesEmitsChangesAndOptionallyTheCurrentValue() {
        StringProperty text = new SimpleStringProperty("initial");
        Recorder<String> withCurrent = new Recorder<>();
        onFx(() -> {
            RXStreams.values(text).subscribe(recorder::onNext, recorder::onError);
            RXStreams.values(text, true).subscribe(withCurrent::onNext, withCurrent::onError);
            text.set("changed");
        });

        assertEquals(List.of("changed"), recorder.values);
        assertEquals(List.of("initial", "changed"), withCurrent.values);
    }

    @Test
    void valuesStopsListeningAfterUnsubscribe() {
        StringProperty text = new SimpleStringProperty("initial");
        onFx(() -> {
            RXSubscription subscription = RXStreams.values(text).subscribe(recorder::onNext, recorder::onError);
            text.set("first");
            subscription.unsubscribe();
            text.set("second");
        });

        assertEquals(List.of("first"), recorder.values);
    }

    @Test
    void valuesAcceptsNumberPropertiesAndBindings() {
        IntegerProperty width = new SimpleIntegerProperty(2);
        IntegerProperty height = new SimpleIntegerProperty(3);
        ObservableValue<String> size = Bindings.createStringBinding(
                () -> width.get() + "x" + height.get(), width, height);
        Recorder<Number> numbers = new Recorder<>();
        onFx(() -> {
            RXStreams.<Number>values(width).subscribe(numbers::onNext, numbers::onError);
            RXStreams.values(size, true).subscribe(recorder::onNext, recorder::onError);
            width.set(5);
        });

        assertEquals(List.of(5), numbers.values);
        assertEquals(List.of("2x3", "5x3"), recorder.values);
    }

    @Test
    void aChangeMadeOffTheFxThreadIsReportedAndNotEmitted() {
        StringProperty text = new SimpleStringProperty("initial");
        onFx(() -> RXStreams.values(text).subscribe(recorder::onNext, recorder::onError));

        // JavaFX hands an exception thrown by a listener to the uncaught exception handler of the thread
        // that changed the property.
        List<Throwable> uncaught = new ArrayList<>();
        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler original = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, e) -> uncaught.add(e));
        try {
            text.set("from the test thread");
        } finally {
            thread.setUncaughtExceptionHandler(original);
        }
        flushFx();

        assertEquals(1, uncaught.size());
        assertInstanceOf(IllegalStateException.class, uncaught.get(0));
        assertTrue(recorder.values.isEmpty());
    }

    // ==================== events ====================

    @Test
    void eventsEmitsUntilUnsubscribed() {
        Group node = new Group();
        Recorder<ActionEvent> events = new Recorder<>();
        onFx(() -> {
            RXSubscription subscription = RXStreams.events(node, ActionEvent.ACTION)
                    .subscribe(events::onNext, events::onError);
            Event.fireEvent(node, new ActionEvent());
            Event.fireEvent(node, new ActionEvent());
            subscription.unsubscribe();
            Event.fireEvent(node, new ActionEvent());
        });

        assertEquals(2, events.values.size());
    }

    // ==================== just, empty, create ====================

    @Test
    void justEmitsItsValuesToEverySubscriber() {
        Recorder<String> second = new Recorder<>();
        onFx(() -> {
            RXObservableStream<String> stream = RXStreams.just("a", "b");
            stream.subscribe(recorder::onNext, recorder::onError);
            stream.subscribe(second::onNext, second::onError);
            RXStreams.<String>empty().subscribe(recorder::onNext, recorder::onError);
        });

        assertEquals(List.of("a", "b"), recorder.values);
        assertEquals(List.of("a", "b"), second.values);
    }

    @Test
    void createRunsItsCleanupExactlyOnce() {
        List<String> log = new ArrayList<>();
        onFx(() -> {
            RXSubscription subscription = RXStreams.<String>create(emitter -> {
                emitter.emit("hello");
                emitter.emitError(new IllegalStateException("oops"));
                return () -> log.add("cleanup");
            }).subscribe(recorder::onNext, recorder::onError);
            subscription.unsubscribe();
            subscription.unsubscribe();
        });

        assertEquals(List.of("hello"), recorder.values);
        assertEquals(1, recorder.errors.size());
        assertEquals(List.of("cleanup"), log);
    }

    @Test
    void anEmitterFromCreatePassesNothingOnAfterUnsubscribe() {
        List<RXEmitter<String>> captured = new ArrayList<>();
        List<String> reachedTheOperators = new ArrayList<>();
        onFx(() -> {
            RXSubscription subscription = RXStreams.<String>create(emitter -> {
                        captured.add(emitter);
                        return RXSubscription.EMPTY;
                    })
                    .onErrorReturn("fallback")
                    .doOnNext(reachedTheOperators::add)
                    .subscribe(recorder::onNext, recorder::onError);
            captured.get(0).emit("in time");
            subscription.unsubscribe();
            // What an adapter had queued with Platform.runLater before its listener was removed arrives now.
            captured.get(0).emit("late");
            captured.get(0).emitError(new IllegalStateException("late"));
        });

        assertEquals(List.of("in time"), reachedTheOperators);
    }

    @Test
    void anEmitterFromCreateRejectsBackgroundThreads() {
        List<RXEmitter<String>> captured = new ArrayList<>();
        onFx(() -> RXStreams.<String>create(emitter -> {
            captured.add(emitter);
            return RXSubscription.EMPTY;
        }).subscribe(recorder::onNext, recorder::onError));

        assertThrows(IllegalStateException.class, () -> captured.get(0).emit("from the test thread"));
    }

    // ==================== fromFuture ====================

    @Test
    void fromFutureDeliversOnTheFxThread() {
        CompletableFuture<String> future = new CompletableFuture<>();
        onFx(() -> RXStreams.fromFuture(future).subscribe(recorder::onNext, recorder::onError));
        completeInBackground(future, "done");
        flushFx();

        assertEquals(List.of("done"), recorder.values);
        assertEquals(List.of(true), recorder.onFxThread);
    }

    @Test
    void fromFutureUnwrapsTheCauseOfAFailure() {
        onFx(() -> RXStreams.<String>fromFuture(CompletableFuture.supplyAsync(() -> {
            throw new IllegalStateException("network down");
        })).subscribe(recorder::onNext, recorder::onError));
        waitUntil(() -> !recorder.errors.isEmpty());

        assertInstanceOf(IllegalStateException.class, recorder.errors.get(0));
    }

    @Test
    void fromFutureDoesNotCancelACallerOwnedFutureButDiscardsItsResult() {
        CompletableFuture<String> future = new CompletableFuture<>();
        onFx(() -> {
            RXSubscription subscription = RXStreams.fromFuture(future).subscribe(recorder::onNext, recorder::onError);
            subscription.unsubscribe();
        });
        assertFalse(future.isCancelled());

        completeInBackground(future, "done");
        flushFx();
        assertTrue(recorder.values.isEmpty());
    }

    // ==================== RXSubject ====================

    @Test
    void aSubjectDeliversToEveryCurrentSubscriberWithoutReplay() {
        RXSubject<String> subject = RXStreams.subject();
        Recorder<String> late = new Recorder<>();
        onFx(() -> {
            subject.emit("before anyone listens");
            subject.subscribe(recorder::onNext, recorder::onError);
            subject.emit("one");
            subject.subscribe(late::onNext, late::onError);
            subject.emit("two");
        });

        assertEquals(List.of("one", "two"), recorder.values);
        assertEquals(List.of("two"), late.values);
    }

    @Test
    void emitOffTheFxThreadIsRejected() {
        RXSubject<String> subject = RXStreams.subject();

        assertThrows(IllegalStateException.class, () -> subject.emit("x"));
        assertThrows(IllegalStateException.class, () -> subject.emitError(new IllegalStateException()));
    }

    @Test
    void postDeliversOnlyTheLatestValueOnTheFxThread() throws InterruptedException {
        RXSubject<Integer> progress = RXStreams.subject();
        Recorder<Integer> values = new Recorder<>();
        onFx(() -> progress.subscribe(values::onNext, values::onError));

        // Keep the FX thread busy while a background producer posts a burst of values.
        CountDownLatch fxBlocked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Platform.runLater(() -> {
            fxBlocked.countDown();
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        fxBlocked.await();
        for (int i = 1; i <= 1000; i++) {
            progress.post(i);
        }
        release.countDown();
        flushFx();

        assertEquals(List.of(1000), values.values);
        assertEquals(List.of(true), values.onFxThread);
    }

    @Test
    void postKeepsWorkingAfterADelivery() {
        RXSubject<Integer> progress = RXStreams.subject();
        Recorder<Integer> values = new Recorder<>();
        onFx(() -> progress.subscribe(values::onNext, values::onError));

        progress.post(1);
        flushFx();
        progress.post(2);
        flushFx();

        assertEquals(List.of(1, 2), values.values);
    }
}
