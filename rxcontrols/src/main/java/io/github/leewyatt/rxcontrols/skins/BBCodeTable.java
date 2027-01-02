package io.github.leewyatt.rxcontrols.skins;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * A table in a BBCode document. The columns are as wide as their content if there is room for it.
 * Otherwise they share the width, so that those with much text give up the most.
 */
final class BBCodeTable extends Region {

    private record Cell(Region node, int column, int span) {
    }

    private final List<List<Cell>> rows = new ArrayList<>();
    private int columnCount;

    // Measuring text is the expensive part, and a layout pass asks several times
    private double[] minWidths;
    private double[] prefWidths;
    private double[] rowHeights;
    private double rowHeightsWidth;

    BBCodeTable() {
        getStyleClass().add("table");
    }

    void addRow() {
        rows.add(new ArrayList<>());
    }

    /** Adds a cell at the end of the last row. */
    void addCell(Region node, int span) {
        List<Cell> row = rows.get(rows.size() - 1);
        int column = row.isEmpty() ? 0 : row.get(row.size() - 1).column + row.get(row.size() - 1).span;
        row.add(new Cell(node, column, span));
    }

    /**
     * Shows the cells. A column in which no cell begins is left out: a cell can ask for many more than
     * there are, to be as wide as the table.
     *
     * @param emptyCell creates what fills a row that is shorter than others
     */
    void complete(Supplier<Region> emptyCell) {
        int[] columns = rows.stream().flatMap(List::stream).mapToInt(Cell::column).distinct().sorted().toArray();
        columnCount = columns.length;
        List<Node> nodes = new ArrayList<>();
        for (List<Cell> row : rows) {
            int end = 0;
            for (int i = 0; i < row.size(); i++) {
                Cell cell = row.get(i);
                int start = end;
                end = Arrays.binarySearch(columns, cell.column + cell.span);
                end = end < 0 ? -end - 1 : end;
                row.set(i, new Cell(cell.node, start, end - start));
            }
            if (end < columnCount) {
                // One for all: many rows with one cell each and a long one are not a grid of nodes
                row.add(new Cell(emptyCell.get(), end, columnCount - end));
            }
            for (Cell cell : row) {
                nodes.add(cell.node);
            }
        }
        getChildren().setAll(nodes);
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    public void requestLayout() {
        minWidths = null;
        prefWidths = null;
        rowHeights = null;
        super.requestLayout();
    }

    // ==================== Columns ====================

    private void measureColumns() {
        if (prefWidths != null) {
            return;
        }
        // Not into the fields: a cell can request a layout while it is measured, which resets them
        double[] min = new double[columnCount];
        double[] pref = new double[columnCount];
        measureCells(min, pref, false);
        measureCells(min, pref, true);
        minWidths = min;
        prefWidths = pref;
    }

    private void measureCells(double[] min, double[] pref, boolean spanning) {
        for (List<Cell> row : rows) {
            for (Cell cell : row) {
                if (cell.span > 1 == spanning) {
                    widen(min, cell, snapSizeX(cell.node.minWidth(-1)));
                    widen(pref, cell, snapSizeX(cell.node.prefWidth(-1)));
                }
            }
        }
    }

    private static void widen(double[] widths, Cell cell, double width) {
        double missing = width - sum(widths, cell.column, cell.column + cell.span);
        if (missing > 0) {
            for (int i = cell.column; i < cell.column + cell.span; i++) {
                widths[i] += missing / cell.span;
            }
        }
    }

    private static double sum(double[] widths, int start, int end) {
        double sum = 0;
        for (int i = start; i < end; i++) {
            sum += widths[i];
        }
        return sum;
    }

    /** Returns where the columns begin in a table of a width, and where the last one ends. */
    private double[] columnsFor(double width) {
        measureColumns();
        double min = sum(minWidths, 0, columnCount);
        double pref = sum(prefWidths, 0, columnCount);
        double part = pref <= min ? 1 : Math.max(0, Math.min(1, (width - min) / (pref - min)));
        double[] edges = new double[columnCount + 1];
        double edge = 0;
        for (int i = 0; i < columnCount; i++) {
            edge += minWidths[i] + part * (prefWidths[i] - minWidths[i]);
            edges[i + 1] = snapPositionX(edge);
        }
        return edges;
    }

    // ==================== Layout ====================

    private double horizontalInsets() {
        return snappedLeftInset() + snappedRightInset();
    }

    @Override
    protected double computeMinWidth(double height) {
        measureColumns();
        return sum(minWidths, 0, columnCount) + horizontalInsets();
    }

    @Override
    protected double computePrefWidth(double height) {
        measureColumns();
        return sum(prefWidths, 0, columnCount) + horizontalInsets();
    }

    @Override
    protected double computeMaxWidth(double height) {
        return computePrefWidth(height);
    }

    @Override
    protected double computePrefHeight(double width) {
        double[] heights = rowHeightsFor(width < 0 ? prefWidth(-1) : width);
        return snappedTopInset() + sum(heights, 0, heights.length) + snappedBottomInset();
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    private double[] rowHeightsFor(double width) {
        if (rowHeights != null && rowHeightsWidth == width) {
            return rowHeights;
        }
        double[] edges = columnsFor(width - horizontalInsets());
        double[] heights = new double[rows.size()];
        for (int i = 0; i < heights.length; i++) {
            for (Cell cell : rows.get(i)) {
                double cellWidth = edges[cell.column + cell.span] - edges[cell.column];
                heights[i] = Math.max(heights[i], snapSizeY(cell.node.prefHeight(cellWidth)));
            }
        }
        rowHeights = heights;
        rowHeightsWidth = width;
        return heights;
    }

    @Override
    protected void layoutChildren() {
        double[] heights = rowHeightsFor(getWidth());
        double[] edges = columnsFor(getWidth() - horizontalInsets());
        double y = snappedTopInset();
        for (int i = 0; i < heights.length; i++) {
            for (Cell cell : rows.get(i)) {
                cell.node.resizeRelocate(snappedLeftInset() + edges[cell.column], y,
                        edges[cell.column + cell.span] - edges[cell.column], heights[i]);
            }
            y += heights[i];
        }
    }
}
