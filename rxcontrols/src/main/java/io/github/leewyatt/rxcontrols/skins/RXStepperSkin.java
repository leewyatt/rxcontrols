package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXRipplePane;
import io.github.leewyatt.rxcontrols.RXStep;
import io.github.leewyatt.rxcontrols.RXStepper;
import io.github.leewyatt.rxcontrols.animation.page.TransitionContext;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.internal.StepperAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.transition.PageTransitionEngine;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Default skin of {@link RXStepper}. Each step has a header: an icon (the step
 * number, a check mark once the step is completed, a warning mark while it
 * has an error, or the step's own graphic) next to or above its title,
 * description and, for an optional step, the stepper's optional text.
 *
 * <p>Horizontally, the headers form a row joined by connectors, and the
 * content of the current step fills the rest of the stepper below them.
 * Moving to another step plays the stepper's content animation from the old
 * content to the new one. Vertically, every step is a row: its header, then
 * its content below the title when it is the current step, with a connector
 * down to the next row. Moving to another step folds the old content up and
 * unfolds the new one.</p>
 *
 * <p>A key pressed while content moves ends the movement first, so the key
 * never reaches the content being left.</p>
 *
 * <p>The control keeps one focus stop. The arrow keys move a focused header
 * along the steps without changing the current step; Enter and Space go to the
 * focused step as a click on its header does. A header the stepper cannot go
 * to now, a step ahead in a linear stepper, is locked: it takes no clicks,
 * shows no hover or ripple, carries the {@code :locked} pseudo-class and is
 * reported as disabled; Enter and Space on it do nothing and are consumed, so
 * they do not reach a default button. The focused header is marked
 * unless the focus came from a click and no key has been pressed since: the
 * skin sets the {@code :focus-shown} pseudo-class on the stepper while the
 * mark shows.</p>
 */
public class RXStepperSkin extends RXSkinBase<RXStepper> {

    // ==================== Pseudo-classes ====================

    private static final PseudoClass CURRENT_PSEUDO = PseudoClass.getPseudoClass("current");
    private static final PseudoClass COMPLETED_PSEUDO = PseudoClass.getPseudoClass("completed");
    private static final PseudoClass ERROR_PSEUDO = PseudoClass.getPseudoClass("error");
    private static final PseudoClass VALIDATING_PSEUDO = PseudoClass.getPseudoClass("validating");
    private static final PseudoClass OPTIONAL_PSEUDO = PseudoClass.getPseudoClass("optional");
    private static final PseudoClass LOCKED_PSEUDO = PseudoClass.getPseudoClass("locked");
    // Step headers are never real focus owners: the stepper is. The pseudo-class
    // marks the header that holds the roving keyboard focus, and has one writer.
    private static final PseudoClass FOCUSED_PSEUDO = PseudoClass.getPseudoClass("focused");

    // ==================== Constants ====================

    private static final String STEP_STYLE_CLASS = "step";
    private static final String RIPPLE_PANE_STYLE_CLASS = "rx-ripple-pane";
    private static final double EPSILON = 1e-6;
    // The content animation always sees two pages: the content being left and the new one.
    private static final int CONTENT_PAGE_COUNT = 2;
    private static final Interpolator REVEAL_INTERPOLATOR = Interpolator.SPLINE(0.4, 0.0, 0.2, 1.0);

    // ==================== Nodes ====================

    private final Header header = new Header();
    private final List<StepView> views = new ArrayList<>();
    private final Map<RXStep, StepView> viewsByStep = new IdentityHashMap<>();
    private final List<Region> connectors = new ArrayList<>();
    private final StackPane content = new StackPane();
    private final Rectangle contentClip = new Rectangle();
    // Every content node sits in an unstyled wrapper: the animation moves the
    // wrapper and the application's node keeps its own transforms.
    private final Map<Node, StackPane> pageWrappers = new IdentityHashMap<>();
    /** Vertical only: one row per step, in step order. */
    private final List<StepRow> rows = new ArrayList<>();

    // ==================== State ====================

    /** Index of the step header that holds the roving keyboard focus. */
    private int focusedIndex = -1;
    private boolean activated;
    private boolean disposed;
    private final InvalidationListener skinListener = observable -> activate();
    private final ListChangeListener<RXStep> stepsListener = change -> {
        if (!disposed) {
            syncViews();
        }
    };
    private final PageTransitionEngine contentEngine = new PageTransitionEngine();
    /** The content shown, or being moved to while the animation plays. */
    private Node currentContent;
    /** Index of the step whose content is shown; tells the animation its direction. */
    private int lastContentIndex = -1;
    private Window keyFilterWindow;
    /** Whether the nodes are laid out as vertical rows. */
    private boolean vertical;
    // One animation folds and unfolds every row: as this goes from 0 to 1,
    // each row moves from its start to its end.
    private final DoubleProperty revealProgress = new SimpleDoubleProperty(1.0);
    // Rebuilt on every move: stopped through this field, never a dispose task.
    private Timeline revealTimeline;
    // A window filter runs before the scene handles mnemonics, the default and
    // cancel buttons, and Tab traversal; ending the animation here takes the
    // leaving content out before any of them can act on it.
    private final EventHandler<KeyEvent> transitionKeyFilter = event -> {
        if (disposed) {
            return;
        }
        if (vertical) {
            updateRows(false);
        } else {
            setContentImmediate(currentContent);
        }
    };

    // ==================== Constructor ====================

    /**
     * Creates the default skin for the given stepper. The skin builds its nodes
     * and starts taking input once it is installed as the stepper's skin.
     *
     * @param control the stepper
     */
    public RXStepperSkin(RXStepper control) {
        super(control);
        // Weak: setSkin drops a skin of the installed class without disposing it, and
        // nothing else may keep such a skin reachable from the stepper.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a second
    // skin of the installed class. Taking the stepper over only once installed keeps
    // a skin that never gets installed from adding nodes or answering input twice.
    private void activate() {
        RXStepper control = getSkinnable();
        if (activated || disposed || control == null || control.getSkin() != this) {
            return;
        }
        activated = true;
        content.getStyleClass().add("content");
        content.setClip(contentClip);
        vertical = control.getOrientation() == Orientation.VERTICAL;
        syncViews();

        // A change listener: it runs after the stepper's own, which moves the
        // current step for the new list first.
        control.getSteps().addListener(stepsListener);
        disposer.registerDisposeTask(() -> control.getSteps().removeListener(stepsListener));
        disposer.registerListener(control.currentIndexProperty(), live(this::onCurrentIndexChanged));
        disposer.registerListener(control.currentStepProperty(), live(this::onCurrentStepChanged));
        disposer.registerListener(control.preserveContentProperty(), live(() -> updateContent(false)));
        disposer.registerListener(control.finishedProperty(), live(this::updateAllStates));
        disposer.registerListener(control.linearProperty(), live(this::updateLocks));
        disposer.registerListener(control.optionalTextProperty(), live(() -> views.forEach(StepView::updateLabels)));
        disposer.registerListener(StepperAccess.validatingStepProperty(control), live(this::updateAllStates));
        disposer.registerListener(StepperAccess.focusRequestProperty(control), live(this::onFocusRequested));
        disposer.registerListener(control.focusedProperty(), live(this::onFocusChanged));
        disposer.registerListener(control.orientationProperty(), live(this::onOrientationChanged));
        disposer.registerListener(revealProgress, live(this::onRevealProgressChanged));
        disposer.registerListener(control.labelPlacementProperty(), live(this::onPlacementChanged));
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        FocusShownTracker.install(control, disposer);

        control.requestLayout();
    }

    // A change listener, not an invalidation listener: it reports every change
    // even when no one reads the property in between. A listener removed while its
    // property is notifying still gets that notification, so an earlier listener
    // that replaced the skin would reach this one after dispose.
    private <T> ChangeListener<T> live(Runnable action) {
        return (observable, oldValue, newValue) -> {
            if (!disposed) {
                action.run();
            }
        };
    }

    // ==================== Step views ====================

    private void syncViews() {
        List<RXStep> steps = getSkinnable().getSteps();
        Map<RXStep, StepView> kept = new IdentityHashMap<>();
        views.clear();
        for (int i = 0; i < steps.size(); i++) {
            RXStep step = steps.get(i);
            StepView view = viewsByStep.remove(step);
            if (view == null) {
                view = new StepView(step);
            }
            view.index = i;
            kept.put(step, view);
            views.add(view);
        }
        for (StepView removed : viewsByStep.values()) {
            removed.detach();
        }
        viewsByStep.clear();
        viewsByStep.putAll(kept);

        placeNodes();
        updateAllStates();
        focusedIndex = getSkinnable().getCurrentIndex();
        updateFocusRing();
        // A step taken out may leave its content behind in preserve mode.
        updateContent(false);
    }

    private void onCurrentStepChanged() {
        updateAllStates();
        updateContent(StepperAccess.isAnimateChange(getSkinnable()));
    }

    // Horizontal: the headers and connectors in the header row, the content area
    // below. Vertical: one row per step holding its header.
    private void placeNodes() {
        if (vertical) {
            header.setNodes(List.of());
            rows.clear();
            for (int i = 0; i < views.size(); i++) {
                StepRow row = views.get(i).row();
                row.setLast(i == views.size() - 1);
                rows.add(row);
            }
            getChildren().setAll(rows);
            return;
        }
        rows.clear();
        int connectorCount = Math.max(0, views.size() - 1);
        while (connectors.size() > connectorCount) {
            connectors.remove(connectors.size() - 1);
        }
        while (connectors.size() < connectorCount) {
            Region connector = new Region();
            connector.getStyleClass().add("connector");
            connector.setMouseTransparent(true);
            connectors.add(connector);
        }
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < views.size(); i++) {
            nodes.add(views.get(i));
            if (i < connectorCount) {
                nodes.add(connectors.get(i));
            }
        }
        header.setNodes(nodes);
        // The headers paint over the content area.
        getChildren().setAll(content, header);
    }

    private void onOrientationChanged() {
        boolean nowVertical = getSkinnable().getOrientation() == Orientation.VERTICAL;
        if (nowVertical != vertical) {
            releaseContent();
            vertical = nowVertical;
            placeNodes();
            updateContent(false);
        }
        onPlacementChanged();
    }

    private void updateAllStates() {
        for (StepView view : views) {
            view.updateState();
        }
        updateLocks();
    }

    // Whether a header can be reached depends on the records and inputs of
    // every step between it and the current step.
    private void updateLocks() {
        for (StepView view : views) {
            view.updateLock();
        }
    }

    private void onPlacementChanged() {
        for (StepView view : views) {
            view.container.requestLayout();
        }
        header.requestLayout();
    }

    /** Whether labels sit below the icons: horizontal and {@code BOTTOM}. */
    private boolean labelsBelow() {
        RXStepper control = getSkinnable();
        return control.getOrientation() != Orientation.VERTICAL
                && control.getLabelPlacement() == RXStepper.LabelPlacement.BOTTOM;
    }

    // ==================== Activation of a step ====================

    // A primary press on a header, or a screen reader's press on it. A locked
    // header takes no clicks, but a screen reader can still press it: it must
    // not take the focus away from the field the user is typing in.
    private void activateStep(StepView view) {
        RXStepper control = getSkinnable();
        if (control.isDisabled() || !views.contains(view) || view.locked) {
            return;
        }
        control.requestFocus();
        control.goTo(view.index);
    }

    // ==================== Keyboard navigation ====================

    private void onKeyPressed(KeyEvent event) {
        RXStepper control = getSkinnable();
        // Act on keys only when the stepper itself owns the focus: a key bubbling
        // up from an input in a step's content belongs to that input.
        if (event.getTarget() != control || views.isEmpty()) {
            return;
        }
        boolean vertical = control.getOrientation() == Orientation.VERTICAL;
        int horizontal = control.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT ? -1 : 1;
        int delta;
        switch (event.getCode()) {
            case LEFT:
                delta = vertical ? 0 : -horizontal;
                break;
            case RIGHT:
                delta = vertical ? 0 : horizontal;
                break;
            case UP:
                delta = vertical ? -1 : 0;
                break;
            case DOWN:
                delta = vertical ? 1 : 0;
                break;
            case HOME:
                moveFocusTo(0);
                event.consume();
                return;
            case END:
                moveFocusTo(views.size() - 1);
                event.consume();
                return;
            case SPACE:
            case ENTER:
                // On the current step goTo does nothing, and the key stays
                // with the default button: after a move the stepper holds
                // the focus, and Enter goes on to the next step.
                if (focusedIndex >= 0 && focusedIndex < views.size()
                        && focusedIndex != control.getCurrentIndex()) {
                    control.goTo(focusedIndex);
                    event.consume();
                }
                return;
            default:
                return;
        }
        if (delta == 0) {
            return;
        }
        int from = focusedIndex < 0 ? control.getCurrentIndex() : focusedIndex;
        moveFocusTo(Math.floorMod(from + delta, views.size()));
        event.consume();
    }

    private void moveFocusTo(int index) {
        if (index < 0 || index >= views.size()) {
            return;
        }
        focusedIndex = index;
        updateFocusRing();
        getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    private void onCurrentIndexChanged() {
        focusedIndex = getSkinnable().getCurrentIndex();
        updateFocusRing();
        if (getSkinnable().isFocused()) {
            getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
        }
    }

    private void onFocusRequested() {
        moveFocusTo(getSkinnable().getCurrentIndex());
    }

    private void onFocusChanged() {
        // The stepper takes the focus on its current step.
        if (getSkinnable().isFocused()) {
            focusedIndex = getSkinnable().getCurrentIndex();
        }
        updateFocusRing();
    }

    private void updateFocusRing() {
        boolean showRing = getSkinnable().isFocused();
        for (int i = 0; i < views.size(); i++) {
            views.get(i).pseudoClassStateChanged(FOCUSED_PSEUDO, showRing && i == focusedIndex);
        }
    }

    // ==================== Content ====================

    private void updateContent(boolean animate) {
        if (vertical) {
            updateRows(animate);
            return;
        }
        RXStep step = getSkinnable().getCurrentStep();
        Node newContent = step == null ? null : step.getContent();
        if (animate && newContent != currentContent && currentContent != null && newContent != null
                && canAnimateContent()) {
            animateContentChange(newContent);
        } else {
            setContentImmediate(newContent);
        }
    }

    private void onStepContentChanged(RXStep step) {
        // Preserve mode keeps every step's content; otherwise only the current one is
        // attached, and vertically also one still folding up.
        RXStepper control = getSkinnable();
        if (vertical || control.isPreserveContent() || step == control.getCurrentStep()) {
            updateContent(false);
        }
    }

    private boolean canAnimateContent() {
        RXStepper control = getSkinnable();
        return controlTreeShowingProperty().get()
                && PageTransitionEngine.canAnimate(control.getContentAnimation(), control.isAnimated(),
                CONTENT_PAGE_COUNT, control.getAnimationDuration(), false);
    }

    private void setContentImmediate(Node newContent) {
        RXStepper control = getSkinnable();
        // Settles a running animation first, so its later finish cannot bring a
        // stale page back over this result.
        if (contentEngine.isTransitioning()) {
            contentEngine.interrupt();
        }
        stopWatchingKeys();
        currentContent = newContent;
        if (control.isPreserveContent()) {
            reconcilePreservedContent(newContent);
        } else {
            reconcileDetachedContent(newContent);
        }
        lastContentIndex = control.getCurrentIndex();
        control.requestLayout();
    }

    private StackPane wrapperFor(Node stepContent) {
        return pageWrappers.computeIfAbsent(stepContent, StackPane::new);
    }

    private void unwrap(StackPane wrapper) {
        if (!wrapper.getChildren().isEmpty()) {
            pageWrappers.remove(wrapper.getChildren().get(0));
            wrapper.getChildren().clear();
        }
    }

    private void reconcileDetachedContent(Node shown) {
        StackPane keep = shown == null ? null : wrapperFor(shown);
        detachExcept(child -> child == keep);
        if (keep != null) {
            if (!content.getChildren().contains(keep)) {
                content.getChildren().add(keep);
            }
            showPage(keep);
        }
    }

    private void reconcilePreservedContent(Node shown) {
        StackPane shownWrapper = shown == null ? null : wrapperFor(shown);
        List<StackPane> wanted = new ArrayList<>();
        for (RXStep step : getSkinnable().getSteps()) {
            Node stepContent = step.getContent();
            if (stepContent != null) {
                StackPane wrapper = wrapperFor(stepContent);
                if (!wanted.contains(wrapper)) {
                    wanted.add(wrapper);
                }
            }
        }
        detachExcept(wanted::contains);
        for (StackPane wrapper : wanted) {
            if (!content.getChildren().contains(wrapper)) {
                content.getChildren().add(wrapper);
            }
            if (wrapper == shownWrapper) {
                showPage(wrapper);
            } else {
                hidePage(wrapper);
            }
        }
    }

    /** Detaches every wrapper {@code keep} rejects and gives its content back. */
    private void detachExcept(Predicate<Node> keep) {
        List<Node> stale = new ArrayList<>();
        for (Node child : content.getChildren()) {
            if (!keep.test(child)) {
                stale.add(child);
            }
        }
        content.getChildren().removeAll(stale);
        for (Node wrapper : stale) {
            unwrap((StackPane) wrapper);
        }
    }

    private static void showPage(StackPane wrapper) {
        wrapper.setVisible(true);
        wrapper.setManaged(true);
        wrapper.setMouseTransparent(false);
    }

    private static void hidePage(StackPane wrapper) {
        wrapper.setVisible(false);
        wrapper.setManaged(false);
        wrapper.setMouseTransparent(false);
    }

    private void animateContentChange(Node newContent) {
        RXStepper control = getSkinnable();
        // The latest move wins: a running animation jumps to its end first.
        if (contentEngine.isTransitioning()) {
            contentEngine.interrupt();
        }
        StackPane oldWrapper = wrapperFor(currentContent);
        StackPane newWrapper = wrapperFor(newContent);
        if (!control.isPreserveContent()) {
            detachExcept(child -> child == oldWrapper || child == newWrapper);
        }
        if (!content.getChildren().contains(newWrapper)) {
            content.getChildren().add(newWrapper);
        }
        showPage(oldWrapper);
        showPage(newWrapper);
        // The leaving content takes no clicks; keys end the animation first.
        oldWrapper.setMouseTransparent(true);
        watchKeys();

        TransitionDirection direction = control.getCurrentIndex() > lastContentIndex
                ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD;
        TransitionContext context = new TransitionContext(oldWrapper, newWrapper, 0, 1, CONTENT_PAGE_COUNT,
                direction, control.getAnimationDuration(), content,
                index -> index == 0 ? oldWrapper : newWrapper);
        contentEngine.play(control.getContentAnimation(), context,
                () -> {
                    currentContent = newContent;
                    lastContentIndex = control.getCurrentIndex();
                },
                () -> setContentImmediate(newContent),
                // Runs inside the stop, before the animation restores its pages:
                // it must not take pages out.
                () -> showPage(newWrapper));
        control.requestLayout();
    }

    // The filter goes when the animation ends, which also covers a stepper
    // taken out of its window meanwhile: the animation still runs to its end.
    private void watchKeys() {
        Scene scene = getSkinnable().getScene();
        Window window = scene == null ? null : scene.getWindow();
        if (window == keyFilterWindow) {
            return;
        }
        stopWatchingKeys();
        if (window != null) {
            window.addEventFilter(KeyEvent.KEY_PRESSED, transitionKeyFilter);
            keyFilterWindow = window;
        }
    }

    private void stopWatchingKeys() {
        if (keyFilterWindow != null) {
            keyFilterWindow.removeEventFilter(KeyEvent.KEY_PRESSED, transitionKeyFilter);
            keyFilterWindow = null;
        }
    }

    // Gives every application node back, ending any movement: before the nodes
    // move between the two layouts, and on disposal.
    private void releaseContent() {
        stopWatchingKeys();
        contentEngine.interrupt();
        List<Node> wrappers = new ArrayList<>(content.getChildren());
        content.getChildren().clear();
        for (Node wrapper : wrappers) {
            unwrap((StackPane) wrapper);
        }
        pageWrappers.clear();
        currentContent = null;
        stopReveal();
        for (StepRow row : rows) {
            row.releaseContent();
        }
    }

    // ==================== Vertical rows ====================

    private void updateRows(boolean animate) {
        RXStepper control = getSkinnable();
        stopReveal();
        RXStep current = control.getCurrentStep();
        double distance = 0.0;
        for (StepRow row : rows) {
            // An interrupted move goes on from where each row stands.
            double from = row.reveal();
            double to = row.view.step == current && current.getContent() != null ? 1.0 : 0.0;
            row.revealFrom = from;
            row.revealTo = to;
            distance = Math.max(distance, Math.abs(to - from));
        }
        Duration full = control.getAnimationDuration();
        if (!animate || distance == 0.0 || !canReveal(full)) {
            revealProgress.set(1.0);
            settleRows();
            return;
        }
        revealProgress.set(0.0);
        for (StepRow row : rows) {
            row.syncContent(true);
        }
        watchKeys();
        Timeline next = new Timeline(new KeyFrame(full.multiply(distance),
                new KeyValue(revealProgress, 1.0, REVEAL_INTERPOLATOR)));
        next.setOnFinished(event -> {
            if (revealTimeline == next) {
                revealTimeline = null;
                settleRows();
            }
        });
        revealTimeline = next;
        next.play();
    }

    private boolean canReveal(Duration duration) {
        return getSkinnable().isAnimated()
                && PageTransitionEngine.isPositiveFinite(duration)
                && controlTreeShowingProperty().get();
    }

    private void settleRows() {
        stopWatchingKeys();
        for (StepRow row : rows) {
            row.revealFrom = row.revealTo;
            row.syncContent(false);
            row.requestLayout();
        }
    }

    private void stopReveal() {
        if (revealTimeline != null) {
            Timeline running = revealTimeline;
            revealTimeline = null;
            running.stop();
        }
    }

    private void onRevealProgressChanged() {
        // A row caches its size until asked to lay out again.
        for (StepRow row : rows) {
            row.requestLayout();
        }
    }

    private double contentPrefWidth() {
        RXStepper control = getSkinnable();
        if (control.isPreserveContent()) {
            // Reserves the largest content, so moving between steps keeps the size.
            double largest = 0.0;
            for (RXStep step : control.getSteps()) {
                Node stepContent = step.getContent();
                if (stepContent != null) {
                    largest = Math.max(largest, stepContent.prefWidth(-1));
                }
            }
            return largest <= 0.0 ? 0.0 : largest + content.snappedLeftInset() + content.snappedRightInset();
        }
        // While the animation plays both contents are attached: the larger one counts.
        return currentContent == null ? 0.0 : content.prefWidth(-1);
    }

    /**
     * The height of the horizontal content area for an inner width of the
     * control, or for -1 when the width is not known. Each page is measured
     * through its wrapper, which gives the page a width within the page's own
     * minimum and maximum, as the layout does. The insets of {@code content}
     * are taken off the width here: {@code StackPane.computeMinHeight} passes
     * the width to its children as it is.
     */
    private double contentHeight(double width, boolean minimum) {
        double pageWidth = width < 0.0
                ? -1.0
                : Math.max(0.0, width - content.snappedLeftInset() - content.snappedRightInset());
        if (!minimum && getSkinnable().isPreserveContent()) {
            // Reserves the tallest content, so moving between steps keeps the size.
            // The wrappers hold every page, hidden ones too, and none of the nodes
            // an animation lays over them.
            double tallest = 0.0;
            for (StackPane wrapper : pageWrappers.values()) {
                tallest = Math.max(tallest, wrapper.prefHeight(pageWidth));
            }
            return tallest <= 0.0 ? 0.0 : content.snappedTopInset() + tallest + content.snappedBottomInset();
        }
        if (currentContent == null) {
            return 0.0;
        }
        // The application may give the content area a height of its own in CSS.
        if ((minimum ? content.getMinHeight() : content.getPrefHeight()) != Region.USE_COMPUTED_SIZE) {
            return minimum ? content.minHeight(width) : content.prefHeight(width);
        }
        double largest = 0.0;
        // Hidden preserved pages are unmanaged. While the animation plays both
        // contents are managed: the larger one counts.
        for (Node wrapper : content.getChildren()) {
            if (wrapper.isManaged()) {
                largest = Math.max(largest, minimum ? wrapper.minHeight(pageWidth) : wrapper.prefHeight(pageWidth));
            }
        }
        return content.snappedTopInset() + largest + content.snappedBottomInset();
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        if (!activated) {
            return;
        }
        if (vertical) {
            layoutRows(x, y, w, h);
            return;
        }
        double headerHeight = Math.min(h, header.prefHeight(w));
        header.resizeRelocate(x, y, w, headerHeight);
        double contentHeight = Math.max(0.0, h - headerHeight);
        content.resizeRelocate(x, y + headerHeight, w, contentHeight);
        contentClip.setWidth(w);
        contentClip.setHeight(contentHeight);
    }

    // Rows take their preferred heights; short of room, open content gives up
    // height toward the height it settles at in the room, never below its
    // minimum, as a titled pane's does. The squeeze follows the shortfall: with
    // room to spare nothing is squeezed, short of room from start to end the
    // content keeps its settled height while it moves, and a move that runs out
    // of room on the way squeezes gradually instead of jumping when it ends.
    private void layoutRows(double x, double y, double w, double h) {
        // The room is what open content may take beyond every header and connector.
        double total = 0.0;
        double room = h;
        for (StepRow row : rows) {
            total += row.prefHeight(w);
            room -= row.foldedHeight();
        }
        double shortfall = Math.max(0.0, total - h);
        double squeezable = 0.0;
        for (StepRow row : rows) {
            row.setRoom(Math.max(0.0, room));
            squeezable += row.squeezable(w);
        }
        double share = squeezable <= 0.0 ? 0.0 : Math.min(1.0, shortfall / squeezable);
        // Only a row taller than its content, by a style for one, leaves a shortfall
        // the content cannot cover: rows showing content give it up down to their
        // minimum, and their content fits what is left.
        double over = Math.max(0.0, shortfall - squeezable);
        double rowY = y;
        for (StepRow row : rows) {
            row.setSqueeze(share);
            double rowHeight = row.prefHeight(w) - row.squeezable(w) * share;
            if (over > 0.0 && row.reveal() > 0.0) {
                double given = Math.min(over, Math.max(0.0, rowHeight - row.minHeight(w)));
                rowHeight -= given;
                over -= given;
            }
            row.resizeRelocate(x, rowY, w, rowHeight);
            rowY += rowHeight;
        }
    }

    private double rowsWidth(boolean pref) {
        double width = 0.0;
        for (StepRow row : rows) {
            width = Math.max(width, pref ? row.prefWidth(-1) : row.minWidth(-1));
        }
        return width;
    }

    private double rowsHeight(double width, boolean pref) {
        double height = 0.0;
        for (StepRow row : rows) {
            height += pref ? row.prefHeight(width) : row.minHeight(width);
        }
        return height;
    }

    private static double innerWidth(double width, double leftInset, double rightInset) {
        return width < 0 ? -1 : Math.max(0.0, width - leftInset - rightInset);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
            double bottomInset, double leftInset) {
        if (!activated) {
            return leftInset + rightInset;
        }
        if (vertical) {
            return leftInset + rowsWidth(false) + rightInset;
        }
        double contentWidth = currentContent == null ? 0.0 : content.minWidth(-1);
        return leftInset + Math.max(header.minWidth(-1), contentWidth) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
            double bottomInset, double leftInset) {
        if (!activated) {
            return leftInset + rightInset;
        }
        if (vertical) {
            return leftInset + rowsWidth(true) + rightInset;
        }
        return leftInset + Math.max(header.prefWidth(-1), contentPrefWidth()) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
            double bottomInset, double leftInset) {
        if (!activated) {
            return topInset + bottomInset;
        }
        if (vertical) {
            return topInset + rowsHeight(innerWidth(width, leftInset, rightInset), false) + bottomInset;
        }
        double contentHeight = contentHeight(innerWidth(width, leftInset, rightInset), true);
        return topInset + header.prefHeight(-1) + contentHeight + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
            double bottomInset, double leftInset) {
        if (!activated) {
            return topInset + bottomInset;
        }
        if (vertical) {
            return topInset + rowsHeight(innerWidth(width, leftInset, rightInset), true) + bottomInset;
        }
        double contentHeight = contentHeight(innerWidth(width, leftInset, rightInset), false);
        return topInset + header.prefHeight(-1) + contentHeight + bottomInset;
    }

    // ==================== Accessibility ====================

    /** {@inheritDoc} */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        switch (attribute) {
            case FOCUS_ITEM:
                return focusedIndex >= 0 && focusedIndex < views.size() ? views.get(focusedIndex) : null;
            case ITEM_COUNT:
                return views.size();
            case ITEM_AT_INDEX:
                if (parameters != null && parameters.length > 0 && parameters[0] instanceof Integer) {
                    int index = (Integer) parameters[0];
                    return index >= 0 && index < views.size() ? views.get(index) : null;
                }
                return null;
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // ==================== Dispose ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        disposed = true;
        if (!activated) {
            return;
        }
        // Interrupting runs the animation's finish, which clears what it put on
        // the wrappers; disposing alone would only stop it.
        releaseContent();
        contentEngine.dispose(getSkinnable().getContentAnimation());
        for (StepView view : views) {
            view.detach();
        }
        views.clear();
        viewsByStep.clear();
        header.setNodes(List.of());
        // SkinBase leaves its nodes in the control; the next skin must not find them.
        getChildren().removeAll(rows);
        getChildren().removeAll(content, header);
        rows.clear();
    }

    // ==================== Header ====================

    /**
     * The row of step headers and the connectors between them. With labels
     * after the icons, every step takes its preferred width and the connectors
     * share what is left; with labels below, the icons are evenly spaced, the
     * first and last steps reach the ends of the row (a single step sits at
     * its start), each step is centered on its icon, and each connector runs
     * from one icon to the next.
     */
    private final class Header extends Region {

        Header() {
            getStyleClass().add("header");
        }

        void setNodes(List<Node> nodes) {
            getChildren().setAll(nodes);
        }

        @Override
        protected double computeMinWidth(double height) {
            return snappedLeftInset() + rowWidth(false) + snappedRightInset();
        }

        @Override
        protected double computePrefWidth(double height) {
            return snappedLeftInset() + rowWidth(true) + snappedRightInset();
        }

        @Override
        protected double computeMinHeight(double width) {
            return computePrefHeight(width);
        }

        @Override
        protected double computePrefHeight(double width) {
            double height = 0.0;
            for (StepView view : views) {
                height = Math.max(height, view.prefHeight(-1));
            }
            return snappedTopInset() + height + snappedBottomInset();
        }

        private double rowWidth(boolean pref) {
            int count = views.size();
            if (count == 0) {
                return 0.0;
            }
            if (labelsBelow()) {
                return spanFor(iconSpacing(pref));
            }
            double width = 0.0;
            for (StepView view : views) {
                width += pref ? view.prefWidth(-1) : view.minWidth(-1);
            }
            for (Region connector : connectors) {
                width += connectorLength(connector);
            }
            return width;
        }

        // With labels below, neighbouring icons are as far apart as the widest
        // step is wide, and far enough apart for the shortest connector.
        private double iconSpacing(boolean pref) {
            double spacing = 0.0;
            for (StepView view : views) {
                spacing = Math.max(spacing, snapSizeX(pref ? view.prefWidth(-1) : view.minWidth(-1)));
                if (!connectors.isEmpty()) {
                    spacing = Math.max(spacing, view.indicatorWidth() + connectorLength(connectors.get(0)));
                }
            }
            return spacing;
        }

        // The width of the row with labels below when the icons are the given
        // distance apart: no step is wider than that distance, and the first
        // and last steps reach the ends of the row.
        private double spanFor(double spacing) {
            int last = views.size() - 1;
            double first = Math.min(snapSizeX(views.get(0).prefWidth(-1)), spacing);
            double end = Math.min(snapSizeX(views.get(last).prefWidth(-1)), spacing);
            return (first + end) / 2.0 + last * spacing;
        }

        // The icon spacing at which the steps span the given width: the
        // inverse of spanFor. As the row narrows the icons come closer; once
        // the spacing is below the wider end step, that step is held to it,
        // then the other end step too, and the row is in equal columns.
        private double spacingFor(double width, double[] prefs) {
            int gaps = prefs.length - 1;
            if (gaps == 0) {
                return width;
            }
            double narrowEnd = Math.min(prefs[0], prefs[gaps]);
            double wideEnd = Math.max(prefs[0], prefs[gaps]);
            double spacing = (width - (narrowEnd + wideEnd) / 2.0) / gaps;
            if (spacing >= wideEnd) {
                return spacing;
            }
            spacing = (width - narrowEnd / 2.0) / (gaps + 0.5);
            if (spacing >= narrowEnd) {
                return spacing;
            }
            return width / (gaps + 1);
        }

        private double connectorLength(Region connector) {
            return snapSizeX(connector.prefWidth(-1));
        }

        private double connectorThickness(Region connector) {
            return snapSizeY(connector.prefHeight(-1));
        }

        @Override
        protected void layoutChildren() {
            int count = views.size();
            if (count == 0) {
                return;
            }
            double left = snappedLeftInset();
            double top = snappedTopInset();
            double width = Math.max(0.0, getWidth() - left - snappedRightInset());
            double height = Math.max(0.0, getHeight() - top - snappedBottomInset());
            if (labelsBelow()) {
                layoutLabelsBelow(left, top, width, height);
            } else {
                layoutRow(left, top, width, height);
            }
        }

        private void layoutLabelsBelow(double left, double top, double width, double height) {
            int count = views.size();
            double[] prefs = new double[count];
            for (int i = 0; i < count; i++) {
                prefs[i] = snapSizeX(views.get(i).prefWidth(-1));
            }
            double spacing = spacingFor(width, prefs);
            double firstCenter = left + Math.min(prefs[0], spacing) / 2.0;
            double[] starts = new double[count];
            double[] widths = new double[count];
            for (int i = 0; i < count; i++) {
                double center = firstCenter + i * spacing;
                double half = Math.min(prefs[i], spacing) / 2.0;
                // Both edges are snapped, so neighbours held to the spacing meet
                // without a gap or an overlap.
                starts[i] = snapPositionX(center - half);
                widths[i] = snapPositionX(center + half) - starts[i];
                views.get(i).resizeRelocate(starts[i], top, widths[i], height);
            }
            for (int i = 0; i < connectors.size(); i++) {
                StepView from = views.get(i);
                StepView to = views.get(i + 1);
                double start = starts[i] + from.indicatorLeft(widths[i], height) + from.indicatorWidth();
                double end = starts[i + 1] + to.indicatorLeft(widths[i + 1], height);
                placeConnector(connectors.get(i), start, end, top + from.indicatorCenterY(height));
            }
        }

        private void layoutRow(double left, double top, double width, double height) {
            int count = views.size();
            double[] prefs = new double[count];
            double[] mins = new double[count];
            double total = 0.0;
            for (int i = 0; i < count; i++) {
                prefs[i] = views.get(i).prefWidth(-1);
                mins[i] = Math.min(prefs[i], views.get(i).minWidth(-1));
                total += prefs[i];
            }
            double[] lengths = new double[connectors.size()];
            for (int i = 0; i < lengths.length; i++) {
                lengths[i] = connectorLength(connectors.get(i));
                total += lengths[i];
            }
            double extra = width - total;
            double[] widths = extra >= 0.0 ? prefs : shrink(prefs, mins, -extra);
            if (extra > 0.0 && lengths.length > 0) {
                for (int i = 0; i < lengths.length; i++) {
                    lengths[i] += extra / lengths.length;
                }
            }
            double x = left;
            for (int i = 0; i < count; i++) {
                double start = snapPositionX(x);
                x += widths[i];
                double end = snapPositionX(x);
                StepView view = views.get(i);
                view.resizeRelocate(start, top, end - start, height);
                if (i < lengths.length) {
                    double connectorEnd = snapPositionX(x + lengths[i]);
                    placeConnector(connectors.get(i), end, connectorEnd, top + view.indicatorCenterY(height));
                    x += lengths[i];
                }
            }
        }

        private void placeConnector(Region connector, double start, double end, double centerY) {
            double thickness = connectorThickness(connector);
            connector.resizeRelocate(start, snapPositionY(centerY - thickness / 2.0),
                    Math.max(0.0, end - start), thickness);
        }

        // Takes the missing width from the steps in equal shares, none below its minimum.
        private double[] shrink(double[] prefs, double[] mins, double amount) {
            double[] widths = prefs.clone();
            double remaining = amount;
            while (remaining > EPSILON) {
                int shrinkable = 0;
                for (int i = 0; i < widths.length; i++) {
                    if (widths[i] - mins[i] > EPSILON) {
                        shrinkable++;
                    }
                }
                if (shrinkable == 0) {
                    break;
                }
                double share = remaining / shrinkable;
                for (int i = 0; i < widths.length; i++) {
                    double room = widths[i] - mins[i];
                    if (room > EPSILON) {
                        double taken = Math.min(room, share);
                        widths[i] -= taken;
                        remaining -= taken;
                    }
                }
            }
            return widths;
        }
    }

    // ==================== Step header ====================

    /**
     * The header of one step: the icon and its labels. It mirrors the step's
     * {@code id}, {@code style} and style classes, and carries the state
     * pseudo-classes.
     */
    private final class StepView extends RXRipplePane {

        private final RXStep step;
        private final StackPane indicator = new StackPane();
        private final Label number = new Label();
        private final Region check = new Region();
        private final Region errorIcon = new Region();
        private final VBox labelContainer = new VBox();
        private final Label title = new Label();
        private final Label description = new Label();
        private final Label optionalLabel = new Label();
        private final ContainerRegion container = new ContainerRegion();
        private final RXSkinDisposer viewDisposer = new RXSkinDisposer();
        private final InvalidationListener statusListener = observable -> {
            if (!disposed) {
                updateState();
                updateLocks();
            }
        };

        private int index;
        private StepRow row;
        private ReadOnlyObjectProperty<RXValidationStatus> observedStatus;
        private List<String> appliedStyleClasses = new ArrayList<>();
        private boolean current;
        private boolean completed;
        private boolean error;
        private boolean locked;

        StepView(RXStep step) {
            this.step = step;
            getStyleClass().add(STEP_STYLE_CLASS);
            setAccessibleRole(AccessibleRole.TAB_ITEM);

            indicator.getStyleClass().add("indicator");
            RXSizing.lockToPrefSize(indicator);
            number.getStyleClass().add("number");
            check.getStyleClass().add("check");
            RXSizing.lockToPrefSize(check);
            // A press on a completed step makes it current, which swaps the check out
            // while that press is being handled; JavaFX then sends the release to the
            // detached check only. Leaving the check to the icon behind it keeps the
            // press and its release on the header.
            check.setMouseTransparent(true);
            errorIcon.getStyleClass().add("error-icon");
            RXSizing.lockToPrefSize(errorIcon);

            labelContainer.getStyleClass().add("label-container");
            title.getStyleClass().add("title");
            description.getStyleClass().add("description");
            optionalLabel.getStyleClass().add("optional-label");
            labelContainer.getChildren().setAll(title, description, optionalLabel);

            setContent(container);

            updateLabels();
            updateMirroredId();
            updateMirroredStyle();
            updateStyleClass();
            observeStatus();

            EventHandler<MouseEvent> pressHandler = event -> {
                if (event.getButton() == MouseButton.PRIMARY) {
                    activateStep(this);
                    // The press stops here, so the stepper's tracker is told the focus
                    // came from the pointer. Not in activateStep: screen readers call it too.
                    if (!disposed) {
                        FocusShownTracker.pressHandled(getSkinnable());
                    }
                    event.consume();
                }
            };
            viewDisposer.registerEventHandler(this, MouseEvent.MOUSE_PRESSED, pressHandler);
            viewDisposer.registerListener(step.titleProperty(), this::updateLabels);
            viewDisposer.registerListener(step.descriptionProperty(), this::updateLabels);
            viewDisposer.registerListener(step.optionalProperty(), this::updateLabels);
            viewDisposer.registerListener(step.graphicProperty(), this::updateState);
            viewDisposer.registerListener(step.validationProperty(), () -> {
                observeStatus();
                updateLocks();
            });
            viewDisposer.registerListener(StepperAccess.visitedProperty(step), RXStepperSkin.this::updateLocks);
            viewDisposer.registerListener(StepperAccess.passedProperty(step), this::updateState);
            viewDisposer.registerListener(StepperAccess.attemptedProperty(step), this::updateState);
            viewDisposer.registerListener(step.idProperty(), this::updateMirroredId);
            viewDisposer.registerListener(step.styleProperty(), this::updateMirroredStyle);
            viewDisposer.registerListener(step.contentProperty(), (observable, oldValue, newValue) -> {
                if (!disposed) {
                    onStepContentChanged(step);
                }
            });
            viewDisposer.registerListener(step.getStyleClass(), this::updateStyleClass);
        }

        // ==================== State ====================

        private void observeStatus() {
            if (observedStatus != null) {
                observedStatus.removeListener(statusListener);
            }
            RXStep.Validation validation = step.getValidation();
            observedStatus = validation == null ? null : validation.statusProperty();
            if (observedStatus != null) {
                observedStatus.addListener(statusListener);
            }
            updateState();
        }

        void updateState() {
            RXStepper control = getSkinnable();
            if (control == null) {
                return;
            }
            RXValidationStatus status = observedStatus == null ? null : observedStatus.get();
            boolean wasCurrent = current;
            current = step == control.getCurrentStep();
            error = StepperAccess.attemptedProperty(step).get()
                    && (status == RXValidationStatus.INVALID || status == RXValidationStatus.FAILED);
            completed = StepperAccess.passedProperty(step).get() && !error && (!current || control.isFinished());
            boolean validating = StepperAccess.validatingStepProperty(control).get() == step;
            pseudoClassStateChanged(CURRENT_PSEUDO, current);
            pseudoClassStateChanged(COMPLETED_PSEUDO, completed);
            pseudoClassStateChanged(ERROR_PSEUDO, error);
            pseudoClassStateChanged(VALIDATING_PSEUDO, validating);

            number.setText(String.valueOf(index + 1));
            Node graphic = step.getGraphic();
            Node icon = error ? errorIcon : completed ? check : graphic != null ? graphic : number;
            if (indicator.getChildren().size() != 1 || indicator.getChildren().get(0) != icon) {
                indicator.getChildren().setAll(icon);
            }
            notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
            if (wasCurrent != current) {
                notifyAccessibleAttributeChanged(AccessibleAttribute.SELECTED);
            }
        }

        void updateLock() {
            RXStepper control = getSkinnable();
            if (control == null) {
                return;
            }
            boolean value = !StepperAccess.canReach(control, index);
            if (value == locked) {
                return;
            }
            locked = value;
            // Not disabled: the default theme fades disabled labels, and a step
            // ahead should keep its look.
            setMouseTransparent(value);
            pseudoClassStateChanged(LOCKED_PSEUDO, value);
            notifyAccessibleAttributeChanged(AccessibleAttribute.DISABLED);
        }

        private void updateLabels() {
            if (disposed) {
                return;
            }
            String titleText = step.getTitle();
            String descriptionText = step.getDescription();
            String optionalText = getSkinnable().getOptionalText();
            boolean optional = step.isOptional();
            boolean hasTitle = titleText != null && !titleText.isEmpty();
            boolean hasDescription = descriptionText != null && !descriptionText.isEmpty();
            boolean hasOptionalText = optionalText != null && !optionalText.isEmpty();
            boolean optionalShown = optional && hasOptionalText;
            title.setText(hasTitle ? titleText : "");
            description.setText(hasDescription ? descriptionText : "");
            optionalLabel.setText(hasOptionalText ? optionalText : "");
            show(title, hasTitle);
            show(description, hasDescription);
            show(optionalLabel, optionalShown);
            show(labelContainer, hasTitle || hasDescription || optionalShown);
            pseudoClassStateChanged(OPTIONAL_PSEUDO, optional);
            notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
        }

        private void show(Node node, boolean visible) {
            node.setVisible(visible);
            node.setManaged(visible);
        }

        // ==================== Mirroring ====================

        private void updateMirroredId() {
            setId(step.getId());
        }

        private void updateMirroredStyle() {
            setStyle(step.getStyle() == null ? "" : step.getStyle());
        }

        private void updateStyleClass() {
            // Keep the header's own classes; replace only those the step added.
            getStyleClass().removeAll(appliedStyleClasses);
            appliedStyleClasses = new ArrayList<>();
            for (String styleClass : step.getStyleClass()) {
                if (!STEP_STYLE_CLASS.equals(styleClass) && !RIPPLE_PANE_STYLE_CLASS.equals(styleClass)) {
                    appliedStyleClasses.add(styleClass);
                }
            }
            getStyleClass().addAll(appliedStyleClasses);
        }

        // ==================== Geometry ====================

        double indicatorWidth() {
            return snapSizeX(indicator.prefWidth(-1));
        }

        /** The left edge of the icon in a header of the given size. */
        double indicatorLeft(double width, double height) {
            double contentWidth = Math.max(0.0, width - snappedLeftInset() - snappedRightInset());
            return snappedLeftInset() + container.indicatorX(contentWidth);
        }

        /** The left edge of the title with the labels after the icon. */
        double titleLeft() {
            return snappedLeftInset() + container.snappedLeftInset() + indicatorWidth()
                    + labelContainer.snappedLeftInset();
        }

        /** The row holding this header in the vertical layout, made on first use. */
        StepRow row() {
            if (row == null) {
                row = new StepRow(this);
            }
            return row;
        }

        /** The vertical center of the icon in a header of the given height. */
        double indicatorCenterY(double height) {
            double contentHeight = Math.max(0.0, height - snappedTopInset() - snappedBottomInset());
            return snappedTopInset() + container.indicatorY(contentHeight)
                    + snapSizeY(indicator.prefHeight(-1)) / 2.0;
        }

        // ==================== Accessibility ====================

        private String accessibleText() {
            String titleText = step.getTitle();
            String name = titleText == null || titleText.isEmpty()
                    ? Translations.format("RXStepper.untitledStep", index + 1)
                    : titleText;
            String word = error ? Translations.text("RXStepper.error")
                    : completed ? Translations.text("RXStepper.completed")
                    : step.isOptional() ? optionalWord()
                    : null;
            return word == null ? name : Translations.format("RXStepper.stepText", name, word);
        }

        // Without a text nothing is shown, but the step is still optional.
        private String optionalWord() {
            String text = optionalLabel.getText();
            return text.isEmpty() ? Translations.text("RXStepper.optional") : text;
        }

        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            switch (attribute) {
                case TEXT:
                    return accessibleText();
                case SELECTED:
                    return current;
                case DISABLED:
                    return locked || isDisabled();
                default:
                    return super.queryAccessibleAttribute(attribute, parameters);
            }
        }

        @Override
        public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
            // Windows selects a tab item with REQUEST_FOCUS; macOS maps its press action to FIRE.
            if (action == AccessibleAction.REQUEST_FOCUS || action == AccessibleAction.FIRE) {
                activateStep(this);
            } else {
                super.executeAccessibleAction(action, parameters);
            }
        }

        // ==================== Detach ====================

        void detach() {
            viewDisposer.dispose();
            if (row != null) {
                row.releaseContent();
            }
            if (observedStatus != null) {
                observedStatus.removeListener(statusListener);
                observedStatus = null;
            }
            // Releases the step's graphic, an application node.
            indicator.getChildren().clear();
            setContent(null);
        }

        // ==================== Container ====================

        /**
         * Places the icon and the labels: side by side, the icon centered
         * vertically, or the icon centered above the labels.
         */
        private final class ContainerRegion extends Region {

            ContainerRegion() {
                getStyleClass().add("container");
                getChildren().setAll(indicator, labelContainer);
            }

            @Override
            protected double computeMinWidth(double height) {
                return computeWidth(labelContainer.isManaged() ? labelContainer.minWidth(-1) : 0.0);
            }

            @Override
            protected double computePrefWidth(double height) {
                return computeWidth(labelContainer.isManaged() ? labelContainer.prefWidth(-1) : 0.0);
            }

            private double computeWidth(double labels) {
                double icon = snapSizeX(indicator.prefWidth(-1));
                double inner = labelsBelow() ? Math.max(icon, labels) : icon + labels;
                return snappedLeftInset() + inner + snappedRightInset();
            }

            @Override
            protected double computeMinHeight(double width) {
                return computePrefHeight(width);
            }

            @Override
            protected double computePrefHeight(double width) {
                double icon = snapSizeY(indicator.prefHeight(-1));
                double labels = labelContainer.isManaged() ? labelContainer.prefHeight(-1) : 0.0;
                double inner = labelsBelow() ? icon + labels : Math.max(icon, labels);
                return snappedTopInset() + inner + snappedBottomInset();
            }

            /** The icon's left edge, for a container of the given width. */
            double indicatorX(double width) {
                double left = snappedLeftInset();
                if (!labelsBelow()) {
                    return left;
                }
                double inner = Math.max(0.0, width - left - snappedRightInset());
                return snapPositionX(left + (inner - snapSizeX(indicator.prefWidth(-1))) / 2.0);
            }

            /** The icon's top edge, for a container of the given height. */
            double indicatorY(double height) {
                double top = snappedTopInset();
                if (labelsBelow()) {
                    return top;
                }
                double inner = Math.max(0.0, height - top - snappedBottomInset());
                return snapPositionY(top + (inner - snapSizeY(indicator.prefHeight(-1))) / 2.0);
            }

            @Override
            protected void layoutChildren() {
                double width = getWidth();
                double height = getHeight();
                double left = snappedLeftInset();
                double top = snappedTopInset();
                double innerWidth = Math.max(0.0, width - left - snappedRightInset());
                double innerHeight = Math.max(0.0, height - top - snappedBottomInset());
                double iconWidth = snapSizeX(indicator.prefWidth(-1));
                double iconHeight = snapSizeY(indicator.prefHeight(-1));
                indicator.resizeRelocate(indicatorX(width), indicatorY(height), iconWidth, iconHeight);
                if (!labelContainer.isManaged()) {
                    return;
                }
                if (labelsBelow()) {
                    labelContainer.resizeRelocate(left, top + iconHeight, innerWidth,
                            Math.max(0.0, innerHeight - iconHeight));
                } else {
                    labelContainer.resizeRelocate(left + iconWidth, top,
                            Math.max(0.0, innerWidth - iconWidth), innerHeight);
                }
            }
        }
    }

    // ==================== Vertical row ====================

    /**
     * A step in the vertical layout: its header on top, then a band holding
     * the connector down to the next row and, aligned with the title, the
     * step's content in a viewport as tall as the content is unfolded.
     */
    private final class StepRow extends Region {

        private final StepView view;
        private final Region connector = new Region();
        private final ContentWrapper contentWrapper = new ContentWrapper();
        private boolean last;
        /** Where the content stands when the reveal progress is 0, and when it is 1. */
        private double revealFrom;
        private double revealTo;
        /** What the stepper's layout leaves open content beyond every header and connector. */
        private double room = Double.POSITIVE_INFINITY;
        /** How far the content is squeezed toward its settled height: 0 not at all, 1 fully. */
        private double squeeze;

        StepRow(StepView view) {
            this.view = view;
            getStyleClass().add("step-row");
            connector.getStyleClass().add("connector");
            connector.setMouseTransparent(true);
            contentWrapper.setVisible(false);
        }

        void setLast(boolean value) {
            last = value;
            List<Node> wanted = last ? List.of(view, contentWrapper) : List.of(view, connector, contentWrapper);
            if (!getChildren().equals(wanted)) {
                getChildren().setAll(wanted);
            }
        }

        /** How far the content is unfolded: 0 folded, 1 open. */
        double reveal() {
            return revealFrom + (revealTo - revealFrom) * revealProgress.get();
        }

        // The content stays attached while it is open or moving, and always in
        // preserve mode; content folding up takes no clicks.
        void syncContent(boolean moving) {
            Node stepContent = view.step.getContent();
            boolean open = revealTo > 0.0 || reveal() > 0.0;
            boolean keep = stepContent != null && (open || getSkinnable().isPreserveContent());
            contentWrapper.setContentNode(keep ? stepContent : null);
            contentWrapper.setVisible(open && stepContent != null);
            contentWrapper.setMouseTransparent(moving && revealTo == 0.0);
        }

        void releaseContent() {
            contentWrapper.setContentNode(null);
            contentWrapper.setVisible(false);
            contentWrapper.setMouseTransparent(false);
        }

        private Node shownContent() {
            return contentWrapper.isVisible() ? contentWrapper.contentNode() : null;
        }

        private double headerHeight() {
            return snapSizeY(view.prefHeight(-1));
        }

        private double connectorLength() {
            return last ? 0.0 : snapSizeY(connector.prefHeight(-1));
        }

        /** The width the content gets in a row of the given width; -1 for its own. */
        private double contentWidth(Node shown, double rowWidth) {
            if (rowWidth < 0) {
                return shown.prefWidth(-1);
            }
            double available = Math.max(0.0, rowWidth - view.titleLeft()
                    - contentWrapper.snappedLeftInset() - contentWrapper.snappedRightInset());
            // Within the content's own range, as JavaFX containers do.
            return Math.max(shown.minWidth(-1), Math.min(available, shown.maxWidth(-1)));
        }

        private double contentHeight(Node shown, double contentWidth, boolean pref) {
            double width = shown.getContentBias() == Orientation.HORIZONTAL ? contentWidth : -1;
            double min = shown.minHeight(width);
            if (!pref) {
                return min;
            }
            return Math.max(min, Math.min(shown.prefHeight(width), shown.maxHeight(width)));
        }

        private double wrapperHeightInsets() {
            return contentWrapper.snappedTopInset() + contentWrapper.snappedBottomInset();
        }

        void setRoom(double value) {
            room = value;
        }

        void setSqueeze(double value) {
            squeeze = value;
        }

        double foldedHeight() {
            return headerHeight() + connectorLength();
        }

        /** How much shorter the row gets when its content takes the height it settles at. */
        double squeezable(double width) {
            Node shown = shownContent();
            if (shown == null) {
                return 0.0;
            }
            double contentWidth = contentWidth(shown, width);
            double natural = contentHeight(shown, contentWidth, true);
            return (natural - settledContentHeight(shown, contentWidth)) * reveal();
        }

        // The content's own height while the room allows it, less when it does not,
        // but never below its minimum: squeezed content still fits.
        private double settledContentHeight(Node shown, double contentWidth) {
            double natural = contentHeight(shown, contentWidth, true);
            double fit = room - wrapperHeightInsets();
            if (fit >= natural) {
                return natural;
            }
            return Math.max(contentHeight(shown, contentWidth, false), fit);
        }

        private double squeezedContentHeight(Node shown, double contentWidth) {
            double natural = contentHeight(shown, contentWidth, true);
            return natural - (natural - settledContentHeight(shown, contentWidth)) * squeeze;
        }

        private double viewportHeight(double rowWidth, boolean pref) {
            Node shown = shownContent();
            if (shown == null) {
                return 0.0;
            }
            double height = wrapperHeightInsets() + contentHeight(shown, contentWidth(shown, rowWidth), pref);
            return snapSizeY(height * reveal());
        }

        private double rowWidth(boolean pref) {
            double width = snapSizeX(pref ? view.prefWidth(-1) : view.minWidth(-1));
            Node shown = shownContent();
            if (shown != null) {
                double contentWidth = pref ? shown.prefWidth(-1) : shown.minWidth(-1);
                width = Math.max(width, snapSizeX(view.titleLeft() + contentWrapper.snappedLeftInset()
                        + contentWidth + contentWrapper.snappedRightInset()));
            }
            return width;
        }

        @Override
        protected double computeMinWidth(double height) {
            return rowWidth(false);
        }

        @Override
        protected double computePrefWidth(double height) {
            return rowWidth(true);
        }

        @Override
        protected double computeMinHeight(double width) {
            return headerHeight() + viewportHeight(width, false) + connectorLength();
        }

        @Override
        protected double computePrefHeight(double width) {
            return headerHeight() + viewportHeight(width, true) + connectorLength();
        }

        @Override
        protected void layoutChildren() {
            double width = getWidth();
            double headerHeight = Math.min(getHeight(), headerHeight());
            // The header spans the row, as a list row does: its hover, press and focus
            // tints cover the whole row. The icon and labels stay at the start.
            view.resizeRelocate(0.0, 0.0, width, headerHeight);
            double band = Math.max(0.0, getHeight() - headerHeight);
            double viewport = Math.max(0.0, band - connectorLength());
            double indent = Math.min(width, snapPositionX(view.titleLeft()));
            contentWrapper.resizeRelocate(indent, headerHeight, Math.max(0.0, width - indent), viewport);
            Node shown = shownContent();
            if (shown != null) {
                double contentWidth = contentWidth(shown, width);
                // Also while moving: the viewport uncovers the content at the height the
                // stepper's layout gives it, so nothing changes size when the move ends.
                double contentHeight = squeezedContentHeight(shown, contentWidth);
                boolean open = revealTimeline == null && reveal() >= 1.0;
                // A row given less than its preferred height, by a style for one, still
                // fits its open content down to the content's minimum.
                if (open) {
                    contentHeight = Math.min(contentHeight, Math.max(
                            contentHeight(shown, contentWidth, false), viewport - wrapperHeightInsets()));
                }
                contentWrapper.layoutContent(snapSizeX(contentWidth), snapSizeY(contentHeight));
                // Clipped only while moving: a clip also cuts the focus rings of
                // inputs at the content's edges.
                contentWrapper.clipTo(viewport, !open);
            }
            if (!last) {
                double connectorWidth = snapSizeX(connector.prefWidth(-1));
                double center = view.indicatorLeft(view.getWidth(), view.getHeight()) + view.indicatorWidth() / 2.0;
                connector.resizeRelocate(snapPositionX(center - connectorWidth / 2.0), headerHeight,
                        connectorWidth, band);
            }
        }
    }

    // ==================== Content wrapper ====================

    /**
     * The viewport of a vertical row's content: the content keeps its natural
     * height while the viewport is as tall as the content is unfolded.
     */
    private static final class ContentWrapper extends Region {

        private final Rectangle viewportClip = new Rectangle();
        private double contentWidth;
        private double contentHeight;

        ContentWrapper() {
            getStyleClass().add("content-wrapper");
        }

        Node contentNode() {
            return getChildren().isEmpty() ? null : getChildren().get(0);
        }

        void setContentNode(Node node) {
            if (node == null) {
                getChildren().clear();
            } else if (contentNode() != node) {
                getChildren().setAll(node);
            }
        }

        void layoutContent(double width, double height) {
            contentWidth = width;
            contentHeight = height;
            layoutChildren();
        }

        void clipTo(double height, boolean clipped) {
            if (clipped) {
                viewportClip.setWidth(getWidth());
                viewportClip.setHeight(height);
                setClip(viewportClip);
            } else {
                setClip(null);
            }
        }

        @Override
        protected void layoutChildren() {
            Node node = contentNode();
            if (node != null) {
                node.resizeRelocate(snappedLeftInset(), snappedTopInset(), contentWidth, contentHeight);
            }
        }
    }
}
