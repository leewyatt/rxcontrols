package io.github.leewyatt.rxcontrols.animation.page;

import javafx.collections.ObservableList;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.Rectangle;

/**
 * Clip that reveals the cells of a grid one at a time in a fixed order. The
 * grid and its cells are fixed when the clip is created, once per transition;
 * a frame only changes how many cells are shown and where they lie.
 */
final class GridRevealClip extends Group {

    private final int rows;
    private final int cols;
    // Cells in reveal order, with the row and column of each.
    private final Rectangle[] cells;
    private final int[] cellRows;
    private final int[] cellCols;

    /**
     * Creates the clip for a grid.
     *
     * @param order the reveal sequence number of each cell, indexed by row
     *              and column; a permutation of {@code 0 .. rows * cols - 1}
     */
    GridRevealClip(int[][] order) {
        rows = order.length;
        cols = order[0].length;
        int total = rows * cols;
        cells = new Rectangle[total];
        cellRows = new int[total];
        cellCols = new int[total];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int seq = order[r][c];
                cells[seq] = new Rectangle();
                cellRows[seq] = r;
                cellCols[seq] = c;
            }
        }
    }

    /**
     * Shows the share of cells reached at the given progress, laid out over a
     * pane of the given size.
     *
     * @param progress the transition progress; 1.0 or more shows every cell
     * @param width    the pane width
     * @param height   the pane height
     */
    void reveal(double progress, double width, double height) {
        int total = cells.length;
        int revealed = progress >= 1.0 ? total : Math.max(0, (int) (progress * total));
        ObservableList<Node> shown = getChildren();
        if (shown.size() > revealed) {
            shown.remove(revealed, shown.size());
        }
        for (int i = shown.size(); i < revealed; i++) {
            shown.add(cells[i]);
        }
        double cellW = width / cols;
        double cellH = height / rows;
        for (int i = 0; i < revealed; i++) {
            Rectangle cell = cells[i];
            cell.setX(cellCols[i] * cellW);
            cell.setY(cellRows[i] * cellH);
            cell.setWidth(cellW);
            cell.setHeight(cellH);
        }
    }
}
