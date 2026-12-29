package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXBulletChart;
import io.github.leewyatt.rxcontrols.RXBulletItem;
import io.github.leewyatt.rxcontrols.RXChartItem;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.DoubleStream;

/**
 * Draws the rows of an {@link RXBulletChart}.
 */
public final class BulletPlot extends ChartPlot {

    private static final double DIMMED = 0.35;
    private static final double LABEL_GAP = 12.0;
    private static final double TARGET_WIDTH = 3.0;

    /** How far a target mark sticks out of the bar on both sides. */
    private static final double TARGET_OVERHANG = 6.0;

    /** The largest height of a row; fewer rows stay together in the middle. */
    private static final double MAX_ROW_HEIGHT = 56.0;

    /** The part of a row that the bar takes at most. */
    private static final double MAX_BAR_SHARE = 0.6;

    /** The part of the width that the names take at most. */
    private static final double MAX_NAME_SHARE = 0.4;

    private final RXBulletChart chart;
    private final List<Row> rows = new ArrayList<>();
    private final Tween max = new Tween(1.0);
    private RXChartItem hovered;
    private double rowHeight;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public BulletPlot(RXBulletChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
    }

    // ==================== Data ====================

    private List<RXBulletItem> items() {
        return chart.getData() == null ? List.of() : chart.getData();
    }

    private static double drawnTarget(RXBulletItem item) {
        double target = item.getTarget();
        return Double.isFinite(target) && item.isVisible() ? Math.max(0.0, target) : Double.NaN;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return !items().isEmpty();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXBulletItem> items = items();
        boolean changed = ItemMark.match(rows, items, item -> new Row((RXBulletItem) item));
        if (changed) {
            showNodes(rows.stream().map(row -> row.root).toList());
        }
        changed |= max.aim(NiceScale.maximum(chart.getMaxValue(), items.stream()
                .flatMapToDouble(item -> DoubleStream.of(ItemMark.drawnValue(item), drawnTarget(item)))
                .filter(value -> !Double.isNaN(value))));
        for (Row row : rows) {
            boolean present = items.contains(row.bullet);
            if (present) {
                row.show();
            }
            boolean shown = present && row.item.isVisible();
            // A row that goes keeps its bar while it fades.
            changed |= row.value.aim(shown ? ItemMark.drawnValue(row.item) : row.value.target());
            changed |= row.target.aim(shown ? drawnTarget(row.bullet) : row.target.target());
            changed |= row.weight.aim(shown ? 1.0 : 0.0);
        }
        return changed;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        max.commit(progress());
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            double progress = progress(i, rows.size());
            row.value.commit(progress);
            row.target.commit(progress);
            row.weight.commit(progress);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        max.startFrom(max.target());
        for (Row row : rows) {
            row.value.startFrom(0.0);
            row.target.startFrom(0.0);
            row.weight.startFrom(row.weight.target());
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        if (rows.removeIf(row -> !items().contains(row.bullet))) {
            showNodes(rows.stream().map(row -> row.root).toList());
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        if (items().isEmpty()) {
            return List.of();
        }
        List<LegendEntry> entries = new ArrayList<>();
        entries.add(new LegendEntry(null, chart.getActualText(), context.color(0, null), null));
        if (items().stream().anyMatch(item -> Double.isFinite(item.getTarget()))) {
            entries.add(new LegendEntry(null, chart.getTargetText(), null, null));
        }
        return entries;
    }

    // ==================== Drawing ====================

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        double nameWidth = 0.0;
        double valueWidth = 0.0;
        double weights = 0.0;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            weights += row.weight.at(progress(i, rows.size()));
            nameWidth = Math.max(nameWidth, Math.ceil(row.name.prefWidth(-1.0)));
            valueWidth = Math.max(valueWidth, Math.ceil(row.text.prefWidth(-1.0)));
        }
        nameWidth = Math.min(nameWidth, width * MAX_NAME_SHARE);
        double left = nameWidth > 0.0 ? nameWidth + LABEL_GAP : 0.0;
        double right = chart.isValueLabelsVisible() && valueWidth > 0.0 ? valueWidth + LABEL_GAP : TARGET_WIDTH;
        double length = Math.max(0.0, width - left - right);
        rowHeight = Math.min(MAX_ROW_HEIGHT, height / Math.max(1.0, weights));
        double thickness = Math.min(Math.max(0.0, chart.getBarThickness()), rowHeight * MAX_BAR_SHARE);
        double scale = max.at(progress());
        double y = (height - rowHeight * weights) / 2.0;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            double progress = progress(i, rows.size());
            double weight = row.weight.at(progress);
            row.middle = y + rowHeight * weight / 2.0;
            row.root.setOpacity(weight);
            row.root.setVisible(weight > 0.0);
            row.draw(progress, left, nameWidth, length, thickness, scale);
            y += rowHeight * weight;
        }
    }

    // ==================== Pointer ====================

    private Row rowAt(double y) {
        for (Row row : rows) {
            if (row.weight.target() > 0.0 && Math.abs(y - row.middle) <= rowHeight / 2.0) {
                return row;
            }
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        Row row = rowAt(y);
        if (row == null) {
            endHover();
            return;
        }
        emphasize(row.item);
        List<TooltipRow> texts = new ArrayList<>();
        texts.add(new TooltipRow(row.color, chart.getActualText(), context.valueText(row.item.getValue())));
        if (Double.isFinite(row.bullet.getTarget())) {
            texts.add(new TooltipRow(null, chart.getTargetText(), context.valueText(row.bullet.getTarget())));
        }
        context.showTooltip(row.item.getName(), texts, x, y);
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
        Row row = rowAt(y);
        if (row != null) {
            context.fireAction(row.item, -1);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void emphasize(Object key) {
        if (key == hovered) {
            return;
        }
        hovered = (RXChartItem) key;
        fade(rows.stream().map(row -> row.bar).toList(),
                node -> hovered == null || node.getUserData() == hovered ? 1.0 : DIMMED);
    }

    private final class Row extends ItemMark {

        private final RXBulletItem bullet;
        private final Tween target = new Tween(Double.NaN);
        private final Tween weight = new Tween(0.0);
        private final Label name = new Label();
        private final Label text = new Label();
        private final Region track = new Region();
        private final Region bar = new Region();
        private final Region mark = new Region();
        private final Group root = new Group(name, track, bar, mark, text);
        private double middle;

        private Row(RXBulletItem item) {
            super(item);
            bullet = item;
            root.setAutoSizeChildren(false);
            root.getStyleClass().add("row");
            name.getStyleClass().add("name");
            text.getStyleClass().add("value");
            track.getStyleClass().add("track");
            bar.getStyleClass().add("bar");
            bar.setUserData(item);
            mark.getStyleClass().add("target");
        }

        private void show() {
            Color fill = context.color(0, item.getColor());
            color = fill;
            CornerRadii radii = new CornerRadii(Math.max(0.0, chart.getBarRadius()));
            track.setBackground(new Background(new BackgroundFill(context.trackColor(), radii, Insets.EMPTY)));
            bar.setBackground(new Background(new BackgroundFill(fill, radii, Insets.EMPTY)));
            name.setText(item.getName());
            text.setText(context.valueText(item.getValue()));
            text.setVisible(chart.isValueLabelsVisible());
        }

        private void draw(double progress, double left, double nameWidth, double length, double thickness,
                          double scale) {
            double top = snapPositionY(middle - thickness / 2.0);
            track.resizeRelocate(left, top, length, thickness);
            double share = Math.min(1.0, value.at(progress) / scale);
            bar.setVisible(share > 0.0);
            bar.resizeRelocate(left, top, share * length, thickness);
            double at = target.at(progress) / scale;
            mark.setVisible(at <= 1.0);
            if (mark.isVisible()) {
                double x = left + at * length - TARGET_WIDTH / 2.0;
                mark.resizeRelocate(isSettled() ? snapPositionX(x) : x, top - TARGET_OVERHANG, TARGET_WIDTH,
                        thickness + 2.0 * TARGET_OVERHANG);
            }
            place(name, 0.0, nameWidth);
            place(text, left + length + LABEL_GAP, Math.ceil(text.prefWidth(-1.0)));
        }

        private void place(Label label, double x, double width) {
            double height = label.prefHeight(-1.0);
            label.resizeRelocate(x, snapPositionY(middle - height / 2.0), Math.min(width, label.prefWidth(-1.0)),
                    height);
        }
    }
}
