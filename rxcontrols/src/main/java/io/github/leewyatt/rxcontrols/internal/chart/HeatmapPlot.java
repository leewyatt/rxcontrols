package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import javafx.geometry.NodeOrientation;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the cells of an {@link RXHeatmapChart} on a canvas, which keeps a year of days as
 * light as a week.
 */
public final class HeatmapPlot extends ChartPlot {

    private static final double LABEL_GAP = 8.0;
    private static final double LABEL_DISTANCE = 12.0;

    /** The part of the width the row names take at most. */
    private static final double MAX_NAME_SHARE = 0.4;

    /** The part of a cell and its gap that the gap takes at most. */
    private static final double MAX_GAP_SHARE = 0.3;

    /** The share of the high color in the level above the lowest one, less one step. */
    private static final double FIRST_SHARE = 0.25;

    private static final double VALUE_INSET = 2.0;

    private final RXHeatmapChart chart;
    private final ScaleLegend scaleLegend = new ScaleLegend();
    private final Canvas canvas = new Canvas();
    private final Rectangle highlight = new Rectangle();
    private final Group columnNames = new Group();
    private final Group rowNames = new Group();
    private final Label sizer = new Label();
    private final Text valueSizer = new Text();
    private final List<Row> rows = new ArrayList<>();
    private Color[] palette = {};
    private double low;
    private double high;
    private int columns;
    private int formerColumns;
    private int hoveredRow = -1;
    private int hoveredColumn = -1;

    // The drawn cells, for finding the one under the pointer.
    private double left;
    private double top;
    private double cellWidth;
    private double cellHeight;
    private double gap;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public HeatmapPlot(RXHeatmapChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
        highlight.getStyleClass().add("highlight");
        highlight.setFill(null);
        highlight.setVisible(false);
        sizer.getStyleClass().add("category-label");
        sizer.setVisible(false);
        valueSizer.getStyleClass().add("value-label");
        valueSizer.setVisible(false);
        columnNames.setAutoSizeChildren(false);
        rowNames.setAutoSizeChildren(false);
        getChildren().addAll(canvas, highlight, columnNames, rowNames, sizer, valueSizer);
    }

    /**
     * Returns the legend, which shows the colors of the levels.
     *
     * @return the legend
     */
    public ScaleLegend getScaleLegend() {
        return scaleLegend;
    }

    // ==================== Data ====================

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return rows.stream().anyMatch(row -> !row.levels.isEmpty());
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        matchRows();
        formerColumns = columns;
        columns = chart.getCategories().size();
        if (columns == 0) {
            for (Row row : rows) {
                columns = Math.max(columns, row.series.getValues().size());
            }
        }
        readRange();
        readPalette();
        boolean changed = false;
        for (Row row : rows) {
            double[] levels = new double[columns];
            for (int i = 0; i < columns; i++) {
                levels[i] = level(row.valueAt(i));
            }
            changed |= row.levels.aim(levels);
        }
        scaleLegend.show(palette, chart.getLessText(), chart.getMoreText());
        return changed;
    }

    private void matchRows() {
        Map<RXChartSeries, Row> known = new IdentityHashMap<>();
        rows.forEach(row -> known.put(row.series, row));
        rows.clear();
        if (chart.getData() != null) {
            for (RXChartSeries series : chart.getData()) {
                if (series.isVisible()) {
                    Row row = known.remove(series);
                    rows.add(row == null ? new Row(series) : row);
                }
            }
        }
    }

    private void readRange() {
        low = chart.getLowerBound();
        high = chart.getUpperBound();
        if (!chart.isAutoRanging()) {
            return;
        }
        low = 0.0;
        high = Double.NEGATIVE_INFINITY;
        for (Row row : rows) {
            for (int i = 0; i < columns; i++) {
                double value = row.valueAt(i);
                if (!Double.isNaN(value)) {
                    low = Math.min(low, value);
                    high = Math.max(high, value);
                }
            }
        }
        high = Math.max(low, high);
    }

    private void readPalette() {
        Color highColor = context.color(0, chart.getHighColor());
        palette = new Color[Math.max(2, chart.getLevelCount())];
        palette[0] = context.trackColor();
        for (int i = 1; i < palette.length; i++) {
            palette[i] = palette[0].interpolate(highColor, FIRST_SHARE + (1.0 - FIRST_SHARE) * i
                    / (palette.length - 1));
        }
    }

    private double level(double value) {
        if (Double.isNaN(value)) {
            return Double.NaN;
        }
        int highest = palette.length - 1;
        if (value <= low) {
            return 0.0;
        }
        return value >= high ? highest : Math.max(1.0, Math.ceil((value - low) / (high - low) * highest - 1e-9));
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        for (Row row : rows) {
            row.levels.commit(0, 0, index -> progress(index, formerColumns), 0.0);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        for (Row row : rows) {
            row.levels.startFrom(index -> 0.0);
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        return List.of();
    }

    // ==================== Drawing ====================

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        double nameWidth = 0.0;
        for (Row row : rows) {
            sizer.setText(row.series.getName());
            nameWidth = Math.max(nameWidth, Math.ceil(sizer.prefWidth(-1.0)));
        }
        List<String> names = chart.getCategories();
        double nameHeight = Math.ceil(sizer.prefHeight(-1.0));
        left = nameWidth > 0.0 ? Math.min(nameWidth, width * MAX_NAME_SHARE) + LABEL_GAP : 0.0;
        top = names.isEmpty() ? 0.0 : nameHeight + LABEL_GAP;
        double areaWidth = Math.max(0.0, width - left);
        double areaHeight = Math.max(0.0, height - top);
        double wanted = Math.max(0.0, chart.getCellGap());
        int rowCount = Math.max(1, rows.size());
        int columnCount = Math.max(1, columns);
        gap = Math.min(wanted, MAX_GAP_SHARE * Math.min(areaWidth / columnCount, areaHeight / rowCount));
        cellWidth = Math.max(0.0, (areaWidth + gap) / columnCount - gap);
        cellHeight = Math.max(0.0, (areaHeight + gap) / rowCount - gap);

        drawCells(areaWidth, areaHeight);
        drawColumnNames(names, width);
        drawRowNames(nameHeight);
        drawHighlight();
    }

    private void drawCells(double width, double height) {
        canvas.relocate(left, top);
        canvas.setWidth(width);
        canvas.setHeight(height);
        GraphicsContext graphics = canvas.getGraphicsContext2D();
        graphics.clearRect(0.0, 0.0, width, height);
        // A canvas is never mirrored, so its columns run from the right by hand.
        boolean mirrored = getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        double arc = 2.0 * Math.max(0.0, Math.min(chart.getCellRadius(), Math.min(cellWidth, cellHeight) / 2.0));
        boolean labeled = chart.isValueLabelsVisible();
        if (labeled) {
            graphics.setFont(valueSizer.getFont());
            graphics.setTextAlign(TextAlignment.CENTER);
            graphics.setTextBaseline(VPos.CENTER);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            double y = cellY(i);
            double bottom = cellY(i + 1) - gap;
            for (int j = 0; j < columns; j++) {
                double level = row.levels.at(j, progress(j, columns));
                if (Double.isNaN(level)) {
                    continue;
                }
                double start = cellX(j);
                double end = cellX(j + 1) - gap;
                double x = mirrored ? width - end : start;
                Color color = colorAt(level);
                graphics.setFill(color);
                graphics.fillRoundRect(x, y, end - start, bottom - y, arc, arc);
                if (labeled) {
                    drawValue(graphics, row, j, x, y, end - start, bottom - y, color);
                }
            }
        }
    }

    private void drawValue(GraphicsContext graphics, Row row, int column, double x, double y, double width,
                           double height, Color fill) {
        String text = context.valueText(row.valueAt(column));
        valueSizer.setText(text);
        if (valueSizer.getLayoutBounds().getWidth() + 2.0 * VALUE_INSET <= width
                && valueSizer.getLayoutBounds().getHeight() <= height) {
            graphics.setFill(ChartColors.fade(ChartColors.ink(fill),
                    isEntering() ? progress(column, columns) : 1.0));
            graphics.fillText(text, x + width / 2.0, y + height / 2.0);
        }
    }

    /** The start of a column, on a whole pixel while the cells are large enough to stay even. */
    private double cellX(int column) {
        double x = column * (cellWidth + gap);
        return cellWidth >= 4.0 ? Math.rint(x) : x;
    }

    private double cellY(int row) {
        double y = row * (cellHeight + gap);
        return cellHeight >= 4.0 ? Math.rint(y) : y;
    }

    private Color colorAt(double level) {
        int lower = Math.max(0, Math.min(palette.length - 1, (int) Math.floor(level)));
        int upper = Math.min(palette.length - 1, lower + 1);
        return level == lower ? palette[lower] : palette[lower].interpolate(palette[upper], level - lower);
    }

    private void drawColumnNames(List<String> names, double width) {
        double widest = 0.0;
        for (String name : names) {
            sizer.setText(name);
            widest = Math.max(widest, sizer.prefWidth(-1.0));
        }
        int every = every(widest + LABEL_DISTANCE, cellWidth + gap);
        int used = 0;
        double end = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < names.size(); i += every) {
            Label label = label(columnNames, used, names.get(i));
            double labelWidth = Math.min(width - left, Math.ceil(label.prefWidth(-1.0)));
            double x = left + cellX(i) + cellWidth / 2.0 - labelWidth / 2.0;
            x = Math.max(0.0, Math.min(x, width - labelWidth));
            // Kept inside the plot, the last name may come too close to the one before it.
            if (x - end >= LABEL_DISTANCE / 2.0) {
                label.resizeRelocate(x, 0.0, labelWidth, label.prefHeight(-1.0));
                end = x + labelWidth;
                used++;
            }
        }
        columnNames.getChildren().remove(used, columnNames.getChildren().size());
    }

    private void drawRowNames(double nameHeight) {
        int every = every(nameHeight, cellHeight + gap);
        int used = 0;
        for (int i = 0; i < rows.size(); i += every) {
            Label label = label(rowNames, used++, rows.get(i).series.getName());
            double labelWidth = Math.max(0.0, Math.min(left - LABEL_GAP, Math.ceil(label.prefWidth(-1.0))));
            label.resizeRelocate(left - LABEL_GAP - labelWidth,
                    snapPositionY(top + cellY(i) + cellHeight / 2.0 - nameHeight / 2.0), labelWidth, nameHeight);
        }
        rowNames.getChildren().remove(used, rowNames.getChildren().size());
    }

    private static int every(double needed, double pitch) {
        return pitch > 0.0 ? Math.max(1, (int) Math.ceil(needed / pitch - 0.01)) : Integer.MAX_VALUE / 2;
    }

    private static Label label(Group group, int position, String text) {
        if (group.getChildren().size() <= position) {
            Label created = new Label();
            created.getStyleClass().add("category-label");
            group.getChildren().add(created);
            created.applyCss();
        }
        Label label = (Label) group.getChildren().get(position);
        label.setText(text);
        return label;
    }

    // ==================== Pointer ====================

    private int cellAt(double position, double size, int count) {
        double pitch = size + gap;
        int index = position < 0.0 || pitch <= 0.0 ? -1 : (int) (position / pitch);
        return index < count ? index : -1;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        int row = cellAt(y - top, cellHeight, rows.size());
        int column = cellAt(x - left, cellWidth, columns);
        double value = row < 0 || column < 0 ? Double.NaN : rows.get(row).valueAt(column);
        if (Double.isNaN(value)) {
            endHover();
            return;
        }
        if (row != hoveredRow || column != hoveredColumn) {
            hoveredRow = row;
            hoveredColumn = column;
            drawHighlight();
        }
        List<String> names = chart.getCategories();
        context.showTooltip(column < names.size() ? names.get(column) : null,
                List.of(new TooltipRow(palette[(int) level(value)], rows.get(row).series.getName(),
                        context.valueText(value))), x, y);
    }

    private void drawHighlight() {
        boolean shown = hoveredRow >= 0 && hoveredRow < rows.size() && hoveredColumn < columns;
        highlight.setVisible(shown);
        if (shown) {
            double x = cellX(hoveredColumn);
            double y = cellY(hoveredRow);
            highlight.setX(left + x);
            highlight.setY(top + y);
            highlight.setWidth(cellX(hoveredColumn + 1) - gap - x);
            highlight.setHeight(cellY(hoveredRow + 1) - gap - y);
            double arc = 2.0 * Math.max(0.0, chart.getCellRadius());
            highlight.setArcWidth(arc);
            highlight.setArcHeight(arc);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        if (hoveredRow >= 0) {
            hoveredRow = -1;
            drawHighlight();
        }
        context.hideTooltip();
    }

    /** {@inheritDoc} */
    @Override
    protected void click(double x, double y) {
        int row = cellAt(y - top, cellHeight, rows.size());
        int column = cellAt(x - left, cellWidth, columns);
        if (row >= 0 && column >= 0 && !Double.isNaN(rows.get(row).valueAt(column))) {
            context.fireAction(rows.get(row).series, column);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        // The legend has no entries.
    }

    private static final class Row {

        private final RXChartSeries series;
        private final TweenRow levels = new TweenRow();

        private Row(RXChartSeries series) {
            this.series = series;
        }

        private double valueAt(int index) {
            Number number = index < series.getValues().size() ? series.getValues().get(index) : null;
            return number == null || !Double.isFinite(number.doubleValue()) ? Double.NaN : number.doubleValue();
        }
    }
}
