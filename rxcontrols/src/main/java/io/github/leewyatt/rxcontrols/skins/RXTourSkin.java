package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTourStep;
import io.github.leewyatt.rxcontrols.internal.EscapeCloseSupport;
import io.github.leewyatt.rxcontrols.internal.TargetTracker;
import io.github.leewyatt.rxcontrols.internal.TourAccess;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import io.github.leewyatt.rxcontrols.internal.popup.PopupGeometry;
import io.github.leewyatt.rxcontrols.internal.popup.PopupWidthMode;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Dimension2D;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TreeTableView;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Default skin of {@link RXTour}: a backdrop with a rounded cut-out over the
 * current target, a transparent shield over the cut-out while the target
 * cannot be used, and one card that moves from step to step.
 *
 * <p>Every geometric decision is made after the layout pass of a pulse: a
 * step change only marks the card for showing, and the next pulse measures
 * the target and the step's view, places the card and lays it out before the
 * frame is drawn. The cut-out is the card's linked rectangle, so it moves on
 * the same frames as the card. While the tour runs, the same pulse callback
 * follows the target when it moves, resizes or disappears.</p>
 *
 * <p>While the tour runs, a key filter on the scene takes the keys from the
 * pane the tour covers: it keeps Tab in the card (and the target of an
 * interactive step) and turns Left and Right into step requests. Key handlers
 * on that pane use up the Enter that nothing else has used, and turn an
 * Escape that nothing else has used into an end request. Each step moves the
 * focus into the card, and the end gives it back to where it was when the
 * tour started.</p>
 */
public class RXTourSkin extends RXSkinBase<RXTour> {

    // ==================== Constants ====================

    private static final PseudoClass SELECTED_PSEUDO_CLASS = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass DEFAULT_PSEUDO_CLASS = PseudoClass.getPseudoClass("default");
    // Between the cut-out and the arrow tip, and between the card and the
    // edges of the tour.
    private static final double GAP = 4.0;
    private static final double EDGE_MARGIN = 8.0;
    // The control point distance of a cubic quarter circle, per unit radius.
    private static final double CORNER_KAPPA = 0.5522847498;
    private static final double MIN_STEP_WIDTH = 240.0;
    private static final double MAX_STEP_WIDTH = 360.0;

    // ==================== Internal State ====================

    private final TargetTracker tracker;
    private final MorphCard card = new MorphCard();
    private final Path backdrop = new Path();
    private final Region shield = new Region();
    // The path is built once; drawing the cut-out only moves its points.
    private final MoveTo outerStart = new MoveTo();
    private final LineTo outerTopRight = new LineTo();
    private final LineTo outerBottomRight = new LineTo();
    private final LineTo outerBottomLeft = new LineTo();
    private final MoveTo holeStart = new MoveTo();
    private final LineTo holeTop = new LineTo();
    private final CubicCurveTo holeTopRight = new CubicCurveTo();
    private final LineTo holeRight = new LineTo();
    private final CubicCurveTo holeBottomRight = new CubicCurveTo();
    private final LineTo holeBottom = new LineTo();
    private final CubicCurveTo holeBottomLeft = new CubicCurveTo();
    private final LineTo holeLeft = new LineTo();
    private final CubicCurveTo holeTopLeft = new CubicCurveTo();

    private final Map<RXTourStep, StepView> views = new IdentityHashMap<>();
    // Set once the card shows a step: before that the backdrop has no cut-out
    // and stays transparent.
    private final BooleanProperty holeShown = new SimpleBooleanProperty(this, "holeShown");
    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

    // The view the card shows, the cut-out it draws, and what the last
    // placement was made from: following compares against these.
    private StepView shownView;
    private Rectangle2D hole;
    private Rectangle2D shownTarget;
    private double shownWidth;
    private double shownHeight;
    private Dimension2D shownSize;

    private boolean pendingShow;
    private boolean pendingAnimated;
    private RXTourStep watchedStep;
    private Scene sessionScene;
    // The overlay pane the tour covers. The keys and the focus guard of the
    // run stay within it: the rest of the window, and another pane there with
    // a tour of its own, is not this tour's.
    private Node sessionHost;

    // The current step's advanceOn handler sits on its target. The serial
    // grows with every step the run shows, so an event that has been
    // overtaken by a step change does not move the tour once more.
    private Node hookedTarget;
    private EventType<? extends Event> hookedType;
    private RXTourStep serialStep;
    private long stepSerial;
    private boolean advancePending;
    // Where the focus was when the tour started; it goes back there at the end.
    private Node focusBefore;

    private final Runnable postLayoutListener = this::onPostLayout;
    private final EventHandler<KeyEvent> keyFilter = this::onKeyPressed;
    private final EventHandler<KeyEvent> enterHandler = this::onEnterPressed;
    private final EscapeCloseSupport escape = new EscapeCloseSupport(this::endsOnEscape,
            () -> TourAccess.requestEnd(getSkinnable(), RXTour.EndReason.ESCAPE));
    private final InvalidationListener stepPlacementListener = observable -> markPendingShow(animated());
    private final InvalidationListener stepTargetListener = observable -> {
        hookAdvance();
        markPendingShow(animated());
    };
    private final InvalidationListener stepAdvanceListener = observable -> {
        hookAdvance();
        updateShield();
        markPendingShow(animated());
    };
    private final EventHandler<Event> advanceHandler = this::onAdvanceEvent;
    private final ChangeListener<Node> focusListener = (obs, oldOwner, newOwner) -> onFocusMoved(oldOwner, newOwner);
    private final ChangeListener<Boolean> treeShowingListener = (obs, was, now) -> {
        if (was && !now) {
            TourAccess.endDetached(getSkinnable());
        }
    };

    // ==================== Constructors ====================

    /**
     * Creates the skin for the given tour. The skin builds its nodes once it
     * is installed as the tour's skin.
     *
     * @param control the tour
     */
    public RXTourSkin(RXTour control) {
        super(control);
        tracker = new TargetTracker(control);
        backdrop.getStyleClass().add("backdrop");
        backdrop.setFillRule(FillRule.EVEN_ODD);
        backdrop.setStroke(null);
        // Unmanaged: the cut-out moves on every frame of a change, and must
        // not ask the tour for a layout each time.
        backdrop.setManaged(false);
        backdrop.getElements().addAll(outerStart, outerTopRight, outerBottomRight, outerBottomLeft, new ClosePath(),
                holeStart, holeTop, holeTopRight, holeRight, holeBottomRight, holeBottom, holeBottomLeft, holeLeft,
                holeTopLeft, new ClosePath());
        shield.getStyleClass().add("shield");
        shield.setManaged(false);
        // Weak: setSkin drops a skin of the installed class without disposing
        // it, and nothing else may keep such a skin reachable from the tour.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a
    // second skin of the installed class. Building the nodes only once
    // installed keeps a skin that is never installed out of the tour, and
    // runs after the replaced skin has been disposed.
    private void activate() {
        RXTour tour = getSkinnable();
        if (activated || disposed || tour == null || tour.getSkin() != this) {
            return;
        }
        activated = true;
        backdrop.setMouseTransparent(true);
        shield.setMouseTransparent(true);
        getChildren().addAll(backdrop, shield, card);
        card.setOnLinkedMoved(this::drawHole);
        card.setOnContentResized(() -> markPendingShow(animated()));
        disposer.registerDisposeTask(() -> {
            card.setOnLinkedMoved(null);
            card.setOnContentResized(null);
        });
        disposer.registerBinding(backdrop.opacityProperty(), Bindings.createDoubleBinding(
                () -> holeShown.get() && tour.isBackdropVisible() ? card.getOpacity() : 0.0,
                holeShown, tour.backdropVisibleProperty(), card.opacityProperty()));
        disposer.registerListener(tour.showingProperty(), this::onShowingChanged);
        disposer.registerListener(tour.currentStepProperty(), this::onStepChanged);
        disposer.registerListener(tour.currentIndexProperty(), this::onStepChanged);
        disposer.registerListener(tour.getSteps(), this::onStepsChanged);
        disposer.registerListener(tour.placementProperty(), () -> markPendingShow(animated()));
        disposer.registerListener(tour.arrowVisibleProperty(), () -> markPendingShow(animated()));
        disposer.registerListener(tour.spotlightPaddingProperty(), () -> markPendingShow(animated()));
        disposer.registerListener(tour.spotlightRadiusProperty(), () -> drawHole(hole));
        disposer.registerListener(tour.targetInteractiveProperty(), this::updateShield);
        disposer.registerListener(controlTreeShowingProperty(), treeShowingListener);
        disposer.registerEventHandler(backdrop, MouseEvent.MOUSE_CLICKED, this::onBackdropClicked);
        TourAccess.setExitAnimator(tour, this::exit);
        // A tour that runs already, while the previous skin was replaced: show
        // it again from the model once the CSS pass that may have installed
        // this skin is over, without the opening animation.
        if (tour.isShowing()) {
            Platform.runLater(this::rebuild);
        }
    }

    private void rebuild() {
        RXTour tour = getSkinnable();
        if (!disposed && tour != null && tour.isShowing() && sessionScene == null) {
            startSession();
            watchStep(tour.getCurrentStep());
            markPendingShow(false);
        }
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        // The backdrop covers the tour: a new size moves its outer edge.
        drawHole(hole);
    }

    // ==================== Run ====================

    private void onShowingChanged() {
        RXTour tour = getSkinnable();
        if (tour.isShowing()) {
            startSession();
            focusBefore = sessionScene == null ? null : sessionScene.getFocusOwner();
            countStep();
            scrollIntoView(tour.getCurrentStep());
            watchStep(tour.getCurrentStep());
            markPendingShow(animated());
        } else {
            Scene scene = sessionScene;
            endSession();
            restoreFocus(scene);
        }
    }

    private void onStepChanged() {
        RXTour tour = getSkinnable();
        if (tour.isShowing() && countStep()) {
            scrollIntoView(tour.getCurrentStep());
        }
        watchStep(tour.isShowing() ? tour.getCurrentStep() : null);
        if (tour.isShowing()) {
            markPendingShow(animated());
        }
    }

    // Returns whether the run now shows another step.
    private boolean countStep() {
        RXTourStep step = getSkinnable().getCurrentStep();
        if (step == serialStep) {
            return false;
        }
        serialStep = step;
        stepSerial++;
        return true;
    }

    // The views of steps that left the list give their content back; the
    // dots of the others change.
    private void onStepsChanged() {
        RXTour tour = getSkinnable();
        List<RXTourStep> gone = new ArrayList<>();
        for (RXTourStep step : views.keySet()) {
            if (!tour.getSteps().contains(step)) {
                gone.add(step);
            }
        }
        for (RXTourStep step : gone) {
            views.remove(step).release();
        }
        if (tour.isShowing()) {
            markPendingShow(animated());
        }
    }

    private void watchStep(RXTourStep step) {
        if (watchedStep == step) {
            return;
        }
        if (watchedStep != null) {
            watchedStep.targetProperty().removeListener(stepTargetListener);
            watchedStep.placementProperty().removeListener(stepPlacementListener);
            watchedStep.advanceOnProperty().removeListener(stepAdvanceListener);
        }
        watchedStep = step;
        if (step != null) {
            step.targetProperty().addListener(stepTargetListener);
            step.placementProperty().addListener(stepPlacementListener);
            step.advanceOnProperty().addListener(stepAdvanceListener);
        }
        hookAdvance();
        updateShield();
    }

    // ==================== Advance On ====================

    private void hookAdvance() {
        RXTourStep step = watchedStep;
        Node target = sessionScene == null || step == null ? null : step.getTarget();
        EventType<? extends Event> type = target == null ? null : step.getAdvanceOn();
        if (target == hookedTarget && type == hookedType) {
            return;
        }
        if (hookedTarget != null) {
            hookedTarget.removeEventHandler(hookedType, advanceHandler);
        }
        hookedTarget = type == null ? null : target;
        hookedType = type;
        if (hookedTarget != null) {
            hookedTarget.addEventHandler(type, advanceHandler);
        }
    }

    // A handler added to the target runs before the application's own, such
    // as onAction: the tour moves on once the event has been delivered.
    private void onAdvanceEvent(Event event) {
        RXTour tour = getSkinnable();
        if (advancePending || tour == null || !tour.isShowing()) {
            return;
        }
        advancePending = true;
        RXTourStep step = tour.getCurrentStep();
        long serial = stepSerial;
        Platform.runLater(() -> {
            advancePending = false;
            if (disposed || !tour.isShowing() || tour.getCurrentStep() != step || stepSerial != serial) {
                return;
            }
            int index = tour.getCurrentIndex();
            if (index >= tour.getSteps().size() - 1) {
                TourAccess.requestEnd(tour, RXTour.EndReason.FINISHED);
            } else {
                TourAccess.requestStep(tour, index + 1);
            }
        });
    }

    private void markPendingShow(boolean animate) {
        if (disposed || !getSkinnable().isShowing()) {
            return;
        }
        pendingAnimated = pendingShow ? pendingAnimated && animate : animate;
        pendingShow = true;
        Platform.requestNextPulse();
    }

    // ==================== Scroll Into View ====================

    // Entering a step scrolls every scroll pane around the target, from the
    // inside out, so that the target is in its middle. A scroll pane moves its
    // content as soon as its value changes, so the outer one already sees the
    // target where the inner one has put it; the card is measured on the next
    // pulse, after that.
    private void scrollIntoView(RXTourStep step) {
        Node target = targetOf(step);
        if (!getSkinnable().isScrollIntoView() || target == null || target.getScene() == null) {
            return;
        }
        for (Node node = target.getParent(); node != null; node = node.getParent()) {
            if (node instanceof ScrollPane pane && pane.getContent() != null && isInside(target, pane.getContent())) {
                center(pane, target);
            }
        }
    }

    private static void center(ScrollPane pane, Node target) {
        Node content = pane.getContent();
        Bounds viewport = pane.getViewportBounds();
        Bounds area = content.getLayoutBounds();
        Bounds bounds = content.sceneToLocal(target.localToScene(target.getLayoutBounds()));
        double extraWidth = area.getWidth() - viewport.getWidth();
        if (extraWidth > 0.0 && !pane.hvalueProperty().isBound()) {
            double left = clamp(bounds.getCenterX() - area.getMinX() - viewport.getWidth() / 2.0, extraWidth);
            pane.setHvalue(pane.getHmin() + (pane.getHmax() - pane.getHmin()) * left / extraWidth);
        }
        double extraHeight = area.getHeight() - viewport.getHeight();
        if (extraHeight > 0.0 && !pane.vvalueProperty().isBound()) {
            double top = clamp(bounds.getCenterY() - area.getMinY() - viewport.getHeight() / 2.0, extraHeight);
            pane.setVvalue(pane.getVmin() + (pane.getVmax() - pane.getVmin()) * top / extraHeight);
        }
    }

    private static double clamp(double value, double max) {
        return Math.max(0.0, Math.min(value, max));
    }

    // ==================== Pulse ====================

    // After the layout pass, before the frame is drawn: what is measured here
    // is where the nodes are on this frame.
    private void onPostLayout() {
        if (disposed || !getSkinnable().isShowing()) {
            return;
        }
        if (pendingShow) {
            pendingShow = false;
            showCurrent(pendingAnimated);
        } else {
            follow();
        }
    }

    private void showCurrent(boolean animate) {
        RXTour tour = getSkinnable();
        int index = tour.getCurrentIndex();
        if (index < 0) {
            return;
        }
        RXTourStep step = tour.getCurrentStep();
        StepView view = views.computeIfAbsent(step, StepView::new);
        view.update(index, tour.getSteps().size());
        card.setContentOrientation(tour.getEffectiveNodeOrientation());
        shownTarget = tracker.visibleBounds(targetOf(step));
        shownWidth = tour.getWidth();
        shownHeight = tour.getHeight();
        shownSize = card.measure(view);
        Placement placement = placementFor(step, shownTarget);
        card.show(view, placement.bounds(), placement.tip(), placement.hole(), animate);
        StepView previous = shownView;
        shownView = view;
        holeShown.set(true);
        updateShield();
        if (view != previous) {
            focusStep(view, step);
        }
        // The pass of this pulse is over: the card lays out its arrow and its
        // contents now, or they would be drawn where they were.
        card.layout();
    }

    // The target moved, resized, appeared or disappeared, or the tour
    // resized: the card follows. A change of the card in progress keeps its
    // pace and only aims at the new place.
    private void follow() {
        RXTour tour = getSkinnable();
        if (shownView == null || shownSize == null) {
            return;
        }
        RXTourStep step = tour.getCurrentStep();
        Rectangle2D target = tracker.visibleBounds(targetOf(step));
        if (Objects.equals(target, shownTarget) && tour.getWidth() == shownWidth
                && tour.getHeight() == shownHeight) {
            return;
        }
        if ((target == null) != (shownTarget == null)) {
            showCurrent(animated());
            return;
        }
        shownTarget = target;
        shownWidth = tour.getWidth();
        shownHeight = tour.getHeight();
        Placement placement = placementFor(step, target);
        card.steer(placement.bounds(), placement.tip(), placement.hole());
        card.layout();
    }

    // ==================== Geometry ====================

    private record Placement(Rectangle2D bounds, Point2D tip, Rectangle2D hole) {
    }

    // Worked out in scene coordinates, where left and right are the screen's,
    // and turned into the tour's own, which a right-to-left tour mirrors.
    private Placement placementFor(RXTourStep step, Rectangle2D target) {
        RXTour tour = getSkinnable();
        double width = tour.getWidth();
        double height = tour.getHeight();
        if (target == null) {
            double cardWidth = shownSize.getWidth();
            double cardHeight = Math.min(shownSize.getHeight(), Math.max(0.0, height - 2.0 * EDGE_MARGIN));
            double x = Math.max(EDGE_MARGIN, (width - cardWidth) / 2.0);
            double y = Math.max(EDGE_MARGIN, (height - cardHeight) / 2.0);
            Rectangle2D bounds = new Rectangle2D(tour.snapPositionX(x), tour.snapPositionY(y), cardWidth, cardHeight);
            return new Placement(bounds, null, new Rectangle2D(width / 2.0, height / 2.0, 0.0, 0.0));
        }
        double padding = Math.max(0.0, tour.getSpotlightPadding());
        Rectangle2D holeLocal = new Rectangle2D(target.getMinX() - padding, target.getMinY() - padding,
                target.getWidth() + 2.0 * padding, target.getHeight() + 2.0 * padding);
        Bounds holeScene = tour.localToScene(toBounds(holeLocal));
        Bounds area = tour.localToScene(tour.getLayoutBounds());
        RXPlacement placement = placementOf(step);
        boolean rtl = targetOf(step).getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        PopupGeometry.Result result = resolve(holeScene, area, placement, rtl);
        // Each family only flips within itself. A card cut short above and
        // below a tall target, or covering a wide one from the side, goes to
        // the other family when that gives it more room.
        boolean vertical = placement.isVertical();
        if (vertical ? result.height < shownSize.getHeight() : overlaps(result, holeScene)) {
            PopupGeometry.Result other = resolve(holeScene, area, vertical ? RXPlacement.RIGHT : RXPlacement.BOTTOM,
                    rtl);
            boolean roomier = vertical ? other.height > result.height : other.height >= result.height;
            if (roomier && !overlaps(other, holeScene)) {
                result = other;
            }
        }
        boolean arrow = tour.isArrowVisible();
        Bounds boundsLocal = tour.sceneToLocal(new BoundingBox(result.anchorX, result.anchorY, result.width,
                result.height));
        Point2D tip = null;
        if (arrow) {
            Point2D tipScene = switch (result.side) {
                case TOP -> new Point2D(along(holeScene.getMinX(), holeScene.getWidth(), result.anchorX, result.width),
                        holeScene.getMinY() - GAP);
                case BOTTOM -> new Point2D(along(holeScene.getMinX(), holeScene.getWidth(), result.anchorX,
                        result.width), holeScene.getMaxY() + GAP);
                case LEFT -> new Point2D(holeScene.getMinX() - GAP,
                        along(holeScene.getMinY(), holeScene.getHeight(), result.anchorY, result.height));
                case RIGHT -> new Point2D(holeScene.getMaxX() + GAP,
                        along(holeScene.getMinY(), holeScene.getHeight(), result.anchorY, result.height));
            };
            tip = tour.sceneToLocal(tipScene);
        }
        return new Placement(toRectangle(boundsLocal), tip, holeLocal);
    }

    private PopupGeometry.Result resolve(Bounds hole, Bounds area, RXPlacement placement, boolean rtl) {
        RXTour tour = getSkinnable();
        boolean vertical = placement.isVertical();
        double depth = tour.isArrowVisible() ? card.arrowDepth(vertical ? Side.TOP : Side.LEFT) : 0.0;
        Window window = tour.getScene() == null ? null : tour.getScene().getWindow();
        double scaleX = window == null ? 1.0 : window.getRenderScaleX();
        double scaleY = window == null ? 1.0 : window.getRenderScaleY();
        return PopupGeometry.resolve(
                hole.getMinX(), hole.getMinY(), hole.getWidth(), hole.getHeight(),
                shownSize.getWidth(), shownSize.getHeight(),
                area.getMinX() + EDGE_MARGIN, area.getMinY() + EDGE_MARGIN,
                area.getMaxX() - EDGE_MARGIN, area.getMaxY() - EDGE_MARGIN,
                placement, PopupWidthMode.PREF_CONTENT,
                vertical ? 0.0 : GAP + depth, vertical ? GAP + depth : 0.0, rtl, scaleX, scaleY);
    }

    private static boolean overlaps(PopupGeometry.Result result, Bounds hole) {
        return result.anchorX < hole.getMaxX() && result.anchorX + result.width > hole.getMinX()
                && result.anchorY < hole.getMaxY() && result.anchorY + result.height > hole.getMinY();
    }

    // Where the arrow points along the card's edge: the middle of the stretch
    // the cut-out and the card share.
    private static double along(double holeStart, double holeExtent, double cardStart, double cardExtent) {
        return cardStart + PopupGeometry.arrowCenter(holeStart, holeExtent, cardStart, cardExtent, 0.0);
    }

    private RXPlacement placementOf(RXTourStep step) {
        RXPlacement placement = step == null ? null : step.getPlacement();
        if (placement == null) {
            placement = getSkinnable().getPlacement();
        }
        return placement == null ? RXTour.DEFAULT_PLACEMENT : placement;
    }

    private static Node targetOf(RXTourStep step) {
        return step == null ? null : step.getTarget();
    }

    private static Bounds toBounds(Rectangle2D rect) {
        return new BoundingBox(rect.getMinX(), rect.getMinY(), rect.getWidth(), rect.getHeight());
    }

    private static Rectangle2D toRectangle(Bounds bounds) {
        return new Rectangle2D(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
    }

    // ==================== Backdrop ====================

    // The card's linked rectangle: the cut-out, drawn on the frame the card
    // moves on. The shield covers the same rectangle.
    private void drawHole(Rectangle2D rect) {
        hole = rect;
        RXTour tour = getSkinnable();
        if (tour == null) {
            return;
        }
        double width = tour.getWidth();
        double height = tour.getHeight();
        outerStart.setX(0.0);
        outerStart.setY(0.0);
        outerTopRight.setX(width);
        outerTopRight.setY(0.0);
        outerBottomRight.setX(width);
        outerBottomRight.setY(height);
        outerBottomLeft.setX(0.0);
        outerBottomLeft.setY(height);
        double x = rect == null ? 0.0 : rect.getMinX();
        double y = rect == null ? 0.0 : rect.getMinY();
        double w = rect == null ? 0.0 : rect.getWidth();
        double h = rect == null ? 0.0 : rect.getHeight();
        double r = Math.min(Math.max(tour.getSpotlightRadius(), 0.0), Math.min(w, h) / 2.0);
        double k = r * CORNER_KAPPA;
        holeStart.setX(x + r);
        holeStart.setY(y);
        holeTop.setX(x + w - r);
        holeTop.setY(y);
        curve(holeTopRight, x + w - r + k, y, x + w, y + r - k, x + w, y + r);
        holeRight.setX(x + w);
        holeRight.setY(y + h - r);
        curve(holeBottomRight, x + w, y + h - r + k, x + w - r + k, y + h, x + w - r, y + h);
        holeBottom.setX(x + r);
        holeBottom.setY(y + h);
        curve(holeBottomLeft, x + r - k, y + h, x, y + h - r + k, x, y + h - r);
        holeLeft.setX(x);
        holeLeft.setY(y + r);
        curve(holeTopLeft, x, y + r - k, x + r - k, y, x + r, y);
        shield.resizeRelocate(x, y, w, h);
    }

    private static void curve(CubicCurveTo curve, double x1, double y1, double x2, double y2, double x, double y) {
        curve.setControlX1(x1);
        curve.setControlY1(y1);
        curve.setControlX2(x2);
        curve.setControlY2(y2);
        curve.setX(x);
        curve.setY(y);
    }

    // The target can be used through the cut-out unless the tour says
    // otherwise and the step waits for no event of its own.
    private void updateShield() {
        RXTour tour = getSkinnable();
        if (tour == null) {
            return;
        }
        shield.setMouseTransparent(sessionScene == null || interactive(tour.getCurrentStep()));
    }

    private void onBackdropClicked(MouseEvent event) {
        RXTour tour = getSkinnable();
        if (event.getButton() == MouseButton.PRIMARY && tour.isShowing() && tour.isCloseOnBackdropClick()) {
            TourAccess.requestEnd(tour, RXTour.EndReason.BACKDROP);
        }
    }

    // ==================== Session ====================

    // While the tour runs: a pulse callback places the card. It ends when the
    // tour starts to fade out; the backdrop and the shield then let the mouse
    // through.
    private void startSession() {
        Scene scene = getSkinnable().getScene();
        if (sessionScene != null || scene == null) {
            return;
        }
        sessionScene = scene;
        sessionHost = hostOf(getSkinnable());
        scene.addPostLayoutPulseListener(postLayoutListener);
        // A filter on the scene: the focused control would use Tab and the
        // arrow keys itself before a handler saw them.
        scene.addEventFilter(KeyEvent.KEY_PRESSED, keyFilter);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, escape.getFilter());
        if (sessionHost != null) {
            // Handlers on the pane: only an Enter or an Escape from the pane that
            // nothing has used is taken, before it reaches the nodes around the
            // pane, such as the scene, which runs the default button's shortcut,
            // or a dialog the pane is in, which closes on Escape.
            sessionHost.addEventHandler(KeyEvent.KEY_PRESSED, enterHandler);
            sessionHost.addEventHandler(KeyEvent.KEY_PRESSED, escape.getHandler());
        }
        scene.focusOwnerProperty().addListener(focusListener);
        backdrop.setMouseTransparent(false);
        updateShield();
    }

    private void endSession() {
        if (sessionScene != null) {
            sessionScene.removePostLayoutPulseListener(postLayoutListener);
            sessionScene.removeEventFilter(KeyEvent.KEY_PRESSED, keyFilter);
            sessionScene.removeEventFilter(KeyEvent.KEY_PRESSED, escape.getFilter());
            sessionScene.focusOwnerProperty().removeListener(focusListener);
            sessionScene = null;
        }
        if (sessionHost != null) {
            sessionHost.removeEventHandler(KeyEvent.KEY_PRESSED, enterHandler);
            sessionHost.removeEventHandler(KeyEvent.KEY_PRESSED, escape.getHandler());
            sessionHost = null;
        }
        serialStep = null;
        pendingShow = false;
        watchStep(null);
        backdrop.setMouseTransparent(true);
        shield.setMouseTransparent(true);
    }

    // ==================== Keys ====================

    // Only the keys from the pane the tour covers: the rest of the window,
    // also another pane with a tour of its own, keeps its keys.
    private void onKeyPressed(KeyEvent event) {
        RXTour tour = getSkinnable();
        KeyCode code = event.getCode();
        if (event.isConsumed() || !tour.isShowing() || (code != KeyCode.TAB && !code.isArrowKey())
                || !(event.getTarget() instanceof Node node) || !isInside(node, sessionHost)) {
            return;
        }
        if (code == KeyCode.TAB) {
            event.consume();
            cycleFocus(event.isShiftDown());
        } else if (!hasShortcutModifier(event)) {
            onArrowKey(event);
        }
    }

    // Escape from the pane the tour covers, once the focused node has no use
    // for it: a drop-down open in the target closes first, and an edit there
    // is reverted first.
    private boolean endsOnEscape(KeyEvent event) {
        RXTour tour = getSkinnable();
        return tour.isShowing() && tour.isCloseOnEscape() && !hasShortcutModifier(event)
                && event.getTarget() instanceof Node node && isInside(node, sessionHost);
    }

    // In the card, the arrow keys would move the focus along, possibly below
    // the backdrop: they are used up there, and Left and Right ask for a step.
    // A control that uses the arrow keys itself keeps them, and so does the
    // target.
    private void onArrowKey(KeyEvent event) {
        RXTour tour = getSkinnable();
        Scene scene = tour.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        if (shownView == null || !isInside(owner, card) || usesArrowKeys(owner)) {
            return;
        }
        event.consume();
        KeyCode code = event.getCode();
        boolean left = code == KeyCode.LEFT || code == KeyCode.KP_LEFT;
        boolean right = code == KeyCode.RIGHT || code == KeyCode.KP_RIGHT;
        if (!tour.isKeyboardNavigation() || (!left && !right)) {
            return;
        }
        boolean forward = right != (tour.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT);
        int index = tour.getCurrentIndex();
        if (!forward) {
            if (index > 0) {
                TourAccess.requestStep(tour, index - 1);
            }
            return;
        }
        RXTourStep step = tour.getCurrentStep();
        if (step != null && step.getAdvanceOn() != null) {
            return;
        }
        if (index >= tour.getSteps().size() - 1) {
            TourAccess.requestEnd(tour, RXTour.EndReason.FINISHED);
        } else {
            TourAccess.requestStep(tour, index + 1);
        }
    }

    // A default button below the backdrop would take an Enter that nothing has
    // used, as the scene's shortcut for it.
    private void onEnterPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ENTER && !hasShortcutModifier(event) && getSkinnable().isShowing()) {
            event.consume();
        }
    }

    private boolean usesArrowKeys(Node owner) {
        for (Node node = owner; node != null && node != card; node = node.getParent()) {
            boolean ownBody = shownView != null && node == shownView.body;
            if (!ownBody && (node instanceof TextInputControl || node instanceof Slider || node instanceof ListView
                    || node instanceof TableView || node instanceof TreeView || node instanceof TreeTableView
                    || node instanceof ComboBoxBase || node instanceof ChoiceBox || node instanceof Spinner
                    || node instanceof ScrollPane)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasShortcutModifier(KeyEvent event) {
        return event.isControlDown() || event.isAltDown() || event.isMetaDown() || event.isShortcutDown();
    }

    // ==================== Focus ====================

    // Tab goes around the step's view, then the target of an interactive step.
    // From the view itself, which has the focus on a step that waits for the
    // target, Tab goes to the target first.
    private void cycleFocus(boolean backward) {
        RXTour tour = getSkinnable();
        Scene scene = tour.getScene();
        if (shownView == null || scene == null) {
            return;
        }
        Node owner = scene.getFocusOwner();
        RXTourStep step = tour.getCurrentStep();
        List<Node> inTarget = new ArrayList<>();
        Node target = targetOf(step);
        if (target != null && target.getScene() == scene && interactive(step)) {
            collectFocusable(target, inTarget);
        }
        if (owner == shownView && !backward && !inTarget.isEmpty()) {
            inTarget.get(0).requestFocus();
            return;
        }
        List<Node> focusables = new ArrayList<>();
        collectFocusable(shownView, focusables);
        focusables.addAll(inTarget);
        if (focusables.isEmpty()) {
            return;
        }
        int index = focusables.indexOf(owner);
        int next;
        if (backward) {
            next = index <= 0 ? focusables.size() - 1 : index - 1;
        } else {
            next = index < 0 || index >= focusables.size() - 1 ? 0 : index + 1;
        }
        focusables.get(next).requestFocus();
    }

    private static void collectFocusable(Node node, List<Node> out) {
        if (node == null || !node.isVisible() || node.isDisabled()) {
            return;
        }
        if (node.isFocusTraversable()) {
            out.add(node);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectFocusable(child, out);
            }
        }
    }

    // Each step takes the focus into the card: its primary button, or the
    // view itself on a step that waits for the target. A focus in the target
    // of an interactive step, where the application has just put it, stays.
    private void focusStep(StepView view, RXTourStep step) {
        Scene scene = getSkinnable().getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        Node target = targetOf(step);
        if (target != null && interactive(step) && isInside(owner, target)) {
            return;
        }
        if ((step != null && step.getAdvanceOn() != null) || !view.nextButton.isVisible()) {
            view.requestFocus();
        } else {
            view.nextButton.requestFocus();
        }
    }

    // Only a focus still in the card, or lost, goes back: one the user or the
    // application has moved elsewhere stays.
    private void restoreFocus(Scene scene) {
        Node before = focusBefore;
        focusBefore = null;
        if (scene == null || before == null || before.getScene() != scene || before.isDisabled()) {
            return;
        }
        Node owner = scene.getFocusOwner();
        if (owner == null || isInside(owner, card)) {
            before.requestFocus();
        }
    }

    // The focus moved below the backdrop: for example a dialog that an
    // interactive step opened gave it back to its button as it closed. Looked
    // at again after the events in progress, which may still change the step;
    // still below the backdrop, the focus goes back to the step's own. A focus
    // outside the pane the tour covers stays where it is.
    private void onFocusMoved(Node oldOwner, Node newOwner) {
        if (oldOwner != null && newOwner != null && belowBackdrop(newOwner)) {
            Platform.runLater(this::guardFocus);
        }
    }

    private void guardFocus() {
        RXTour tour = getSkinnable();
        if (disposed || tour == null || !tour.isShowing() || sessionScene == null || shownView == null) {
            return;
        }
        Node owner = sessionScene.getFocusOwner();
        if (owner != null && belowBackdrop(owner)) {
            focusStep(shownView, tour.getCurrentStep());
        }
    }

    // In the pane the tour covers, but neither in the card nor in the target
    // of an interactive step.
    private boolean belowBackdrop(Node node) {
        RXTour tour = getSkinnable();
        RXTourStep step = tour.getCurrentStep();
        Node target = targetOf(step);
        return isInside(node, sessionHost) && !isInside(node, tour)
                && !(target != null && interactive(step) && isInside(node, target));
    }

    private static Node hostOf(RXTour tour) {
        for (Parent parent = tour.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof RXOverlayPane) {
                return parent;
            }
        }
        return null;
    }

    private boolean interactive(RXTourStep step) {
        return getSkinnable().isTargetInteractive() || (step != null && step.getAdvanceOn() != null);
    }

    // Also through a SubScene: a node in it is in what holds the SubScene.
    private static boolean isInside(Node node, Node ancestor) {
        for (Node n = node; n != null; n = above(n)) {
            if (n == ancestor) {
                return true;
            }
        }
        return false;
    }

    // The parent, or the SubScene node of a sub-scene root. JavaFX has no
    // public link from that root to its SubScene, so the scene is searched
    // for it; the root of the scene ends the walk without a search.
    private static Node above(Node node) {
        Parent parent = node.getParent();
        if (parent != null) {
            return parent;
        }
        Scene scene = node.getScene();
        if (scene == null || scene.getRoot() == node) {
            return null;
        }
        return subSceneOf(node, scene.getRoot());
    }

    private static SubScene subSceneOf(Node subSceneRoot, Parent from) {
        for (Node child : from.getChildrenUnmodifiable()) {
            SubScene found = null;
            if (child instanceof SubScene subScene) {
                found = subScene.getRoot() == subSceneRoot ? subScene : subSceneOf(subSceneRoot, subScene.getRoot());
            } else if (child instanceof Parent parent) {
                found = subSceneOf(subSceneRoot, parent);
            }
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // ==================== Exit ====================

    private void exit(boolean animate, Runnable done) {
        card.hide(animate, () -> {
            clearShown();
            done.run();
        });
    }

    private void clearShown() {
        shownView = null;
        shownTarget = null;
        shownSize = null;
        holeShown.set(false);
        for (StepView view : views.values()) {
            view.release();
        }
        views.clear();
    }

    private boolean animated() {
        return getSkinnable().isAnimated();
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        disposed = true;
        RXTour tour = getSkinnable();
        if (activated) {
            // A tour fading out is over at once: this skin no longer plays it.
            TourAccess.setExitAnimator(tour, null);
        }
        endSession();
        card.hide(false, null);
        clearShown();
        getChildren().removeAll(backdrop, shield, card);
    }

    // ==================== Step View ====================

    // Drawn as the theme draws a default button, which the primary action of a
    // card is. It is not one: a default button takes Enter as a scene-wide
    // shortcut, which would replace the page's own default button.
    private static final class PrimaryButton extends Button {

        private PrimaryButton() {
            pseudoClassStateChanged(DEFAULT_PSEUDO_CLASS, true);
        }
    }

    // A dot for a step; the current step's is :selected.
    private static final class Indicator extends Region {

        private Indicator() {
            getStyleClass().add("indicator");
            RXSizing.lockToPrefSize(this);
        }

        private void setSelected(boolean selected) {
            pseudoClassStateChanged(SELECTED_PSEUDO_CLASS, selected);
        }
    }

    // What one step shows in the card. Each step has a view of its own: the
    // card tells contents apart by node, and a view that fades out keeps its
    // text while the next one fades in.
    private final class StepView extends VBox {

        private final RXTourStep step;
        private final Label title = new Label();
        // Sized by the stylesheet: a button with no text is still as tall as a line
        // of text, which would make its round hover fill an upright oval.
        private final Button closeButton = RXSizing.lockToPrefSize(new Button());
        private final HBox header;
        private final Label description = new Label();
        private final ScrollPane body = new ScrollPane();
        private final HBox indicators = new HBox();
        private final Button previousButton = new Button();
        private final Button nextButton = new PrimaryButton();
        private final HBox footer;
        private final BooleanProperty last = new SimpleBooleanProperty(this, "last");
        // Disposed on release: they listen to the tour's own properties, which
        // outlive the view.
        private final StringBinding nextText;
        private final BooleanBinding headerShown;
        private final InvalidationListener contentListener = observable -> syncContent();
        private final InvalidationListener releasedContentListener = observable -> giveContentBack();
        private boolean released;

        private StepView(RXTourStep step) {
            this.step = step;
            RXTour tour = getSkinnable();
            getStyleClass().add("step");
            setAccessibleRole(AccessibleRole.DIALOG);

            title.getStyleClass().add("title");
            title.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(title, Priority.ALWAYS);
            Region icon = RXSizing.lockToPrefSize(new Region());
            icon.getStyleClass().add("icon");
            icon.setMouseTransparent(true);
            closeButton.getStyleClass().add("close-button");
            closeButton.setGraphic(icon);
            closeButton.addEventHandler(ActionEvent.ACTION, event -> {
                if (isCurrent()) {
                    TourAccess.requestEnd(tour, RXTour.EndReason.CLOSE_BUTTON);
                }
            });
            header = new HBox(title, closeButton);
            header.getStyleClass().add("header");
            header.setMinHeight(USE_PREF_SIZE);

            description.getStyleClass().add("description");
            body.getStyleClass().add("body");
            body.setFitToWidth(true);
            body.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            // A scroll pane is at least 36 high, which would pad a one-line
            // description; it only scrolls when the card is short.
            body.setMinHeight(0.0);
            VBox.setVgrow(body, Priority.ALWAYS);

            indicators.getStyleClass().add("indicators");
            indicators.setMouseTransparent(true);
            previousButton.getStyleClass().add("previous-button");
            previousButton.addEventHandler(ActionEvent.ACTION, event -> {
                if (isCurrent()) {
                    TourAccess.requestStep(tour, tour.getCurrentIndex() - 1);
                }
            });
            nextButton.getStyleClass().add("next-button");
            nextButton.addEventHandler(ActionEvent.ACTION, event -> {
                if (isCurrent()) {
                    if (tour.getCurrentIndex() >= tour.getSteps().size() - 1) {
                        TourAccess.requestEnd(tour, RXTour.EndReason.FINISHED);
                    } else {
                        TourAccess.requestStep(tour, tour.getCurrentIndex() + 1);
                    }
                }
            });
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            footer = new HBox(indicators, spacer, previousButton, nextButton);
            footer.getStyleClass().add("footer");
            footer.setMinHeight(USE_PREF_SIZE);
            getChildren().addAll(header, body, footer);

            if (step != null) {
                title.textProperty().bind(step.titleProperty());
                description.textProperty().bind(step.descriptionProperty());
                step.contentProperty().addListener(contentListener);
            }
            BooleanBinding titleShown = Bindings.createBooleanBinding(
                    () -> title.getText() != null && !title.getText().isEmpty(), title.textProperty());
            title.visibleProperty().bind(titleShown);
            title.managedProperty().bind(titleShown);
            closeButton.visibleProperty().bind(tour.closeButtonVisibleProperty());
            closeButton.managedProperty().bind(tour.closeButtonVisibleProperty());
            closeButton.accessibleTextProperty().bind(tour.closeButtonTextProperty());
            headerShown = Bindings.createBooleanBinding(() -> titleShown.get() || tour.isCloseButtonVisible(),
                    titleShown, tour.closeButtonVisibleProperty());
            header.visibleProperty().bind(headerShown);
            header.managedProperty().bind(headerShown);
            indicators.visibleProperty().bind(tour.indicatorsVisibleProperty());
            indicators.managedProperty().bind(tour.indicatorsVisibleProperty());
            previousButton.textProperty().bind(tour.previousButtonTextProperty());
            nextText = Bindings.createStringBinding(
                    () -> last.get() ? tour.getFinishButtonText() : tour.getNextButtonText(),
                    last, tour.finishButtonTextProperty(), tour.nextButtonTextProperty());
            nextButton.textProperty().bind(nextText);
            accessibleTextProperty().bind(Bindings.createStringBinding(this::spokenText,
                    title.textProperty(), description.textProperty()));
            syncContent();
        }

        private boolean isCurrent() {
            RXTour tour = getSkinnable();
            return !released && tour != null && tour.isShowing() && shownView == this
                    && tour.getCurrentStep() == step;
        }

        // The index and the count of steps: the buttons, the dots and the
        // text of the next button follow them.
        private void update(int index, int count) {
            last.set(index == count - 1);
            boolean first = index == 0;
            previousButton.setVisible(!first);
            previousButton.setManaged(!first);
            // A step that waits for its target moves on by that alone.
            boolean waits = step != null && step.getAdvanceOn() != null;
            nextButton.setVisible(!waits);
            nextButton.setManaged(!waits);
            List<Node> dots = indicators.getChildren();
            while (dots.size() > count) {
                dots.remove(dots.size() - 1);
            }
            while (dots.size() < count) {
                dots.add(new Indicator());
            }
            for (int i = 0; i < count; i++) {
                ((Indicator) dots.get(i)).setSelected(i == index);
            }
        }

        // The step's own node replaces the description; a node the
        // application has moved elsewhere is not taken back.
        private void syncContent() {
            Node content = step == null ? null : step.getContent();
            body.setContent(content != null ? content : description);
            boolean shown = content != null || (description.getText() != null && !description.getText().isEmpty());
            body.setVisible(shown);
            body.setManaged(shown);
        }

        private String spokenText() {
            String heading = title.getText() == null ? "" : title.getText();
            String text = description.getText() == null ? "" : description.getText();
            return heading.isEmpty() || text.isEmpty() ? heading + text : heading + ". " + text;
        }

        // Unbinds from the step and the tour. The application's content goes
        // back once the view has left the card, not while it fades out.
        private void release() {
            if (released) {
                return;
            }
            released = true;
            if (step != null) {
                title.textProperty().unbind();
                description.textProperty().unbind();
                step.contentProperty().removeListener(contentListener);
            }
            title.visibleProperty().unbind();
            title.managedProperty().unbind();
            closeButton.visibleProperty().unbind();
            closeButton.managedProperty().unbind();
            closeButton.accessibleTextProperty().unbind();
            header.visibleProperty().unbind();
            header.managedProperty().unbind();
            indicators.visibleProperty().unbind();
            indicators.managedProperty().unbind();
            previousButton.textProperty().unbind();
            nextButton.textProperty().unbind();
            accessibleTextProperty().unbind();
            nextText.dispose();
            headerShown.dispose();
            if (getParent() == null) {
                giveContentBack();
            } else {
                parentProperty().addListener(releasedContentListener);
            }
        }

        private void giveContentBack() {
            if (getParent() != null) {
                return;
            }
            parentProperty().removeListener(releasedContentListener);
            body.setContent(null);
        }

        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }

        @Override
        protected double computeMinWidth(double height) {
            return Math.max(MIN_STEP_WIDTH, super.computeMinWidth(height));
        }

        @Override
        protected double computeMaxWidth(double height) {
            return MAX_STEP_WIDTH;
        }

        // A scroll pane is asked for its height without a width, which a
        // wrapping text answers with one line; the body is measured at the
        // width it gets instead.
        @Override
        protected double computePrefHeight(double width) {
            double inner = (width < 0.0 ? prefWidth(-1) : width) - snappedLeftInset() - snappedRightInset();
            double height = 0.0;
            int shown = 0;
            for (Node child : getChildren()) {
                if (!child.isManaged()) {
                    continue;
                }
                height += child == body ? bodyHeight(inner) : boundedHeight(child, inner);
                shown++;
            }
            return snappedTopInset() + height + Math.max(0, shown - 1) * snapSpaceY(getSpacing())
                    + snappedBottomInset();
        }

        private double bodyHeight(double width) {
            Node content = body.getContent();
            double insets = body.snappedTopInset() + body.snappedBottomInset();
            if (content == null) {
                return insets;
            }
            double inner = Math.max(0.0, width - body.snappedLeftInset() - body.snappedRightInset());
            return insets + boundedHeight(content, inner);
        }

        private double boundedHeight(Node node, double width) {
            double w = node.getContentBias() == Orientation.HORIZONTAL ? width : -1.0;
            double min = node.minHeight(w);
            return snapSizeY(Math.max(min, Math.min(node.prefHeight(w), Math.max(min, node.maxHeight(w)))));
        }
    }
}
