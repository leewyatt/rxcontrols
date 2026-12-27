package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.event.RXHierarchyViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.HierarchyViewAccess;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.hierarchy.Growth;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRowsListener;
import io.github.leewyatt.rxcontrols.internal.tree.TreeSelectionModel;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;

import java.util.List;

/**
 * Default skin for {@link RXHierarchyView}: the content with the cards and the lines, the
 * placeholder, and what the keyboard and the pointer do to them.
 *
 * @param <T> the value type of the tree items
 */
public class RXHierarchyViewSkin<T> extends RXSkinBase<RXHierarchyView<T>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass MULTIPLE_PSEUDO_CLASS = PseudoClass.getPseudoClass("multiple");

    private final InvalidationListener skinListener = observable -> activate();
    private final TreeRows<T> rows;
    private final HierarchyContent<T> content;
    private final StackPane placeholderRegion = new StackPane();
    private boolean activated;

    private MultipleSelectionModel<TreeItem<T>> observedModel;
    private final ListChangeListener<Integer> selectedIndicesListener = change -> refreshStates();
    private final ChangeListener<TreeItem<T>> selectedItemListener =
            (observable, oldItem, newItem) -> onSelectedItemChanged(newItem);
    private final InvalidationListener selectionModeListener = observable -> updateMultiple();

    private Scene observedScene;
    private final InvalidationListener focusOwnerListener = observable -> onFocusOwnerChanged();

    // True while a gesture changes the selection without moving the cursor.
    private boolean cursorKept;
    // Takes the cursor when its item has just been removed from the tree.
    private TreeItem<T> cursorSuccessor;

    private boolean pointerDown;
    // Whether the last press was one that can end in a click on the card, or next to all cards.
    private boolean pressed;
    private TreeItem<T> pressedItem;
    // Where the mouse was last while the primary button is down, in the scene.
    private Point2D dragPoint;

    /**
     * Creates the skin for a hierarchy view. It adds nothing to the view until it is its skin.
     *
     * @param control the hierarchy view
     */
    public RXHierarchyViewSkin(RXHierarchyView<T> control) {
        super(control);
        rows = HierarchyViewAccess.rows(control);
        content = new HierarchyContent<>(control, controlTreeShowingProperty());
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // Not install(): since JavaFX 20, Skin has a method of that name.
    private void activate() {
        RXHierarchyView<T> view = getSkinnable();
        if (activated || view == null || view.getSkin() != this) {
            return;
        }
        activated = true;
        placeholderRegion.getStyleClass().add("placeholder");
        getChildren().addAll(content, placeholderRegion);
        disposer.registerBinding(content.snapToPixelProperty(), view.snapToPixelProperty());

        TreeRowsListener<T> rowsListener = new RowsFollower();
        rows.addListener(rowsListener);
        disposer.registerDisposeTask(() -> rows.removeListener(rowsListener));
        disposer.registerListener(view.cellFactoryProperty(), content::recreateCells);
        disposer.registerListener(view.converterProperty(), content::refreshValues);
        // Nobody tells what happens to the items while their root is not the one of the view.
        disposer.registerListener(view.rootProperty(), content::refreshValues);
        disposer.registerListener(view.directionProperty(), content::onDirectionChanged);
        disposer.registerListener(view.effectiveNodeOrientationProperty(), content::invalidateCells);
        disposer.registerListener(view.siblingGapProperty(), content::requestLayout);
        disposer.registerListener(view.branchGapProperty(), content::requestLayout);
        disposer.registerListener(view.levelGapProperty(), content::requestLayout);
        disposer.registerListener(view.levelAlignmentProperty(), content::onLevelAlignmentChanged);
        disposer.registerListener(view.connectorRadiusProperty(), content::requestLayout);
        disposer.registerListener(view.animatedProperty(), content::endAnimation);
        disposer.registerListener(view.placeholderProperty(), this::updatePlaceholder);
        // Region lays out nothing when the render scale changes, which moves the pixel grid under
        // the cards.
        disposer.registerListener(view.snapToPixelProperty(), content::invalidateCells);
        RenderScaleWatch scaleWatch = new RenderScaleWatch(view, content::invalidateCells);
        disposer.registerDisposeTask(scaleWatch::dispose);
        disposer.registerListener(view.focusedItemProperty(), this::onFocusedItemChanged);
        disposer.registerListener(view.focusedProperty(), this::onFocusedChanged);
        disposer.registerListener(view.sceneProperty(), this::onSceneChanged);
        disposer.registerDisposeTask(() -> observeFocusIn(null));
        disposer.registerListener(view.selectionModelProperty(), this::observeSelectionModel);
        disposer.registerDisposeTask(this::forgetSelectionModel);
        disposer.registerEventHandler(view, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventFilter(view, MouseEvent.MOUSE_PRESSED, event -> {
            pointerDown = true;
            pressed = false;
            dragPoint = null;
        });
        disposer.registerEventFilter(view, MouseEvent.MOUSE_RELEASED, event -> pointerDown = false);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_DRAGGED, this::onMouseDragged);
        disposer.registerEventHandler(view, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);

        observeSelectionModel();
        observeFocusIn(view.getScene());
        updatePlaceholder();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        content.dispose();
        placeholderRegion.getChildren().clear();
        getChildren().removeAll(content, placeholderRegion);
    }

    // ==================== Items ====================

    private final class RowsFollower implements TreeRowsListener<T> {

        @Override
        public void childrenRemoved(TreeItem<T> parent) {
            TreeItem<T> cursor = getSkinnable().getFocusedItem();
            if (cursor != null && !rows.isInTree(cursor)) {
                cursorSuccessor = rows.successorOf(cursor, parent);
            }
        }

        @Override
        public void rowsChanged(TreeItem<T> changedBranch) {
            TreeItem<T> successor = cursorSuccessor;
            cursorSuccessor = null;
            TreeItem<T> focused = getSkinnable().getFocusedItem();
            if (focused != null && !rows.isInTree(focused)) {
                setCursor(rows.heirAt(successor != null ? successor : changedBranch));
            } else if (focused != null && rows.isCovered(focused)) {
                setCursor(rows.nearestShown(focused));
            }
            if (pressedItem != null && rows.rowOf(pressedItem) == null) {
                // It would keep an item that is removed, now or later, with all that is below it.
                pressed = false;
                pressedItem = null;
            }
            content.onRowsChanged(changedBranch);
            updatePlaceholder();
        }

        @Override
        public void itemChanged(TreeItem<T> item) {
            if (item == null) {
                content.refreshValues();
            } else {
                content.refreshValue(item);
            }
        }
    }

    // ==================== Placeholder ====================

    private void updatePlaceholder() {
        RXHierarchyView<T> view = getSkinnable();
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
        content.setVisible(wanted == null);
        if (!empty && shown != null) {
            takeFocusFrom(shown);
        }
    }

    // A button in the placeholder that loads the tree keeps the focus although it is gone.
    private void takeFocusFrom(Node placeholder) {
        RXHierarchyView<T> view = getSkinnable();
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
        observedModel = getSkinnable().getSelectionModel();
        if (observedModel != null) {
            observedModel.getSelectedIndices().addListener(selectedIndicesListener);
            observedModel.selectedItemProperty().addListener(selectedItemListener);
            observedModel.selectionModeProperty().addListener(selectionModeListener);
            onSelectedItemChanged(observedModel.getSelectedItem());
        }
        updateMultiple();
        refreshStates();
    }

    private void forgetSelectionModel() {
        if (observedModel != null) {
            observedModel.getSelectedIndices().removeListener(selectedIndicesListener);
            observedModel.selectedItemProperty().removeListener(selectedItemListener);
            observedModel.selectionModeProperty().removeListener(selectionModeListener);
            observedModel = null;
        }
    }

    private boolean isMultiple() {
        return observedModel != null && observedModel.getSelectionMode() == SelectionMode.MULTIPLE;
    }

    private void updateMultiple() {
        getSkinnable().pseudoClassStateChanged(MULTIPLE_PSEUDO_CLASS, isMultiple());
    }

    private void refreshStates() {
        content.refreshStates();
    }

    // As with TreeView, selecting an item from code moves the cursor to it.
    private void onSelectedItemChanged(TreeItem<T> lead) {
        if (!cursorKept && rows.rowOf(lead) != null) {
            setCursor(lead);
        }
    }

    // Removing a card from the selection or selecting everything moves the lead of the selection,
    // not the cursor.
    private void keepingCursor(Runnable selectionChange) {
        cursorKept = true;
        try {
            selectionChange.run();
        } finally {
            cursorKept = false;
        }
    }

    private void toggle(MultipleSelectionModel<TreeItem<T>> model, int index) {
        keepingCursor(() -> {
            if (model instanceof TreeSelectionModel<T> treeModel) {
                treeModel.toggle(index);
            } else if (model.isSelected(index)) {
                model.clearSelection(index);
            } else {
                model.select(index);
            }
        });
    }

    // ==================== Cursor ====================

    private void setCursor(TreeItem<T> item) {
        HierarchyViewAccess.setFocusedItem(getSkinnable(), item);
    }

    // Moves the cursor for the user and returns the index the item has then, or -1: whoever follows
    // the cursor may close the branch it came from. The branch that is selected in place of its
    // items does not take the cursor back.
    private int moveCursor(TreeItem<T> item) {
        keepingCursor(() -> setCursor(item));
        return rows.indexOf(item);
    }

    // Only a card shows that the view has the focus. A press goes to a card of its own.
    private void onFocusedChanged() {
        if (getSkinnable().isFocused() && getSkinnable().getFocusedItem() == null && !pointerDown) {
            moveCursor(rows.itemAt(0));
        }
    }

    private void onSceneChanged() {
        content.forgetViewport();
        observeFocusIn(getSkinnable().getScene());
    }

    private void observeFocusIn(Scene scene) {
        if (observedScene != null) {
            observedScene.focusOwnerProperty().removeListener(focusOwnerListener);
        }
        observedScene = scene;
        if (scene != null) {
            scene.focusOwnerProperty().addListener(focusOwnerListener);
        }
    }

    // The view may get the focus of a window in the background, without being focused itself.
    private void onFocusOwnerChanged() {
        if (observedScene.getFocusOwner() == getSkinnable()) {
            content.stayDuringTraversal();
        } else {
            content.releaseFocus();
        }
    }

    private void onFocusedItemChanged() {
        refreshStates();
        getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    // Whoever follows the selection may have asked for another place on the way.
    private void scrollCursorIntoView() {
        TreeItem<T> item = getSkinnable().getFocusedItem();
        if (item != null && HierarchyViewAccess.pendingScrollItemOf(getSkinnable()) == null) {
            content.reveal(item, RXScrollAlignment.NEAREST);
        }
    }

    // ==================== Keyboard ====================

    // Only keys that were pressed on the view itself: a text field in a card needs its own.
    private void onKeyPressed(KeyEvent event) {
        if (event.getTarget() != getSkinnable() || rows.size() == 0) {
            return;
        }
        boolean shortcut = event.isShortcutDown();
        if (event.isAltDown() || !shortcut && (event.isControlDown() || event.isMetaDown())) {
            return;
        }
        boolean plain = !shortcut && !event.isShiftDown();
        if (navigate(event) || select(event) || !shortcut && toggleBranch(event)
                || plain && event.getCode() == KeyCode.ENTER && activateCursor()) {
            event.consume();
        }
    }

    private boolean navigate(KeyEvent event) {
        TreeItem<T> target;
        switch (event.getCode()) {
            case UP, KP_UP -> target = step(event, 0.0, -1.0);
            case DOWN, KP_DOWN -> target = step(event, 0.0, 1.0);
            case LEFT, KP_LEFT -> target = step(event, -1.0, 0.0);
            case RIGHT, KP_RIGHT -> target = step(event, 1.0, 0.0);
            case HOME -> target = rows.itemAt(0);
            case END -> target = rows.itemAt(rows.size() - 1);
            default -> {
                return false;
            }
        }
        if (target != null) {
            goTo(target, event.isShiftDown(), event.isShortcutDown());
        }
        return true;
    }

    // Where an arrow key leads to, or null to stay. The direction is the one on the screen.
    private TreeItem<T> step(KeyEvent event, double right, double down) {
        RXHierarchyView<T> view = getSkinnable();
        int cursor = rows.indexOf(view.getFocusedItem());
        if (cursor < 0) {
            return rows.itemAt(0);
        }
        TreeItem<T> item = rows.itemAt(cursor);
        double x = HierarchyContent.isMirrored(view) ? -right : right;
        Growth growth = HierarchyContent.growthOf(view);
        double along = growth.along(x, down);
        if (along < 0.0) {
            return rows.itemAt(rows.indexOf(item.getParent()));
        }
        if (along > 0.0) {
            return childOf(item, event.isShiftDown() || event.isShortcutDown());
        }
        return neighborOf(cursor, growth.across(x, down) > 0.0 ? 1 : -1);
    }

    // The child in the middle is the one the line leads to. A closed branch is opened first.
    private TreeItem<T> childOf(TreeItem<T> item, boolean onlyMove) {
        if (!rows.isBranch(item)) {
            return null;
        }
        if (!rows.isOpen(item)) {
            if (!onlyMove) {
                rows.setOpen(item, true);
            }
            return null;
        }
        List<TreeItem<T>> children = rows.shownChildren(item);
        return children.isEmpty() ? null : children.get((children.size() - 1) / 2);
    }

    // The next card on the same level, also in the branch next to this one.
    private TreeItem<T> neighborOf(int index, int direction) {
        int depth = rows.get(index).depth();
        int next = index + direction;
        TreeRow<T> row = rows.get(next);
        while (row != null && row.depth() != depth) {
            next += direction;
            row = rows.get(next);
        }
        return row == null ? null : row.item();
    }

    private void goTo(TreeItem<T> item, boolean add, boolean onlyMove) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        HierarchyViewAccess.clearPendingScroll(getSkinnable());
        int index = moveCursor(item);
        if (index < 0) {
            return;
        }
        if (model != null && add && isMultiple()) {
            keepingCursor(() -> model.select(index));
        } else if (model != null && !onlyMove) {
            model.clearAndSelect(index);
        }
        scrollCursorIntoView();
    }

    private boolean select(KeyEvent event) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        if (event.isShortcutDown() && event.getCode() == KeyCode.A) {
            if (model != null) {
                keepingCursor(model::selectAll);
            }
            return true;
        }
        int cursor = rows.indexOf(getSkinnable().getFocusedItem());
        if (event.getCode() != KeyCode.SPACE || cursor < 0) {
            return false;
        }
        if (model != null) {
            toggle(model, cursor);
        }
        return true;
    }

    private boolean toggleBranch(KeyEvent event) {
        RXHierarchyView<T> view = getSkinnable();
        TreeItem<T> item = view.getFocusedItem();
        if (!view.isCollapsible() || rows.rowOf(item) == null) {
            return false;
        }
        if (event.getCode() == KeyCode.MULTIPLY || "*".equals(event.getText())) {
            rows.openWithSiblings(item);
        } else if (event.getCode() == KeyCode.ADD || "+".equals(event.getText())) {
            rows.setOpen(item, true);
        } else if (event.getCode() == KeyCode.SUBTRACT || "-".equals(event.getText())) {
            rows.setOpen(item, false);
        } else {
            return false;
        }
        return true;
    }

    private boolean activateCursor() {
        TreeItem<T> item = getSkinnable().getFocusedItem();
        if (rows.rowOf(item) == null) {
            return false;
        }
        activateItem(item);
        return true;
    }

    private void activateItem(TreeItem<T> item) {
        getSkinnable().fireEvent(new RXHierarchyViewActionEvent<>(getSkinnable(), item));
    }

    // ==================== Pointer ====================

    private void onMousePressed(MouseEvent event) {
        if (getSkinnable().getScene() == null) {
            // A handler inside a card has removed the view.
            return;
        }
        pressed = true;
        dragPoint = event.getButton() == MouseButton.PRIMARY ? pointOf(event) : null;
        pressedItem = content.itemAround((Node) event.getTarget());
        focusOnPress((Node) event.getTarget());
        if (event.getButton() == MouseButton.SECONDARY ? !event.isPrimaryButtonDown() : event.isPopupTrigger()) {
            // On a Mac also the primary button with the Control key, whose click must not select then.
            pressed = false;
            selectForMenu(pressedItem);
        }
    }

    // Takes the focus, unless the pressed node or one around it has just taken it.
    private void focusOnPress(Node target) {
        RXHierarchyView<T> view = getSkinnable();
        Node owner = view.getScene().getFocusOwner();
        Node node = target;
        // Without a parent, the node has just been replaced, perhaps by an editor with the focus.
        while (node != null && node != view && node != owner) {
            node = node.getParent();
        }
        if (node == view && view.isFocusTraversable()) {
            view.requestFocus();
        }
    }

    // Selects the card a context menu is asked for, unless the menu is for a selected one.
    private void selectForMenu(TreeItem<T> item) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        int index = rows.indexOf(item);
        if (index >= 0 && (model == null || !model.isSelected(index))) {
            goTo(item, model);
        }
    }

    // The pane around the view never sees the press, as with every control: a scroll pane would
    // take the focus. So the view drags it.
    private void onMouseDragged(MouseEvent event) {
        if (dragPoint == null || event.isStillSincePress()) {
            return;
        }
        SurroundingViewport viewport = SurroundingViewport.around(getSkinnable());
        Point2D point = pointOf(event);
        if (viewport != null) {
            viewport.drag(dragPoint, point);
        }
        dragPoint = point;
    }

    private static Point2D pointOf(MouseEvent event) {
        return new Point2D(event.getSceneX(), event.getSceneY());
    }

    // Selects a card, not before the button is released, because a press can also start a drag.
    private void onMouseClicked(MouseEvent event) {
        if (!pressed || event.getButton() != MouseButton.PRIMARY || !event.isStillSincePress()) {
            return;
        }
        TreeItem<T> item = content.itemAround((Node) event.getTarget());
        if (item != pressedItem) {
            // The cards have moved under the pointer.
            return;
        }
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        boolean toggle = (event.isShiftDown() || event.isShortcutDown()) && isMultiple();
        if (item == null) {
            // Missing a card while collecting several does not throw them all away.
            if (model != null && !toggle) {
                keepingCursor(model::clearSelection);
            }
            return;
        }
        if (toggle) {
            int index = moveCursor(item);
            if (index >= 0) {
                toggle(model, index);
            }
        } else {
            goTo(item, model);
        }
        if (event.getClickCount() == 2 && rows.rowOf(item) != null) {
            activateItem(item);
        }
    }

    private void goTo(TreeItem<T> item, MultipleSelectionModel<TreeItem<T>> model) {
        int index = moveCursor(item);
        if (index >= 0 && model != null) {
            model.clearAndSelect(index);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        content.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        placeholderRegion.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        RXHierarchyView<T> view = getSkinnable();
        TreeItem<T> requested = HierarchyViewAccess.pendingScrollItemOf(view);
        if (requested != null) {
            content.reveal(requested, HierarchyViewAccess.pendingScrollAlignmentOf(view));
            HierarchyViewAccess.clearPendingScroll(view);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + Math.max(content.prefWidth(-1), placeholderRegion.prefWidth(-1)) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + Math.max(content.prefHeight(-1), placeholderRegion.prefHeight(-1)) + bottomInset;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The cards cannot be squeezed, so a scroll pane that fits the view to its width scrolls as
     * soon as they need more.
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + Math.max(content.prefWidth(-1), placeholderRegion.minWidth(-1)) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + Math.max(content.prefHeight(-1), placeholderRegion.minHeight(-1)) + bottomInset;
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

    /** {@inheritDoc} */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case FOCUS_ITEM -> accessibleFocusItem();
            case ROW_AT_INDEX -> parameters.length > 0 && parameters[0] instanceof Integer index
                    ? content.cellOf(rows.itemAt(index)) : null;
            case SELECTED_ITEMS -> selectedCells();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    private Node accessibleFocusItem() {
        TreeItem<T> focused = getSkinnable().getFocusedItem();
        if (focused == null && placeholderRegion.isVisible()) {
            return placeholderRegion.getChildren().get(0);
        }
        return content.cellOf(focused == null ? rows.itemAt(0) : focused);
    }

    private ObservableList<Node> selectedCells() {
        ObservableList<Node> cells = FXCollections.observableArrayList();
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        if (model != null) {
            for (int index : model.getSelectedIndices()) {
                RXHierarchyCell<T> cell = content.cellOf(rows.itemAt(index));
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
                if (parameters.length > 0 && parameters[0] instanceof RXHierarchyCell<?> cell) {
                    TreeItem<T> item = rows.itemAt(cell.getIndex());
                    if (item != null) {
                        getSkinnable().scrollTo(item);
                    }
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

    private void selectCells(ObservableList<?> nodes) {
        MultipleSelectionModel<TreeItem<T>> model = getSkinnable().getSelectionModel();
        if (model == null) {
            return;
        }
        model.clearSelection();
        for (Object node : nodes) {
            if (node instanceof RXHierarchyCell<?> cell) {
                model.select(cell.getIndex());
            }
        }
    }
}
