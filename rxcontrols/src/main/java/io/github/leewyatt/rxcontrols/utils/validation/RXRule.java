package io.github.leewyatt.rxcontrols.utils.validation;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * A synchronous rule for one value. It runs on the thread that changed the
 * value, every time the value changes, so it must be quick and must not change
 * the inputs it checks.
 *
 * @param <T> the value type
 */
@FunctionalInterface
public interface RXRule<T> {

    /**
     * Checks a value.
     *
     * @param value the current value, may be {@code null}
     * @return the problem, or {@code null} if the value passes
     */
    RXValidationMessage check(T value);

    /**
     * Creates a rule from a condition and the error reported when the
     * condition does not hold.
     *
     * @param accepted returns {@code true} for a value that passes
     * @param message  the text of the error
     * @param <T>      the value type
     * @return the rule
     * @throws NullPointerException if an argument is {@code null}
     */
    static <T> RXRule<T> of(Predicate<? super T> accepted, String message) {
        Objects.requireNonNull(accepted, "accepted");
        RXValidationMessage error = RXValidationMessage.error(message);
        return value -> accepted.test(value) ? null : error;
    }
}
