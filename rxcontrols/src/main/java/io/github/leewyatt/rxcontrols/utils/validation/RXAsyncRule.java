package io.github.leewyatt.rxcontrols.utils.validation;

import java.util.concurrent.CompletionStage;

/**
 * A rule whose answer comes later, such as a lookup on a server. It is called
 * on the JavaFX Application Thread, only after the synchronous rules of its
 * check pass; the work belongs in the returned stage, which may complete on
 * any thread.
 *
 * <p>The stage completes with the problem, or with {@code null} if the value
 * passes. A stage that completes exceptionally means the value could not be
 * checked ({@link RXValidationStatus#FAILED}); it is no verdict on the value.
 * To let a check cancel a request whose answer has to be read first, use the
 * two-part form {@link RXValueCheck#asyncRule(java.util.function.Function, java.util.function.Function)}.</p>
 *
 * @param <T> the value type
 */
@FunctionalInterface
public interface RXAsyncRule<T> {

    /**
     * Starts checking a value.
     *
     * @param value the value at the time of the call
     * @return a stage that completes with the problem, or with {@code null}
     */
    CompletionStage<RXValidationMessage> check(T value);
}
