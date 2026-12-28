package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.util.Duration;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Base class of all streams. Subclasses implement {@link #subscribeActual(RXEmitter)}; the operators are built on it.
 *
 * @param <T> the value type
 */
abstract class AbstractStream<T> implements RXObservableStream<T> {

    /**
     * Connects a downstream emitter to this stream.
     *
     * @param downstream receives the values and errors
     * @return a handle that disconnects the emitter and releases what the connection holds
     */
    abstract RXSubscription subscribeActual(RXEmitter<T> downstream);

    /**
     * Connects the state of an operator to this stream, its upstream. If that fails, the state is ended before the
     * failure is passed on: the caller of {@code subscribe} receives no handle, so whatever the state has started
     * for values emitted before the failure, such as a timer or a task, could not be stopped later.
     *
     * @param state the operator's state for one subscription, which is also its handle
     * @param <S>   the type of the state
     * @return the handle that disconnects the state from this stream
     */
    final <S extends RXEmitter<T> & RXSubscription> RXSubscription subscribeOrRelease(S state) {
        try {
            return subscribeActual(state);
        } catch (RuntimeException | Error e) {
            PipelineSupport.releaseAfter(e, state);
            throw e;
        }
    }

    /**
     * Creates a stream from a subscription function.
     *
     * @param onSubscribe connects a downstream emitter and returns the handle that disconnects it
     * @param <T>         the value type
     * @return the stream
     */
    static <T> AbstractStream<T> of(Function<RXEmitter<T>, RXSubscription> onSubscribe) {
        return new AbstractStream<>() {
            @Override
            RXSubscription subscribeActual(RXEmitter<T> downstream) {
                return onSubscribe.apply(downstream);
            }
        };
    }

    /**
     * Connects an emitter to any stream, without the checks and wrapping of a public subscription.
     *
     * @param source     the stream to connect to
     * @param downstream receives the values and errors
     * @param <T>        the value type
     * @return a handle that disconnects the emitter
     */
    static <T> RXSubscription connect(RXObservableStream<? extends T> source, RXEmitter<T> downstream) {
        // A stream only produces values, so reading an RXObservableStream<? extends T> as RXObservableStream<T>
        // is safe.
        @SuppressWarnings("unchecked")
        RXObservableStream<T> stream = (RXObservableStream<T>) source;
        if (stream instanceof AbstractStream<T> own) {
            return own.subscribeActual(downstream);
        }
        // A stream that was not created by this library: its subscription is foreign code.
        return PipelineSupport.guarded(stream.subscribe(downstream::emit, downstream::emitError));
    }

    // ==================== Subscribing ====================

    /** {@inheritDoc} */
    @Override
    public final RXSubscription subscribe(Consumer<? super T> onNext) {
        return subscribe(onNext, PipelineSupport::reportUncaught);
    }

    /** {@inheritDoc} */
    @Override
    public final RXSubscription subscribe(Consumer<? super T> onNext, Consumer<? super Throwable> onError) {
        Objects.requireNonNull(onNext, "onNext cannot be null");
        Objects.requireNonNull(onError, "onError cannot be null");
        PipelineSupport.checkFxThread("subscribe");

        Subscriber<T> subscriber = new Subscriber<>(onNext, onError);
        // A subscription that fails here must not stay alive: nothing is delivered to it afterwards.
        subscriber.upstream = subscribeOrRelease(subscriber);
        return subscriber;
    }

    /**
     * The end of a pipeline: guards the user's callbacks and guarantees that nothing is delivered after
     * {@code unsubscribe()}.
     */
    private static final class Subscriber<T> implements RXEmitter<T>, RXSubscription {

        private Consumer<? super T> onNext;
        private Consumer<? super Throwable> onError;
        private RXSubscription upstream = RXSubscription.EMPTY;
        private boolean unsubscribed;

        private Subscriber(Consumer<? super T> onNext, Consumer<? super Throwable> onError) {
            this.onNext = onNext;
            this.onError = onError;
        }

        @Override
        public void emit(T value) {
            if (unsubscribed) {
                return;
            }
            try {
                onNext.accept(value);
            } catch (RuntimeException e) {
                PipelineSupport.reportUncaught(e);
            }
        }

        @Override
        public void emitError(Throwable error) {
            if (unsubscribed) {
                return;
            }
            try {
                onError.accept(error);
            } catch (RuntimeException e) {
                PipelineSupport.reportUncaught(e);
            }
        }

        @Override
        public void unsubscribe() {
            PipelineSupport.checkFxThread("unsubscribe");
            if (unsubscribed) {
                return;
            }
            unsubscribed = true;
            onNext = null;
            onError = null;
            // Dropped so that a handle kept after unsubscribing does not hold on to the pipeline.
            RXSubscription pipeline = upstream;
            upstream = RXSubscription.EMPTY;
            pipeline.unsubscribe();
        }
    }

    // ==================== Timing ====================

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> debounce(Duration duration) {
        PipelineSupport.requireValid(duration, "duration");
        if (duration.equals(Duration.ZERO)) {
            return this;
        }
        return new DebounceOperator<>(this, duration);
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> throttle(Duration duration) {
        PipelineSupport.requireValid(duration, "duration");
        if (duration.equals(Duration.ZERO)) {
            return this;
        }
        return new ThrottleOperator<>(this, duration, false);
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> throttleLatest(Duration duration) {
        PipelineSupport.requireValid(duration, "duration");
        if (duration.equals(Duration.ZERO)) {
            return this;
        }
        return new ThrottleOperator<>(this, duration, true);
    }

    // ==================== Transforming ====================

    /**
     * Builds an operator that handles each value itself and passes errors through unchanged.
     */
    private <R> AbstractStream<R> lift(BiConsumer<T, RXEmitter<R>> onValue) {
        return of(downstream -> {
            // onValue runs a function supplied by the user, and that function may end the subscription, for
            // example by closing the view the pipeline belongs to. What it lets through is passed on only if the
            // subscription still exists afterwards.
            SourceSubscription<R> output = new SourceSubscription<>(downstream);
            output.onEnd(subscribeActual(new RXEmitter<>() {
                @Override
                public void emit(T value) {
                    onValue.accept(value, output);
                }

                @Override
                public void emitError(Throwable error) {
                    output.emitError(error);
                }
            }));
            return output;
        });
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXObservableStream<R> map(Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper cannot be null");
        return lift((value, downstream) -> {
            R mapped;
            try {
                mapped = mapper.apply(value);
            } catch (RuntimeException e) {
                downstream.emitError(e);
                return;
            }
            downstream.emit(mapped);
        });
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> filter(Predicate<? super T> predicate) {
        Objects.requireNonNull(predicate, "predicate cannot be null");
        return lift((value, downstream) -> {
            boolean accepted;
            try {
                accepted = predicate.test(value);
            } catch (RuntimeException e) {
                downstream.emitError(e);
                return;
            }
            if (accepted) {
                downstream.emit(value);
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> distinctUntilChanged() {
        return of(downstream -> subscribeActual(new RXEmitter<>() {
            private boolean hasLast;
            private T last;

            @Override
            public void emit(T value) {
                boolean changed;
                try {
                    changed = !hasLast || !Objects.equals(last, value);
                } catch (RuntimeException e) {
                    downstream.emitError(e);
                    return;
                }
                if (changed) {
                    hasLast = true;
                    last = value;
                    downstream.emit(value);
                }
            }

            @Override
            public void emitError(Throwable error) {
                downstream.emitError(error);
            }
        }));
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> doOnNext(Consumer<? super T> action) {
        Objects.requireNonNull(action, "action cannot be null");
        return lift((value, downstream) -> {
            try {
                action.accept(value);
            } catch (RuntimeException e) {
                downstream.emitError(e);
                return;
            }
            downstream.emit(value);
        });
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> startWith(T value) {
        return of(downstream -> {
            downstream.emit(value);
            return subscribeActual(downstream);
        });
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> onErrorReturn(T fallback) {
        return of(downstream -> subscribeActual(new RXEmitter<>() {
            @Override
            public void emit(T value) {
                downstream.emit(value);
            }

            @Override
            public void emitError(Throwable error) {
                downstream.emit(fallback);
            }
        }));
    }

    /** {@inheritDoc} */
    @Override
    public RXObservableStream<T> mergeWith(RXObservableStream<? extends T> other) {
        Objects.requireNonNull(other, "other cannot be null");
        List<RXObservableStream<? extends T>> sources = List.of(this, other);
        return of(downstream -> PipelineSupport.subscribeAll(sources.size(),
                i -> connect(sources.get(i), downstream)));
    }

    // ==================== Switching and asynchronous work ====================

    /** {@inheritDoc} */
    @Override
    public <R> RXObservableStream<R> switchMap(Function<? super T, ? extends RXObservableStream<? extends R>> mapper) {
        Objects.requireNonNull(mapper, "mapper cannot be null");
        return new SwitchMapOperator<>(this, mapper);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> switchMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper) {
        return switchMapAsync(Duration.ZERO, mapper, AsyncMapOperator.IGNORE_BUSY);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> switchMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged) {
        return switchMapAsync(Duration.ZERO, mapper, onBusyChanged);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> switchMapAsync(
            Duration delay, Function<? super T, ? extends CompletableFuture<? extends R>> mapper) {
        return switchMapAsync(delay, mapper, AsyncMapOperator.IGNORE_BUSY);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> switchMapAsync(
            Duration delay, Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged) {
        PipelineSupport.requireValid(delay, "delay");
        return asyncMap(AsyncMapOperator.Mode.SWITCH, delay, mapper, onBusyChanged);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> exhaustMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper) {
        return exhaustMapAsync(mapper, AsyncMapOperator.IGNORE_BUSY);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> exhaustMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged) {
        return asyncMap(AsyncMapOperator.Mode.EXHAUST, Duration.ZERO, mapper, onBusyChanged);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> exhaustMapLatestAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper) {
        return exhaustMapLatestAsync(mapper, AsyncMapOperator.IGNORE_BUSY);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> exhaustMapLatestAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged) {
        return asyncMap(AsyncMapOperator.Mode.EXHAUST_LATEST, Duration.ZERO, mapper, onBusyChanged);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> flatMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper) {
        return flatMapAsync(mapper, AsyncMapOperator.IGNORE_BUSY);
    }

    /** {@inheritDoc} */
    @Override
    public <R> RXTaskStream<R> flatMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged) {
        return asyncMap(AsyncMapOperator.Mode.FLAT, Duration.ZERO, mapper, onBusyChanged);
    }

    private <R> RXTaskStream<R> asyncMap(
            AsyncMapOperator.Mode mode, Duration delay,
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged) {
        Objects.requireNonNull(mapper, "mapper cannot be null");
        Objects.requireNonNull(onBusyChanged, "onBusyChanged cannot be null");
        return new AsyncMapOperator<>(this, mode, delay, mapper, onBusyChanged);
    }
}
