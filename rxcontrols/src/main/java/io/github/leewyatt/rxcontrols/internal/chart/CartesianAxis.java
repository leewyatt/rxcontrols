package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXValueAxis;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.shape.Line;
import javafx.scene.text.Text;
import javafx.util.StringConverter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * A value axis on the screen: its range, its tick labels and the grid lines. Range and
 * labels move with the transition of the plot; ticks that stay slide to their new place,
 * the others fade.
 */
final class CartesianAxis {

    private static final int MAX_INTERVALS = 100;
    private static final double LABEL_GAP = 8.0;
    private static final double TITLE_GAP = 8.0;
    private static final double MIN_LABEL_DISTANCE = 1.3;

    /** How far beyond the end of the axis a tick that slides in or out is gone. */
    private static final double FADE_DISTANCE = 12.0;

    final Group gridLines = new Group();
    final Group labels = new Group();

    private final RXValueAxis axis;
    private final boolean secondary;
    private final Text title = new Text();
    private final Map<Double, Tick> ticks = new TreeMap<>();
    private final Tween lower = new Tween(0.0);
    private final Tween upper = new Tween(1.0);
    private final Tween presence = new Tween(0.0);
    private NiceScale scale;
    private double spaceFrom;
    private double space;

    CartesianAxis(RXValueAxis axis, boolean secondary) {
        this.axis = axis;
        this.secondary = secondary;
        title.getStyleClass().add("axis-title");
        title.setTextOrigin(VPos.TOP);
        labels.getChildren().add(title);
    }

    // ==================== Range ====================

    /**
     * Aims the axis at the values of its series.
     *
     * @param extent the lowest and the highest value, {@code NaN} without any value, or {@code null} if
     *               no visible series uses the axis
     * @param grid   the axis whose grid this one shares, or {@code null}
     * @param shown  whether the axis shows
     * @return whether anything changes
     */
    boolean aim(double[] extent, CartesianAxis grid, boolean shown) {
        NiceScale next = scale;
        if (needsRange(extent, grid)) {
            next = range(extent == null ? new double[] {Double.NaN, Double.NaN} : extent, grid);
        }
        boolean first = scale == null;
        boolean changed = !next.equals(scale);
        scale = next;
        changed |= lower.aim(next.lower()) | upper.aim(next.upper()) | presence.aim(shown ? 1.0 : 0.0);
        title.setText(axis.getLabel() == null ? "" : axis.getLabel());
        if (first) {
            lower.commit(1.0);
            upper.commit(1.0);
        }
        Map<Double, Boolean> wanted = new LinkedHashMap<>();
        for (int i = 0; i <= next.intervals(); i++) {
            wanted.put(next.tick(i), true);
        }
        for (Double value : wanted.keySet()) {
            Tick tick = ticks.computeIfAbsent(value, this::createTick);
            tick.content = text(value);
            tick.label.setText(ChartTexts.signInFront(tick.content, labels));
        }
        for (Map.Entry<Double, Tick> entry : ticks.entrySet()) {
            changed |= entry.getValue().opacity.aim(wanted.containsKey(entry.getKey()) ? 1.0 : 0.0);
        }
        return changed;
    }

    /** Whether the range is worked out anew. Without any value it stays as long as it has the lines of the grid. */
    private boolean needsRange(double[] extent, CartesianAxis grid) {
        if (scale == null || hasSetRange()) {
            return true;
        }
        return extent != null
                && (!Double.isNaN(extent[0]) || grid != null && grid.scale.intervals() != scale.intervals());
    }

    /** Returns whether the application has set the range of the axis. */
    boolean hasSetRange() {
        double length = axis.getUpperBound() - axis.getLowerBound();
        return !axis.isAutoRanging() && length > 0.0 && Double.isFinite(length);
    }

    private NiceScale range(double[] extent, CartesianAxis grid) {
        double low = axis.getLowerBound();
        double high = axis.getUpperBound();
        if (hasSetRange()) {
            double unit = axis.getTickUnit();
            boolean usable = unit > 0.0 && (high - low) / unit <= MAX_INTERVALS;
            return new NiceScale(low, high, usable ? unit : NiceScale.of(low, high, false, NiceScale.INTERVALS).unit());
        }
        boolean zero = axis.isForceZeroInRange();
        if (grid == null) {
            return NiceScale.of(extent[0], extent[1], zero, NiceScale.INTERVALS);
        }
        NiceScale other = grid.scale;
        boolean sharesZero = zero && other.lower() <= 0.0 && other.upper() >= 0.0;
        int below = sharesZero ? (int) Math.round(-other.lower() / other.unit()) : -1;
        NiceScale next = NiceScale.aligned(extent[0], extent[1], zero, other.intervals(), below);
        // A set range need not end at a tick; this axis then ends as far behind its last one.
        return new NiceScale(next.lower(), next.lower() + (other.upper() - other.lower()) / other.unit() * next.unit(),
                next.unit());
    }

    private Tick createTick(double value) {
        Tick tick = new Tick();
        labels.getChildren().add(tick.label);
        gridLines.getChildren().add(tick.gridLine);
        return tick;
    }

    void commit(double progress) {
        lower.commit(progress);
        upper.commit(progress);
        presence.commit(progress);
        ticks.values().forEach(tick -> tick.opacity.commit(progress));
        drop(tick -> tick.opacity.isFaded());
        spaceFrom = space;
    }

    /** Stands still at the targets. */
    void arrive() {
        lower.startFrom(lower.target());
        upper.startFrom(upper.target());
        presence.startFrom(presence.target());
        ticks.values().forEach(tick -> tick.opacity.startFrom(tick.opacity.target()));
        spaceFrom = Double.NaN;
    }

    void settle() {
        drop(tick -> tick.opacity.target() == 0.0);
    }

    private void drop(Predicate<Tick> condition) {
        ticks.values().removeIf(tick -> {
            boolean gone = condition.test(tick);
            if (gone) {
                labels.getChildren().remove(tick.label);
                gridLines.getChildren().remove(tick.gridLine);
            }
            return gone;
        });
    }

    boolean isShown() {
        return presence.target() > 0.0;
    }

    /** Returns whether the axis has a second tick, which a set range may be too short for. */
    boolean hasInterval() {
        return scale.intervals() > 0;
    }

    /**
     * Returns the text of a value as the axis writes it.
     */
    String text(double value) {
        StringConverter<Number> formatter = axis.getTickLabelFormatter();
        return formatter == null ? ChartTexts.tick(value, scale.lower(), scale.unit()) : formatter.toString(value);
    }

    boolean hasFormatter() {
        return axis.getTickLabelFormatter() != null;
    }

    // ==================== Drawing ====================

    /**
     * Returns the room the labels take across the axis.
     */
    double measure(boolean horizontal, double progress) {
        double size = 0.0;
        if (axis.isTickLabelsVisible()) {
            for (Tick tick : ticks.values()) {
                if (tick.opacity.target() > 0.0) {
                    size = Math.max(size, horizontal ? tick.label.getLayoutBounds().getHeight()
                            : tick.label.getLayoutBounds().getWidth());
                }
            }
            size += LABEL_GAP;
        }
        double target = Math.ceil(size) * presence.target();
        space = progress >= 1.0 || Double.isNaN(spaceFrom) ? target : spaceFrom + (target - spaceFrom) * progress;
        return space;
    }

    /**
     * Returns the height of the row with the title.
     */
    double titleHeight() {
        return title.getText().isEmpty() || presence.target() == 0.0 ? 0.0
                : title.getLayoutBounds().getHeight() + TITLE_GAP;
    }

    double position(double value, CartesianFrame frame, double progress) {
        return frame.value(value, lower.at(progress), upper.at(progress));
    }

    /** The place bars and areas start from: zero, or the end of the axis next to it. */
    double baseline(double progress) {
        double low = lower.at(progress);
        double high = upper.at(progress);
        return Math.max(low, Math.min(high, 0.0));
    }

    void draw(CartesianFrame frame, double progress, boolean grid, double fullWidth, double fullHeight) {
        double shown = presence.at(progress);
        labels.setVisible(shown > 0.0);
        gridLines.setVisible(grid && shown > 0.0);
        double length = frame.horizontal ? frame.width : frame.height;
        double low = lower.at(progress);
        double high = upper.at(progress);
        double distance = high > low ? length * scale.unit() / (high - low) : length;
        int every = 1;
        for (Tick tick : ticks.values()) {
            double size = frame.horizontal ? tick.label.getLayoutBounds().getWidth() + LABEL_GAP
                    : tick.label.getLayoutBounds().getHeight() * MIN_LABEL_DISTANCE;
            every = Math.max(every, (int) Math.ceil(size / Math.max(1.0, distance) - 0.01));
        }
        int index = 0;
        for (Map.Entry<Double, Tick> entry : ticks.entrySet()) {
            Tick tick = entry.getValue();
            double value = entry.getKey();
            double position = frame.value(value, low, high);
            boolean fits = tick.opacity.target() == 0.0 || index++ % every == 0;
            double start = frame.horizontal ? frame.left : frame.top;
            double beyond = Math.max(start - position, position - start - length);
            double opacity = tick.opacity.at(progress) * shown * Math.max(0.0, 1.0 - Math.max(0.0, beyond)
                    / FADE_DISTANCE);
            // The chart may have been turned around since the texts were made.
            tick.label.setText(ChartTexts.signInFront(tick.content, labels));
            tick.label.setOpacity(opacity);
            tick.label.setVisible(axis.isTickLabelsVisible() && fits);
            tick.gridLine.setOpacity(opacity);
            double crisp = Math.floor(position) + 0.5;
            if (frame.horizontal) {
                tick.placeLine(crisp, frame.top, crisp, frame.top + frame.height);
                tick.label.setX(position - tick.label.getLayoutBounds().getWidth() / 2.0);
                tick.label.setY(secondary ? frame.top - LABEL_GAP - tick.label.getLayoutBounds().getHeight() / 2.0
                        : frame.top + frame.height + LABEL_GAP + tick.label.getLayoutBounds().getHeight() / 2.0);
            } else {
                tick.placeLine(frame.left, crisp, frame.left + frame.width, crisp);
                tick.label.setX(secondary ? frame.left + frame.width + LABEL_GAP
                        : frame.left - LABEL_GAP - tick.label.getLayoutBounds().getWidth());
                tick.label.setY(position);
            }
        }
        title.setOpacity(shown);
        double titleWidth = title.getLayoutBounds().getWidth();
        boolean end = secondary || frame.horizontal;
        title.setX(end ? fullWidth - titleWidth : 0.0);
        title.setY(frame.horizontal && !secondary ? fullHeight - title.getLayoutBounds().getHeight() : 0.0);
    }

    private static final class Tick {

        private final Text label = new Text();
        private final Line gridLine = new Line();
        private final Tween opacity = new Tween(0.0);
        private String content;

        private Tick() {
            label.getStyleClass().add("tick-label");
            label.setTextOrigin(VPos.CENTER);
            gridLine.getStyleClass().add("grid-line");
        }

        private void placeLine(double x1, double y1, double x2, double y2) {
            gridLine.setStartX(x1);
            gridLine.setStartY(y1);
            gridLine.setEndX(x2);
            gridLine.setEndY(y2);
        }
    }
}
