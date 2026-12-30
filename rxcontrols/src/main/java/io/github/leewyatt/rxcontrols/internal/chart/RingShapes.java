package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;

import java.util.ArrayList;
import java.util.List;

/**
 * Outlines of ring segments. Angles are in degrees like those of
 * {@link javafx.scene.shape.Arc}: 0 is at three o'clock, and they grow counterclockwise.
 */
final class RingShapes {

    /** The largest part of a slice that its gap and round corners may take. */
    private static final double MAX_TRIM = 0.7;

    private RingShapes() {
    }

    /**
     * Returns the x position of a point on a circle.
     *
     * @param center the center
     * @param radius the radius
     * @param angle  the angle
     * @return the position
     */
    static double x(double center, double radius, double angle) {
        return center + radius * Math.cos(Math.toRadians(angle));
    }

    /**
     * Returns the y position of a point on a circle.
     *
     * @param center the center
     * @param radius the radius
     * @param angle  the angle
     * @return the position
     */
    static double y(double center, double radius, double angle) {
        return center - radius * Math.sin(Math.toRadians(angle));
    }

    /**
     * Draws a slice of a ring. Its corners are rounded by the stroke of the path, which the
     * outline leaves room for: the path needs round joins and a stroke of its fill color.
     *
     * @param path   the path to fill
     * @param cx     the x position of the center
     * @param cy     the y position of the center
     * @param inner  the inner radius, 0 for a slice of a pie
     * @param outer  the outer radius
     * @param start  the angle of the first edge
     * @param sweep  the angle between the edges, negative for clockwise
     * @param gap    the distance to the next slice
     * @param corner the radius of the corners
     */
    static void slice(Path path, double cx, double cy, double inner, double outer, double start, double sweep,
                      double gap, double corner) {
        double extent = Math.abs(sweep);
        if (extent <= 0.0 || outer <= 0.0) {
            path.getElements().clear();
            return;
        }
        if (extent >= 360.0 - 1e-6) {
            path.setStrokeWidth(0.0);
            // Leaves out the inner circle.
            path.setFillRule(FillRule.EVEN_ODD);
            path.getElements().setAll(ring(cx, cy, inner, outer));
            return;
        }
        double round = Math.min(corner, (outer - inner) / 2.0);
        double middle = Math.toRadians(extent) * (inner + outer) / 2.0;
        double trim = Math.min(1.0, MAX_TRIM * middle / Math.max(1e-9, gap + 2.0 * round));
        round *= trim;
        double edge = gap * trim / 2.0 + round;
        double far = outer - round;
        double near = inner > 0.0 ? inner + round : 0.0;
        double sign = Math.signum(sweep);
        double farTrim = Math.toDegrees(Math.asin(Math.min(1.0, edge / far)));
        double nearTrim = near > edge ? Math.toDegrees(Math.asin(edge / near)) : 180.0;
        double a0 = start + sign * farTrim;
        double a1 = start + sweep - sign * farTrim;
        double farExtent = Math.max(0.0, extent - 2.0 * farTrim);

        List<PathElement> elements = new ArrayList<>(5);
        elements.add(new MoveTo(x(cx, far, a0), y(cy, far, a0)));
        elements.add(new ArcTo(far, far, 0.0, x(cx, far, a1), y(cy, far, a1), farExtent > 180.0, sign < 0.0));
        double nearExtent = extent - 2.0 * nearTrim;
        if (nearExtent > 0.0) {
            double b0 = start + sign * nearTrim;
            double b1 = start + sweep - sign * nearTrim;
            elements.add(new LineTo(x(cx, near, b1), y(cy, near, b1)));
            elements.add(new ArcTo(near, near, 0.0, x(cx, near, b0), y(cy, near, b0), nearExtent > 180.0, sign > 0.0));
        } else if (extent > 180.0) {
            // The edges of such a slice meet far beyond the center, so each ends where it is closest to it.
            elements.add(new LineTo(x(cx, edge, start + sweep - sign * 90.0),
                    y(cy, edge, start + sweep - sign * 90.0)));
            elements.add(new LineTo(x(cx, edge, start + sign * 90.0), y(cy, edge, start + sign * 90.0)));
        } else {
            double tip = edge / Math.sin(Math.toRadians(extent / 2.0));
            double bisector = start + sweep / 2.0;
            elements.add(new LineTo(x(cx, tip, bisector), y(cy, tip, bisector)));
        }
        elements.add(new ClosePath());
        path.setStrokeWidth(2.0 * round);
        path.getElements().setAll(elements);
    }

    private static List<PathElement> ring(double cx, double cy, double inner, double outer) {
        List<PathElement> elements = new ArrayList<>(8);
        circle(elements, cx, cy, outer);
        if (inner > 0.0) {
            circle(elements, cx, cy, inner);
        }
        return elements;
    }

    /** Adds a circle to a path. */
    static void circle(List<PathElement> elements, double cx, double cy, double radius) {
        elements.add(new MoveTo(cx + radius, cy));
        elements.add(new ArcTo(radius, radius, 0.0, cx - radius, cy, false, true));
        elements.add(new ArcTo(radius, radius, 0.0, cx + radius, cy, false, true));
        elements.add(new ClosePath());
    }
}
