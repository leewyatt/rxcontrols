package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXLineSeries;
import javafx.scene.Group;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Draws a line series: one path for the line, one for the area and one for all dots.
 */
final class LineMark extends CartesianMark {

    private static final double SYMBOL_RADIUS = 4.0;
    private static final double AREA_OPACITY = 0.5;

    /** Points per pixel from which only the extremes of each pixel are drawn. */
    private static final double DENSE = 2.0;

    /** The dot at the category under the pointer; the plot shows it above all series. */
    final Group marker = new Group();

    private final RXLineSeries line;
    private final Path area = new Path();
    private final Path stroke = new Path();
    private final Path separator = new Path();
    private final Path symbols = new Path();
    private final Circle halo = new Circle(11.0);
    private final Circle dot = new Circle(5.0);
    private final boolean horizontal;
    private boolean filledStack;

    LineMark(RXLineSeries series, CartesianAxis axis, boolean secondary, boolean horizontal) {
        super(series, axis, secondary);
        this.line = series;
        this.horizontal = horizontal;
        area.getStyleClass().add("area");
        stroke.getStyleClass().add("line");
        separator.getStyleClass().add("separator");
        symbols.getStyleClass().add("symbols");
        halo.getStyleClass().add("halo");
        dot.getStyleClass().add("dot");
        marker.getStyleClass().add("marker");
        marker.getChildren().addAll(halo, dot);
        marker.setVisible(false);
        root.getStyleClass().add("line-series");
        root.getChildren().addAll(area, stroke, separator, symbols);
    }

    @Override
    boolean isColumn() {
        return false;
    }

    @Override
    void readLook() {
        String group = line.getStackGroup();
        stack = group == null ? null : "line/" + secondary + "/" + group;
        filledStack = stack != null && line.isAreaVisible();
        area.setVisible(line.isAreaVisible());
        area.setStroke(null);
        area.setFill(filledStack ? color : ChartColors.gradient(ChartColors.fade(color, AREA_OPACITY),
                ChartColors.fade(color, 0.02), horizontal));
        stroke.setVisible(!filledStack);
        stroke.setStroke(color);
        stroke.setFill(null);
        if (line.isDashed()) {
            stroke.getStrokeDashArray().setAll(5.0, 6.0);
        } else {
            stroke.getStrokeDashArray().clear();
        }
        separator.setVisible(filledStack);
        separator.setFill(null);
        symbols.setFill(color);
        halo.setFill(ChartColors.fade(color, 0.2));
        halo.setStroke(null);
        dot.setFill(color);
    }

    @Override
    double labelDistance() {
        return LABEL_GAP + SYMBOL_RADIUS;
    }

    @Override
    double freshStart() {
        return Double.NaN;
    }

    @Override
    void enter() {
        // The plot uncovers the lines from the first category to the last.
        values.startFrom(index -> Double.NaN);
    }

    // ==================== Drawing ====================

    void draw(CartesianFrame frame, int lead, double progress, IntFunction<String> texts) {
        double shown = weight.at(progress);
        root.setVisible(shown > 0.0);
        List<PathElement> lineElements = new ArrayList<>();
        List<PathElement> areaElements = new ArrayList<>();
        List<PathElement> symbolElements = new ArrayList<>();
        if (shown > 0.0) {
            int from = 0;
            while (from < top.length) {
                int to = from;
                while (to < top.length && !Double.isNaN(top[to])) {
                    to++;
                }
                if (to > from) {
                    run(frame, lead, progress, from, to, lineElements, areaElements, symbolElements);
                }
                from = to + 1;
            }
        }
        for (Path path : List.of(area, stroke, separator, symbols)) {
            path.setOpacity(shown);
        }
        stroke.getElements().setAll(filledStack ? List.of() : lineElements);
        separator.getElements().setAll(filledStack ? lineElements : List.of());
        area.getElements().setAll(areaElements);
        symbols.getElements().setAll(symbolElements);

        int used = 0;
        if (line.isValueLabelsVisible() && shown > 0.0) {
            for (int i = lead; i < top.length; i++) {
                // A stacked line goes on over a missing value, which has no label.
                double c = frame.category(i - lead);
                if (!Double.isNaN(top[i]) && !Double.isNaN(values.target(i - lead))
                        && c <= frame.categoryStart() + frame.uncovered * frame.categoryLength()) {
                    Text text = label(used++, texts.apply(i - lead), false);
                    placeAtEnd(text, frame, c, axis.position(top[i], frame, progress), true, labelDistance());
                    text.setOpacity(shown);
                }
            }
        }
        hideLabels(used);
    }

    private void run(CartesianFrame frame, int lead, double progress, int from, int to, List<PathElement> lineElements,
                     List<PathElement> areaElements, List<PathElement> symbolElements) {
        int count = to - from;
        double[] c = new double[count];
        double[] v = new double[count];
        double[] b = new double[count];
        for (int i = 0; i < count; i++) {
            c[i] = frame.category(from + i - lead);
            v[i] = axis.position(top[from + i], frame, progress);
            b[i] = axis.position(base[from + i] == 0.0 ? axis.baseline(progress) : base[from + i], frame, progress);
        }
        boolean dense = count > DENSE * Math.max(1.0, c[count - 1] - c[0]) && count > 4;
        if (dense) {
            count = thin(c, v, b);
        }
        boolean smooth = line.isSmooth() && !dense;
        double[] slopes = smooth ? SmoothCurve.slopes(c, v, count) : new double[count];
        lineElements.add(new MoveTo(frame.x(c[0], v[0]), frame.y(c[0], v[0])));
        curve(frame, c, v, slopes, count, smooth, lineElements);
        if (line.isAreaVisible() && count > 1) {
            areaElements.add(new MoveTo(frame.x(c[0], v[0]), frame.y(c[0], v[0])));
            curve(frame, c, v, slopes, count, smooth, areaElements);
            areaElements.add(new LineTo(frame.x(c[count - 1], b[count - 1]), frame.y(c[count - 1], b[count - 1])));
            double[] baseSlopes = smooth && stack != null ? SmoothCurve.slopes(c, b, count) : new double[count];
            reverse(c, count);
            reverse(b, count);
            reverse(baseSlopes, count);
            curve(frame, c, b, baseSlopes, count, smooth && stack != null, areaElements);
            areaElements.add(new ClosePath());
            reverse(c, count);
        }
        // A point without a neighbor has no line to show it.
        if (line.isSymbolsVisible() && !dense || count == 1) {
            for (int i = 0; i < count; i++) {
                RingShapes.circle(symbolElements, frame.x(c[i], v[i]), frame.y(c[i], v[i]), SYMBOL_RADIUS);
            }
        }
    }

    private static void curve(CartesianFrame frame, double[] c, double[] v, double[] slopes, int count, boolean smooth,
                              List<PathElement> elements) {
        for (int i = 1; i < count; i++) {
            if (smooth) {
                double third = (c[i] - c[i - 1]) / 3.0;
                double c1 = c[i - 1] + third;
                double v1 = v[i - 1] + slopes[i - 1] * third;
                double c2 = c[i] - third;
                double v2 = v[i] - slopes[i] * third;
                elements.add(new CubicCurveTo(frame.x(c1, v1), frame.y(c1, v1), frame.x(c2, v2), frame.y(c2, v2),
                        frame.x(c[i], v[i]), frame.y(c[i], v[i])));
            } else {
                elements.add(new LineTo(frame.x(c[i], v[i]), frame.y(c[i], v[i])));
            }
        }
    }

    /** Keeps the first, lowest, highest and last point of each pixel, in place. */
    private static int thin(double[] c, double[] v, double[] b) {
        int kept = 0;
        int from = 0;
        while (from < c.length) {
            int to = from;
            int low = from;
            int high = from;
            double pixel = Math.floor(c[from]);
            while (to < c.length && Math.floor(c[to]) == pixel) {
                low = v[to] < v[low] ? to : low;
                high = v[to] > v[high] ? to : high;
                to++;
            }
            int last = -1;
            for (int index : new int[] {from, Math.min(low, high), Math.max(low, high), to - 1}) {
                if (index > last) {
                    c[kept] = c[index];
                    v[kept] = v[index];
                    b[kept] = b[index];
                    kept++;
                    last = index;
                }
            }
            from = to;
        }
        return kept;
    }

    private static void reverse(double[] row, int count) {
        for (int i = 0; i < count / 2; i++) {
            double other = row[i];
            row[i] = row[count - 1 - i];
            row[count - 1 - i] = other;
        }
    }

    /** Puts the marker on a category, or hides it with {@code -1}. */
    void showMarker(CartesianFrame frame, int index, int lead, double progress) {
        boolean shown = index >= 0 && lead + index < top.length && !Double.isNaN(top[lead + index])
                && series.isVisible() && !gone;
        marker.setVisible(shown);
        if (shown) {
            double c = frame.category(index);
            double v = axis.position(top[lead + index], frame, progress);
            marker.setVisible(frame.covers(c, v));
            marker.setLayoutX(frame.x(c, v));
            marker.setLayoutY(frame.y(c, v));
        }
    }
}
