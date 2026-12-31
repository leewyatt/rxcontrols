package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Draws the bars of an {@link RXRadialBarChart} and the labels in front of them.
 */
public final class RadialBarPlot extends ChartPlot {

    private static final double START = 90.0;
    private static final double DIMMED = 0.45;
    private static final double MAX_LABELED_SWEEP = 270.0;

    /** The least distance of two rings with labels, in line heights. */
    private static final double MIN_LABEL_PITCH = 0.8;
    private static final double LABEL_GAP = 12.0;
    private static final double SYMBOL_GAP = 10.0;

    /** The hole that stays free, as a part of the outer radius. */
    private static final double MIN_HOLE = 0.16;

    private final RXRadialBarChart chart;
    private final List<Bar> bars = new ArrayList<>();

    // The drawn rings, for finding the bar under the pointer.
    private double centerX;
    private double centerY;
    private double outer;
    private double thickness;
    private double pitch;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public RadialBarPlot(RXRadialBarChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
        // Like a clock face, a ring is not mirrored.
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
    }

    // ==================== Data ====================

    private List<RXChartItem> items() {
        ObservableList<RXChartItem> items = chart.getData();
        return items == null ? List.of() : items;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return ItemMark.anyLeft(bars);
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartItem> items = items();
        boolean changed = ItemMark.match(bars, items, Bar::new);
        if (changed) {
            showNodes(bars.stream().map(bar -> bar.root).toList());
        }
        double max = NiceScale.maximum(chart.getMaxValue(), items.stream().mapToDouble(ItemMark::drawnValue));
        for (Bar bar : bars) {
            int index = items.indexOf(bar.item);
            if (index >= 0) {
                bar.show(context.color(index, bar.item.getColor()), context.trackColor(),
                        context.valueText(bar.item.getValue()));
            }
            double share = Math.min(1.0, ItemMark.drawnValue(bar.item) / max);
            changed |= bar.amount.aim(index < 0 ? 0.0 : share);
            changed |= bar.weight.aim(index >= 0 && bar.item.isVisible() ? 1.0 : 0.0);
        }
        return changed;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        for (Bar bar : bars) {
            double progress = progress(bar.formerIndex, bar.formerCount);
            bar.amount.commit(progress);
            bar.weight.commit(progress);
        }
        drop(bar -> bar.gone && bar.weight.isFaded());
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        for (Bar bar : bars) {
            bar.amount.startFrom(0.0);
            bar.weight.startFrom(bar.weight.target());
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(bar -> bar.gone);
    }

    private void drop(Predicate<Bar> condition) {
        if (bars.removeIf(condition)) {
            showNodes(bars.stream().map(bar -> bar.root).toList());
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        List<LegendEntry> entries = new ArrayList<>();
        for (int i = 0; i < items().size(); i++) {
            RXChartItem item = items().get(i);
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
        double weights = 0.0;
        for (int i = 0; i < bars.size(); i++) {
            weights += bars.get(i).weight.at(progress(i, bars.size()));
        }
        double wanted = Math.max(0.0, chart.getBarThickness());
        double gap = Math.max(0.0, chart.getBarGap());
        double needed = Math.max(1.0, weights) * (wanted + gap) - gap;
        double scale = needed > 0.0 ? Math.min(1.0, outer * (1.0 - MIN_HOLE) / needed) : 1.0;
        thickness = wanted * scale;
        pitch = (wanted + gap) * scale;
        double sweep = RXMath.clamp(chart.getSweepAngle(), 90.0, 360.0);
        boolean labeled = chart.isLabelsVisible() && sweep <= MAX_LABELED_SWEEP && !bars.isEmpty()
                && pitch >= bars.get(0).name.prefHeight(-1.0) * MIN_LABEL_PITCH;

        double nameWidth = 0.0;
        double valueWidth = 0.0;
        if (labeled) {
            for (Bar bar : bars) {
                nameWidth = Math.max(nameWidth, bar.name.prefWidth(-1.0));
                valueWidth = Math.max(valueWidth, bar.value.prefWidth(-1.0));
            }
        }
        double before = 0.0;
        for (int i = 0; i < bars.size(); i++) {
            Bar bar = bars.get(i);
            double progress = progress(i, bars.size());
            double weight = bar.weight.at(progress);
            bar.radius = Math.max(0.0, outer - thickness / 2.0 - before * pitch);
            before += weight;
            bar.root.setOpacity(weight);
            bar.root.setVisible(weight > 0.0);
            bar.draw(bar.track, 1.0, sweep);
            bar.draw(bar.arc, bar.amount.at(progress), sweep);
            bar.showLabel(labeled, nameWidth, valueWidth);
        }
    }

    // ==================== Pointer ====================

    private Bar barAt(double x, double y) {
        double distance = Math.hypot(x - centerX, y - centerY);
        double angle = Math.toDegrees(Math.atan2(centerY - y, x - centerX));
        double turned = ((START - angle) % 360.0 + 360.0) % 360.0;
        // The round ends reach beyond the angle of the bar.
        double sweep = RXMath.clamp(chart.getSweepAngle(), 90.0, 360.0);
        for (Bar bar : bars) {
            if (bar.weight.target() == 0.0) {
                continue;
            }
            double cap = Math.toDegrees(thickness / 2.0 / Math.max(1.0, bar.radius));
            boolean onRing = Math.abs(distance - bar.radius) <= pitch / 2.0
                    && (turned <= sweep + cap || turned >= 360.0 - cap);
            boolean onLabel = bar.name.isVisible() && x < centerX && x >= bar.symbol.getLayoutX()
                    && Math.abs(centerY - bar.radius - y) <= pitch / 2.0;
            if (onRing || onLabel) {
                return bar;
            }
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        Bar bar = barAt(x, y);
        if (bar == null) {
            endHover();
            return;
        }
        emphasize(bar.item);
        context.showTooltip(null, List.of(new TooltipRow(bar.color, bar.item.getName(),
                context.valueText(bar.item.getValue()))), x, y);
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
        Bar bar = barAt(x, y);
        if (bar != null) {
            context.fireAction(bar.item, -1);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXChartItem item) || !item.isVisible();
        fade(bars.stream().map(bar -> bar.arc).toList(),
                node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }

    private final class Bar extends ItemMark {

        private final Tween weight = new Tween(0.0);
        private final Arc track = new Arc();
        private final Arc arc = new Arc();
        private final Region symbol = RXSizing.lockToPrefSize(new Region());
        private final Label name = new Label();
        private final Label value = new Label();
        private final Group root = new Group();
        private double radius;

        private Bar(RXChartItem item) {
            super(item);
            root.setAutoSizeChildren(false);
            root.getStyleClass().add("bar");
            arc.setUserData(item);
            track.getStyleClass().add("track");
            arc.getStyleClass().add("arc");
            symbol.getStyleClass().add("symbol");
            name.getStyleClass().add("name");
            value.getStyleClass().add("value");
            for (Arc shape : List.of(track, arc)) {
                shape.setType(ArcType.OPEN);
                shape.setFill(null);
                shape.setStrokeLineCap(StrokeLineCap.ROUND);
                shape.setStartAngle(START);
            }
            root.getChildren().addAll(track, arc, symbol, name, value);
        }

        private void show(Color fill, Color trackFill, String valueText) {
            track.setStroke(trackFill);
            if (!fill.equals(color)) {
                color = fill;
                arc.setStroke(new LinearGradient(0.0, 0.0, 0.0, 1.0, true, CycleMethod.NO_CYCLE,
                        new Stop(0.0, fill), new Stop(1.0, fill.deriveColor(0.0, 1.0, 1.0, 0.76))));
                symbol.setBackground(new Background(new BackgroundFill(fill, new CornerRadii(100.0), Insets.EMPTY)));
            }
            name.setText(item.getName());
            value.setText(valueText);
        }

        private void draw(Arc shape, double share, double sweep) {
            shape.setVisible(share > 0.0);
            shape.setCenterX(centerX);
            shape.setCenterY(centerY);
            shape.setRadiusX(radius);
            shape.setRadiusY(radius);
            // A round end sticks out by half the thickness: keep the bar inside its track.
            shape.setLength(-share * sweep);
            shape.setStrokeWidth(thickness);
        }

        private void showLabel(boolean labeled, double nameWidth, double valueWidth) {
            for (Node node : List.of(symbol, name, value)) {
                node.setVisible(labeled);
            }
            if (!labeled) {
                return;
            }
            double y = centerY - radius;
            double end = centerX - thickness / 2.0 - LABEL_GAP;
            double valueX = end - value.prefWidth(-1.0);
            double symbolSize = symbol.prefWidth(-1.0);
            double nameEnd = end - valueWidth - LABEL_GAP;
            double nameX = Math.max(symbolSize + SYMBOL_GAP, nameEnd - Math.max(nameWidth, outer * 0.35));
            place(value, valueX, y, value.prefWidth(-1.0));
            place(name, nameX, y, Math.max(0.0, Math.min(name.prefWidth(-1.0), nameEnd - nameX)));
            symbol.resizeRelocate(nameX - SYMBOL_GAP - symbolSize, snapPositionY(y - symbolSize / 2.0),
                    symbolSize, symbolSize);
        }

        private void place(Label label, double x, double y, double width) {
            double height = label.prefHeight(-1.0);
            label.resizeRelocate(snapPositionX(x), snapPositionY(y - height / 2.0), width, height);
        }
    }
}
