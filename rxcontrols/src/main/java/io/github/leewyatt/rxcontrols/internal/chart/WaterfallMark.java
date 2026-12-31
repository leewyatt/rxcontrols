package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXWaterfallSeries;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

/**
 * Draws a waterfall series: per category a bar from the running total before it to the one
 * after it, and a line on to the next bar.
 */
final class WaterfallMark extends FloatingMark {

    private final RXWaterfallSeries waterfall;
    private final Group bars = new Group();
    private final Path connectors = new Path();
    private final boolean horizontal;
    private double[] changes = {};
    private boolean[] totals = {};
    private Color increase;
    private Color decrease;
    private double radius = -1.0;
    private Background[] rising;
    private Background[] falling;

    WaterfallMark(RXWaterfallSeries series, CartesianAxis axis, boolean secondary, boolean horizontal) {
        super(series, axis, secondary);
        this.waterfall = series;
        this.horizontal = horizontal;
        bars.setAutoSizeChildren(false);
        connectors.getStyleClass().add("connectors");
        root.getStyleClass().add("waterfall-series");
        root.getChildren().addAll(connectors, bars);
    }

    @Override
    List<Node> columns() {
        return bars.getChildren();
    }

    @Override
    void readLook() {
        radius = -1.0;
        connectors.setVisible(waterfall.isConnectorsVisible());
    }

    /** Sets the colors for the two directions; that of the totals is the color of the series. */
    void setDirectionColors(Color increase, Color decrease) {
        this.increase = increase;
        this.decrease = decrease;
    }

    @Override
    boolean aim(int count) {
        changes = row(series.getValues(), count);
        totals = new boolean[count];
        double[] from = new double[count];
        double[] to = new double[count];
        double level = 0.0;
        // Without any value there is no total either.
        boolean empty = Arrays.stream(changes).allMatch(Double::isNaN);
        for (int i = 0; i < count; i++) {
            totals[i] = waterfall.getTotalIndices().contains(i);
            boolean missing = Double.isNaN(changes[i]);
            if (totals[i] && !empty) {
                level = missing ? level : changes[i];
                to[i] = level;
            } else if (missing) {
                from[i] = Double.NaN;
                to[i] = Double.NaN;
            } else {
                from[i] = level;
                level += changes[i];
                to[i] = level;
            }
        }
        return starts.aim(from) | values.aim(to) | weight.aim(!gone && series.isVisible() ? 1.0 : 0.0);
    }

    @Override
    void enter() {
        starts.startFrom(starts::target);
        values.startFrom(starts::target);
    }

    // ==================== Data ====================

    boolean isTotal(int index) {
        return index < totals.length && totals[index];
    }

    double change(int index) {
        return changes[index];
    }

    /** The color of the bar of a category. */
    Color color(int index) {
        return isTotal(index) ? color : changes[index] < 0.0 ? decrease : increase;
    }

    /** Whether the bar of a category grows towards higher values. */
    private boolean isUp(int index) {
        return isTotal(index) ? values.target(index) >= 0.0 : !(changes[index] < 0.0);
    }

    // ==================== Drawing ====================

    /**
     * Draws the bars and the lines between them.
     *
     * @param frame   the frame
     * @param lead    the number of categories before the first
     * @param offset  the start of the bar from the middle of its category
     * @param width   the width of the bar
     * @param corner  the radius of the end a bar grows to
     * @param shown   the progress of the axis
     * @param arrival how far each category has come in the entrance
     * @param texts   the texts of the value labels
     */
    void draw(CartesianFrame frame, int lead, double offset, double width, double corner, double shown,
              IntToDoubleFunction arrival, IntFunction<String> texts) {
        prepare(Math.min(corner, width / 2.0));
        while (bars.getChildren().size() < top.length) {
            Region region = new Region();
            region.getStyleClass().add("bar");
            bars.getChildren().add(region);
        }
        bars.getChildren().remove(top.length, bars.getChildren().size());
        List<PathElement> lines = new ArrayList<>();
        int before = -1;
        int used = 0;
        for (int i = 0; i < top.length; i++) {
            Region region = (Region) bars.getChildren().get(i);
            boolean present = !Double.isNaN(top[i]) && !Double.isNaN(base[i]) && width > 0.0;
            region.setVisible(present);
            if (!present) {
                continue;
            }
            int index = i - lead;
            double start = axis.position(base[i], frame, shown);
            double end = axis.position(top[i], frame, shown);
            double c = frame.category(index) + offset;
            placeBar(region, frame, c, width, start, end);
            region.setVisible(top[i] != base[i] && region.getWidth() > 0.0 && region.getHeight() > 0.0);
            region.setBackground(background(index, top[i] >= base[i]));
            if (before >= 0) {
                connect(frame, before, i, lead, offset, width, shown, index < 0 ? 1.0 : arrival.applyAsDouble(index),
                        lines);
            }
            before = i;
            if (waterfall.isValueLabelsVisible() && index >= 0) {
                Text text = label(used++, texts.apply(index), false);
                text.setOpacity(arrival.applyAsDouble(index) * weight.at(shown));
                boolean up = isUp(index);
                placeAtEnd(text, frame, c + width / 2.0, end, up, labelDistance());
                if (!text.isVisible() && !up) {
                    // At the lower end of the axis there may be no room below the bar.
                    placeAtEnd(text, frame, c + width / 2.0, start, true, labelDistance());
                }
            }
        }
        hideLabels(used);
        connectors.getElements().setAll(lines);
    }

    /** Adds the line from the end of a bar to the next bar, which it reaches as that one starts to grow. */
    private void connect(CartesianFrame frame, int from, int to, int lead, double offset, double width, double shown,
                         double arrival, List<PathElement> lines) {
        double v = Math.floor(axis.position(top[from], frame, shown)) + 0.5;
        double first = frame.category(from - lead) + offset + width;
        double last = frame.category(to - lead) + offset;
        double reached = first + (last - first) * Math.min(1.0, arrival * 2.0);
        if (last > first && reached > first) {
            lines.add(new MoveTo(frame.x(first, v), frame.y(first, v)));
            lines.add(new LineTo(frame.x(reached, v), frame.y(reached, v)));
        }
    }

    private Background background(int index, boolean up) {
        // A category that moves out has no data any more.
        int kind = index < 0 ? up ? 1 : 2 : isTotal(index) ? 0 : changes[index] < 0.0 ? 2 : 1;
        return (up ? rising : falling)[kind];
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
        List<Color> colors = List.of(color, increase, decrease);
        rising = colors.stream().map(fill -> filled(fill, high)).toArray(Background[]::new);
        falling = colors.stream().map(fill -> filled(fill, low)).toArray(Background[]::new);
    }

    private static Background filled(Color fill, CornerRadii radii) {
        return new Background(new BackgroundFill(fill, radii, Insets.EMPTY));
    }
}
