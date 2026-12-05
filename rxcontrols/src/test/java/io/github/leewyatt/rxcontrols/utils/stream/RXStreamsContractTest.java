package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.lang.Thread.UncaughtExceptionHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The guarantees that hold for every pipeline: threading, independent subscriptions, and what happens to
 * exceptions thrown by subscriber code.
 */
class RXStreamsContractTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Recorder<String> recorder = new Recorder<>();

    // ==================== Threading ====================

    @Test
    void subscribingOffTheFxThreadIsRejected() {
        assertThrows(IllegalStateException.class, () -> input.subscribe(recorder::onNext));
    }

    @Test
    void unsubscribingOffTheFxThreadIsRejected() {
        RXSubscription[] subscription = new RXSubscription[1];
        onFx(() -> subscription[0] = input.subscribe(recorder::onNext, recorder::onError));

        assertThrows(IllegalStateException.class, () -> subscription[0].unsubscribe());
    }

    // ==================== Unsubscribing ====================

    @Test
    void aSubscriberThatUnsubscribesInsideItsCallbackReceivesNothingMore() {
        RXSubscription[] subscription = new RXSubscription[1];
        onFx(() -> {
            subscription[0] = input.subscribe(value -> {
                recorder.onNext(value);
                subscription[0].unsubscribe();
            });
            input.emit("first");
            input.emit("second");
        });

        assertEquals(List.of("first"), recorder.values);
    }

    @Test
    void unsubscribeReleasesEveryStageOfAPipeline() {
        List<String> log = new ArrayList<>();
        onFx(() -> {
            RXObservableStream<String> source = RXStreams.create(emitter -> () -> log.add("source released"));
            RXSubscription subscription = source
                    .debounce(Duration.millis(100))
                    .map(String::trim)
                    .distinctUntilChanged()
                    .switchMapAsync(Duration.millis(100), CompletableFuture::completedFuture)
                    .throttleLatest(Duration.millis(100))
                    .subscribe(recorder::onNext, recorder::onError);
            subscription.unsubscribe();
        });

        assertEquals(List.of("source released"), log);
    }

    @Test
    void aPipelineEndedByOneOfItsOwnOperatorsRunsNoFurtherCallback() {
        RXSubscription[] subscription = new RXSubscription[1];
        List<String> reachedALaterOperator = new ArrayList<>();
        onFx(() -> {
            subscription[0] = input
                    // A side effect that ends the pipeline, for example by closing the view it belongs to.
                    .doOnNext(value -> subscription[0].unsubscribe())
                    .map(value -> {
                        reachedALaterOperator.add("map");
                        return value;
                    })
                    .doOnNext(value -> reachedALaterOperator.add("doOnNext"))
                    .subscribe(recorder::onNext);
            input.emit("value");
        });

        assertTrue(reachedALaterOperator.isEmpty());
        assertTrue(recorder.values.isEmpty());
    }

    /**
     * Two pipelines on the same source, the first of which ends the second when it receives a value. A source that
     * is in the middle of a delivery still calls the listener of the second pipeline.
     *
     * @return the values that reached an operator of the second pipeline after it had ended
     */
    private List<String> endedByAnEarlierSubscriber(Supplier<RXObservableStream<String>> source, Runnable change) {
        List<String> reachedTheEndedPipeline = new ArrayList<>();
        RXSubscription[] second = {RXSubscription.EMPTY};
        onFx(() -> {
            source.get().subscribe(value -> second[0].unsubscribe());
            second[0] = source.get().doOnNext(reachedTheEndedPipeline::add).subscribe(recorder::onNext);
            change.run();
        });
        return reachedTheEndedPipeline;
    }

    @Test
    void aPipelineEndedWhileAPropertyNotifiesItsListenersRunsNoCallback() {
        StringProperty text = new SimpleStringProperty("");

        List<String> reached = endedByAnEarlierSubscriber(() -> RXStreams.values(text), () -> text.set("changed"));

        assertTrue(reached.isEmpty());
    }

    @Test
    void aPipelineEndedWhileAListNotifiesItsListenersRunsNoCallback() {
        ObservableList<String> items = FXCollections.observableArrayList();

        List<String> reached = endedByAnEarlierSubscriber(
                () -> RXStreams.snapshots(items).map(Object::toString), () -> items.add("added"));

        assertTrue(reached.isEmpty());
    }

    @Test
    void aPipelineEndedWhileASubjectDeliversAValueRunsNoCallback() {
        List<String> reached = endedByAnEarlierSubscriber(() -> input, () -> input.emit("value"));

        assertTrue(reached.isEmpty());
    }

    // ==================== Independent subscriptions ====================

    @Test
    void everySubscriptionHasItsOwnStateAndItsOwnTasks() {
        List<String> started = new ArrayList<>();
        List<CompletableFuture<String>> tasks = new ArrayList<>();
        Recorder<String> second = new Recorder<>();
        RXSubscription[] first = new RXSubscription[1];
        onFx(() -> {
            RXObservableStream<String> pipeline = input
                    .distinctUntilChanged()
                    .switchMapAsync(value -> {
                        started.add(value);
                        CompletableFuture<String> task = new CompletableFuture<>();
                        tasks.add(task);
                        return task;
                    });
            first[0] = pipeline.subscribe(recorder::onNext, recorder::onError);
            pipeline.subscribe(second::onNext, second::onError);
            input.emit("a");
            input.emit("a");
        });
        assertEquals(List.of("a", "a"), started, "one task per subscription, duplicates removed in each");

        onFx(() -> first[0].unsubscribe());
        assertTrue(tasks.get(0).isCancelled());
        completeInBackground(tasks.get(1), "result");
        flushFx();

        assertTrue(recorder.values.isEmpty());
        assertEquals(List.of("result"), second.values);
    }

    // ==================== Subscriber failures ====================

    @Test
    void anExceptionInOnNextGoesToTheUncaughtHandlerAndOtherSubscribersStillReceiveTheValue() {
        List<Throwable> uncaught = new ArrayList<>();
        onFx(() -> withUncaughtHandler(uncaught, () -> {
            input.subscribe(value -> {
                throw new IllegalStateException("broken subscriber");
            }, recorder::onError);
            input.subscribe(recorder::onNext, recorder::onError);
            input.emit("value");
        }));

        assertEquals(1, uncaught.size());
        assertInstanceOf(IllegalStateException.class, uncaught.get(0));
        assertTrue(recorder.errors.isEmpty(), "onError is for upstream errors, not for the subscriber's own bugs");
        assertEquals(List.of("value"), recorder.values);
    }

    @Test
    void anExceptionInOnErrorGoesToTheUncaughtHandler() {
        List<Throwable> uncaught = new ArrayList<>();
        onFx(() -> withUncaughtHandler(uncaught, () -> {
            input.subscribe(recorder::onNext, error -> {
                throw new IllegalStateException("broken error handler");
            });
            input.emitError(new IllegalArgumentException("upstream"));
            input.emit("still alive");
        }));

        assertEquals(1, uncaught.size());
        assertEquals("broken error handler", uncaught.get(0).getMessage());
        assertEquals(List.of("still alive"), recorder.values);
    }

    @Test
    void withoutAnErrorCallbackErrorsGoToTheUncaughtHandler() {
        List<Throwable> uncaught = new ArrayList<>();
        onFx(() -> withUncaughtHandler(uncaught, () -> {
            input.subscribe(recorder::onNext);
            input.emitError(new IllegalArgumentException("upstream"));
        }));

        assertEquals(1, uncaught.size());
        assertInstanceOf(IllegalArgumentException.class, uncaught.get(0));
    }

    @Test
    void aFailingSubscriptionOfAForeignStreamDoesNotInterruptUnsubscribing() {
        List<Throwable> uncaught = new ArrayList<>();
        List<String> cleanedUp = new ArrayList<>();
        RXSubscription failing = () -> {
            throw new IllegalStateException("foreign cleanup failed");
        };
        @SuppressWarnings("unchecked")
        RXObservableStream<String> foreign = (RXObservableStream<String>) Proxy.newProxyInstance(
                RXObservableStream.class.getClassLoader(),
                new Class<?>[] {RXObservableStream.class},
                (proxy, method, arguments) -> failing);
        RXObservableStream<String> own = RXStreams.create(emitter -> () -> cleanedUp.add("own"));

        onFx(() -> withUncaughtHandler(uncaught, () ->
                RXStreams.merge(foreign, own).subscribe(value -> { }).unsubscribe()));

        assertEquals(List.of("own"), cleanedUp);
        assertEquals(1, uncaught.size());
    }

    @Test
    void aPropertyThatFailsToRemoveAListenerDoesNotInterruptUnsubscribing() {
        List<Throwable> uncaught = new ArrayList<>();
        List<String> cleanedUp = new ArrayList<>();
        StringProperty broken = new SimpleStringProperty("") {
            @Override
            public void removeListener(ChangeListener<? super String> listener) {
                super.removeListener(listener);
                throw new IllegalStateException("removeListener failed");
            }
        };
        RXObservableStream<String> own = RXStreams.create(emitter -> () -> cleanedUp.add("own"));

        onFx(() -> withUncaughtHandler(uncaught, () ->
                RXStreams.merge(RXStreams.values(broken), own).subscribe(value -> { }).unsubscribe()));

        assertEquals(List.of("own"), cleanedUp);
        assertEquals(1, uncaught.size());
    }

    private static void withUncaughtHandler(List<Throwable> sink, Runnable action) {
        Thread thread = Thread.currentThread();
        UncaughtExceptionHandler original = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, e) -> sink.add(e));
        try {
            action.run();
        } finally {
            thread.setUncaughtExceptionHandler(original);
        }
    }
}
