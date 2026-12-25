package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.RXZoomPane.View;
import io.github.leewyatt.rxcontrols.RXZoomPane.WheelZoom;
import io.github.leewyatt.rxcontrols.internal.ZoomPaneAccess;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ZoomEvent;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Affine;

/** Displays the content at its natural size under a single viewport transform. */
public class RXZoomPaneSkin extends RXSkinBase<RXZoomPane> {

    private static final double SCROLL_UNITS_PER_STEP = 40;
    private static final double DETAIL_ZOOM = 2;

    private final Pane viewport = new Pane();
    private final Group contentWrapper = new Group();
    private final Rectangle clip = new Rectangle();
    private final Affine transform = new Affine();

    private final InvalidationListener skinListener = observable -> activate();
    private final InvalidationListener geometryListener = observable -> getSkinnable().requestLayout();
    private final WeakInvalidationListener weakGeometry = new WeakInvalidationListener(geometryListener);
    private final ChangeListener<Node> focusListener = (observable, old, target) -> reveal(target);
    private final WeakChangeListener<Node> weakFocus = new WeakChangeListener<>(focusListener);
    private Node content;
    private Scene scene;
    private boolean installed;
    private boolean pointerDown;
    private boolean panned;
    private MouseButton button;
    private Point2D previous;

    /**
     * Creates the skin. Content is attached only once the skin is installed.
     * @param control the zoom pane
     */
    public RXZoomPaneSkin(RXZoomPane control) {
        super(control);
        consumeMouseEvents(false);
        WeakInvalidationListener weak = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weak);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weak));
    }

    private void activate() {
        RXZoomPane pane = getSkinnable();
        if (installed || pane.getSkin() != this) {
            return;
        }
        installed = true;
        viewport.getStyleClass().add("viewport");
        viewport.setClip(clip);
        viewport.setPickOnBounds(true);
        contentWrapper.getStyleClass().add("content-wrapper");
        contentWrapper.getTransforms().add(transform);
        viewport.getChildren().add(contentWrapper);
        getChildren().add(viewport);

        // Compare by identity, as the pane does: a recomputed binding can return the same node.
        // A listener notified earlier may already have replaced this skin.
        disposer.registerListener(pane.contentProperty(), () -> {
            if (installed && getSkinnable().getContent() != content) {
                replaceContent();
            }
        });
        disposer.registerListener(pane.viewProperty(), this::render);
        disposer.registerListener(pane.sceneProperty(), this::observeScene);
        disposer.registerEventFilter(viewport, ScrollEvent.SCROLL, this::scroll);
        disposer.registerEventHandler(viewport, ZoomEvent.ZOOM, this::pinch);
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_PRESSED, this::press);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_PRESSED, this::primaryPress);
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_DRAGGED, this::middleDrag);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_DRAGGED, this::primaryDrag);
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_RELEASED, this::release);
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_CLICKED, event -> {
            if (panned) {
                event.consume();
            }
        });
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_CLICKED, this::doubleClick);
        disposer.registerEventHandler(pane, KeyEvent.KEY_PRESSED, this::keyPressed);
        observeScene();
        replaceContent();
    }

    private void replaceContent() {
        cancelDrag();
        detachContent();
        content = getSkinnable().getContent();
        if (content != null) {
            content.layoutBoundsProperty().addListener(weakGeometry);
            content.localToParentTransformProperty().addListener(weakGeometry);
            contentWrapper.getChildren().add(content);
        }
        render();
    }

    private void detachContent() {
        if (content != null) {
            content.layoutBoundsProperty().removeListener(weakGeometry);
            content.localToParentTransformProperty().removeListener(weakGeometry);
            content = null;
            contentWrapper.getChildren().clear();
        }
    }

    private void observeScene() {
        cancelDrag();
        if (scene != null) {
            scene.focusOwnerProperty().removeListener(weakFocus);
        }
        scene = getSkinnable().getScene();
        if (scene != null) {
            scene.focusOwnerProperty().addListener(weakFocus);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        if (installed) {
            installed = false;
            cancelDrag();
            if (scene != null) {
                scene.focusOwnerProperty().removeListener(weakFocus);
                scene = null;
            }
            detachContent();
            getChildren().remove(viewport);
            ZoomPaneAccess.measure(getSkinnable(), null, null);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double top, double right, double bottom, double left) {
        return left + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double top, double right, double bottom, double left) {
        return top + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double top, double right, double bottom, double left) {
        return left + 400 + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        return top + 300 + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        viewport.resizeRelocate(x, y, w, h);
        clip.setWidth(w);
        clip.setHeight(h);
        RXZoomPane pane = getSkinnable();
        Node item = content;
        if (item != null && item.isManaged()) {
            item.autosize();
        }
        if (installed && item == content) {
            Rectangle2D area = w > 0 && h > 0 ? new Rectangle2D(x, y, w, h) : null;
            ZoomPaneAccess.measure(pane, ZoomPaneAccess.bounds(pane, item), area);
        }
    }

    private void render() {
        View view = getSkinnable().getView();
        contentWrapper.setVisible(view != null);
        if (view == null) {
            cancelDrag();
            transform.setToIdentity();
            return;
        }
        double z = view.zoom();
        Point2D origin = view.toViewport(Point2D.ZERO);
        transform.setToTransform(z, 0, origin.getX(), 0, z, origin.getY());
    }

    // ==================== Zoom gestures ====================

    private void scroll(ScrollEvent event) {
        RXZoomPane pane = getSkinnable();
        View view = pane.getView();
        WheelZoom mode = pane.getWheelZoom();
        if (view == null || event.isDirect() || event.getDeltaY() == 0 || mode == WheelZoom.NEVER
                || (mode != WheelZoom.ALWAYS && !event.isShortcutDown())) {
            return;
        }
        event.consume();
        if (!event.isInertia()) {
            double factor = Math.pow(RXZoomPane.ZOOM_STEP, event.getDeltaY() / SCROLL_UNITS_PER_STEP);
            ZoomPaneAccess.zoomBy(pane, factor, viewport.sceneToLocal(event.getSceneX(), event.getSceneY()));
        }
    }

    private void pinch(ZoomEvent event) {
        RXZoomPane pane = getSkinnable();
        View view = pane.getView();
        if (view != null && !event.isDirect()) {
            event.consume();
            if (!event.isInertia()) {
                ZoomPaneAccess.zoomBy(pane, event.getZoomFactor(),
                        viewport.sceneToLocal(event.getSceneX(), event.getSceneY()));
            }
        }
    }

    private boolean background(MouseEvent event) {
        Object target = event.getTarget();
        return target == viewport || target == contentWrapper || content instanceof ImageView
                || content instanceof RXImageView || (target == content && content instanceof Pane);
    }

    private void doubleClick(MouseEvent event) {
        RXZoomPane pane = getSkinnable();
        View view = pane.getView();
        // Quick clicks are counted on and on: each pair alternates.
        if (view != null && event.getButton() == MouseButton.PRIMARY && event.getClickCount() % 2 == 0
                && event.isStillSincePress() && background(event)) {
            event.consume();
            if (view.fitting()) {
                pane.zoomTo(view.zoom() < 1 ? 1 : DETAIL_ZOOM, point(event));
            } else {
                pane.fitToViewport();
            }
        }
    }

    // ==================== Panning ====================

    private Point2D point(MouseEvent event) {
        return viewport.sceneToLocal(event.getSceneX(), event.getSceneY());
    }

    private void cancelDrag() {
        pointerDown = false;
        button = null;
        previous = null;
        panned = false;
    }

    private void press(MouseEvent event) {
        cancelDrag();
        pointerDown = true;
        if (event.getButton() == MouseButton.MIDDLE && !event.isSynthesized() && getSkinnable().getView() != null) {
            event.consume();
            button = MouseButton.MIDDLE;
            previous = point(event);
        }
    }

    private void primaryPress(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && !event.isSynthesized() && getSkinnable().getView() != null) {
            button = MouseButton.PRIMARY;
            previous = point(event);
            if (background(event)) {
                getSkinnable().requestFocus();
            }
        }
    }

    private void middleDrag(MouseEvent event) {
        if (button == MouseButton.MIDDLE) {
            drag(event);
        }
    }

    private void primaryDrag(MouseEvent event) {
        if (button == MouseButton.PRIMARY) {
            drag(event);
        }
    }

    private void drag(MouseEvent event) {
        if (event.isStillSincePress() && !panned) {
            return;
        }
        event.consume();
        Point2D current = point(event);
        Point2D delta = previous.subtract(current);
        previous = current;
        panned = true;
        RXZoomPane pane = getSkinnable();
        View view = pane.getView();
        pane.centerOn(view.center().add(delta.multiply(1 / view.zoom())));
    }

    private void release(MouseEvent event) {
        if (button == MouseButton.MIDDLE || panned) {
            event.consume();
        }
        // A click may follow release even after a long drag.
        pointerDown = false;
        button = null;
        previous = null;
    }

    // ==================== Keyboard and focus ====================

    private void keyPressed(KeyEvent event) {
        RXZoomPane pane = getSkinnable();
        if (event.getTarget() != pane || event.isAltDown() || event.isControlDown()
                || event.isMetaDown() || pane.getView() == null) {
            return;
        }
        switch (event.getCode()) {
            case PLUS, ADD, EQUALS -> pane.zoomIn();
            case MINUS, SUBTRACT -> pane.zoomOut();
            case DIGIT0, NUMPAD0 -> pane.fitToViewport();
            default -> {
                return;
            }
        }
        event.consume();
    }

    private void reveal(Node target) {
        View view = getSkinnable().getView();
        // A press can focus a partly visible button. Moving it under the
        // pointer before release would change which control gets the click.
        if (view == null || pointerDown || target == null || target == getSkinnable() || view.fitting()) {
            return;
        }
        Rectangle2D bounds = ZoomPaneAccess.bounds(getSkinnable(), target);
        if (bounds == null) {
            return;
        }
        Point2D start = view.toViewport(new Point2D(bounds.getMinX(), bounds.getMinY()));
        Point2D end = view.toViewport(new Point2D(bounds.getMaxX(), bounds.getMaxY()));
        double dx = correction(start.getX(), end.getX() - viewport.getWidth());
        double dy = correction(start.getY(), end.getY() - viewport.getHeight());
        if (dx != 0 || dy != 0) {
            getSkinnable().centerOn(view.center().add(dx / view.zoom(), dy / view.zoom()));
        }
    }

    private static double correction(double start, double end) {
        return RXMath.clamp(0, Math.min(start, end), Math.max(start, end));
    }
}
