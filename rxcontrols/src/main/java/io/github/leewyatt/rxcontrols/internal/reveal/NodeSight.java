package io.github.leewyatt.rxcontrols.internal.reveal;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;

/**
 * Measures how much of a node can be seen: what is left of the place layout gave it after
 * every clip on the way up to the scene, the viewport of a scroll pane among them, and the
 * window itself.
 *
 * <p>The node's own translation, scale and rotation do not count, so an animation of the
 * node cannot move it in or out of view.</p>
 */
public final class NodeSight {

    private NodeSight() {
    }

    /**
     * Returns whether the scene of the node is in a showing window and no ancestor is
     * invisible. The node's own visibility does not matter.
     *
     * @param node the node
     * @return {@code true} if the place of the node is on display
     */
    public static boolean isOnDisplay(Node node) {
        Scene scene = node.getScene();
        if (scene == null || scene.getWindow() == null || !scene.getWindow().isShowing()) {
            return false;
        }
        for (Parent parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (!parent.isVisible()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the visible part of a node, measured after layout. A node larger than a
     * viewport is compared with what that viewport can show, so 1 is always within reach. In
     * a {@link javafx.scene.SubScene} everything that no clip hides is in view.
     *
     * @param node the node
     * @return the visible part, from 0 to 1
     */
    public static double visiblePart(Node node) {
        if (!isOnDisplay(node)) {
            return 0.0;
        }
        Bounds own = node.getLayoutBounds();
        Bounds place = new BoundingBox(node.getLayoutX() + own.getMinX(), node.getLayoutY() + own.getMinY(),
                own.getWidth(), own.getHeight());
        Bounds seen = place;
        double reachX = 1.0;
        double reachY = 1.0;
        Node top = node;
        for (Parent parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent.getClip() != null) {
                Bounds window = parent.getClip().getBoundsInParent();
                if (window.getWidth() <= 0.0 || window.getHeight() <= 0.0 || showsNothing(parent.getClip())) {
                    return 0.0;
                }
                reachX = Math.min(reachX, part(window.getWidth(), place.getWidth()));
                reachY = Math.min(reachY, part(window.getHeight(), place.getHeight()));
                seen = overlap(seen, window);
                if (seen == null) {
                    return 0.0;
                }
            }
            top = parent;
            // The same object as long as no clip has cut anything off: one conversion does.
            boolean whole = seen == place;
            place = parent.localToParent(place);
            seen = whole ? place : parent.localToParent(seen);
            if (place.getWidth() <= 0.0 && own.getWidth() > 0.0
                    || place.getHeight() <= 0.0 && own.getHeight() > 0.0) {
                return 0.0;
            }
        }
        Scene scene = node.getScene();
        if (top != scene.getRoot()) {
            // In a SubScene, with coordinates of its own and a camera.
            return 1.0;
        }
        reachX = Math.min(reachX, part(scene.getWidth(), place.getWidth()));
        reachY = Math.min(reachY, part(scene.getHeight(), place.getHeight()));
        seen = overlap(seen, new BoundingBox(0.0, 0.0, scene.getWidth(), scene.getHeight()));
        if (seen == null) {
            return 0.0;
        }
        return part(seen.getWidth(), place.getWidth() * reachX) * part(seen.getHeight(), place.getHeight() * reachY);
    }

    private static boolean showsNothing(Node clip) {
        return clip != null && (clip.getOpacity() <= 0.0 || showsNothing(clip.getClip()));
    }

    // A node without extent is all there wherever it is in view.
    private static double part(double size, double whole) {
        return whole <= 0.0 ? 1.0 : Math.min(1.0, size / whole);
    }

    // Rectangles that only touch share an empty one, which keeps a node without extent. The
    // first one itself is returned if it is all there.
    private static Bounds overlap(Bounds a, Bounds b) {
        double minX = Math.max(a.getMinX(), b.getMinX());
        double minY = Math.max(a.getMinY(), b.getMinY());
        double maxX = Math.min(a.getMaxX(), b.getMaxX());
        double maxY = Math.min(a.getMaxY(), b.getMaxY());
        if (maxX < minX || maxY < minY) {
            return null;
        }
        if (minX == a.getMinX() && minY == a.getMinY() && maxX == a.getMaxX() && maxY == a.getMaxY()) {
            return a;
        }
        return new BoundingBox(minX, minY, maxX - minX, maxY - minY);
    }
}
