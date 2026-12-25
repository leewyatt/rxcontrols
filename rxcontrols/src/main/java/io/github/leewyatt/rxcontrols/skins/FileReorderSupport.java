package io.github.leewyatt.rxcontrols.skins;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.value.ObservableBooleanValue;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.ButtonBase;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Transform;
import javafx.stage.Window;
import javafx.util.Duration;

/**
 * Lets the mouse drag a file to another place in the list of {@link RXFileUploadViewSkin}.
 *
 * <p>A picture of the row follows the pointer up and down, and the row itself stays in
 * the list as an empty slot that shows where the file would go. Only rows change places
 * during the drag; the items do so once, when the button is released. Escape, a change
 * of the items and anything that takes the list away from the user give the drag up and
 * leave the items as they are.</p>
 */
final class FileReorderSupport {

    private static final PseudoClass DRAGGING_PSEUDO = PseudoClass.getPseudoClass("dragging");

    /** Pointer travel before a press becomes a drag. */
    private static final double DRAG_THRESHOLD = 6.0;

    /** Distance from an edge of the viewport at which the list starts to scroll. */
    private static final double AUTO_SCROLL_EDGE = 28.0;

    /** Pixels scrolled per step at the very edge. */
    private static final double AUTO_SCROLL_MAX_STEP = 22.0;

    private static final Duration AUTO_SCROLL_INTERVAL = Duration.millis(16.0);

    private static final double LIFTED_SCALE = 1.02;

    /** The time a row takes to lift off, as a part of the animation duration. */
    private static final double LIFT_RATIO = 0.6;

    private enum Phase {
        IDLE,
        /** Pressed, but not moved far enough yet. */
        ARMED,
        DRAGGING,
        /** The items are being sorted; the change they report is the drag's own. */
        DROPPING,
        /** The picture slides into the slot. */
        SETTLING
    }

    private final RXFileUploadViewSkin.FileList list;
    private final ObservableBooleanValue allowed;
    private final Timeline autoScroll = new Timeline(new KeyFrame(AUTO_SCROLL_INTERVAL, event -> scrollOn()));

    private Phase phase = Phase.IDLE;

    /** The row of the gesture, or {@code null} while idle. */
    private RXFileUploadViewSkin.ItemView row;

    /** The place of the slot among the rows. */
    private int index;

    private double pressX;
    private double pressY;

    /** The height at which the row was grabbed. */
    private double grabY;

    /** The pointer, seen from the top of the viewport. */
    private double pointerY;

    /** The picture of the row, from the start of the drag until it has settled. */
    private Rectangle ghost;
    private Timeline ghostAnimation;

    /**
     * Creates the support.
     *
     * @param list     the list
     * @param allowed  whether the user can move files now; a drag ends when it turns false
     * @param disposer releases the listener
     */
    FileReorderSupport(RXFileUploadViewSkin.FileList list, ObservableBooleanValue allowed, RXSkinDisposer disposer) {
        this.list = list;
        this.allowed = allowed;
        autoScroll.setCycleCount(Animation.INDEFINITE);
        disposer.registerListener(allowed, () -> {
            if (!allowed.get()) {
                giveUp();
            }
        });
    }

    // ==================== Gesture ====================

    void onPressed(MouseEvent event, RXFileUploadViewSkin.ItemView pressedRow) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        // The file dropped before may still be settling.
        giveUp();
        // A touch that moves scrolls the list.
        if (pressedRow == null || !allowed.get() || event.isSynthesized() || isOnButton(event, pressedRow)) {
            return;
        }
        phase = Phase.ARMED;
        row = pressedRow;
        pressX = event.getSceneX();
        pressY = event.getSceneY();
        grabY = pressedRow.sceneToLocal(pressX, pressY).getY();
    }

    void onDragged(MouseEvent event) {
        if (phase == Phase.ARMED
                && Math.hypot(event.getSceneX() - pressX, event.getSceneY() - pressY) >= DRAG_THRESHOLD) {
            start();
        }
        if (phase == Phase.DRAGGING) {
            event.consume();
            follow(event);
        }
    }

    void onReleased(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (phase == Phase.DRAGGING) {
            follow(event);
            drop();
        } else if (phase == Phase.ARMED) {
            end();
        }
    }

    /**
     * Gives a drag up and lets the picture return to where it came from.
     *
     * @return whether there was a drag
     */
    boolean cancel() {
        if (phase != Phase.DRAGGING) {
            return false;
        }
        list.showItemOrder();
        settle();
        return true;
    }

    /** Ends the gesture, whatever its state, with the rows in the order of the items. */
    void giveUp() {
        boolean moved = phase == Phase.DRAGGING;
        end();
        if (moved) {
            list.showItemOrder();
        }
    }

    /** Ends the gesture when the items change, unless the drop itself changes them. */
    void itemsChanged() {
        if (phase != Phase.DROPPING) {
            end();
        }
    }

    /** Takes the picture to the end of its animation at once. */
    void finishAnimation() {
        if (phase == Phase.SETTLING) {
            end();
        } else if (ghostAnimation != null) {
            ghostAnimation.stop();
            ghost.setScaleX(1.0);
            ghost.setScaleY(1.0);
        }
    }

    private static boolean isOnButton(MouseEvent event, Node pressedRow) {
        for (Node node = (Node) event.getTarget(); node != pressedRow; node = node.getParent()) {
            if (node instanceof ButtonBase) {
                return true;
            }
        }
        return false;
    }

    // ==================== Drag ====================

    private void start() {
        phase = Phase.DRAGGING;
        index = list.indexOf(row);
        ghost = createGhost();
        row.pseudoClassStateChanged(DRAGGING_PSEUDO, true);
        list.getChildren().add(ghost);
        Duration duration = list.getGlideDuration();
        if (duration != null) {
            animateGhost(duration.multiply(LIFT_RATIO), LIFTED_SCALE, null);
        }
    }

    private Rectangle createGhost() {
        Window window = list.getScene().getWindow();
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setTransform(Transform.scale(window.getRenderScaleX(), window.getRenderScaleY()));
        // Not an ImageView: in a right-to-left scene the picture shows the row before it is
        // mirrored, and only a shape is mirrored with the list.
        Rectangle picture = new Rectangle(row.getWidth(), row.getHeight(),
                new ImagePattern(row.snapshot(parameters, null)));
        picture.getStyleClass().add("ghost");
        picture.setManaged(false);
        picture.setMouseTransparent(true);
        picture.setLayoutX(list.sceneToLocal(row.localToScene(row.getLayoutBounds())).getMinX());
        return picture;
    }

    private void follow(MouseEvent event) {
        pointerY = list.viewportYAt(event.getSceneX(), event.getSceneY());
        double lowest = Math.max(0.0, list.viewportHeight() - row.getHeight());
        ghost.setTranslateY(list.snapPositionY(
                list.viewportOffset() + Math.max(0.0, Math.min(pointerY - grabY, lowest))));
        updateIndex();
        if (scrollStep() == 0.0) {
            autoScroll.stop();
        } else {
            autoScroll.play();
        }
    }

    // A neighbor gives way when the pointer crosses its middle. By then it is on the other
    // side of the slot, so a pointer that stays there does not send it back.
    private void updateIndex() {
        double y = list.viewportTop() + Math.max(0.0, Math.min(pointerY, list.viewportHeight()));
        int target = index;
        while (target < list.getRowCount() - 1 && y > list.rowMiddle(target + 1)) {
            target++;
        }
        while (target > 0 && y < list.rowMiddle(target - 1)) {
            target--;
        }
        if (target != index) {
            index = target;
            list.showMoved(row, index);
        }
    }

    // ==================== Auto-scroll ====================

    // Runs before the layout of the frame, which it must not anticipate: the places of the
    // rows follow from their height.
    private void scrollOn() {
        // An animation stopped by another one can still run once in the same frame.
        if (phase != Phase.DRAGGING) {
            return;
        }
        if (list.scrollBy(scrollStep())) {
            updateIndex();
        } else {
            autoScroll.stop();
        }
    }

    // Faster the closer the pointer is to the edge, or beyond it.
    private double scrollStep() {
        double above = AUTO_SCROLL_EDGE - pointerY;
        double below = pointerY - (list.viewportHeight() - AUTO_SCROLL_EDGE);
        double depth = Math.max(above, below);
        if (depth <= 0.0) {
            return 0.0;
        }
        double step = Math.max(1.0, Math.min(1.0, depth / AUTO_SCROLL_EDGE) * AUTO_SCROLL_MAX_STEP);
        return above > below ? -step : step;
    }

    // ==================== End ====================

    private void drop() {
        phase = Phase.DROPPING;
        list.commitMove(row, index);
        // The application may have replaced the skin when the items changed.
        if (phase == Phase.DROPPING) {
            list.scrollToRow(index);
            settle();
        }
    }

    // The slot is where the items say. It can be out of view after a cancelled drag.
    private void settle() {
        autoScroll.stop();
        int place = list.indexOf(row);
        Duration duration = list.getGlideDuration();
        if (duration == null || !list.isRowInView(place)) {
            end();
            return;
        }
        phase = Phase.SETTLING;
        animateGhost(duration, 1.0, list.viewportOffset() + list.rowTop(place) - list.viewportTop());
        ghostAnimation.setOnFinished(event -> end());
    }

    private void animateGhost(Duration duration, double scale, Double y) {
        if (ghostAnimation != null) {
            ghostAnimation.stop();
        }
        ghostAnimation = new Timeline(new KeyFrame(duration,
                new KeyValue(ghost.scaleXProperty(), scale, Interpolator.EASE_BOTH),
                new KeyValue(ghost.scaleYProperty(), scale, Interpolator.EASE_BOTH)));
        if (y != null) {
            ghostAnimation.getKeyFrames().add(new KeyFrame(duration,
                    new KeyValue(ghost.translateYProperty(), y, Interpolator.EASE_BOTH)));
        }
        ghostAnimation.play();
    }

    private void end() {
        autoScroll.stop();
        if (ghostAnimation != null) {
            ghostAnimation.stop();
            ghostAnimation = null;
        }
        if (ghost != null) {
            list.getChildren().remove(ghost);
            ghost = null;
            row.pseudoClassStateChanged(DRAGGING_PSEUDO, false);
        }
        row = null;
        phase = Phase.IDLE;
    }
}
