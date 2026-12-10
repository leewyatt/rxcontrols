package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectPropertyBase;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ObservableValue;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * One check of a form: the inputs it depends on, its rules, and the result for
 * the inputs as they are now. Checks are created by
 * {@link RXValidator#check(Observable...)} and
 * {@link RXValidator#check(ObservableValue)}.
 *
 * <p><b>Rules.</b> {@link #errorIf(BooleanSupplier, String) errorIf} and
 * {@link #warnIf(BooleanSupplier, String) warnIf} add a rule from a condition
 * that describes the problem and a fixed text; {@link #rule(Supplier) rule}
 * adds one that returns the message itself, for a message with a code or a
 * text that depends on the inputs; {@link #reportingRule(Consumer)
 * reportingRule} adds one that reports any number of messages, such as one
 * for each file of a list. The rules run in the order they were added; after
 * a rule that reports an error the rest do not run, unless
 * {@link #reportAll()} is set. Warnings do not stop them.
 * They run again whenever an input changes, so the {@link #statusProperty()
 * status} always belongs to the inputs as they are now. A rule that throws
 * loses the messages it reported and makes the check
 * {@link RXValidationStatus#FAILED}, with the exception as its
 * {@link #failureProperty() failure}; when an earlier rule reported an error,
 * the check stays {@link RXValidationStatus#INVALID} instead, without a
 * failure. The exception is logged. A check starts working
 * the first time any of its state is read: a view that shows the check reads
 * it, and so do validating its group and working out the status of a group
 * that includes it. Once it has started, every further configuration call
 * runs its rules again and restarts its asynchronous rule, so a check added
 * to a form that is already working may start before its configuration is
 * complete.</p>
 *
 * <p><b>Asynchronous rule.</b> A check can have one rule whose answer comes
 * later, such as a lookup on a server. It runs only after the synchronous
 * rules pass, once the inputs have stayed the same for
 * {@link #asyncDelay(Duration) a quiet period}, or at once when the group is
 * validated; meanwhile the check is {@link RXValidationStatus#PENDING}. Every
 * change of an input, and every change of {@link #when(ObservableValue)
 * applicability}, starts a new version of the inputs: the request of the
 * older version is cancelled, and an answer that arrives for it anyway is
 * dropped, also when its delivery is already queued. The answer is delivered
 * on the JavaFX Application Thread, so a check with an asynchronous rule needs
 * a running toolkit.</p>
 *
 * <p><b>Showing.</b> {@link #messagesProperty() messages} always holds every
 * message for the current inputs. {@link #visibleMessagesProperty()
 * visibleMessages} is what a view shows: it stays empty until the check is
 * {@link #revealedProperty() revealed}, which {@link RXValidationFeedback} does
 * when the user stops typing in the field or leaves it, and
 * {@link RXValidator#validate()} does for every check. Whether a form passes depends only on the status.</p>
 *
 * <p>Within one notification all four states agree: a listener of any of them
 * reads the same result from the others.</p>
 *
 * <p>A check observes its inputs with strong listeners until its group is
 * {@link RXValidator#dispose() disposed}. Use it on the thread that changes
 * its inputs.</p>
 *
 * @see RXValueCheck
 */
public class RXCheck {

    // ==================== Constants ====================

    /**
     * How long the inputs stay the same before the asynchronous rule starts,
     * unless {@link #asyncDelay(Duration)} sets another time.
     */
    public static final Duration DEFAULT_ASYNC_DELAY = Duration.millis(300.0);

    private static final Logger LOGGER = Logger.getLogger(RXCheck.class.getName());

    // ==================== Internal State ====================

    private final RXValidator validator;
    private final List<Observable> dependencies = new ArrayList<>();
    private final Set<Observable> observed = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Consumer<Report>> rules = new ArrayList<>();
    private final InvalidationListener inputListener = observable -> inputInvalidated();

    private ObservableValue<Boolean> condition;
    private boolean reportAll;
    private Function<? super Throwable, RXValidationMessage> failureDescription;
    private Supplier<? extends CompletionStage<?>> asyncRequest;
    private Function<Object, RXValidationMessage> asyncVerdict;
    private Duration asyncDelay = DEFAULT_ASYNC_DELAY;
    private boolean asyncOnDemand;
    private Duration asyncTimeout;

    private boolean evaluated;
    private boolean disposed;
    // Set while the rules run: an input that a rule changes is noticed and the
    // rules run again, instead of a nested run being overwritten by this one.
    private boolean computing;
    private boolean changedWhileComputing;
    private Result current;
    // The asynchronous work of the current version; null when there is none.
    private AsyncRun run;
    // An outside verdict, kept until the inputs change.
    private RXValidationMessage rejection;
    private RXValidationStatus baseStatus = RXValidationStatus.UNVALIDATED;
    private List<RXValidationMessage> baseMessages = List.of();
    private Throwable baseFailure;
    private final List<EditListener> editListeners = new ArrayList<>();

    // ==================== Constructors ====================

    RXCheck(RXValidator validator, Observable... dependencies) {
        this.validator = validator;
        for (Observable dependency : dependencies) {
            addDependency(dependency);
        }
    }

    // ==================== Nested Types ====================

    /**
     * Where a rule added with {@link #reportingRule(Consumer)} puts its
     * messages. The report a check gives a rule takes messages only while
     * the rule runs. To test a rule on its own, a list can stand in for the
     * report: pass {@code messages::add}.
     */
    @FunctionalInterface
    public interface Report {

        /**
         * Reports a message.
         *
         * @param message the message
         * @throws NullPointerException  if {@code message} is {@code null}
         * @throws IllegalStateException if the report of a check is used after
         *                               its rule returned
         */
        void add(RXValidationMessage message);

        /**
         * Reports an error without a code.
         *
         * @param text the text shown to the user
         * @throws NullPointerException  if {@code text} is {@code null}
         * @throws IllegalStateException if the report of a check is used after
         *                               its rule returned
         */
        default void error(String text) {
            add(RXValidationMessage.error(text));
        }

        /**
         * Reports a warning without a code.
         *
         * @param text the text shown to the user
         * @throws NullPointerException  if {@code text} is {@code null}
         * @throws IllegalStateException if the report of a check is used after
         *                               its rule returned
         */
        default void warning(String text) {
            add(RXValidationMessage.warning(text));
        }
    }

    // ==================== Configuration ====================

    /**
     * Adds a rule that reads the inputs itself, for a check over several
     * values.
     *
     * @param rule returns the problem, or {@code null} if the inputs pass
     * @return this check
     * @throws NullPointerException if {@code rule} is {@code null}
     */
    public RXCheck rule(Supplier<RXValidationMessage> rule) {
        Objects.requireNonNull(rule, "rule");
        return addRule(report -> {
            RXValidationMessage message = rule.get();
            if (message != null) {
                report.add(message);
            }
        });
    }

    /**
     * Adds a rule that reports any number of messages, for a check over
     * several values: one message for each file of a list, for example. The
     * rule runs to its end and keeps everything it reported; when that
     * includes an error, the rules after it do not run, unless
     * {@link #reportAll()} is set. A rule that throws loses what it reported.
     *
     * <p>Only the messages given to the report count: a rule written as
     * {@code report -> helper()} drops what {@code helper()} returns. For a
     * helper that returns one message, use {@link #rule(Supplier)}.</p>
     *
     * <pre>{@code
     * validator.check(files)
     *         .reportingRule(report -> {
     *             for (Attachment file : files) {
     *                 if (!isSupported(file)) {
     *                     report.error(file.name() + " is not a PDF or PNG file");
     *                 }
     *             }
     *         });
     * }</pre>
     *
     * @param rule reads the inputs and reports their problems; a rule that
     *             reports nothing lets them pass
     * @return this check
     * @throws NullPointerException if {@code rule} is {@code null}
     */
    public RXCheck reportingRule(Consumer<Report> rule) {
        return addRule(Objects.requireNonNull(rule, "rule"));
    }

    private RXCheck addRule(Consumer<Report> rule) {
        rules.add(rule);
        configurationChanged();
        return this;
    }

    /**
     * Adds a rule that reports an error while the condition holds, for a
     * check over several values.
     *
     * <pre>{@code
     * validator.check(password, confirm)
     *         .errorIf(() -> !Objects.equals(confirm.get(), password.get()), "The passwords do not match");
     * }</pre>
     *
     * @param condition reads the inputs and returns {@code true} when they have
     *                  the problem
     * @param message   the text of the error
     * @return this check
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXCheck errorIf(BooleanSupplier condition, String message) {
        return conditionRule(condition, RXValidationMessage.error(message));
    }

    /**
     * Adds a rule that reports a warning while the condition holds, for a
     * check over several values. A warning does not stop the rules and does
     * not keep the check from passing.
     *
     * @param condition reads the inputs and returns {@code true} when they
     *                  deserve the warning
     * @param message   the text of the warning
     * @return this check
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXCheck warnIf(BooleanSupplier condition, String message) {
        return conditionRule(condition, RXValidationMessage.warning(message));
    }

    private RXCheck conditionRule(BooleanSupplier condition, RXValidationMessage message) {
        Objects.requireNonNull(condition, "condition");
        return rule(() -> condition.getAsBoolean() ? message : null);
    }

    /**
     * Adds an input: a change of it runs the rules again.
     *
     * @param dependency the input
     * @return this check
     * @throws NullPointerException if {@code dependency} is {@code null}
     */
    public RXCheck dependsOn(Observable dependency) {
        addDependency(dependency);
        configurationChanged();
        return this;
    }

    /**
     * Makes this check apply only while the condition holds. While it does
     * not, the check is {@link RXValidationStatus#NOT_APPLICABLE}: it reports
     * nothing and passes. A change of the condition is a change of the inputs.
     * A second call replaces the condition.
     *
     * @param condition the condition; a {@code null} value counts as {@code false}
     * @return this check
     * @throws NullPointerException if {@code condition} is {@code null}
     */
    public RXCheck when(ObservableValue<Boolean> condition) {
        Objects.requireNonNull(condition, "condition");
        ObservableValue<Boolean> previous = this.condition;
        this.condition = condition;
        if (previous != null && !dependencies.contains(previous)) {
            unobserve(previous);
        }
        observe(condition);
        configurationChanged();
        return this;
    }

    /**
     * Keeps running the rules after a rule reported an error, instead of
     * stopping there, for example to show a password checklist.
     *
     * @return this check
     */
    public RXCheck reportAll() {
        reportAll = true;
        configurationChanged();
        return this;
    }

    /**
     * Sets the asynchronous rule of this check. Its stage completes with the
     * problem, or with {@code null} if the inputs pass; a stage that completes
     * exceptionally makes the check {@link RXValidationStatus#FAILED}. When the
     * inputs change, the check calls {@code cancel(true)} on
     * {@code toCompletableFuture()} of the stage; a stage derived from the
     * request, as {@code thenApply} returns, does not pass that on to the
     * request: use {@link #asyncRule(Supplier, Function)} for that.
     *
     * @param rule starts checking the inputs as they are at the time of the call
     * @return this check
     * @throws NullPointerException  if {@code rule} is {@code null}
     * @throws IllegalStateException if the check has an asynchronous rule already
     */
    public RXCheck asyncRule(Supplier<? extends CompletionStage<RXValidationMessage>> rule) {
        return asyncRule(rule, message -> message);
    }

    /**
     * Sets the asynchronous rule of this check as a request and the reading
     * of its answer. The check keeps the stage the request returns, so it can
     * cancel the request itself when the inputs change.
     *
     * @param request starts the request for the inputs as they are at the time of the call
     * @param verdict turns the answer into the problem, or returns {@code null}
     *                if the inputs pass; it runs on the JavaFX Application Thread
     * @param <R>     the answer type
     * @return this check
     * @throws NullPointerException  if an argument is {@code null}
     * @throws IllegalStateException if the check has an asynchronous rule already
     */
    @SuppressWarnings("unchecked")
    public <R> RXCheck asyncRule(Supplier<? extends CompletionStage<R>> request,
            Function<? super R, RXValidationMessage> verdict) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(verdict, "verdict");
        if (asyncRequest != null) {
            throw new IllegalStateException("A check has at most one asynchronous rule");
        }
        asyncRequest = request;
        asyncVerdict = answer -> verdict.apply((R) answer);
        configurationChanged();
        return this;
    }

    /**
     * Sets how long the inputs must stay the same before the asynchronous
     * rule starts, so that typing does not send a request per key. Validating
     * the group starts a waiting rule at once.
     *
     * @param delay the quiet period; zero starts the rule at once
     * @return this check
     * @throws NullPointerException     if {@code delay} is {@code null}
     * @throws IllegalArgumentException if {@code delay} is negative or unknown
     */
    public RXCheck asyncDelay(Duration delay) {
        Objects.requireNonNull(delay, "delay");
        if (delay.lessThan(Duration.ZERO) || delay.isUnknown()) {
            throw new IllegalArgumentException("The delay must not be negative: " + delay);
        }
        asyncDelay = delay;
        configurationChanged();
        return this;
    }

    /**
     * Runs the asynchronous rule only when the group is validated, not after
     * every change. Until then the check is
     * {@link RXValidationStatus#UNVALIDATED}.
     *
     * @return this check
     */
    public RXCheck asyncOnDemand() {
        asyncOnDemand = true;
        configurationChanged();
        return this;
    }

    /**
     * Gives up on the asynchronous rule after the given time: the check is
     * then {@link RXValidationStatus#FAILED} with a {@link TimeoutException},
     * and the request is cancelled. Without a timeout the check waits as long
     * as the request takes.
     *
     * @param timeout the longest time to wait for an answer
     * @return this check
     * @throws NullPointerException     if {@code timeout} is {@code null}
     * @throws IllegalArgumentException if {@code timeout} is not positive
     */
    public RXCheck asyncTimeout(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.lessThanOrEqualTo(Duration.ZERO) || timeout.isUnknown()) {
            throw new IllegalArgumentException("The timeout must be positive: " + timeout);
        }
        asyncTimeout = timeout;
        configurationChanged();
        return this;
    }

    /**
     * Sets the message shown while the inputs could not be checked, so that a
     * form that is held up says why. The status stays
     * {@link RXValidationStatus#FAILED}: the message is no verdict on the
     * inputs. Without it a failed check shows no message.
     *
     * @param description turns the cause into a message, or returns
     *                    {@code null} for none
     * @return this check
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public RXCheck describeFailure(Function<? super Throwable, RXValidationMessage> description) {
        failureDescription = Objects.requireNonNull(description, "description");
        configurationChanged();
        return this;
    }

    /**
     * Records a verdict that came from outside the rules, such as a server
     * that refused the value when the form was submitted. An error makes the
     * check {@link RXValidationStatus#INVALID} with the message, whatever the
     * asynchronous rule answers; a warning is added to the messages. The
     * verdict lasts until an input changes or the check is configured again;
     * a later call replaces it. A check that does not apply ignores it. The
     * verdict does not reveal the check: validate the group first, as a
     * submit does, or reveal the check, for it to be shown.
     *
     * <p>The check cannot tell which inputs the verdict was about. When the
     * inputs may have changed since the request was sent, such as while a
     * slow save runs, record the verdict only if they still hold the value
     * that was judged.</p>
     *
     * @param message the verdict
     * @throws NullPointerException if {@code message} is {@code null}
     */
    public void reject(RXValidationMessage message) {
        Objects.requireNonNull(message, "message");
        ensureEvaluated();
        if (disposed || current == null || !current.applicable()) {
            return;
        }
        rejection = message;
        publish(baseStatus, baseMessages, baseFailure);
    }

    // ==================== status ====================

    private final State<RXValidationStatus> status = new State<>("status", RXValidationStatus.UNVALIDATED);

    /**
     * The state of this check for the current inputs.
     *
     * @return the status property
     */
    public final ReadOnlyObjectProperty<RXValidationStatus> statusProperty() {
        return status;
    }

    /**
     * Returns the state of this check for the current inputs.
     *
     * @return the status
     */
    public final RXValidationStatus getStatus() {
        return status.get();
    }

    // ==================== messages ====================

    private final State<List<RXValidationMessage>> messages = new State<>("messages", List.of());

    /**
     * Every message for the current inputs, shown or not, as an unmodifiable
     * list.
     *
     * @return the messages property
     */
    public final ReadOnlyObjectProperty<List<RXValidationMessage>> messagesProperty() {
        return messages;
    }

    /**
     * Returns every message for the current inputs.
     *
     * @return an unmodifiable list
     */
    public final List<RXValidationMessage> getMessages() {
        return messages.get();
    }

    // ==================== visibleMessages ====================

    private final State<List<RXValidationMessage>> visibleMessages = new State<>("visibleMessages", List.of());

    /**
     * The messages a view shows: the {@link #messagesProperty() messages}
     * while the check is revealed, otherwise an empty list.
     *
     * @return the visible messages property
     */
    public final ReadOnlyObjectProperty<List<RXValidationMessage>> visibleMessagesProperty() {
        return visibleMessages;
    }

    /**
     * Returns the messages a view shows.
     *
     * @return an unmodifiable list
     */
    public final List<RXValidationMessage> getVisibleMessages() {
        return visibleMessages.get();
    }

    // ==================== failure ====================

    private final State<Throwable> failure = new State<>("failure", null);

    /**
     * Why the inputs could not be checked: the exception a rule threw, or the
     * failure of an asynchronous rule. {@code null} unless the status is
     * {@link RXValidationStatus#FAILED}.
     *
     * @return the failure property
     */
    public final ReadOnlyObjectProperty<Throwable> failureProperty() {
        return failure;
    }

    /**
     * Returns why the inputs could not be checked.
     *
     * @return the cause, or {@code null}
     */
    public final Throwable getFailure() {
        return failure.get();
    }

    // ==================== revealed ====================

    private final BooleanProperty revealed = new SimpleBooleanProperty(this, "revealed") {
        @Override
        protected void invalidated() {
            visibleMessages.put(get() ? messages.value() : List.of());
            visibleMessages.fire();
        }
    };

    /**
     * Whether the messages of this check are shown. A view reveals a check
     * when the user stops typing in its field or leaves it;
     * {@link RXValidator#validate()} reveals every check of the group and
     * {@link RXValidator#reset()} hides them again. While the property is
     * bound, those calls leave it alone.
     *
     * @return the revealed property
     */
    public final BooleanProperty revealedProperty() {
        return revealed;
    }

    /**
     * Returns whether the messages of this check are shown.
     *
     * @return whether the check is revealed
     */
    public final boolean isRevealed() {
        return revealed.get();
    }

    /**
     * Sets whether the messages of this check are shown. Does nothing while
     * the property is bound.
     *
     * @param value whether to show them
     */
    public final void setRevealed(boolean value) {
        if (!revealed.isBound()) {
            revealed.set(value);
        }
    }

    // ==================== Edits ====================

    /**
     * Told about what a view of the check reacts to besides its state: its
     * inputs changed and its rules ran again, or its group was reset.
     */
    interface EditListener {

        void inputsChanged();

        void reset();
    }

    void addEditListener(EditListener listener) {
        editListeners.add(listener);
    }

    void removeEditListener(EditListener listener) {
        editListeners.remove(listener);
    }

    // Called by RXValidator.reset(): hides the messages, and a view drops a
    // reveal it is waiting to make.
    void reset() {
        setRevealed(false);
        for (EditListener listener : List.copyOf(editListeners)) {
            listener.reset();
        }
    }

    // ==================== Group support ====================

    /**
     * Brings this check up to date without waiting: runs the rules again in
     * case an input they read changed unnoticed, starts an asynchronous rule
     * that waits for its quiet period or for a request, and runs it again if
     * it failed. A request in flight for the current inputs is kept.
     */
    void validateNow() {
        // A rule that validates its own group gets the result that is being computed.
        if (disposed || computing) {
            return;
        }
        if (!evaluated) {
            evaluate();
        } else {
            Result result = compute();
            // An input may have changed before this check was told, when the
            // group is validated from a listener of the input that runs first.
            if (!result.sameAs(current) || result.inputsDifferFrom(current)) {
                startVersion(result);
            }
        }
        if (disposed || asyncRequest == null) {
            return;
        }
        RXValidationStatus shown = status.value();
        if (shown == RXValidationStatus.PENDING && run != null) {
            run.startNowIfWaiting();
        } else if (shown == RXValidationStatus.UNVALIDATED
                || shown == RXValidationStatus.FAILED && current.failure() == null) {
            AsyncRun started = new AsyncRun();
            run = started;
            publish(RXValidationStatus.PENDING, current.messages(), null);
            if (run == started) {
                started.start();
            }
        }
    }

    void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        for (Observable observable : observed) {
            observable.removeListener(inputListener);
        }
        observed.clear();
        editListeners.clear();
        cancelRun();
    }

    // ==================== Evaluation ====================

    // The inputs are the values the rules ran on, and the applicability; an
    // input that has no value, such as a list, stands for itself.
    private record Result(boolean applicable, List<RXValidationMessage> messages, boolean error, Throwable failure,
            List<Object> inputs) {

        private boolean sameAs(Result other) {
            return other != null && applicable == other.applicable && error == other.error
                    && messages.equals(other.messages) && (failure == null) == (other.failure == null);
        }

        private boolean inputsDifferFrom(Result other) {
            return other != null && !inputs.equals(other.inputs);
        }
    }

    private void addDependency(Observable dependency) {
        Objects.requireNonNull(dependency, "dependency");
        dependencies.add(dependency);
        observe(dependency);
    }

    private void observe(Observable observable) {
        if (!disposed && observed.add(observable)) {
            observable.addListener(inputListener);
        }
    }

    private void unobserve(Observable observable) {
        if (observed.remove(observable)) {
            observable.removeListener(inputListener);
        }
    }

    private void configurationChanged() {
        if (evaluated) {
            evaluate();
        }
    }

    private void inputInvalidated() {
        // An input that a rule changes while it runs is not an edit.
        boolean byRule = computing;
        if (evaluated || computing) {
            evaluate();
        }
        if (!byRule && !disposed) {
            for (EditListener listener : List.copyOf(editListeners)) {
                listener.inputsChanged();
            }
        }
    }

    private void ensureEvaluated() {
        if (!evaluated) {
            evaluate();
        }
    }

    private void evaluate() {
        if (disposed) {
            return;
        }
        if (computing) {
            changedWhileComputing = true;
            return;
        }
        startVersion(compute());
    }

    private Result compute() {
        computing = true;
        try {
            Result result;
            do {
                changedWhileComputing = false;
                result = runRules();
            } while (changedWhileComputing);
            return result;
        } finally {
            computing = false;
        }
    }

    private Result runRules() {
        // A binding that is not read again reports no further change.
        List<Object> values = new ArrayList<>(dependencies.size() + 1);
        for (Observable dependency : dependencies) {
            values.add(dependency instanceof ObservableValue<?> value ? value.getValue() : dependency);
        }
        Boolean applies = condition == null ? Boolean.TRUE : condition.getValue();
        values.add(applies);
        List<Object> inputs = Collections.unmodifiableList(values);
        if (!Boolean.TRUE.equals(applies)) {
            return new Result(false, List.of(), false, null, inputs);
        }
        List<RXValidationMessage> found = new ArrayList<>();
        boolean error = false;
        for (Consumer<Report> rule : rules) {
            RuleReport report = new RuleReport();
            try {
                rule.accept(report);
            } catch (RuntimeException e) {
                // What the rule reported before it threw is incomplete, so none of it counts.
                return new Result(true, List.copyOf(found), error, e, inputs);
            } finally {
                report.closed = true;
            }
            found.addAll(report.messages);
            if (report.error) {
                error = true;
                if (!reportAll) {
                    break;
                }
            }
        }
        return new Result(true, List.copyOf(found), error, null, inputs);
    }

    // The report of one run of one rule. It is closed when the rule returns:
    // a message reported later would belong to inputs that may have changed.
    private static final class RuleReport implements Report {

        private final List<RXValidationMessage> messages = new ArrayList<>();
        private boolean error;
        private boolean closed;

        @Override
        public void add(RXValidationMessage message) {
            Objects.requireNonNull(message, "message");
            if (closed) {
                throw new IllegalStateException("A rule can report only while it runs");
            }
            messages.add(message);
            if (message.isError()) {
                error = true;
            }
        }
    }

    // Starts a new version of the inputs with the given result of the rules.
    private void startVersion(Result result) {
        if (result.failure() != null && (current == null || current.failure() == null)) {
            LOGGER.log(Level.WARNING, "A rule of a validation check threw; the check fails until it stops throwing",
                    result.failure());
        }
        evaluated = true;
        current = result;
        rejection = null;
        cancelRun();
        // The waiting attempts are detached before anything is published, so
        // none of them can end with a verdict on inputs it did not start
        // with; they are told once the new state is complete.
        Runnable notifySuperseded = validator.detachAttempts();
        RXValidationStatus next;
        List<RXValidationMessage> found = result.messages();
        Throwable cause = null;
        AsyncRun started = null;
        if (!result.applicable()) {
            next = RXValidationStatus.NOT_APPLICABLE;
        } else if (result.error()) {
            next = RXValidationStatus.INVALID;
        } else if (result.failure() != null) {
            next = RXValidationStatus.FAILED;
            cause = result.failure();
            found = withDescription(found, cause);
        } else if (asyncRequest == null) {
            next = RXValidationStatus.VALID;
        } else if (asyncOnDemand) {
            next = RXValidationStatus.UNVALIDATED;
        } else {
            next = RXValidationStatus.PENDING;
            started = new AsyncRun();
            run = started;
        }
        publish(next, found, cause);
        // Started after it is published, so that a request that fails at once
        // is not overwritten with PENDING; a listener may have replaced it.
        if (started != null && run == started) {
            started.startAfter(asyncDelay);
        }
        notifySuperseded.run();
    }

    private List<RXValidationMessage> withDescription(List<RXValidationMessage> found, Throwable cause) {
        if (failureDescription == null) {
            return found;
        }
        RXValidationMessage description;
        try {
            description = failureDescription.apply(cause);
        } catch (RuntimeException e) {
            // The check still fails, without a description, instead of being left half updated.
            LOGGER.log(Level.WARNING, "The failure description of a validation check threw", e);
            return found;
        }
        return description == null ? found : append(found, description);
    }

    // Writes every state first and notifies afterwards, so that a listener of
    // one state reads the same result from the others. A listener that
    // changes an input publishes the newer result completely; what is left of
    // this notification then reports that newer result.
    //
    // The group takes part at three points. For a new version, startVersion
    // detaches the waiting attempts before anything is published, so that
    // none ends with a verdict on inputs it did not start with. Here the
    // summaries are updated before the check's own listeners run, so that
    // they read the group up to date, and the attempts settle after them, so
    // that a callback finds the views of the check up to date.
    private void publish(RXValidationStatus nextStatus, List<RXValidationMessage> nextMessages,
            Throwable nextFailure) {
        baseStatus = nextStatus;
        baseMessages = nextMessages;
        baseFailure = nextFailure;
        RXValidationStatus shownStatus = nextStatus;
        List<RXValidationMessage> shownMessages = nextMessages;
        Throwable shownFailure = nextFailure;
        if (rejection != null) {
            shownMessages = append(nextMessages, rejection);
            if (rejection.isError()) {
                shownStatus = RXValidationStatus.INVALID;
                shownFailure = null;
            }
        }
        status.put(shownStatus);
        messages.put(shownMessages);
        visibleMessages.put(revealed.get() ? shownMessages : List.of());
        failure.put(shownFailure);
        validator.summaryChanged();
        failure.fire();
        messages.fire();
        visibleMessages.fire();
        status.fire();
        validator.settleAttempts();
    }

    private static List<RXValidationMessage> append(List<RXValidationMessage> list, RXValidationMessage message) {
        List<RXValidationMessage> all = new ArrayList<>(list.size() + 1);
        all.addAll(list);
        all.add(message);
        return List.copyOf(all);
    }

    private void cancelRun() {
        AsyncRun obsolete = run;
        run = null;
        if (obsolete != null) {
            obsolete.cancel();
        }
    }

    private static Throwable unwrap(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    /**
     * The asynchronous work for one version of the inputs, or for one more try
     * of the same version. It counts only while it is the check's current run:
     * whatever it delivers after a newer version or a dispose has replaced it
     * is dropped. A rejection does not replace it: its answer still updates
     * the result under the rejection. The identity of the run is compared, not
     * the value it was started for.
     */
    private final class AsyncRun {

        private PauseTransition delayTimer;
        private PauseTransition timeoutTimer;
        private CompletableFuture<?> future;
        // What the callback on the stage reaches this run through. The stage
        // keeps its callback until it completes, which a stage that cannot be
        // cancelled may never do, so this is emptied once the run stops
        // counting: the stage then holds neither the run nor its group.
        private AtomicReference<AsyncRun> receiver;
        private boolean started;

        private void startAfter(Duration delay) {
            if (delay.lessThanOrEqualTo(Duration.ZERO)) {
                start();
            } else {
                delayTimer = play(delay, this::start);
            }
        }

        private void startNowIfWaiting() {
            if (!started) {
                if (delayTimer != null) {
                    delayTimer.stop();
                }
                start();
            }
        }

        private void start() {
            // A timer that was stopped may still fire once in the frame it was stopped in.
            if (run != this || started) {
                return;
            }
            started = true;
            delayTimer = null;
            CompletionStage<?> stage;
            try {
                stage = Objects.requireNonNull(asyncRequest.get(), "The asynchronous rule returned null");
            } catch (RuntimeException e) {
                finish(null, e);
                return;
            }
            try {
                future = stage.toCompletableFuture();
            } catch (UnsupportedOperationException e) {
                // A stage that cannot be cancelled; its late answer is still dropped.
                future = null;
            }
            if (run != this) {
                // The request changed an input.
                cancelQuietly(future);
                return;
            }
            if (asyncTimeout != null) {
                // The timer ends in an animation pulse, where JavaFX does not allow
                // showAndWait; the time-out is handled after the pulse, so that a
                // callback of the outcome may open a dialog and wait.
                timeoutTimer = play(asyncTimeout, () -> Platform.runLater(this::timedOut));
            }
            // The answer may come on any thread; it is handled on the JavaFX
            // Application Thread, where whether it is still wanted is decided.
            AtomicReference<AsyncRun> answerTo = new AtomicReference<>(this);
            receiver = answerTo;
            stage.whenComplete((answer, error) -> Platform.runLater(() -> {
                AsyncRun target = answerTo.get();
                if (target != null) {
                    target.finish(answer, error);
                }
            }));
        }

        private void stopReceiving() {
            if (receiver != null) {
                receiver.set(null);
                receiver = null;
            }
        }

        private void timedOut() {
            if (run != this) {
                return;
            }
            cancelQuietly(future);
            finish(null, new TimeoutException("No answer within " + asyncTimeout));
        }

        private void finish(Object answer, Throwable error) {
            if (run != this) {
                return;
            }
            if (timeoutTimer != null) {
                timeoutTimer.stop();
                timeoutTimer = null;
            }
            List<RXValidationMessage> found = current.messages();
            RXValidationMessage verdict = null;
            Throwable problem = error;
            if (problem == null) {
                try {
                    verdict = asyncVerdict.apply(answer);
                } catch (RuntimeException e) {
                    LOGGER.log(Level.WARNING, "The verdict of a validation check's asynchronous rule threw", e);
                    problem = e;
                }
            }
            RXValidationStatus next;
            List<RXValidationMessage> shown;
            Throwable cause = null;
            if (problem != null) {
                // A cancellation the check did not ask for also means "could not be checked".
                cause = unwrap(problem);
                next = RXValidationStatus.FAILED;
                shown = withDescription(found, cause);
            } else if (verdict == null) {
                next = RXValidationStatus.VALID;
                shown = found;
            } else {
                next = verdict.isError() ? RXValidationStatus.INVALID : RXValidationStatus.VALID;
                shown = append(found, verdict);
            }
            if (run != this) {
                // The verdict or the failure description changed an input; the
                // answer belongs to the older inputs.
                return;
            }
            run = null;
            stopReceiving();
            publish(next, shown, cause);
        }

        private void cancel() {
            if (delayTimer != null) {
                delayTimer.stop();
            }
            if (timeoutTimer != null) {
                timeoutTimer.stop();
            }
            stopReceiving();
            cancelQuietly(future);
        }

        private PauseTransition play(Duration delay, Runnable task) {
            PauseTransition timer = new PauseTransition(delay);
            timer.setOnFinished(event -> task.run());
            timer.play();
            return timer;
        }

        private void cancelQuietly(CompletableFuture<?> task) {
            if (task == null) {
                return;
            }
            try {
                task.cancel(true);
            } catch (RuntimeException e) {
                Thread thread = Thread.currentThread();
                thread.getUncaughtExceptionHandler().uncaughtException(thread, e);
            }
        }
    }

    /**
     * A state of the check. Reading it starts the check; writing it and
     * notifying are separate steps, so that all states can be written before
     * the first listener runs.
     */
    private final class State<T> extends ReadOnlyObjectPropertyBase<T> {

        private final String name;
        private T value;
        private boolean changed;

        private State(String name, T initialValue) {
            this.name = name;
            this.value = initialValue;
        }

        @Override
        public T get() {
            ensureEvaluated();
            return value;
        }

        @Override
        public Object getBean() {
            return RXCheck.this;
        }

        @Override
        public String getName() {
            return name;
        }

        private T value() {
            return value;
        }

        private void put(T next) {
            if (!Objects.equals(value, next)) {
                value = next;
                changed = true;
            }
        }

        private void fire() {
            if (changed) {
                changed = false;
                fireValueChangedEvent();
            }
        }
    }
}
