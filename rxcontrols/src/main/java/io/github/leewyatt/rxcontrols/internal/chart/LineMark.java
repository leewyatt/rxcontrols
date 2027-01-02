package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import javafx.scene.Group;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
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

    /** The dot at the category under the pointer; the plot shows it above all series. */
    final Group marker = new Group();

    private final RXLineSeries lineSeries;
    private final Path area = new Path();
    private final Path line = new Path();
    private final Path separator = new Path();
    private final Path symbols = new Path();
    private final Circle halo = new Circle(11.0);
    private final Circle dot = new Circle(5.0);
    private final boolean horizontal;
    private boolean filledStack;

    LineMark(RXLineSeries series, CartesianAxis axis, boolean secondary, boolean horizontal) {
        super(series, axis, secondary);
        lineSeries = series;
        this.horizontal = horizontal;
        area.getStyleClass().add("area");
        line.getStyleClass().add("line");
        separator.getStyleClass().add("separator");
        symbols.getStyleClass().add("symbols");
        halo.getStyleClass().add("halo");
        dot.getStyleClass().add("dot");
        marker.getStyleClass().add("marker");
        marker.getChildren().addAll(halo, dot);
        marker.setVisible(false);
        root.getStyleClass().add("line-series");
        root.getChildren().addAll(area, line, separator, symbols);
    }

    @Override
    boolean isColumn() {
        return false;
    }

    @Override
    void readLook() {
        String group = lineSeries.getStackGroup();
        stack = group == null ? null : "line/" + secondary + "/" + group;
        filledStack = stack != null && lineSeries.isAreaVisible();
        area.setVisible(lineSeries.isAreaVisible());
        area.setStroke(null);
        area.setFill(filledStack ? color : ChartColors.gradient(ChartColors.fade(color, AREA_OPACITY),
                ChartColors.fade(color, 0.02), horizontal));
        line.setVisible(!filledStack);
        line.setStroke(color);
        line.setFill(null);
        if (lineSeries.isDashed()) {
            line.getStrokeDashArray().setAll(5.0, 6.0);
        } else {
            line.getStrokeDashArray().clear();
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
        for (Path path : List.of(area, line, separator, symbols)) {
            path.setOpacity(shown);
        }
        line.getElements().setAll(filledStack ? List.of() : lineElements);
        separator.getElements().setAll(filledStack ? lineElements : List.of());
        area.getElements().setAll(areaElements);
        symbols.getElements().setAll(symbolElements);

        int used = 0;
        if (lineSeries.isValueLabelsVisible() && shown > 0.0) {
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
        boolean dense = LineShapes.isDense(c);
        if (dense) {
            count = LineShapes.thin(c, v, b);
        }
        boolean smooth = lineSeries.isSmooth() && !dense;
        double[] slopes = smooth ? SmoothCurve.slopes(c, v, count) : new double[count];
        lineElements.add(new MoveTo(frame.x(c[0], v[0]), frame.y(c[0], v[0])));
        LineShapes.curve(frame, c, v, slopes, count, smooth, lineElements);
        if (lineSeries.isAreaVisible() && count > 1) {
            areaElements.add(new MoveTo(frame.x(c[0], v[0]), frame.y(c[0], v[0])));
            LineShapes.curve(frame, c, v, slopes, count, smooth, areaElements);
            areaElements.add(new LineTo(frame.x(c[count - 1], b[count - 1]), frame.y(c[count - 1], b[count - 1])));
            double[] baseSlopes = smooth && stack != null ? SmoothCurve.slopes(c, b, count) : new double[count];
            LineShapes.reverse(c, count);
            LineShapes.reverse(b, count);
            LineShapes.reverse(baseSlopes, count);
            LineShapes.curve(frame, c, b, baseSlopes, count, smooth && stack != null, areaElements);
            areaElements.add(new ClosePath());
            LineShapes.reverse(c, count);
        }
        // A point without a neighbor has no line to show it.
        if (lineSeries.isSymbolsVisible() && !dense || count == 1) {
            for (int i = 0; i < count; i++) {
                RingShapes.circle(symbolElements, frame.x(c[i], v[i]), frame.y(c[i], v[i]), SYMBOL_RADIUS);
            }
        }
    }

    // ==================== Pointer ====================

    /** Whether the line comes as close to a point as the given distance. */
    boolean passes(double x, double y, double distance) {
        Path wide = new Path(filledStack ? separator.getElements() : line.getElements());
        wide.setStrokeWidth(2.0 * distance);
        // The miter of a sharp peak would reach much farther.
        wide.setStrokeLineJoin(StrokeLineJoin.ROUND);
        wide.setStrokeLineCap(StrokeLineCap.ROUND);
        return wide.contains(x, y);
    }

    /** Whether a point is in the area of a stack, which hides everything behind it. */
    boolean covers(double x, double y) {
        return filledStack && area.contains(x, y);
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
