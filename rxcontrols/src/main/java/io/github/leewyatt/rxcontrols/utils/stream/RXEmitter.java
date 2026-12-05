package io.github.leewyatt.rxcontrols.utils.stream;

/**
 * Receives the values and errors of a stream.
 *
 * <p>Errors do not terminate a stream: after {@link #emitError(Throwable)} further values may follow.
 * Both methods must be called on the JavaFX Application Thread.
 *
 * @param <T> the value type
 */
public interface RXEmitter<T> {

    /**
     * Passes a value downstream.
     *
     * @param value the value, may be {@code null}
     */
    void emit(T value);

    /**
     * Passes an error downstream.
     *
     * @param error the error
     */
    void emitError(Throwable error);
}
