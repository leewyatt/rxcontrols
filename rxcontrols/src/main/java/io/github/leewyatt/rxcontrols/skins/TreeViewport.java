package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeMoves;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.EventTarget;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.Region;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * The scrolling part of a tree view: lays out one cell or status row for each visible row,
 * keeps the rows on screen where they are while others come or go above them, and asks for the
 * next page of a branch whose end is near.
 *
 * @param <T> the value type of the tree items
 */
final class TreeViewport<T> extends VirtualViewportBase<T, RXTreeCell<T>> {

    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");
    private static final PseudoClass DROP_INSIDE_PSEUDO_CLASS = PseudoClass.getPseudoClass("drop-inside");
    // Scrolling to a row can leave its edge a rounding error beside the viewport's.
    private static final double ROW_TOLERANCE = 1.0e-6;

    private final RXTreeView<T> control;
    private final TreeRows<T> rows;

    // The items the last pass showed, from the top, and the rows they were in.
    private final List<Anchor<T>> anchors = new ArrayList<>();
    private double laidOutRowHeight;

    // The item the next pass scrolls to, or the branch whose status row it scrolls to.
    private TreeItem<T> target;
    private boolean targetIsStatusRow;
    private RXScrollAlignment targetAlignment;

    private final List<TreeStatusRow<T>> statusRowPool = new ArrayList<>();
    // The branch whose status row has the keyboard cursor.
    private TreeItem<T> cursorBranch;

    // Lays the rows out again when the first loading indicator among them is due.
    private final PauseTransition indicatorDelay = new PauseTransition();
    private boolean askingAhead;

    // How the branch opens or closes that was toggled last.
    private final BranchReveal<T> reveal = new BranchReveal<>(this::requestLayout);
    // The branch that has just been toggled, until the change of the rows arrives.
    private TreeItem<T> toggled;
    private int toggledChange;
    // Whether the rows changed since the last pass.
    private boolean rowsChanged;

    // Where a dragged item would go: into an item, or on a line above a row (or below the last).
    private TreeItem<T> dropParent;
    private final Region dropLine = new Region();
    private int dropLineRow = -1;
    private int dropLineDepth;

    private record Anchor<T>(TreeItem<T> item, int index) {
    }

    /**
     * What was in view, to go back to although the rows changed.
     */
    record Position<T>(List<Anchor<T>> anchors, double scrollY, double rowHeight) {

        /**
         * Returns the position without an item that is moved elsewhere, and what is below it.
         */
        Position<T> without(TreeItem<T> item) {
            return new Position<>(anchorsWithout(anchors, item), scrollY, rowHeight);
        }
    }

    private static <T> List<Anchor<T>> anchorsWithout(List<Anchor<T>> anchors, TreeItem<T> item) {
        return anchors.stream().filter(anchor -> !TreeMoves.isAtOrBelow(anchor.item(), item)).toList();
    }

    TreeViewport(RXTreeView<T> control) {
        this.control = control;
        this.rows = TreeViewAccess.rows(control);
        indicatorDelay.setOnFinished(event -> requestLayout());
        dropLine.getStyleClass().add("drop-line");
        dropLine.setManaged(false);
        dropLine.setMouseTransparent(true);
        dropLine.setVisible(false);
        addOverlay(dropLine);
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
        targetIsStatusRow = false;
        targetAlignment = alignment;
        requestLayout();
    }

    /**
     * Scrolls as little as possible to show the row of the keyboard cursor, an item or the
     * status row of the {@link #cursorBranch()}.
     */
    void scrollToCursor() {
        scrollTo(cursorBranch != null ? cursorBranch : control.getFocusedItem(), RXScrollAlignment.NEAREST);
        targetIsStatusRow = cursorBranch != null;
    }

    /**
     * Returns the branch whose status row has the keyboard cursor.
     *
     * @return the branch, or {@code null} while the cursor is on an item or nowhere
     */
    TreeItem<T> cursorBranch() {
        return cursorBranch;
    }

    /**
     * Puts the keyboard cursor on the status row of a branch.
     *
     * @param branch the branch, or {@code null} to take it away from there
     */
    void setCursorBranch(TreeItem<T> branch) {
        cursorBranch = branch;
        for (TreeStatusRow<T> row : statusRowPool) {
            row.updateCursor(row.branch() != null && row.branch() == branch);
        }
    }

    /**
     * Returns the node of a row, a cell or a status row.
     *
     * @param index the row index
     * @return the node, or {@code null} while the row is out of view
     */
    Node realizedRow(int index) {
        TreeRow<T> row = rows.get(index);
        return row == null || row.isItem() ? realizedCell(index) : realizedStatusRow(row.item());
    }

    /**
     * Returns the node of the status row of a branch.
     *
     * @param branch the branch
     * @return the node, or {@code null} while the row is out of view
     */
    TreeStatusRow<T> realizedStatusRow(TreeItem<T> branch) {
        for (TreeStatusRow<T> row : statusRowPool) {
            if (row.branch() == branch) {
                return row;
            }
        }
        return null;
    }

    /**
     * Returns the status row an event is for.
     *
     * @param eventTarget the target of the event
     * @return the status row, or {@code null} if it is for something else
     */
    TreeStatusRow<T> statusRowAt(EventTarget eventTarget) {
        Node node = eventTarget instanceof Node hit ? hit : null;
        while (node != null && node != this) {
            for (TreeStatusRow<T> row : statusRowPool) {
                if (row == node) {
                    return row.branch() == null ? null : row;
                }
            }
            node = node.getParent();
        }
        return null;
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
     * Returns what is in view since the last pass.
     *
     * @return the position
     */
    Position<T> position() {
        return new Position<>(List.copyOf(anchors), scrollY, laidOutRowHeight);
    }

    /**
     * Shows on the next pass what was in view earlier: the topmost item that still has a row is
     * where it was.
     *
     * @param position the earlier position
     */
    void goBackTo(Position<T> position) {
        stopSmoothScrolling();
        anchors.clear();
        anchors.addAll(position.anchors());
        scrollY = position.scrollY();
        laidOutRowHeight = position.rowHeight();
        requestLayout();
    }

    /**
     * Lets an item go that is about to be moved: the other rows in view stay where they are.
     *
     * @param item the item
     */
    void forget(TreeItem<T> item) {
        List<Anchor<T>> others = anchorsWithout(anchors, item);
        anchors.clear();
        anchors.addAll(others);
    }

    // ==================== Opening and closing ====================

    /**
     * Shows the change of the rows that comes next as a branch that opens or closes.
     *
     * @param branch the branch
     * @param change the number of rows that came, negative for rows that went
     */
    void revealNext(TreeItem<T> branch, int change) {
        toggled = branch;
        toggledChange = change;
    }

    /**
     * Lays out the changed rows. Only a branch in view that was toggled opens or closes bit by
     * bit, and only if nothing else has changed since the last pass; the rows are in their places
     * at once in every other case.
     */
    void onRowsChanged() {
        RXTreeCell<T> cell = rowsChanged || toggled == null ? null : cellOf(toggled);
        if (cell == null) {
            reveal.stop();
        } else {
            int row = rows.indexOf(toggled);
            reveal.start(toggled, row, toggledChange, (scrollY + getHeight()) / rowHeight() - row - 1,
                    cell.getSkin() instanceof RXTreeCellSkin<?> skin ? skin.arrowAngle() : 0.0,
                    control.getAnimationDuration());
        }
        toggled = null;
        rowsChanged = true;
        requestLayout();
    }

    /**
     * Puts the rows in their places if a branch is still opening or closing.
     */
    void endReveal() {
        if (reveal.stop()) {
            requestLayout();
        }
    }

    // The cell the last pass gave to an item, whatever the index of the item is now.
    private RXTreeCell<T> cellOf(TreeItem<T> item) {
        for (RXTreeCell<T> cell : cellPool) {
            if (cell.isVisible() && cell.getTreeItem() == item) {
                return cell;
            }
        }
        return null;
    }

    // ==================== Drop hint ====================

    /**
     * Shows that a dragged item would go into an item.
     *
     * @param parent the item
     */
    void showDropInside(TreeItem<T> parent) {
        showDrop(parent, -1, 0);
    }

    /**
     * Shows that a dragged item would go between two rows.
     *
     * @param row   the index of the row below the place, or the number of rows behind the last one
     * @param depth the depth the item would have
     */
    void showDropLine(int row, int depth) {
        showDrop(null, row, depth);
    }

    /**
     * Shows no place anymore.
     */
    void hideDropHint() {
        showDrop(null, -1, 0);
    }

    private void showDrop(TreeItem<T> parent, int lineRow, int lineDepth) {
        if (parent != dropParent) {
            dropParent = parent;
            refreshSelectionAndFocus();
        }
        dropLineRow = lineRow;
        dropLineDepth = lineDepth;
        placeDropLine();
    }

    private void placeDropLine() {
        dropLine.setVisible(dropLineRow >= 0);
        if (dropLineRow >= 0) {
            double height = snapSizeY(dropLine.prefHeight(-1));
            double y = snapPositionY(reveal.topOf(dropLineRow) * rowHeight() - scrollY - height / 2.0);
            double x = snapPositionX(indentOf(dropLineDepth));
            dropLine.resizeRelocate(x, RXMath.clamp(y, 0.0, Math.max(0.0, getHeight() - height)),
                    Math.max(0.0, contentWidth() - x), height);
        }
    }

    /**
     * Returns where the rows of a depth start.
     *
     * @param depth the depth
     * @return the distance from the leading edge
     */
    double indentOf(int depth) {
        return leadingInset() + depth * indent();
    }

    /**
     * Returns the depth whose rows start last before a horizontal position.
     *
     * @param x the distance from the leading edge
     * @return the depth; it can be deeper than any row
     */
    int depthAt(double x) {
        double indent = indent();
        return indent > 0.0 ? Math.max(0, (int) Math.floor((x - leadingInset()) / indent)) : Integer.MAX_VALUE;
    }

    private double leadingInset() {
        return cellPool.isEmpty() ? 0.0 : cellPool.get(0).snappedLeftInset();
    }

    // The indent is a property of the cells, which all have the same one.
    private double indent() {
        double indent = cellPool.isEmpty() ? RXTreeCell.DEFAULT_INDENT : cellPool.get(0).getIndent();
        return Double.isFinite(indent) && indent >= 0.0 ? indent : RXTreeCell.DEFAULT_INDENT;
    }

    // ==================== Rows ====================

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
     * Returns the place among the rows that is shown at a height.
     *
     * @param y the distance from the top of the viewport
     * @return the place, counted in rows: 2.75 is in the lower part of the third row
     */
    double placeAt(double y) {
        return reveal.placeAt((y + scrollY) / rowHeight());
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

        if (explicitScrollPending || target != null) {
            reveal.stop();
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
        rowsChanged = false;
        placeDropLine();
        waitForIndicators();
        askAhead();
    }

    private void fill(double rowHeight, double contentWidth, double h) {
        int first = Math.min(rows.size() - 1, (int) Math.floor(scrollY / rowHeight));
        int last = Math.min(rows.size() - 1, (int) Math.ceil((scrollY + h) / rowHeight) - 1);
        anchors.clear();
        laidOutRowHeight = rowHeight;
        int cells = 0;
        int statusRows = 0;
        int index = first;
        while (index < rows.size() && reveal.topOf(index) * rowHeight - scrollY < h) {
            if (reveal.isHidden(index)) {
                index = reveal.firstBehind();
                continue;
            }
            TreeRow<T> row = rows.get(index);
            Node node;
            if (row.isItem()) {
                node = bindCell(cells++, index);
                anchors.add(new Anchor<>(row.item(), index));
            } else {
                node = bindStatusRow(statusRows++, row);
            }
            node.resizeRelocate(snapPositionX(0.0), snapPositionY(reveal.topOf(index) * rowHeight - scrollY),
                    contentWidth, rowHeight);
            index++;
        }
        parkCellsFrom(cells);
        parkStatusRowsFrom(statusRows);
        visibleFirstIndex = first;
        visibleLastIndex = last;
    }

    private RXTreeCell<T> bindCell(int slot, int index) {
        RXTreeCell<T> cell = acquireCell(slot);
        String oldStyle = cell.getStyle();
        cell.updateIndex(index);
        cell.setVisible(true);
        applyCellState(cell, index);
        applyCssAfterCellUpdate(cell, oldStyle);
        boolean turns = reveal.branch() != null && cell.getTreeItem() == reveal.branch();
        if (turns) {
            // The style sheets have to say first at which angle the arrow ends.
            cell.applyCss();
        }
        if (cell.getSkin() instanceof RXTreeCellSkin<?> skin) {
            skin.turnArrow(reveal.arrowFrom(), turns ? reveal.progress() : 1.0);
        }
        return cell;
    }

    private TreeStatusRow<T> bindStatusRow(int slot, TreeRow<T> row) {
        if (slot == statusRowPool.size()) {
            TreeStatusRow<T> added = new TreeStatusRow<>(control);
            statusRowPool.add(added);
            content.getChildren().add(added);
        }
        TreeStatusRow<T> statusRow = statusRowPool.get(slot);
        statusRow.show(row, snapSizeX(row.depth() * indent()));
        statusRow.updateCursor(row.item() == cursorBranch);
        // As for a cell: what is painted in this frame needs its styles now.
        if (statusRow.getScene() != null && statusRow.isNeedsLayout()) {
            statusRow.applyCss();
        }
        return statusRow;
    }

    private void parkStatusRowsFrom(int from) {
        for (TreeStatusRow<T> row : statusRowPool.subList(from, statusRowPool.size())) {
            row.park();
        }
    }

    /**
     * Discards the cells and the status rows with the loading graphics in them; used when the
     * factory of the graphics changes. A normal layout brings the rows back.
     */
    void recreateRows() {
        discardStatusRows();
        recreateCells();
    }

    private void discardStatusRows() {
        content.getChildren().removeAll(statusRowPool);
        statusRowPool.clear();
    }

    @Override
    protected void parkAllRealized() {
        super.parkAllRealized();
        parkStatusRowsFrom(0);
        indicatorDelay.stop();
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
        if (hiding != null) {
            return rows.indexOf(hiding) * rowHeight;
        }
        // The offset says nothing about the results of a filter: start with the first one.
        return rows.isFiltered() ? 0.0 : scrollY;
    }

    private void scrollToTarget(double rowHeight, double h) {
        int index = targetIsStatusRow ? rows.statusIndexOf(target) : rows.indexOf(target);
        target = null;
        if (index >= 0) {
            stopSmoothScrolling();
            scrollY = targetScrollFor(index * rowHeight, rowHeight, h, targetAlignment);
        }
    }

    @Override
    protected double computeMaxVerticalScrollOffset() {
        double h = getHeight();
        double contentHeight = (rows.size() + reveal.extraRows()) * rowHeight();
        double overflow = Math.max(0.0, contentHeight - h);
        // The last edge can lie several ULPs past the viewport it fits exactly.
        return overflow > 0.0 && isSnapToPixel() && snapPositionY(contentHeight) - h <= Math.ulp(h) ? 0.0 : overflow;
    }

    @Override
    protected void clearVisibleMetrics() {
        super.clearVisibleMetrics();
        anchors.clear();
    }

    @Override
    protected void dispose() {
        // The cells give the graphics of the items back.
        parkCellsFrom(0);
        super.dispose();
        reveal.stop();
        indicatorDelay.stop();
        discardStatusRows();
        // Nothing is in view anymore, so a look ahead that is still to come finds nothing.
        clearVisibleMetrics();
    }

    // ==================== Loading ====================

    private void waitForIndicators() {
        double soonest = Double.POSITIVE_INFINITY;
        for (int index = visibleFirstIndex; index <= visibleLastIndex; index++) {
            double delay = rows.loads().indicatorDelayOf(rows.get(index).item());
            if (delay > 0.0) {
                soonest = Math.min(soonest, delay);
            }
        }
        indicatorDelay.stop();
        if (Double.isFinite(soonest)) {
            indicatorDelay.setDuration(Duration.millis(soonest));
            indicatorDelay.playFromStart();
        }
    }

    private void askAhead() {
        // The answer would end the animation, and the pass after it looks again.
        if (askingAhead || reveal.branch() != null || endsInReach().isEmpty()) {
            return;
        }
        askingAhead = true;
        // After the running layout pass: the loader belongs to the application, and its answer
        // may change the rows at once.
        Platform.runLater(() -> {
            askingAhead = false;
            // Rows that changed meanwhile are laid out first, and that looks again.
            if (!isNeedsLayout()) {
                endsInReach().forEach(rows.loads()::loadMore);
            }
        });
    }

    // The branches that can go on by themselves and end in the viewport or in the one below it.
    // One that ends above is behind the reader. Under a filter few rows may be left of a page,
    // which would load every page there is.
    private List<TreeItem<T>> endsInReach() {
        List<TreeItem<T>> branches = new ArrayList<>();
        if (control.isAutoLoadMore() && !rows.isFiltered() && visibleFirstIndex >= 0) {
            int reach = Math.min(rows.size() - 1, 2 * visibleLastIndex - visibleFirstIndex + 1);
            for (int index = visibleFirstIndex; index <= reach; index++) {
                TreeRow<T> row = rows.get(index);
                if (row.kind() == TreeRow.Kind.MORE && rows.loads().continuesAlone(row.item())) {
                    branches.add(row.item());
                }
            }
        }
        return branches;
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
        cell.pseudoClassStateChanged(DROP_INSIDE_PSEUDO_CLASS, item != null && item == dropParent);
    }

    @Override
    protected void onCellParked(RXTreeCell<T> cell) {
        cell.pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, false);
        cell.pseudoClassStateChanged(DROP_INSIDE_PSEUDO_CLASS, false);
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
