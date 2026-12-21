package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXZoomNavigator;
import io.github.leewyatt.rxcontrols.RXZoomNavigator.PreviewMode;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.RXZoomPane.View;
import io.github.leewyatt.rxcontrols.internal.ZoomPaneAccess;
import javafx.application.Platform;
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
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.HLineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.VLineTo;
import javafx.scene.transform.Affine;

import java.util.Objects;

/** Maps the live visible area onto an outline or a cached thumbnail. */
public class RXZoomNavigatorSkin extends RXSkinBase<RXZoomNavigator> {

    private static final double MAP_WIDTH = 180;
    private static final double MAP_HEIGHT = 120;
    private static final double MIN_HIT_SIZE = 12;
    private static final double MAX_PREVIEW_SIDE = 1024;
    private static final int ROUNDING_ULPS = 8;

    private final Pane container = new Pane();
    private final Region outline = new Region();
    private final ImageView preview = new ImageView();
    private final Path mask = new Path();
    private final Region frame = new Region();

    private final InvalidationListener skinListener = observable -> activate();
    private final InvalidationListener viewListener = observable -> updateView();
    private final InvalidationListener contentListener = observable -> followContent();
    private final WeakInvalidationListener weakView = new WeakInvalidationListener(viewListener);
    private final WeakInvalidationListener weakContent = new WeakInvalidationListener(contentListener);
    private RXZoomPane pane;
    private Node content;
    private boolean installed;
    private boolean captureRequested;
    private SnapshotParameters pending;
    private Rectangle2D sizedFor;
    private boolean resizePending;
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
        mask.getStyleClass().add("mask");
        mask.setFillRule(FillRule.EVEN_ODD);
        frame.getStyleClass().add("frame");
        container.getChildren().addAll(outline, preview, mask, frame);
        for (Node child : container.getChildren()) {
            child.setManaged(false);
            child.setMouseTransparent(true);
        }
        getChildren().add(container);
        // React to real changes only, comparing nodes by identity: a recomputed binding can
        // return the same value. A listener notified earlier may already have replaced this skin.
        disposer.registerListener(nav.zoomPaneProperty(), () -> {
            if (installed && getSkinnable().getZoomPane() != pane) {
                connect();
            }
        });
        disposer.registerListener(nav.previewModeProperty(), (observable, old, value) -> {
            if (installed) {
                resetPreview();
            }
        });
        disposer.registerListener(nav.sceneProperty(), () -> previous = null);
        // Either preferred size determines the other, and the region caches both.
        disposer.registerListener(nav.prefWidthProperty(), nav::requestLayout);
        disposer.registerListener(nav.prefHeightProperty(), nav::requestLayout);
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
            content = pane.getContent();
        }
        resetPreview();
    }

    private void followContent() {
        Node value = pane == null ? null : pane.getContent();
        if (value != content) {
            content = value;
            resetPreview();
        }
    }

    private void disconnect() {
        if (pane != null) {
            pane.viewProperty().removeListener(weakView);
            pane.contentProperty().removeListener(weakContent);
            pane = null;
            content = null;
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
        Rectangle2D full = contentBounds();
        double insets = left + container.snappedLeftInset() + container.snappedRightInset() + right;
        if (full == null) {
            return insets + MAP_WIDTH;
        }
        double fixed = getSkinnable().getPrefHeight();
        double mapHeight = fixed < 0 ? MAP_HEIGHT
                : fixed - top - container.snappedTopInset() - container.snappedBottomInset() - bottom;
        double mapWidth = Math.max(0, mapHeight) * full.getWidth() / full.getHeight();
        return insets + (fixed < 0 ? Math.min(MAP_WIDTH, mapWidth) : mapWidth);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        Rectangle2D full = contentBounds();
        double insets = top + container.snappedTopInset() + container.snappedBottomInset() + bottom;
        if (full == null) {
            return insets + MAP_HEIGHT;
        }
        double pref = getSkinnable().prefWidth(-1);
        // Some parents round the preferred width up to a whole pixel first. For a tall
        // map that fraction would add many pixels to the height.
        boolean rounded = width > pref && width < pref + 1;
        double mapWidth = (width < 0 || rounded ? pref : width)
                - left - container.snappedLeftInset() - container.snappedRightInset() - right;
        return insets + Math.max(0, mapWidth) * full.getHeight() / full.getWidth();
    }

    private Rectangle2D contentBounds() {
        return pane == null ? null : ZoomPaneAccess.bounds(pane, pane.getContent());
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
        // The thumbnail is taken at the size of the map, so wait until that is final.
        if (captureRequested && !resizePending && container.isVisible()) {
            capture();
        }
    }

    private void updateView() {
        View view = pane == null ? null : pane.getView();
        Rectangle2D full = view == null ? null : view.contentBounds();
        if (!Objects.equals(full, sizedFor)) {
            sizedFor = full;
            resizePending = true;
            // The pane measures its content during layout, when a common parent has already
            // sized this control and ignores further requests. Ask again once that pass is over.
            Platform.runLater(() -> {
                resizePending = false;
                if (installed) {
                    getSkinnable().requestLayout();
                }
            });
        }
        draw();
        if (captureRequested && container.isVisible()) {
            getSkinnable().requestLayout();
        }
    }

    private void draw() {
        View view = pane == null ? null : pane.getView();
        double left = container.snappedLeftInset();
        double top = container.snappedTopInset();
        double width = container.getWidth() - left - container.snappedRightInset();
        double height = container.getHeight() - top - container.snappedBottomInset();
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
        double x = left + (width - w) / 2;
        double y = top + (height - h) / 2;
        if (previous != null && (k != scale || !full.equals(grabbed.contentBounds())
                || !view.viewportBounds().equals(grabbed.viewportBounds()))) {
            previous = null;
        }
        scale = k;
        outline.resizeRelocate(x, y, w, h);
        preview.setFitWidth(w);
        preview.setFitHeight(h);
        preview.relocate(x, y);
        double frameX = x + (visible.getMinX() - full.getMinX()) * k;
        double frameY = y + (visible.getMinY() - full.getMinY()) * k;
        double frameW = visible.getWidth() * k;
        double frameH = visible.getHeight() * k;
        frame.resizeRelocate(frameX, frameY, frameW, frameH);
        mask.getElements().setAll(
                new MoveTo(x, y), new HLineTo(x + w), new VLineTo(y + h), new HLineTo(x), new ClosePath(),
                new MoveTo(frameX, frameY), new HLineTo(frameX + frameW), new VLineTo(frameY + frameH),
                new HLineTo(frameX), new ClosePath());
        boolean partial = !showsAll(view);
        frame.setVisible(partial);
        mask.setVisible(partial);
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
        captureRequested = getSkinnable().getPreviewMode() != PreviewMode.OUTLINE;
        getSkinnable().requestLayout();
        updateView();
    }

    /** Requests a new snapshot on the next usable layout in snapshot mode. */
    public void refreshPreview() {
        if (installed && getSkinnable().getPreviewMode() != PreviewMode.OUTLINE) {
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
        if (showsAll(view)) {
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

    // Compare extents, not origins: the visible origin is recomputed from the center and
    // rarely matches a fractional content origin exactly. At fit, rounding can also leave
    // the visible extent a unit short of the content.
    private static boolean showsAll(View view) {
        Rectangle2D full = view.contentBounds();
        Rectangle2D visible = view.visibleBounds();
        return covers(visible.getWidth(), full.getWidth()) && covers(visible.getHeight(), full.getHeight());
    }

    private static boolean covers(double extent, double size) {
        return size - extent <= ROUNDING_ULPS * Math.ulp(size);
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
