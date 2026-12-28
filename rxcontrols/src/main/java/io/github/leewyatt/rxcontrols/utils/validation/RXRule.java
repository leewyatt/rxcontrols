package io.github.leewyatt.rxcontrols.utils.validation;

/**
 * A synchronous rule for one value. It runs on the thread that changed the
 * value, every time the value changes, so it must be quick and must not change
 * the inputs it checks.
 *
 * <p>A rule that is only a condition and a fixed text is shorter with
 * {@link RXValueCheck#errorIf(java.util.function.Predicate, String) errorIf} or
 * {@link RXValueCheck#warnIf(java.util.function.Predicate, String) warnIf}. A
 * rule that reports several messages, such as one for each file of a list, is
 * added with
 * {@link RXValueCheck#reportingRule(java.util.function.BiConsumer) reportingRule}.</p>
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
}
