package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TreeItem;
import javafx.util.Callback;

import java.util.ArrayList;
import java.util.List;

/**
 * The scrolling part of a tree view: lays out one cell for each visible row and keeps the
 * rows on screen where they are while others come or go above them.
 *
 * @param <T> the value type of the tree items
 */
final class TreeViewport<T> extends VirtualViewportBase<T, RXTreeCell<T>> {

    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");
    // Scrolling to a row can leave its edge a rounding error beside the viewport's.
    private static final double ROW_TOLERANCE = 1.0e-6;

    private final RXTreeView<T> control;
    private final TreeRows<T> rows;

    // The items the last pass showed, from the top, and the rows they were in.
    private final List<Anchor<T>> anchors = new ArrayList<>();
    private double laidOutRowHeight;

    // The item the next pass scrolls to.
    private TreeItem<T> target;
    private RXScrollAlignment targetAlignment;

    private record Anchor<T>(TreeItem<T> item, int index) {
    }

    TreeViewport(RXTreeView<T> control) {
        this.control = control;
        this.rows = TreeViewAccess.rows(control);
    }

    // ==================== Skin-facing API ====================

    /**
     * Scrolls to an item on the next pass that has a height, if the item has a row by then.
     *
     * @param item      the item
     * @param alignment where the row should land
     */
    void scrollTo(TreeItem<T> item, RXScrollAlignment alignment) {
        target = item;
        targetAlignment = alignment;
        requestLayout();
    }

    /**
     * Starts at the top on the next pass, whatever the rows are then.
     */
    void scrollToTop() {
        stopSmoothScrolling();
        scrollY = 0.0;
        anchors.clear();
        requestLayout();
    }

    /**
     * Returns the height of every row.
     *
     * @return the row height, on the pixel grid
     */
    double rowHeight() {
        double value = control.getFixedCellSize();
        return snapSizeY(Double.isFinite(value) && value > 0.0 ? value : RXTreeView.DEFAULT_FIXED_CELL_SIZE);
    }

    /**
     * Returns the index of the first row that shows completely.
     *
     * @return the row index
     */
    int firstFullRow() {
        return (int) Math.ceil(scrollY / rowHeight() - ROW_TOLERANCE);
    }

    /**
     * Returns the index of the last row that shows completely.
     *
     * @return the row index, before {@link #firstFullRow()} if there is no such row
     */
    int lastFullRow() {
        return (int) Math.floor((scrollY + getHeight()) / rowHeight() + ROW_TOLERANCE) - 1;
    }

    /**
     * Returns the scroll bar.
     *
     * @return the vertical scroll bar
     */
    ScrollBar scrollBar() {
        for (Node child : getChildren()) {
            if (child instanceof ScrollBar bar) {
                return bar;
            }
        }
        return null;
    }

    // ==================== Layout ====================

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        syncViewportClip(w, h);
        if (w <= 0.0 || h <= 0.0) {
            resetToEmptyState(0.0, 0.0, false);
            return;
        }
        if (rows.size() == 0) {
            resetToEmptyState(w, h, true);
            target = null;
            return;
        }

        double rowHeight = rowHeight();
        keepPosition(rowHeight);
        cachedMaxScroll = computeMaxVerticalScrollOffset();
        scrollToTarget(rowHeight, h);
        explicitScrollPending = false;
        scrollY = RXMath.clamp(scrollY, 0.0, cachedMaxScroll);

        double barBreadth = configureAndPositionScrollBar(cachedMaxScroll, w, h);
        double contentWidth = Math.max(0.0, w - barBreadth);
        layoutContentLayer(contentWidth, h);
        fill(rowHeight, contentWidth, h);
    }

    private void fill(double rowHeight, double contentWidth, double h) {
        int first = Math.min(rows.size() - 1, (int) Math.floor(scrollY / rowHeight));
        int last = Math.min(rows.size() - 1, (int) Math.ceil((scrollY + h) / rowHeight) - 1);
        anchors.clear();
        laidOutRowHeight = rowHeight;
        int cells = 0;
        for (int index = first; index <= last; index++) {
            TreeRow<T> row = rows.get(index);
            RXTreeCell<T> cell = acquireCell(cells++);
            String oldStyle = cell.getStyle();
            cell.updateIndex(index);
            cell.setVisible(true);
            applyCellState(cell, index);
            applyCssAfterCellUpdate(cell, oldStyle);
            cell.resizeRelocate(snapPositionX(0.0), snapPositionY(index * rowHeight - scrollY), contentWidth, rowHeight);
            anchors.add(new Anchor<>(row.item(), index));
        }
        parkCellsFrom(cells);
        visibleFirstIndex = first;
        visibleLastIndex = last;
    }

    // Moves the offset along with the topmost item that is still there. The difference is
    // added, so a scroll made since the last pass, smooth or not, keeps its own distance.
    private void keepPosition(double rowHeight) {
        double before = scrollY;
        if (rowHeight != laidOutRowHeight && laidOutRowHeight > 0.0) {
            scrollY *= rowHeight / laidOutRowHeight;
        }
        // At the very top new rows show up instead of pushing the offset away from it.
        if (before > 0.0 && !anchors.isEmpty()) {
            scrollY = keptPosition(rowHeight);
        }
        if (scrollY != before) {
            shiftSmoothScrollBy(scrollY - before);
        }
    }

    private double keptPosition(double rowHeight) {
        for (Anchor<T> anchor : anchors) {
            int index = rows.indexOf(anchor.item());
            if (index >= 0) {
                return scrollY + (index - anchor.index()) * rowHeight;
            }
        }
        // Nothing of what was visible has a row anymore: go to where it was hidden.
        TreeItem<T> hiding = rows.nearestShown(anchors.get(0).item());
        return hiding == null ? scrollY : rows.indexOf(hiding) * rowHeight;
    }

    private void scrollToTarget(double rowHeight, double h) {
        int index = rows.indexOf(target);
        target = null;
        if (index >= 0) {
            stopSmoothScrolling();
            scrollY = targetScrollFor(index * rowHeight, rowHeight, h, targetAlignment);
        }
    }

    @Override
    protected double computeMaxVerticalScrollOffset() {
        double h = getHeight();
        double contentHeight = rows.size() * rowHeight();
        double overflow = Math.max(0.0, contentHeight - h);
        // The last edge can lie several ULPs past the viewport it fits exactly.
        return overflow > 0.0 && isSnapToPixel() && snapPositionY(contentHeight) - h <= Math.ulp(h) ? 0.0 : overflow;
    }

    @Override
    protected void clearVisibleMetrics() {
        super.clearVisibleMetrics();
        anchors.clear();
    }

    // ==================== Settings ====================

    @Override
    protected double unitScrollIncrement() {
        return rowHeight();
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

    // ==================== Cells ====================

    @Override
    protected boolean isOwnCell(Node node) {
        return node instanceof RXTreeCell;
    }

    @Override
    protected void applyCellState(RXTreeCell<T> cell, int index) {
        MultipleSelectionModel<TreeItem<T>> model = control.getSelectionModel();
        cell.updateSelected(model != null && model.isSelected(index));
        // The cursor stays visible in its row whether or not the view has the focus.
        TreeItem<T> item = cell.getTreeItem();
        cell.pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, item != null && item == control.getFocusedItem());
    }

    @Override
    protected void onCellParked(RXTreeCell<T> cell) {
        cell.pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, false);
    }

    @Override
    protected RXTreeCell<T> createCell() {
        Callback<RXTreeView<T>, RXTreeCell<T>> factory = control.getCellFactory();
        RXTreeCell<T> cell = factory != null ? factory.call(control) : createDefaultCell();
        cell.updateTreeView(control);
        cell.setManaged(false);
        return cell;
    }

    private RXTreeCell<T> createDefaultCell() {
        return new RXTreeCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(primaryText(item));
                    setGraphic(getTreeItem().getGraphic());
                }
            }
        };
    }
}
