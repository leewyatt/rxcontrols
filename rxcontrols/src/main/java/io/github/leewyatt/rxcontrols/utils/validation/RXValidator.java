package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.Observable;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectPropertyBase;
import javafx.beans.value.ObservableValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A group of checks that is passed as a whole: a form, or one step of a
 * wizard.
 *
 * <pre>{@code
 * RXValidator validator = new RXValidator();
 * RXValueCheck<String> name = validator.check(model.nameProperty())
 *         .errorIf(text -> text == null || text.isBlank(), "Enter a name");
 * RXCheck confirm = validator.check(model.passwordProperty(), model.confirmProperty())
 *         .errorIf(() -> !Objects.equals(model.getConfirm(), model.getPassword()),
 *                 "The passwords do not match");
 *
 * submit.setOnAction(event -> {
 *     if (validator.validate()) {
 *         save();
 *     }
 * });
 * }</pre>
 *
 * <p>The {@link #statusProperty() status} describes the inputs as they are
 * now. When one input feeds several checks, or several conditions derived
 * from it, they learn of a change one after another, and a listener of the
 * status can run in between: it may see the group pass while a check or a
 * condition still holds its result for the earlier inputs. A listener that
 * acts on the status, such as one that saves the form whenever it passes,
 * should let the change reach all of them first: call {@link #validate()}
 * from {@code Platform.runLater}, for example, and act on its answer.</p>
 *
 * <p>Passing the group is a separate act: {@link #validate()} answers at
 * once, which is all a form with only synchronous rules needs;
 * {@link #validate(Consumer)} waits for the answers of asynchronous rules
 * that it needs and reports once. Both reveal the messages of every
 * check.</p>
 *
 * <p>An attempt started with {@link #validate(Consumer)} ends at most once.
 * It ends as {@link RXValidationOutcome#SUPERSEDED} when an input of the
 * group changes while it waits, when a newer attempt starts, and on
 * {@link #cancelValidation()}, {@link #reset()} and {@link #dispose()}, so a
 * late answer never lets a form go on with inputs that were not checked.</p>
 *
 * <p>Checks observe their inputs with strong listeners: call
 * {@link #dispose()} when the form goes away, or the group lives as long as
 * the model it checks. A group with only synchronous rules needs no running
 * JavaFX toolkit; use it on the thread that changes its inputs.</p>
 */
public final class RXValidator {

    // ==================== Internal State ====================

    // Checks and included groups, in the order they were added.
    private final List<Object> members = new ArrayList<>();
    private final List<RXValidator> parents = new ArrayList<>();

    private Attempt attempt;
    private boolean summarized;
    // Set when a member of an included group changed and this group has not
    // summarized again yet; reading the status then summarizes at once.
    private boolean stale;
    // Set while the summary is written: a member that changes meanwhile is
    // summarized again by the running loop, not by a nested one.
    private boolean refreshing;
    private boolean changedWhileRefreshing;
    private boolean disposed;

    // ==================== Constructors ====================

    /**
     * Creates an empty group.
     */
    public RXValidator() {
    }

    // ==================== Building ====================

    /**
     * Adds a check of one value. Its rules receive the value.
     *
     * @param value the value; a change of it runs the rules again
     * @param <T>   the value type
     * @return the check, to add rules to
     * @throws NullPointerException if {@code value} is {@code null}
     */
    public <T> RXValueCheck<T> check(ObservableValue<T> value) {
        Objects.requireNonNull(value, "value");
        RXValueCheck<T> check = new RXValueCheck<>(this, value);
        addCheck(check);
        return check;
    }

    /**
     * Adds a check over any number of inputs, whose rules read the inputs
     * themselves.
     *
     * @param dependencies the inputs; a change of any of them runs the rules again
     * @return the check, to add rules to
     * @throws NullPointerException if an input is {@code null}
     */
    public RXCheck check(Observable... dependencies) {
        RXCheck check = new RXCheck(this, dependencies);
        addCheck(check);
        return check;
    }

    /**
     * Makes another group part of this one: its checks count for this group's
     * status and attempts, after the checks added before this call. The other
     * group keeps working on its own. Including a group changes the inputs of
     * this one.
     *
     * @param child the group to include
     * @return this group
     * @throws NullPointerException     if {@code child} is {@code null}
     * @throws IllegalArgumentException if {@code child} is this group, is
     *                                  already included here, or includes this
     *                                  group
     */
    public RXValidator include(RXValidator child) {
        Objects.requireNonNull(child, "child");
        if (child == this || members.contains(child) || child.reaches(this)) {
            throw new IllegalArgumentException("Including the group would count it twice or make a cycle");
        }
        if (disposed || child.disposed) {
            return this;
        }
        members.add(child);
        child.parents.add(this);
        structureChanged();
        return this;
    }

    /**
     * Returns the checks of this group and of the groups it includes, in the
     * order they were added. A group included along two paths counts once.
     *
     * @return a new list
     */
    public List<RXCheck> getChecks() {
        List<RXCheck> checks = new ArrayList<>();
        collectChecks(checks, Collections.newSetFromMap(new IdentityHashMap<>()));
        return checks;
    }

    private void addCheck(RXCheck check) {
        if (disposed) {
            check.dispose();
            return;
        }
        members.add(check);
        // A summary that is kept takes the new check into account at once;
        // otherwise the group does so when it is first read.
        if (inLiveSummary()) {
            memberChanged();
        }
    }

    // Whether this group, or a group that includes it, has worked out its
    // summary: every change of a member must update it from then on.
    private boolean inLiveSummary() {
        if (summarized) {
            return true;
        }
        for (RXValidator parent : parents) {
            if (parent.inLiveSummary()) {
                return true;
            }
        }
        return false;
    }

    private void collectChecks(List<RXCheck> into, Set<RXValidator> visited) {
        if (!visited.add(this)) {
            return;
        }
        for (Object member : members) {
            if (member instanceof RXCheck check) {
                into.add(check);
            } else {
                ((RXValidator) member).collectChecks(into, visited);
            }
        }
    }

    private boolean reaches(RXValidator group) {
        for (Object member : members) {
            if (member == group || member instanceof RXValidator child && child.reaches(group)) {
                return true;
            }
        }
        return false;
    }

    // ==================== status ====================

    private final Summary status = new Summary();

    /**
     * The summary of every check for the current inputs: {@code INVALID} if a
     * rule rejects them, otherwise {@code FAILED} if a rule could not be
     * evaluated, otherwise {@code PENDING} or {@code UNVALIDATED} while an
     * asynchronous rule has no answer, otherwise {@code VALID}.
     *
     * @return the status property
     */
    public ReadOnlyObjectProperty<RXValidationStatus> statusProperty() {
        return status;
    }

    /**
     * Returns the summary of every check for the current inputs.
     *
     * @return the status
     */
    public RXValidationStatus getStatus() {
        return status.get();
    }

    // ==================== validating ====================

    private final ReadOnlyBooleanWrapper validating = new ReadOnlyBooleanWrapper(this, "validating");

    /**
     * Whether an attempt started with {@link #validate(Consumer)} is waiting
     * for an answer.
     *
     * @return the validating property
     */
    public ReadOnlyBooleanProperty validatingProperty() {
        return validating.getReadOnlyProperty();
    }

    /**
     * Returns whether an attempt is waiting for an answer.
     *
     * @return whether an attempt is waiting
     */
    public boolean isValidating() {
        return validating.get();
    }

    // ==================== Attempts ====================

    /**
     * Reveals the messages of every check, brings every check up to date and
     * tells whether the group passes now. A rule that is still waiting for an
     * answer makes this {@code false}; asking again after the answer has come
     * does not ask the rule again. Returns {@code false} once the group is
     * disposed.
     *
     * @return {@code true} if every check that applies accepts the current inputs
     */
    public boolean validate() {
        if (disposed) {
            return false;
        }
        bringUpToDate();
        // From the checks, not the summary: called from a listener of this
        // group's status, this runs while the summary is written, and the
        // checks brought up to date here are summarized only afterwards.
        return summarize().passes();
    }

    /**
     * Starts an attempt to pass the group: reveals the messages of every
     * check, brings every check up to date, and reports the outcome as soon
     * as it is known. A check that rejects the inputs, or could not check
     * them, ends the attempt at once as {@link RXValidationOutcome#REJECTED}
     * or {@link RXValidationOutcome#FAILED}, even while other asynchronous
     * rules still wait; their answers still update their checks. The attempt
     * ends as {@link RXValidationOutcome#PASSED} once every check that applies
     * accepts the current inputs. Without asynchronous rules the outcome is
     * reported before this method returns.
     *
     * <p>A newer attempt, a change of an input while waiting,
     * {@link #cancelValidation()}, {@link #reset()} and {@link #dispose()} end
     * the attempt as {@link RXValidationOutcome#SUPERSEDED}. On a disposed
     * group it ends so at once.</p>
     *
     * <p>To start an attempt whenever an input changes, listen with a
     * {@code ChangeListener}, or add the listener after the checks that read
     * the input, so that the checks learn of the change first.</p>
     *
     * @param onDone receives the outcome
     * @throws NullPointerException if {@code onDone} is {@code null}
     */
    public void validate(Consumer<RXValidationOutcome> onDone) {
        Objects.requireNonNull(onDone, "onDone");
        if (disposed) {
            onDone.accept(RXValidationOutcome.SUPERSEDED);
            return;
        }
        supersedeAttempt();
        bringUpToDate();
        // A listener may have started a newer attempt, or disposed the group.
        if (attempt != null || disposed) {
            onDone.accept(RXValidationOutcome.SUPERSEDED);
            return;
        }
        // From the checks, for the same reason as validate().
        RXValidationOutcome known = outcomeOf(summarize());
        if (known != null) {
            onDone.accept(known);
            return;
        }
        // A listener changed the input of a check that asks its asynchronous
        // rule only when validated, after its request was started: nothing
        // would ever answer for the new input.
        for (RXCheck check : getChecks()) {
            if (check.getStatus() == RXValidationStatus.UNVALIDATED) {
                onDone.accept(RXValidationOutcome.SUPERSEDED);
                return;
            }
        }
        attempt = new Attempt(onDone);
        validating.set(true);
    }

    /**
     * Ends the waiting attempt, if there is one, as
     * {@link RXValidationOutcome#SUPERSEDED}. Requests in flight go on: their
     * answers still describe the current inputs.
     */
    public void cancelValidation() {
        supersedeAttempt();
    }

    /**
     * Ends the waiting attempt and hides the messages of every check again.
     * To clear a form, clear its model first and then call this: an
     * {@link RXValidationFeedback} drops the reveal that a cleared field
     * would make once it stays the same, and the field that holds the focus
     * stays quiet when the focus then moves on to the first field.
     */
    public void reset() {
        if (disposed) {
            return;
        }
        supersedeAttempt();
        for (RXCheck check : getChecks()) {
            check.reset();
        }
    }

    /**
     * Returns the first check, in the order the checks were added, that is
     * {@link RXValidationStatus#INVALID} or {@link RXValidationStatus#FAILED}.
     *
     * @return the check, or {@code null} if there is none
     */
    public RXCheck firstBlockingCheck() {
        for (RXCheck check : getChecks()) {
            RXValidationStatus checkStatus = check.getStatus();
            if (checkStatus == RXValidationStatus.INVALID || checkStatus == RXValidationStatus.FAILED) {
                return check;
            }
        }
        return null;
    }

    private void bringUpToDate() {
        List<RXCheck> checks = getChecks();
        for (RXCheck check : checks) {
            check.setRevealed(true);
        }
        for (RXCheck check : checks) {
            check.validateNow();
        }
    }

    private static RXValidationOutcome outcomeOf(RXValidationStatus summary) {
        return switch (summary) {
            case INVALID -> RXValidationOutcome.REJECTED;
            case FAILED -> RXValidationOutcome.FAILED;
            case PENDING, UNVALIDATED -> null;
            case VALID, NOT_APPLICABLE -> RXValidationOutcome.PASSED;
        };
    }

    private void supersedeAttempt() {
        Attempt waiting = attempt;
        if (waiting == null) {
            return;
        }
        attempt = null;
        validating.set(false);
        waiting.complete(RXValidationOutcome.SUPERSEDED);
    }

    // ==================== Changes of the members ====================

    /**
     * Called by a check when it starts a new version of its inputs, before it
     * publishes it, and by this group when its structure changes. The waiting
     * attempts of this group and of every group that includes it are detached
     * at once, so nothing published for the new inputs can end them; the
     * returned task tells them afterwards.
     */
    Runnable detachAttempts() {
        List<RXValidator> affected = new ArrayList<>(1);
        List<Attempt> superseded = new ArrayList<>(1);
        detachAttemptsInto(affected, superseded);
        if (superseded.isEmpty()) {
            return () -> {
            };
        }
        return () -> {
            for (RXValidator group : affected) {
                if (group.attempt == null) {
                    group.validating.set(false);
                }
            }
            for (Attempt waiting : superseded) {
                waiting.complete(RXValidationOutcome.SUPERSEDED);
            }
        };
    }

    private void detachAttemptsInto(List<RXValidator> affected, List<Attempt> superseded) {
        if (attempt != null) {
            affected.add(this);
            superseded.add(attempt);
            attempt = null;
        }
        for (RXValidator parent : parents) {
            parent.detachAttemptsInto(affected, superseded);
        }
    }

    // A group was included or left: the inputs of this group changed.
    private void structureChanged() {
        Runnable notifySuperseded = detachAttempts();
        memberChanged();
        notifySuperseded.run();
    }

    private void memberChanged() {
        summaryChanged();
        settleAttempts();
    }

    /**
     * Updates the summary of this group and of every group that includes it.
     * A check calls this after it has written a new state, before it notifies
     * its own listeners, so that they read the summaries up to date.
     */
    void summaryChanged() {
        if (disposed) {
            return;
        }
        // A listener of this group may read a group that includes it before
        // that group is told.
        markParentsStale();
        if (!refresh()) {
            return;
        }
        for (RXValidator parent : List.copyOf(parents)) {
            parent.summaryChanged();
        }
    }

    private void markParentsStale() {
        for (RXValidator parent : parents) {
            parent.stale = true;
            parent.markParentsStale();
        }
    }

    /**
     * Ends the waiting attempts of this group and of every group that
     * includes it whose outcome is known. A check calls this after it has
     * notified its own listeners, so that a callback finds the views of the
     * check up to date, also when it opens a dialog and waits.
     */
    void settleAttempts() {
        settleAttempt();
        for (RXValidator parent : List.copyOf(parents)) {
            parent.settleAttempts();
        }
    }

    // Writes the summary until no member changes while it is written. Returns
    // false when a refresh is already running; that one summarizes again.
    private boolean refresh() {
        if (refreshing) {
            changedWhileRefreshing = true;
            return false;
        }
        refreshing = true;
        try {
            do {
                changedWhileRefreshing = false;
                summarized = true;
                stale = false;
                status.put(summarize());
                status.fire();
            } while (changedWhileRefreshing);
        } finally {
            refreshing = false;
        }
        return true;
    }

    private void settleAttempt() {
        Attempt waiting = attempt;
        // A summary that is being written is settled by the one who writes it.
        if (waiting == null || refreshing) {
            return;
        }
        RXValidationOutcome outcome = outcomeOf(getStatus());
        if (outcome != null) {
            attempt = null;
            validating.set(false);
            waiting.complete(outcome);
        }
    }

    private RXValidationStatus summarize() {
        boolean failed = false;
        boolean pending = false;
        boolean unvalidated = false;
        for (RXCheck check : getChecks()) {
            switch (check.getStatus()) {
                case INVALID:
                    return RXValidationStatus.INVALID;
                case FAILED:
                    failed = true;
                    break;
                case PENDING:
                    pending = true;
                    break;
                case UNVALIDATED:
                    unvalidated = true;
                    break;
                default:
                    break;
            }
        }
        if (failed) {
            return RXValidationStatus.FAILED;
        }
        if (pending) {
            return RXValidationStatus.PENDING;
        }
        return unvalidated ? RXValidationStatus.UNVALIDATED : RXValidationStatus.VALID;
    }

    // ==================== Disposal ====================

    /**
     * Ends the waiting attempt, stops observing the inputs of this group's own
     * checks and cancels their asynchronous work, and takes this group out of
     * the groups that include it. Groups it includes go on working. Afterwards
     * {@link #validate()} returns {@code false}, an attempt ends as
     * {@link RXValidationOutcome#SUPERSEDED} at once, and the other methods do
     * nothing.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        Attempt waiting = attempt;
        attempt = null;
        for (Object member : members) {
            if (member instanceof RXCheck check) {
                check.dispose();
            } else {
                ((RXValidator) member).parents.remove(this);
            }
        }
        List<RXValidator> formerParents = List.copyOf(parents);
        parents.clear();
        for (RXValidator parent : formerParents) {
            parent.members.remove(this);
            parent.structureChanged();
        }
        if (waiting != null) {
            validating.set(false);
            waiting.complete(RXValidationOutcome.SUPERSEDED);
        }
    }

    /**
     * The summary of the group. Reading it the first time summarizes the
     * members, and tells the groups that include this one; after that every
     * change of a member updates it.
     */
    private final class Summary extends ReadOnlyObjectPropertyBase<RXValidationStatus> {

        private RXValidationStatus value = RXValidationStatus.VALID;
        private boolean changed;

        @Override
        public RXValidationStatus get() {
            if (!disposed) {
                if (!summarized) {
                    summaryChanged();
                } else if (stale && !refreshing) {
                    // Written now and notified when this group is told.
                    stale = false;
                    put(summarize());
                }
            }
            return value;
        }

        @Override
        public Object getBean() {
            return RXValidator.this;
        }

        @Override
        public String getName() {
            return "status";
        }

        private void put(RXValidationStatus next) {
            if (value != next) {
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

    private static final class Attempt {

        private final Consumer<RXValidationOutcome> onDone;
        private boolean done;

        private Attempt(Consumer<RXValidationOutcome> onDone) {
            this.onDone = onDone;
        }

        // The callback runs inside the notification of a check, like a
        // listener: what it throws goes where a listener's exception goes, and
        // the notification goes on.
        private void complete(RXValidationOutcome outcome) {
            if (!done) {
                done = true;
                try {
                    onDone.accept(outcome);
                } catch (RuntimeException e) {
                    Thread thread = Thread.currentThread();
                    thread.getUncaughtExceptionHandler().uncaughtException(thread, e);
                }
            }
        }
    }
}
