package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Draws the tiles of an {@link RXTreemapChart}.
 */
public final class TreemapPlot extends ChartPlot {

    private static final PseudoClass COMPACT = PseudoClass.getPseudoClass("compact");
    private static final double DIMMED = 0.45;

    /** The size a tile appears from and disappears to, as a part of its full size. */
    private static final double SMALL = 0.6;

    private static final double MAX_INSET = 12.0;
    private static final double INSET_SHARE = 0.12;
    private static final double LABEL_GAP = 5.0;

    private final RXTreemapChart chart;
    private final List<Tile> tiles = new ArrayList<>();

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public TreemapPlot(RXTreemapChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
    }

    // ==================== Data ====================

    private List<RXChartItem> items() {
        return chart.getData() == null ? List.of() : chart.getData();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return ItemMark.anyLeft(tiles);
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartItem> items = items();
        boolean changed = ItemMark.match(tiles, items, Tile::new);
        if (changed) {
            showNodes(tiles.stream().map(tile -> tile.wrapper).toList());
        }
        for (Tile tile : tiles) {
            int index = items.indexOf(tile.item);
            double value = index < 0 ? 0.0 : ItemMark.drawnValue(tile.item);
            if (index >= 0) {
                tile.show(context.color(index, tile.item.getColor()));
            }
            changed |= tile.amount.aim(value) | tile.presence.aim(value > 0.0 ? 1.0 : 0.0);
        }
        return changed;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        for (Tile tile : tiles) {
            tile.commit(progress(tile.formerIndex, tile.formerCount));
        }
        drop(tile -> tile.gone && tile.presence.isFaded());
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        for (Tile tile : tiles) {
            tile.from = null;
            tile.presence.startFrom(0.0);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(tile -> tile.gone);
    }

    private void drop(Predicate<Tile> condition) {
        if (tiles.removeIf(condition)) {
            showNodes(tiles.stream().map(tile -> tile.wrapper).toList());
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
        // Every tile owns the gap at its right and bottom, and the last ones reach beyond the edge.
        double gap = Math.max(0.0, chart.getTileGap());
        double fullWidth = width + gap;
        double fullHeight = height + gap;
        double[] values = tiles.stream().mapToDouble(tile -> tile.amount.target()).toArray();
        double[][] goals = Squarify.tiles(values, fullWidth, fullHeight);
        for (int i = 0; i < tiles.size(); i++) {
            Tile tile = tiles.get(i);
            double[] goal = goals[i];
            if (values[i] > 0.0) {
                tile.goal = new double[] {goal[0] / fullWidth, goal[1] / fullHeight, goal[2] / fullWidth,
                        goal[3] / fullHeight};
            } else if (tile.from != null) {
                tile.goal = shrink(tile.from);
            }
            tile.draw(progress(i, tiles.size()), fullWidth, fullHeight, gap);
        }
    }

    private static double[] shrink(double[] box) {
        return new double[] {box[0] + box[2] * (1.0 - SMALL) / 2.0, box[1] + box[3] * (1.0 - SMALL) / 2.0,
                box[2] * SMALL, box[3] * SMALL};
    }

    // ==================== Pointer ====================

    private Tile tileAt(double x, double y) {
        for (Tile tile : tiles) {
            // A tile that is too small to be drawn keeps the bounds it had before.
            if (tile.wrapper.isVisible() && tile.presence.target() > 0.0
                    && tile.root.getBoundsInParent().contains(x, y)) {
                return tile;
            }
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        Tile tile = tileAt(x, y);
        if (tile == null) {
            endHover();
            return;
        }
        emphasize(tile.item);
        double sum = items().stream().mapToDouble(ItemMark::drawnValue).sum();
        double value = tile.item.getValue();
        context.showTooltip(null, List.of(new TooltipRow(tile.color, tile.item.getName(),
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
        Tile tile = tileAt(x, y);
        if (tile != null) {
            context.fireAction(tile.item, -1);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXChartItem item) || !item.isVisible();
        fade(tiles.stream().map(tile -> tile.root).toList(),
                node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }

    private final class Tile extends ItemMark {

        private final Tween presence = new Tween(0.0);
        private final Pane root = new Pane();
        private final Label name = new Label();
        private final Label value = new Label();
        private final Group wrapper = new Group(root);
        private double radius = -1.0;
        private Boolean compact;

        // The position and size as parts of the plot: where the transition starts and ends.
        private double[] from;
        private double[] goal;

        private Tile(RXChartItem item) {
            super(item);
            wrapper.setAutoSizeChildren(false);
            root.setUserData(item);
            root.getStyleClass().add("tile");
            name.getStyleClass().add("name");
            value.getStyleClass().add("value");
            name.setManaged(false);
            value.setManaged(false);
            root.getChildren().addAll(name, value);
        }

        private void show(Color fill) {
            if (!fill.equals(color)) {
                color = fill;
                radius = -1.0;
                String style = ChartColors.textFillStyle(ChartColors.ink(fill));
                name.setStyle(style);
                value.setStyle(style);
            }
            name.setText(item.getName());
            value.setText(context.valueText(item.getValue()));
        }

        private void commit(double progress) {
            if (goal != null) {
                from = at(progress);
            }
            amount.commit(progress);
            presence.commit(progress);
        }

        private double[] at(double progress) {
            double[] start = from == null ? shrink(goal) : from;
            double[] box = new double[4];
            for (int i = 0; i < box.length; i++) {
                box[i] = progress >= 1.0 ? goal[i] : start[i] + (goal[i] - start[i]) * progress;
            }
            return box;
        }

        private void draw(double progress, double fullWidth, double fullHeight, double gap) {
            double shown = presence.at(progress);
            wrapper.setOpacity(shown);
            wrapper.setVisible(shown > 0.0 && goal != null);
            if (!wrapper.isVisible()) {
                return;
            }
            double[] box = at(progress);
            double x = snapPositionX(box[0] * fullWidth);
            double y = snapPositionY(box[1] * fullHeight);
            double width = snapPositionX((box[0] + box[2]) * fullWidth) - gap - x;
            double height = snapPositionY((box[1] + box[3]) * fullHeight) - gap - y;
            wrapper.setVisible(width > 0.0 && height > 0.0);
            if (!wrapper.isVisible()) {
                return;
            }
            root.resizeRelocate(x, y, width, height);
            double corner = Math.max(0.0, chart.getTileRadius());
            if (corner != radius) {
                radius = corner;
                root.setBackground(new Background(new BackgroundFill(color, new CornerRadii(corner), Insets.EMPTY)));
            }
            placeLabels(width, height, goal[2] * fullWidth - gap, goal[3] * fullHeight - gap);
        }

        /** Chooses the arrangement for the full size, so that it does not change on the way there. */
        private void placeLabels(double width, double height, double fullWidth, double fullHeight) {
            double inset = Math.min(MAX_INSET, INSET_SHARE * Math.min(fullWidth, fullHeight));
            setCompact(false);
            boolean stacked = fits(name.prefHeight(-1.0) + value.prefHeight(-1.0) + LABEL_GAP, fullHeight, inset)
                    && fits(value.prefWidth(-1.0), fullWidth, inset);
            setCompact(!stacked);
            double nameWidth = Math.ceil(name.prefWidth(-1.0));
            double textWidth = Math.ceil(value.prefWidth(-1.0));
            double lineHeight = Math.max(name.prefHeight(-1.0), value.prefHeight(-1.0));
            boolean line = !stacked && fits(lineHeight, fullHeight, 0.0);
            boolean both = line && fits(nameWidth + LABEL_GAP + textWidth, fullWidth, inset);
            boolean labeled = chart.isLabelsVisible();
            name.setVisible(labeled && (stacked || line && fits(nameWidth, fullWidth, inset)));
            value.setVisible(labeled && (stacked || both));
            if (stacked) {
                name.resizeRelocate(inset, inset, Math.max(0.0, Math.min(nameWidth, width - 2.0 * inset)),
                        name.prefHeight(-1.0));
                value.resizeRelocate(inset, height - inset - value.prefHeight(-1.0), textWidth, value.prefHeight(-1.0));
            } else {
                double start = (width - nameWidth - (both ? LABEL_GAP + textWidth : 0.0)) / 2.0;
                name.resizeRelocate(start, (height - lineHeight) / 2.0, nameWidth, lineHeight);
                value.resizeRelocate(start + nameWidth + LABEL_GAP, (height - lineHeight) / 2.0, textWidth, lineHeight);
            }
        }

        private boolean fits(double size, double room, double inset) {
            return size + 2.0 * inset <= room;
        }

        private void setCompact(boolean value) {
            if (compact == null || compact != value) {
                compact = value;
                root.pseudoClassStateChanged(COMPACT, value);
                root.applyCss();
            }
        }
    }
}
