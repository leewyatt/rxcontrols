package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTourEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.TourAccess;
import io.github.leewyatt.rxcontrols.internal.TourLayer;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXTourSkin;
import javafx.beans.DefaultProperty;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.WritableValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.SizeConverter;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A guided tour that walks the user through an application step by step.
 * Each step dims the pane the tour covers, leaves the step's target node
 * uncovered in a rounded cut-out, and shows a card next to it with a title, a
 * description, a dot for each step and Previous / Next buttons. Moving to
 * another step slides the card and the cut-out to the next target together.
 *
 * <pre>{@code
 * RXTour tour = new RXTour(
 *         new RXTourStep(null, "Welcome", "A short tour of the editor."),
 *         new RXTourStep(saveButton, "Save", "Saves the document."),
 *         new RXTourStep(searchField, "Search", "Finds text in the document."));
 * tour.start(saveButton);
 * }</pre>
 *
 * <h2>Where the tour shows</h2>
 * The tour shows in the nearest {@link RXOverlayPane} above the node passed to
 * {@link #start(Node)} and covers only that pane; to cover the whole window
 * from inside a nested pane, pass the pane that
 * {@link RXOverlayPane#findOutermost(Node)} finds. Without a pane,
 * {@code start} throws an {@code IllegalStateException}. {@code start} puts the
 * tour into the pane, so do not add the tour to a scene graph yourself. A pane
 * runs one tour at a time: starting another one there ends the running one at
 * once, with {@link EndReason#PROGRAMMATIC}.
 *
 * <ul>
 *   <li>The tour is above dialogs. A dialog shown while the tour runs is below
 *       the backdrop, and the user has to end the tour before using it. To show
 *       a dialog during a tour, call {@link #end()} first, or let an
 *       interactive step open it and point a later step at it. A modal dialog
 *       opened that way adds its own backdrop to the tour's, which makes the page
 *       behind it darker.</li>
 *   <li>A target in a popup window (a popover, a context menu, the list of a
 *       combo box) or in another window counts as no target: the step shows
 *       in the middle of the pane. A target in the panel of an
 *       {@link RXNavigationMenu} does not work, as the panel closes when the
 *       tour takes the focus; an item of the menu bar does. In a
 *       {@code SubScene}, the position is not guaranteed. A disabled target
 *       receives no clicks, so a step that waits for one
 *       ({@link RXTourStep#advanceOnProperty() advanceOn}) can then only go
 *       back or end.</li>
 *   <li>A target that is not there or cannot be seen (hidden, or scrolled or
 *       clipped out of sight) shows its step in the middle of the pane, and
 *       the card moves back once the target can be seen again. An application
 *       that prepares a target later sets the step's target once it is
 *       ready.</li>
 *   <li>The tour scrolls each {@code ScrollPane} around a target to bring it
 *       into view ({@link #scrollIntoViewProperty() scrollIntoView}), but does
 *       not scroll a {@code ListView} or {@code TableView} to a row: call their
 *       {@code scrollTo} in a {@link RXTourEvent#STEP_CHANGE_REQUEST} handler
 *       before setting the step's target to the row.</li>
 *   <li>In a pane too small for the card, the title and the buttons keep
 *       their size: the description gets less room and scrolls, and what
 *       reaches past the edges of the pane is cut off.</li>
 * </ul>
 *
 * <h2>Requests and the tour's own methods</h2>
 * What the user does (the buttons, the arrow keys, the close button, Escape, a
 * click on the backdrop, the {@link RXTourStep#advanceOnProperty() advanceOn}
 * event of a step) first fires {@link RXTourEvent#STEP_CHANGE_REQUEST} or
 * {@link RXTourEvent#END_REQUEST}; consuming the request keeps the tour where
 * it is, also from a handler on a parent of the tour. {@link #next()},
 * {@link #previous()}, {@link #goTo(int)} and {@link #end()} fire no request
 * and take effect at once. To wait before a step, consume its request, do the
 * work, and call {@code next()} when it is done. Unlike
 * {@link RXDialog#close()}, which fires the dialog's close request,
 * {@code end()} cannot be vetoed.
 *
 * <h2>Keyboard</h2>
 * While the tour runs, Tab and Shift+Tab cycle through the card, and through
 * the target of an interactive step after it. Left and Right go to the
 * previous and the next step (swapped right-to-left), Escape ends the tour
 * ({@link #closeOnEscapeProperty() closeOnEscape}) once the focused node has no
 * use for it, and other shortcuts work as usual. While the focus is in the
 * target, the arrow keys are the target's. Each step puts the focus on its
 * Next or Finish button, or on the card itself on a step that waits for its
 * target. When the focus moves to a node below the backdrop, such as the button
 * that opened a dialog of an interactive step, which the dialog gives the
 * focus back to as it closes, the tour brings it back to the card. All of
 * this holds in the pane the tour covers: in the rest of the window, also in
 * another pane with a tour of its own, the focus and the keys work as
 * usual. In its pane, the tour comes before the nodes around the pane:
 * Escape in a pane inside a dialog ends the tour, and the dialog stays open.
 *
 * <p>The tour uses up every Enter that the focused node in its pane leaves
 * unused, so that an Enter from the pane never fires a default button below
 * the backdrop. An Enter from the rest of the window works as usual, also for a
 * default button below the backdrop. A default button in an interactive target
 * does not fire on Enter either: Enter in a field of a dialog that an
 * interactive step has opened does not press the dialog's OK button. The
 * user clicks it, or moves the focus to it and presses Space (on Windows and
 * Linux, Enter on a focused button works too).</p>
 *
 * <h2>Showing a tour once</h2>
 * The tour does not remember that it has been shown. Record that in an
 * {@link RXTourEvent#ENDED} handler, for example only when its
 * {@link RXTourEvent#getReason() reason} is {@link EndReason#FINISHED}, with
 * {@code java.util.prefs.Preferences} or the application's own storage.
 *
 * <p>The tour keeps its steps, and the steps keep their target and content
 * nodes: these are not garbage collected while the application keeps the
 * tour. A content node can be in one place only.</p>
 *
 * <h2>Styling</h2>
 * {@code .rx-tour > .backdrop} is the dimmed area and {@code .rx-tour > .morph-card}
 * the card. What a step shows in the card is
 * {@code .rx-tour .step}: {@code .header} with {@code .title} and
 * {@code .close-button}, {@code .body}, and {@code .footer} with
 * {@code .indicators > .indicator} ({@code :selected} on the current step's
 * dot), {@code .previous-button} and {@code .next-button}.
 *
 * <p>While the tour runs, the target of the current step has the
 * {@code :tour-target} pseudo-class, so the application's stylesheet can mark
 * it, for example {@code .text-field:tour-target { -fx-border-color: ...; }}.
 * It moves to the new target when the step changes or the step's target is
 * set, also holds while the target cannot be seen, and is gone as soon as the
 * tour ends, before it fades out. The tour gives it no look of its own: the
 * target belongs to the application, outside the tour's stylesheet.</p>
 */
@DefaultProperty("steps")
public class RXTour extends Control {

    /**
     * Why a tour ended.
     */
    public enum EndReason {
        /**
         * The user finished the last step (the Finish button, the right arrow
         * key or the step's advanceOn event), or the application called
         * {@link #next()} on it.
         */
        FINISHED,
        /**
         * The user clicked the card's close button.
         */
        CLOSE_BUTTON,
        /**
         * The user pressed Escape.
         */
        ESCAPE,
        /**
         * The user clicked the backdrop, with {@link #closeOnBackdropClickProperty()
         * closeOnBackdropClick} on.
         */
        BACKDROP,
        /**
         * The application called {@link #end()}, removed every step, or started
         * another tour in the same pane.
         */
        PROGRAMMATIC,
        /**
         * The pane of the tour stopped showing: it left its scene, it or a parent
         * was hidden, or its window was hidden.
         */
        OWNER_DETACHED
    }

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-tour";

    /**
     * Default placement of the card, also the {@code null} fallback.
     */
    public static final RXPlacement DEFAULT_PLACEMENT = RXPlacement.BOTTOM;

    private static final boolean DEFAULT_TARGET_INTERACTIVE = true;
    private static final boolean DEFAULT_CLOSE_ON_ESCAPE = true;
    private static final boolean DEFAULT_CLOSE_ON_BACKDROP_CLICK = false;
    private static final boolean DEFAULT_KEYBOARD_NAVIGATION = true;
    private static final boolean DEFAULT_SCROLL_INTO_VIEW = true;
    private static final boolean DEFAULT_CLOSE_BUTTON_VISIBLE = true;
    private static final boolean DEFAULT_INDICATORS_VISIBLE = true;
    private static final boolean DEFAULT_BACKDROP_VISIBLE = true;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final boolean DEFAULT_ARROW_VISIBLE = true;
    private static final double DEFAULT_SPOTLIGHT_PADDING = 6.0;
    private static final double DEFAULT_SPOTLIGHT_RADIUS = 2.0;

    static {
        TourAccess.install(new TourAccess.Bridge() {
            @Override
            public void requestStep(RXTour tour, int index) {
                tour.requestStep(index);
            }

            @Override
            public void requestEnd(RXTour tour, EndReason reason) {
                tour.requestEnd(reason);
            }

            @Override
            public void endDetached(RXTour tour) {
                tour.endNow(EndReason.OWNER_DETACHED);
            }

            @Override
            public void setExitAnimator(RXTour tour, TourAccess.ExitAnimator animator) {
                tour.setExitAnimator(animator);
            }
        });
    }

    // ==================== Internal State ====================

    // Grow with every change of the run (start, a step change, the end) and of
    // the step list: a flow that has run application code compares them to
    // tell whether it still applies.
    private long revision;
    private long stepsRevision;

    // Between the end of the run and the end of the exit animation: the tour
    // is still in its pane, and exitDone is what the animation reports to.
    private ExitCompletion exitDone;
    private EndReason exitReason;
    private int exitIndex = -1;
    private TourAccess.ExitAnimator exitAnimator;

    // ==================== Constructors ====================

    /**
     * Creates a tour without steps.
     */
    public RXTour() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // The card takes the focus, not the tour.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        // Region turns pickOnBounds on: the tour fills the pane, and the target
        // below the cut-out must still get the mouse.
        setPickOnBounds(false);
        steps.addListener(this::onStepsChanged);
        // Added first, so the target is marked before any listener of the
        // application hears of the new step.
        currentStep.addListener(observable -> markTarget());
    }

    /**
     * Creates a tour with the given steps.
     *
     * @param steps the steps, in order
     */
    public RXTour(RXTourStep... steps) {
        this();
        this.steps.setAll(steps);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTourSkin(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The card takes the focus, not the tour, so the tour is not focus
     * traversable.</p>
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Steps ====================

    private final ObservableList<RXTourStep> steps = FXCollections.observableArrayList();

    /**
     * Returns the steps, in order. A {@code null} element is an empty step in
     * the middle of the pane. A step should be in the list once. While the
     * tour runs, a change that keeps the current step keeps showing it; one
     * that removes it shows the step now at its index, or the last step, and
     * removing every step ends the tour with {@link EndReason#PROGRAMMATIC}.
     *
     * @return the modifiable step list
     */
    public final ObservableList<RXTourStep> getSteps() {
        return steps;
    }

    private void onStepsChanged(ListChangeListener.Change<? extends RXTourStep> change) {
        stepsRevision++;
        if (!isShowing()) {
            return;
        }
        RXTourStep current = getCurrentStep();
        int from = getCurrentIndex();
        int index = from < steps.size() && steps.get(from) == current ? from : steps.indexOf(current);
        if (index >= 0) {
            if (index != from) {
                revision++;
                currentIndex.set(index);
            }
            return;
        }
        if (steps.isEmpty()) {
            endRun(EndReason.PROGRAMMATIC, false);
            return;
        }
        showStep(from, Math.min(from, steps.size() - 1));
    }

    // ==================== Showing (read-only) ====================

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing");

    /**
     * Whether the tour runs: {@code true} from {@link #start(Node)} until the
     * tour ends. It is {@code false} already while the tour fades out at the
     * end.
     *
     * @return the read-only showing property
     */
    public final ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the tour runs.
     *
     * @return {@code true} while the tour runs
     */
    public final boolean isShowing() {
        return showing.get();
    }

    // ==================== Current Index (read-only) ====================

    private final ReadOnlyIntegerWrapper currentIndex = new ReadOnlyIntegerWrapper(this, "currentIndex", -1);

    /**
     * The index of the current step while the tour runs, otherwise -1. Use
     * {@link #goTo(int)} to change it. It changes before
     * {@link #currentStepProperty() currentStep} and, at the start and the end,
     * before {@link #showingProperty() showing}: to read the new step, listen to
     * {@code currentStep} or handle {@link RXTourEvent#STEP_SHOWN}.
     *
     * @return the read-only current index property
     */
    public final ReadOnlyIntegerProperty currentIndexProperty() {
        return currentIndex.getReadOnlyProperty();
    }

    /**
     * Returns the index of the current step.
     *
     * @return the current index, or -1 while the tour does not run
     */
    public final int getCurrentIndex() {
        return currentIndex.get();
    }

    // ==================== Current Step (read-only) ====================

    private final ReadOnlyObjectWrapper<RXTourStep> currentStep = new ReadOnlyObjectWrapper<>(this, "currentStep");

    /**
     * The current step while the tour runs, the element of
     * {@link #getSteps()} at {@link #currentIndexProperty() currentIndex};
     * otherwise {@code null}.
     *
     * @return the read-only current step property
     */
    public final ReadOnlyObjectProperty<RXTourStep> currentStepProperty() {
        return currentStep.getReadOnlyProperty();
    }

    /**
     * Returns the current step.
     *
     * @return the current step, or {@code null}
     */
    public final RXTourStep getCurrentStep() {
        return currentStep.get();
    }

    // ==================== Target Pseudo-Class ====================

    private static final PseudoClass TOUR_TARGET_PSEUDO_CLASS = PseudoClass.getPseudoClass("tour-target");

    // The node that has :tour-target, and the step whose target it follows.
    private Node markedTarget;
    private RXTourStep markedStep;
    private final InvalidationListener markedTargetListener = observable -> markTarget();

    // Moves :tour-target to the target of the current step: the run sets the
    // current step, and the step's target may change while it is current.
    private void markTarget() {
        RXTourStep step = getCurrentStep();
        if (step != markedStep) {
            if (markedStep != null) {
                markedStep.targetProperty().removeListener(markedTargetListener);
            }
            markedStep = step;
            if (step != null) {
                step.targetProperty().addListener(markedTargetListener);
            }
        }
        Node target = step == null ? null : step.getTarget();
        if (target != markedTarget) {
            if (markedTarget != null) {
                markedTarget.pseudoClassStateChanged(TOUR_TARGET_PSEUDO_CLASS, false);
            }
            markedTarget = target;
            if (target != null) {
                target.pseudoClassStateChanged(TOUR_TARGET_PSEUDO_CLASS, true);
            }
        }
    }

    // ==================== Lifecycle ====================

    /**
     * Starts the tour at its first step. Same as {@code start(owner, 0)}.
     *
     * @param owner a node in the overlay pane the tour covers, or the pane
     * @throws NullPointerException  if {@code owner} is {@code null}
     * @throws IllegalStateException if the tour has no steps, or there is no
     *                               {@link RXOverlayPane} in a scene above
     *                               {@code owner}
     */
    public final void start(Node owner) {
        start(owner, 0);
    }

    /**
     * Starts the tour at the given step, in the nearest {@link RXOverlayPane}
     * above {@code owner}. Does nothing while the tour runs; use
     * {@link #goTo(int)} to move it. A tour of the same pane, running or
     * fading out, ends at once first, as does this tour's own fade-out.
     * Fires {@link RXTourEvent#STARTED} and then {@link RXTourEvent#STEP_SHOWN}.
     * A window that is not showing yet gets the tour once it shows.
     *
     * @param owner a node in the overlay pane the tour covers, or the pane
     * @param index the index of the first step
     * @throws NullPointerException      if {@code owner} is {@code null}
     * @throws IllegalStateException     if the tour has no steps, or there is
     *                                   no {@link RXOverlayPane} in a scene
     *                                   above {@code owner}
     * @throws IndexOutOfBoundsException if {@code index} is not the index of a
     *                                   step
     */
    public final void start(Node owner, int index) {
        Objects.requireNonNull(owner, "owner");
        if (isShowing()) {
            return;
        }
        if (steps.isEmpty()) {
            throw new IllegalStateException("RXTour.start: the tour has no steps");
        }
        Objects.checkIndex(index, steps.size());
        TourLayer layer = resolvePane(owner).ensureTourLayer();
        // Ending a tour runs the application's ENDED handlers, which may have
        // changed anything: start over from the checks.
        if (exitDone != null) {
            finishExitNow();
            start(owner, index);
            return;
        }
        RXTour other = layer.otherTour(this);
        if (other != null) {
            other.endNow(EndReason.PROGRAMMATIC);
            start(owner, index);
            return;
        }
        layer.attach(this);
        // The skin exists before the tour shows, and its first measure is not
        // inside this CSS pass.
        applyCss();
        long mark = ++revision;
        writeCurrent(index);
        showing.set(true);
        if (revision != mark) {
            return;
        }
        fireEvent(new RXTourEvent(RXTourEvent.STARTED, this, -1, index, null));
        if (revision != mark) {
            return;
        }
        fireEvent(new RXTourEvent(RXTourEvent.STEP_SHOWN, this, -1, index, null));
    }

    /**
     * Goes to the next step, or ends the tour with {@link EndReason#FINISHED}
     * on the last step. Fires no request. Does nothing while the tour does not
     * run.
     */
    public final void next() {
        if (!isShowing()) {
            return;
        }
        int index = getCurrentIndex();
        if (index < steps.size() - 1) {
            goTo(index + 1);
        } else {
            endRun(EndReason.FINISHED, isAnimated());
        }
    }

    /**
     * Goes to the previous step. Fires no request. Does nothing on the first
     * step and while the tour does not run.
     */
    public final void previous() {
        if (isShowing() && getCurrentIndex() > 0) {
            goTo(getCurrentIndex() - 1);
        }
    }

    /**
     * Goes to the given step and fires {@link RXTourEvent#STEP_SHOWN}. Fires
     * no request. Does nothing while the tour does not run, and for the
     * current step.
     *
     * @param index the index of the step
     * @throws IndexOutOfBoundsException if the tour runs and {@code index} is
     *                                   not the index of a step
     */
    public final void goTo(int index) {
        if (!isShowing()) {
            return;
        }
        Objects.checkIndex(index, steps.size());
        int from = getCurrentIndex();
        if (index != from) {
            showStep(from, index);
        }
    }

    /**
     * Ends the tour with {@link EndReason#PROGRAMMATIC}: it fades out when
     * {@link #animatedProperty() animated}, and then fires
     * {@link RXTourEvent#ENDED}. Fires no {@link RXTourEvent#END_REQUEST}, so
     * it cannot be vetoed, unlike {@link RXDialog#close()}. Does nothing while
     * the tour does not run, also while it fades out.
     */
    public final void end() {
        if (isShowing()) {
            endRun(EndReason.PROGRAMMATIC, isAnimated());
        }
    }

    // A user's request: it is void once its handlers have changed the run or
    // the steps.
    private void requestStep(int index) {
        if (!isShowing() || index < 0 || index >= steps.size() || index == getCurrentIndex()) {
            return;
        }
        long mark = revision;
        long stepsMark = stepsRevision;
        RXTourEvent request = new RXTourEvent(RXTourEvent.STEP_CHANGE_REQUEST, this, getCurrentIndex(), index,
                null);
        fireEvent(request);
        if (request.isConsumed() || revision != mark || stepsRevision != stepsMark || !isShowing()) {
            return;
        }
        showStep(getCurrentIndex(), index);
    }

    private void requestEnd(EndReason reason) {
        if (!isShowing()) {
            return;
        }
        long mark = revision;
        long stepsMark = stepsRevision;
        RXTourEvent request = new RXTourEvent(RXTourEvent.END_REQUEST, this, getCurrentIndex(), -1, reason);
        fireEvent(request);
        if (request.isConsumed() || revision != mark || stepsRevision != stepsMark || !isShowing()) {
            return;
        }
        endRun(reason, isAnimated());
    }

    private void showStep(int from, int to) {
        long mark = ++revision;
        writeCurrent(to);
        if (revision == mark && isShowing()) {
            fireEvent(new RXTourEvent(RXTourEvent.STEP_SHOWN, this, from, to, null));
        }
    }

    // Ends the run at once (another tour takes the pane, the pane leaves its
    // window), or finishes a fade-out that is still playing.
    void endNow(EndReason reason) {
        if (isShowing()) {
            endRun(reason, false);
        } else {
            finishExitNow();
        }
    }

    private void endRun(EndReason reason, boolean animated) {
        int last = getCurrentIndex();
        revision++;
        ExitCompletion done = new ExitCompletion();
        exitDone = done;
        exitReason = reason;
        exitIndex = last;
        writeCurrent(-1);
        showing.set(false);
        // A listener may have finished this exit already, or started again.
        if (exitDone != done) {
            return;
        }
        if (animated && exitAnimator != null) {
            exitAnimator.exit(true, done);
        } else {
            finishExitNow();
        }
    }

    private void finishExitNow() {
        ExitCompletion done = exitDone;
        if (done == null) {
            return;
        }
        if (exitAnimator != null) {
            exitAnimator.exit(false, done);
        }
        if (exitDone == done) {
            finishExit();
        }
    }

    private void finishExit() {
        EndReason reason = exitReason;
        int last = exitIndex;
        exitDone = null;
        exitReason = null;
        exitIndex = -1;
        TourLayer.detach(this);
        fireEvent(new RXTourEvent(RXTourEvent.ENDED, this, last, -1, reason));
    }

    private void setExitAnimator(TourAccess.ExitAnimator animator) {
        exitAnimator = animator;
        if (animator == null) {
            finishExitNow();
        }
    }

    // What an exit animation reports to; one that has been replaced or
    // finished already does nothing.
    private final class ExitCompletion implements Runnable {
        @Override
        public void run() {
            if (exitDone == this) {
                finishExit();
            }
        }
    }

    private void writeCurrent(int index) {
        currentIndex.set(index);
        currentStep.set(index < 0 ? null : steps.get(index));
    }

    private static RXOverlayPane resolvePane(Node owner) {
        if (owner.getScene() == null) {
            throw new IllegalStateException("RXTour.start requires an owner already attached to a Scene");
        }
        RXOverlayPane pane = RXOverlayPane.nearest(owner, true);
        if (pane == null) {
            throw new IllegalStateException(RXOverlayPane.missingPaneMessage("RXTour.start", "owner"));
        }
        if (pane.getScene() == null) {
            throw new IllegalStateException("RXTour.start: the RXOverlayPane above the owner node is not in a Scene");
        }
        return pane;
    }

    // ==================== Target Interactive ====================

    private final BooleanProperty targetInteractive =
            new SimpleBooleanProperty(this, "targetInteractive", DEFAULT_TARGET_INTERACTIVE);

    /**
     * Whether the user can use the target through the cut-out. Initial value is
     * {@code true}. When {@code false}, a transparent shield over the cut-out
     * takes the mouse. A step with an {@link RXTourStep#advanceOnProperty()
     * advanceOn} event can always be used.
     *
     * @return the target interactive property
     */
    public final BooleanProperty targetInteractiveProperty() {
        return targetInteractive;
    }

    /**
     * Returns whether the user can use the target.
     *
     * @return {@code true} if the target can be used
     */
    public final boolean isTargetInteractive() {
        return targetInteractive.get();
    }

    /**
     * Sets whether the user can use the target.
     *
     * @param value {@code true} to let the user use the target
     */
    public final void setTargetInteractive(boolean value) {
        targetInteractive.set(value);
    }

    // ==================== Close On Escape ====================

    private final BooleanProperty closeOnEscape = new SimpleBooleanProperty(this, "closeOnEscape", DEFAULT_CLOSE_ON_ESCAPE);

    /**
     * Whether Escape asks to end the tour ({@link EndReason#ESCAPE}) while the
     * focus is in the pane the tour covers. The focused node comes first: an
     * Escape it uses, for example to close a drop-down open in the target,
     * does not end the tour. In a text field with a {@code TextFormatter},
     * Escape first closes the field's own drop-down, such as autocomplete
     * suggestions, then restores the committed text; when there is neither, it
     * asks to end the tour, before the field's own event filters see it. A list
     * or tree, an editable table, and a menu button whose menu is closed are
     * treated the same way. While a cell is edited, Escape first cancels the
     * edit, also from a formatted text field in the cell. Initial value is
     * {@code true}. When {@code false}, the tour leaves Escape alone.
     *
     * <p>In a number field of this library, such as {@link RXDecimalField} or
     * {@link RXNumberSpinner}, the filters and handlers of the field come before
     * the end of the tour, unless the field is in a JavaFX list, tree or editable
     * table.</p>
     *
     * @return the close-on-Escape property
     */
    public final BooleanProperty closeOnEscapeProperty() {
        return closeOnEscape;
    }

    /**
     * Returns whether Escape asks to end the tour.
     *
     * @return {@code true} if Escape ends the tour
     */
    public final boolean isCloseOnEscape() {
        return closeOnEscape.get();
    }

    /**
     * Sets whether Escape asks to end the tour.
     *
     * @param value {@code true} to end the tour on Escape
     */
    public final void setCloseOnEscape(boolean value) {
        closeOnEscape.set(value);
    }

    // ==================== Close On Backdrop Click ====================

    private final BooleanProperty closeOnBackdropClick =
            new SimpleBooleanProperty(this, "closeOnBackdropClick", DEFAULT_CLOSE_ON_BACKDROP_CLICK);

    /**
     * Whether a click on the backdrop asks to end the tour
     * ({@link EndReason#BACKDROP}). Initial value is {@code false}. A click on the
     * shield over a target that cannot be used does not count.
     *
     * @return the close-on-backdrop-click property
     */
    public final BooleanProperty closeOnBackdropClickProperty() {
        return closeOnBackdropClick;
    }

    /**
     * Returns whether a click on the backdrop asks to end the tour.
     *
     * @return {@code true} if a click on the backdrop ends the tour
     */
    public final boolean isCloseOnBackdropClick() {
        return closeOnBackdropClick.get();
    }

    /**
     * Sets whether a click on the backdrop asks to end the tour.
     *
     * @param value {@code true} to end the tour on a click on the backdrop
     */
    public final void setCloseOnBackdropClick(boolean value) {
        closeOnBackdropClick.set(value);
    }

    // ==================== Keyboard Navigation ====================

    private final BooleanProperty keyboardNavigation =
            new SimpleBooleanProperty(this, "keyboardNavigation", DEFAULT_KEYBOARD_NAVIGATION);

    /**
     * Whether Left and Right ask for the previous and the next step, swapped
     * right-to-left. They do while the focus is in the card and not on a
     * control that uses the arrow keys itself, such as a text field or a
     * list. Initial value is {@code true}. When {@code false}, the arrow keys
     * still do not move the focus out of the card.
     *
     * @return the keyboard navigation property
     */
    public final BooleanProperty keyboardNavigationProperty() {
        return keyboardNavigation;
    }

    /**
     * Returns whether the arrow keys move between the steps.
     *
     * @return {@code true} if the arrow keys move between the steps
     */
    public final boolean isKeyboardNavigation() {
        return keyboardNavigation.get();
    }

    /**
     * Sets whether the arrow keys move between the steps.
     *
     * @param value {@code true} to move between the steps with the arrow keys
     */
    public final void setKeyboardNavigation(boolean value) {
        keyboardNavigation.set(value);
    }

    // ==================== Scroll Into View ====================

    private final BooleanProperty scrollIntoView =
            new SimpleBooleanProperty(this, "scrollIntoView", DEFAULT_SCROLL_INTO_VIEW);

    /**
     * Whether entering a step scrolls each {@code ScrollPane} around its target
     * so that the target is in the middle of it. Initial value is
     * {@code true}.
     *
     * @return the scroll-into-view property
     */
    public final BooleanProperty scrollIntoViewProperty() {
        return scrollIntoView;
    }

    /**
     * Returns whether entering a step scrolls its target into view.
     *
     * @return {@code true} if targets are scrolled into view
     */
    public final boolean isScrollIntoView() {
        return scrollIntoView.get();
    }

    /**
     * Sets whether entering a step scrolls its target into view.
     *
     * @param value {@code true} to scroll targets into view
     */
    public final void setScrollIntoView(boolean value) {
        scrollIntoView.set(value);
    }

    // ==================== Placement ====================

    private final ObjectProperty<RXPlacement> placement =
            new SimpleObjectProperty<>(this, "placement", DEFAULT_PLACEMENT);

    /**
     * Where the card goes next to the target; a step's own
     * {@link RXTourStep#placementProperty() placement} comes first. Initial
     * value is {@link RXPlacement#BOTTOM}; {@code null} means
     * {@code BOTTOM}. Where the card does not fit, it goes to the other side;
     * where neither side has room, as above and below a tall target, it goes
     * beside the target instead, or below a wide one; and it is kept within
     * the pane. For {@code TOP_*} and {@code BOTTOM_*}, {@code START} and
     * {@code END} follow the target's orientation; {@code LEFT_*} and
     * {@code RIGHT_*} are physical sides, aligned top to bottom.
     *
     * @return the placement property
     */
    public final ObjectProperty<RXPlacement> placementProperty() {
        return placement;
    }

    /**
     * Returns the placement.
     *
     * @return the placement, or {@code null}
     */
    public final RXPlacement getPlacement() {
        return placement.get();
    }

    /**
     * Sets the placement.
     *
     * @param value the placement; {@code null} means {@code BOTTOM}
     */
    public final void setPlacement(RXPlacement value) {
        placement.set(value);
    }

    // ==================== Close Button Visible ====================

    private final BooleanProperty closeButtonVisible =
            new SimpleBooleanProperty(this, "closeButtonVisible", DEFAULT_CLOSE_BUTTON_VISIBLE);

    /**
     * Whether the card shows a close button in its top corner, which asks to
     * end the tour ({@link EndReason#CLOSE_BUTTON}). Initial value is
     * {@code true}. Without it, the user ends the tour with Escape or by
     * finishing it.
     *
     * @return the close button visible property
     */
    public final BooleanProperty closeButtonVisibleProperty() {
        return closeButtonVisible;
    }

    /**
     * Returns whether the card shows a close button.
     *
     * @return {@code true} if the close button shows
     */
    public final boolean isCloseButtonVisible() {
        return closeButtonVisible.get();
    }

    /**
     * Sets whether the card shows a close button.
     *
     * @param value {@code true} to show the close button
     */
    public final void setCloseButtonVisible(boolean value) {
        closeButtonVisible.set(value);
    }

    // ==================== Indicators Visible ====================

    private final BooleanProperty indicatorsVisible =
            new SimpleBooleanProperty(this, "indicatorsVisible", DEFAULT_INDICATORS_VISIBLE);

    /**
     * Whether the card shows a dot for each step, the current one marked.
     * Initial value is {@code true}. The dots only show the progress; they
     * cannot be clicked.
     *
     * @return the indicators visible property
     */
    public final BooleanProperty indicatorsVisibleProperty() {
        return indicatorsVisible;
    }

    /**
     * Returns whether the card shows the step dots.
     *
     * @return {@code true} if the dots show
     */
    public final boolean isIndicatorsVisible() {
        return indicatorsVisible.get();
    }

    /**
     * Sets whether the card shows the step dots.
     *
     * @param value {@code true} to show the dots
     */
    public final void setIndicatorsVisible(boolean value) {
        indicatorsVisible.set(value);
    }

    // ==================== Backdrop Visible ====================

    private final BooleanProperty backdropVisible = new StyleableBooleanProperty(DEFAULT_BACKDROP_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.BACKDROP_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXTour.this;
        }

        @Override
        public String getName() {
            return "backdropVisible";
        }
    };

    /**
     * Whether the backdrop is drawn. Initial value is {@code true}; CSS:
     * {@code -rx-backdrop-visible}. When {@code false}, the backdrop is only
     * invisible: it still keeps the mouse from the page around the target.
     *
     * @return the backdrop visible property
     */
    public final BooleanProperty backdropVisibleProperty() {
        return backdropVisible;
    }

    /**
     * Returns whether the backdrop is drawn.
     *
     * @return {@code true} if the backdrop is drawn
     */
    public final boolean isBackdropVisible() {
        return backdropVisible.get();
    }

    /**
     * Sets whether the backdrop is drawn.
     *
     * @param value {@code true} to draw the backdrop
     */
    public final void setBackdropVisible(boolean value) {
        backdropVisible.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXTour.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether the tour animates when it starts, moves to another step,
     * follows a moving target and ends; otherwise every change is immediate.
     * Initial value is {@code true}; CSS: {@code -fx-animated}. A change
     * applies from the next change of the tour; one already playing goes on.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the tour animates.
     *
     * @return {@code true} if the tour animates
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the tour animates.
     *
     * @param value {@code true} to animate
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Arrow Visible ====================

    private final BooleanProperty arrowVisible = new StyleableBooleanProperty(DEFAULT_ARROW_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ARROW_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXTour.this;
        }

        @Override
        public String getName() {
            return "arrowVisible";
        }
    };

    /**
     * Whether the card shows an arrow on the edge facing the target. Initial
     * value is {@code true}; CSS: {@code -rx-arrow-visible}. A step without a
     * target has no arrow.
     *
     * @return the arrow visible property
     */
    public final BooleanProperty arrowVisibleProperty() {
        return arrowVisible;
    }

    /**
     * Returns whether the card shows an arrow.
     *
     * @return {@code true} if the arrow shows
     */
    public final boolean isArrowVisible() {
        return arrowVisible.get();
    }

    /**
     * Sets whether the card shows an arrow.
     *
     * @param value {@code true} to show the arrow
     */
    public final void setArrowVisible(boolean value) {
        arrowVisible.set(value);
    }

    // ==================== Spotlight Padding ====================

    private final DoubleProperty spotlightPadding = new StyleableDoubleProperty(DEFAULT_SPOTLIGHT_PADDING) {
        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.SPOTLIGHT_PADDING;
        }

        @Override
        public Object getBean() {
            return RXTour.this;
        }

        @Override
        public String getName() {
            return "spotlightPadding";
        }
    };

    /**
     * How far the cut-out reaches beyond the visible part of the target, in
     * pixels. Initial value is 6; CSS: {@code -rx-spotlight-padding}. A
     * negative value counts as 0.
     *
     * @return the spotlight padding property
     */
    public final DoubleProperty spotlightPaddingProperty() {
        return spotlightPadding;
    }

    /**
     * Returns the spotlight padding.
     *
     * @return the padding in pixels
     */
    public final double getSpotlightPadding() {
        return spotlightPadding.get();
    }

    /**
     * Sets the spotlight padding.
     *
     * @param value the padding in pixels
     */
    public final void setSpotlightPadding(double value) {
        spotlightPadding.set(value);
    }

    // ==================== Spotlight Radius ====================

    private final DoubleProperty spotlightRadius = new StyleableDoubleProperty(DEFAULT_SPOTLIGHT_RADIUS) {
        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.SPOTLIGHT_RADIUS;
        }

        @Override
        public Object getBean() {
            return RXTour.this;
        }

        @Override
        public String getName() {
            return "spotlightRadius";
        }
    };

    /**
     * The corner radius of the cut-out, in pixels. Initial value is 2; CSS:
     * {@code -rx-spotlight-radius}. It is kept between 0 and half the shorter
     * side of the cut-out.
     *
     * @return the spotlight radius property
     */
    public final DoubleProperty spotlightRadiusProperty() {
        return spotlightRadius;
    }

    /**
     * Returns the spotlight radius.
     *
     * @return the radius in pixels
     */
    public final double getSpotlightRadius() {
        return spotlightRadius.get();
    }

    /**
     * Sets the spotlight radius.
     *
     * @param value the radius in pixels
     */
    public final void setSpotlightRadius(double value) {
        spotlightRadius.set(value);
    }

    // ==================== Button Texts ====================

    private final StringProperty previousButtonText =
            new SimpleStringProperty(this, "previousButtonText", Translations.text("RXTour.previousButton"));

    /**
     * The text of the button that goes to the previous step. Initial value is
     * {@code "Previous"}, translated for the default locale when the tour is
     * created; {@code null} shows no text.
     *
     * @return the previous button text property
     */
    public final StringProperty previousButtonTextProperty() {
        return previousButtonText;
    }

    /**
     * Returns the text of the previous button.
     *
     * @return the text, or {@code null}
     */
    public final String getPreviousButtonText() {
        return previousButtonText.get();
    }

    /**
     * Sets the text of the previous button.
     *
     * @param value the text, or {@code null}
     */
    public final void setPreviousButtonText(String value) {
        previousButtonText.set(value);
    }

    private final StringProperty nextButtonText =
            new SimpleStringProperty(this, "nextButtonText", Translations.text("RXTour.nextButton"));

    /**
     * The text of the button that goes to the next step. Initial value is
     * {@code "Next"}, translated for the default locale when the tour is created;
     * {@code null} shows no text. The last step shows
     * {@link #finishButtonTextProperty() finishButtonText} instead.
     *
     * @return the next button text property
     */
    public final StringProperty nextButtonTextProperty() {
        return nextButtonText;
    }

    /**
     * Returns the text of the next button.
     *
     * @return the text, or {@code null}
     */
    public final String getNextButtonText() {
        return nextButtonText.get();
    }

    /**
     * Sets the text of the next button.
     *
     * @param value the text, or {@code null}
     */
    public final void setNextButtonText(String value) {
        nextButtonText.set(value);
    }

    private final StringProperty finishButtonText =
            new SimpleStringProperty(this, "finishButtonText", Translations.text("RXTour.finishButton"));

    /**
     * The text of the button that finishes the tour on the last step. Initial
     * value is {@code "Finish"}, translated for the default locale when the tour
     * is created; {@code null} shows no text.
     *
     * @return the finish button text property
     */
    public final StringProperty finishButtonTextProperty() {
        return finishButtonText;
    }

    /**
     * Returns the text of the finish button.
     *
     * @return the text, or {@code null}
     */
    public final String getFinishButtonText() {
        return finishButtonText.get();
    }

    /**
     * Sets the text of the finish button.
     *
     * @param value the text, or {@code null}
     */
    public final void setFinishButtonText(String value) {
        finishButtonText.set(value);
    }

    private final StringProperty closeButtonText =
            new SimpleStringProperty(this, "closeButtonText", Translations.text("RXTour.closeButton"));

    /**
     * What a screen reader says for the close button, which shows only an
     * icon. Initial value is {@code "Close"}, translated for the default locale
     * when the tour is created.
     *
     * @return the close button text property
     */
    public final StringProperty closeButtonTextProperty() {
        return closeButtonText;
    }

    /**
     * Returns the screen reader text of the close button.
     *
     * @return the text, or {@code null}
     */
    public final String getCloseButtonText() {
        return closeButtonText.get();
    }

    /**
     * Sets the screen reader text of the close button.
     *
     * @param value the text, or {@code null}
     */
    public final void setCloseButtonText(String value) {
        closeButtonText.set(value);
    }

    // ==================== Event Handlers ====================

    private ObjectProperty<EventHandler<RXTourEvent>> onStarted;

    /**
     * Handler called when the tour has started ({@link RXTourEvent#STARTED}).
     *
     * @return the onStarted property
     */
    public final ObjectProperty<EventHandler<RXTourEvent>> onStartedProperty() {
        if (onStarted == null) {
            onStarted = newHandlerProperty("onStarted", RXTourEvent.STARTED);
        }
        return onStarted;
    }

    /**
     * Returns the onStarted handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTourEvent> getOnStarted() {
        return onStarted == null ? null : onStarted.get();
    }

    /**
     * Sets the onStarted handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnStarted(EventHandler<RXTourEvent> value) {
        onStartedProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXTourEvent>> onStepChangeRequest;

    /**
     * Handler called when the user asks for another step
     * ({@link RXTourEvent#STEP_CHANGE_REQUEST}); consuming the event keeps the
     * current step.
     *
     * @return the onStepChangeRequest property
     */
    public final ObjectProperty<EventHandler<RXTourEvent>> onStepChangeRequestProperty() {
        if (onStepChangeRequest == null) {
            onStepChangeRequest = newHandlerProperty("onStepChangeRequest", RXTourEvent.STEP_CHANGE_REQUEST);
        }
        return onStepChangeRequest;
    }

    /**
     * Returns the onStepChangeRequest handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTourEvent> getOnStepChangeRequest() {
        return onStepChangeRequest == null ? null : onStepChangeRequest.get();
    }

    /**
     * Sets the onStepChangeRequest handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnStepChangeRequest(EventHandler<RXTourEvent> value) {
        onStepChangeRequestProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXTourEvent>> onStepShown;

    /**
     * Handler called each time the current step changes
     * ({@link RXTourEvent#STEP_SHOWN}).
     *
     * @return the onStepShown property
     */
    public final ObjectProperty<EventHandler<RXTourEvent>> onStepShownProperty() {
        if (onStepShown == null) {
            onStepShown = newHandlerProperty("onStepShown", RXTourEvent.STEP_SHOWN);
        }
        return onStepShown;
    }

    /**
     * Returns the onStepShown handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTourEvent> getOnStepShown() {
        return onStepShown == null ? null : onStepShown.get();
    }

    /**
     * Sets the onStepShown handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnStepShown(EventHandler<RXTourEvent> value) {
        onStepShownProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXTourEvent>> onEndRequest;

    /**
     * Handler called when the user asks to end the tour
     * ({@link RXTourEvent#END_REQUEST}); consuming the event keeps the tour
     * running.
     *
     * @return the onEndRequest property
     */
    public final ObjectProperty<EventHandler<RXTourEvent>> onEndRequestProperty() {
        if (onEndRequest == null) {
            onEndRequest = newHandlerProperty("onEndRequest", RXTourEvent.END_REQUEST);
        }
        return onEndRequest;
    }

    /**
     * Returns the onEndRequest handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTourEvent> getOnEndRequest() {
        return onEndRequest == null ? null : onEndRequest.get();
    }

    /**
     * Sets the onEndRequest handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnEndRequest(EventHandler<RXTourEvent> value) {
        onEndRequestProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXTourEvent>> onEnded;

    /**
     * Handler called when the tour has ended and left its pane
     * ({@link RXTourEvent#ENDED}).
     *
     * @return the onEnded property
     */
    public final ObjectProperty<EventHandler<RXTourEvent>> onEndedProperty() {
        if (onEnded == null) {
            onEnded = newHandlerProperty("onEnded", RXTourEvent.ENDED);
        }
        return onEnded;
    }

    /**
     * Returns the onEnded handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTourEvent> getOnEnded() {
        return onEnded == null ? null : onEnded.get();
    }

    /**
     * Sets the onEnded handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnEnded(EventHandler<RXTourEvent> value) {
        onEndedProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXTourEvent>> newHandlerProperty(String name,
                                                                         EventType<RXTourEvent> type) {
        return new ObjectPropertyBase<>() {
            @Override
            protected void invalidated() {
                setEventHandler(type, get());
            }

            @Override
            public Object getBean() {
                return RXTour.this;
            }

            @Override
            public String getName() {
                return name;
            }
        };
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXTour, Boolean> BACKDROP_VISIBLE =
                new CssMetaData<>("-rx-backdrop-visible", BooleanConverter.getInstance(), DEFAULT_BACKDROP_VISIBLE) {
                    @Override
                    public boolean isSettable(RXTour node) {
                        return !node.backdropVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTour node) {
                        return (StyleableProperty<Boolean>) node.backdropVisibleProperty();
                    }
                };

        private static final CssMetaData<RXTour, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXTour node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTour node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXTour, Boolean> ARROW_VISIBLE =
                new CssMetaData<>("-rx-arrow-visible", BooleanConverter.getInstance(), DEFAULT_ARROW_VISIBLE) {
                    @Override
                    public boolean isSettable(RXTour node) {
                        return !node.arrowVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTour node) {
                        return (StyleableProperty<Boolean>) node.arrowVisibleProperty();
                    }
                };

        private static final CssMetaData<RXTour, Number> SPOTLIGHT_PADDING =
                new CssMetaData<>("-rx-spotlight-padding", SizeConverter.getInstance(), DEFAULT_SPOTLIGHT_PADDING) {
                    @Override
                    public boolean isSettable(RXTour node) {
                        return !node.spotlightPadding.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTour node) {
                        return (StyleableProperty<Number>) node.spotlightPaddingProperty();
                    }
                };

        private static final CssMetaData<RXTour, Number> SPOTLIGHT_RADIUS =
                new CssMetaData<>("-rx-spotlight-radius", SizeConverter.getInstance(), DEFAULT_SPOTLIGHT_RADIUS) {
                    @Override
                    public boolean isSettable(RXTour node) {
                        return !node.spotlightRadius.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTour node) {
                        return (StyleableProperty<Number>) node.spotlightRadiusProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(BACKDROP_VISIBLE);
            styleables.add(ANIMATED);
            styleables.add(ARROW_VISIBLE);
            styleables.add(SPOTLIGHT_PADDING);
            styleables.add(SPOTLIGHT_RADIUS);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
