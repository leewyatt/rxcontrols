package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.ZoomPaneAccess;
import io.github.leewyatt.rxcontrols.skins.RXZoomPaneSkin;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.DefaultProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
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
 * <p>The initial view fits the entire content without enlarging it. Drag the
 * background to pan, or use the middle button over an interactive child.
 * Double-click the background or a picture to alternate between detail and
 * fit. Use the platform shortcut with the wheel to zoom around the pointer.
 * With the pane focused, plus, minus and zero zoom in, zoom out and fit.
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

    /** The highest supported magnification, relative to natural size. */
    public static final double MAX_ZOOM = 8.0;

    /** The factor for one discrete zoom step. */
    public static final double ZOOM_STEP = 1.25;

    private static final String DEFAULT_STYLE_CLASS = "rx-zoom-pane";
    private static final double TARGET_MARGIN = 24;
    private static final int FIT_ROUNDING_ULPS = 8;

    static {
        ZoomPaneAccess.install(RXZoomPane::measure);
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
     * @param center the content point at the center of the viewport
     * @param fitting whether the view continues to fit on resize
     */
    public record View(Rectangle2D contentBounds, Rectangle2D viewportBounds,
                       double zoom, Point2D center, boolean fitting) {

        /**
         * Returns the lowest magnification for these dimensions.
         * @return the fit scale, capped at one
         */
        public double minZoom() {
            return fitScale(contentBounds, viewportBounds);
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
     * Creates a zoom pane that initially fits the given content.
     * @param content the content, or null
     */
    public RXZoomPane(Node content) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setContent(content);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content") {
        @Override
        protected void invalidated() {
            retained = null;
            view.set(null);
            requestLayout();
        }
    };

    /**
     * The single content node, initially null. Give the pane exclusive use of
     * the node. Its layout bounds, including its own transforms, define the
     * navigable area. Replacing the node resets the view to fit. For a new
     * picture in the same image view, call {@link #fitToViewport()} as needed.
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

    // ==================== Navigation ====================

    /** Fits all content and continues to fit it as the viewport changes. */
    public final void fitToViewport() {
        retained = null;
        View current = getView();
        if (current != null) {
            fit(current.contentBounds(), current.viewportBounds());
        }
    }

    /** Magnifies by a factor of 1.25 around the viewport center. */
    public final void zoomIn() {
        if (getView() != null) {
            zoomTo(getView().zoom() * ZOOM_STEP);
        }
    }

    /** Divides the current magnification by 1.25 around the viewport center. */
    public final void zoomOut() {
        if (getView() != null) {
            zoomTo(getView().zoom() / ZOOM_STEP);
        }
    }

    /**
     * Zooms around the viewport center. Reaching the lower limit restores fit.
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
        // Reversing a series of zoom steps can leave a few rounding units above fit.
        double minimum = v.minZoom();
        if (zoom <= minimum + FIT_ROUNDING_ULPS * Math.ulp(minimum)) {
            fitToViewport();
            return;
        }
        double z = Math.min(zoom, MAX_ZOOM);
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
        double z = Math.min((area.getWidth() - 2 * TARGET_MARGIN) / bounds.getWidth(),
                (area.getHeight() - 2 * TARGET_MARGIN) / bounds.getHeight());
        if (z <= v.minZoom()) {
            fitToViewport();
        } else {
            display(v.contentBounds(), area, Math.min(z, MAX_ZOOM), midpoint(bounds), false);
        }
    }

    // ==================== Geometry ====================

    private void measure(Rectangle2D bounds, Rectangle2D area) {
        if (bounds == null || area == null) {
            view.set(null);
        } else if (retained == null || retained.fitting()) {
            fit(bounds, area);
        } else {
            display(bounds, area, Math.max(fitScale(bounds, area), retained.zoom()), retained.center(), false);
        }
    }

    private void fit(Rectangle2D bounds, Rectangle2D area) {
        display(bounds, area, fitScale(bounds, area), midpoint(bounds), true);
    }

    private void display(Rectangle2D bounds, Rectangle2D area, double zoom, Point2D center, boolean fitting) {
        double x = constrain(center.getX(), bounds.getMinX(), bounds.getWidth(), area.getWidth() / zoom);
        double y = constrain(center.getY(), bounds.getMinY(), bounds.getHeight(), area.getHeight() / zoom);
        View next = new View(bounds, area, zoom, new Point2D(x, y), fitting);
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
