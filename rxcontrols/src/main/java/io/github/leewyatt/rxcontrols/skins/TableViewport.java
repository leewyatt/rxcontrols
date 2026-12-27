package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXScrollAxis;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.internal.TableViewAccess;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.util.Callback;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The scrolling body of a table: vertical virtualization from the shared viewport shell,
 * plus the horizontal offset of the center columns and the range of center columns in
 * view. A row stays bound to its index while that index stays in view, so a vertical
 * scroll step binds only the rows that come into view.
 *
 * @param <S> the row item type
 */
final class TableViewport<S> extends VirtualViewportBase<S, RXTableRow<S>> {

    // Floating-point residue of adding up the snapped column widths, in pixels.
    private static final double OVERFLOW_EPSILON = 1.0e-6;

    private final RXTableView<S> control;
    private final TableCellPool spareCells = new TableCellPool();
    private ColumnPlan plan;
    private double rowHeight = RXTableView.DEFAULT_FIXED_CELL_SIZE;
    // Primitive on purpose: the shell's smooth-scroll engine reads it from the super
    // constructor, before the fields of this class are initialized.
    private double scrollX;
    private double placedScrollX;
    private double cachedMaxScrollX;
    private int centerFirst = -1;
    private int centerLast = -1;
    private boolean rebindAll;
    // Scratch space of one layout pass: the row kept for each index in view, and the
    // rows free to take another index.
    private RXTableRow<S>[] rowsInView;
    private final List<RXTableRow<S>> freeRows = new ArrayList<>();
    // Holds the item of the row being measured for an auto fit; never shown.
    private RXTableRow<S> measureRow;
    // The row with the cell being edited keeps its node while the edit lasts, out of view
    // too: another row taking the node would discard the editor and what was typed.
    private RXTableRow<S> editingRow;
    private int editingIndex = -1;

    TableViewport(RXTableView<S> control) {
        this.control = control;
    }

    // ==================== Skin-facing API ====================

    // Called by the skin during its own layout pass, right before it lays this viewport
    // out: a new plan or row height lays the rows out again in that same pass.
    void setPlan(ColumnPlan value, double height) {
        if (value != plan || height != rowHeight) {
            plan = value;
            rowHeight = height;
            requestLayout();
        }
    }

    // Binds every row in view again on the next pass, for a change of the items or of
    // how their values are read.
    void rebindAll() {
        rebindAll = true;
        requestLayout();
    }

    // Keeps the row of the cell being edited, or lets it go for null.
    void setEditingRow(RXTableRow<S> row) {
        editingRow = row;
        editingIndex = row == null ? -1 : row.getIndex();
        requestLayout();
    }

    // The index the kept row's item moved to; the pass that binds every row again applies it.
    void moveEditingRow(int index) {
        editingIndex = index;
    }

    double scrollX() {
        return scrollX;
    }

    // The offset the center cells are placed at: the scroll offset on the pixel grid. The
    // columns in view are found with the same value.
    double placedScrollX() {
        return placedScrollX;
    }

    int centerFirst() {
        return centerFirst;
    }

    int centerLast() {
        return centerLast;
    }

    /**
     * Scrolls so the row at {@code index} lands per {@code alignment}.
     *
     * @param index     a valid row index
     * @param alignment where the row should land
     * @return {@code true} if the request was applied; {@code false} when the viewport
     *         has no height yet, so the caller should keep it pending
     */
    boolean scrollToIndex(int index, RXScrollAlignment alignment) {
        double viewportHeight = getHeight();
        if (viewportHeight <= 0.0) {
            return false;
        }
        double maxScroll = Math.max(0.0, itemCount() * rowHeight - viewportHeight);
        double target = targetScrollFor(index * rowHeight, rowHeight, viewportHeight, alignment);
        stopSmoothScrolling();
        setVerticalScrollOffset(RXMath.clamp(target, 0.0, maxScroll));
        return true;
    }

    /**
     * Scrolls horizontally the minimum distance that shows the center leaves from
     * {@code firstLeaf} to {@code lastLeaf}; a range wider than the center area is
     * aligned to its start. Leaves of a frozen segment are always in view.
     *
     * @param firstLeaf the first plan leaf
     * @param lastLeaf  the last plan leaf
     * @return {@code true} if the request was applied; {@code false} when the viewport
     *         has no width yet, so the caller should keep it pending
     */
    boolean scrollToLeaves(int firstLeaf, int lastLeaf) {
        ColumnPlan current = plan;
        if (getWidth() <= 0.0 || current == null) {
            return false;
        }
        if (!current.isCenterLeaf(firstLeaf)) {
            return true;
        }
        double centerWidth = centerViewportWidth(current, widthBesideScrollBar());
        double start = current.offsets[firstLeaf];
        double end = current.offsets[lastLeaf] + current.widths[lastLeaf];
        double target = scrollX;
        if (start < scrollX || end - start > centerWidth) {
            target = start;
        } else if (end > scrollX + centerWidth) {
            target = end - centerWidth;
        }
        double max = Math.max(0.0, current.centerWidth - centerWidth);
        stopSmoothScrolling();
        setHorizontalScrollOffset(RXMath.clamp(target, 0.0, max), max);
        return true;
    }

    /**
     * Returns whether a center leaf covers the whole center area, so that no scrolling
     * would show more of it.
     *
     * @param leaf the plan leaf
     * @return {@code true} if the leaf fills the center area
     */
    boolean fillsCenter(int leaf) {
        ColumnPlan current = plan;
        if (getWidth() <= 0.0 || current == null || !current.isCenterLeaf(leaf)) {
            return false;
        }
        double start = current.offsets[leaf];
        return start <= scrollX && start + current.widths[leaf]
                >= scrollX + centerViewportWidth(current, widthBesideScrollBar());
    }

    /**
     * Scrolls horizontally to the start of the next center column ({@code direction > 0})
     * or of the current or previous one ({@code direction < 0}).
     *
     * @param direction the direction, {@code 1} or {@code -1}
     */
    void stepColumn(int direction) {
        ColumnPlan current = plan;
        if (current == null || cachedMaxScrollX <= 0.0) {
            return;
        }
        int leaf = current.centerLeafAt(scrollX);
        if (leaf < 0) {
            return;
        }
        double target;
        if (direction > 0) {
            target = current.offsets[leaf] + current.widths[leaf];
        } else if (current.offsets[leaf] < scrollX) {
            target = current.offsets[leaf];
        } else {
            int previous = Math.max(current.startCount, leaf - 1);
            target = current.offsets[previous];
        }
        stopSmoothScrolling();
        setHorizontalScrollOffset(target);
    }

    // The widest cell of a column over the rows first..last and the pinned rows, measured
    // with a spare cell of the column: the column may be out of view and have no cells of
    // its own. The cell sits in this viewport while it is measured, so it is styled like
    // the others.
    @SuppressWarnings({"unchecked", "rawtypes"})
    double measureCells(RXTableColumn<S, ?> column, int first, int last) {
        List<S> pinnedTop = control.getPinnedTopItems();
        List<S> pinnedBottom = control.getPinnedBottomItems();
        boolean pinned = !pinnedTop.isEmpty() || !pinnedBottom.isEmpty();
        if (first > last && !pinned) {
            return 0.0;
        }
        if (measureRow == null) {
            measureRow = new RXTableRow<>();
            measureRow.updateTableView(control);
        }
        boolean defaultCell = column.getCellFactory() == null;
        RXTableCell cell = spareCells.acquire(column);
        cell.updateTableRow(measureRow);
        cell.updateTableColumn(column);
        getChildren().add(cell);
        cell.applyCss();
        double insets = cell.snappedLeftInset() + cell.snappedRightInset();
        double width = 0.0;
        for (int i = first; i <= last; i++) {
            // The default cell shows a node value as its graphic, and a node has one
            // parent: binding the spare cell would take the node from the cell in view.
            if (defaultCell && column.getCellData(i) instanceof Node node) {
                width = Math.max(width, insets + node.prefWidth(-1));
                continue;
            }
            measureRow.updateIndex(i);
            cell.updateIndex(i);
            cell.applyCss();
            width = Math.max(width, cell.prefWidth(-1));
        }
        // Pinned items are bound as their own rows bind them, with the index -1.
        for (RXTableRow.PinnedSide side : List.of(RXTableRow.PinnedSide.TOP, RXTableRow.PinnedSide.BOTTOM)) {
            for (S item : side == RXTableRow.PinnedSide.TOP ? pinnedTop : pinnedBottom) {
                if (defaultCell && column.getCellData(item) instanceof Node node) {
                    width = Math.max(width, insets + node.prefWidth(-1));
                    continue;
                }
                TableViewAccess.updatePinnedRow(measureRow, side, item);
                cell.updateIndex(-1);
                cell.applyCss();
                width = Math.max(width, cell.prefWidth(-1));
            }
        }
        getChildren().remove(cell);
        if (pinned) {
            TableViewAccess.updatePinnedRow(measureRow, RXTableRow.PinnedSide.NONE, null);
        }
        measureRow.updateIndex(-1);
        spareCells.release(cell);
        return width;
    }

    @Override
    protected boolean scrollByPixels(double deltaY) {
        return applyPendingScrollDelta(deltaY, itemCount() * rowHeight);
    }

    @Override
    protected void dispose() {
        spareCells.clear();
        super.dispose();
    }

    private int itemCount() {
        ObservableList<S> items = control.getItems();
        return items == null ? 0 : items.size();
    }

    // The width left of the vertical scroll bar, from this pass's row count and height.
    private double widthBesideScrollBar() {
        boolean bar = itemCount() * rowHeight > getHeight();
        return Math.max(0.0, getWidth() - (bar ? scrollBarBreadth() : 0.0));
    }

    private static double centerViewportWidth(ColumnPlan current, double contentWidth) {
        return Math.max(0.0, contentWidth - current.startWidth - current.endWidth);
    }

    // ==================== Layout ====================

    @Override
    @SuppressWarnings("unchecked")
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        syncViewportClip(w, h);
        ColumnPlan current = plan;
        if (w <= 0.0 || h <= 0.0 || current == null) {
            resetToEmptyState(0.0, 0.0, false);
            return;
        }
        int count = itemCount();
        double maxScroll = Math.max(0.0, count * rowHeight - h);
        cachedMaxScroll = maxScroll;
        explicitScrollPending = false;
        scrollY = RXMath.clamp(scrollY, 0.0, maxScroll);

        double barBreadth = configureAndPositionScrollBar(maxScroll, w, h);
        double contentWidth = Math.max(0.0, w - barBreadth);
        // The horizontal state is kept for an empty table too: its header still scrolls.
        double centerWidth = centerViewportWidth(current, contentWidth);
        // Less than half a device pixel is the rounding of the widths, not columns to
        // scroll to: snapping makes it 0, and without snapping the epsilon does.
        double overflow = snapPositionX(current.centerWidth - centerWidth);
        cachedMaxScrollX = overflow > OVERFLOW_EPSILON ? overflow : 0.0;
        scrollX = RXMath.clamp(scrollX, 0.0, cachedMaxScrollX);
        placedScrollX = snapPositionX(scrollX);
        if (current.centerCount > 0 && centerWidth > 0.0) {
            centerFirst = current.centerLeafAt(placedScrollX);
            centerLast = current.centerLeafAt(placedScrollX + centerWidth - 1.0);
        } else {
            centerFirst = -1;
            centerLast = -1;
        }
        if (count == 0) {
            resetToEmptyState(w, h, true);
            return;
        }
        layoutContentLayer(contentWidth, h);

        int first = (int) Math.floor(scrollY / rowHeight);
        int last = Math.min(count - 1, (int) Math.floor((scrollY + h - 1.0) / rowHeight));
        int span = last - first + 1;
        if (rowsInView == null || rowsInView.length < span) {
            rowsInView = new RXTableRow[span];
        }
        Arrays.fill(rowsInView, 0, span, null);
        freeRows.clear();
        boolean rebindEvery = rebindAll;
        rebindAll = false;
        RXTableRow<S> kept = editingIndex < count ? editingRow : null;
        boolean keptInView = kept != null && editingIndex >= first && editingIndex <= last;
        if (keptInView) {
            rowsInView[editingIndex - first] = kept;
        }
        for (RXTableRow<S> row : cellPool) {
            if (row == kept) {
                continue;
            }
            int index = row.getIndex();
            // Also when every row is bound again: a control pressed in a row stays under
            // the pointer until the release.
            if (row.isVisible() && index >= first && index <= last && rowsInView[index - first] == null) {
                rowsInView[index - first] = row;
            } else {
                freeRows.add(row);
            }
        }
        int freeCursor = 0;
        for (int i = 0; i < span; i++) {
            int index = first + i;
            RXTableRow<S> row = rowsInView[i];
            boolean rebound = row == null || rebindEvery || row.getIndex() != index;
            if (row == null) {
                row = freeCursor < freeRows.size() ? freeRows.get(freeCursor++) : acquireCell(cellPool.size());
            }
            placeRow(row, index, rebound, current, contentWidth);
        }
        if (kept != null && !keptInView) {
            // In its place outside the clip, and still visible: hiding the row would take
            // the focus from the editor.
            placeRow(kept, editingIndex, rebindEvery || kept.getIndex() != editingIndex, current, contentWidth);
        }
        for (int k = freeCursor; k < freeRows.size(); k++) {
            parkCell(freeRows.get(k));
        }
        // About one viewport of spare cells covers a full page of horizontal scrolling.
        spareCells.setCapacity(span * Math.max(1, centerLast - centerFirst + 1));
        visibleFirstIndex = first;
        visibleLastIndex = last;
        // Every change of the items binds every row again, so each row in view now shows
        // the item at its index.
        TableViewAccess.rowsBound(control);
    }

    // Places a row at its index. A rebound row takes the index first, and its cells bind
    // to it.
    @SuppressWarnings("unchecked")
    private void placeRow(RXTableRow<S> row, int index, boolean rebound, ColumnPlan current, double contentWidth) {
        if (rebound) {
            row.updateIndex(index);
            row.setVisible(true);
            if (row.getSkin() == null) {
                // A new row creates its skin here, so the cells can be placed now and
                // the skin can take the cell state.
                row.applyCss();
            }
            applyCellState(row, index);
        }
        row.resizeRelocate(0.0, snapPositionY(index * rowHeight - scrollY), contentWidth, rowHeight);
        if (row.getSkin() instanceof RXTableRowSkin<?> skin) {
            ((RXTableRowSkin<S>) skin).layoutCells(current, spareCells, placedScrollX, centerFirst, centerLast,
                    contentWidth, rowHeight, rebound);
        }
        if (rebound) {
            // Index, selection and cell values changed pseudo-classes; apply them
            // before this frame is painted.
            row.applyCss();
        }
    }

    // ==================== Hooks ====================

    @Override
    protected RXTableRow<S> createCell() {
        Callback<RXTableView<S>, RXTableRow<S>> factory = control.getRowFactory();
        RXTableRow<S> row = factory != null ? factory.call(control) : new RXTableRow<>();
        row.updateTableView(control);
        row.setManaged(false);
        return row;
    }

    @Override
    protected void onCellParked(RXTableRow<S> row) {
        if (row.getSkin() instanceof RXTableRowSkin<?> skin) {
            skin.releaseCells();
        }
    }

    // The cursor row draws the focus ring itself, or its cell of the focused column does.
    @Override
    protected void applyCellState(RXTableRow<S> row, int index) {
        MultipleSelectionModel<S> selectionModel = control.getSelectionModel();
        row.updateSelected(selectionModel != null && selectionModel.isSelected(index));
        boolean cursor = focusModel != null && focusModel.getFocusedIndex() == index;
        RXTableColumn<S, ?> column = cursor ? control.getFocusedColumn() : null;
        row.updateTableFocus(cursor && column == null);
        if (row.getSkin() instanceof RXTableRowSkin<?> skin) {
            skin.focusCell(column);
        }
    }

    @Override
    protected double unitScrollIncrement() {
        return rowHeight;
    }

    @Override
    protected boolean isOwnCell(Node node) {
        return node instanceof RXTableRow;
    }

    @Override
    protected double computeMaxVerticalScrollOffset() {
        double h = getHeight();
        if (h <= 0.0) {
            return cachedMaxScroll;
        }
        return Math.max(0.0, itemCount() * rowHeight - h);
    }

    @Override
    protected boolean smoothScrollingEnabled() {
        return control.isSmoothScrolling();
    }

    @Override
    protected RXSmoothScrollMode smoothScrollMode() {
        return control.getSmoothScrollMode();
    }

    @Override
    protected double wheelMultiplier() {
        return control.getWheelMultiplier();
    }

    @Override
    protected RXScrollAxis scrollAxis() {
        return RXScrollAxis.BOTH;
    }

    @Override
    protected double horizontalScrollOffset() {
        return scrollX;
    }

    @Override
    protected void setHorizontalScrollOffset(double value) {
        setHorizontalScrollOffset(value, cachedMaxScrollX);
    }

    private void setHorizontalScrollOffset(double value, double max) {
        double target = RXMath.clamp(value, 0.0, max);
        if (target != scrollX) {
            scrollX = target;
            requestLayout();
        }
    }

    @Override
    protected double maxHorizontalScrollOffset() {
        return cachedMaxScrollX;
    }

    @Override
    protected double horizontalUnitIncrement() {
        return rowHeight;
    }
}
