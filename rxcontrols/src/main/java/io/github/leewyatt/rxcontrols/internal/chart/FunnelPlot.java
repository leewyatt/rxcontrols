package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.QuadCurveTo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Draws the stages of an {@link RXFunnelChart}, the labels on one side of them and the rates
 * between them on the other. Lengths run along the stages, breadths across them.
 */
public final class FunnelPlot extends ChartPlot {

    private static final double DIMMED = 0.45;

    /** The least breadth of a stage that has a value. */
    private static final double MIN_BREADTH = 2.0;
    private static final double LABEL_GAP = 14.0;
    private static final double BODY_GAP = 16.0;

    /** The most the labels beside the stages may take of the width. */
    private static final double MAX_LABEL_SHARE = 0.45;

    /** The least part of the breadth that stays for the stages where there are rates. */
    private static final double MIN_BODY_SHARE = 0.3;

    /** The least length of a stage with labels above it, in line heights. */
    private static final double MIN_LABELED_LENGTH = 3.0;

    private final RXFunnelChart chart;
    private final List<Stage> stages = new ArrayList<>();
    private boolean horizontal;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public FunnelPlot(RXFunnelChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
    }

    // ==================== Data ====================

    private List<RXChartItem> items() {
        ObservableList<RXChartItem> items = chart.getData();
        return items == null ? List.of() : items;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return ItemMark.anyLeft(stages);
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartItem> items = items();
        boolean changed = ItemMark.match(stages, items, Stage::new);
        if (changed) {
            showNodes(stages.stream().map(stage -> stage.root).toList());
        }
        double max = items.stream().mapToDouble(ItemMark::drawnValue).max().orElse(0.0);
        RXChartItem before = null;
        for (Stage stage : stages) {
            int index = items.indexOf(stage.item);
            boolean shown = index >= 0 && stage.item.isVisible();
            if (index >= 0) {
                stage.show(context.color(index, stage.item.getColor()));
            }
            // A stage that leaves keeps its breadth, and the others close the gap.
            double breadth = max > 0.0 ? ItemMark.drawnValue(stage.item) / max : 0.0;
            changed |= stage.amount.aim(shown ? breadth : stage.amount.target());
            changed |= stage.weight.aim(shown ? 1.0 : 0.0);
            double rate = shown && before != null ? rate(stage.item, before) : Double.NaN;
            if (!Double.isNaN(rate)) {
                stage.conversion.setText(RXFormat.percent(rate, 1));
            }
            changed |= stage.linked.aim(Double.isNaN(rate) ? 0.0 : 1.0);
            before = shown ? stage.item : before;
        }
        return changed;
    }

    /** The share of one stage in another, or {@code NaN} if that one is empty. */
    private static double rate(RXChartItem stage, RXChartItem other) {
        double share = ItemMark.drawnValue(stage) / ItemMark.drawnValue(other);
        return Double.isFinite(share) ? share : Double.NaN;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        for (Stage stage : stages) {
            double progress = progress(stage.formerIndex, stage.formerCount);
            stage.amount.commit(progress);
            stage.weight.commit(progress);
            stage.linked.commit(progress);
        }
        drop(stage -> stage.gone && stage.weight.isFaded());
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        for (Stage stage : stages) {
            stage.amount.startFrom(0.0);
            stage.weight.startFrom(stage.weight.target());
            stage.linked.startFrom(0.0);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(stage -> stage.gone);
    }

    private void drop(Predicate<Stage> condition) {
        if (stages.removeIf(condition)) {
            showNodes(stages.stream().map(stage -> stage.root).toList());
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
        horizontal = chart.getOrientation() == Orientation.HORIZONTAL;
        double length = horizontal ? width : height;
        double breadth = horizontal ? height : width;
        double weights = 0.0;
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            double progress = progress(i, stages.size());
            stage.shown = stage.weight.at(progress);
            stage.share = stage.amount.at(progress);
            stage.link = stage.linked.at(progress);
            weights += stage.shown;
        }
        weights = Math.max(1.0, weights);
        double gap = Math.max(0.0, Math.min(chart.getStageGap(), length / weights / 2.0));
        double pitch = (length + gap) / weights;

        Rooms rooms = measure(breadth, pitch);
        double body = Math.max(0.0, breadth - rooms.labels - rooms.rates);
        double center = rooms.labels + body / 2.0;
        double start = 0.0;
        for (int i = 0; i < stages.size(); i++) {
            Stage stage = stages.get(i);
            stage.start = start;
            stage.length = stage.shown * (pitch - gap);
            stage.root.setOpacity(stage.shown);
            stage.root.setVisible(stage.shown > 0.0);
            double next = Math.min(stage.share, nextShare(i));
            stage.drawShape(center, breadth(stage.share, body) / 2.0, breadth(next, body) / 2.0);
            stage.placeLabels(rooms, pitch, gap, breadth);
            start += stage.shown * pitch;
        }
    }

    private static double breadth(double share, double body) {
        return share <= 0.0 ? 0.0 : Math.min(body, Math.max(MIN_BREADTH, share * body));
    }

    /** The share of the next stage, past those that fade out. The last stage has its own. */
    private double nextShare(int index) {
        double left = 1.0;
        double share = 0.0;
        for (int i = index + 1; i < stages.size() && left > 0.0; i++) {
            share += left * stages.get(i).shown * stages.get(i).share;
            left *= 1.0 - stages.get(i).shown;
        }
        return share + left * stages.get(index).share;
    }

    /** What the labels and the rates take of the breadth; 0 where they do not fit. */
    private static final class Rooms {
        private double names;
        private double values;
        private double labels;
        private double rates;
    }

    private Rooms measure(double breadth, double pitch) {
        Rooms rooms = new Rooms();
        double lines = 0.0;
        double rateLength = 0.0;
        double rateBreadth = 0.0;
        for (Stage stage : stages) {
            // Weighted, so that the room grows and shrinks with the label that needs it.
            rooms.names = Math.max(rooms.names, stage.shown * Math.ceil(stage.name.prefWidth(-1.0)));
            rooms.values = Math.max(rooms.values, stage.shown * Math.ceil(stage.value.prefWidth(-1.0)));
            lines = Math.max(lines, stage.name.prefHeight(-1.0));
            double rateWidth = Math.ceil(stage.conversion.prefWidth(-1.0));
            double rateHeight = Math.ceil(stage.conversion.prefHeight(-1.0));
            rateLength = Math.max(rateLength, stage.linked.target() * (horizontal ? rateWidth : rateHeight));
            rateBreadth = Math.max(rateBreadth, stage.link * (horizontal ? rateHeight : rateWidth));
        }
        if (chart.isLabelsVisible() && lines > 0.0) {
            if (horizontal) {
                rooms.labels = pitch >= MIN_LABELED_LENGTH * lines ? 2.0 * lines + BODY_GAP : 0.0;
            } else if (pitch >= lines) {
                rooms.names = Math.min(rooms.names,
                        Math.max(0.0, MAX_LABEL_SHARE * breadth - rooms.values - LABEL_GAP - BODY_GAP));
                rooms.labels = rooms.names + LABEL_GAP + rooms.values + BODY_GAP;
            }
            if (rooms.labels > (1.0 - MIN_BODY_SHARE) * breadth) {
                rooms.labels = 0.0;
            }
        }
        double rates = rateBreadth + BODY_GAP * Math.min(1.0, rateBreadth);
        if (chart.isConversionsVisible() && pitch >= rateLength
                && breadth - rooms.labels - rates >= MIN_BODY_SHARE * breadth) {
            rooms.rates = rates;
        }
        return rooms;
    }

    // ==================== Pointer ====================

    private Stage stageAt(double x, double y) {
        if (!getLayoutBounds().contains(x, y)) {
            return null;
        }
        double along = horizontal ? x : y;
        Stage found = null;
        for (Stage stage : stages) {
            if (stage.weight.target() > 0.0 && (found == null || along >= stage.start)) {
                found = stage;
            }
        }
        return found;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        Stage stage = stageAt(x, y);
        if (stage == null) {
            endHover();
            return;
        }
        emphasize(stage.item);
        List<TooltipRow> rows = new ArrayList<>();
        rows.add(new TooltipRow(stage.color, stage.item.getName(), context.valueText(stage.item.getValue())));
        List<RXChartItem> visible = items().stream().filter(RXChartItem::isVisible).toList();
        int index = visible.indexOf(stage.item);
        if (index > 0) {
            addRate(rows, chart.getOfPreviousText(), rate(stage.item, visible.get(index - 1)));
            addRate(rows, chart.getOfFirstText(), rate(stage.item, visible.get(0)));
        }
        context.showTooltip(null, rows, x, y);
    }

    private static void addRate(List<TooltipRow> rows, String name, double rate) {
        if (!Double.isNaN(rate)) {
            rows.add(new TooltipRow(null, name, RXFormat.percent(rate, 1)));
        }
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
        Stage stage = stageAt(x, y);
        if (stage != null) {
            context.fireAction(stage.item, -1);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXChartItem item) || !item.isVisible();
        fade(stages.stream().map(stage -> stage.shape).toList(),
                node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }

    private final class Stage extends ItemMark {

        private final Tween weight = new Tween(0.0);
        private final Tween linked = new Tween(0.0);
        private final Path shape = new Path();
        private final Label name = new Label();
        private final Label value = new Label();
        private final Region arrow = RXSizing.lockToPrefSize(new Region());
        private final Label conversion = new Label(null, arrow);
        private final Group root = new Group(shape, name, value, conversion);

        // What the transition shows now.
        private double shown;
        private double share;
        private double link;
        private double start;
        private double length;

        private Stage(RXChartItem item) {
            super(item);
            root.setAutoSizeChildren(false);
            root.getStyleClass().add("stage");
            shape.setUserData(item);
            shape.setStroke(null);
            shape.getStyleClass().add("shape");
            name.getStyleClass().add("name");
            value.getStyleClass().add("value");
            conversion.getStyleClass().add("conversion");
            arrow.getStyleClass().add("arrow");
        }

        private void show(Color fill) {
            color = fill;
            shape.setFill(fill);
            name.setText(item.getName());
            value.setText(context.valueText(item.getValue()));
        }

        /**
         * Draws the stage.
         *
         * @param center the middle of the stages across them
         * @param near   half the breadth at the start
         * @param far    half the breadth at the end
         */
        private void drawShape(double center, double near, double far) {
            shape.setVisible(length > 0.0 && near > 0.0);
            if (!shape.isVisible()) {
                shape.getElements().clear();
                return;
            }
            boolean smooth = chart.isSmooth();
            double end = start + length;
            double side = smooth ? length : Math.hypot(length, far - near);
            // The direction in which a side leaves its corners.
            double along = smooth ? 1.0 : length / side;
            double across = smooth ? 0.0 : (far - near) / side;
            double radius = Math.max(0.0, Math.min(chart.getStageRadius(), side / 2.0));
            double r0 = Math.min(radius, near);
            double r1 = Math.min(radius, far);
            List<PathElement> elements = new ArrayList<>(10);
            elements.add(new MoveTo(x(start, center - near + r0), y(start, center - near + r0)));
            elements.add(new LineTo(x(start, center + near - r0), y(start, center + near - r0)));
            for (int sign = 1; sign >= -1; sign -= 2) {
                // There along one side, back along the other.
                double m0 = sign > 0 ? start : end;
                double m1 = sign > 0 ? end : start;
                double half0 = sign > 0 ? near : far;
                double half1 = sign > 0 ? far : near;
                double cut0 = sign > 0 ? r0 : r1;
                double cut1 = sign > 0 ? r1 : r0;
                double c0 = center + sign * half0;
                double c1 = center + sign * half1;
                double fromM = m0 + sign * cut0 * along;
                double fromC = c0 + cut0 * across;
                double toM = m1 - sign * cut1 * along;
                double toC = c1 - cut1 * across;
                elements.add(new QuadCurveTo(x(m0, c0), y(m0, c0), x(fromM, fromC), y(fromM, fromC)));
                if (smooth) {
                    double middle = (start + end) / 2.0;
                    elements.add(new CubicCurveTo(x(middle, c0), y(middle, c0), x(middle, c1), y(middle, c1),
                            x(toM, toC), y(toM, toC)));
                } else {
                    elements.add(new LineTo(x(toM, toC), y(toM, toC)));
                }
                elements.add(new QuadCurveTo(x(m1, c1), y(m1, c1), x(m1, c1 - sign * cut1),
                        y(m1, c1 - sign * cut1)));
                if (sign > 0) {
                    elements.add(new LineTo(x(m1, center - far + r1), y(m1, center - far + r1)));
                }
            }
            elements.add(new ClosePath());
            shape.getElements().setAll(elements);
        }

        private double x(double along, double across) {
            return horizontal ? along : across;
        }

        private double y(double along, double across) {
            return horizontal ? across : along;
        }

        private void placeLabels(Rooms rooms, double pitch, double gap, double breadth) {
            boolean labeled = rooms.labels > 0.0;
            name.setVisible(labeled);
            value.setVisible(labeled);
            if (labeled) {
                double middle = start + length / 2.0;
                double line = name.prefHeight(-1.0);
                double nameWidth = Math.ceil(name.prefWidth(-1.0));
                double textWidth = Math.ceil(value.prefWidth(-1.0));
                if (horizontal) {
                    double most = Math.max(0.0, pitch - gap);
                    place(name, middle - Math.min(most, nameWidth) / 2.0, line / 2.0, Math.min(most, nameWidth));
                    place(value, middle - Math.min(most, textWidth) / 2.0, line * 1.5, Math.min(most, textWidth));
                } else {
                    place(name, 0.0, middle, Math.min(rooms.names, nameWidth));
                    place(value, rooms.labels - BODY_GAP - textWidth, middle, textWidth);
                }
            }
            conversion.setVisible(rooms.rates > 0.0 && link > 0.0);
            if (conversion.isVisible()) {
                arrow.setRotate(horizontal ? -90.0 : 0.0);
                conversion.setOpacity(link);
                double rateWidth = Math.ceil(conversion.prefWidth(-1.0));
                double boundary = start - gap / 2.0;
                double across = breadth - (rooms.rates - BODY_GAP) / 2.0;
                place(conversion, x(boundary, across) - rateWidth / 2.0, y(boundary, across), rateWidth);
            }
        }

        private void place(Label label, double x, double centerY, double width) {
            double height = label.prefHeight(-1.0);
            label.resizeRelocate(snapPositionX(x), snapPositionY(centerY - height / 2.0), width, height);
        }
    }
}
