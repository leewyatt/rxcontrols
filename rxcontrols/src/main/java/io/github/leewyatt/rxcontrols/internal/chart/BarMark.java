package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXBarSeries;
import javafx.geometry.Insets;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Paint;
import javafx.scene.text.Text;

import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

/**
 * Draws a bar series, one node per bar.
 */
final class BarMark extends CartesianMark {

    private static final double LOW_OPACITY = 0.65;
    private static final double STACK_GAP = 2.0;

    private final RXBarSeries bar;
    private final boolean horizontal;
    private Paint upFill;
    private Paint downFill;
    private double radius = -1.0;
    private Background up;
    private Background down;
    private Background plain;

    BarMark(RXBarSeries series, CartesianAxis axis, boolean secondary, boolean horizontal) {
        super(series, axis, secondary);
        this.bar = series;
        this.horizontal = horizontal;
        root.getStyleClass().add("bar-series");
    }

    @Override
    boolean isColumn() {
        return true;
    }

    @Override
    void readLook() {
        String group = bar.getStackGroup();
        stack = group == null ? null : "bar/" + secondary + "/" + group;
        // A gradient in every part of a stack would blur where one ends and the next starts.
        upFill = stack != null ? color : ChartColors.gradient(color, ChartColors.fade(color, LOW_OPACITY), horizontal);
        downFill = stack != null ? color : ChartColors.gradient(ChartColors.fade(color, LOW_OPACITY), color,
                horizontal);
        radius = -1.0;
    }

    @Override
    double freshStart() {
        return 0.0;
    }

    @Override
    void enter() {
        values.startFrom(index -> 0.0);
    }

    // ==================== Drawing ====================

    /**
     * Draws the bars.
     *
     * @param frame  the frame
     * @param lead   the number of categories before the first
     * @param offset the start of the bar from the middle of its category
     * @param width  the width of the bar
     * @param corner the radius of the free end
     * @param shown  the progress of the axis
     * @param labels the opacity of the value label of each category
     * @param texts  the texts of the value labels
     */
    void draw(CartesianFrame frame, int lead, double offset, double width, double corner, double shown,
              IntToDoubleFunction labels, IntFunction<String> texts) {
        prepare(Math.min(corner, width / 2.0));
        while (root.getChildren().size() < top.length) {
            Region region = new Region();
            region.getStyleClass().add("bar");
            root.getChildren().add(region);
        }
        root.getChildren().remove(top.length, root.getChildren().size());
        boolean still = frame.slide == 0.0 && frame.span == Math.rint(frame.span) && width >= 3.0;
        double baseline = axis.baseline(shown);
        int used = 0;
        for (int i = 0; i < top.length; i++) {
            Region region = (Region) root.getChildren().get(i);
            if (Double.isNaN(top[i]) || width <= 0.0) {
                region.setVisible(false);
                continue;
            }
            boolean upward = top[i] >= base[i];
            double start = axis.position(base[i] == 0.0 ? baseline : base[i], frame, shown);
            double end = axis.position(top[i], frame, shown);
            if (stack != null && base[i] != 0.0) {
                double gap = Math.min(STACK_GAP, Math.abs(end - start) / 2.0);
                start += Math.signum(end - start) * gap;
            }
            double c = frame.category(i - lead) + offset;
            double place = still ? Math.round(c) : c;
            double size = still ? Math.max(1.0, Math.round(width)) : width;
            // The names of the categories are right behind the lower end of the axis.
            double low = Math.min(start, end);
            double high = Math.max(start, end);
            if (frame.horizontal) {
                low = Math.max(low, frame.left);
            } else {
                high = Math.min(high, frame.top + frame.height);
            }
            double length = Math.max(0.0, high - low);
            region.setVisible(length > 0.0 && top[i] != base[i]);
            if (frame.horizontal) {
                region.resizeRelocate(low, place, length, size);
            } else {
                region.resizeRelocate(place, low, size, length);
            }
            region.setBackground(!outermost[i] ? plain : upward ? up : down);
            // A bar of 0 cannot be seen, but its label tells it from a missing value.
            if (bar.isValueLabelsVisible() && i >= lead) {
                Text text = label(used++, texts.apply(i - lead), stack != null);
                text.setOpacity(labels.applyAsDouble(i - lead) * weight.at(shown));
                if (stack == null) {
                    placeAtEnd(text, frame, c + width / 2.0, end, upward, labelDistance());
                } else {
                    placeInside(text, frame, c + width / 2.0, low + length / 2.0, length, width);
                }
            }
        }
        hideLabels(used);
    }

    private void placeInside(Text text, CartesianFrame frame, double c, double middle, double length, double width) {
        double textWidth = text.getLayoutBounds().getWidth();
        double textHeight = text.getLayoutBounds().getHeight();
        text.setX(frame.x(c, middle) - textWidth / 2.0);
        text.setY(frame.y(c, middle));
        text.setFill(ChartColors.ink(color));
        double along = frame.horizontal ? textWidth : textHeight;
        double across = frame.horizontal ? textHeight : textWidth;
        text.setVisible(along + 4.0 <= length && across <= width + 2.0 && frame.covers(c, middle));
    }

    private void prepare(double corner) {
        if (corner == radius) {
            return;
        }
        radius = corner;
        CornerRadii high = horizontal ? new CornerRadii(0.0, corner, corner, 0.0, false)
                : new CornerRadii(corner, corner, 0.0, 0.0, false);
        CornerRadii low = horizontal ? new CornerRadii(corner, 0.0, 0.0, corner, false)
                : new CornerRadii(0.0, 0.0, corner, corner, false);
        up = new Background(new BackgroundFill(upFill, high, Insets.EMPTY));
        down = new Background(new BackgroundFill(downFill, low, Insets.EMPTY));
        plain = new Background(new BackgroundFill(color, CornerRadii.EMPTY, Insets.EMPTY));
    }
}
