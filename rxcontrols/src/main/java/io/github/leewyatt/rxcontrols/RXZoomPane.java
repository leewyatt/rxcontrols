package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.ZoomPaneAccess;
import io.github.leewyatt.rxcontrols.skins.RXZoomPaneSkin;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.DefaultProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;

/**
 * A clipped, pannable view of a single finite two-dimensional node. Its
 * content keeps its natural layout size. At 100% one content unit occupies
 * one viewport unit, independent of image decoding and display scale.
 *
 * <p>The initial view fits the entire content without enlarging it, unless
 * {@link #initialZoomProperty() initialZoom} sets a magnification. Drag the
 * background to pan, or use the middle button over an interactive child.
 * Double-click the background or a picture to alternate between detail and
 * fit. Use the platform shortcut with the wheel to zoom around the pointer.
 * With the pane focused, plus, minus and zero zoom in, zoom out and fit.
 * Zooming out may continue to a quarter of the fit scale, with the content
 * centered. Steps and gestures pause at fit on the way, in either direction.
 * A child that handles its own drag should consume its press and drag events.
 *
 * <p>Commands operate synchronously on the FX thread. Until a layout has
 * produced a view, only the intent to fit is remembered. Commands targeting
 * nodes require laid-out descendants with a nonempty two-dimensional extent.
 * They do not move keyboard focus, cross a SubScene or scroll through a
 * nested ScrollPane or zoom pane. Position the nested viewport itself instead.
 *
 * @see RXZoomNavigator
 */
@DefaultProperty("content")
public class RXZoomPane extends Control {

    /** The factor for one discrete zoom step. */
    public static final double ZOOM_STEP = 1.25;

    private static final String DEFAULT_STYLE_CLASS = "rx-zoom-pane";
    private static final double DEFAULT_MAX_ZOOM = 8;
    // Relative to fit: a fixed floor would leave no room below fit on a huge canvas.
    private static final double MIN_ZOOM_TO_FIT = 0.25;
    private static final double TARGET_MARGIN = 24;
    private static final int FIT_ROUNDING_ULPS = 8;

    static {
        ZoomPaneAccess.install(new ZoomPaneAccess.Bridge() {
            @Override
            public void measure(RXZoomPane pane, Rectangle2D content, Rectangle2D viewport) {
                pane.measure(content, viewport);
            }

            @Override
            public void zoomBy(RXZoomPane pane, double factor, Point2D anchor) {
                pane.zoomBy(factor, anchor);
            }
        });
    }

    /** Determines which indirect vertical scroll events zoom the content. */
    public enum WheelZoom {
        /** Require the platform shortcut modifier, leaving ordinary scrolling to the page. */
        SHORTCUT,
        /** Zoom even without a modifier, including over nested controls. */
        ALWAYS,
        /** Leave scrolling to other controls. */
        NEVER
    }

    /**
     * One consistent snapshot of the displayed geometry. Content coordinates
     * include the content node's own transforms and may have a negative origin.
     * Point conversions use the top left of the usable viewport as (0, 0).
     *
     * @param contentBounds the full content in its unscaled parent coordinates
     * @param viewportBounds the usable rectangle in the pane's local coordinates
     * @param zoom the displayed magnification
     * @param maxZoom the highest magnification available, never below fit
     * @param center the content point at the center of the viewport
     * @param fitting whether the view continues to fit on resize
     */
    public record View(Rectangle2D contentBounds, Rectangle2D viewportBounds,
                       double zoom, double maxZoom, Point2D center, boolean fitting) {

        /**
         * Returns the magnification that shows the entire content.
         * @return the fit scale, capped at one
         */
        public double fitZoom() {
            return fitScale(contentBounds, viewportBounds);
        }

        /**
         * Returns the lowest magnification for these dimensions.
         * @return a quarter of the fit scale
         */
        public double minZoom() {
            return fitZoom() * MIN_ZOOM_TO_FIT;
        }

        /**
         * Returns the visible portion of the content, excluding margins.
         * @return the visible rectangle in content coordinates
         */
        public Rectangle2D visibleBounds() {
            double w = Math.min(contentBounds.getWidth(), viewportBounds.getWidth() / zoom);
            double h = Math.min(contentBounds.getHeight(), viewportBounds.getHeight() / zoom);
            return new Rectangle2D(center.getX() - w / 2, center.getY() - h / 2, w, h);
        }

        /**
         * Converts a content point without clipping it to the viewport.
         * @param point the content point
         * @return the point relative to the viewport origin
         */
        public Point2D toViewport(Point2D point) {
            return point.subtract(center).multiply(zoom)
                    .add(viewportBounds.getWidth() / 2, viewportBounds.getHeight() / 2);
        }

        /**
         * Converts a viewport point, including points in the margins.
         * @param point the point relative to the viewport origin
         * @return the point in content coordinates
         */
        public Point2D toContent(Point2D point) {
            return point.subtract(viewportBounds.getWidth() / 2, viewportBounds.getHeight() / 2)
                    .multiply(1 / zoom).add(center);
        }
    }

    // ==================== Constructors ====================

    /** Creates an empty zoom pane. */
    public RXZoomPane() {
        this(null);
    }

    /**
     * Creates a zoom pane with the given content.
     * @param content the content, or null
     */
    public RXZoomPane(Node content) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setContent(content);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content") {
        private Node current;

        @Override
        protected void invalidated() {
            // A binding may be recomputed and still return the same node.
            Node value = get();
            if (value != current) {
                current = value;
                retained = null;
                opening = true;
                view.set(null);
                requestLayout();
            }
        }
    };

    /**
     * The single content node, initially null. Give the pane exclusive use of
     * the node. Its layout bounds, including its own transforms, define the
     * navigable area. Replacing the node resets the view to the initial zoom.
     * For a new picture in the same image view, call {@link #fitToViewport()}
     * as needed.
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the current content.
     * @return the content, or null
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Replaces the content.
     * @param value the new content, or null to clear
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Wheel zoom ====================

    private final ObjectProperty<WheelZoom> wheelZoom =
            new SimpleObjectProperty<>(this, "wheelZoom", WheelZoom.SHORTCUT);

    /**
     * Controls wheel zoom independently of pinch gestures. The default and
     * the effective value for null are {@link WheelZoom#SHORTCUT}.
     * @return the wheel zoom property
     */
    public final ObjectProperty<WheelZoom> wheelZoomProperty() {
        return wheelZoom;
    }

    /**
     * Returns the configured wheel policy.
     * @return the policy, possibly null
     */
    public final WheelZoom getWheelZoom() {
        return wheelZoom.get();
    }

    /**
     * Sets the wheel policy.
     * @param value the policy, or null for the default
     */
    public final void setWheelZoom(WheelZoom value) {
        wheelZoom.set(value);
    }

    // ==================== Max zoom ====================

    private final DoubleProperty maxZoom = new SimpleDoubleProperty(this, "maxZoom", DEFAULT_MAX_ZOOM) {
        @Override
        protected void invalidated() {
            View v = getView();
            if (v != null) {
                measure(v.contentBounds(), v.viewportBounds());
            }
        }
    };

    /**
     * The highest magnification relative to natural size, initially 8. A lower
     * value reduces the current magnification if necessary. Showing the entire
     * content always remains possible, even when that needs a higher value.
     * A nonpositive or nonfinite value selects the default.
     * @return the maximum zoom property
     */
    public final DoubleProperty maxZoomProperty() {
        return maxZoom;
    }

    /**
     * Returns the configured maximum. {@link View#maxZoom()} is the effective one.
     * @return the maximum magnification
     */
    public final double getMaxZoom() {
        return maxZoom.get();
    }

    /**
     * Sets the maximum magnification.
     * @param value the maximum relative to natural size
     */
    public final void setMaxZoom(double value) {
        maxZoom.set(value);
    }

    private double maxZoomOrDefault() {
        double value = getMaxZoom();
        return Double.isFinite(value) && value > 0 ? value : DEFAULT_MAX_ZOOM;
    }

    // ==================== Initial zoom ====================

    private final DoubleProperty initialZoom = new SimpleDoubleProperty(this, "initialZoom");

    /**
     * The magnification at which each new content node opens, relative to
     * natural size, initially 0 to fit. The first view clamps the value between
     * a quarter of the fit scale and the maximum, centering the content; a value
     * at the fit scale continues to fit. Zero, negative and nonfinite values open
     * at fit. A change applies to the next content node, not the current view.
     * @return the initial zoom property
     */
    public final DoubleProperty initialZoomProperty() {
        return initialZoom;
    }

    /**
     * Returns the configured initial magnification.
     * @return the initial zoom, nonpositive for fit
     */
    public final double getInitialZoom() {
        return initialZoom.get();
    }

    /**
     * Sets the magnification for new content.
     * @param value the zoom relative to natural size, or 0 to fit
     */
    public final void setInitialZoom(double value) {
        initialZoom.set(value);
    }

    // ==================== View ====================

    private final ReadOnlyObjectWrapper<View> view = new ReadOnlyObjectWrapper<>(this, "view");

    /**
     * Observable geometry for toolbars, overlays and navigation. The value is
     * null while either the content or the viewport has no usable extent.
     * @return the read-only view property
     */
    public final ReadOnlyObjectProperty<View> viewProperty() {
        return view.getReadOnlyProperty();
    }

    /**
     * Returns the displayed geometry.
     * @return the current view, or null
     */
    public final View getView() {
        return view.get();
    }

    // Preserve the last manual position across zero-size layouts and skin changes.
    private View retained;
    // Whether the current content, not shown yet, opens at the initial zoom rather than fit.
    private boolean opening = true;

    // ==================== Navigation ====================

    /**
     * Fits all content and continues to fit it as the viewport changes. Before
     * the current content is first shown, this takes precedence over the initial zoom.
     */
    public final void fitToViewport() {
        retained = null;
        opening = false;
        View current = getView();
        if (current != null) {
            fit(current.contentBounds(), current.viewportBounds());
        }
    }

    /**
     * Magnifies by a factor of 1.25 around the viewport center. A step that
     * would pass the fit scale stops there.
     */
    public final void zoomIn() {
        zoomBy(ZOOM_STEP, null);
    }

    /**
     * Divides the current magnification by 1.25 around the viewport center.
     * A step that would pass the fit scale stops there.
     */
    public final void zoomOut() {
        zoomBy(1 / ZOOM_STEP, null);
    }

    private void zoomBy(double factor, Point2D anchor) {
        View v = getView();
        if (v != null) {
            double fit = v.fitZoom();
            double target = v.zoom() * factor;
            boolean passesFit = (v.zoom() - fit) * (target - fit) < 0;
            changeZoom(passesFit ? fit : target, anchor);
        }
    }

    /**
     * Zooms around the viewport center, between the limits of the current
     * {@link View}. The fit scale itself restores continuous fit.
     * @param zoom the absolute magnification, ignored if nonpositive or nonfinite
     */
    public final void zoomTo(double zoom) {
        changeZoom(zoom, null);
    }

    /**
     * Zooms around a viewport point, subject to centering and edge constraints.
     * Anchors in the margins use the viewport center.
     * @param zoom the absolute magnification, ignored if nonpositive or nonfinite
     * @param anchor the point relative to the inner viewport origin
     */
    public final void zoomTo(double zoom, Point2D anchor) {
        if (finite(anchor)) {
            changeZoom(zoom, anchor);
        }
    }

    private void changeZoom(double zoom, Point2D anchor) {
        View v = getView();
        if (v == null || !Double.isFinite(zoom) || zoom <= 0) {
            return;
        }
        double z = RXMath.clamp(zoom, v.minZoom(), v.maxZoom());
        if (atFit(z, v.fitZoom())) {
            fitToViewport();
            return;
        }
        Point2D center = v.center();
        if (anchor != null) {
            Point2D point = v.toContent(anchor);
            if (v.contentBounds().contains(point)) {
                center = point.add(center.subtract(point).multiply(v.zoom() / z));
            }
        }
        display(v.contentBounds(), v.viewportBounds(), z, center, false);
    }

    /**
     * Centers a content point at the current magnification, subject to the edges.
     * @param point the point in unscaled content coordinates
     */
    public final void centerOn(Point2D point) {
        View v = getView();
        if (v != null && finite(point)) {
            display(v.contentBounds(), v.viewportBounds(), v.zoom(), point, v.fitting());
        }
    }

    /**
     * Centers a laid-out node without changing magnification.
     * @param target a node in the content, ignored if unavailable
     */
    public final void centerOn(Node target) {
        Rectangle2D bounds = ZoomPaneAccess.bounds(this, target);
        if (bounds != null) {
            centerOn(midpoint(bounds));
        }
    }

    /**
     * Fits a laid-out node with a preferred margin of 24 viewport units on
     * each side. The magnification and content edges take precedence.
     * @param target a node in the content, ignored if unavailable
     */
    public final void zoomTo(Node target) {
        View v = getView();
        if (v == null) {
            return;
        }
        Rectangle2D bounds = ZoomPaneAccess.bounds(this, target);
        if (bounds == null) {
            return;
        }
        Rectangle2D area = v.viewportBounds();
        double z = Math.min(v.maxZoom(), Math.min((area.getWidth() - 2 * TARGET_MARGIN) / bounds.getWidth(),
                (area.getHeight() - 2 * TARGET_MARGIN) / bounds.getHeight()));
        if (z <= v.fitZoom()) {
            fitToViewport();
        } else {
            display(v.contentBounds(), area, z, midpoint(bounds), false);
        }
    }

    // ==================== Geometry ====================

    private void measure(Rectangle2D bounds, Rectangle2D area) {
        if (bounds == null || area == null) {
            view.set(null);
        } else if (retained == null && opening) {
            open(bounds, area);
        } else if (retained == null || retained.fitting()) {
            fit(bounds, area);
        } else {
            display(bounds, area, retained.zoom(), retained.center(), false);
        }
    }

    private void open(Rectangle2D bounds, Rectangle2D area) {
        double zoom = getInitialZoom();
        double fit = fitScale(bounds, area);
        double z = Double.isFinite(zoom) && zoom > 0
                ? RXMath.clamp(zoom, fit * MIN_ZOOM_TO_FIT, Math.max(fit, maxZoomOrDefault())) : fit;
        if (atFit(z, fit)) {
            fit(bounds, area);
        } else {
            display(bounds, area, z, midpoint(bounds), false);
        }
    }

    private void fit(Rectangle2D bounds, Rectangle2D area) {
        display(bounds, area, fitScale(bounds, area), midpoint(bounds), true);
    }

    private void display(Rectangle2D bounds, Rectangle2D area, double zoom, Point2D center, boolean fitting) {
        double fit = fitScale(bounds, area);
        double max = Math.max(fit, maxZoomOrDefault());
        double z = RXMath.clamp(zoom, fit * MIN_ZOOM_TO_FIT, max);
        double x = constrain(center.getX(), bounds.getMinX(), bounds.getWidth(), area.getWidth() / z);
        double y = constrain(center.getY(), bounds.getMinY(), bounds.getHeight(), area.getHeight() / z);
        View next = new View(bounds, area, z, max, new Point2D(x, y), fitting);
        if (!next.equals(getView())) {
            retained = next;
            view.set(next);
        }
    }

    private static double constrain(double center, double start, double size, double extent) {
        if (extent >= size) {
            return start + size / 2;
        }
        return RXMath.clamp(center, start + extent / 2, start + size - extent / 2);
    }

    // Reversing a series of zoom steps can end a few rounding units away from fit.
    private static boolean atFit(double zoom, double fit) {
        return Math.abs(zoom - fit) <= FIT_ROUNDING_ULPS * Math.ulp(fit);
    }

    private static double fitScale(Rectangle2D bounds, Rectangle2D area) {
        return Math.min(1, Math.min(area.getWidth() / bounds.getWidth(), area.getHeight() / bounds.getHeight()));
    }

    private static Point2D midpoint(Rectangle2D b) {
        return new Point2D(b.getMinX() + b.getWidth() / 2, b.getMinY() + b.getHeight() / 2);
    }

    private static boolean finite(Point2D point) {
        return point != null && Double.isFinite(point.getX()) && Double.isFinite(point.getY());
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXZoomPaneSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }
}
