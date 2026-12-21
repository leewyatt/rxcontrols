package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.animation.PauseTransition;
import javafx.util.Duration;

/**
 * Limits a stream to one value per time window, optionally emitting the last value of a window when it ends.
 *
 * @param <T> the value type
 */
final class ThrottleOperator<T> extends AbstractStream<T> {

    private static final double NANOS_PER_MILLI = 1_000_000.0;

    private final AbstractStream<T> upstream;
    private final Duration duration;
    private final boolean emitLast;

    ThrottleOperator(AbstractStream<T> upstream, Duration duration, boolean emitLast) {
        this.upstream = upstream;
        this.duration = duration;
        this.emitLast = emitLast;
    }

    @Override
    RXSubscription subscribeActual(RXEmitter<T> downstream) {
        if (emitLast) {
            LatestRun<T> run = new LatestRun<>(downstream, duration);
            run.upstreamSubscription = upstream.subscribeOrRelease(run);
            return run;
        }
        return upstream.subscribeActual(new LeadingRun<>(downstream, duration));
    }

    /**
     * Leading edge only: needs no timer, just the time of the last emission.
     */
    private static final class LeadingRun<T> implements RXEmitter<T> {

        private final RXEmitter<T> downstream;
        private final long windowNanos;
        private boolean hasEmitted;
        private long lastEmissionNanos;

        private LeadingRun(RXEmitter<T> downstream, Duration duration) {
            this.downstream = downstream;
            this.windowNanos = (long) (duration.toMillis() * NANOS_PER_MILLI);
        }

        @Override
        public void emit(T value) {
            long now = System.nanoTime();
            if (hasEmitted && now - lastEmissionNanos < windowNanos) {
                return;
            }
            hasEmitted = true;
            lastEmissionNanos = now;
            downstream.emit(value);
        }

        @Override
        public void emitError(Throwable error) {
            downstream.emitError(error);
        }
    }

    /**
     * Leading and trailing edge: the first value opens a window, the latest value seen inside it is emitted when
     * the window ends and opens the next one.
     */
    private static final class LatestRun<T> implements RXEmitter<T>, RXSubscription {

        private final PauseTransition window;
        private RXEmitter<T> downstream;
        private RXSubscription upstreamSubscription = RXSubscription.EMPTY;
        private boolean unsubscribed;
        private boolean windowOpen;
        private boolean hasPending;
        private T pending;

        private LatestRun(RXEmitter<T> downstream, Duration duration) {
            this.downstream = downstream;
            this.window = new PauseTransition(duration);
            this.window.setOnFinished(event -> onWindowEnd());
        }

        @Override
        public void emit(T value) {
            if (unsubscribed) {
                return;
            }
            if (windowOpen) {
                pending = value;
                hasPending = true;
                return;
            }
            windowOpen = true;
            window.playFromStart();
            downstream.emit(value);
        }

        @Override
        public void emitError(Throwable error) {
            if (unsubscribed) {
                return;
            }
            downstream.emitError(error);
        }

        private void onWindowEnd() {
            if (unsubscribed) {
                return;
            }
            if (!hasPending) {
                windowOpen = false;
                return;
            }
            T value = pending;
            pending = null;
            hasPending = false;
            window.playFromStart();
            downstream.emit(value);
        }

        @Override
        public void unsubscribe() {
            if (unsubscribed) {
                return;
            }
            unsubscribed = true;
            window.stop();
            pending = null;
            hasPending = false;
            downstream = null;
            upstreamSubscription.unsubscribe();
        }
    }
}
