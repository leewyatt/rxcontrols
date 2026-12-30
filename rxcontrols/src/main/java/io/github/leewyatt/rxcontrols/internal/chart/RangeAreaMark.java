package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXCartesianSeries;
import io.github.leewyatt.rxcontrols.RXRangeSeries;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Draws a range series as one area from the low values to the high ones.
 */
final class RangeAreaMark extends FloatingMark {

    private static final double HIGH_OPACITY = 0.36;
    private static final double LOW_OPACITY = 0.2;
    private static final double DOT_RADIUS = 4.0;

    /** The width of a range without a neighbor. */
    private static final double SINGLE_WIDTH = 4.0;

    /** The dots at the category under the pointer; the plot shows them above all series. */
    final Group marker = new Group();

    private final RXRangeSeries range;
    private final boolean horizontal;
    private final Path area = new Path();
    private final Circle highDot = new Circle(DOT_RADIUS);
    private final Circle lowDot = new Circle(DOT_RADIUS);

    RangeAreaMark(RXRangeSeries series, CartesianAxis axis, boolean secondary, boolean horizontal) {
        super(series, axis, secondary);
        this.range = series;
        this.horizontal = horizontal;
        area.getStyleClass().add("area");
        area.setStroke(null);
        highDot.getStyleClass().add("dot");
        lowDot.getStyleClass().add("dot");
        marker.getStyleClass().add("marker");
        marker.getChildren().addAll(lowDot, highDot);
        marker.setVisible(false);
        root.getStyleClass().add("range-series");
        root.getChildren().add(area);
    }

    /**
     * Returns the color of the area in the legend and the tooltip.
     *
     * @param color the color of the series
     * @return the color
     */
    static Color keyColor(Color color) {
        return ChartColors.fade(color, HIGH_OPACITY);
    }

    @Override
    boolean suits(RXCartesianSeries series) {
        return super.suits(series) && range.getShape() == RXRangeSeries.Shape.AREA;
    }

    @Override
    boolean isColumn() {
        return false;
    }

    @Override
    void readLook() {
        Color lowColor = range.getLowColor() == null ? color : range.getLowColor();
        area.setFill(ChartColors.gradient(ChartColors.fade(color, HIGH_OPACITY),
                ChartColors.fade(lowColor, LOW_OPACITY), horizontal));
        highDot.setFill(color);
        lowDot.setFill(lowColor);
    }

    @Override
    boolean aim(int count) {
        return starts.aim(row(range.getLowValues(), count)) | super.aim(count);
    }

    @Override
    void enter() {
        // The plot uncovers the area from the first category to the last.
        values.startFrom(index -> Double.NaN);
        starts.startFrom(index -> Double.NaN);
    }

    // ==================== Drawing ====================

    void draw(CartesianFrame frame, int lead, double progress, IntFunction<String> highTexts,
              IntFunction<String> lowTexts) {
        double shown = weight.at(progress);
        root.setVisible(shown > 0.0);
        area.setOpacity(shown);
        List<PathElement> elements = new ArrayList<>();
        int from = 0;
        while (from < top.length && shown > 0.0) {
            int to = from;
            while (to < top.length && isPresent(to)) {
                to++;
            }
            if (to > from) {
                run(frame, lead, progress, from, to, elements);
            }
            from = to + 1;
        }
        area.getElements().setAll(elements);

        int used = 0;
        for (int i = lead; range.isValueLabelsVisible() && shown > 0.0 && i < top.length; i++) {
            double c = frame.category(i - lead);
            if (isPresent(i) && c <= frame.categoryStart() + frame.uncovered * frame.categoryLength()) {
                labelEnds(used, frame, c, high(i, frame, progress), low(i, frame, progress), LABEL_GAP, shown,
                        highTexts.apply(i - lead), lowTexts.apply(i - lead));
                used += 2;
            }
        }
        hideLabels(used);
    }

    private boolean isPresent(int position) {
        return !Double.isNaN(top[position]) && !Double.isNaN(base[position]);
    }

    private double high(int position, CartesianFrame frame, double progress) {
        return axis.position(Math.max(top[position], base[position]), frame, progress);
    }

    private double low(int position, CartesianFrame frame, double progress) {
        return axis.position(Math.min(top[position], base[position]), frame, progress);
    }

    private void run(CartesianFrame frame, int lead, double progress, int from, int to, List<PathElement> elements) {
        int count = to - from;
        double[] c = new double[count];
        double[] far = new double[count];
        double[] near = new double[count];
        for (int i = 0; i < count; i++) {
            c[i] = frame.category(from + i - lead);
            double high = high(from + i, frame, progress);
            double low = low(from + i, frame, progress);
            // Lengths on the screen grow downwards along a standing axis.
            far[i] = Math.max(high, low);
            near[i] = Math.min(high, low);
        }
        if (count == 1) {
            c = new double[] {c[0] - SINGLE_WIDTH / 2.0, c[0] + SINGLE_WIDTH / 2.0};
            far = new double[] {far[0], far[0]};
            near = new double[] {near[0], near[0]};
            count = 2;
        }
        boolean dense = LineShapes.isDense(c);
        if (dense) {
            count = LineShapes.join(c, far, near);
        }
        boolean smooth = range.isSmooth() && !dense;
        double[] farSlopes = smooth ? SmoothCurve.slopes(c, far, count) : new double[count];
        double[] nearSlopes = smooth ? SmoothCurve.slopes(c, near, count) : new double[count];
        if (smooth) {
            SmoothCurve.keepApart(c, far, near, farSlopes, nearSlopes, count);
        }
        elements.add(new MoveTo(frame.x(c[0], far[0]), frame.y(c[0], far[0])));
        LineShapes.curve(frame, c, far, farSlopes, count, smooth, elements);
        elements.add(new LineTo(frame.x(c[count - 1], near[count - 1]), frame.y(c[count - 1], near[count - 1])));
        LineShapes.reverse(c, count);
        LineShapes.reverse(near, count);
        LineShapes.reverse(nearSlopes, count);
        LineShapes.curve(frame, c, near, nearSlopes, count, smooth, elements);
        elements.add(new ClosePath());
    }

    // ==================== Pointer ====================

    /** Whether a point is on the area. */
    boolean contains(double x, double y) {
        return root.isVisible() && area.contains(x, y);
    }

    /** Puts the dots on a category, or hides them with {@code -1}. */
    void showMarker(CartesianFrame frame, int index, int lead, double progress) {
        boolean shown = index >= 0 && lead + index < top.length && isPresent(lead + index) && series.isVisible()
                && !gone;
        marker.setVisible(shown);
        if (shown) {
            double c = frame.category(index);
            place(highDot, frame, c, high(lead + index, frame, progress));
            place(lowDot, frame, c, low(lead + index, frame, progress));
        }
    }

    private static void place(Circle dot, CartesianFrame frame, double c, double v) {
        dot.setVisible(frame.covers(c, v));
        dot.setCenterX(frame.x(c, v));
        dot.setCenterY(frame.y(c, v));
    }
}
