package io.github.leewyatt.rxcontrols.utils.stream;

import javafx.application.Platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A stream for broadcasting values or application events to multiple components. Each call to
 * {@link #emit(Object)} delivers the value synchronously to current subscribers, even if the value is
 * the same as the last one. New subscribers receive only future events.
 *
 * <p>For example, a file browser can publish a file name once and let a preview and a history view react
 * independently. Pass the subject as an {@link RXEmitter} to the publisher and as an {@link RXObservableStream}
 * to components that only subscribe.
 *
 * <pre>{@code
 * RXSubject<String> opened = RXStreams.subject();
 * RXSubscription preview = opened.subscribe(previewPane::showFile);
 * RXSubscription history = opened.subscribe(historyView::record);
 *
 * opened.emit("Route.txt");
 * history.unsubscribe();
 * opened.emit("Kit.txt"); // Only the preview receives this event.
 * preview.unsubscribe();
 * }</pre>
 *
 * <p>{@link #emit(Object)} and {@link #emitError(Throwable)} must be called on the JavaFX Application Thread.
 * Background threads can use {@link #post(Object)} for progress updates when only the latest value matters.
 *
 * @param <T> the value type
 */
public final class RXSubject<T> extends AbstractStream<T> implements RXEmitter<T> {

    private static final Object NOTHING_POSTED = new Object();

    // Copy-on-write so that subscribing or unsubscribing from inside a callback does not disturb a delivery
    // that is in progress.
    private final List<RXEmitter<T>> subscribers = new CopyOnWriteArrayList<>();
    private final AtomicReference<Object> posted = new AtomicReference<>(NOTHING_POSTED);

    RXSubject() {
    }

    /**
     * Sends a value to every subscriber.
     *
     * @param value the value, may be {@code null}
     * @throws IllegalStateException if not called on the JavaFX Application Thread
     */
    @Override
    public void emit(T value) {
        PipelineSupport.checkFxThread("emit");
        for (RXEmitter<T> subscriber : subscribers) {
            subscriber.emit(value);
        }
    }

    /**
     * Sends an error to every subscriber.
     *
     * @param error the error
     * @throws IllegalStateException if not called on the JavaFX Application Thread
     */
    @Override
    public void emitError(Throwable error) {
        PipelineSupport.checkFxThread("emitError");
        for (RXEmitter<T> subscriber : subscribers) {
            subscriber.emitError(error);
        }
    }

    /**
     * Hands the latest value over to the JavaFX Application Thread. May be called from any thread.
     *
     * <p>This is latest-value delivery, not a queue: when several values are posted before the FX thread gets to
     * them, only the most recent one is emitted. That keeps a fast producer, such as a download loop reporting
     * progress, from flooding the FX thread. Do not use it for values that must all arrive.
     *
     * @param value the value, may be {@code null}
     */
    public void post(T value) {
        if (posted.getAndSet(value) == NOTHING_POSTED) {
            Platform.runLater(this::emitPosted);
        }
    }

    private void emitPosted() {
        @SuppressWarnings("unchecked")
        T value = (T) posted.getAndSet(NOTHING_POSTED);
        emit(value);
    }

    @Override
    RXSubscription subscribeActual(RXEmitter<T> downstream) {
        SourceSubscription<T> subscription = new SourceSubscription<>(downstream);
        subscribers.add(subscription);
        subscription.onEnd(() -> subscribers.remove(subscription));
        return subscription;
    }
}
