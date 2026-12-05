package io.github.leewyatt.rxcontrols.utils.stream;

/**
 * One subscription to a source: the emitter the source pushes its events into, and the handle that ends the
 * subscription. Once it has ended it passes nothing on, because not every source can stop at once. A JavaFX
 * property that is notifying its listeners still calls a listener that has just been removed, and an adapter may
 * have queued an event with {@code Platform.runLater}.
 *
 * <p>An operator that runs a function supplied by the user is such a source for the stages below it: the function
 * may end the subscription while a value is on its way through the operator.
 *
 * @param <T> the value type
 */
final class SourceSubscription<T> implements RXEmitter<T>, RXSubscription {

    private RXEmitter<T> downstream;
    private RXSubscription release = RXSubscription.EMPTY;

    SourceSubscription(RXEmitter<T> downstream) {
        this.downstream = downstream;
    }

    /**
     * Sets how the source is released when the subscription ends. An exception thrown by it goes to the thread's
     * uncaught exception handler, so that it cannot keep the rest of a pipeline from being released.
     *
     * @param release removes the listener, or whatever else the source has registered
     */
    void onEnd(RXSubscription release) {
        this.release = PipelineSupport.guarded(release);
    }

    /** {@inheritDoc} */
    @Override
    public void emit(T value) {
        if (downstream != null) {
            downstream.emit(value);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void emitError(Throwable error) {
        if (downstream != null) {
            downstream.emitError(error);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void unsubscribe() {
        downstream = null;
        RXSubscription pending = release;
        release = RXSubscription.EMPTY;
        pending.unsubscribe();
    }
}
