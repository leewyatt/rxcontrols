package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXOverlayPane;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;

/**
 * Finds the part of a target node that can be seen, in the coordinates of a
 * frame node that covers an {@link RXOverlayPane}: the target's bounds cut by
 * the clip of every node above it, such as the viewport of a
 * {@code ScrollPane}, and by the frame. It keeps no state and adds no
 * listeners; the caller decides when to ask.
 *
 * <p>A target counts only inside the overlay pane that the frame belongs to,
 * reached through its parents: a node in a popup window, in another window,
 * in a {@code SubScene} or in another pane has nothing that can be seen.</p>
 */
public final class TargetTracker {

    private final Node frame;

    /**
     * Creates a tracker that reports in the coordinates of the given frame.
     *
     * @param frame the node whose coordinates the results are in
     */
    public TargetTracker(Node frame) {
        this.frame = frame;
    }

    /**
     * Returns the part of the target that can be seen, in the frame's
     * coordinates.
     *
     * @param target the node to look at, or {@code null}
     * @return the visible part, or {@code null} when nothing of it can be seen
     */
    public Rectangle2D visibleBounds(Node target) {
        if (target == null || frame.getScene() == null || target.getScene() != frame.getScene()) {
            return null;
        }
        RXOverlayPane host = hostOf(frame);
        if (host == null) {
            return null;
        }
        Bounds bounds = target.localToScene(target.getLayoutBounds());
        Node node = target;
        while (node != null) {
            if (!node.isVisible()) {
                return null;
            }
            Node clip = node.getClip();
            if (clip != null) {
                bounds = intersect(bounds, node.localToScene(clip.getBoundsInParent()));
                if (bounds == null) {
                    return null;
                }
            }
            if (node == host) {
                break;
            }
            node = node.getParent();
        }
        if (node == null) {
            return null;
        }
        Bounds local = intersect(frame.sceneToLocal(bounds), frame.getLayoutBounds());
        if (local == null) {
            return null;
        }
        return new Rectangle2D(local.getMinX(), local.getMinY(), local.getWidth(), local.getHeight());
    }

    private static RXOverlayPane hostOf(Node frame) {
        for (Parent parent = frame.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof RXOverlayPane pane) {
                return pane;
            }
        }
        return null;
    }

    // The common part, or null when it has no area.
    private static Bounds intersect(Bounds a, Bounds b) {
        if (a == null || b == null) {
            return null;
        }
        double minX = Math.max(a.getMinX(), b.getMinX());
        double minY = Math.max(a.getMinY(), b.getMinY());
        double maxX = Math.min(a.getMaxX(), b.getMaxX());
        double maxY = Math.min(a.getMaxY(), b.getMaxY());
        if (maxX <= minX || maxY <= minY) {
            return null;
        }
        return new BoundingBox(minX, minY, maxX - minX, maxY - minY);
    }
}
