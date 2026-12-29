package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXRangeSeries;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Text;

import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

/**
 * Draws a range series: per category a round bar, or two dots with a line between them.
 */
final class RangeMark extends CartesianMark {

    private static final double LOW_OPACITY = 0.6;
    private static final double STEM = 4.0;
    private static final double MAX_DOT_RADIUS = 6.0;

    private final RXRangeSeries range;
    private final TweenRow lows = new TweenRow();
    private final boolean horizontal;
    private Color lowColor;
    private Background background;
    private boolean dumbbell;

    RangeMark(RXRangeSeries series, CartesianAxis axis, boolean secondary, boolean horizontal) {
        super(series, axis, secondary);
        this.range = series;
        this.horizontal = horizontal;
        root.getStyleClass().add("range-series");
    }

    @Override
    boolean isColumn() {
        return true;
    }

    @Override
    void readLook() {
        lowColor = range.getLowColor() != null ? range.getLowColor() : ChartColors.fade(color, LOW_OPACITY);
        dumbbell = range.getShape() == RXRangeSeries.Shape.DUMBBELL;
        background = new Background(new BackgroundFill(ChartColors.gradient(color, lowColor, horizontal),
                new CornerRadii(1000.0), Insets.EMPTY));
    }

    @Override
    boolean aim(int count) {
        double[] targets = row(range.getLowValues(), count);
        return lows.aim(targets) | super.aim(count);
    }

    @Override
    void commit(int shift, int lead, IntToDoubleFunction progress, double overall) {
        boolean first = fresh;
        lows.commit(shift, lead, progress, Double.NaN);
        super.commit(shift, lead, progress, overall);
        if (first) {
            enter();
        }
    }

    @Override
    double labelDistance() {
        return LABEL_GAP + (dumbbell ? MAX_DOT_RADIUS : 0.0);
    }

    @Override
    double freshStart() {
        return Double.NaN;
    }

    @Override
    void enter() {
        // Both ends open from the middle.
        values.startFrom(index -> (values.target(index) + lows.target(index)) / 2.0);
        lows.startFrom(index -> (values.target(index) + lows.target(index)) / 2.0);
    }

    @Override
    void trim() {
        super.trim();
        lows.trim();
    }

    @Override
    double lowTarget(int index) {
        return lows.aimed(index);
    }

    double low(int index, double progress) {
        return lows.at(index, progress);
    }

    // ==================== Drawing ====================

    void draw(CartesianFrame frame, int lead, double offset, double width, double shown,
              IntToDoubleFunction labels, IntFunction<String> highTexts, IntFunction<String> lowTexts) {
        while (root.getChildren().size() < top.length) {
            root.getChildren().add(new Range());
        }
        root.getChildren().remove(top.length, root.getChildren().size());
        int used = 0;
        for (int i = 0; i < top.length; i++) {
            Range node = (Range) root.getChildren().get(i);
            boolean present = !Double.isNaN(top[i]) && !Double.isNaN(base[i]) && width > 0.0;
            node.setVisible(present);
            if (!present) {
                continue;
            }
            double c = frame.category(i - lead) + offset + width / 2.0;
            double high = axis.position(Math.max(top[i], base[i]), frame, shown);
            double low = axis.position(Math.min(top[i], base[i]), frame, shown);
            node.place(frame, c, high, low, width);
            if (range.isValueLabelsVisible() && i >= lead) {
                double distance = LABEL_GAP + (dumbbell ? Math.min(MAX_DOT_RADIUS, width / 2.0) : 0.0);
                Text highText = label(used++, highTexts.apply(i - lead), false);
                placeAtEnd(highText, frame, c, high, true, distance);
                highText.setOpacity(labels.applyAsDouble(i - lead) * weight.at(shown));
                Text lowText = label(used++, lowTexts.apply(i - lead), false);
                placeAtEnd(lowText, frame, c, low, false, distance);
                lowText.setOpacity(labels.applyAsDouble(i - lead) * weight.at(shown));
            }
        }
        hideLabels(used);
    }

    private final class Range extends Group {

        private final Region bar = new Region();
        private final Circle highDot = new Circle();
        private final Circle lowDot = new Circle();

        private Range() {
            setAutoSizeChildren(false);
            getStyleClass().add("range");
            bar.getStyleClass().add("bar");
            highDot.getStyleClass().add("dot");
            lowDot.getStyleClass().add("dot");
            getChildren().addAll(bar, lowDot, highDot);
        }

        private void place(CartesianFrame frame, double c, double high, double low, double width) {
            double size = dumbbell ? Math.min(STEM, width) : width;
            double start = Math.min(high, low);
            // A range of one value is still a dot.
            double length = Math.max(size, Math.abs(high - low));
            start -= (length - Math.abs(high - low)) / 2.0;
            if (frame.horizontal) {
                bar.resizeRelocate(start, c - size / 2.0, length, size);
            } else {
                bar.resizeRelocate(c - size / 2.0, start, size, length);
            }
            bar.setBackground(background);
            place(highDot, frame, c, high, width, color);
            place(lowDot, frame, c, low, width, lowColor);
        }

        private void place(Circle circle, CartesianFrame frame, double c, double v, double width, Color fill) {
            circle.setVisible(dumbbell);
            circle.setRadius(Math.min(MAX_DOT_RADIUS, width / 2.0));
            circle.setCenterX(frame.x(c, v));
            circle.setCenterY(frame.y(c, v));
            circle.setFill(fill);
        }
    }
}
