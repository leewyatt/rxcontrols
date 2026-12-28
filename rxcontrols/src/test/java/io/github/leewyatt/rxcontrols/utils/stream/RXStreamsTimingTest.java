package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The operators that work with time: {@code debounce}, {@code throttle}, {@code throttleLatest} and
 * {@code RXStreams.interval}.
 */
class RXStreamsTimingTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Recorder<String> recorder = new Recorder<>();

    // ==================== debounce ====================

    @Test
    void debounceEmitsOnlyTheLastValueOfABurst() {
        onFx(() -> {
            input.debounce(Duration.millis(150)).subscribe(recorder::onNext, recorder::onError);
            input.emit("a");
            input.emit("ab");
            input.emit("abc");
        });
        assertTrue(recorder.values.isEmpty(), "nothing is emitted before the quiet period has passed");

        waitUntil(() -> !recorder.values.isEmpty());
        sleep(300);
        flushFx();
        assertEquals(List.of("abc"), recorder.values);
    }

    @Test
    void debounceRestartsTheQuietPeriodOnEveryValue() {
        onFx(() -> {
            input.debounce(Duration.millis(400)).subscribe(recorder::onNext, recorder::onError);
            input.emit("first");
        });
        sleep(250);
        onFx(() -> input.emit("second"));
        sleep(250);
        flushFx();
        assertTrue(recorder.values.isEmpty(), "500 ms after the first value, but only 250 ms after the second");

        waitUntil(() -> !recorder.values.isEmpty());
        assertEquals(List.of("second"), recorder.values);
    }

    @Test
    void debouncePassesNullValues() {
        onFx(() -> {
            input.debounce(Duration.millis(50)).subscribe(recorder::onNext, recorder::onError);
            input.emit(null);
        });
        waitUntil(() -> !recorder.values.isEmpty());

        assertEquals(Arrays.asList((String) null), recorder.values);
    }

    @Test
    void debounceEmitsNothingAfterUnsubscribe() {
        onFx(() -> {
            RXSubscription subscription = input.debounce(Duration.millis(100))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("pending");
            subscription.unsubscribe();
        });
        sleep(300);
        flushFx();

        assertTrue(recorder.values.isEmpty());
    }

    @Test
    void aPendingDebounceDoesNotRunDownstreamOperatorsAfterUnsubscribe() {
        List<String> mapped = new ArrayList<>();
        onFx(() -> {
            RXSubscription subscription = input.debounce(Duration.millis(100))
                    .map(value -> {
                        mapped.add(value);
                        return value;
                    })
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("pending");
            subscription.unsubscribe();
        });
        sleep(300);
        flushFx();

        assertTrue(mapped.isEmpty(), "the timer must be stopped, not merely silenced at the end of the pipeline");
    }

    @Test
    void debouncePassesErrorsThroughImmediately() {
        onFx(() -> {
            input.debounce(Duration.millis(100)).subscribe(recorder::onNext, recorder::onError);
            input.emitError(new IllegalStateException("upstream"));
        });

        assertEquals(1, recorder.errors.size());
    }

    // ==================== throttle ====================

    @Test
    void throttleEmitsTheFirstValueAndDropsTheRestOfTheWindow() {
        onFx(() -> {
            input.throttle(Duration.millis(300)).subscribe(recorder::onNext, recorder::onError);
            input.emit("1");
            input.emit("2");
            input.emit("3");
        });
        assertEquals(List.of("1"), recorder.values);

        sleep(450);
        onFx(() -> {
            input.emit("4");
            input.emit("5");
        });
        assertEquals(List.of("1", "4"), recorder.values);
    }

    @Test
    void throttleLatestEmitsTheFirstValueImmediatelyAndTheLastOneWhenTheWindowEnds() {
        onFx(() -> {
            input.throttleLatest(Duration.millis(200)).subscribe(recorder::onNext, recorder::onError);
            input.emit("1");
            input.emit("2");
            input.emit("3");
        });
        assertEquals(List.of("1"), recorder.values);

        waitUntil(() -> recorder.values.size() == 2);
        sleep(500);
        flushFx();
        assertEquals(List.of("1", "3"), recorder.values);
    }

    @Test
    void throttleLatestDoesNotRepeatASingleValue() {
        onFx(() -> {
            input.throttleLatest(Duration.millis(100)).subscribe(recorder::onNext, recorder::onError);
            input.emit("only");
        });
        sleep(350);
        flushFx();

        assertEquals(List.of("only"), recorder.values);
    }

    @Test
    void throttleLatestOpensANewWindowAfterAQuietOne() {
        onFx(() -> {
            input.throttleLatest(Duration.millis(100)).subscribe(recorder::onNext, recorder::onError);
            input.emit("1");
        });
        sleep(350);
        onFx(() -> input.emit("2"));

        assertEquals(List.of("1", "2"), recorder.values);
    }

    @Test
    void throttleLatestEmitsNothingAfterUnsubscribe() {
        onFx(() -> {
            RXSubscription subscription = input.throttleLatest(Duration.millis(100))
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("1");
            input.emit("2");
            subscription.unsubscribe();
        });
        sleep(300);
        flushFx();

        assertEquals(List.of("1"), recorder.values);
    }

    @Test
    void aPendingThrottleWindowDoesNotRunDownstreamOperatorsAfterUnsubscribe() {
        List<String> mapped = new ArrayList<>();
        onFx(() -> {
            RXSubscription subscription = input.throttleLatest(Duration.millis(100))
                    .map(value -> {
                        mapped.add(value);
                        return value;
                    })
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("1");
            input.emit("2");
            subscription.unsubscribe();
        });
        sleep(300);
        flushFx();

        assertEquals(List.of("1"), mapped);
    }

    // ==================== interval ====================

    @Test
    void intervalEmitsARunningCountUntilUnsubscribed() {
        Recorder<Long> ticks = new Recorder<>();
        RXSubscription[] subscription = new RXSubscription[1];
        onFx(() -> subscription[0] = RXStreams.interval(Duration.millis(50)).subscribe(ticks::onNext, ticks::onError));
        waitUntil(() -> ticks.values.size() >= 3);
        onFx(() -> subscription[0].unsubscribe());
        int countAtUnsubscribe = ticks.values.size();
        sleep(250);
        flushFx();

        assertEquals(List.of(0L, 1L, 2L), ticks.values.subList(0, 3));
        assertEquals(countAtUnsubscribe, ticks.values.size());
    }

    // ==================== Arguments ====================

    @Test
    void aZeroDurationDisablesTheOperator() {
        assertSame(input, input.debounce(Duration.ZERO));
        assertSame(input, input.throttle(Duration.ZERO));
        assertSame(input, input.throttleLatest(Duration.ZERO));
    }

    @Test
    void invalidDurationsAreRejectedWhenTheOperatorIsCreated() {
        assertThrows(NullPointerException.class, () -> input.debounce(null));
        assertThrows(IllegalArgumentException.class, () -> input.debounce(Duration.millis(-1)));
        assertThrows(IllegalArgumentException.class, () -> input.debounce(Duration.INDEFINITE));
        assertThrows(IllegalArgumentException.class, () -> input.debounce(Duration.UNKNOWN));
        assertThrows(IllegalArgumentException.class, () -> input.throttle(Duration.millis(-1)));
        assertThrows(IllegalArgumentException.class, () -> input.throttleLatest(Duration.INDEFINITE));
        assertThrows(IllegalArgumentException.class,
                () -> input.switchMapAsync(Duration.millis(-1), value -> null));
        assertThrows(IllegalArgumentException.class, () -> RXStreams.interval(Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> RXStreams.interval(Duration.INDEFINITE));
    }
}
