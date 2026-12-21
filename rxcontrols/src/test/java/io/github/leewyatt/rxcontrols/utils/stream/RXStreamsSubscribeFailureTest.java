package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.beans.binding.NumberBinding;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A subscription that fails while it is being set up: {@code subscribe} throws, the caller receives no handle, and
 * so nothing that was set up before the failure may be left behind.
 */
class RXStreamsSubscribeFailureTest extends RXStreamsTestBase {

    private static final long DELAY_MILLIS = 150;
    private static final String FAILURE = "source failed";

    /** What the tracked sources report about their own subscriptions. */
    private final List<String> events = new ArrayList<>();
    /** The values that got past the operator under test. */
    private final List<String> passedOn = new ArrayList<>();
    private final Recorder<String> recorder = new Recorder<>();

    /** A source that records when it is subscribed and when it is released. */
    private RXObservableStream<String> tracked(String name) {
        return RXStreams.create(emitter -> {
            events.add(name + " subscribed");
            return () -> events.add(name + " released");
        });
    }

    /** A source that emits the given values while it is being subscribed, and then fails. */
    private static RXObservableStream<String> failingAfter(String... values) {
        return RXStreams.create(emitter -> {
            for (String value : values) {
                emitter.emit(value);
            }
            throw new IllegalStateException(FAILURE);
        });
    }

    private String passOn(String value) {
        passedOn.add(value);
        return value;
    }

    private void subscribeExpectingTheFailure(RXObservableStream<String> stream) {
        onFx(() -> {
            IllegalStateException thrown = assertThrows(IllegalStateException.class,
                    () -> stream.subscribe(recorder::onNext, recorder::onError));
            assertEquals(FAILURE, thrown.getMessage());
            assertEquals(0, thrown.getSuppressed().length, "releasing what was set up must not fail");
        });
    }

    // ==================== Several sources ====================

    @Test
    void mergeReleasesTheSourcesSubscribedBeforeTheFailingOne() {
        subscribeExpectingTheFailure(RXStreams.merge(tracked("first"), tracked("second"), failingAfter()));

        assertEquals(List.of("first subscribed", "second subscribed", "first released", "second released"), events);
    }

    @Test
    void mergeWithReleasesThisStreamWhenTheOtherOneFails() {
        subscribeExpectingTheFailure(tracked("first").mergeWith(failingAfter()));

        assertEquals(List.of("first subscribed", "first released"), events);
    }

    @Test
    void combineLatestReleasesTheSourcesSubscribedBeforeTheFailingOne() {
        subscribeExpectingTheFailure(RXStreams.combineLatest(tracked("first"), failingAfter(), (a, b) -> a + b));

        assertEquals(List.of("first subscribed", "first released"), events);
    }

    @Test
    void aFailingCancelSignalReleasesTheSignalsSubscribedBeforeIt() {
        RXSubject<String> input = RXStreams.subject();

        subscribeExpectingTheFailure(input.switchMapAsync(key -> new CompletableFuture<String>())
                .cancelOn(tracked("first signal"))
                .cancelOn(failingAfter()));

        assertEquals(List.of("first signal subscribed", "first signal released"), events);
    }

    @Test
    void aFailingUpstreamReleasesTheCancelSignals() {
        subscribeExpectingTheFailure(failingAfter().switchMapAsync(key -> new CompletableFuture<String>())
                .cancelOn(tracked("signal")));

        assertEquals(List.of("signal subscribed", "signal released"), events);
    }

    // ==================== Work started before the failure ====================

    @Test
    void aTaskStartedBeforeTheFailureIsCancelledAndReportedAsEnded() {
        CompletableFuture<String> task = new CompletableFuture<>();
        List<Boolean> busy = new ArrayList<>();

        subscribeExpectingTheFailure(failingAfter("a").switchMapAsync(key -> task, busy::add));

        assertTrue(task.isCancelled());
        assertEquals(List.of(true, false), busy);
    }

    @Test
    void theResultOfATaskStartedBeforeTheFailureIsNotPassedOn() {
        CompletableFuture<String> task = uncancellable();

        subscribeExpectingTheFailure(failingAfter("a").flatMapAsync(key -> task).map(this::passOn));
        completeInBackground(task, "late");
        flushFx();

        assertTrue(passedOn.isEmpty());
    }

    @Test
    void debounceDoesNotReleaseAValueReceivedBeforeTheFailure() {
        subscribeExpectingTheFailure(failingAfter("a").debounce(Duration.millis(DELAY_MILLIS)).map(this::passOn));
        sleep(DELAY_MILLIS * 2);
        flushFx();

        assertTrue(passedOn.isEmpty());
    }

    @Test
    void throttleLatestDoesNotReleaseTheLastValueReceivedBeforeTheFailure() {
        subscribeExpectingTheFailure(failingAfter("a", "b").throttleLatest(Duration.millis(DELAY_MILLIS))
                .map(this::passOn));
        sleep(DELAY_MILLIS * 2);
        flushFx();

        // "a" opened the window while the source was still being subscribed; "b" was waiting for its end.
        assertEquals(List.of("a"), passedOn);
    }

    @Test
    void switchMapReleasesTheInnerStreamSubscribedBeforeTheFailure() {
        subscribeExpectingTheFailure(failingAfter("a").switchMap(value -> tracked("inner")));

        assertEquals(List.of("inner subscribed", "inner released"), events);
    }

    // ==================== Sources that emit their current state ====================

    @Test
    void valuesRemovesItsListenerWhenTheFirstValueCannotBeDelivered() {
        StringProperty text = new SimpleStringProperty("initial");

        subscribeExpectingTheFailure(RXStreams.values(text, true).map(this::passOn)
                .switchMap(value -> failingAfter()));
        onFx(() -> text.set("changed"));

        assertEquals(List.of("initial"), passedOn);
    }

    @Test
    void valuesRemovesAListenerThatJavaFxKeptAlthoughAddingItFailed() {
        IntegerProperty dividend = new SimpleIntegerProperty(8);
        IntegerProperty divisor = new SimpleIntegerProperty(2);
        NumberBinding ratio = dividend.divide(divisor);
        // With two listeners in place, JavaFX stores the next one before it asks the binding for its value.
        ratio.addListener(observable -> { });
        ratio.addListener(observable -> { });
        List<Number> passedOnByTheFailedPipeline = new ArrayList<>();

        onFx(() -> {
            divisor.set(0);
            assertThrows(ArithmeticException.class, () -> RXStreams.values(ratio)
                    .doOnNext(passedOnByTheFailedPipeline::add).subscribe(value -> { }));
            divisor.set(2);
            ratio.getValue();
            dividend.set(16);
        });
        // A listener left behind would also reject every change made on another thread from now on.
        List<Throwable> rejected = new ArrayList<>();
        runInBackground(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> rejected.add(error));
            dividend.set(32);
        });

        assertTrue(passedOnByTheFailedPipeline.isEmpty());
        assertTrue(rejected.isEmpty());
    }

    @Test
    void snapshotsRemovesItsListenerWhenTheFirstSnapshotCannotBeDelivered() {
        ObservableList<String> items = FXCollections.observableArrayList("initial");

        subscribeExpectingTheFailure(RXStreams.snapshots(items, true).map(snapshot -> passOn(snapshot.toString()))
                .switchMap(value -> failingAfter()));
        onFx(() -> items.add("changed"));

        assertEquals(List.of("[initial]"), passedOn);
    }

    // ==================== Events that arrive after the failure ====================

    @Test
    void aSourceReleasedAfterTheFailurePassesNothingOnAfterwards() {
        List<RXEmitter<String>> kept = new ArrayList<>();
        RXObservableStream<String> adapter = RXStreams.create(emitter -> {
            kept.add(emitter);
            return RXSubscription.EMPTY;
        });

        subscribeExpectingTheFailure(adapter.map(this::passOn).mergeWith(failingAfter()));
        // An event the adapter had queued with Platform.runLater before it was released.
        onFx(() -> kept.get(0).emit("late value"));

        assertTrue(passedOn.isEmpty());
    }

    @Test
    void aSourceThatFailedPassesNothingOnAfterwards() {
        List<RXEmitter<String>> kept = new ArrayList<>();
        RXObservableStream<String> source = RXStreams.create(emitter -> {
            kept.add(emitter);
            throw new IllegalStateException(FAILURE);
        });

        subscribeExpectingTheFailure(source.map(this::passOn));
        onFx(() -> kept.get(0).emit("late value"));

        assertTrue(passedOn.isEmpty());
    }

    @Test
    void nothingIsDeliveredToASubscriptionThatFailed() {
        // A stream that was not created by this library: nothing between it and the subscriber can drop its events.
        List<Consumer<String>> kept = new ArrayList<>();
        @SuppressWarnings("unchecked")
        RXObservableStream<String> foreign = (RXObservableStream<String>) Proxy.newProxyInstance(
                RXObservableStream.class.getClassLoader(),
                new Class<?>[] {RXObservableStream.class},
                (proxy, method, arguments) -> {
                    kept.add((Consumer<String>) arguments[0]);
                    throw new IllegalStateException(FAILURE);
                });

        subscribeExpectingTheFailure(RXStreams.merge(foreign, tracked("own")));
        onFx(() -> kept.get(0).accept("late value"));

        assertTrue(recorder.values.isEmpty());
    }

    @Test
    void aFailureWhileReleasingIsAttachedToTheOriginalFailure() {
        IllegalStateException original = new IllegalStateException(FAILURE);
        IllegalArgumentException duringRelease = new IllegalArgumentException("release failed");

        PipelineSupport.releaseAfter(original, () -> {
            throw duringRelease;
        });

        assertEquals(List.of(duringRelease), List.of(original.getSuppressed()));
    }
}
