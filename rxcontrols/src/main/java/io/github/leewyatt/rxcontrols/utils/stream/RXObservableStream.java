package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.util.Duration;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A stream of values that lives on the JavaFX Application Thread.
 *
 * <p><b>Threading.</b> Sources, operators and subscriber callbacks all run on the JavaFX Application Thread.
 * Background work enters a pipeline in two ways only: through the {@code CompletableFuture} returned to
 * {@link #switchMapAsync}, {@link #exhaustMapAsync}, {@link #exhaustMapLatestAsync}, {@link #flatMapAsync} or
 * {@link RXStreams#fromFuture}, and through {@link RXSubject#post(Object)}. Functions passed to operators run on
 * the FX thread, so long-running work belongs inside the future, not inside the function.
 *
 * <p><b>Errors.</b> An error does not end a stream; later values are still delivered. Exceptions thrown by a function
 * passed to an operator go to the subscriber's {@code onError}. Exceptions thrown by the subscriber's own callbacks
 * go to the thread's uncaught exception handler.
 *
 * <p><b>Subscriptions.</b> Every call to {@code subscribe} is independent: it has its own timers, its own memory of
 * previous values and its own running tasks. A pipeline holds its resources until
 * {@link RXSubscription#unsubscribe()} is called. Once that call has returned, no further callback is started.
 * If a source fails while it is being subscribed, {@code subscribe} throws that failure; whatever was set up before
 * it is released and no callback is called afterwards.
 *
 * @param <T> the value type
 */
public interface RXObservableStream<T> {

    // ==================== Subscribing ====================

    /**
     * Subscribes to this stream. Errors are passed to the thread's uncaught exception handler.
     *
     * @param onNext receives each value
     * @return a handle that stops the pipeline and releases its resources
     * @throws NullPointerException     if {@code onNext} is {@code null}
     * @throws IllegalStateException    if not called on the JavaFX Application Thread
     */
    RXSubscription subscribe(Consumer<? super T> onNext);

    /**
     * Subscribes to this stream.
     *
     * @param onNext  receives each value
     * @param onError receives each error
     * @return a handle that stops the pipeline and releases its resources
     * @throws NullPointerException     if {@code onNext} or {@code onError} is {@code null}
     * @throws IllegalStateException    if not called on the JavaFX Application Thread
     */
    RXSubscription subscribe(Consumer<? super T> onNext, Consumer<? super Throwable> onError);

    // ==================== Timing ====================

    /**
     * Emits a value only after the given time has passed without a newer one.
     *
     * @param duration the quiet period; zero disables the delay
     * @return the debounced stream
     * @throws NullPointerException     if {@code duration} is {@code null}
     * @throws IllegalArgumentException if {@code duration} is negative or not finite
     */
    RXObservableStream<T> debounce(Duration duration);

    /**
     * Emits a value and then ignores every value that follows within the given time.
     *
     * @param duration the length of the window; zero disables throttling
     * @return the throttled stream
     * @throws NullPointerException     if {@code duration} is {@code null}
     * @throws IllegalArgumentException if {@code duration} is negative or not finite
     * @see #throttleLatest(Duration)
     */
    RXObservableStream<T> throttle(Duration duration);

    /**
     * Emits at most one value per window, without losing the last one: the first value is emitted immediately and
     * the most recent value received during the window is emitted when the window ends.
     *
     * @param duration the length of the window; zero disables throttling
     * @return the throttled stream
     * @throws NullPointerException     if {@code duration} is {@code null}
     * @throws IllegalArgumentException if {@code duration} is negative or not finite
     */
    RXObservableStream<T> throttleLatest(Duration duration);

    // ==================== Transforming ====================

    /**
     * Transforms each value.
     *
     * @param mapper the transformation
     * @param <R>    the result type
     * @return the transformed stream
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    <R> RXObservableStream<R> map(Function<? super T, ? extends R> mapper);

    /**
     * Keeps only the values that match the predicate.
     *
     * <p>A value that is filtered out never reaches the operators below, so it does not replace a task started by
     * {@link #switchMapAsync}. To cancel the running task for such a value, do the check inside the mapper instead.
     *
     * @param predicate decides which values pass
     * @return the filtered stream
     * @throws NullPointerException if {@code predicate} is {@code null}
     */
    RXObservableStream<T> filter(Predicate<? super T> predicate);

    /**
     * Drops a value that equals the one emitted just before it.
     *
     * @return the stream without consecutive duplicates
     */
    RXObservableStream<T> distinctUntilChanged();

    /**
     * Runs an action for each value before passing it on.
     *
     * @param action the side effect
     * @return a stream with the same values
     * @throws NullPointerException if {@code action} is {@code null}
     */
    RXObservableStream<T> doOnNext(Consumer<? super T> action);

    /**
     * Emits the given value on subscription, before any value of this stream.
     *
     * @param value the first value
     * @return a stream that starts with the given value
     */
    RXObservableStream<T> startWith(T value);

    /**
     * Replaces every error with a fallback value.
     *
     * @param fallback the value emitted in place of an error
     * @return a stream that never reports an error
     */
    RXObservableStream<T> onErrorReturn(T fallback);

    /**
     * Combines the values of this stream and another one into a single stream.
     *
     * @param other the stream to merge with
     * @return the merged stream
     * @throws NullPointerException if {@code other} is {@code null}
     */
    RXObservableStream<T> mergeWith(RXObservableStream<? extends T> other);

    // ==================== Switching and asynchronous work ====================

    /**
     * Maps each value to a stream and emits the values of the most recent one only. The previous inner stream is
     * unsubscribed as soon as a new value arrives.
     *
     * @param mapper creates the inner stream for a value
     * @param <R>    the result type
     * @return a stream of the latest inner stream's values
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    <R> RXObservableStream<R> switchMap(Function<? super T, ? extends RXObservableStream<? extends R>> mapper);

    /**
     * Starts a task for each value and delivers the result of the most recent task only.
     *
     * <p>When a new value arrives the previous task is cancelled with {@code cancel(true)} and its result or error
     * is never delivered, not even if it has already completed. The mapper must therefore return a future that
     * belongs to this one call. Whether the underlying work actually stops depends on the task.
     *
     * <p>To cancel the work without a new value, for example when the user dismisses the suggestions, add
     * {@link RXTaskStream#cancelOn(RXObservableStream) cancelOn(signal)} to the returned stream. Every asynchronous
     * operator supports it.
     *
     * @param mapper starts the task for a value; runs on the FX thread
     * @param <R>    the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    <R> RXTaskStream<R> switchMapAsync(Function<? super T, ? extends CompletableFuture<? extends R>> mapper);

    /**
     * Like {@link #switchMapAsync(Function)}, and reports whether work is pending or running, for example to show
     * a progress indicator: {@code switchMapAsync(api::search, spinner::setVisible)}.
     *
     * <p><b>Busy callback.</b> The same rules apply to every operator that takes one:
     * <ul>
     * <li>It is called on the FX thread, and only when the state changes. The initial idle state is not reported.
     * <li>{@code true} is reported when a value is accepted while idle. A value that replaces a running task
     * keeps the state at {@code true}; a value that is ignored or retained reports nothing.
     * <li>{@code false} is reported when no accepted work is left, before the result or error of the last task
     * is delivered. This happens on the FX thread, shortly after the task has completed in the background.
     * <li>The time spent waiting for a delay counts as busy.
     * <li>{@code unsubscribe()} reports {@code false} before it returns if the subscription was busy. A signal
     * given to {@link RXTaskStream#cancelOn(RXObservableStream) cancelOn} reports {@code false} when it leaves no
     * work behind.
     * <li>The state belongs to one subscription. Pipelines that share a callback do not add up; keep one state
     * per pipeline and combine them.
     * <li>An exception thrown by the callback goes to the thread's uncaught exception handler.
     * </ul>
     *
     * @param mapper        starts the task for a value; runs on the FX thread
     * @param onBusyChanged receives {@code true} when work begins and {@code false} when none is left
     * @param <R>           the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} or {@code onBusyChanged} is {@code null}
     */
    <R> RXTaskStream<R> switchMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged);

    /**
     * Like {@link #switchMapAsync(Function)}, but waits for the given time without a newer value before starting the
     * task. The running task is cancelled as soon as a new value arrives, not when the wait ends, so a result
     * always belongs to the latest value this operator has seen.
     *
     * @param delay  the quiet period before a task is started; zero starts it immediately
     * @param mapper starts the task for a value; runs on the FX thread
     * @param <R>    the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException     if {@code delay} or {@code mapper} is {@code null}
     * @throws IllegalArgumentException if {@code delay} is negative or not finite
     */
    <R> RXTaskStream<R> switchMapAsync(
            Duration delay,
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper);

    /**
     * Like {@link #switchMapAsync(Duration, Function)}, and reports whether work is pending or running. The state
     * becomes busy as soon as a value arrives, not when the wait ends.
     *
     * @param delay         the quiet period before a task is started; zero starts it immediately
     * @param mapper        starts the task for a value; runs on the FX thread
     * @param onBusyChanged receives {@code true} when work begins and {@code false} when none is left; see
     *                      {@link #switchMapAsync(Function, Consumer)} for the rules
     * @param <R>           the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException     if {@code delay}, {@code mapper} or {@code onBusyChanged} is {@code null}
     * @throws IllegalArgumentException if {@code delay} is negative or not finite
     */
    <R> RXTaskStream<R> switchMapAsync(
            Duration delay,
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged);

    /**
     * Starts a task for a value and ignores every value that arrives while that task is still running.
     *
     * @param mapper starts the task for a value; runs on the FX thread
     * @param <R>    the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    <R> RXTaskStream<R> exhaustMapAsync(Function<? super T, ? extends CompletableFuture<? extends R>> mapper);

    /**
     * Like {@link #exhaustMapAsync(Function)}, and reports whether a task is running, for example to disable the
     * button that starts it: {@code exhaustMapAsync(event -> api.submit(order), submitButton::setDisable)}.
     *
     * @param mapper        starts the task for a value; runs on the FX thread
     * @param onBusyChanged receives {@code true} when work begins and {@code false} when none is left; see
     *                      {@link #switchMapAsync(Function, Consumer)} for the rules
     * @param <R>           the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} or {@code onBusyChanged} is {@code null}
     */
    <R> RXTaskStream<R> exhaustMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged);

    /**
     * Runs at most one task at a time and retains only the latest value received while a task is running. When
     * the task has ended, the retained value starts the next one. Use it for work that must neither overlap nor
     * lose the final state, such as saving: {@code snapshots(items).debounce(d).exhaustMapLatestAsync(api::save)}.
     *
     * <ul>
     * <li>The running task is never cancelled by a new value. Values in between are dropped; the last one always
     * runs. Equal values are not merged.
     * <li>The result or error of every started task is delivered, in the order in which the tasks were started.
     * A task that was cancelled from outside delivers nothing.
     * <li>A retained value is started whether the task before it succeeded, failed or was cancelled from outside.
     * To stop after a failure, call {@code unsubscribe()} in the error callback.
     * <li>The outcome of a task is delivered before the retained value is started. A value the subscriber emits
     * during that delivery replaces the retained value.
     * </ul>
     *
     * @param mapper starts the task for a value; runs on the FX thread
     * @param <R>    the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    <R> RXTaskStream<R> exhaustMapLatestAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper);

    /**
     * Like {@link #exhaustMapLatestAsync(Function)}, and reports whether work is running or retained. The state
     * stays busy from one task to the next, so only the outcome of the last task is preceded by {@code false}.
     *
     * <p>A value emitted from within that final {@code false} call counts as new work: its task is started before
     * the outcome of the task that has just ended is delivered.
     *
     * @param mapper        starts the task for a value; runs on the FX thread
     * @param onBusyChanged receives {@code true} when work begins and {@code false} when none is left; see
     *                      {@link #switchMapAsync(Function, Consumer)} for the rules
     * @param <R>           the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} or {@code onBusyChanged} is {@code null}
     */
    <R> RXTaskStream<R> exhaustMapLatestAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged);

    /**
     * Starts a task for each value and delivers every result, in order of completion.
     *
     * @param mapper starts the task for a value; runs on the FX thread
     * @param <R>    the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    <R> RXTaskStream<R> flatMapAsync(Function<? super T, ? extends CompletableFuture<? extends R>> mapper);

    /**
     * Like {@link #flatMapAsync(Function)}, and reports whether any task is running. The state stays busy until
     * the last running task has completed.
     *
     * @param mapper        starts the task for a value; runs on the FX thread
     * @param onBusyChanged receives {@code true} when work begins and {@code false} when none is left; see
     *                      {@link #switchMapAsync(Function, Consumer)} for the rules
     * @param <R>           the result type
     * @return a stream of results, delivered on the FX thread
     * @throws NullPointerException if {@code mapper} or {@code onBusyChanged} is {@code null}
     */
    <R> RXTaskStream<R> flatMapAsync(
            Function<? super T, ? extends CompletableFuture<? extends R>> mapper,
            Consumer<? super Boolean> onBusyChanged);
}
