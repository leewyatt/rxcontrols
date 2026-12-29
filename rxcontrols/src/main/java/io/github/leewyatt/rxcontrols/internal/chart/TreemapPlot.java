package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXChartItem;
import io.github.leewyatt.rxcontrols.RXTreemapChart;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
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
    private RXChartItem hovered;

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
        return !items().isEmpty();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartItem> items = items();
        boolean changed = ItemMark.match(tiles, items, Tile::new);
        if (changed) {
            showNodes(tiles.stream().map(tile -> tile.root).toList());
        }
        for (Tile tile : tiles) {
            int index = items.indexOf(tile.item);
            double value = index < 0 ? 0.0 : ItemMark.drawnValue(tile.item);
            if (index >= 0) {
                tile.show(context.color(index, tile.item.getColor()));
            }
            changed |= tile.value.aim(value) | tile.presence.aim(value > 0.0 ? 1.0 : 0.0);
        }
        return changed;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        for (int i = 0; i < tiles.size(); i++) {
            tiles.get(i).commit(progress(i, tiles.size()));
        }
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
        if (tiles.removeIf(tile -> !items().contains(tile.item))) {
            showNodes(tiles.stream().map(tile -> tile.root).toList());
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
        double[] values = tiles.stream().mapToDouble(tile -> tile.value.target()).toArray();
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
            if (tile.presence.target() > 0.0 && tile.pane.getBoundsInParent().contains(x, y)) {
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
        String share = RXFormat.percent(ItemMark.drawnValue(tile.item) / sum, 1);
        context.showTooltip(null, List.of(new TooltipRow(tile.color, tile.item.getName(),
                context.valueText(tile.item.getValue()) + "  (" + share + ")")), x, y);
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
    public void emphasize(Object key) {
        if (key == hovered) {
            return;
        }
        hovered = (RXChartItem) key;
        fade(tiles.stream().map(tile -> tile.pane).toList(),
                node -> hovered == null || !hovered.isVisible() || node.getUserData() == hovered ? 1.0 : DIMMED);
    }

    private final class Tile extends ItemMark {

        private final Tween presence = new Tween(0.0);
        private final Pane pane = new Pane();
        private final Label name = new Label();
        private final Label text = new Label();
        private final Group root = new Group(pane);
        private double radius = -1.0;
        private Boolean compact;

        // The position and size as parts of the plot: where the transition starts and ends.
        private double[] from;
        private double[] goal;

        private Tile(RXChartItem item) {
            super(item);
            root.setAutoSizeChildren(false);
            pane.setUserData(item);
            pane.getStyleClass().add("tile");
            name.getStyleClass().add("name");
            text.getStyleClass().add("value");
            name.setManaged(false);
            text.setManaged(false);
            pane.getChildren().addAll(name, text);
        }

        private void show(Color fill) {
            if (!fill.equals(color)) {
                color = fill;
                radius = -1.0;
                String style = ChartColors.textFillStyle(ChartColors.ink(fill));
                name.setStyle(style);
                text.setStyle(style);
            }
            name.setText(item.getName());
            text.setText(context.valueText(item.getValue()));
        }

        private void commit(double progress) {
            if (goal != null) {
                from = at(progress);
            }
            value.commit(progress);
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
            root.setOpacity(shown);
            root.setVisible(shown > 0.0 && goal != null);
            if (!root.isVisible()) {
                return;
            }
            double[] box = at(progress);
            double x = snapPositionX(box[0] * fullWidth);
            double y = snapPositionY(box[1] * fullHeight);
            double width = snapPositionX((box[0] + box[2]) * fullWidth) - gap - x;
            double height = snapPositionY((box[1] + box[3]) * fullHeight) - gap - y;
            root.setVisible(width > 0.0 && height > 0.0);
            if (!root.isVisible()) {
                return;
            }
            pane.resizeRelocate(x, y, width, height);
            double corner = Math.max(0.0, chart.getTileRadius());
            if (corner != radius) {
                radius = corner;
                pane.setBackground(new Background(new BackgroundFill(color, new CornerRadii(corner), Insets.EMPTY)));
            }
            placeLabels(width, height, goal[2] * fullWidth - gap, goal[3] * fullHeight - gap);
        }

        /** Chooses the arrangement for the full size, so that it does not change on the way there. */
        private void placeLabels(double width, double height, double fullWidth, double fullHeight) {
            double inset = Math.min(MAX_INSET, INSET_SHARE * Math.min(fullWidth, fullHeight));
            setCompact(false);
            boolean stacked = fits(name.prefHeight(-1.0) + text.prefHeight(-1.0) + LABEL_GAP, fullHeight, inset)
                    && fits(text.prefWidth(-1.0), fullWidth, inset);
            setCompact(!stacked);
            double nameWidth = Math.ceil(name.prefWidth(-1.0));
            double textWidth = Math.ceil(text.prefWidth(-1.0));
            double lineHeight = Math.max(name.prefHeight(-1.0), text.prefHeight(-1.0));
            boolean line = !stacked && fits(lineHeight, fullHeight, 0.0);
            boolean both = line && fits(nameWidth + LABEL_GAP + textWidth, fullWidth, inset);
            boolean labeled = chart.isLabelsVisible();
            name.setVisible(labeled && (stacked || line && fits(nameWidth, fullWidth, inset)));
            text.setVisible(labeled && (stacked || both));
            if (stacked) {
                name.resizeRelocate(inset, inset, Math.max(0.0, Math.min(nameWidth, width - 2.0 * inset)),
                        name.prefHeight(-1.0));
                text.resizeRelocate(inset, height - inset - text.prefHeight(-1.0), textWidth, text.prefHeight(-1.0));
            } else {
                double start = (width - nameWidth - (both ? LABEL_GAP + textWidth : 0.0)) / 2.0;
                name.resizeRelocate(start, (height - lineHeight) / 2.0, nameWidth, lineHeight);
                text.resizeRelocate(start + nameWidth + LABEL_GAP, (height - lineHeight) / 2.0, textWidth, lineHeight);
            }
        }

        private boolean fits(double size, double room, double inset) {
            return size + 2.0 * inset <= room;
        }

        private void setCompact(boolean value) {
            if (compact == null || compact != value) {
                compact = value;
                pane.pseudoClassStateChanged(COMPACT, value);
                pane.applyCss();
            }
        }
    }
}
