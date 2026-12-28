package io.github.leewyatt.rxcontrols.utils.stream;


import java.util.Objects;
import java.util.function.Function;

/**
 * Maps each value to an inner stream and forwards the values of the most recent inner stream only.
 *
 * @param <T> the upstream value type
 * @param <R> the downstream value type
 */
final class SwitchMapOperator<T, R> extends AbstractStream<R> {

    private final AbstractStream<T> upstream;
    private final Function<? super T, ? extends RXObservableStream<? extends R>> mapper;

    SwitchMapOperator(AbstractStream<T> upstream,
                      Function<? super T, ? extends RXObservableStream<? extends R>> mapper) {
        this.upstream = upstream;
        this.mapper = mapper;
    }

    @Override
    RXSubscription subscribeActual(RXEmitter<R> downstream) {
        Run run = new Run(downstream);
        run.upstreamSubscription = upstream.subscribeOrRelease(run);
        return run;
    }

    /**
     * The state of one subscription.
     *
     * <p>Every upstream value starts a new generation. User code (the mapper, an inner stream that emits while it
     * is being subscribed, downstream callbacks) can feed a new value into this operator before the current call
     * has finished, so the generation is checked again after each of those calls.
     */
    private final class Run implements RXEmitter<T>, RXSubscription {

        private RXEmitter<R> downstream;
        private RXSubscription upstreamSubscription = RXSubscription.EMPTY;
        private RXSubscription inner = RXSubscription.EMPTY;
        private boolean unsubscribed;
        private long generation;

        private Run(RXEmitter<R> downstream) {
            this.downstream = downstream;
        }

        private boolean isCurrent(long id) {
            return !unsubscribed && id == generation;
        }

        @Override
        public void emit(T value) {
            if (unsubscribed) {
                return;
            }
            long id = ++generation;
            RXSubscription previous = inner;
            inner = RXSubscription.EMPTY;
            previous.unsubscribe();
            if (!isCurrent(id)) {
                return;
            }

            RXObservableStream<? extends R> stream;
            try {
                stream = Objects.requireNonNull(mapper.apply(value), "mapper returned null");
            } catch (RuntimeException e) {
                if (isCurrent(id)) {
                    downstream.emitError(e);
                }
                return;
            }
            if (!isCurrent(id)) {
                return;
            }

            RXSubscription subscription = connect(stream, new RXEmitter<R>() {
                @Override
                public void emit(R result) {
                    if (isCurrent(id)) {
                        downstream.emit(result);
                    }
                }

                @Override
                public void emitError(Throwable error) {
                    if (isCurrent(id)) {
                        downstream.emitError(error);
                    }
                }
            });
            if (isCurrent(id)) {
                inner = subscription;
            } else {
                subscription.unsubscribe();
            }
        }

        @Override
        public void emitError(Throwable error) {
            if (unsubscribed) {
                return;
            }
            downstream.emitError(error);
        }

        @Override
        public void unsubscribe() {
            if (unsubscribed) {
                return;
            }
            unsubscribed = true;
            generation++;
            RXSubscription current = inner;
            inner = RXSubscription.EMPTY;
            downstream = null;
            current.unsubscribe();
            upstreamSubscription.unsubscribe();
        }
    }
}
