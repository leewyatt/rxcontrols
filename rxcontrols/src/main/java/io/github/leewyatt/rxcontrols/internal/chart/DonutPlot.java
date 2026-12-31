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
 * Draws the slices of an {@link RXDonutChart}, or the petals of a rose, and the total in the hole.
 */
public final class DonutPlot extends ChartPlot {

    private static final double DIMMED = 0.45;
    private static final double MAX_HOLE = 0.95;

    /** The least distance of the total from the slices at its sides. */
    private static final double TOTAL_MARGIN = 4.0;

    private final RXDonutChart chart;
    private final boolean rose;
    private final Path track = new Path();
    private final VBox total = new VBox();
    private final Text totalValue = new Text();
    private final Text totalCaption = new Text();
    private final List<Slice> slices = new ArrayList<>();

    /** How far the ring is open: 1, or 0 without any value. */
    private final Tween ring = new Tween(0.0);

    /** The opacity of the empty circle of a rose. The first one shows at once: there is nothing to come from. */
    private final Tween blank = new Tween(Double.NaN);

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
     * @param rose    whether the radius shows the values instead of the angle
     * @param context what the chart offers
     */
    public DonutPlot(RXDonutChart chart, boolean rose, ChartContext context) {
        super(context);
        this.chart = chart;
        this.rose = rose;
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
        // Items that all are 0 until the values arrive show nothing yet either.
        return slices.stream().anyMatch(slice -> slice.amount.target() > 0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        ObservableList<RXChartItem> items = chart.getData();
        itemsChanged = ItemMark.match(slices, items == null ? List.of() : items, Slice::new);
        boolean changed = itemsChanged;
        boolean filled = false;
        for (Slice slice : slices) {
            int index = items == null ? -1 : items.indexOf(slice.item);
            if (index >= 0) {
                slice.color = context.color(index, slice.item.getColor());
                slice.root.setFill(slice.color);
                slice.root.setStroke(slice.color);
            }
            double value = index < 0 ? 0.0 : ItemMark.drawnValue(slice.item);
            filled |= value > 0.0;
            changed |= slice.amount.aim(value);
            if (rose) {
                changed |= slice.place.aim(index >= 0 && slice.item.isVisible() ? 1.0 : 0.0);
            }
        }
        changed |= ring.aim(filled ? 1.0 : 0.0) | blank.aim(filled ? 0.0 : 1.0);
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
        for (Slice slice : slices) {
            slice.opening.commit(progress(slice.formerIndex, slice.formerCount));
            slice.amount.commit(progress());
            slice.place.commit(progress());
        }
        ring.commit(progress());
        blank.commit(progress());
        double shown = slices.stream().mapToDouble(slice -> share(slice).at(0.0)).sum();
        drop(slice -> slice.gone && share(slice).at(0.0) <= shown * Tween.FADED);
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        for (Slice slice : slices) {
            slice.amount.startFrom(slice.amount.target());
            slice.place.startFrom(slice.place.target());
            slice.opening.startFrom(rose ? 0.0 : 1.0);
        }
        // The petals of a rose open one after another instead.
        ring.startFrom(rose ? 1.0 : 0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(slice -> slice.gone);
        // Another entrance does not start from an empty circle.
        blank.startFrom(blank.target());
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
        double counted = 0.0;
        double highest = 0.0;
        double shares = 0.0;
        int drawn = 0;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            double value = slice.amount.at(progress);
            double share = share(slice).at(progress);
            sum += value;
            counted += value * slice.opening.at(progress(i, slices.size()));
            highest = Math.max(highest, value);
            shares += share;
            drawn += share > 0.0 ? 1 : 0;
        }

        RingShapes.slice(track, centerX, centerY, inner, outer, 0.0, 360.0, 0.0, 0.0);
        double open = ring.at(progress);
        if (rose) {
            track.setOpacity(blank.at(progress));
        }
        track.setVisible(rose ? blank.at(progress) > 0.0 : sum <= 0.0 || open < 1.0);
        double turn = (chart.isClockwise() ? -360.0 : 360.0) * (rose ? 1.0 : open);
        double angle = chart.getStartAngle();
        double gap = drawn > 1 ? Math.max(0.0, chart.getSliceGap()) : 0.0;
        double corner = Math.max(0.0, chart.getSliceRadius());
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            slice.start = angle;
            slice.sweep = shares > 0.0 ? turn * share(slice).at(progress) / shares : 0.0;
            slice.outer = rose ? petalRadius(slice.amount.at(progress), highest,
                    open * slice.opening.at(progress(i, slices.size()))) : outer;
            // The edge of a gap fades in with a slice that grows from nothing.
            RingShapes.slice(slice.root, centerX, centerY, inner, slice.outer, slice.start,
                    slice.outer > inner ? slice.sweep : 0.0, gap, corner);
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
            double target = slices.stream().mapToDouble(slice -> slice.amount.target()).sum();
            // An empty circle has shown a 0, whatever the entrance starts from.
            double former = ChartTexts.counting((1.0 - blank.at(0.0))
                    * slices.stream().mapToDouble(slice -> slice.amount.at(0.0)).sum(), target);
            boolean fitted = totalFits(former);
            boolean fits = totalFits(target);
            if (fits && fitted) {
                // Some numbers on the way are wider than both ends. They may take up the margin, or the total
                // would blink.
                totalValue.setText(context.valueText(isSettled() ? target
                        : ChartTexts.counting(counted * open, target)));
                total.setOpacity(hasRoom(0.0) ? 1.0 : 0.0);
            } else {
                // Without room for both ends, the one that has it fades: the first figures alone say nothing.
                totalValue.setText(context.valueText(fits ? target : former));
                total.setOpacity(fits ? progress : fitted ? 1.0 - progress : 0.0);
            }
            double w = total.prefWidth(-1.0);
            double h = total.prefHeight(-1.0);
            total.resizeRelocate(snapPositionX(centerX - w / 2.0), snapPositionY(centerY - h / 2.0), w, h);
        }
    }

    /** What the angle of a slice goes by: its value or, in a rose, that it has a place. */
    private Tween share(Slice slice) {
        return rose ? slice.place : slice.amount;
    }

    /** The outer radius of a petal, whose area shows its value. */
    private double petalRadius(double value, double highest, double opening) {
        double part = highest > 0.0 ? value / highest : 0.0;
        double full = Math.sqrt(inner * inner + part * (outer * outer - inner * inner));
        return inner + (full - inner) * opening;
    }

    /** Whether the hole has room for a total. That of a small ring or of a pie has none. */
    private boolean totalFits(double value) {
        totalValue.setText(context.valueText(value));
        return hasRoom(TOTAL_MARGIN);
    }

    private boolean hasRoom(double margin) {
        return total.prefWidth(-1.0) <= 2.0 * (inner - margin)
                && total.prefHeight(-1.0) <= inner * Math.sqrt(2.0);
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
            if (slice.amount.target() > 0.0 && distance <= slice.outer && offset <= Math.abs(slice.sweep)) {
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

        /** The place of a petal in the circle: 1, or 0 for an item that is gone or not visible. */
        private final Tween place = new Tween(0.0);

        /** How far the petal has opened in the entrance. */
        private final Tween opening = new Tween(1.0);

        private double start;
        private double sweep;
        private double outer;

        private Slice(RXChartItem item) {
            super(item);
            root.getStyleClass().add("slice");
            root.setStrokeLineJoin(StrokeLineJoin.ROUND);
            root.setUserData(item);
        }
    }
}
