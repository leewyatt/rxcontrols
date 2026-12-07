package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.Observable;
import javafx.beans.value.ObservableValue;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A check of one value, whose rules receive the value. Created by
 * {@link RXValidator#check(ObservableValue)}.
 *
 * <pre>{@code
 * RXValueCheck<String> name = validator.check(model.nameProperty())
 *         .rule(text -> !text.isBlank(), "Enter a name")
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
    public RXValueCheck<T> describeFailure(Function<? super Throwable, RXValidationMessage> description) {
        super.describeFailure(description);
        return this;
    }
}
