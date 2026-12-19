package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXZoomNavigator;
import io.github.leewyatt.rxcontrols.RXZoomNavigator.PreviewMode;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.RXZoomPane.View;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.transform.Affine;

/** Maps the live visible area onto an outline or a cached thumbnail. */
public class RXZoomNavigatorSkin extends RXSkinBase<RXZoomNavigator> {

    private static final double MIN_HIT_SIZE = 12;
    private static final double MAX_PREVIEW_SIDE = 1024;

    private final Pane container = new Pane();
    private final Region outline = new Region();
    private final ImageView preview = new ImageView();
    private final Region frame = new Region();

    private final InvalidationListener skinListener = observable -> activate();
    private final InvalidationListener viewListener = observable -> updateView();
    private final InvalidationListener contentListener = observable -> resetPreview();
    private final WeakInvalidationListener weakView = new WeakInvalidationListener(viewListener);
    private final WeakInvalidationListener weakContent = new WeakInvalidationListener(contentListener);
    private RXZoomPane pane;
    private boolean installed;
    private boolean captureRequested;
    private SnapshotParameters pending;
    private Rectangle2D previewBounds;
    private View grabbed;
    private Point2D previous;
    private double scale;

    /**
     * Creates a skin that starts observing the pane when installed.
     * @param control the navigator
     */
    public RXZoomNavigatorSkin(RXZoomNavigator control) {
        super(control);
        consumeMouseEvents(false);
        WeakInvalidationListener weak = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weak);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weak));
    }

    private void activate() {
        RXZoomNavigator nav = getSkinnable();
        if (installed || nav.getSkin() != this) {
            return;
        }
        installed = true;
        container.getStyleClass().add("container");
        outline.getStyleClass().add("outline");
        preview.getStyleClass().add("preview");
        frame.getStyleClass().add("frame");
        container.getChildren().addAll(outline, preview, frame);
        for (Node child : container.getChildren()) {
            child.setManaged(false);
            child.setMouseTransparent(true);
        }
        getChildren().add(container);
        disposer.registerListener(nav.zoomPaneProperty(), this::connect);
        disposer.registerListener(nav.previewModeProperty(), this::resetPreview);
        disposer.registerListener(nav.sceneProperty(), () -> previous = null);
        disposer.registerEventHandler(container, MouseEvent.MOUSE_PRESSED, this::press);
        disposer.registerEventHandler(container, MouseEvent.MOUSE_DRAGGED, this::drag);
        disposer.registerEventHandler(container, MouseEvent.MOUSE_RELEASED, event -> previous = null);
        connect();
    }

    private void connect() {
        disconnect();
        pane = getSkinnable().getZoomPane();
        if (pane != null) {
            pane.viewProperty().addListener(weakView);
            pane.contentProperty().addListener(weakContent);
        }
        resetPreview();
    }

    private void disconnect() {
        if (pane != null) {
            pane.viewProperty().removeListener(weakView);
            pane.contentProperty().removeListener(weakContent);
            pane = null;
        }
        previous = null;
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        if (installed) {
            installed = false;
            disconnect();
            clearPreview();
            getChildren().remove(container);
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
        return left + 180 + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        return top + 120 + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        container.resizeRelocate(x, y, w, h);
        if (captureRequested && pane != null && pane.isNeedsLayout()) {
            // A navigator before the pane can otherwise freeze the previous
            // image dimensions into the one-shot snapshot parameters.
            pane.layout();
            if (!installed) {
                return;
            }
        }
        draw();
        if (captureRequested && container.isVisible()) {
            capture();
        }
    }

    private void updateView() {
        draw();
        if (captureRequested && container.isVisible()) {
            getSkinnable().requestLayout();
        }
    }

    private void draw() {
        View view = pane == null ? null : pane.getView();
        double width = container.getWidth();
        double height = container.getHeight();
        if (view == null || width <= 0 || height <= 0) {
            container.setVisible(false);
            previous = null;
            return;
        }
        container.setVisible(true);
        Rectangle2D full = view.contentBounds();
        Rectangle2D visible = view.visibleBounds();
        double k = Math.min(width / full.getWidth(), height / full.getHeight());
        double w = k * full.getWidth();
        double h = k * full.getHeight();
        double x = (width - w) / 2;
        double y = (height - h) / 2;
        if (previous != null && (k != scale || !full.equals(grabbed.contentBounds())
                || !view.viewportBounds().equals(grabbed.viewportBounds()))) {
            previous = null;
        }
        scale = k;
        outline.resizeRelocate(x, y, w, h);
        preview.setFitWidth(w);
        preview.setFitHeight(h);
        preview.relocate(x, y);
        frame.resizeRelocate(x + (visible.getMinX() - full.getMinX()) * k,
                y + (visible.getMinY() - full.getMinY()) * k,
                visible.getWidth() * k, visible.getHeight() * k);
        if (previewBounds != null && !previewBounds.equals(full)) {
            clearPreview();
        }
    }

    // ==================== Preview ====================

    private void clearPreview() {
        pending = null;
        previewBounds = null;
        preview.setImage(null);
        preview.setViewport(null);
    }

    private void resetPreview() {
        clearPreview();
        captureRequested = getSkinnable().getPreviewMode() == PreviewMode.SNAPSHOT;
        updateView();
    }

    /** Requests a new snapshot on the next usable layout in snapshot mode. */
    public void refreshPreview() {
        if (installed && getSkinnable().getPreviewMode() == PreviewMode.SNAPSHOT) {
            pending = null;
            captureRequested = true;
            getSkinnable().requestLayout();
        }
    }

    private void capture() {
        captureRequested = false;
        Rectangle2D full = pane.getView().contentBounds();
        double k = Math.min(scale, MAX_PREVIEW_SIDE / Math.max(full.getWidth(), full.getHeight()));
        double w = k * full.getWidth();
        double h = k * full.getHeight();
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        params.setTransform(new Affine(k, 0, -k * full.getMinX(), 0, k, -k * full.getMinY()));
        params.setViewport(new Rectangle2D(0, 0, Math.ceil(w), Math.ceil(h)));
        previewBounds = full;
        pending = params;
        // Snapshot the content itself, outside the ancestor's zoom and clip.
        // Deferred snapshots cannot be cancelled on a mode or content change.
        pane.getContent().snapshot(result -> {
            if (pending == params) {
                pending = null;
                preview.setViewport(new Rectangle2D(0, 0, w, h));
                preview.setImage(result.getImage());
            }
            return null;
        }, params, null);
    }

    // ==================== Navigation ====================

    private void press(MouseEvent event) {
        previous = null;
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        double x = event.getX() - outline.getLayoutX();
        double y = event.getY() - outline.getLayoutY();
        if (x < 0 || x > outline.getWidth() || y < 0 || y > outline.getHeight()) {
            return;
        }
        event.consume();
        View view = pane.getView();
        if (view.visibleBounds().equals(view.contentBounds())) {
            return;
        }
        if (hits(event.getX(), frame.getLayoutX(), frame.getWidth())
                && hits(event.getY(), frame.getLayoutY(), frame.getHeight())) {
            grabbed = view;
            previous = new Point2D(event.getX(), event.getY());
        } else {
            pane.centerOn(new Point2D(view.contentBounds().getMinX() + x / scale,
                    view.contentBounds().getMinY() + y / scale));
        }
    }

    private static boolean hits(double value, double start, double size) {
        return Math.abs(value - start - size / 2) <= Math.max(MIN_HIT_SIZE, size) / 2;
    }

    private void drag(MouseEvent event) {
        if (previous == null) {
            return;
        }
        event.consume();
        Point2D point = new Point2D(event.getX(), event.getY());
        Point2D delta = point.subtract(previous).multiply(1 / scale);
        previous = point;
        pane.centerOn(pane.getView().center().add(delta));
    }
}
