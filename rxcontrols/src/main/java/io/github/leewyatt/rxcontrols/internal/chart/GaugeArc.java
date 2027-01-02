package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;

import java.util.ArrayList;
import java.util.List;

/**
 * The arc of a gauge: one path for the full arc and one for its filled part.
 */
public final class GaugeArc extends Pane {

    private static final double TOP = 90.0;

    /** The part of a segment and its gap that the gap takes. */
    private static final double GAP_SHARE = 0.38;

    private final Path track = new Path();
    private final Path bar = new Path();

    /**
     * Creates an empty arc.
     */
    public GaugeArc() {
        getStyleClass().add("arc");
        track.getStyleClass().add("track");
        bar.getStyleClass().add("bar");
        for (Path path : List.of(track, bar)) {
            path.setManaged(false);
            path.setStroke(null);
        }
        getChildren().addAll(track, bar);
    }

    /**
     * Draws the arc, open downwards, or a full circle from its top.
     *
     * @param cx        the x position of the center
     * @param cy        the y position of the center
     * @param radius    the outer radius
     * @param thickness the thickness
     * @param sweep     the angle of the full arc
     * @param segments  the number of segments, 0 or lower for a continuous arc
     * @param share     the filled part, from 0 to 1
     */
    public void draw(double cx, double cy, double radius, double thickness, double sweep, int segments, double share) {
        List<PathElement> full = new ArrayList<>();
        List<PathElement> filled = new ArrayList<>();
        // A full circle has no opening and starts at its top, as other rings do.
        double start = sweep < 360.0 ? TOP + sweep / 2.0 : TOP;
        double inner = Math.max(0.0, radius - thickness);
        if (radius > 0.0 && thickness > 0.0) {
            if (segments <= 0) {
                rounded(full, cx, cy, inner, radius, start, sweep);
                if (share > 0.0) {
                    rounded(filled, cx, cy, inner, radius, start, sweep * share);
                }
            } else {
                double pitch = sweep / (segments - (sweep < 360.0 ? GAP_SHARE : 0.0));
                double lit = Math.round(share * segments);
                for (int i = 0; i < segments; i++) {
                    segment(i < lit ? filled : full, cx, cy, inner, radius, start - i * pitch,
                            pitch * (1.0 - GAP_SHARE));
                }
            }
        }
        track.getElements().setAll(full);
        bar.getElements().setAll(filled);
    }

    /**
     * Sets the colors of the filled part, which blend from the left to the right.
     *
     * @param low    the color at the start
     * @param high   the color at the end
     * @param cx     the x position of the center
     * @param radius the outer radius
     */
    public void paint(Color low, Color high, double cx, double radius) {
        bar.setFill(low.equals(high) || radius <= 0.0 ? high
                : new LinearGradient(cx - radius, 0.0, cx + radius, 0.0, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, low), new Stop(1.0, high)));
    }

    private static void segment(List<PathElement> elements, double cx, double cy, double inner, double outer,
                                double start, double extent) {
        double end = start - extent;
        boolean large = extent > 180.0;
        elements.add(new MoveTo(RingShapes.x(cx, outer, start), RingShapes.y(cy, outer, start)));
        elements.add(new ArcTo(outer, outer, 0.0, RingShapes.x(cx, outer, end), RingShapes.y(cy, outer, end), large,
                true));
        elements.add(new LineTo(RingShapes.x(cx, inner, end), RingShapes.y(cy, inner, end)));
        elements.add(new ArcTo(inner, inner, 0.0, RingShapes.x(cx, inner, start), RingShapes.y(cy, inner, start), large,
                false));
        elements.add(new ClosePath());
    }

    private static void rounded(List<PathElement> elements, double cx, double cy, double inner, double outer,
                                double start, double extent) {
        // The two ends of a full circle would be one point, which is no arc.
        double shown = Math.min(extent, 359.99);
        double end = start - shown;
        double cap = (outer - inner) / 2.0;
        boolean large = shown > 180.0;
        elements.add(new MoveTo(RingShapes.x(cx, outer, start), RingShapes.y(cy, outer, start)));
        elements.add(new ArcTo(outer, outer, 0.0, RingShapes.x(cx, outer, end), RingShapes.y(cy, outer, end), large,
                true));
        elements.add(new ArcTo(cap, cap, 0.0, RingShapes.x(cx, inner, end), RingShapes.y(cy, inner, end), false, true));
        elements.add(new ArcTo(inner, inner, 0.0, RingShapes.x(cx, inner, start), RingShapes.y(cy, inner, start), large,
                false));
        elements.add(new ArcTo(cap, cap, 0.0, RingShapes.x(cx, outer, start), RingShapes.y(cy, outer, start), false,
                true));
        elements.add(new ClosePath());
    }
}
