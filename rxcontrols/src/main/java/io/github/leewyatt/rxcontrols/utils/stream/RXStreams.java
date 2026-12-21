package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Creates streams of values and events on the JavaFX Application Thread.
 *
 * <p>For communication between components, share an {@link RXSubject} created by {@link #subject()}.
 * For an existing JavaFX event, use {@link #events(Node, EventType)} to observe it directly.
 *
 * <p>For example, a search can start from a text property and discard stale answers.
 *
 * <pre>{@code
 * RXSubscription search = RXStreams.values(searchField.textProperty())
 *         .debounce(Duration.millis(300))
 *         .map(String::trim)
 *         .distinctUntilChanged()
 *         .switchMapAsync(query -> query.length() < 3
 *                 ? CompletableFuture.completedFuture(List.<String>of())
 *                 : api.search(query))
 *         .subscribe(results -> listView.getItems().setAll(results),
 *                    error -> statusLabel.setText(error.getMessage()));
 *
 * // when the view goes away
 * search.unsubscribe();
 * }</pre>
 *
 * @see RXObservableStream
 */
public final class RXStreams {

    private RXStreams() {
    }

    // ==================== Properties ====================

    /**
     * Creates a stream of the future values of an observable value.
     *
     * @param observable the property or binding to observe
     * @param <T>        the value type
     * @return a stream that emits each new value
     * @throws NullPointerException if {@code observable} is {@code null}
     */
    public static <T> RXObservableStream<T> values(ObservableValue<? extends T> observable) {
        return values(observable, false);
    }

    /**
     * Creates a stream of the values of an observable value.
     *
     * <p>The observable must only change on the JavaFX Application Thread. A change made on another thread is not
     * emitted; it is reported as an {@code IllegalStateException} to that thread's uncaught exception handler.
     *
     * @param observable  the property or binding to observe
     * @param emitCurrent whether the current value is emitted on subscription
     * @param <T>         the value type
     * @return a stream that emits each new value
     * @throws NullPointerException if {@code observable} is {@code null}
     */
    public static <T> RXObservableStream<T> values(ObservableValue<? extends T> observable, boolean emitCurrent) {
        Objects.requireNonNull(observable, "observable cannot be null");
        return AbstractStream.of(downstream -> {
            SourceSubscription<T> subscription = new SourceSubscription<>(downstream);
            ChangeListener<T> listener = (source, oldValue, newValue) -> {
                PipelineSupport.checkFxThread("Changing a property observed by RXStreams");
                subscription.emit(newValue);
            };
            subscription.onEnd(() -> observable.removeListener(listener));
            try {
                // Adding the listener can fail as well, and after JavaFX has stored it: a binding is asked for
                // its value at this point, and computing that value may throw.
                observable.addListener(listener);
                if (emitCurrent) {
                    subscription.emit(observable.getValue());
                }
            } catch (RuntimeException | Error e) {
                // The caller receives no handle, so the listener has to be removed here.
                PipelineSupport.releaseAfter(e, subscription);
                throw e;
            }
            return subscription;
        });
    }

    // ==================== Lists ====================

    /**
     * Creates a stream of the future contents of an observable list.
     *
     * @param list the list to observe
     * @param <E>  the element type
     * @return a stream that emits a snapshot of the list after each change
     * @throws NullPointerException if {@code list} is {@code null}
     * @see #snapshots(ObservableList, boolean)
     */
    public static <E> RXObservableStream<List<E>> snapshots(ObservableList<? extends E> list) {
        return snapshots(list, false);
    }

    /**
     * Creates a stream of the contents of an observable list. One snapshot is emitted for every notification the
     * list sends to a {@code ListChangeListener}, whether it describes one change or several, and whether elements
     * were added, removed, replaced, reordered or, for a list created with an extractor, updated.
     *
     * <p>A snapshot is an unmodifiable, shallow copy. Later changes to the list do not show in it, so it can pass
     * through {@code debounce} or be handed to a task. The elements themselves are not copied: a snapshot holds
     * the same objects as the list. Whether they can be read on another thread is up to the caller, and
     * {@code distinctUntilChanged} cannot see a change inside an element, because the previous snapshot holds the
     * same, already changed object. Map the snapshot to immutable values first where that matters.
     *
     * <p>Copying takes time proportional to the size of the list. For incremental processing of a large list use
     * a {@code ListChangeListener} directly.
     *
     * <p>The list must only change on the JavaFX Application Thread. A change made on another thread is not
     * emitted; it is reported as an {@code IllegalStateException} to that thread's uncaught exception handler.
     *
     * @param list        the list to observe
     * @param emitCurrent whether the current contents are emitted on subscription
     * @param <E>         the element type
     * @return a stream that emits a snapshot of the list after each change
     * @throws NullPointerException if {@code list} is {@code null}
     */
    public static <E> RXObservableStream<List<E>> snapshots(ObservableList<? extends E> list, boolean emitCurrent) {
        Objects.requireNonNull(list, "list cannot be null");
        return AbstractStream.of(downstream -> {
            SourceSubscription<List<E>> subscription = new SourceSubscription<>(downstream);
            ListChangeListener<E> listener = change -> {
                PipelineSupport.checkFxThread("Changing a list observed by RXStreams");
                subscription.emit(snapshotOf(list));
            };
            subscription.onEnd(() -> list.removeListener(listener));
            try {
                list.addListener(listener);
                if (emitCurrent) {
                    subscription.emit(snapshotOf(list));
                }
            } catch (RuntimeException | Error e) {
                // The caller receives no handle, so the listener has to be removed here.
                PipelineSupport.releaseAfter(e, subscription);
                throw e;
            }
            return subscription;
        });
    }

    private static <E> List<E> snapshotOf(List<? extends E> list) {
        return Collections.unmodifiableList(new ArrayList<>(list));
    }

    // ==================== Events ====================

    /**
     * Creates a stream of the events a node receives.
     *
     * @param node      the event target
     * @param eventType the type of event to listen for
     * @param <E>       the event type
     * @return a stream of events
     * @throws NullPointerException if {@code node} or {@code eventType} is {@code null}
     */
    public static <E extends Event> RXObservableStream<E> events(Node node, EventType<E> eventType) {
        Objects.requireNonNull(node, "node cannot be null");
        Objects.requireNonNull(eventType, "eventType cannot be null");
        return AbstractStream.of(downstream -> {
            EventHandler<E> handler = downstream::emit;
            node.addEventHandler(eventType, handler);
            return () -> node.removeEventHandler(eventType, handler);
        });
    }

    /**
     * Creates a stream of the events a scene receives.
     *
     * @param scene     the event target
     * @param eventType the type of event to listen for
     * @param <E>       the event type
     * @return a stream of events
     * @throws NullPointerException if {@code scene} or {@code eventType} is {@code null}
     */
    public static <E extends Event> RXObservableStream<E> events(Scene scene, EventType<E> eventType) {
        Objects.requireNonNull(scene, "scene cannot be null");
        Objects.requireNonNull(eventType, "eventType cannot be null");
        return AbstractStream.of(downstream -> {
            EventHandler<E> handler = downstream::emit;
            scene.addEventHandler(eventType, handler);
            return () -> scene.removeEventHandler(eventType, handler);
        });
    }

    /**
     * Creates a stream of the events a window receives.
     *
     * @param window    the event target
     * @param eventType the type of event to listen for
     * @param <E>       the event type
     * @return a stream of events
     * @throws NullPointerException if {@code window} or {@code eventType} is {@code null}
     */
    public static <E extends Event> RXObservableStream<E> events(Window window, EventType<E> eventType) {
        Objects.requireNonNull(window, "window cannot be null");
        Objects.requireNonNull(eventType, "eventType cannot be null");
        return AbstractStream.of(downstream -> {
            EventHandler<E> handler = downstream::emit;
            window.addEventHandler(eventType, handler);
            return () -> window.removeEventHandler(eventType, handler);
        });
    }

    // ==================== Time ====================

    /**
     * Creates a stream that emits a running count (0, 1, 2, ...) at a fixed interval. The first value is emitted
     * one interval after subscription; add {@code startWith(...)} for an immediate first value.
     *
     * <p>For polling, combine it with {@link RXObservableStream#exhaustMapAsync} so that a slow request is not
     * restarted by the next tick.
     *
     * @param period the time between two values; must be positive
     * @return a stream of ticks
     * @throws NullPointerException     if {@code period} is {@code null}
     * @throws IllegalArgumentException if {@code period} is not a positive, finite duration
     */
    public static RXObservableStream<Long> interval(Duration period) {
        PipelineSupport.requireValid(period, "period");
        if (period.equals(Duration.ZERO)) {
            throw new IllegalArgumentException("period must be positive");
        }
        return AbstractStream.of(downstream -> {
            long[] count = {0};
            Timeline timeline = new Timeline(new KeyFrame(period, event -> downstream.emit(count[0]++)));
            timeline.setCycleCount(Animation.INDEFINITE);
            timeline.play();
            return timeline::stop;
        });
    }

    // ==================== Fixed and manual sources ====================

    /**
     * Creates a stream that emits the given values on subscription.
     *
     * @param values the values to emit
     * @param <T>    the value type
     * @return a stream of the given values
     * @throws NullPointerException if the {@code values} array is {@code null}
     */
    @SafeVarargs
    public static <T> RXObservableStream<T> just(T... values) {
        Objects.requireNonNull(values, "values cannot be null");
        List<T> snapshot = Collections.unmodifiableList(new ArrayList<>(Arrays.asList(values)));
        return AbstractStream.of(downstream -> {
            for (T value : snapshot) {
                downstream.emit(value);
            }
            return RXSubscription.EMPTY;
        });
    }

    /**
     * Creates a stream that never emits. Returned from a {@code switchMap} mapper it ends the previous inner
     * stream without producing a value.
     *
     * @param <T> the value type
     * @return an empty stream
     */
    public static <T> RXObservableStream<T> empty() {
        return AbstractStream.of(downstream -> RXSubscription.EMPTY);
    }

    /**
     * Creates a subject for publishing values to multiple independent subscribers.
     * Each call creates a separate channel, so components in one window can share events locally.
     *
     * @param <T> the value type
     * @return a new subject
     * @see RXSubject
     */
    public static <T> RXSubject<T> subject() {
        return new RXSubject<>();
    }

    /**
     * Creates a stream from custom subscription logic, for example to adapt a listener API.
     *
     * <pre>{@code
     * RXObservableStream<String> changedKeys = RXStreams.create(emitter -> {
     *     PreferenceChangeListener listener = event -> Platform.runLater(() -> emitter.emit(event.getKey()));
     *     prefs.addPreferenceChangeListener(listener);
     *     return () -> prefs.removePreferenceChangeListener(listener);
     * });
     * }</pre>
     *
     * <p>Once the subscription has ended, the emitter passes nothing on. An event that was already queued when the
     * listener was removed, as it can be in the example above, therefore reaches no callback of the pipeline.
     *
     * <p>An exception thrown by the cleanup goes to the thread's uncaught exception handler.
     *
     * @param onSubscribe called for every subscription with the emitter to push values into; returns the cleanup
     *                    to run on unsubscribe, or {@link RXSubscription#EMPTY}
     * @param <T>         the value type
     * @return the stream
     * @throws NullPointerException if {@code onSubscribe} is {@code null}
     */
    public static <T> RXObservableStream<T> create(
            Function<? super RXEmitter<T>, ? extends RXSubscription> onSubscribe) {
        Objects.requireNonNull(onSubscribe, "onSubscribe cannot be null");
        return AbstractStream.of(downstream -> {
            SourceSubscription<T> subscription = new SourceSubscription<>(downstream);
            RXEmitter<T> checked = new RXEmitter<>() {
                @Override
                public void emit(T value) {
                    PipelineSupport.checkFxThread("emit");
                    subscription.emit(value);
                }

                @Override
                public void emitError(Throwable error) {
                    PipelineSupport.checkFxThread("emitError");
                    subscription.emitError(error);
                }
            };
            try {
                subscription.onEnd(Objects.requireNonNull(onSubscribe.apply(checked), "onSubscribe returned null"));
            } catch (RuntimeException | Error e) {
                // The function may have registered a listener before it failed.
                subscription.unsubscribe();
                throw e;
            }
            return subscription;
        });
    }

    // ==================== Futures ====================

    /**
     * Creates a stream that emits the result of a future on the JavaFX Application Thread.
     *
     * <p>The future is treated as belonging to the caller: unsubscribing discards its result but does not cancel
     * it. To have obsolete work cancelled, let {@link RXObservableStream#switchMapAsync} create the future.
     *
     * @param future the future to observe
     * @param <T>    the value type
     * @return a stream that emits the result, or reports the failure, once
     * @throws NullPointerException if {@code future} is {@code null}
     */
    public static <T> RXObservableStream<T> fromFuture(CompletableFuture<? extends T> future) {
        Objects.requireNonNull(future, "future cannot be null");
        return AbstractStream.of(downstream -> {
            FutureDelivery<T> delivery = new FutureDelivery<>(downstream);
            future.whenComplete((result, error) -> Platform.runLater(() -> delivery.deliver(result, error)));
            return delivery;
        });
    }

    /**
     * Delivers the outcome of a future unless the subscription has ended in the meantime.
     */
    private static final class FutureDelivery<T> implements RXSubscription {

        private RXEmitter<T> downstream;

        private FutureDelivery(RXEmitter<T> downstream) {
            this.downstream = downstream;
        }

        private void deliver(T result, Throwable error) {
            RXEmitter<T> target = downstream;
            downstream = null;
            if (target == null) {
                return;
            }
            if (error == null) {
                target.emit(result);
                return;
            }
            Throwable cause = PipelineSupport.unwrap(error);
            if (!(cause instanceof CancellationException)) {
                target.emitError(cause);
            }
        }

        @Override
        public void unsubscribe() {
            downstream = null;
        }
    }

    // ==================== Merging ====================

    /**
     * Combines the values of several streams into a single stream.
     *
     * @param streams the streams to merge
     * @param <T>     the value type
     * @return the merged stream
     * @throws NullPointerException if {@code streams} or one of its elements is {@code null}
     */
    @SafeVarargs
    public static <T> RXObservableStream<T> merge(RXObservableStream<? extends T>... streams) {
        List<RXObservableStream<? extends T>> sources = copyOf(streams);
        return AbstractStream.of(downstream -> PipelineSupport.subscribeAll(sources.size(),
                i -> AbstractStream.connect(sources.get(i), downstream)));
    }

    // ==================== Combining ====================

    /**
     * Combines the latest values of two streams. Nothing is emitted until both have produced a value.
     *
     * @param first    the first stream
     * @param second   the second stream
     * @param combiner combines the latest values
     * @param <A>      the value type of the first stream
     * @param <B>      the value type of the second stream
     * @param <R>      the type of the combined value
     * @return a stream of combined values
     * @throws NullPointerException if one of the streams or {@code combiner} is {@code null}
     */
    @SuppressWarnings("unchecked")
    public static <A, B, R> RXObservableStream<R> combineLatest(
            RXObservableStream<? extends A> first,
            RXObservableStream<? extends B> second,
            BiFunction<? super A, ? super B, ? extends R> combiner) {
        Objects.requireNonNull(combiner, "combiner cannot be null");
        return new CombineLatestOperator<>(copyOf(first, second),
                values -> combiner.apply((A) values[0], (B) values[1]));
    }

    /**
     * Combines the latest values of three streams. Nothing is emitted until all have produced a value.
     *
     * @param first    the first stream
     * @param second   the second stream
     * @param third    the third stream
     * @param combiner combines the latest values
     * @param <A>      the value type of the first stream
     * @param <B>      the value type of the second stream
     * @param <C>      the value type of the third stream
     * @param <R>      the type of the combined value
     * @return a stream of combined values
     * @throws NullPointerException if one of the streams or {@code combiner} is {@code null}
     */
    @SuppressWarnings("unchecked")
    public static <A, B, C, R> RXObservableStream<R> combineLatest(
            RXObservableStream<? extends A> first,
            RXObservableStream<? extends B> second,
            RXObservableStream<? extends C> third,
            TriFunction<? super A, ? super B, ? super C, ? extends R> combiner) {
        Objects.requireNonNull(combiner, "combiner cannot be null");
        return new CombineLatestOperator<>(copyOf(first, second, third),
                values -> combiner.apply((A) values[0], (B) values[1], (C) values[2]));
    }

    /**
     * Combines the latest values of four streams. Nothing is emitted until all have produced a value.
     *
     * @param first    the first stream
     * @param second   the second stream
     * @param third    the third stream
     * @param fourth   the fourth stream
     * @param combiner combines the latest values
     * @param <A>      the value type of the first stream
     * @param <B>      the value type of the second stream
     * @param <C>      the value type of the third stream
     * @param <D>      the value type of the fourth stream
     * @param <R>      the type of the combined value
     * @return a stream of combined values
     * @throws NullPointerException if one of the streams or {@code combiner} is {@code null}
     */
    @SuppressWarnings("unchecked")
    public static <A, B, C, D, R> RXObservableStream<R> combineLatest(
            RXObservableStream<? extends A> first,
            RXObservableStream<? extends B> second,
            RXObservableStream<? extends C> third,
            RXObservableStream<? extends D> fourth,
            QuadFunction<? super A, ? super B, ? super C, ? super D, ? extends R> combiner) {
        Objects.requireNonNull(combiner, "combiner cannot be null");
        return new CombineLatestOperator<>(copyOf(first, second, third, fourth),
                values -> combiner.apply((A) values[0], (B) values[1], (C) values[2], (D) values[3]));
    }

    /**
     * Combines the latest values of five streams. Nothing is emitted until all have produced a value.
     *
     * @param first    the first stream
     * @param second   the second stream
     * @param third    the third stream
     * @param fourth   the fourth stream
     * @param fifth    the fifth stream
     * @param combiner combines the latest values
     * @param <A>      the value type of the first stream
     * @param <B>      the value type of the second stream
     * @param <C>      the value type of the third stream
     * @param <D>      the value type of the fourth stream
     * @param <E>      the value type of the fifth stream
     * @param <R>      the type of the combined value
     * @return a stream of combined values
     * @throws NullPointerException if one of the streams or {@code combiner} is {@code null}
     */
    @SuppressWarnings("unchecked")
    public static <A, B, C, D, E, R> RXObservableStream<R> combineLatest(
            RXObservableStream<? extends A> first,
            RXObservableStream<? extends B> second,
            RXObservableStream<? extends C> third,
            RXObservableStream<? extends D> fourth,
            RXObservableStream<? extends E> fifth,
            PentaFunction<? super A, ? super B, ? super C, ? super D, ? super E, ? extends R> combiner) {
        Objects.requireNonNull(combiner, "combiner cannot be null");
        return new CombineLatestOperator<>(copyOf(first, second, third, fourth, fifth),
                values -> combiner.apply((A) values[0], (B) values[1], (C) values[2], (D) values[3], (E) values[4]));
    }

    /**
     * Combines the latest values of any number of streams of the same type into a list, in argument order.
     * Nothing is emitted until all have produced a value.
     *
     * @param streams the streams to combine; at least one
     * @param <T>     the value type
     * @return a stream of unmodifiable lists holding the latest values
     * @throws NullPointerException     if {@code streams} or one of its elements is {@code null}
     * @throws IllegalArgumentException if no stream is given
     */
    @SafeVarargs
    public static <T> RXObservableStream<List<T>> combineLatest(RXObservableStream<? extends T>... streams) {
        List<RXObservableStream<? extends T>> sources = copyOf(streams);
        if (sources.isEmpty()) {
            throw new IllegalArgumentException("at least one stream is required");
        }
        return new CombineLatestOperator<>(sources, values -> {
            @SuppressWarnings("unchecked")
            List<T> latest = (List<T>) Collections.unmodifiableList(Arrays.asList(values));
            return latest;
        });
    }

    @SafeVarargs
    private static <S> List<S> copyOf(S... streams) {
        Objects.requireNonNull(streams, "streams cannot be null");
        List<S> copy = new ArrayList<>(streams.length);
        for (int i = 0; i < streams.length; i++) {
            copy.add(Objects.requireNonNull(streams[i], "stream at index " + i + " cannot be null"));
        }
        return copy;
    }

    // ==================== Combiner functions ====================

    /**
     * A function that accepts three arguments and produces a result.
     *
     * @param <A> the type of the first argument
     * @param <B> the type of the second argument
     * @param <C> the type of the third argument
     * @param <R> the type of the result
     */
    @FunctionalInterface
    public interface TriFunction<A, B, C, R> {

        /**
         * Applies this function to the given arguments.
         *
         * @param a the first argument
         * @param b the second argument
         * @param c the third argument
         * @return the function result
         */
        R apply(A a, B b, C c);
    }

    /**
     * A function that accepts four arguments and produces a result.
     *
     * @param <A> the type of the first argument
     * @param <B> the type of the second argument
     * @param <C> the type of the third argument
     * @param <D> the type of the fourth argument
     * @param <R> the type of the result
     */
    @FunctionalInterface
    public interface QuadFunction<A, B, C, D, R> {

        /**
         * Applies this function to the given arguments.
         *
         * @param a the first argument
         * @param b the second argument
         * @param c the third argument
         * @param d the fourth argument
         * @return the function result
         */
        R apply(A a, B b, C c, D d);
    }

    /**
     * A function that accepts five arguments and produces a result.
     *
     * @param <A> the type of the first argument
     * @param <B> the type of the second argument
     * @param <C> the type of the third argument
     * @param <D> the type of the fourth argument
     * @param <E> the type of the fifth argument
     * @param <R> the type of the result
     */
    @FunctionalInterface
    public interface PentaFunction<A, B, C, D, E, R> {

        /**
         * Applies this function to the given arguments.
         *
         * @param a the first argument
         * @param b the second argument
         * @param c the third argument
         * @param d the fourth argument
         * @param e the fifth argument
         * @return the function result
         */
        R apply(A a, B b, C c, D d, E e);
    }
}
