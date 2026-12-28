package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.Observable;
import javafx.beans.value.ObservableValue;
import javafx.util.Duration;

import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A check of one value, whose rules receive the value, which may be
 * {@code null}. Created by {@link RXValidator#check(ObservableValue)}.
 *
 * <pre>{@code
 * RXValueCheck<String> name = validator.check(model.nameProperty())
 *         .errorIf(text -> text == null || text.isBlank(), "Enter a name")
 *         .errorIf(text -> text.length() > 20, "Use at most 20 characters");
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
     * Adds a rule that reports an error when the condition holds for the
     * value.
     *
     * <pre>{@code
     * check.errorIf(String::isBlank, "Enter a code")
     *         .errorIf(text -> text.length() < 4, "Use at least 4 characters");
     * }</pre>
     *
     * @param condition returns {@code true} for a value that has the problem;
     *                  it receives the value, which may be {@code null}
     * @param message   the text of the error
     * @return this check
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValueCheck<T> errorIf(Predicate<? super T> condition, String message) {
        return valueConditionRule(condition, RXValidationMessage.error(message));
    }

    /**
     * Adds a rule that reports a warning when the condition holds for the
     * value. A warning does not stop the rules and does not keep the check
     * from passing.
     *
     * @param condition returns {@code true} for a value that deserves the
     *                  warning; it receives the value, which may be {@code null}
     * @param message   the text of the warning
     * @return this check
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValueCheck<T> warnIf(Predicate<? super T> condition, String message) {
        return valueConditionRule(condition, RXValidationMessage.warning(message));
    }

    private RXValueCheck<T> valueConditionRule(Predicate<? super T> condition, RXValidationMessage message) {
        Objects.requireNonNull(condition, "condition");
        return rule(value -> condition.test(value) ? message : null);
    }

    /**
     * Adds a rule for the value that reports any number of messages, such as
     * one for each file of a list. See {@link RXCheck#reportingRule(Consumer)}.
     *
     * <pre>{@code
     * ListProperty<Attachment> attachments = new SimpleListProperty<>(FXCollections.observableArrayList());
     * validator.check(attachments)
     *         .reportingRule((files, report) -> {
     *             for (Attachment file : files) {
     *                 if (file.size() > MAX_FILE_SIZE) {
     *                     report.error(file.name() + " is larger than 10 MB");
     *                 }
     *             }
     *         });
     * }</pre>
     *
     * @param rule receives the value, which may be {@code null}, and reports
     *             its problems; a rule that reports nothing lets it pass
     * @return this check
     * @throws NullPointerException if {@code rule} is {@code null}
     */
    public RXValueCheck<T> reportingRule(BiConsumer<? super T, Report> rule) {
        Objects.requireNonNull(rule, "rule");
        super.reportingRule(report -> rule.accept(value.getValue(), report));
        return this;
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
    public RXValueCheck<T> reportingRule(Consumer<Report> rule) {
        super.reportingRule(rule);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> errorIf(BooleanSupplier condition, String message) {
        super.errorIf(condition, message);
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RXValueCheck<T> warnIf(BooleanSupplier condition, String message) {
        super.warnIf(condition, message);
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
