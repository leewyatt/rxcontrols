package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.animation.PauseTransition;
import javafx.util.Duration;

/**
 * Emits a value once no newer value has arrived for the configured time.
 *
 * @param <T> the value type
 */
final class DebounceOperator<T> extends AbstractStream<T> {

    private final AbstractStream<T> upstream;
    private final Duration duration;

    DebounceOperator(AbstractStream<T> upstream, Duration duration) {
        this.upstream = upstream;
        this.duration = duration;
    }

    @Override
    RXSubscription subscribeActual(RXEmitter<T> downstream) {
        Run<T> run = new Run<>(downstream, duration);
        run.upstreamSubscription = upstream.subscribeOrRelease(run);
        return run;
    }

    /**
     * The state of one subscription.
     */
    private static final class Run<T> implements RXEmitter<T>, RXSubscription {

        private final PauseTransition timer;
        private RXEmitter<T> downstream;
        private RXSubscription upstreamSubscription = RXSubscription.EMPTY;
        private boolean unsubscribed;
        private boolean hasPending;
        private T pending;

        private Run(RXEmitter<T> downstream, Duration duration) {
            this.downstream = downstream;
            this.timer = new PauseTransition(duration);
            this.timer.setOnFinished(event -> flush());
        }

        @Override
        public void emit(T value) {
            if (unsubscribed) {
                return;
            }
            pending = value;
            hasPending = true;
            timer.playFromStart();
        }

        @Override
        public void emitError(Throwable error) {
            if (unsubscribed) {
                return;
            }
            downstream.emitError(error);
        }

        private void flush() {
            if (unsubscribed || !hasPending) {
                return;
            }
            T value = pending;
            pending = null;
            hasPending = false;
            downstream.emit(value);
        }

        @Override
        public void unsubscribe() {
            if (unsubscribed) {
                return;
            }
            unsubscribed = true;
            timer.stop();
            pending = null;
            hasPending = false;
            downstream = null;
            upstreamSubscription.unsubscribe();
        }
    }
}
