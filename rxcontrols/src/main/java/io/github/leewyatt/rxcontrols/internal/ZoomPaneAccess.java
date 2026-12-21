package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXZoomPane;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Transform;

/** Connects viewport measurements, gestures and descendant geometry to the zoom pane. */
public final class ZoomPaneAccess {

    /** Receives measurements and gestures from the installed skin. */
    public interface Bridge {
        /**
         * Updates the available geometry without exposing a writable view.
         * @param pane the zoom pane
         * @param content the content extent, or null if unavailable
         * @param viewport the viewport, or null if unavailable
         */
        void measure(RXZoomPane pane, Rectangle2D content, Rectangle2D viewport);

        /**
         * Scales the current magnification, stopping at fit instead of passing it.
         * @param pane the zoom pane
         * @param factor the relative magnification
         * @param anchor the point relative to the inner viewport origin
         */
        void zoomBy(RXZoomPane pane, double factor, Point2D anchor);
    }

    private static Bridge bridge;

    private ZoomPaneAccess() {
    }

    /**
     * Registers the control's entry points.
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Publishes the measured areas.
     * @param pane the zoom pane
     * @param content the content extent, or null if unavailable
     * @param viewport the viewport, or null if unavailable
     */
    public static void measure(RXZoomPane pane, Rectangle2D content, Rectangle2D viewport) {
        bridge.measure(pane, content, viewport);
    }

    /**
     * Applies one increment of a zoom gesture.
     * @param pane the zoom pane
     * @param factor the relative magnification
     * @param anchor the point relative to the inner viewport origin
     */
    public static void zoomBy(RXZoomPane pane, double factor, Point2D anchor) {
        bridge.zoomBy(pane, factor, anchor);
    }

    /**
     * Maps a descendant into the unscaled content wrapper.
     * @param pane the owning pane
     * @param target the node to locate
     * @return its extent, or null for an unavailable or unrelated target
     */
    public static Rectangle2D bounds(RXZoomPane pane, Node target) {
        Node content = pane.getContent();
        if (target == null || content == null) {
            return null;
        }
        // Compose first: enclosing a rotated rectangle at each level inflates it.
        Affine path = new Affine();
        for (Node node = target; node != null; node = node.getParent()) {
            if (node != target && (node instanceof ScrollPane || node instanceof RXZoomPane)) {
                return null;
            }
            Transform step = node.getLocalToParentTransform();
            if (!step.isType2D()) {
                return null;
            }
            path.prepend(step);
            if (node == content) {
                Bounds b = path.transform(target.getLayoutBounds());
                if (b.getWidth() > 0 && b.getHeight() > 0
                        && Double.isFinite(b.getMinX()) && Double.isFinite(b.getMinY())
                        && Double.isFinite(b.getMaxX()) && Double.isFinite(b.getMaxY())) {
                    return new Rectangle2D(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight());
                }
                break;
            }
        }
        return null;
    }
}
