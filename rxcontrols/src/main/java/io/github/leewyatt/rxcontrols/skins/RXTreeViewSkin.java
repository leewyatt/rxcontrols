package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXTreeView.DropPosition;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.event.RXTreeViewActionEvent;
import io.github.leewyatt.rxcontrols.event.RXTreeViewMoveEvent;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRowsListener;
import io.github.leewyatt.rxcontrols.internal.tree.TreeSelectionModel;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.NodeOrientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Default skin for {@link RXTreeView}: the viewport with the rows, the placeholder, and what
 * the keyboard and the pointer do to them. The keyboard cursor is the focused item, or, while
 * there is none, the status row of the branch the viewport keeps for it.
 *
 * @param <T> the value type of the tree items
 */
public class RXTreeViewSkin<T> extends RXSkinBase<RXTreeView<T>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass MULTIPLE_PSEUDO_CLASS = PseudoClass.getPseudoClass("multiple");
    private static final PseudoClass FILTERED_PSEUDO_CLASS = PseudoClass.getPseudoClass("filtered");

    // Content extents for a view that is laid out unconstrained.
    private static final int DEFAULT_VISIBLE_ROW_COUNT = 10;
    private static final double DEFAULT_CONTENT_WIDTH = 200.0;
    private static final double MIN_CONTENT_WIDTH = 2.0;

    private final InvalidationListener skinListener = observable -> activate();
    private final TreeRows<T> rows;
    private final TreeViewport<T> viewport;
    private final TreeItemDragSupport<T> dragSupport;
    private final StackPane placeholderRegion = new StackPane();
    private boolean activated;

    private MultipleSelectionModel<TreeItem<T>> observedModel;
    private final ListChangeListener<Integer> selectedIndicesListener = change -> refreshCells();
    private final ChangeListener<TreeItem<T>> selectedItemListener =
            (observable, oldItem, newItem) -> onSelectedItemChanged(newItem);
    private final InvalidationListener selectionModeListener = observable -> updateMultiple();

    // Where a range selected with Shift starts.
    private TreeItem<T> rangeStart;
    // True while a gesture changes the selection without moving the cursor.
    private boolean cursorKept;
    private boolean cursorScrollPending;
    // Takes the cursor when its item has just been removed from the tree.
    private TreeItem<T> cursorSuccessor;
    // A screen reader asked for the row of the cursor while it had no cell. The next pass
    // scrolls it into view and tells again.
    private boolean cursorRowMissing;
    // The first of two quick clicks loaded more; the second one is no double-click on the row
    // that has come under the pointer.
    private boolean statusRowPressed;
    // What was in view before there was a filter.
    private TreeViewport.Position<T> positionBeforeFilter;

    /**
     * Creates the skin for a tree view. It adds nothing to the view until it is its skin.
     *
     * @param control the tree view
     */
    public RXTreeViewSkin(RXTreeView<T> control) {
        super(control);
        rows = TreeViewAccess.rows(control);
        viewport = new TreeViewport<>(control);
        dragSupport = new TreeItemDragSupport<>(control, viewport, this::onDrop);
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // Not install(): since JavaFX 20, Skin has a method of that name.
    private void activate() {
        RXTreeView<T> view = getSkinnable();
        if (activated || view == null || view.getSkin() != this) {
            return;
        }
        activated = true;
        placeholderRegion.getStyleClass().add("placeholder");
        getChildren().addAll(viewport, placeholderRegion, dragSupport.getOverlay());
        disposer.registerBinding(viewport.snapToPixelProperty(), view.snapToPixelProperty());

        TreeRowsListener<T> rowsListener = new RowsFollower();
        rows.addListener(rowsListener);
        disposer.registerDisposeTask(() -> rows.removeListener(rowsListener));
        disposer.registerListener(view.rootProperty(), this::onRootChanged);
        disposer.registerListener(view.filterProperty(), this::onFilterChanged);
        disposer.registerListener(view.cellFactoryProperty(), viewport::recreateCells);
        disposer.registerListener(view.loadingGraphicFactoryProperty(), viewport::recreateRows);
        disposer.registerListener(view.converterProperty(), viewport::requestLayout);
        disposer.registerListener(view.fixedCellSizeProperty(), viewport::requestLayout);
        // Region lays out only the parent when snapToPixel changes, and nothing at all when the
        // render scale does; both move the pixel grid under the rows.
        disposer.registerListener(view.snapToPixelProperty(), viewport::requestLayout);
        RenderScaleWatch scaleWatch = new RenderScaleWatch(view, this::onRenderScaleChanged);
        disposer.registerDisposeTask(scaleWatch::dispose);
        disposer.registerListener(view.smoothScrollingProperty(), viewport::stopSmoothScrolling);
        disposer.registerListener(view.smoothScrollModeProperty(), viewport::resetSmoothScrolling);
        disposer.registerListener(view.animatedProperty(), viewport::endReveal);
        disposer.registerListener(view.autoLoadMoreProperty(), viewport::requestLayout);
        disposer.registerListener(view.loadingTextProperty(), viewport::requestLayout);
        disposer.registerListener(view.loadFailedTextProperty(), viewport::requestLayout);
        disposer.registerListener(view.retryButtonTextProperty(), viewport::requestLayout);
        disposer.registerListener(view.loadMoreButtonTextProperty(), viewport::requestLayout);
        disposer.registerListener(view.placeholderProperty(), this::updatePlaceholder);
        disposer.registerListener(view.focusedItemProperty(), this::onFocusedItemChanged);
        disposer.registerListener(view.itemDragEnabledProperty(), dragSupport::cancel);
        // A window that closes during a drag takes the release with it.
        disposer.registerListener(controlTreeShowingProperty(), dragSupport::cancel);
        disposer.registerListener(view.selectionModelProperty(), this::observeSelectionModel);
        disposer.registerDisposeTask(this::forgetSelectionModel);
        disposer.registerEventHandler(view, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_DRAGGED, dragSupport::onMouseDragged);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_RELEASED, dragSupport::onMouseReleased);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);

        observeSelectionModel();
        updatePlaceholder();
        updateFiltered();
    }

    private void onRootChanged() {
        viewport.scrollToTop();
        positionBeforeFilter = rows.isFiltered() ? viewport.position() : null;
    }

    private void updateFiltered() {
        getSkinnable().pseudoClassStateChanged(FILTERED_PSEUDO_CLASS, rows.isFiltered());
    }

    // The rows changed already, but what was in view is only replaced by the next pass.
    private void onFilterChanged() {
        updateFiltered();
        if (rows.isFiltered()) {
            if (positionBeforeFilter == null) {
                positionBeforeFilter = viewport.position();
            }
        } else if (positionBeforeFilter != null) {
            viewport.goBackTo(positionBeforeFilter);
            positionBeforeFilter = null;
        }
    }

    private void onRenderScaleChanged() {
        viewport.remeasureScrollBar();
        viewport.requestLayout();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        dragSupport.cancel();
        viewport.dispose();
        placeholderRegion.getChildren().clear();
        getChildren().removeAll(viewport, placeholderRegion, dragSupport.getOverlay());
    }

    // ==================== Rows ====================

    private final class RowsFollower implements TreeRowsListener<T> {

        @Override
        public void childrenRemoved(TreeItem<T> parent) {
            TreeItem<T> branch = viewport.cursorBranch();
            TreeItem<T> cursor = branch != null ? branch : getSkinnable().getFocusedItem();
            if (cursor != null && !rows.isInTree(cursor)) {
                cursorSuccessor = rows.successorOf(cursor, parent);
            }
        }

        @Override
        public void itemMoves(TreeItem<T> item) {
            viewport.forget(item);
            if (positionBeforeFilter != null) {
                positionBeforeFilter = positionBeforeFilter.without(item);
            }
        }

        @Override
        public void branchToggled(TreeItem<T> branch, int change) {
            if (isAnimated()) {
                viewport.revealNext(branch, change);
            }
        }

        @Override
        public void rowsChanged(TreeItem<T> changedBranch) {
            TreeItem<T> successor = cursorSuccessor;
            cursorSuccessor = null;
            TreeItem<T> branch = viewport.cursorBranch();
            TreeItem<T> focused = getSkinnable().getFocusedItem();
            if (branch != null) {
                followFrom(branch, successor != null ? successor : changedBranch);
            } else if (focused != null && !rows.isInTree(focused)) {
                setCursor(rows.heirAt(successor != null ? successor : changedBranch));
            } else if (focused != null && rows.isCovered(focused)) {
                setCursor(rows.nearestShown(focused));
            }
            if (rangeStart != null && !rows.isInTree(rangeStart)) {
                rangeStart = null;
            }
            updatePlaceholder();
            viewport.onRowsChanged();
        }

        @Override
        public void itemChanged(TreeItem<T> item) {
            viewport.requestLayout();
        }
    }

    private boolean isAnimated() {
        RXTreeView<T> view = getSkinnable();
        Duration duration = view.getAnimationDuration();
        return view.isAnimated() && duration != null && duration.greaterThan(Duration.ZERO)
                && controlTreeShowingProperty().get();
    }

    // ==================== Placeholder ====================

    private void updatePlaceholder() {
        RXTreeView<T> view = getSkinnable();
        boolean empty = rows.size() == 0;
        view.pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, empty);
        Node shown = placeholderRegion.getChildren().isEmpty() ? null : placeholderRegion.getChildren().get(0);
        Node wanted = empty ? view.getPlaceholder() : null;
        if (shown != wanted) {
            if (wanted == null) {
                placeholderRegion.getChildren().clear();
            } else {
                placeholderRegion.getChildren().setAll(wanted);
            }
        }
        placeholderRegion.setVisible(wanted != null);
        viewport.setVisible(wanted == null);
        if (!empty && shown != null) {
            takeFocusFrom(shown);
        }
    }

    // A button in the placeholder that loads the tree keeps the focus although it is gone.
    private void takeFocusFrom(Node placeholder) {
        RXTreeView<T> view = getSkinnable();
        if (placeholder.getScene() != null || view.getScene() == null || !view.isFocusTraversable()) {
            return;
        }
        for (Node node = view.getScene().getFocusOwner(); node != null; node = node.getParent()) {
            if (node == placeholder) {
                view.requestFocus();
                return;
            }
        }
    }

    // ==================== Selection ====================

    private void observeSelectionModel() {
        forgetSelectionModel();
        rangeStart = null;
        observedModel = getSkinnable().getSelectionModel();
        if (observedModel != null) {
            observedModel.getSelectedIndices().addListener(selectedIndicesListener);
            observedModel.selectedItemProperty().addListener(selectedItemListener);
            observedModel.selectionModeProperty().addListener(selectionModeListener);
            onSelectedItemChanged(observedModel.getSelectedItem());
        }
        updateMultiple();
        refreshCells();
    }

    private boolean isMultiple() {
        return observedModel != null && observedModel.getSelectionMode() == SelectionMode.MULTIPLE;
    }

    private void updateMultiple() {
        getSkinnable().pseudoClassStateChanged(MULTIPLE_PSEUDO_CLASS, isMultiple());
    }

    private void forgetSelectionModel() {
        if (observedModel != null) {
            observedModel.getSelectedIndices().removeListener(selectedIndicesListener);
            observedModel.selectedItemProperty().removeListener(selectedItemListener);
            observedModel.selectionModeProperty().removeListener(selectionModeListener);
            observedModel = null;
        }
    }

    // As with TreeView, selecting an item from code moves the cursor to it, also to one the
    // filter hides. A range selected next starts there as well.
    private void onSelectedItemChanged(TreeItem<T> lead) {
        if (!cursorKept && (rows.rowOf(lead) != null || rows.isFiltered() && rows.isInTree(lead))) {
            rangeStart = null;
            TreeViewAccess.setFocusedItem(getSkinnable(), lead);
        }
    }

    private void refreshCells() {
        viewport.refreshSelectionAndFocus();
    }

    // Toggling a row off or selecting everything moves the lead of the selection, not the cursor.
    private void keepingCursor(Runnable selectionChange) {
        cursorKept = true;
        try {
            selectionChange.run();
        } finally {
            cursorKept = false;
        }
    }

    private void toggle(MultipleSelectionModel<TreeItem<T>> model, int row) {
        keepingCursor(() -> {
            if (model instanceof TreeSelectionModel<T> treeModel) {
                treeModel.toggle(row);
            } else if (model.isSelected(row)) {
                model.clearSelection(row);
            } else {
                model.select(row);
            }
        });
    }

    private void selectRange(MultipleSelectionModel<TreeItem<T>> model, int from, int to, boolean keepOthers) {
        keepingCursor(() -> {
            if (model instanceof TreeSelectionModel<T> treeModel) {
                treeModel.selectRows(from, to, keepOthers);
                return;
            }
            if (!keepOthers) {
                model.clearSelection();
            }
            model.selectRange(from, to >= from ? to + 1 : to - 1);
        });
    }

    // The row a Shift range starts at; without one, or while it is hidden, the row of the cursor.
    private int rangeStartRow(int fallback) {
        int start = rows.indexOf(rangeStart);
        if (start < 0) {
            start = rows.indexOf(getSkinnable().getFocusedItem());
        }
        return start < 0 ? fallback : start;
    }

    // ==================== Cursor ====================

    private int cursorRow() {
        TreeItem<T> branch = viewport.cursorBranch();
        return branch != null ? rows.statusIndexOf(branch) : rows.indexOf(getSkinnable().getFocusedItem());
    }

    private void setCursor(TreeItem<T> item) {
        if (item == null) {
            viewport.setCursorBranch(null);
        }
        TreeViewAccess.setFocusedItem(getSkinnable(), item);
    }

    // Moves the cursor for the user and returns the row the item has then, or -1. Whoever follows
    // the cursor may close the branch it came from: that changes the rows, and the branch that
    // is selected in place of its items does not take the cursor back.
    private int moveCursor(TreeItem<T> item) {
        keepingCursor(() -> TreeViewAccess.setFocusedItem(getSkinnable(), item));
        return rows.indexOf(item);
    }

    private void setCursorToStatusRow(TreeItem<T> branch) {
        viewport.setCursorBranch(branch);
        if (getSkinnable().getFocusedItem() == null) {
            getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
        } else {
            TreeViewAccess.setFocusedItem(getSkinnable(), null);
        }
    }

    private void onFocusedItemChanged() {
        if (getSkinnable().getFocusedItem() != null) {
            viewport.setCursorBranch(null);
        }
        refreshCells();
        getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    // The cursor was on the status row of a branch when the rows changed. It goes on to the
    // first item that came in its place. Without one it stays, or goes back to the last child.
    private void followFrom(TreeItem<T> branch, TreeItem<T> successor) {
        TreeItem<T> arrived = rows.firstArrivedIn(branch);
        if (arrived != null) {
            if (viewport.realizedStatusRow(branch) != null) {
                scrollCursorIntoView();
            }
            setCursor(arrived);
        } else if (rows.statusIndexOf(branch) < 0) {
            TreeItem<T> next = rows.isInTree(branch) ? rows.lastShownChild(branch) : successor;
            setCursor(rows.nearestShown(next));
        }
    }

    // Scrolls to wherever the cursor is at the next layout pass. Called before the cursor moves:
    // that drops what the application asked for earlier, but not what it asks for in answer.
    private void scrollCursorIntoView() {
        TreeViewAccess.clearPendingScroll(getSkinnable());
        cursorScrollPending = true;
        getSkinnable().requestLayout();
    }

    // Moves the cursor to a row and selects it. With extend everything from the start of the
    // range is selected; keepOthers leaves what is selected already alone, and on its own
    // moves only the cursor. A status row takes the cursor and leaves the selection as it is.
    private void moveTo(int target, boolean extend, boolean keepOthers) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        TreeItem<T> item = rows.itemAt(target);
        scrollCursorIntoView();
        if (item == null) {
            setCursorToStatusRow(rows.get(target).item());
            return;
        }
        // Read before the cursor moves, as it may be the start.
        TreeItem<T> start = rows.itemAt(rangeStartRow(target));
        boolean multiple = isMultiple();
        int row = moveCursor(item);
        if (row < 0) {
            return;
        }
        if (extend && multiple) {
            rangeStart = rows.nearestShown(start);
            selectRange(model, rangeStartRow(row), row, keepOthers);
        } else if (keepOthers && !extend) {
            // Shift+Space selects from the start to where the cursor went without selecting.
            rangeStart = multiple ? rows.nearestShown(start) : item;
        } else {
            rangeStart = item;
            if (model != null) {
                model.clearAndSelect(row);
            }
        }
    }

    // ==================== Keyboard ====================

    private void onKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && dragSupport.cancel()) {
            event.consume();
            return;
        }
        // Keys typed into a control inside a row arrive here as well.
        if (event.getTarget() != getSkinnable() || rows.size() == 0) {
            return;
        }
        boolean shortcut = event.isShortcutDown();
        boolean otherKeys = event.isControlDown() || event.isMetaDown();
        if (event.isAltDown() && event.isShiftDown() && !otherKeys && moveCursorItem(event.getCode())) {
            event.consume();
        }
        if (event.isAltDown() || !shortcut && otherKeys) {
            return;
        }
        boolean plain = !shortcut && !event.isShiftDown();
        if (navigate(event) || select(event) || plain && toggleBranch(event.getCode())
                || !shortcut && expandSiblings(event) || plain && event.getCode() == KeyCode.ENTER && activateCursorRow()) {
            event.consume();
        }
    }

    private boolean navigate(KeyEvent event) {
        int last = rows.size() - 1;
        int cursor = cursorRow();
        int row;
        switch (event.getCode()) {
            case UP, KP_UP -> row = cursor < 0 ? itemRowFrom(last, -1)
                    : stepTo(Math.max(0, cursor - 1), -1, event.isShiftDown());
            case DOWN, KP_DOWN -> row = stepTo(Math.min(last, cursor + 1), 1, event.isShiftDown());
            case HOME -> row = itemRowFrom(0, 1);
            case END -> row = itemRowFrom(last, -1);
            case PAGE_UP -> row = cursor < 0 ? itemRowFrom(last, -1) : jumpTo(pageUpFrom(cursor), cursor, -1);
            case PAGE_DOWN -> row = cursor < 0 ? itemRowFrom(0, 1) : jumpTo(pageDownFrom(cursor), cursor, 1);
            default -> {
                return false;
            }
        }
        if (row >= 0) {
            moveTo(row, event.isShiftDown(), event.isShortcutDown());
        }
        return true;
    }

    // The first row with an item from here on, or -1.
    private int itemRowFrom(int row, int direction) {
        int found = row;
        while (found >= 0 && found < rows.size() && !rows.get(found).isItem()) {
            found += direction;
        }
        return found < rows.size() ? found : -1;
    }

    // One step stops at a status row, unless it extends a range.
    private int stepTo(int row, int direction, boolean extend) {
        return extend ? itemRowFrom(row, direction) : row;
    }

    // A page ends on an item: the nearest one on the way, else the next one behind.
    private int jumpTo(int row, int cursor, int direction) {
        int onTheWay = itemRowFrom(row, -direction);
        return onTheWay >= 0 && (onTheWay - cursor) * direction > 0 ? onTheWay : itemRowFrom(row, direction);
    }

    // As with ListView, the first press goes to the edge of what is visible, the next one
    // scrolls by a page.
    private int pageDownFrom(int cursor) {
        int bottom = viewport.lastFullRow();
        return Math.min(rows.size() - 1, cursor < bottom ? bottom : cursor + pageRows());
    }

    private int pageUpFrom(int cursor) {
        int top = viewport.firstFullRow();
        return Math.max(0, cursor > top ? top : cursor - pageRows());
    }

    private int pageRows() {
        return Math.max(1, viewport.lastFullRow() - viewport.firstFullRow());
    }

    private boolean select(KeyEvent event) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        if (event.isShortcutDown() && event.getCode() == KeyCode.A) {
            if (model != null) {
                keepingCursor(model::selectAll);
            }
            return true;
        }
        int cursor = cursorRow();
        if (event.getCode() != KeyCode.SPACE || cursor < 0) {
            return false;
        }
        TreeItem<T> item = rows.itemAt(cursor);
        if (viewport.cursorBranch() != null) {
            rows.loads().loadMore(viewport.cursorBranch());
        } else if (event.isShiftDown()) {
            moveTo(cursor, true, false);
            if (event.isShortcutDown()) {
                rangeStart = item;
            }
        } else if (model != null) {
            toggle(model, cursor);
            rangeStart = item;
        }
        return true;
    }

    private boolean isRightToLeft() {
        return getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    private boolean toggleBranch(KeyCode code) {
        int cursor = cursorRow();
        // Null on a status row, which has nothing to open and belongs to the item it leads out to.
        TreeItem<T> item = rows.itemAt(cursor);
        boolean open = item != null && rows.isBranch(item) && rows.isOpen(item);
        switch (code) {
            case LEFT, KP_LEFT, RIGHT, KP_RIGHT -> {
                boolean right = code == KeyCode.RIGHT || code == KeyCode.KP_RIGHT;
                if (right != isRightToLeft()) {
                    openOrGoIn(item, cursor, open);
                } else {
                    closeOrGoOut(item, cursor, open);
                }
            }
            case ADD -> openOrGoIn(item, cursor, open);
            case SUBTRACT -> closeOrGoOut(item, cursor, open);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void openOrGoIn(TreeItem<T> item, int cursor, boolean open) {
        if (open) {
            // The row behind an open branch is its first child, unless that is still to come.
            TreeRow<T> next = rows.get(cursor + 1);
            if (next != null && next.depth() > rows.get(cursor).depth()) {
                moveTo(cursor + 1, false, false);
            }
        } else if (item != null && rows.isBranch(item)) {
            rows.setOpen(item, true);
        }
    }

    private void closeOrGoOut(TreeItem<T> item, int cursor, boolean open) {
        if (open) {
            rows.setOpen(item, false);
        } else if (cursor >= 0) {
            int parent = rows.indexOf(item == null ? viewport.cursorBranch() : item.getParent());
            if (parent >= 0) {
                moveTo(parent, false, false);
            }
        }
    }

    private boolean expandSiblings(KeyEvent event) {
        if (event.getCode() != KeyCode.MULTIPLY && !"*".equals(event.getText())) {
            return false;
        }
        if (rows.rowOf(getSkinnable().getFocusedItem()) != null) {
            rows.openWithSiblings(getSkinnable().getFocusedItem());
        }
        return true;
    }

    private boolean activateCursorRow() {
        int cursor = cursorRow();
        if (viewport.cursorBranch() != null) {
            rows.loads().loadMore(viewport.cursorBranch());
        } else if (cursor >= 0) {
            activateItem(rows.itemAt(cursor));
        }
        return cursor >= 0;
    }

    // Among its siblings, out of its parent, or into the sibling above. Returns whether the key
    // stands for one of these, also when the item cannot go there.
    private boolean moveCursorItem(KeyCode code) {
        TreeItem<T> item = rows.itemAt(cursorRow());
        if (!getSkinnable().isItemDragEnabled() || item == null || rows.isRoot(item)) {
            return false;
        }
        switch (code) {
            case UP, KP_UP -> moveTo(item, rows.shownSibling(item, -1), DropPosition.BEFORE);
            case DOWN, KP_DOWN -> moveTo(item, rows.shownSibling(item, 1), DropPosition.AFTER);
            case LEFT, KP_LEFT, RIGHT, KP_RIGHT -> {
                boolean right = code == KeyCode.RIGHT || code == KeyCode.KP_RIGHT;
                if (right != isRightToLeft()) {
                    moveTo(item, rows.shownSibling(item, -1), DropPosition.INSIDE);
                } else {
                    moveTo(item, item.getParent(), DropPosition.AFTER);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void moveTo(TreeItem<T> item, TreeItem<T> target, DropPosition position) {
        ItemMove<T> move = target == null ? null : TreeViewAccess.moves(getSkinnable()).propose(item, target, position);
        if (move == null || !isGranted(move)) {
            return;
        }
        scrollCursorIntoView();
        if (position == DropPosition.INSIDE) {
            // A closed parent would take the cursor, but the next key is meant for the same item.
            rows.setOpen(target, true);
        }
        move.apply();
    }

    private boolean isGranted(ItemMove<T> move) {
        RXTreeViewMoveEvent<T> request =
                new RXTreeViewMoveEvent<>(RXTreeViewMoveEvent.moveRequestType(), getSkinnable(), move);
        getSkinnable().fireEvent(request);
        return !request.isConsumed();
    }

    private void onDrop(ItemMove<T> move) {
        if (isGranted(move)) {
            move.apply();
        }
    }

    private void activateItem(TreeItem<T> item) {
        toggleIfBranch(item);
        getSkinnable().fireEvent(new RXTreeViewActionEvent<>(getSkinnable(), item));
    }

    private void toggleIfBranch(TreeItem<T> item) {
        if (rows.isBranch(item)) {
            rows.setOpen(item, !rows.isOpen(item));
        }
    }

    // ==================== Mouse ====================

    private void onMousePressed(MouseEvent event) {
        // A secondary press made while the primary button is held belongs to that gesture.
        boolean secondary = event.getButton() == MouseButton.SECONDARY && !event.isPrimaryButtonDown();
        if (event.getButton() != MouseButton.PRIMARY && !secondary) {
            return;
        }
        RXTreeView<T> view = getSkinnable();
        if (view.isFocusTraversable()) {
            view.requestFocus();
        }
        TreeStatusRow<T> statusRow = viewport.statusRowAt(event.getTarget());
        if (event.getClickCount() == 1) {
            statusRowPressed = statusRow != null;
        }
        if (statusRow != null && !secondary && rows.statusIndexOf(statusRow.branch()) >= 0) {
            setCursorToStatusRow(statusRow.branch());
            return;
        }
        RXTreeCell<T> cell = viewport.cellAt(event.getTarget());
        TreeItem<T> item = cell == null ? null : cell.getTreeItem();
        // The index of the cell may be from before a change that is not laid out yet.
        int pressed = rows.indexOf(item);
        if (pressed < 0) {
            return;
        }
        dragSupport.onMousePressed(event, item);
        MultipleSelectionModel<TreeItem<T>> model = view.getSelectionModel();
        if (secondary && model != null && model.isSelected(pressed)) {
            // A context menu acts on everything that is selected.
            return;
        }
        TreeItem<T> start = rows.itemAt(rangeStartRow(pressed));
        int row = moveCursor(item);
        if (row < 0) {
            return;
        }
        if (event.isShortcutDown() && model != null) {
            rangeStart = item;
            toggle(model, row);
        } else if (event.isShiftDown() && isMultiple()) {
            rangeStart = rows.nearestShown(start);
            selectRange(model, rangeStartRow(row), row, false);
        } else {
            rangeStart = item;
            if (model != null) {
                model.clearAndSelect(row);
            }
        }
    }

    private void onMouseClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        TreeStatusRow<T> statusRow = viewport.statusRowAt(event.getTarget());
        if (statusRow != null) {
            // The row goes along with a finger that scrolls, and is still below it at the end.
            if (!event.isSynthesized() || event.isStillSincePress()) {
                statusRow.act();
            }
        } else if (event.getClickCount() % 2 == 0 && !statusRowPressed && event.isStillSincePress()) {
            RXTreeCell<T> cell = viewport.cellAt(event.getTarget());
            if (cell == null || rows.rowOf(cell.getTreeItem()) == null) {
                return;
            }
            // Quick clicks are counted on and on. Each pair toggles, but only the first activates.
            if (event.getClickCount() == 2) {
                activateItem(cell.getTreeItem());
            } else {
                toggleIfBranch(cell.getTreeItem());
            }
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        RXTreeView<T> view = getSkinnable();
        double rightInset = Math.max(0.0, view.getWidth() - contentX - contentWidth);
        double bottomInset = Math.max(0.0, view.getHeight() - contentY - contentHeight);
        viewport.setChromeInsets(contentX, contentY, rightInset, bottomInset);
        viewport.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        placeholderRegion.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        if (contentHeight > 0.0) {
            passScrollRequest();
        }
        dragSupport.getOverlay().resizeRelocate(0.0, 0.0, view.getWidth(), view.getHeight());
        viewport.layout();
        dragSupport.onRowsLaidOut();
        if (cursorRowMissing && viewport.realizedRow(cursorRow()) != null) {
            cursorRowMissing = false;
            view.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
        }
    }

    private void passScrollRequest() {
        RXTreeView<T> view = getSkinnable();
        TreeItem<T> requested = TreeViewAccess.pendingScrollItemOf(view);
        if (requested != null) {
            viewport.scrollTo(requested, TreeViewAccess.pendingScrollAlignmentOf(view));
            TreeViewAccess.clearPendingScroll(view);
        } else if (cursorScrollPending) {
            viewport.scrollToCursor();
        }
        cursorScrollPending = false;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + DEFAULT_CONTENT_WIDTH + viewport.scrollBarBreadth() + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + DEFAULT_VISIBLE_ROW_COUNT * viewport.rowHeight() + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + MIN_CONTENT_WIDTH + viewport.scrollBarBreadth() + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     * <p>
     * Answers as {@link javafx.scene.control.skin.TreeViewSkin} does, except that only rows in
     * the viewport have a node: a row outside is {@code null} or left out. There is no
     * horizontal scroll bar. The node of a status row is a button.
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case FOCUS_ITEM -> accessibleFocusItem();
            case ROW_AT_INDEX -> parameters.length > 0 && parameters[0] instanceof Integer index
                    ? viewport.realizedRow(index) : null;
            case SELECTED_ITEMS -> selectedCells();
            case VERTICAL_SCROLLBAR -> viewport.scrollBar();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    private Node accessibleFocusItem() {
        int cursor = cursorRow();
        if (cursor < 0) {
            return placeholderRegion.isVisible() ? placeholderRegion.getChildren().get(0) : viewport.realizedRow(0);
        }
        Node row = viewport.realizedRow(cursor);
        cursorRowMissing = row == null;
        return row;
    }

    private ObservableList<Node> selectedCells() {
        ObservableList<Node> cells = FXCollections.observableArrayList();
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        if (model != null) {
            for (int index : model.getSelectedIndices()) {
                RXTreeCell<T> cell = viewport.realizedCell(index);
                if (cell != null) {
                    cells.add(cell);
                }
            }
        }
        return cells;
    }

    /** {@inheritDoc} */
    @Override
    protected void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        switch (action) {
            case SHOW_ITEM -> {
                if (parameters.length > 0 && parameters[0] instanceof RXTreeCell<?> cell) {
                    showRow(cell.getIndex());
                }
            }
            case SET_SELECTED_ITEMS -> {
                if (parameters.length > 0 && parameters[0] instanceof ObservableList<?> nodes) {
                    selectCells(nodes);
                }
            }
            default -> super.executeAccessibleAction(action, parameters);
        }
    }

    private void showRow(int index) {
        TreeItem<T> item = rows.itemAt(index);
        if (item != null) {
            getSkinnable().scrollTo(item);
        }
    }

    private void selectCells(ObservableList<?> nodes) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        if (model == null) {
            return;
        }
        model.clearSelection();
        for (Object node : nodes) {
            if (node instanceof RXTreeCell<?> cell) {
                model.select(cell.getIndex());
            }
        }
    }
}
