package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTreeCell;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXTreeView.DropPosition;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeMoves;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.TreeItem;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.transform.Transform;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * Moving an item of a tree view with the pointer: a press on a row arms it, a drag past a
 * threshold shows a picture of the item and where it would go, and a release hands the move
 * over. The place is always found from the geometry of the rows and never from a cell, as cells
 * change their rows while the view scrolls.
 *
 * @param <T> the value type of the tree items
 */
final class TreeItemDragSupport<T> {

    // Pointer travel before a press becomes a drag.
    private static final double DRAG_THRESHOLD = 6.0;
    // Distance from an edge at which auto-scroll starts, and its per-tick pixel cap.
    private static final double AUTO_SCROLL_EDGE = 28.0;
    private static final double AUTO_SCROLL_MAX_STEP = 22.0;
    private static final Duration HOVER_TO_OPEN = Duration.millis(800.0);
    private static final double GHOST_OPACITY = 0.9;
    private static final double GHOST_INVALID_OPACITY = 0.45;
    // Beside the pointer, so that the picture never covers the row under it.
    private static final double GHOST_OFFSET_X = 14.0;
    private static final double GHOST_OFFSET_Y = 10.0;

    private final RXTreeView<T> control;
    private final TreeRows<T> rows;
    private final TreeMoves<T> moves;
    private final TreeViewport<T> viewport;
    private final Consumer<ItemMove<T>> onDrop;

    private final Pane dragOverlay = new Pane();
    private final PauseTransition hoverDelay = new PauseTransition(HOVER_TO_OPEN);
    private Timeline autoScroll;

    // Armed by a press on a row; started once the pointer passes the threshold.
    private TreeItem<T> item;
    private boolean started;
    private double pressSceneX;
    private double pressSceneY;
    private double pointerSceneX;
    private double pointerSceneY;
    private ImageView ghost;
    // What a release would do, as it is shown.
    private ItemMove<T> shownMove;
    private TreeItem<T> hoveredBranch;

    /**
     * Creates the drag support.
     *
     * @param control  the tree view
     * @param viewport the viewport of the view
     * @param onDrop   takes the move of an item that was dropped
     */
    TreeItemDragSupport(RXTreeView<T> control, TreeViewport<T> viewport, Consumer<ItemMove<T>> onDrop) {
        this.control = control;
        this.rows = TreeViewAccess.rows(control);
        this.moves = TreeViewAccess.moves(control);
        this.viewport = viewport;
        this.onDrop = onDrop;
        dragOverlay.getStyleClass().add("drag-overlay");
        dragOverlay.setManaged(false);
        dragOverlay.setMouseTransparent(true);
        dragOverlay.setVisible(false);
        // The picture is not mirrored, and neither is the way it follows the pointer.
        dragOverlay.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        hoverDelay.setOnFinished(event -> openHoveredBranch());
    }

    // ==================== Skin-facing ====================

    Pane getOverlay() {
        return dragOverlay;
    }

    /** Starts to watch a press on the row of an item. */
    void onMousePressed(MouseEvent event, TreeItem<T> pressed) {
        // A finger that moves scrolls the view.
        if (!started && event.getButton() == MouseButton.PRIMARY && !event.isSynthesized()) {
            item = control.isItemDragEnabled() && !rows.isRoot(pressed) ? pressed : null;
            pressSceneX = event.getSceneX();
            pressSceneY = event.getSceneY();
        }
    }

    void onMouseDragged(MouseEvent event) {
        if (item == null) {
            return;
        }
        pointerSceneX = event.getSceneX();
        pointerSceneY = event.getSceneY();
        if (!started) {
            if (Math.hypot(pointerSceneX - pressSceneX, pointerSceneY - pressSceneY) < DRAG_THRESHOLD) {
                return;
            }
            start();
        }
        moveGhost();
        update();
        updateAutoScroll();
        event.consume();
    }

    void onMouseReleased(MouseEvent event) {
        // Only the button that started the drag ends it.
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (started) {
            drop();
            event.consume();
        }
        item = null;
    }

    /**
     * Ends the gesture without a move.
     *
     * @return {@code true} if an item was being dragged
     */
    boolean cancel() {
        boolean dragging = started;
        end();
        return dragging;
    }

    /**
     * Finds the place under the pointer again, after the rows changed or scrolled below it.
     */
    void onRowsLaidOut() {
        if (started) {
            if (rows.isInTree(item)) {
                update();
            } else {
                cancel();
            }
        }
    }

    // ==================== Gesture ====================

    private void start() {
        started = true;
        ghost = createGhost();
        if (ghost != null) {
            dragOverlay.getChildren().add(ghost);
        }
        dragOverlay.setVisible(true);
    }

    private void drop() {
        // A place the user has not seen is no place to drop at: the rows may have changed since
        // the last pointer move, and a release without moving sends none.
        ItemMove<T> seen = shownMove;
        ItemMove<T> move = moveUnderPointer();
        end();
        if (isSamePlace(seen, move) && move != null) {
            onDrop.accept(move);
        }
    }

    private void end() {
        started = false;
        item = null;
        shownMove = null;
        hoverOver(null);
        if (autoScroll != null) {
            autoScroll.stop();
        }
        viewport.hideDropHint();
        dragOverlay.setVisible(false);
        dragOverlay.getChildren().clear();
        ghost = null;
    }

    // ==================== Place ====================

    private void update() {
        ItemMove<T> move = moveUnderPointer();
        shownMove = move;
        showHint(move);
        if (ghost != null) {
            ghost.setOpacity(move != null ? GHOST_OPACITY : GHOST_INVALID_OPACITY);
        }
        hoverOver(closedBranchUnderPointer());
    }

    private boolean isSamePlace(ItemMove<T> one, ItemMove<T> other) {
        return one == other || one != null && other != null
                && one.getTarget() == other.getTarget() && one.getPosition() == other.getPosition();
    }

    // The pointer in the viewport, or null while it is outside.
    private Point2D pointer() {
        Point2D pointer = viewport.sceneToLocal(pointerSceneX, pointerSceneY);
        return pointer.getX() >= 0.0 && pointer.getX() < viewport.getWidth()
                && pointer.getY() >= 0.0 && pointer.getY() < viewport.getHeight() ? pointer : null;
    }

    // The place among the rows, in rows: 2.75 is the lower part of the third one.
    private double rowsAt(Point2D pointer) {
        return (pointer.getY() + viewport.scrollOffset()) / viewport.rowHeight();
    }

    private ItemMove<T> moveUnderPointer() {
        Point2D pointer = pointer();
        if (pointer == null) {
            return null;
        }
        double at = rowsAt(pointer);
        int row = (int) Math.floor(at);
        return moves.proposeAt(item, row, at - row, viewport.depthAt(pointer.getX()));
    }

    private void showHint(ItemMove<T> move) {
        if (move == null) {
            viewport.hideDropHint();
            return;
        }
        double at = rowsAt(pointer());
        if (move.getPosition() == DropPosition.INSIDE && at < rows.size()) {
            viewport.showDropInside(move.getTarget());
            return;
        }
        // The end of the root below the last row is the only place inside that is a line.
        int depth = move.getPosition() == DropPosition.INSIDE
                ? rows.depthBelow(move.getTarget()) : rows.rowOf(move.getTarget()).depth();
        viewport.showDropLine((int) Math.min(rows.size(), Math.round(at)), depth);
    }

    private TreeItem<T> closedBranchUnderPointer() {
        Point2D pointer = pointer();
        if (pointer == null) {
            return null;
        }
        double at = rowsAt(pointer);
        TreeRow<T> row = rows.get((int) Math.floor(at));
        // Not near the edge of the row: there the user means the place beside the branch.
        return row != null && row.isItem() && row.item() != item && TreeMoves.isOnRow(at - row.index())
                && rows.isBranch(row.item()) && !rows.isOpen(row.item()) ? row.item() : null;
    }

    private void hoverOver(TreeItem<T> branch) {
        if (branch != hoveredBranch) {
            hoveredBranch = branch;
            hoverDelay.stop();
            if (branch != null) {
                hoverDelay.playFromStart();
            }
        }
    }

    private void openHoveredBranch() {
        TreeItem<T> branch = hoveredBranch;
        if (branch != null) {
            rows.setOpen(branch, true);
        }
    }

    // ==================== Picture ====================

    // The content of the row without its indent and its arrow, or null while the row is out of view.
    private ImageView createGhost() {
        RXTreeCell<T> cell = viewport.realizedCell(rows.indexOf(item));
        if (cell == null) {
            return null;
        }
        double start = cell.getSkin() instanceof RXTreeCellSkin<?> skin
                ? cell.snappedLeftInset() + skin.leadingSlotPrefWidth() : 0.0;
        double width = Math.min(cell.prefWidth(-1), cell.getWidth()) - start;
        if (width <= 0.0) {
            return null;
        }
        Window window = cell.getScene().getWindow();
        double scaleX = window == null ? 1.0 : window.getRenderScaleX();
        double scaleY = window == null ? 1.0 : window.getRenderScaleY();
        double left = (cell.getLayoutX() + start) * scaleX;
        // A snapshot leaves out the mirroring that a parent does for its children.
        boolean mirrored = isRightToLeft();
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setTransform(Transform.scale(mirrored ? -scaleX : scaleX, scaleY));
        parameters.setViewport(new Rectangle2D(mirrored ? -left - width * scaleX : left, cell.getLayoutY() * scaleY,
                width * scaleX, cell.getHeight() * scaleY));
        WritableImage image = cell.snapshot(parameters, null);
        ImageView picture = new ImageView(image);
        picture.setFitWidth(image.getWidth() / scaleX);
        picture.setFitHeight(image.getHeight() / scaleY);
        picture.setManaged(false);
        return picture;
    }

    private boolean isRightToLeft() {
        return control.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    private void moveGhost() {
        if (ghost != null) {
            Point2D pointer = dragOverlay.sceneToLocal(pointerSceneX, pointerSceneY);
            double x = isRightToLeft() ? pointer.getX() - GHOST_OFFSET_X - ghost.getFitWidth()
                    : pointer.getX() + GHOST_OFFSET_X;
            ghost.relocate(x, pointer.getY() + GHOST_OFFSET_Y);
        }
    }

    // ==================== Auto-scroll ====================

    private void updateAutoScroll() {
        if (autoScrollStep() == 0.0) {
            if (autoScroll != null) {
                autoScroll.stop();
            }
        } else {
            if (autoScroll == null) {
                autoScroll = new Timeline(new KeyFrame(Duration.millis(16.0), event -> autoScroll()));
                autoScroll.setCycleCount(Animation.INDEFINITE);
            }
            autoScroll.play();
        }
    }

    // The next layout pass finds the place again, see onRowsLaidOut().
    private void autoScroll() {
        viewport.scrollByPixels(autoScrollStep());
    }

    // Negative near the top, positive near the bottom, faster the closer the pointer is.
    private double autoScrollStep() {
        Point2D pointer = pointer();
        if (pointer == null) {
            return 0.0;
        }
        double fromBottom = viewport.getHeight() - pointer.getY();
        if (pointer.getY() < AUTO_SCROLL_EDGE) {
            return -stepAt(pointer.getY());
        }
        return fromBottom < AUTO_SCROLL_EDGE ? stepAt(fromBottom) : 0.0;
    }

    private double stepAt(double distance) {
        return Math.max(1.0, (AUTO_SCROLL_EDGE - distance) / AUTO_SCROLL_EDGE * AUTO_SCROLL_MAX_STEP);
    }
}
