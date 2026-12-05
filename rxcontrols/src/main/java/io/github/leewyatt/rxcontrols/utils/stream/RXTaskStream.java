package io.github.leewyatt.rxcontrols.utils.stream;

/**
 * The stream of results returned by {@link RXObservableStream#switchMapAsync},
 * {@link RXObservableStream#exhaustMapAsync}, {@link RXObservableStream#exhaustMapLatestAsync} and
 * {@link RXObservableStream#flatMapAsync}. Besides the operators of every stream it offers control over the tasks of
 * the operator that created it.
 *
 * @param <T> the result type
 */
public interface RXTaskStream<T> extends RXObservableStream<T> {

    /**
     * Cancels the work of this operator whenever the given stream emits, and stays subscribed. Use it for an
     * action that ends the current round without supplying a new value, such as pressing Escape in an
     * auto-complete field or clicking a cancel button:
     *
     * <pre>{@code
     * RXStreams.values(field.textProperty())
     *         .switchMapAsync(Duration.millis(300), directory::findRecipients)
     *         .cancelOn(dismissals)
     *         .subscribe(this::showSuggestions, this::showError);
     * }</pre>
     *
     * <p>Every value of the signal, whatever it is, has these effects:
     * <ul>
     * <li>A value that is waiting for the delay is dropped; the mapper is not called for it.
     * <li>Running tasks are cancelled with {@code cancel(true)}. Neither their results nor their errors are
     * delivered, not even if a task has already completed. Whether the underlying work actually stops depends on
     * the task.
     * <li>A value retained by {@code exhaustMapLatestAsync} is dropped.
     * <li>The busy callback reports {@code false} if work was pending or running and no new work has taken its
     * place. New work takes its place when code that reacts to the cancellation of a task, for example a dependent
     * stage of its future, feeds in a value at once: the state then stays busy until that work has ended.
     * <li>Nothing is emitted because of the signal, and the next value of this stream starts work as usual.
     * </ul>
     * A signal that arrives while there is no work has no effect.
     *
     * <p>The signal cancels the work of this one operator. Operators above it keep their state: a value held back
     * by an earlier {@code debounce} is still released afterwards, and {@code distinctUntilChanged} still remembers
     * the value whose task was cancelled. Where the wait has to be cancelled as well, let the operator do the
     * waiting: {@code switchMapAsync(delay, mapper)}.
     *
     * <p>The signal is subscribed and unsubscribed together with this stream. Its errors are passed to the
     * subscriber and cancel nothing.
     *
     * @param signal the stream whose values cancel the work; only the moment at which a value arrives matters
     * @return a stream that is also cancelled by the given signal; call it again to add another signal
     * @throws NullPointerException if {@code signal} is {@code null}
     */
    RXTaskStream<T> cancelOn(RXObservableStream<?> signal);
}
