package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.collections.ListChangeListener;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.StackPane;

/**
 * Default skin of {@link RXSpatialView}.
 *
 * @param <T> the item type
 */
public class RXSpatialViewSkin<T> extends RXSkinBase<RXSpatialView<T>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");
    private static final double PREF_CONTENT_WIDTH = 400;
    private static final double PREF_CONTENT_HEIGHT = 300;

    private final InvalidationListener skinListener = observable -> activate();
    private final StackPane placeholderRegion = new StackPane();
    // Created once the skin is installed, null before.
    private SpatialViewport<T> viewport;

    // The button that drags the view, null while none does.
    private MouseButton dragButton;
    private Point2D dragPoint;
    // Stays set after the release until the next press, for the click that follows.
    private boolean dragged;
    // The card of the last press, null beside the cards. Its cell can show another item by now.
    private SpatialViewport.Entry<T> pressedCard;
    // No control inside the cell has used that press.
    private boolean pressed;

    private MultipleSelectionModel<T> selectionModel;
    // The next pass marks the cells. Until then the model and the cells can follow a change of
    // the list one after the other.
    private final ListChangeListener<Integer> selectionListener = change -> viewport.requestLayout();
    // Weak, because the model can belong to the application and outlive the view.
    private final WeakListChangeListener<Integer> weakSelectionListener =
            new WeakListChangeListener<>(selectionListener);

    /**
     * Creates the skin. It does nothing to the control until it is installed.
     *
     * @param control the spatial view
     */
    public RXSpatialViewSkin(RXSpatialView<T> control) {
        super(control);
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    private void activate() {
        RXSpatialView<T> control = getSkinnable();
        if (viewport != null || control == null || control.getSkin() != this) {
            return;
        }
        viewport = new SpatialViewport<>(control, this::itemsChanged);
        placeholderRegion.getStyleClass().add("placeholder");
        placeholderRegion.setVisible(false);
        getChildren().addAll(viewport, placeholderRegion);

        disposer.registerBinding(viewport.snapToPixelProperty(), control.snapToPixelProperty());
        disposer.registerListener(control.itemsProperty(), viewport::attachItems);
        disposer.registerListener(control.itemBoundsFactoryProperty(), viewport::invalidateGeometry);
        disposer.registerListener(control.cellFactoryProperty(), viewport::invalidateCells);
        disposer.registerListener(control.worldBoundsProperty(), viewport::requestLayout);
        disposer.registerListener(control.placeholderProperty(), control::requestLayout);
        disposer.registerListener(control.effectiveNodeOrientationProperty(), viewport::requestLayout);
        disposer.registerListener(control.smoothScrollingProperty(), viewport::stopScrolling);
        disposer.registerListener(control.disabledProperty(), this::stopMoving);
        disposer.registerListener(control.sceneProperty(), () -> {
            stopMoving();
            viewport.observeScene();
        });
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_PRESSED, this::filterPress);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_PRESSED, this::handlePress);
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_DRAGGED, event -> drag(event, MouseButton.MIDDLE));
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_DRAGGED, event -> drag(event, MouseButton.PRIMARY));
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_RELEASED, this::release);
        // Moving without a button: a drag-and-drop gesture ends without a release.
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_MOVED, event -> endDrag());
        disposer.registerEventFilter(viewport, MouseEvent.MOUSE_CLICKED, event -> {
            // A finger that moves the view stays on the same card, which must not take it for a click.
            if (dragged || (event.isSynthesized() && !event.isStillSincePress())) {
                event.consume();
            }
        });
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_CLICKED, this::click);
        disposer.registerEventHandler(viewport, ScrollEvent.SCROLL, viewport::scroll);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::keyPressed);
        RenderScaleWatch scaleWatch = new RenderScaleWatch(control, () -> {
            // The insets are snapped, too.
            control.requestLayout();
            viewport.renderScaleChanged();
        });
        disposer.registerDisposeTask(scaleWatch::dispose);
        disposer.registerListener(control.selectionModelProperty(), this::attachSelectionModel);
        attachSelectionModel();
        viewport.attachItems();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        if (viewport != null) {
            detachSelectionModel();
            viewport.dispose();
            placeholderRegion.getChildren().clear();
            getChildren().removeAll(viewport, placeholderRegion);
            getSkinnable().pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, false);
        }
    }

    // ==================== Placeholder ====================

    private void itemsChanged() {
        RXSpatialView<T> control = getSkinnable();
        boolean empty = viewport.isEmpty();
        control.pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, empty);
        if (empty != placeholderRegion.isVisible()) {
            control.requestLayout();
        }
    }

    /**
     * Shows or hides the placeholder. This waits for the layout pass, so clearing a list and
     * filling it again does not take the focus out of a cell.
     */
    private void updatePlaceholder() {
        Node placeholder = viewport.isEmpty() ? getSkinnable().getPlaceholder() : null;
        Node shown = placeholderRegion.getChildren().isEmpty() ? null : placeholderRegion.getChildren().get(0);
        if (placeholder == shown) {
            return;
        }
        if (holdsFocus(shown == null ? viewport : placeholderRegion)) {
            getSkinnable().requestFocus();
        }
        if (placeholder == null) {
            placeholderRegion.getChildren().clear();
        } else {
            placeholderRegion.getChildren().setAll(placeholder);
        }
        placeholderRegion.setVisible(placeholder != null);
        viewport.setVisible(placeholder == null);
        // The styles of this frame were resolved before the layout pass.
        placeholderRegion.applyCss();
    }

    private boolean holdsFocus(Node ancestor) {
        Node node = getSkinnable().getScene() == null ? null : getSkinnable().getScene().getFocusOwner();
        while (node != null && node != ancestor) {
            node = node.getParent();
        }
        return node != null;
    }

    // ==================== Dragging ====================

    private void stopMoving() {
        endDrag();
        dragged = false;
        viewport.stopScrolling();
    }

    private void startDrag(MouseEvent event) {
        dragButton = event.getButton();
        dragPoint = viewport.toView(event.getSceneX(), event.getSceneY());
    }

    private void endDrag() {
        dragButton = null;
        dragPoint = null;
        viewport.setPointerDown(false);
    }

    private void filterPress(MouseEvent event) {
        stopMoving();
        pressedCard = viewport.entryAt((Node) event.getTarget());
        pressed = false;
        viewport.setPointerDown(true);
        // Unlike the primary button, the middle one drags the view from anywhere.
        if (event.getButton() == MouseButton.MIDDLE && !event.isSynthesized()) {
            startDrag(event);
            event.consume();
        }
    }

    private void handlePress(MouseEvent event) {
        if (getSkinnable().getScene() == null) {
            // A handler inside the cell has removed the view.
            return;
        }
        pressed = true;
        focusOnPress((Node) event.getTarget());
        if (event.getButton() == MouseButton.SECONDARY ? !event.isPrimaryButtonDown() : event.isPopupTrigger()) {
            // On a Mac also the primary button with the Control key, whose click must not select then.
            pressed = false;
            selectForMenu(pressedCard);
        } else if (event.getButton() == MouseButton.PRIMARY && !event.isSynthesized()) {
            startDrag(event);
        }
    }

    /** Takes the focus, unless the pressed node or one around it has just taken it. */
    private void focusOnPress(Node target) {
        Node owner = getSkinnable().getScene().getFocusOwner();
        Node node = target;
        // Without a parent, the node has just been replaced, perhaps by an editor with the focus.
        while (node != null && node != viewport && node != owner) {
            node = node.getParent();
        }
        if (node == viewport) {
            getSkinnable().requestFocus();
        }
    }

    private void drag(MouseEvent event, MouseButton button) {
        if (dragButton != button || (event.isStillSincePress() && !dragged)) {
            return;
        }
        event.consume();
        dragged = true;
        Point2D point = viewport.toView(event.getSceneX(), event.getSceneY());
        viewport.moveBy(dragPoint.getX() - point.getX(), dragPoint.getY() - point.getY());
        dragPoint = point;
    }

    private void release(MouseEvent event) {
        // As the press was. A cell that has seen the press of the primary button also sees the release.
        if (dragButton == MouseButton.MIDDLE) {
            event.consume();
        }
        endDrag();
    }

    // ==================== Selection ====================

    private void attachSelectionModel() {
        detachSelectionModel();
        selectionModel = getSkinnable().getSelectionModel();
        if (selectionModel != null) {
            selectionModel.getSelectedIndices().addListener(weakSelectionListener);
        }
        viewport.requestLayout();
    }

    private void detachSelectionModel() {
        if (selectionModel != null) {
            selectionModel.getSelectedIndices().removeListener(weakSelectionListener);
            selectionModel = null;
        }
    }

    /**
     * Changes the selection, not before the button is released, because a press can also start
     * dragging the view.
     */
    private void click(MouseEvent event) {
        if (selectionModel == null || !pressed || event.getButton() != MouseButton.PRIMARY
                || !event.isStillSincePress()) {
            return;
        }
        SpatialViewport.Entry<T> card = viewport.entryAt((Node) event.getTarget());
        if (card != pressedCard) {
            // The items have moved under the pointer.
            return;
        }
        boolean toggle = (event.isShiftDown() || event.isShortcutDown())
                && selectionModel.getSelectionMode() == SelectionMode.MULTIPLE;
        if (card == null) {
            // Missing a card while collecting several does not throw them all away.
            if (!toggle) {
                selectionModel.clearSelection();
            }
        } else if (!toggle) {
            selectionModel.clearAndSelect(card.getIndex());
        } else if (selectionModel.isSelected(card.getIndex())) {
            selectionModel.clearSelection(card.getIndex());
        } else {
            selectionModel.select(card.getIndex());
        }
    }

    /** Selects the card a context menu is asked for, unless the menu is for a selected one. */
    private void selectForMenu(SpatialViewport.Entry<T> card) {
        if (selectionModel != null && card != null && !selectionModel.isSelected(card.getIndex())) {
            selectionModel.clearAndSelect(card.getIndex());
        }
    }

    // ==================== Keyboard ====================

    private void keyPressed(KeyEvent event) {
        if (event.getTarget() != getSkinnable() || event.isAltDown() || event.isControlDown() || event.isMetaDown()) {
            return;
        }
        boolean used = switch (event.getCode()) {
            case LEFT, KP_LEFT -> viewport.glide(Orientation.HORIZONTAL, -SpatialScrollable.UNIT_INCREMENT, true);
            case RIGHT, KP_RIGHT -> viewport.glide(Orientation.HORIZONTAL, SpatialScrollable.UNIT_INCREMENT, true);
            case UP, KP_UP -> viewport.glide(Orientation.VERTICAL, -SpatialScrollable.UNIT_INCREMENT, true);
            case DOWN, KP_DOWN -> viewport.glide(Orientation.VERTICAL, SpatialScrollable.UNIT_INCREMENT, true);
            case PAGE_UP -> viewport.glide(Orientation.VERTICAL, -viewport.getViewHeight(), true);
            case PAGE_DOWN -> viewport.glide(Orientation.VERTICAL, viewport.getViewHeight(), true);
            case HOME -> glideTo(0, 0);
            case END -> glideTo(viewport.maxOffset(Orientation.HORIZONTAL), viewport.maxOffset(Orientation.VERTICAL));
            default -> false;
        };
        if (used) {
            event.consume();
        }
    }

    private boolean glideTo(double offsetX, double offsetY) {
        boolean horizontal = viewport.glide(Orientation.HORIZONTAL, offsetX, false);
        boolean vertical = viewport.glide(Orientation.VERTICAL, offsetY, false);
        return horizontal || vertical;
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double top, double right, double bottom, double left) {
        return left + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double top, double right, double bottom, double left) {
        return top + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double top, double right, double bottom, double left) {
        return left + PREF_CONTENT_WIDTH + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        return top + PREF_CONTENT_HEIGHT + bottom;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double width, double height) {
        if (viewport == null) {
            return;
        }
        updatePlaceholder();
        placeholderRegion.resizeRelocate(x, y, width, height);
        viewport.resizeRelocate(x, y, width, height);
        // The control asks for its own layout when it has recorded a request for the viewport.
        viewport.requestLayout();
    }
}
