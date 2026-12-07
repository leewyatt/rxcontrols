package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectPropertyBase;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ObservableValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One check of a form: the inputs it depends on, its rules, and the result for
 * the inputs as they are now. Checks are created by
 * {@link RXValidator#check(Observable...)} and
 * {@link RXValidator#check(ObservableValue)}.
 *
 * <p><b>Rules.</b> The rules run in the order they were added and stop at the
 * first error, unless {@link #reportAll()} is set; warnings do not stop them.
 * They run again whenever an input changes, so the {@link #statusProperty()
 * status} always belongs to the inputs as they are now. A rule that throws
 * makes the check {@link RXValidationStatus#FAILED}, with the exception as its
 * {@link #failureProperty() failure}. A check starts working the first time
 * any of its state is read; reading it, or validating its group, is what a
 * view does.</p>
 *
 * <p><b>Showing.</b> {@link #messagesProperty() messages} always holds every
 * message for the current inputs. {@link #visibleMessagesProperty()
 * visibleMessages} is what a view shows: it stays empty until the check is
 * {@link #revealedProperty() revealed}, which {@link RXValidationFeedback} does
 * when the user leaves the field and {@link RXValidator#validate()} does for
 * every check. Whether a form passes depends only on the status.</p>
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

    // ==================== Internal State ====================

    private final RXValidator validator;
    private final List<Observable> dependencies = new ArrayList<>();
    private final Set<Observable> observed = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Supplier<RXValidationMessage>> rules = new ArrayList<>();
    private final InvalidationListener inputListener = observable -> inputInvalidated();

    private ObservableValue<Boolean> condition;
    private boolean reportAll;
    private Function<? super Throwable, RXValidationMessage> failureDescription;

    private boolean evaluated;
    private boolean disposed;
    // Set while the rules run: an input that a rule changes is noticed and the
    // rules run again, instead of a nested run being overwritten by this one.
    private boolean computing;
    private boolean changedWhileComputing;
    private Result current;
    // An outside verdict, kept until the inputs change.
    private RXValidationMessage rejection;
    private RXValidationStatus baseStatus = RXValidationStatus.UNVALIDATED;
    private List<RXValidationMessage> baseMessages = List.of();
    private Throwable baseFailure;

    // ==================== Constructors ====================

    RXCheck(RXValidator validator, Observable... dependencies) {
        this.validator = validator;
        for (Observable dependency : dependencies) {
            addDependency(dependency);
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
        rules.add(Objects.requireNonNull(rule, "rule"));
        configurationChanged();
        return this;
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
     * Reports the result of every rule instead of stopping at the first
     * error, for example to show a password checklist.
     *
     * @return this check
     */
    public RXCheck reportAll() {
        reportAll = true;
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
     * check {@link RXValidationStatus#INVALID} with the message; a warning is
     * added to the messages. The verdict lasts until an input changes; a later
     * call replaces it. A check that does not apply ignores it.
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
     * when the user leaves its field; {@link RXValidator#validate()} reveals
     * every check of the group and {@link RXValidator#reset()} hides them
     * again. While the property is bound, those calls leave it alone.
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

    // ==================== Group support ====================

    /**
     * Brings this check up to date without waiting: runs the rules again in
     * case an input they read changed unnoticed.
     */
    void validateNow() {
        // A rule that validates its own group gets the result that is being computed.
        if (disposed || computing) {
            return;
        }
        if (!evaluated) {
            evaluate();
            return;
        }
        Result result = compute();
        if (!result.sameAs(current)) {
            startVersion(result);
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
    }

    // ==================== Evaluation ====================

    private record Result(boolean applicable, List<RXValidationMessage> messages, boolean error, Throwable failure) {

        private static final Result NOT_APPLICABLE = new Result(false, List.of(), false, null);

        private boolean sameAs(Result other) {
            return other != null && applicable == other.applicable && error == other.error
                    && messages.equals(other.messages) && (failure == null) == (other.failure == null);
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
        if (evaluated || computing) {
            evaluate();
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
        for (Observable dependency : dependencies) {
            if (dependency instanceof ObservableValue<?> value) {
                value.getValue();
            }
        }
        if (condition != null && !Boolean.TRUE.equals(condition.getValue())) {
            return Result.NOT_APPLICABLE;
        }
        List<RXValidationMessage> found = new ArrayList<>();
        boolean error = false;
        for (Supplier<RXValidationMessage> rule : rules) {
            RXValidationMessage message;
            try {
                message = rule.get();
            } catch (RuntimeException e) {
                return new Result(true, List.copyOf(found), error, e);
            }
            if (message == null) {
                continue;
            }
            found.add(message);
            if (message.isError()) {
                error = true;
                if (!reportAll) {
                    break;
                }
            }
        }
        return new Result(true, List.copyOf(found), error, null);
    }

    // Starts a new version of the inputs with the given result of the rules.
    private void startVersion(Result result) {
        evaluated = true;
        current = result;
        rejection = null;
        // The waiting attempts are detached before anything is published, so
        // none of them can end with a verdict on inputs it did not start
        // with; they are told once the new state is complete.
        Runnable notifySuperseded = validator.inputChanged();
        RXValidationStatus next;
        List<RXValidationMessage> found = result.messages();
        Throwable cause = null;
        if (!result.applicable()) {
            next = RXValidationStatus.NOT_APPLICABLE;
        } else if (result.error()) {
            next = RXValidationStatus.INVALID;
        } else if (result.failure() != null) {
            next = RXValidationStatus.FAILED;
            cause = result.failure();
            found = withDescription(found, cause);
        } else {
            next = RXValidationStatus.VALID;
        }
        publish(next, found, cause);
        notifySuperseded.run();
    }

    private List<RXValidationMessage> withDescription(List<RXValidationMessage> found, Throwable cause) {
        RXValidationMessage description = failureDescription == null ? null : failureDescription.apply(cause);
        return description == null ? found : append(found, description);
    }

    // Writes every state first and notifies afterwards, so that a listener of
    // one state reads the same result from the others, and from the group,
    // which takes the new result into account before any of them runs. A
    // listener that changes an input publishes the newer result completely;
    // what is left of this notification then reports that newer result.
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
        validator.checkChanged();
        failure.fire();
        messages.fire();
        visibleMessages.fire();
        status.fire();
    }

    private static List<RXValidationMessage> append(List<RXValidationMessage> list, RXValidationMessage message) {
        List<RXValidationMessage> all = new ArrayList<>(list.size() + 1);
        all.addAll(list);
        all.add(message);
        return List.copyOf(all);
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
