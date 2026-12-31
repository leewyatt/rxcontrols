package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Draws the values of an {@link RXSparkline} with a few paths, however many there are. It is
 * not managed, so that a transition lays out neither the table nor the card around it.
 */
public final class SparklinePlot extends AnimatedPlot {

    /** What the sparkline offers. */
    public interface Host extends PlotMotion {

        /**
         * Returns the color to draw with.
         *
         * @return the color
         */
        Color color();

        /**
         * Takes the index of the value under the pointer.
         *
         * @param index the index, or -1 for none
         */
        void setHoveredIndex(int index);
    }

    private static final double POINT_RADIUS = 2.5;
    private static final double EXTREME_RADIUS = 2.0;
    private static final double AREA_OPACITY = 0.4;
    private static final double DIMMED = 0.45;
    private static final double BAR_SHARE = 0.7;
    private static final double MAX_BAR_WIDTH = 24.0;

    /** The least distance of two values with a curve between them; a shorter one looks straight and draws slower. */
    private static final double MIN_CURVE_STEP = 4.0;

    private final RXSparkline sparkline;
    private final Host host;
    private final Path area = new Path();
    private final Path line = new Path();
    private final Path bars = new Path();
    private final Path points = new Path();
    private final Rectangle clip = new Rectangle();

    private final CartesianFrame frame = new CartesianFrame();
    private final TweenRow values = new TweenRow();
    private final Tween lower = new Tween(0.0);
    private final Tween upper = new Tween(1.0);
    private final Tween span = new Tween(0.0);
    private final Tween slide = new Tween(0.0);
    private final Tween reveal = new Tween(1.0);

    private ObservableList<Number> source;
    private double[] current = {};
    private double[] next = {};
    private boolean stale = true;
    private RXSparkline.Type type;
    private Color color;

    // How many values left the data since the last commit, and how many are still moving out.
    private int shift;
    private int lead;
    private int hovered = -1;

    /**
     * Creates the plot.
     *
     * @param sparkline the sparkline
     * @param host      what it offers
     */
    public SparklinePlot(RXSparkline sparkline, Host host) {
        super(host);
        this.sparkline = sparkline;
        this.host = host;
        setManaged(false);
        area.getStyleClass().add("area");
        line.getStyleClass().add("line");
        bars.getStyleClass().add("bars");
        points.getStyleClass().add("points");
        area.setStroke(null);
        line.setFill(null);
        bars.setStroke(null);
        points.setStroke(null);
    }

    // ==================== Data ====================

    /** Reads the data and the settings again before the next drawing. */
    public void refresh() {
        stale = true;
        requestLayout();
        // The request of a node that is not managed goes no further than to a cell of a JavaFX list
        // that has asked for layout itself; that of the sparkline goes up to the scene.
        sparkline.requestLayout();
    }

    /** {@inheritDoc} */
    @Override
    protected void prepare() {
        if (stale) {
            stale = false;
            sync();
        }
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return current.length > 0;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        readLook();
        ObservableList<Number> data = sparkline.getData();
        next = data == null ? new double[0] : CartesianMark.row(data, data.size());
        boolean other = data != source;
        source = data;
        shift = other ? 0 : findShift(current, next);
        boolean changed = values.aim(next) | aimRange() | span.aim(next.length) | shift > 0;
        if (other) {
            // Another list is another subject, for example another row of a table: nothing leads from one to the other.
            jump();
            return false;
        }
        return changed;
    }

    private void readLook() {
        RXSparkline.Type wanted = sparkline.getType() == null ? RXSparkline.Type.LINE : sparkline.getType();
        if (wanted != type) {
            type = wanted;
            getChildren().setAll(switch (type) {
                case LINE -> List.of(line, points);
                case AREA -> List.of(area, line, points);
                case BAR -> List.of(bars, points);
            });
        }
        if (!host.color().equals(color)) {
            color = host.color();
            area.setFill(ChartColors.gradient(ChartColors.fade(color, AREA_OPACITY), ChartColors.fade(color, 0.02),
                    false));
            line.setStroke(color);
            bars.setFill(color);
            points.setFill(color);
        }
    }

    /** Aims at the fixed range, or at that of the values. */
    private boolean aimRange() {
        double low = sparkline.getLowerBound();
        double high = sparkline.getUpperBound();
        if (sparkline.isAutoRanging() || !(low < high && Double.isFinite(high - low))) {
            low = Arrays.stream(next).filter(Double::isFinite).min().orElse(0.0);
            high = Arrays.stream(next).filter(Double::isFinite).max().orElse(1.0);
            if (type == RXSparkline.Type.BAR) {
                low = Math.min(0.0, low);
                high = Math.max(0.0, high);
            }
            if (low == high) {
                // Equal values run through the middle; bars of zero stand at the bottom.
                double room = Math.max(1.0, Math.abs(low));
                low -= type == RXSparkline.Type.BAR ? 0.0 : room;
                high += room;
            }
        }
        return lower.aim(low) | upper.aim(high);
    }

    /**
     * Finds how far a moving window went on: by how many values at the start of the former ones
     * the next ones go on from them.
     */
    static int findShift(double[] former, double[] next) {
        for (int shift = 0; shift < former.length; shift++) {
            int common = Math.min(former.length - shift, next.length);
            // A few equal values may be a coincidence.
            if (common == 0 || common * 2 < next.length) {
                return 0;
            }
            if (Arrays.equals(former, shift, shift + common, next, 0, common)) {
                return shift;
            }
        }
        return 0;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double progress = progress();
        double slideNow = slide.at(progress);
        int before = Math.max(1, current.length);
        int newLead = Math.min(lead + shift, (int) Math.ceil(slideNow + shift));
        values.commit(shift, newLead, index -> valueProgress(index, before), Double.NaN);
        lead = newLead;
        slide.commit(progress);
        slide.startFrom(slideNow + shift);
        for (Tween tween : List.of(lower, upper, span, reveal)) {
            tween.commit(progress);
        }
        if (current.length == 0) {
            arrive();
        }
        current = next;
    }

    private void jump() {
        values.commit(0, 0, index -> 1.0, Double.NaN);
        lead = 0;
        for (Tween tween : List.of(lower, upper, span)) {
            tween.commit(1.0);
        }
        arrive();
        current = next;
        // The entrance, or a change of the former list, may still be under way.
        values.startFrom(values::target);
        reveal.startFrom(1.0);
    }

    private void arrive() {
        slide.startFrom(0.0);
        for (Tween tween : List.of(lower, upper, span)) {
            tween.startFrom(tween.target());
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        settle();
        arrive();
        // Bars grow; a line is uncovered from the first value to the last.
        boolean growing = type == RXSparkline.Type.BAR;
        double floor = RXMath.clamp(0.0, lower.target(), upper.target());
        values.startFrom(index -> growing ? floor : values.target(index));
        reveal.startFrom(growing ? 1.0 : 0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        if (lead > 0) {
            values.trim();
            lead = 0;
        }
    }

    // ==================== Drawing ====================

    /** Draws a step of a transition right away, so that no cell around the sparkline is laid out for it. */
    @Override
    protected void redraw() {
        super.redraw();
        // New data waits for the layout of this frame, which draws the step as well.
        if (!stale) {
            layout();
        }
    }

    private double valueProgress(int index, int count) {
        return type == RXSparkline.Type.BAR ? progress(Math.max(0, index), count) : progress();
    }

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        double progress = progress();
        boolean bar = type == RXSparkline.Type.BAR;
        double inset = bar ? 0.0 : POINT_RADIUS;
        frame.left = inset;
        frame.top = inset;
        frame.width = Math.max(0.0, width - 2.0 * inset);
        frame.height = Math.max(0.0, height - 2.0 * inset);
        frame.pad = bar ? 0.5 : 0.0;
        frame.slide = slide.at(progress);
        frame.span = span.at(progress);
        if (bar) {
            List<PathElement> elements = new ArrayList<>();
            for (int i = -lead; i < current.length; i++) {
                addBar(elements, i);
            }
            bars.getElements().setAll(elements);
        } else {
            drawLine(height);
        }
        drawPoints();
        boolean moving = !isSettled()
                && (reveal.at(progress) < 1.0 || frame.slide > 0.0 || frame.span != span.target());
        clip.setWidth(width * reveal.at(progress));
        clip.setHeight(height);
        setClip(moving ? clip : null);
    }

    /** The position of a value; what is beyond a fixed range is drawn at its edge. */
    private double position(double value) {
        double low = lower.at(progress());
        double high = upper.at(progress());
        return frame.value(RXMath.clamp(value, low, high), low, high);
    }

    private double shown(int index) {
        return values.at(index, valueProgress(index, current.length));
    }

    private void addBar(List<PathElement> elements, int index) {
        double value = shown(index);
        if (Double.isNaN(value) || frame.width <= 0.0) {
            return;
        }
        double step = frame.step();
        double size = Math.max(1.0, Math.min(MAX_BAR_WIDTH, Math.rint(step * BAR_SHARE)));
        double left = frame.category(index) - size / 2.0;
        if (frame.slide == 0.0 && step >= 2.0) {
            left = snapPositionX(left);
        }
        double end = snapPositionY(position(value));
        double start = snapPositionY(position(0.0));
        if (Math.abs(end - start) < 1.0) {
            // A value of zero is still a value.
            start = Math.min(frame.height, start + 1.0);
            end = start - 1.0;
        }
        elements.add(new MoveTo(left, start));
        elements.add(new LineTo(left, end));
        elements.add(new LineTo(left + size, end));
        elements.add(new LineTo(left + size, start));
        elements.add(new ClosePath());
    }

    private void drawLine(double floor) {
        List<PathElement> lineElements = new ArrayList<>();
        List<PathElement> areaElements = new ArrayList<>();
        int from = -lead;
        while (from < current.length) {
            int to = from;
            while (to < current.length && !Double.isNaN(shown(to))) {
                to++;
            }
            if (to - from > 1) {
                addRun(from, to, floor, lineElements, areaElements);
            }
            from = to + 1;
        }
        line.getElements().setAll(lineElements);
        area.getElements().setAll(areaElements);
    }

    private void addRun(int from, int to, double floor, List<PathElement> lineElements,
                        List<PathElement> areaElements) {
        int count = to - from;
        double[] c = new double[count];
        double[] v = new double[count];
        for (int i = 0; i < count; i++) {
            c[i] = frame.category(from + i);
            v[i] = position(shown(from + i));
        }
        boolean dense = LineShapes.isDense(c);
        if (dense) {
            count = LineShapes.thin(c, v, new double[count]);
        }
        boolean smooth = sparkline.isSmooth() && !dense && frame.step() >= MIN_CURVE_STEP;
        double[] slopes = smooth ? SmoothCurve.slopes(c, v, count) : new double[count];
        lineElements.add(new MoveTo(c[0], v[0]));
        LineShapes.curve(frame, c, v, slopes, count, smooth, lineElements);
        if (type == RXSparkline.Type.AREA) {
            areaElements.add(new MoveTo(c[0], floor));
            areaElements.add(new LineTo(c[0], v[0]));
            LineShapes.curve(frame, c, v, slopes, count, smooth, areaElements);
            areaElements.add(new LineTo(c[count - 1], floor));
            areaElements.add(new ClosePath());
        }
    }

    /** Draws the values that stand out: dots on a line, or bars in the full color over the dimmed ones. */
    private void drawPoints() {
        List<PathElement> elements = new ArrayList<>();
        int last = current.length - 1;
        int marked = hovered >= 0 ? hovered : sparkline.isLastPointVisible() ? last : -1;
        if (sparkline.isExtremePointsVisible()) {
            addPoint(elements, extreme(1.0), EXTREME_RADIUS);
            addPoint(elements, extreme(-1.0), EXTREME_RADIUS);
        }
        addPoint(elements, marked, POINT_RADIUS);
        if (type != RXSparkline.Type.BAR) {
            // A value between two missing ones has no line to show it.
            for (int i = 0; i <= last; i++) {
                if ((i == 0 || Double.isNaN(current[i - 1])) && (i == last || Double.isNaN(current[i + 1]))) {
                    addPoint(elements, i, EXTREME_RADIUS);
                }
            }
        }
        points.getElements().setAll(elements);
        bars.setOpacity(elements.isEmpty() ? 1.0 : DIMMED);
    }

    private void addPoint(List<PathElement> elements, int index, double radius) {
        if (index < 0 || index >= current.length || Double.isNaN(shown(index))) {
            return;
        }
        if (type == RXSparkline.Type.BAR) {
            addBar(elements, index);
        } else {
            RingShapes.circle(elements, frame.category(index), position(shown(index)), radius);
        }
    }

    /** The index of the highest value, or of the lowest with the sign -1. */
    private int extreme(double sign) {
        int found = -1;
        for (int i = 0; i < current.length; i++) {
            if (!Double.isNaN(current[i]) && (found < 0 || sign * current[i] > sign * current[found])) {
                found = i;
            }
        }
        return found;
    }

    // ==================== Pointer ====================

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        int last = current.length - 1;
        showHovered(last < 0 ? -1 : (int) Math.round(RXMath.clamp(frame.index(x), 0.0, last)));
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        showHovered(-1);
    }

    private void showHovered(int index) {
        if (index != hovered) {
            hovered = index;
            drawPoints();
            host.setHoveredIndex(index);
        }
    }
}
