package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.Observable;
import javafx.beans.value.ObservableValue;
import javafx.util.Duration;

import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A check of one value, whose rules receive the value, which may be
 * {@code null}. Created by {@link RXValidator#check(ObservableValue)}.
 *
 * <pre>{@code
 * RXValueCheck<String> name = validator.check(model.nameProperty())
 *         .rule(text -> text != null && !text.isBlank(), "Enter a name")
 *         .rule(text -> text.length() <= 20, "Use at most 20 characters");
 * }</pre>
 *
 * @param <T> the value type
 */
public final class RXValueCheck<T> extends RXCheck {

    private final ObservableValue<T> value;

    RXValueCheck(RXValidator validator, ObservableValue<T> value) {
        super(validator, value);
        this.value = value;
    }

    // ==================== Rules for the value ====================

    /**
     * Adds a rule for the value.
     *
     * @param rule the rule
     * @return this check
     * @throws NullPointerException if {@code rule} is {@code null}
     */
    public RXValueCheck<T> rule(RXRule<? super T> rule) {
        Objects.requireNonNull(rule, "rule");
        super.rule(() -> rule.check(value.getValue()));
        return this;
    }

    /**
     * Adds a rule from a condition and the error reported when the condition
     * does not hold.
     *
     * @param accepted returns {@code true} for a value that passes
     * @param message  the text of the error
     * @return this check
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValueCheck<T> rule(Predicate<? super T> accepted, String message) {
        return rule(RXRule.of(accepted, message));
    }

    /**
     * Sets the asynchronous rule for the value. See
     * {@link RXCheck#asyncRule(Supplier)}.
     *
     * @param rule the rule
     * @return this check
     * @throws NullPointerException  if {@code rule} is {@code null}
     * @throws IllegalStateException if the check has an asynchronous rule already
     */
    public RXValueCheck<T> asyncRule(RXAsyncRule<? super T> rule) {
        Objects.requireNonNull(rule, "rule");
        super.asyncRule(() -> rule.check(value.getValue()));
        return this;
    }

    /**
     * Sets the asynchronous rule for the value as a request and the reading
     * of its answer, so that the check can cancel the request it was given
     * when the value changes.
     *
     * <pre>{@code
     * check.asyncRule(service::isAvailable,
     *         free -> free ? null : RXValidationMessage.error("This name is taken"));
     * }</pre>
     *
     * @param request starts the request for a value
     * @param verdict turns the answer into the problem, or returns {@code null}
     *                if the value passes; it runs on the JavaFX Application Thread
     * @param <R>     the answer type
     * @return this check
     * @throws NullPointerException  if an argument is {@code null}
     * @throws IllegalStateException if the check has an asynchronous rule already
     */
    public <R> RXValueCheck<T> asyncRule(Function<? super T, ? extends CompletionStage<R>> request,
            Function<? super R, RXValidationMessage> verdict) {
        Objects.requireNonNull(request, "request");
        super.asyncRule(() -> request.apply(value.getValue()), verdict);
        return this;
    }

    // ==================== Configuration ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> rule(Supplier<RXValidationMessage> rule) {
        super.rule(rule);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> dependsOn(Observable dependency) {
        super.dependsOn(dependency);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> when(ObservableValue<Boolean> condition) {
        super.when(condition);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> reportAll() {
        super.reportAll();
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> asyncRule(Supplier<? extends CompletionStage<RXValidationMessage>> rule) {
        super.asyncRule(rule);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <R> RXValueCheck<T> asyncRule(Supplier<? extends CompletionStage<R>> request,
            Function<? super R, RXValidationMessage> verdict) {
        super.asyncRule(request, verdict);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> asyncDelay(Duration delay) {
        super.asyncDelay(delay);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> asyncOnDemand() {
        super.asyncOnDemand();
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> asyncTimeout(Duration timeout) {
        super.asyncTimeout(timeout);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> describeFailure(Function<? super Throwable, RXValidationMessage> description) {
        super.describeFailure(description);
        return this;
    }
}
