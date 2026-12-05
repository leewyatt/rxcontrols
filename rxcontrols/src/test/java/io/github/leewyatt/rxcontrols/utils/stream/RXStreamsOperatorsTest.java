package io.github.leewyatt.rxcontrols.utils.stream;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The synchronous operators of {@link RXObservableStream}, and {@code merge} and {@code combineLatest}.
 */
class RXStreamsOperatorsTest extends RXStreamsTestBase {

    private final RXSubject<String> input = RXStreams.subject();
    private final Recorder<String> recorder = new Recorder<>();

    // ==================== Transforming ====================

    @Test
    void mapFilterAndDistinctWorkTogether() {
        onFx(() -> {
            input.map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .distinctUntilChanged()
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit(" a ");
            input.emit("a");
            input.emit("  ");
            input.emit("b");
            input.emit("a");
        });

        assertEquals(List.of("a", "b", "a"), recorder.values);
    }

    @Test
    void distinctUntilChangedTreatsNullAsAValue() {
        onFx(() -> {
            input.distinctUntilChanged().subscribe(recorder::onNext, recorder::onError);
            input.emit(null);
            input.emit(null);
            input.emit("a");
            input.emit(null);
        });

        assertEquals(Arrays.asList(null, "a", null), recorder.values);
    }

    @Test
    void anExceptionInAnOperatorFunctionGoesToOnErrorAndTheValueIsDropped() {
        onFx(() -> {
            input.map(value -> {
                        if (value.equals("bad")) {
                            throw new IllegalArgumentException("map");
                        }
                        return value;
                    })
                    .filter(value -> {
                        if (value.equals("worse")) {
                            throw new IllegalStateException("filter");
                        }
                        return true;
                    })
                    .doOnNext(value -> {
                        if (value.equals("worst")) {
                            throw new UnsupportedOperationException("doOnNext");
                        }
                    })
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("bad");
            input.emit("worse");
            input.emit("worst");
            input.emit("good");
        });

        assertEquals(List.of("good"), recorder.values);
        assertEquals(3, recorder.errors.size());
        assertInstanceOf(IllegalArgumentException.class, recorder.errors.get(0));
        assertInstanceOf(IllegalStateException.class, recorder.errors.get(1));
        assertInstanceOf(UnsupportedOperationException.class, recorder.errors.get(2));
    }

    @Test
    void doOnNextRunsBeforeTheValueIsPassedOn() {
        StringBuilder order = new StringBuilder();
        onFx(() -> {
            input.doOnNext(value -> order.append("side:").append(value).append(' '))
                    .subscribe(value -> order.append("next:").append(value));
            input.emit("x");
        });

        assertEquals("side:x next:x", order.toString());
    }

    @Test
    void startWithEmitsItsValueOnSubscription() {
        onFx(() -> {
            input.startWith("initial").subscribe(recorder::onNext, recorder::onError);
            input.emit("next");
        });

        assertEquals(List.of("initial", "next"), recorder.values);
    }

    @Test
    void onErrorReturnReplacesErrorsAndTheStreamContinues() {
        onFx(() -> {
            input.onErrorReturn("fallback").subscribe(recorder::onNext, recorder::onError);
            input.emit("a");
            input.emitError(new IllegalStateException("boom"));
            input.emit("b");
        });

        assertEquals(List.of("a", "fallback", "b"), recorder.values);
        assertTrue(recorder.errors.isEmpty());
    }

    // ==================== Merging ====================

    @Test
    void mergeForwardsValuesAndErrorsOfAllSources() {
        RXSubject<String> other = RXStreams.subject();
        RXSubject<String> third = RXStreams.subject();
        onFx(() -> {
            RXStreams.merge(input.mergeWith(other), third).subscribe(recorder::onNext, recorder::onError);
            input.emit("1");
            other.emit("2");
            third.emit("3");
            other.emitError(new IllegalStateException("boom"));
            input.emit("4");
        });

        assertEquals(List.of("1", "2", "3", "4"), recorder.values);
        assertEquals(1, recorder.errors.size());
    }

    // ==================== Combining ====================

    @Test
    void combineLatestWaitsForAllSourcesAndThenFollowsEveryChange() {
        RXSubject<Integer> numbers = RXStreams.subject();
        onFx(() -> {
            RXStreams.combineLatest(input, numbers, (text, number) -> text + number)
                    .subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            numbers.emit(1);
            input.emit("B");
            numbers.emit(2);
        });

        assertEquals(List.of("A1", "B1", "B2"), recorder.values);
    }

    @Test
    void combineLatestSupportsThreeFourAndFiveSources() {
        RXSubject<String> a = RXStreams.subject();
        RXSubject<String> b = RXStreams.subject();
        RXSubject<String> c = RXStreams.subject();
        RXSubject<String> d = RXStreams.subject();
        RXSubject<String> e = RXStreams.subject();
        Recorder<String> three = new Recorder<>();
        Recorder<String> four = new Recorder<>();
        Recorder<String> five = new Recorder<>();
        onFx(() -> {
            RXStreams.combineLatest(a, b, c, (x, y, z) -> x + y + z).subscribe(three::onNext);
            RXStreams.combineLatest(a, b, c, d, (w, x, y, z) -> w + x + y + z).subscribe(four::onNext);
            RXStreams.combineLatest(a, b, c, d, e, (v, w, x, y, z) -> v + w + x + y + z).subscribe(five::onNext);
            a.emit("a");
            b.emit("b");
            c.emit("c");
            d.emit("d");
            e.emit("e");
            a.emit("A");
        });

        assertEquals(List.of("abc", "Abc"), three.values);
        assertEquals(List.of("abcd", "Abcd"), four.values);
        assertEquals(List.of("abcde", "Abcde"), five.values);
    }

    @Test
    void combineLatestOfAListEmitsUnmodifiableSnapshots() {
        RXSubject<String> other = RXStreams.subject();
        Recorder<List<String>> lists = new Recorder<>();
        onFx(() -> {
            RXStreams.combineLatest(input, other).subscribe(lists::onNext, lists::onError);
            input.emit("a");
            other.emit(null);
            input.emit("b");
        });

        assertEquals(List.of(Arrays.asList("a", null), Arrays.asList("b", null)), lists.values);
        assertThrows(UnsupportedOperationException.class, () -> lists.values.get(0).add("x"));
    }

    @Test
    void combineLatestWorksWithStartWithForAnImmediateFirstValue() {
        RXSubject<Integer> numbers = RXStreams.subject();
        onFx(() -> {
            RXStreams.combineLatest(input.startWith("A"), numbers.startWith(0), (text, number) -> text + number)
                    .subscribe(recorder::onNext, recorder::onError);
            numbers.emit(1);
        });

        assertEquals(List.of("A0", "A1"), recorder.values);
    }

    @Test
    void anExceptionInTheCombinerGoesToOnError() {
        RXSubject<Integer> numbers = RXStreams.subject();
        onFx(() -> {
            RXStreams.<String, Integer, String>combineLatest(input, numbers, (text, number) -> {
                throw new IllegalStateException("combiner");
            }).subscribe(recorder::onNext, recorder::onError);
            input.emit("A");
            numbers.emit(1);
        });

        assertEquals(1, recorder.errors.size());
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> input.map(null));
        assertThrows(NullPointerException.class, () -> input.filter(null));
        assertThrows(NullPointerException.class, () -> input.doOnNext(null));
        assertThrows(NullPointerException.class, () -> input.mergeWith(null));
        assertThrows(NullPointerException.class, () -> input.switchMap(null));
        assertThrows(NullPointerException.class, () -> input.switchMapAsync(null));
        assertThrows(NullPointerException.class, () -> RXStreams.combineLatest(input, null, (a, b) -> a));
        assertThrows(IllegalArgumentException.class, () -> RXStreams.<String>combineLatest());
    }
}
