package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.RXZoomPane.View;
import io.github.leewyatt.rxcontrols.internal.smooth.ScrollPaneSmoothScrollable;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;

/**
 * The {@link ScrollPane} or {@link RXZoomPane} closest around a node, for a node that is as large
 * as its content and is scrolled by whatever it is put into. All places are seen from the corner
 * of the visible area.
 */
abstract class SurroundingViewport {

    /**
     * Finds the viewport around a node.
     *
     * @param node the node
     * @return the viewport, or {@code null} without one or as long as it shows nothing
     */
    static SurroundingViewport around(Node node) {
        for (Node parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof ScrollPane pane) {
                return areaAround(pane.getContent()) == null ? null : new Scrolling(pane);
            }
            if (parent instanceof RXZoomPane pane) {
                return areaAround(pane.getContent()) == null || pane.getView() == null ? null : new Zooming(pane);
            }
        }
        return null;
    }

    // Both panes keep the content in a node that moves inside of the visible area.
    private static Node areaAround(Node content) {
        return content == null || content.getParent() == null ? null : content.getParent().getParent();
    }

    abstract Node content();

    /** Describes what is visible, to find out whether someone else has scrolled. */
    abstract Object position();

    /** The size on the screen of what is one pixel large in the content. */
    abstract double zoom();

    /** Whether dragging moves the content. */
    abstract boolean isPannable();

    /** Moves the content, as far as there is something to scroll to. */
    abstract void moveBy(double x, double y);

    /** Moves the content along with the mouse, from one point of the scene to another. */
    final void drag(Point2D from, Point2D to) {
        if (isPannable()) {
            Node area = areaAround(content());
            Point2D way = area.sceneToLocal(to).subtract(area.sceneToLocal(from));
            moveBy(way.getX(), way.getY());
        }
    }

    /** Returns where a point of a node inside of the viewport is. */
    final Point2D locate(Node node, double x, double y) {
        return areaAround(content()).sceneToLocal(node.localToScene(x, y));
    }

    /** Returns how far apart two points of the content are on the screen. */
    final Point2D scale(Point2D from, Point2D to) {
        return to.subtract(from).multiply(zoom());
    }

    final double width() {
        return areaAround(content()).getLayoutBounds().getWidth();
    }

    final double height() {
        return areaAround(content()).getLayoutBounds().getHeight();
    }

    private static final class Scrolling extends SurroundingViewport {

        private final ScrollPane pane;
        private final ScrollPaneSmoothScrollable offsets;

        private Scrolling(ScrollPane pane) {
            this.pane = pane;
            offsets = new ScrollPaneSmoothScrollable(pane);
        }

        @Override
        Node content() {
            return pane.getContent();
        }

        @Override
        Object position() {
            return new Point2D(pane.getHvalue(), pane.getVvalue());
        }

        @Override
        double zoom() {
            return 1.0;
        }

        @Override
        boolean isPannable() {
            return pane.isPannable();
        }

        @Override
        void moveBy(double x, double y) {
            if (offsets.isHorizontalWritable()) {
                offsets.setOffsetX(offsets.getOffsetX() - x, false);
            }
            if (offsets.isVerticalWritable()) {
                offsets.setOffsetY(offsets.getOffsetY() - y, false);
            }
        }
    }

    private static final class Zooming extends SurroundingViewport {

        private final RXZoomPane pane;

        private Zooming(RXZoomPane pane) {
            this.pane = pane;
        }

        @Override
        Node content() {
            return pane.getContent();
        }

        @Override
        Object position() {
            return pane.getView();
        }

        @Override
        double zoom() {
            View view = pane.getView();
            return view == null ? 1.0 : view.zoom();
        }

        @Override
        boolean isPannable() {
            return true;
        }

        @Override
        void moveBy(double x, double y) {
            View view = pane.getView();
            if (view != null) {
                pane.centerOn(view.center().subtract(x / view.zoom(), y / view.zoom()));
            }
        }
    }
}
