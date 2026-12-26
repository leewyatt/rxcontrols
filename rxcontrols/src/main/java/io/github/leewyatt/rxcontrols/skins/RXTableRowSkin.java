package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableRow;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;

/**
 * Default skin of {@link RXTableRow}: places the row's cells across the columns in view.
 * The cells sit in three segments, start, center and end; only the center segment
 * follows the horizontal offset, and only the cells of center columns in view exist.
 * A cell whose column leaves the view goes back to the table's spare cells, unless it is
 * being edited.
 *
 * <p>The table hands this skin the column plan, the horizontal offset and the columns in
 * view on every layout pass; {@link #layoutChildren(double, double, double, double)}
 * places nothing. A custom row skin must extend this class so the cells are placed.
 *
 * @param <S> the row item type
 */
public class RXTableRowSkin<S> extends RXSkinBase<RXTableRow<S>> {

    private final Pane startSegment = new Pane();
    private final Pane centerSegment = new Pane();
    private final Pane endSegment = new Pane();
    private final Rectangle centerClip = new Rectangle();

    private ColumnPlan.Structure structure = ColumnPlan.Structure.EMPTY;
    // The cell of each plan leaf, or null while the leaf has none.
    private RXTableCell<?, ?>[] cells = new RXTableCell<?, ?>[0];
    private int shownFirst = -1;
    private int shownLast = -1;
    // The center leaf whose cell is being edited while its column is out of view, or -1:
    // the cell stays until the edit ends, with its editor and what was typed.
    private int editingLeaf = -1;
    private ColumnPlan lastPlan;
    private double lastScrollX = Double.NaN;
    private double lastWidth = -1.0;
    private double lastHeight = -1.0;
    private TableCellPool pool;
    // The column whose cell has the keyboard focus ring, or null for none.
    private RXTableColumn<?, ?> focusedColumn;
    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

    /**
     * Creates the skin.
     *
     * @param row the row
     */
    public RXTableRowSkin(RXTableRow<S> row) {
        super(row);
        // Presses must reach the table, which selects the row.
        consumeMouseEvents(false);
        startSegment.getStyleClass().add("start-segment");
        centerSegment.getStyleClass().add("center-segment");
        endSegment.getStyleClass().add("end-segment");
        startSegment.setManaged(false);
        centerSegment.setManaged(false);
        endSegment.setManaged(false);
        // Weak: setSkin drops a second skin of the installed class without disposing it.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        row.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> row.skinProperty().removeListener(weakSkinListener));
    }

    // A skin is built before setSkin installs it; only an installed skin adds its nodes.
    private void activate() {
        RXTableRow<S> row = getSkinnable();
        if (activated || disposed || row == null || row.getSkin() != this) {
            return;
        }
        activated = true;
        getChildren().addAll(startSegment, centerSegment, endSegment);
    }

    /**
     * Places nothing: the table places the cells through this skin on every layout pass
     * of its viewport.
     *
     * @param contentX      the content area x
     * @param contentY      the content area y
     * @param contentWidth  the content area width
     * @param contentHeight the content area height
     */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
    }

    // ==================== Cell placement ====================

    // Places the cells for one layout pass, the center cells at the viewport's placed
    // offset. A rebound row binds every kept cell to its new index; otherwise only cells
    // that are new to the row are bound.
    void layoutCells(ColumnPlan plan, TableCellPool cellPool, double scrollX, int centerFirst, int centerLast,
                     double width, double height, boolean rebound) {
        pool = cellPool;
        if (plan.structure != structure) {
            releaseCells();
            structure = plan.structure;
            cells = new RXTableCell<?, ?>[plan.leafCount()];
        } else if (lastPlan != null && (plan.startCount != lastPlan.startCount || plan.endCount != lastPlan.endCount)) {
            // Frozen leaves started or stopped scrolling: their cells change segment.
            releaseCells();
        }
        boolean geometry = plan != lastPlan || width != lastWidth || height != lastHeight;
        boolean scrolled = scrollX != lastScrollX;
        lastPlan = plan;
        lastWidth = width;
        lastHeight = height;
        lastScrollX = scrollX;
        RXTableRow<S> row = getSkinnable();
        int rowIndex = row.getIndex();

        if (editingLeaf >= 0) {
            if (editingLeaf >= centerFirst && editingLeaf <= centerLast) {
                // Back in view: placed with the other center cells below.
                editingLeaf = -1;
            } else if (cells[editingLeaf] == null || !cells[editingLeaf].isEditing()) {
                release(editingLeaf);
                editingLeaf = -1;
            }
        }
        for (int leaf = shownFirst; leaf >= 0 && leaf <= shownLast; leaf++) {
            if (leaf < centerFirst || leaf > centerLast) {
                if (cells[leaf] != null && cells[leaf].isEditing()) {
                    editingLeaf = leaf;
                } else {
                    release(leaf);
                }
            }
        }
        if (rebound) {
            for (RXTableCell<?, ?> cell : cells) {
                if (cell != null) {
                    cell.updateIndex(rowIndex);
                }
            }
        }
        int startCount = plan.startCount;
        int endFrom = startCount + plan.centerCount;
        if (geometry) {
            double centerWidth = Math.max(0.0, width - plan.startWidth - plan.endWidth);
            startSegment.resizeRelocate(0.0, 0.0, plan.startWidth, height);
            centerSegment.resizeRelocate(plan.startWidth, 0.0, centerWidth, height);
            endSegment.resizeRelocate(width - plan.endWidth, 0.0, plan.endWidth, height);
            // Only a frozen segment can overlap the center cells; without one, the
            // viewport's own clip is enough.
            if (startCount > 0 || plan.endCount > 0) {
                centerClip.setWidth(centerWidth);
                centerClip.setHeight(height);
                centerSegment.setClip(centerClip);
            } else {
                centerSegment.setClip(null);
            }
        }
        for (int leaf = 0; leaf < startCount; leaf++) {
            place(plan, leaf, startSegment, plan.offsets[leaf], height, row, geometry);
        }
        for (int leaf = endFrom; leaf < plan.leafCount(); leaf++) {
            place(plan, leaf, endSegment, plan.offsets[leaf], height, row, geometry);
        }
        for (int leaf = centerFirst; leaf >= 0 && leaf <= centerLast; leaf++) {
            boolean move = geometry || scrolled || leaf < shownFirst || leaf > shownLast;
            place(plan, leaf, centerSegment, plan.offsets[leaf] - scrollX, height, row, move);
        }
        if (editingLeaf >= 0) {
            place(plan, editingLeaf, centerSegment, plan.offsets[editingLeaf] - scrollX, height, row,
                    geometry || scrolled);
        }
        shownFirst = centerFirst;
        shownLast = centerLast;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void place(ColumnPlan plan, int leaf, Pane segment, double x, double height, RXTableRow<S> row,
                       boolean move) {
        RXTableCell cell = cells[leaf];
        boolean placed = move;
        if (cell == null) {
            RXTableColumn column = structure.leaves.get(leaf);
            cell = pool.acquire(column);
            cells[leaf] = cell;
            cell.updateTableRow(row);
            cell.updateTableColumn(column);
            cell.updateIndex(row.getIndex());
            cell.updateTableFocus(column == focusedColumn);
            segment.getChildren().add(cell);
            // A cell attached in the middle of a layout pass would otherwise be painted
            // once without its styles.
            cell.applyCss();
            placed = true;
        }
        if (placed) {
            cell.resizeRelocate(x, 0.0, plan.widths[leaf], height);
        }
    }

    private void release(int leaf) {
        RXTableCell<?, ?> cell = cells[leaf];
        if (cell == null) {
            return;
        }
        cells[leaf] = null;
        if (cell.isEditing()) {
            // While its editor is still in the scene, to give the focus back to the table.
            cell.cancelEdit();
        }
        ((Pane) cell.getParent()).getChildren().remove(cell);
        pool.release(cell);
    }

    // The cell this row shows for the column, or null while the column is out of view.
    RXTableCell<?, ?> cellFor(RXTableColumn<?, ?> column) {
        int leaf = structure.leaves.indexOf(column);
        return leaf >= 0 && leaf < cells.length ? cells[leaf] : null;
    }

    // Puts the keyboard focus ring on the cell of the column, or on none for null. Every
    // cell takes the ring, or drops it, when it is placed.
    void focusCell(RXTableColumn<?, ?> column) {
        if (column == focusedColumn) {
            return;
        }
        RXTableCell<?, ?> previous = cellFor(focusedColumn);
        if (previous != null) {
            previous.updateTableFocus(false);
        }
        focusedColumn = column;
        RXTableCell<?, ?> next = cellFor(column);
        if (next != null) {
            next.updateTableFocus(true);
        }
    }

    // Gives every cell back to the pool, for a row the viewport no longer shows.
    void releaseCells() {
        if (pool != null) {
            for (int leaf = 0; leaf < cells.length; leaf++) {
                release(leaf);
            }
        }
        shownFirst = -1;
        shownLast = -1;
        editingLeaf = -1;
        lastPlan = null;
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        disposed = true;
        releaseCells();
        getChildren().removeAll(startSegment, centerSegment, endSegment);
    }
}
