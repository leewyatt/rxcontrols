package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXCartesianSeries;
import javafx.collections.ObservableList;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntToDoubleFunction;

/**
 * What the plot keeps for a series of a Cartesian chart: the shown values and the nodes.
 */
abstract class CartesianMark {

    /** The distance of a value label from its mark. */
    static final double LABEL_GAP = 5.0;

    /** The part of the line height that the digits take. */
    private static final double LINE_SHARE = 0.75;

    final RXCartesianSeries series;
    final Group root = new Group();
    final Group labels = new Group();

    /** 1 for a visible series, 0 for one that is off or gone. */
    final Tween weight = new Tween(0.0);
    final TweenRow values = new TweenRow();
    final CartesianAxis axis;
    final boolean secondary;

    /** The group of series this one is piled up with, or {@code null}. */
    String stack;
    Color color;

    private boolean labelsInside;

    /** Whether the series is no longer in the data. */
    boolean gone;

    /** Whether nothing of it was shown before. */
    boolean fresh = true;

    /** Where each value starts and ends, stacked; index 0 is the first category that is drawn. */
    double[] base = {};
    double[] top = {};

    /** Whether a value is the last one of its stack in its direction. */
    boolean[] outermost = {};

    CartesianMark(RXCartesianSeries series, CartesianAxis axis, boolean secondary) {
        this.series = series;
        this.axis = axis;
        this.secondary = secondary;
        root.setAutoSizeChildren(false);
        root.setUserData(series);
        labels.setAutoSizeChildren(false);
    }

    /** Whether the settings still suit this mark; otherwise the plot builds a new one. */
    boolean suits(RXCartesianSeries series) {
        return series.isSecondaryAxis() == secondary;
    }

    /** Reads the series; the color is already set. */
    abstract void readLook();

    boolean aim(int count) {
        boolean visible = !gone && series.isVisible();
        return values.aim(row(series.getValues(), count)) | weight.aim(visible ? 1.0 : 0.0);
    }

    static double[] row(ObservableList<Number> numbers, int count) {
        double[] row = new double[count];
        Arrays.setAll(row, index -> value(numbers, index));
        return row;
    }

    /** The value of a category, or {@code NaN} for a missing one. */
    static double value(ObservableList<Number> numbers, int index) {
        Number number = index < numbers.size() ? numbers.get(index) : null;
        return number == null || !Double.isFinite(number.doubleValue()) ? Double.NaN : number.doubleValue();
    }

    void commit(int shift, int lead, IntToDoubleFunction progress, double overall) {
        values.commit(shift, lead, progress, fresh ? freshStart() : Double.NaN);
        weight.commit(overall);
        fresh = false;
    }

    /** The value a new series starts from, or {@code NaN} to start at the values. */
    abstract double freshStart();

    /** Sets the start of the entrance. */
    abstract void enter();

    void trim() {
        values.trim();
    }

    /** Where a value starts, for the range of the axis. */
    double lowTarget(int index) {
        return values.aimed(index);
    }

    /** Prepares the drawing of the given number of categories. */
    void size(int count) {
        if (base.length != count) {
            base = new double[count];
            top = new double[count];
            outermost = new boolean[count];
        }
    }

    /** Whether the series takes a part of the width of each category. */
    abstract boolean isColumn();

    /** The nodes of the categories, in their order, if the series is a {@linkplain #isColumn() column}. */
    List<Node> columns() {
        return root.getChildren();
    }

    /**
     * Places the bar of a category.
     *
     * @param region the bar
     * @param frame  the frame
     * @param c      the position of its first edge along the categories
     * @param width  its width
     * @param start  the position of one end
     * @param end    the position of the other end
     */
    static void placeBar(Region region, CartesianFrame frame, double c, double width, double start, double end) {
        boolean still = frame.slide == 0.0 && frame.span == Math.rint(frame.span) && width >= 3.0;
        double place = still ? Math.round(c) : c;
        double size = still ? Math.max(1.0, Math.round(width)) : width;
        double low = Math.min(start, end);
        double high = Math.max(start, end);
        // The names of the categories are right behind the lower end of the axis.
        if (frame.horizontal) {
            low = Math.max(low, frame.left);
            region.resizeRelocate(low, place, Math.max(0.0, high - low), size);
        } else {
            high = Math.min(high, frame.top + frame.height);
            region.resizeRelocate(place, low, size, Math.max(0.0, high - low));
        }
    }

    // ==================== Value labels ====================

    /**
     * Returns a label node, styled and with the text.
     *
     * @param position the position of the label in the series
     * @param content  the text
     * @param inside   whether it stands on its mark, in a color the caller sets
     * @return the node
     */
    final Text label(int position, String content, boolean inside) {
        if (inside != labelsInside) {
            labelsInside = inside;
            labels.getChildren().clear();
        }
        while (labels.getChildren().size() <= position) {
            Text text = new Text();
            text.getStyleClass().addAll("value-label", inside ? "inside" : "outside");
            text.setTextOrigin(VPos.CENTER);
            labels.getChildren().add(text);
            text.applyCss();
        }
        Text text = (Text) labels.getChildren().get(position);
        text.setText(ChartTexts.signInFront(content, labels));
        text.setVisible(true);
        return text;
    }

    final void hideLabels(int from) {
        for (int i = from; i < labels.getChildren().size(); i++) {
            labels.getChildren().get(i).setVisible(false);
        }
    }

    /** Returns the free room between a mark and its label. */
    double labelDistance() {
        return LABEL_GAP;
    }

    /**
     * Places a label at the end of a mark, or hides it where it does not fit.
     *
     * @param text     the label
     * @param frame    the frame
     * @param category the position along the categories
     * @param end      the position of the end of the mark
     * @param up       whether the mark points to higher values
     * @param distance the free room between them
     */
    static void placeAtEnd(Text text, CartesianFrame frame, double category, double end, boolean up, double distance) {
        double width = text.getLayoutBounds().getWidth();
        double height = text.getLayoutBounds().getHeight();
        if (frame.horizontal) {
            text.setX(up ? end + distance : end - distance - width);
            text.setY(category);
        } else {
            text.setX(category - width / 2.0);
            text.setY(up ? end - distance - height / 2.0 : end + distance + height / 2.0);
        }
        text.setVisible((frame.horizontal ? height * LINE_SHARE : width) <= frame.step()
                && frame.covers(category, end)
                && frame.holds(text.getX(), text.getY() - height / 2.0, width, height));
    }

    /** Returns the box around the digits of a label. */
    static Bounds digits(Text text) {
        double height = text.getLayoutBounds().getHeight() * LINE_SHARE;
        return new BoundingBox(text.getX(), text.getY() - height / 2.0, text.getLayoutBounds().getWidth(), height);
    }
}
