package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXChartItem;
import io.github.leewyatt.rxcontrols.RXDonutChart;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.collections.ObservableList;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Path;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Draws the slices of an {@link RXDonutChart} and the total in its hole.
 */
public final class DonutPlot extends ChartPlot {

    private static final double DIMMED = 0.45;
    private static final double MAX_HOLE = 0.95;

    private final RXDonutChart chart;
    private final Path track = new Path();
    private final VBox total = new VBox();
    private final Text totalValue = new Text();
    private final Text totalCaption = new Text();
    private final List<Slice> slices = new ArrayList<>();
    private final Tween sweep = new Tween(360.0);
    private Node center;
    private boolean itemsChanged;

    // The drawn ring, for finding the slice under the pointer.
    private double centerX;
    private double centerY;
    private double outer;
    private double inner;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public DonutPlot(RXDonutChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
        // Like a clock face, a ring is not mirrored.
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        track.getStyleClass().add("track");
        total.getStyleClass().add("total");
        totalValue.getStyleClass().add("value");
        totalCaption.getStyleClass().add("caption");
        total.getChildren().addAll(totalValue, totalCaption);
        total.setMouseTransparent(true);
        getChildren().addAll(track, total);
    }

    // ==================== Data ====================

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return chart.getData() != null && !chart.getData().isEmpty();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        ObservableList<RXChartItem> items = chart.getData();
        itemsChanged = ItemMark.match(slices, items == null ? List.of() : items, Slice::new);
        boolean changed = itemsChanged;
        for (Slice slice : slices) {
            int index = items == null ? -1 : items.indexOf(slice.item);
            if (index >= 0) {
                slice.color = context.color(index, slice.item.getColor());
                slice.root.setFill(slice.color);
                slice.root.setStroke(slice.color);
            }
            changed |= slice.amount.aim(index < 0 ? 0.0 : ItemMark.drawnValue(slice.item));
        }
        if (itemsChanged) {
            showSlices();
        }
        readCenter();
        return changed;
    }

    private void showSlices() {
        List<Node> nodes = new ArrayList<>();
        nodes.add(track);
        slices.forEach(slice -> nodes.add(slice.root));
        if (center != null) {
            nodes.add(center);
        }
        nodes.add(total);
        showNodes(nodes);
    }

    private void readCenter() {
        if (chart.getCenterContent() != center) {
            center = chart.getCenterContent();
            showSlices();
        }
        total.setVisible(center == null && chart.isTotalVisible());
        String text = chart.getTotalText();
        boolean named = text != null && !text.isEmpty();
        totalCaption.setText(named ? text : "");
        totalCaption.setVisible(named);
        totalCaption.setManaged(named);
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        slices.forEach(slice -> slice.amount.commit(progress()));
        sweep.commit(progress());
        double shown = slices.stream().mapToDouble(slice -> slice.amount.at(0.0)).sum();
        drop(slice -> slice.gone && slice.amount.at(0.0) <= shown * Tween.FADED);
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        slices.forEach(slice -> slice.amount.startFrom(slice.amount.target()));
        sweep.startFrom(0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(slice -> slice.gone);
    }

    private void drop(Predicate<Slice> condition) {
        if (slices.removeIf(condition)) {
            showSlices();
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        ObservableList<RXChartItem> items = chart.getData();
        if (items == null) {
            return List.of();
        }
        List<LegendEntry> entries = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            RXChartItem item = items.get(i);
            entries.add(new LegendEntry(item, item.getName(), context.color(i, item.getColor()),
                    item.visibleProperty()));
        }
        return entries;
    }

    // ==================== Drawing ====================

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        centerX = width / 2.0;
        centerY = height / 2.0;
        outer = Math.max(0.0, Math.min(width, height) / 2.0);
        inner = outer * RXMath.clamp(chart.getHoleRatio(), 0.0, MAX_HOLE);
        double progress = progress();
        double sum = 0.0;
        int drawn = 0;
        for (Slice slice : slices) {
            double value = slice.amount.at(progress);
            sum += value;
            drawn += value > 0.0 ? 1 : 0;
        }

        RingShapes.slice(track, centerX, centerY, inner, outer, 0.0, 360.0, 0.0, 0.0);
        track.setVisible(sum <= 0.0 || sweep.at(progress) < 360.0);
        double turn = (chart.isClockwise() ? -1.0 : 1.0) * sweep.at(progress);
        double angle = chart.getStartAngle();
        double gap = drawn > 1 ? Math.max(0.0, chart.getSliceGap()) : 0.0;
        double corner = Math.max(0.0, chart.getSliceRadius());
        for (Slice slice : slices) {
            double value = slice.amount.at(progress);
            slice.start = angle;
            slice.sweep = sum > 0.0 ? turn * value / sum : 0.0;
            // The edge of a gap fades in with a slice that grows from nothing.
            RingShapes.slice(slice.root, centerX, centerY, inner, outer, slice.start, slice.sweep, gap, corner);
            angle += slice.sweep;
        }

        double box = inner * Math.sqrt(2.0);
        if (center != null) {
            center.autosize();
            if (center.isResizable()) {
                center.resize(Math.min(box, center.prefWidth(-1.0)), Math.min(box, center.prefHeight(-1.0)));
            }
            center.relocate(centerX - center.getLayoutBounds().getWidth() / 2.0,
                    centerY - center.getLayoutBounds().getHeight() / 2.0);
        } else if (total.isVisible()) {
            totalValue.setText(context.valueText(shownTotal(sum, progress)));
            double w = total.prefWidth(-1.0);
            double h = total.prefHeight(-1.0);
            // The hole of a small ring, or of a pie, has no room for a text.
            total.setOpacity(w <= inner * 2.0 && h <= box ? 1.0 : 0.0);
            total.resizeRelocate(snapPositionX(centerX - w / 2.0), snapPositionY(centerY - h / 2.0), w, h);
        }
    }

    /** The sum of the moment, counting up while the ring opens. */
    private double shownTotal(double sum, double progress) {
        double target = slices.stream().mapToDouble(slice -> slice.amount.target()).sum();
        return isSettled() ? target : ChartTexts.counting(sum * sweep.at(progress) / 360.0, target);
    }

    // ==================== Pointer ====================

    private Slice sliceAt(double x, double y) {
        double distance = Math.hypot(x - centerX, y - centerY);
        if (distance < inner || distance > outer) {
            return null;
        }
        double angle = Math.toDegrees(Math.atan2(centerY - y, x - centerX));
        for (Slice slice : slices) {
            double offset = (angle - slice.start) * Math.signum(slice.sweep) % 360.0;
            if (offset < 0.0) {
                offset += 360.0;
            }
            // A slice that is closing no longer counts for the shares.
            if (slice.amount.target() > 0.0 && offset <= Math.abs(slice.sweep)) {
                return slice;
            }
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        Slice slice = sliceAt(x, y);
        if (slice == null) {
            endHover();
            return;
        }
        emphasize(slice.item);
        double sum = slices.stream().mapToDouble(mark -> mark.amount.target()).sum();
        double value = slice.item.getValue();
        context.showTooltip(null, List.of(new TooltipRow(slice.color, slice.item.getName(),
                ChartTexts.withShare(context.valueText(value), value / sum))), x, y);
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        emphasize(null);
        context.hideTooltip();
    }

    /** {@inheritDoc} */
    @Override
    protected void click(double x, double y) {
        Slice slice = sliceAt(x, y);
        if (slice != null) {
            context.fireAction(slice.item, -1);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXChartItem item) || !item.isVisible();
        fade(slices.stream().map(slice -> slice.root).toList(),
                node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }

    private static final class Slice extends ItemMark {

        private final Path root = new Path();
        private double start;
        private double sweep;

        private Slice(RXChartItem item) {
            super(item);
            root.getStyleClass().add("slice");
            root.setStrokeLineJoin(StrokeLineJoin.ROUND);
            root.setUserData(item);
        }
    }
}
