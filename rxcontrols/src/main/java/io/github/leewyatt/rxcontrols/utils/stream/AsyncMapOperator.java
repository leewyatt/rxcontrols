package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Starts a {@code CompletableFuture} for upstream values and delivers the results on the JavaFX Application Thread.
 * The {@link Mode} decides what happens when a value arrives while an earlier task is still running. The streams
 * given to {@link #cancelOn(RXObservableStream)} cancel the work without ending the subscription.
 *
 * @param <T> the upstream value type
 * @param <R> the result type
 */
final class AsyncMapOperator<T, R> extends AbstractStream<R> implements RXTaskStream<R> {

    /**
     * How overlapping tasks are handled.
     */
    enum Mode {
        /** The newest task wins: the running task is cancelled and its result discarded. */
        SWITCH,
        /** The running task wins: values are ignored until it has completed. */
        EXHAUST,
        /**
         * The running task wins, but the latest value that arrives meanwhile is retained and started once the
         * running task has ended.
         */
        EXHAUST_LATEST,
        /** Every task runs and every result is delivered. */
        FLAT
    }

    /**
     * The busy callback of the overloads that do not take one.
     */
    static final Consumer<Boolean> IGNORE_BUSY = busy -> { };

    private final AbstractStream<T> upstream;
    private final Mode mode;
    private final Duration delay;
    private final Function<? super T, ? extends CompletableFuture<? extends R>> mapper;
    private final Consumer<? super Boolean> onBusyChanged;
    private final List<RXObservableStream<?>> cancelSignals;

    AsyncMapOperator(AbstractStream<T> upstream, Mode mode, Duration delay,
                     Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
                     Consumer<? super Boolean> onBusyChanged) {
        this(upstream, mode, delay, mapper, onBusyChanged, List.of());
    }

    private AsyncMapOperator(AbstractStream<T> upstream, Mode mode, Duration delay,
                             Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
                             Consumer<? super Boolean> onBusyChanged,
                             List<RXObservableStream<?>> cancelSignals) {
        this.upstream = upstream;
        this.mode = mode;
        this.delay = delay;
        this.mapper = mapper;
        this.onBusyChanged = onBusyChanged;
        this.cancelSignals = cancelSignals;
    }

    /** {@inheritDoc} */
    @Override
    public RXTaskStream<R> cancelOn(RXObservableStream<?> signal) {
        Objects.requireNonNull(signal, "signal cannot be null");
        List<RXObservableStream<?>> signals = new ArrayList<>(cancelSignals);
        signals.add(signal);
        return new AsyncMapOperator<>(upstream, mode, delay, mapper, onBusyChanged, List.copyOf(signals));
    }

    @Override
    RXSubscription subscribeActual(RXEmitter<R> downstream) {
        Run run = new Run(downstream);
        // The signals come first: whatever a signal emits while it is being subscribed finds no work to cancel,
        // so the work started by a value the upstream emits on subscription is never affected by it.
        run.signalSubscription = PipelineSupport.subscribeAll(cancelSignals.size(),
                i -> connect(cancelSignals.get(i), run.cancelSignal));
        run.upstreamSubscription = upstream.subscribeOrRelease(run);
        return run;
    }

    /**
     * The state of one subscription. Every field is read and written on the FX thread only; a completed future
     * hands its outcome over with {@code Platform.runLater}, and whether that outcome is still wanted is decided
     * there, at the moment of delivery.
     *
     * <p>The mapper, the busy callback and the downstream callbacks are user code that can feed a new value into
     * this operator, send a cancel signal or end the subscription before the current call has finished. The state
     * is therefore updated before such a call and checked again after it.
     */
    private final class Run implements RXEmitter<T>, RXSubscription {

        private final PauseTransition delayTimer;
        private final Set<CompletableFuture<? extends R>> running = new HashSet<>();
        private RXEmitter<R> downstream;
        private RXSubscription upstreamSubscription = RXSubscription.EMPTY;
        private RXSubscription signalSubscription = RXSubscription.EMPTY;
        private boolean unsubscribed;

        /** Receives the values and errors of the streams given to {@code cancelOn}. */
        private final RXEmitter<Object> cancelSignal = new RXEmitter<>() {
            @Override
            public void emit(Object ignored) {
                cancelWork();
            }

            @Override
            public void emitError(Throwable error) {
                Run.this.emitError(error);
            }
        };

        /**
         * Advanced whenever earlier tasks become obsolete: on each value in SWITCH mode, on a cancel signal and on
         * unsubscribe.
         */
        private long generation;

        /**
         * The number of accepted values whose work is still wanted, whether it is waiting for the delay or running.
         * Counted separately from {@link #running}, which holds futures and would merge two equal ones.
         */
        private int active;

        /** The busy state as last reported to the callback. */
        private boolean busy;

        private boolean hasDelayed;
        private T delayed;

        /**
         * EXHAUST_LATEST only: the latest value that arrived while work was going on. As long as there is one,
         * {@link #active} stays at 1 from one task to the next, so the busy state does not flicker.
         */
        private boolean hasRetained;
        private T retained;

        private Run(RXEmitter<R> downstream) {
            this.downstream = downstream;
            if (delay.equals(Duration.ZERO)) {
                this.delayTimer = null;
            } else {
                this.delayTimer = new PauseTransition(delay);
                this.delayTimer.setOnFinished(event -> startDelayed());
            }
        }

        private boolean isCurrent(long id) {
            return !unsubscribed && id == generation;
        }

        // ==================== Upstream ====================

        @Override
        public void emit(T value) {
            if (unsubscribed) {
                return;
            }
            long id;
            switch (mode) {
                case SWITCH -> {
                    id = ++generation;
                    active = 1;
                    cancelRunning();
                }
                case EXHAUST -> {
                    if (active > 0) {
                        return;
                    }
                    id = generation;
                    active = 1;
                }
                case EXHAUST_LATEST -> {
                    if (active > 0) {
                        retained = value;
                        hasRetained = true;
                        return;
                    }
                    id = generation;
                    active = 1;
                }
                default -> {
                    id = generation;
                    active++;
                }
            }
            if (!isCurrent(id)) {
                return;
            }
            reportBusy();
            if (!isCurrent(id)) {
                return;
            }
            if (delayTimer == null) {
                start(id, value);
            } else {
                delayed = value;
                hasDelayed = true;
                delayTimer.playFromStart();
            }
        }

        @Override
        public void emitError(Throwable error) {
            if (unsubscribed) {
                return;
            }
            downstream.emitError(error);
        }

        private void startDelayed() {
            if (unsubscribed || !hasDelayed) {
                return;
            }
            T value = delayed;
            delayed = null;
            hasDelayed = false;
            start(generation, value);
        }

        // ==================== Tasks ====================

        private void start(long id, T value) {
            T current = value;
            // A loop, not recursion: a mapper that fails is followed by the retained value straight away. If the
            // error callback feeds in a new value every time, that keeps the FX thread busy here; a subscriber
            // that reacts to an error by emitting again has to make sure the next attempt can succeed.
            while (true) {
                CompletableFuture<? extends R> task;
                try {
                    task = Objects.requireNonNull(mapper.apply(current), "mapper returned null");
                } catch (RuntimeException e) {
                    if (!isCurrent(id)) {
                        return;
                    }
                    boolean continues = hasRetained;
                    if (!continues && !endWork(id)) {
                        return;
                    }
                    downstream.emitError(e);
                    if (!continues || !isCurrent(id)) {
                        return;
                    }
                    current = takeRetained();
                    continue;
                }
                if (!isCurrent(id)) {
                    // A newer value or unsubscribe() arrived while the mapper was running.
                    cancel(task);
                    return;
                }
                running.add(task);
                task.whenComplete((result, error) -> Platform.runLater(() -> finish(id, task, result, error)));
                return;
            }
        }

        private void finish(long id, CompletableFuture<? extends R> task, R result, Throwable error) {
            running.remove(task);
            if (!isCurrent(id)) {
                return;
            }
            // With a retained value the work goes on: the state stays busy and the value stays where it is while
            // the outcome is delivered, so that a value emitted by the subscriber replaces it instead of starting
            // a second task.
            boolean continues = hasRetained;
            if (!continues && !endWork(id)) {
                return;
            }
            if (error == null) {
                downstream.emit(result);
            } else {
                Throwable cause = PipelineSupport.unwrap(error);
                if (!(cause instanceof CancellationException)) {
                    downstream.emitError(cause);
                }
            }
            if (continues && isCurrent(id)) {
                start(id, takeRetained());
            }
        }

        private T takeRetained() {
            T value = retained;
            retained = null;
            hasRetained = false;
            return value;
        }

        // ==================== Cancelling ====================

        /**
         * Reacts to a cancel signal: drops what is pending or running and stays subscribed.
         */
        private void cancelWork() {
            if (unsubscribed) {
                return;
            }
            dropWork();
            reportBusy();
        }

        /**
         * Makes everything that is pending or running obsolete and leaves the operator idle. The state is complete
         * before the tasks are cancelled: cancelling runs user code that may feed in a new value, and the work
         * that value starts belongs to the new generation and is kept.
         */
        private void dropWork() {
            generation++;
            active = 0;
            if (delayTimer != null) {
                delayTimer.stop();
            }
            delayed = null;
            hasDelayed = false;
            retained = null;
            hasRetained = false;
            cancelRunning();
        }

        private void cancelRunning() {
            if (running.isEmpty()) {
                return;
            }
            List<CompletableFuture<? extends R>> obsolete = new ArrayList<>(running);
            running.clear();
            for (CompletableFuture<? extends R> task : obsolete) {
                cancel(task);
            }
        }

        /**
         * Cancels a task. The future comes from user code and may be a subclass whose {@code cancel} throws; that
         * must not disturb the state of this operator.
         */
        private void cancel(CompletableFuture<? extends R> task) {
            try {
                task.cancel(true);
            } catch (RuntimeException e) {
                PipelineSupport.reportUncaught(e);
            }
        }

        // ==================== Busy state ====================

        /**
         * Marks one piece of work as finished and reports the busy state.
         *
         * @param id the generation the work belongs to
         * @return whether its outcome may still be delivered; the busy callback can make it obsolete
         */
        private boolean endWork(long id) {
            active--;
            reportBusy();
            return isCurrent(id);
        }

        /**
         * Tells the callback when the busy state has changed. Callers must have brought their own state up to date
         * before this call and must check it again afterwards.
         */
        private void reportBusy() {
            boolean now = active > 0;
            if (now == busy) {
                return;
            }
            busy = now;
            try {
                onBusyChanged.accept(now);
            } catch (RuntimeException e) {
                PipelineSupport.reportUncaught(e);
            }
        }

        // ==================== RXSubscription ====================

        @Override
        public void unsubscribe() {
            if (unsubscribed) {
                return;
            }
            unsubscribed = true;
            downstream = null;
            dropWork();
            upstreamSubscription.unsubscribe();
            signalSubscription.unsubscribe();
            // Last, so that a failing callback cannot keep anything above from being released.
            reportBusy();
        }
    }
}
