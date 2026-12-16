package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXBackdrop;
import io.github.leewyatt.rxcontrols.RXDrawerPane;
import io.github.leewyatt.rxcontrols.RXDrawerPane.DrawerMode;
import io.github.leewyatt.rxcontrols.event.RXDrawerEvent;
import io.github.leewyatt.rxcontrols.internal.EscapeCloseSupport;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.event.ActionEvent;
import javafx.event.EventType;
import javafx.geometry.HPos;
import javafx.geometry.Side;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Skin for {@link RXDrawerPane}. Stacks a fill-the-area content layer under an
 * edge-attached drawer panel and slides the panel in and out with a translate
 * animation; a reversal midway resumes smoothly from the current position.
 */
public class RXDrawerPaneSkin extends RXSkinBase<RXDrawerPane> {

    /**
     * Default drawer thickness used when {@code prefDrawerWidth} /
     * {@code prefDrawerHeight} are not a finite positive value.
     */
    private static final double DEFAULT_DRAWER_THICKNESS = 320.0;

    private final StackPane contentPane = new StackPane();
    private final RXBackdrop backdrop = new RXBackdrop();
    private final StackPane drawerWrapper = new StackPane();
    private final Rectangle clipRect = new Rectangle();

    // Stopped and replaced rather than reused; every termination path converges on
    // finalizeOpen() / finalizeClose(). Because it is rebuilt repeatedly it is stopped
    // explicitly in disposeSkin() instead of being registered with the disposer. Layout
    // always writes the panel's open position, so the animation only tweens translate.
    private Timeline animation;
    private boolean initialized;
    // Guard lifecycle-event firing: SHOWN/HIDDEN fire only when a matching
    // SHOWING/HIDING transition is in flight, never on a redundant settle.
    private boolean openInFlight;
    private boolean closeInFlight;
    // The focus owner captured when a modal drawer opened, restored when it closes.
    private Node prevFocusOwner;
    // The main-axis drawer thickness from the last layout pass; the panel layout and
    // the closed-state translate both read it so off-screen parking always matches the
    // rendered panel size.
    private double drawerThickness = DEFAULT_DRAWER_THICKNESS;

    // PUSH expand ratio in [0, 1]: 0 = collapsed, 1 = fully open. Only PUSH tweens
    // it; its change relayouts so the content makes room (the PUSH cost).
    private final DoubleProperty progress = new SimpleDoubleProperty(this, "progress", 0.0) {
        @Override
        protected void invalidated() {
            getSkinnable().requestLayout();
        }
    };

    /**
     * Creates the skin, assembles the content and drawer layers, installs the clip,
     * and registers all listeners with the disposer.
     *
     * @param control the drawer pane this skin is attached to
     */
    public RXDrawerPaneSkin(RXDrawerPane control) {
        super(control);

        drawerWrapper.getStyleClass().add("drawer-wrapper");
        drawerWrapper.setPickOnBounds(false);

        // z-order: content (bottom) → backdrop (middle) → drawer (top).
        getChildren().setAll(contentPane, backdrop, drawerWrapper);
        updateContent();
        updateDrawerContent();
        applyDrawerWrapperRest(control.isShowing());
        applyBackdropRest(control.isShowing());

        control.setClip(clipRect);
        // A replacement skin may already have installed its own clip.
        disposer.registerDisposeTask(() -> {
            if (control.getClip() == clipRect) {
                control.setClip(null);
            }
        });

        // Keep Tab inside the drawer until the backdrop releases the content.
        disposer.registerEventFilter(control, KeyEvent.KEY_PRESSED, this::handleTabTrap);
        // A submit handler may call close() and then clear its form before returning.
        disposer.registerEventHandler(drawerWrapper, ActionEvent.ACTION, event -> retainClosingFocus());

        // Clicking the backdrop requests a close (it is pickable only while
        // open and modal, so the guard is belt-and-suspenders).
        disposer.registerEventHandler(backdrop, MouseEvent.MOUSE_CLICKED, event -> {
            if (control.isCloseOnBackdropClick() && backdropActive() && control.isShowing()) {
                control.close();
                event.consume();
            }
        });

        // ESC in the drawer requests a close once the focused control has no use for
        // it: an open drop-down closes and an edit is reverted first. ESC in the main
        // content is left to it; a modal drawer keeps the focus in the drawer anyway.
        EscapeCloseSupport escape = new EscapeCloseSupport(
                event -> control.isCloseOnEscape() && control.isShowing(), control::close);
        disposer.registerEventFilter(drawerWrapper, KeyEvent.KEY_PRESSED, escape.getFilter());
        disposer.registerEventHandler(drawerWrapper, KeyEvent.KEY_PRESSED, escape.getHandler());

        // A ChangeListener observes only committed value changes; vetoed or
        // redundant close requests leave showing unchanged and do not restart transitions.
        disposer.registerListener(control.showingProperty(),
                (obs, wasShowing, isShowing) -> handleShowingChanged(isShowing));
        disposer.registerListener(control.sideProperty(), this::onSideChanged);
        disposer.registerListener(control.drawerModeProperty(), this::onModeChanged);
        disposer.registerListener(control.contentProperty(), this::updateContent);
        disposer.registerListener(control.drawerContentProperty(), this::updateDrawerContent);
        disposer.registerListener(control.backdropVisibleProperty(), this::onBackdropChanged);
        // animated / animationDuration / animationInterpolator are intentionally NOT
        // observed: they are read at play time, so a change applies to the next
        // transition and never disturbs an in-flight slide.
        disposer.registerListener(control.prefDrawerWidthProperty(), this::onThicknessChanged);
        disposer.registerListener(control.prefDrawerHeightProperty(), this::onThicknessChanged);
        disposer.registerListener(control.sceneProperty(),
                (obs, oldScene, newScene) -> onSceneChanged(newScene));
    }

    // ==================== Slots ====================

    private void updateContent() {
        Node content = getSkinnable().getContent();
        if (content == null) {
            contentPane.getChildren().clear();
        } else {
            contentPane.getChildren().setAll(content);
        }
    }

    private void updateDrawerContent() {
        Scene scene = drawerWrapper.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        boolean hadFocus = isInside(owner, drawerWrapper);
        Node content = getSkinnable().getDrawerContent();
        if (content == null) {
            drawerWrapper.getChildren().clear();
        } else {
            drawerWrapper.getChildren().setAll(content);
        }
        if (hadFocus && trapsFocus() && scene.getFocusOwner() == owner && owner.getScene() != scene) {
            firstFocusTarget().requestFocus();
        }
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double contentX, double contentY,
                                  double contentWidth, double contentHeight) {
        boolean horizontal = isHorizontal();
        double newThickness = computeThickness(horizontal ? contentHeight : contentWidth);
        // A thickness change (drawerContent swapped or resized) must re-snap the resting
        // pose: otherwise a closed panel keeps its previous off-screen offset and shows a
        // sliver, and a later animated open starts half-exposed.
        boolean thicknessChanged = newThickness != drawerThickness;
        drawerThickness = newThickness;
        double drawerW = horizontal ? drawerThickness : contentWidth;
        double drawerH = horizontal ? contentHeight : drawerThickness;

        // The backdrop always fills; it is only visible while modal (see applyBackdropRest).
        layoutInArea(backdrop, contentX, contentY, contentWidth, contentHeight, 0, HPos.LEFT, VPos.TOP);

        if (isPush()) {
            layoutPush(contentX, contentY, contentWidth, contentHeight, drawerW, drawerH);
        } else {
            layoutOverlay(contentX, contentY, contentWidth, contentHeight, drawerW, drawerH);
        }

        if ((!initialized || thicknessChanged) && !isAnimationRunning()) {
            snapToShowing();
            initialized = true;
        }
        resetClip();
    }

    // OVERLAY: content fills, the panel rests at its open (edge-attached) position;
    // the closed state and the slide are expressed purely by translate.
    private void layoutOverlay(double contentX, double contentY, double contentWidth,
                               double contentHeight, double drawerW, double drawerH) {
        layoutInArea(contentPane, contentX, contentY, contentWidth, contentHeight, 0, HPos.LEFT, VPos.TOP);

        double areaX = contentX;
        double areaY = contentY;
        switch (sideOrDefault()) {
            case RIGHT -> areaX = contentX + contentWidth - drawerW;
            case BOTTOM -> areaY = contentY + contentHeight - drawerH;
            default -> {
                // LEFT / TOP attach at the content origin.
            }
        }
        layoutInArea(drawerWrapper, areaX, areaY, drawerW, drawerH, 0, HPos.LEFT, VPos.TOP);
    }

    // PUSH: the panel and the shrunken content are both positioned directly from
    // progress p — the panel does not translate.
    private void layoutPush(double contentX, double contentY, double contentWidth,
                            double contentHeight, double drawerW, double drawerH) {
        double p = progress.get();
        double cx = contentX;
        double cy = contentY;
        double cw = contentWidth;
        double ch = contentHeight;
        double dx = contentX;
        double dy = contentY;
        switch (sideOrDefault()) {
            case LEFT -> {
                cx = contentX + drawerW * p;
                cw = contentWidth - drawerW * p;
                dx = contentX + drawerW * (p - 1.0);
            }
            case RIGHT -> {
                cw = contentWidth - drawerW * p;
                dx = contentX + contentWidth - drawerW * p;
            }
            case TOP -> {
                cy = contentY + drawerH * p;
                ch = contentHeight - drawerH * p;
                dy = contentY + drawerH * (p - 1.0);
            }
            case BOTTOM -> {
                ch = contentHeight - drawerH * p;
                dy = contentY + contentHeight - drawerH * p;
            }
            default -> {
                // unreachable
            }
        }
        layoutInArea(contentPane, cx, cy, Math.max(0.0, cw), Math.max(0.0, ch), 0, HPos.LEFT, VPos.TOP);
        layoutInArea(drawerWrapper, dx, dy, drawerW, drawerH, 0, HPos.LEFT, VPos.TOP);
    }

    private void resetClip() {
        clipRect.setX(0);
        clipRect.setY(0);
        clipRect.setWidth(getSkinnable().getWidth());
        clipRect.setHeight(getSkinnable().getHeight());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        Node node = getSkinnable().getContent();
        double inner = (height == -1) ? -1 : Math.max(0, height - topInset - bottomInset);
        double cw = node == null ? 0 : node.prefWidth(inner);
        return leftInset + cw + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        Node node = getSkinnable().getContent();
        double inner = (width == -1) ? -1 : Math.max(0, width - leftInset - rightInset);
        double ch = node == null ? 0 : node.prefHeight(inner);
        return topInset + ch + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        Node node = getSkinnable().getContent();
        double inner = (height == -1) ? -1 : Math.max(0, height - topInset - bottomInset);
        double cw = node == null ? 0 : node.minWidth(inner);
        return leftInset + cw + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        Node node = getSkinnable().getContent();
        double inner = (width == -1) ? -1 : Math.max(0, width - leftInset - rightInset);
        double ch = node == null ? 0 : node.minHeight(inner);
        return topInset + ch + bottomInset;
    }

    // ==================== Open / Close animation ====================

    private void handleShowingChanged(boolean showing) {
        if (showing) {
            openInFlight = true;
            closeInFlight = false;
            applyDrawerWrapperRest(true);
            moveFocusIntoDrawer();
            fireLifecycle(RXDrawerEvent.SHOWING);
            playOpen();
        } else {
            closeInFlight = true;
            openInFlight = false;
            fireLifecycle(RXDrawerEvent.HIDING);
            playClose();
        }
    }

    private void fireLifecycle(EventType<RXDrawerEvent> type) {
        getSkinnable().fireEvent(new RXDrawerEvent(type, getSkinnable()));
    }

    private void playOpen() {
        stopAnimation();
        if (!animationsActive()) {
            finalizeOpen();
            return;
        }
        Interpolator interpolator = interpolatorOrDefault();
        List<KeyValue> keyValues = new ArrayList<>();
        if (isPush()) {
            keyValues.add(new KeyValue(progress, 1.0, interpolator));
        } else {
            keyValues.add(new KeyValue(axisTranslate(), 0.0, interpolator));
            playBackdropOpen();
        }
        Timeline timeline = playTimeline(keyValues, this::finalizeOpen);
        animation = timeline;
        timeline.play();
    }

    private void playClose() {
        stopAnimation();
        if (!animationsActive()) {
            finalizeClose();
            return;
        }
        Interpolator interpolator = interpolatorOrDefault();
        List<KeyValue> keyValues = new ArrayList<>();
        if (isPush()) {
            keyValues.add(new KeyValue(progress, 0.0, interpolator));
        } else {
            keyValues.add(new KeyValue(axisTranslate(), closedTranslate(), interpolator));
            playBackdropClose();
        }
        Timeline timeline = playTimeline(keyValues, this::finalizeClose);
        animation = timeline;
        timeline.play();
        retainClosingFocus();
    }

    private void retainClosingFocus() {
        if (closeInFlight && trapsFocus() && eligibleFocusOwner() == null) {
            drawerWrapper.requestFocus();
        }
    }

    private Timeline playTimeline(List<KeyValue> keyValues, Runnable onFinish) {
        Timeline timeline = new Timeline(new KeyFrame(getSkinnable().getAnimationDuration(),
                keyValues.toArray(new KeyValue[0])));
        timeline.setOnFinished(event -> {
            if (animation == timeline) {
                animation = null;
            }
            onFinish.run();
        });
        return timeline;
    }

    private void finalizeOpen() {
        if (isPush()) {
            // PUSH positions the panel from progress; keep translate neutral.
            drawerWrapper.setTranslateX(0.0);
            drawerWrapper.setTranslateY(0.0);
            progress.set(1.0);
        } else {
            drawerWrapper.setTranslateX(0.0);
            drawerWrapper.setTranslateY(0.0);
        }
        applyDrawerWrapperRest(true);
        settleOpenBackdrop();
        if (openInFlight) {
            openInFlight = false;
            fireLifecycle(RXDrawerEvent.SHOWN);
        }
    }

    private void finalizeClose() {
        if (isPush()) {
            drawerWrapper.setTranslateX(0.0);
            drawerWrapper.setTranslateY(0.0);
            progress.set(0.0);
        } else {
            double closed = closedTranslate();
            if (isHorizontal()) {
                drawerWrapper.setTranslateX(closed);
                drawerWrapper.setTranslateY(0.0);
            } else {
                drawerWrapper.setTranslateY(closed);
                drawerWrapper.setTranslateX(0.0);
            }
        }
        applyBackdropRest(false);
        boolean wasCloseInFlight = closeInFlight;
        if (wasCloseInFlight) {
            closeInFlight = false;
            restoreFocus();
        }
        applyDrawerWrapperRest(false);
        if (wasCloseInFlight) {
            fireLifecycle(RXDrawerEvent.HIDDEN);
        }
    }

    // ==================== Focus (a11y) ====================

    /**
     * Captures the current focus owner and moves focus into the drawer, only when
     * modal (a non-modal drawer leaves the page interactive and does not steal focus).
     */
    private void moveFocusIntoDrawer() {
        if (!backdropActive()) {
            return;
        }
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        // Reversing a close can leave focus inside the drawer with a return target already saved.
        Node owner = eligibleFocusOwner();
        if (!isInside(owner, drawerWrapper)) {
            prevFocusOwner = owner;
            firstFocusTarget().requestFocus();
        }
    }

    private void restoreFocus() {
        Node target = prevFocusOwner;
        prevFocusOwner = null;
        Scene scene = drawerWrapper.getScene();
        Node owner = eligibleFocusOwner();
        if (target != null && scene != null && target.getScene() == scene
                && (owner == null || isInside(owner, drawerWrapper))) {
            target.requestFocus();
        }
    }

    private Node eligibleFocusOwner() {
        Scene scene = drawerWrapper.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        if (owner == null || owner.getScene() != scene || owner.isDisabled()) {
            return null;
        }
        for (Node n = owner; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return null;
            }
        }
        return owner;
    }

    private static boolean isInside(Node node, Parent ancestor) {
        if (node == null || node.getScene() == null || node.getScene() != ancestor.getScene()) {
            return false;
        }
        Node root = node;
        while (root != ancestor && root.getParent() != null) {
            root = root.getParent();
        }
        // Only a SubScene root lacks a public link to its containing node.
        return root == ancestor || (root != node.getScene().getRoot() && containsSubScene(ancestor, root));
    }

    private static boolean containsSubScene(Parent parent, Node root) {
        for (Node child : parent.getChildrenUnmodifiable()) {
            if (child instanceof SubScene subScene) {
                if (subScene.getRoot() == root || containsSubScene(subScene.getRoot(), root)) {
                    return true;
                }
            } else if (child instanceof Parent branch && containsSubScene(branch, root)) {
                return true;
            }
        }
        return false;
    }

    private Node firstFocusTarget() {
        // Discovery order: first focusable in drawerContent → the panel. The panel is
        // not focus traversable (no extra Tab stop); requestFocus does not need that.
        Node inContent = firstFocusableIn(getSkinnable().getDrawerContent());
        if (inContent != null) {
            return inContent;
        }
        return drawerWrapper;
    }

    private static Node firstFocusableIn(Node root) {
        if (root == null || !root.isVisible() || root.isDisabled()) {
            return null;
        }
        if (root.isFocusTraversable()) {
            return root;
        }
        if (root instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Node found = firstFocusableIn(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void handleTabTrap(KeyEvent event) {
        if (event.getCode() != KeyCode.TAB || !trapsFocus()) {
            return;
        }
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        // Ctrl / Alt / Meta + Tab belong to the focused control (TabPane switches tabs). A text
        // input is the exception: JavaFX binds Ctrl+Tab there to focus traversal (a text area's
        // plain Tab inserts a tab character), so it is trapped like a plain Tab. The target, not
        // the focus owner, is checked: an editable ComboBox, DatePicker or Spinner forwards the
        // key to its editor as a copy targeted at the editor, which passes this filter too.
        boolean textInputTraversal = event.isControlDown() && !event.isAltDown() && !event.isMetaDown()
                && event.getTarget() instanceof TextInputControl;
        if ((event.isControlDown() || event.isAltDown() || event.isMetaDown()) && !textInputTraversal) {
            return;
        }
        List<Node> focusables = new ArrayList<>();
        for (Node child : drawerWrapper.getChildrenUnmodifiable()) {
            collectFocusable(child, focusables);
        }
        // Take over traversal entirely so focus can never leave the modal drawer.
        event.consume();
        if (focusables.isEmpty()) {
            return;
        }
        int index = focusables.indexOf(scene.getFocusOwner());
        int next;
        if (event.isShiftDown()) {
            next = index <= 0 ? focusables.size() - 1 : index - 1;
        } else {
            next = (index < 0 || index >= focusables.size() - 1) ? 0 : index + 1;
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
        // JavaFX traversal does not enter a Spinner: its editor is focus traversable when the
        // Spinner is editable, but hands focus straight back to the Spinner.
        if (node instanceof Spinner<?>) {
            return;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectFocusable(child, out);
            }
        }
    }

    private void snapToShowing() {
        boolean open = getSkinnable().isShowing();
        if (isPush()) {
            drawerWrapper.setTranslateX(0.0);
            drawerWrapper.setTranslateY(0.0);
            progress.set(open ? 1.0 : 0.0);
        } else {
            double target = open ? 0.0 : closedTranslate();
            if (isHorizontal()) {
                drawerWrapper.setTranslateX(target);
                drawerWrapper.setTranslateY(0.0);
            } else {
                drawerWrapper.setTranslateY(target);
                drawerWrapper.setTranslateX(0.0);
            }
        }
        applyBackdropRest(open);
        applyDrawerWrapperRest(open);
    }

    private DrawerMode drawerModeOrDefault() {
        DrawerMode mode = getSkinnable().getDrawerMode();
        return mode == null ? RXDrawerPane.DEFAULT_DRAWER_MODE : mode;
    }

    private boolean isPush() {
        return drawerModeOrDefault() == DrawerMode.PUSH;
    }

    /**
     * Whether the backdrop participates: only when overlaying with the pane
     * enabled. PUSH is never modal.
     */
    private boolean backdropActive() {
        return drawerModeOrDefault() == DrawerMode.OVERLAY && getSkinnable().isBackdropVisible();
    }

    /**
     * Settles the backdrop to its resting pose: opaque (its dim comes from the
     * {@code .rx-backdrop} CSS background colour) and pickable when open and active,
     * fully transparent and click-through otherwise.
     *
     * @param open whether the drawer rests open
     */
    private void applyBackdropRest(boolean open) {
        if (open && backdropActive()) {
            syncBackdropAnimationConfig();
            backdrop.show(false);
        } else {
            backdrop.hide(false);
        }
    }

    private void applyDrawerWrapperRest(boolean open) {
        drawerWrapper.setVisible(open);
        drawerWrapper.setMouseTransparent(!open);
    }

    private void playBackdropOpen() {
        syncBackdropAnimationConfig();
        if (backdropActive()) {
            backdrop.show();
        } else {
            backdrop.hide(false);
        }
    }

    private void playBackdropClose() {
        syncBackdropAnimationConfig();
        backdrop.hide();
    }

    private void syncBackdropAnimationConfig() {
        RXDrawerPane control = getSkinnable();
        Duration duration = control.getAnimationDuration();
        Interpolator interpolator = interpolatorOrDefault();
        backdrop.setFadeInDuration(duration);
        backdrop.setFadeOutDuration(duration);
        backdrop.setFadeInInterpolator(interpolator);
        backdrop.setFadeOutInterpolator(interpolator);
    }

    private boolean trapsFocus() {
        // While sliding in either direction, configuration changes wait for the slide to settle.
        return closeInFlight || isAnimationRunning() ? backdrop.isVisible() && !backdrop.isMouseTransparent()
                : getSkinnable().isShowing() && backdropActive();
    }

    private void settleOpenBackdrop() {
        boolean wasBlocking = backdrop.isVisible() && !backdrop.isMouseTransparent();
        applyBackdropRest(true);
        Scene scene = drawerWrapper.getScene();
        if (!wasBlocking && backdropActive() && scene != null) {
            Node owner = eligibleFocusOwner();
            if (owner == null || isInside(owner, contentPane)) {
                moveFocusIntoDrawer();
            }
        }
    }

    private void onBackdropChanged() {
        // A backdropVisible change re-settles the resting pose unless a transition
        // is in flight; finalizeOpen/finalizeClose will settle the latest state.
        if (!isAnimationRunning() && getSkinnable().isShowing()) {
            settleOpenBackdrop();
        }
    }

    private void stopAnimation() {
        if (animation != null) {
            animation.stop();
            animation = null;
        }
    }

    // ==================== Property reactions ====================

    private void onSideChanged() {
        // A side change retargets the axis; settle for the new axis.
        settleAndRelayout();
    }

    private void onModeChanged() {
        // A mode change switches the geometry channel (translate vs progress);
        // settle the current transition for the new mode and re-snap.
        settleAndRelayout();
    }

    // Stop any slide and settle the in-flight transition to its terminal — the
    // inFlight guard fires the matching SHOWN/HIDDEN at most once and is cleared, so
    // a later detach cannot fire a stale event. The listener runs after the property
    // updates, so finalize* already uses the new side/mode. Layout then re-snaps.
    private void settleAndRelayout() {
        stopAnimation();
        if (getSkinnable().isShowing()) {
            finalizeOpen();
        } else {
            finalizeClose();
        }
        initialized = false;
        getSkinnable().requestLayout();
    }

    private void onThicknessChanged() {
        // The closed-state offset depends on thickness; re-snap on next layout
        // unless an animation currently owns the transform.
        if (!isAnimationRunning()) {
            initialized = false;
            getSkinnable().requestLayout();
        }
    }

    private void onSceneChanged(Scene newScene) {
        if (newScene != null) {
            return;
        }
        stopAnimation();
        if (getSkinnable().isShowing()) {
            finalizeOpen();
        } else {
            finalizeClose();
        }
    }

    // ==================== Geometry helpers ====================

    private Side sideOrDefault() {
        Side current = getSkinnable().getSide();
        return current == null ? RXDrawerPane.DEFAULT_SIDE : current;
    }

    private boolean isHorizontal() {
        Side current = sideOrDefault();
        return current == Side.LEFT || current == Side.RIGHT;
    }

    // The main-axis panel thickness for the current side. An explicit
    // prefDrawer{Width,Height} wins; otherwise the drawerContent's preferred main-axis
    // size is used (DEFAULT_DRAWER_THICKNESS only when it has none). The result is then
    // bounded by the content's min/max exactly like JavaFX sizing, so the panel never
    // truncates below the content's min and never overshoots its max. crossExtent is the
    // panel's fixed cross-axis size (host height for LEFT/RIGHT, host width for TOP/BOTTOM).
    private double computeThickness(double crossExtent) {
        RXDrawerPane control = getSkinnable();
        boolean horizontal = isHorizontal();
        double appPref = horizontal ? control.getPrefDrawerWidth() : control.getPrefDrawerHeight();
        Node content = control.getDrawerContent();
        double contentMin = content == null ? 0.0
                : (horizontal ? content.minWidth(crossExtent) : content.minHeight(crossExtent));
        double contentPref = content == null ? 0.0
                : (horizontal ? content.prefWidth(crossExtent) : content.prefHeight(crossExtent));
        double contentMax = content == null ? 0.0
                : (horizontal ? content.maxWidth(crossExtent) : content.maxHeight(crossExtent));
        if (contentMax <= 0.0) {
            // 0 / unset / non-resizable content carries no meaningful upper bound.
            contentMax = Double.MAX_VALUE;
        }
        double pref = (Double.isFinite(appPref) && appPref > 0.0) ? appPref
                : (contentPref > 0.0 ? contentPref : DEFAULT_DRAWER_THICKNESS);
        return RXMath.clamp(pref, contentMin, contentMax);
    }

    private double closedTranslate() {
        Side current = sideOrDefault();
        double sign = (current == Side.LEFT || current == Side.TOP) ? -1.0 : 1.0;
        return sign * drawerThickness;
    }

    private DoubleProperty axisTranslate() {
        return isHorizontal() ? drawerWrapper.translateXProperty() : drawerWrapper.translateYProperty();
    }

    // ==================== Animation gating ====================

    private boolean animationsActive() {
        return getSkinnable().isAnimated()
                && getSkinnable().getScene() != null
                && isAnimationDurationPositive();
    }

    private boolean isAnimationDurationPositive() {
        Duration duration = getSkinnable().getAnimationDuration();
        return duration != null && !duration.isUnknown() && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO);
    }

    private boolean isAnimationRunning() {
        return animation != null && animation.getStatus() == Animation.Status.RUNNING;
    }

    private Interpolator interpolatorOrDefault() {
        Interpolator value = getSkinnable().getAnimationInterpolator();
        return value == null ? RXDrawerPane.DEFAULT_ANIMATION_INTERPOLATOR : value;
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        // The repeatedly-rebuilt animation field is stopped here explicitly rather
        // than via the disposer, which would hold a stale Timeline reference.
        stopAnimation();
        backdrop.hide(false);
        contentPane.getChildren().clear();
        drawerWrapper.getChildren().clear();
        // A replacement skin is constructed before this one is disposed and has
        // already added its nodes: remove only our own.
        getChildren().removeAll(contentPane, backdrop, drawerWrapper);
    }
}
