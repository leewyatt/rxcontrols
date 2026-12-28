package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.event.RXDashboardEvent;
import io.github.leewyatt.rxcontrols.layout.RXDashboardLayout.Placement;
import io.github.leewyatt.rxcontrols.layout.RXDashboardPane.CollisionPolicy;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for dragging cards on an {@link RXDashboardPane}, driven by synthetic mouse and key events on an unshown
 * stage: the threshold, the card following the pointer, the preview and placeholder, committing with exactly one
 * event, the event's contents and what its handlers may do, cancelling (Esc, changes to the pane, leaving the scene)
 * with no event, the switches that stop a drag from starting, and the resize handles and grip.
 */
public class RXDashboardPaneGestureTest {

    private static final double EPSILON = 1e-6;
    private static final PseudoClass DRAGGING = PseudoClass.getPseudoClass("dragging");

    @BeforeAll
    public static void startToolkit() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        // Some tests show and hide a window; the toolkit must outlive it.
        Platform.setImplicitExit(false);
        // Creating a control installs Modena, which the default card style looks colors up in.
        fx(Label::new);
    }

    // ==================== Dragging ====================

    @Test
    public void aDraggedCardTurnsTranslucentAlsoAfterFadingIn() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardCard added = new RXDashboardCard("D", null, 3, 0, 1, 1);
            board.pane.addAnimated(added);
            board.layout();
            assertEquals(0.0, added.getOpacity(), EPSILON, "fading in");
            board.pane.setAnimated(false);
            board.pane.setAnimated(true);
            for (RXDashboardCard card : List.of(board.a, added)) {
                Point2D start = board.press(card, 5, 5);
                double x = card == added ? start.getX() - 100 : start.getX() + 100;
                board.drag(card, x, start.getY());
                card.applyCss();
                assertTrue(card.getOpacity() < 1.0, card.getCardId() + " translucent while dragged");
                board.release(card, x, start.getY());
                card.applyCss();
                assertEquals(1.0, card.getOpacity(), EPSILON, card.getCardId() + " opaque again");
            }
        });
    }

    @Test
    public void dragPushesNeighboursAndCommitsOnRelease() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            List<RXDashboardLayout> layouts = new ArrayList<>();
            board.pane.layoutProperty().addListener((obs, old, value) -> layouts.add(value));
            RXDashboardLayout before = board.pane.getLayout();

            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 3, start.getY());
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING), "below the threshold");
            board.drag(board.a, start.getX() + 100, start.getY());
            board.layout();
            assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
            assertEquals(100.0, board.a.getTranslateX(), EPSILON, "follows the pointer");
            assertEquals(0.0, board.a.getLayoutX(), EPSILON, "layout position stays at the start cells");
            assertTrue(board.placeholder().isVisible());
            assertEquals(100.0, board.placeholder().getLayoutX(), EPSILON);
            assertEquals(100.0, board.b.getLayoutY(), EPSILON, "B pushed in the preview");
            assertTrue(layouts.isEmpty(), "the preview stays private");
            assertEquals(before, board.pane.getLayout());

            board.release(board.a, start.getX() + 100, start.getY());
            board.layout();
            assertPlacement(board.a, 1, 0, 2, 1);
            assertPlacement(board.b, 2, 1, 1, 1);
            assertPlacement(board.c, 2, 2, 1, 1);
            assertEquals(1, events.size());
            RXDashboardEvent event = events.get(0);
            assertSame(board.a, event.getCard());
            assertSame(board.pane, event.getDashboard());
            assertEquals(before, event.getPreviousLayout());
            assertEquals(board.pane.getLayout(), event.getLayout());
            assertEquals(1, layouts.size());
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertFalse(board.placeholder().isVisible());
            assertEquals(0.0, board.a.getViewOrder(), EPSILON);
            assertEquals(100.0, board.a.getLayoutX(), EPSILON);
            assertEquals(100.0, board.a.getLayoutX() + board.a.getTranslateX(), 0.5,
                    "glides from where it was dropped");
        });
    }

    @Test
    public void draggingAwayAndBackCommitsNothing() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.layout();
            board.drag(board.a, start.getX() + 2, start.getY() + 1);
            board.layout();
            assertEquals(0.0, board.b.getLayoutY(), EPSILON, "B back in the preview");
            board.release(board.a, start.getX() + 2, start.getY() + 1);
            assertTrue(events.isEmpty());
            assertPlacement(board.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void escapeCancelsWithoutAnEvent() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            RXDashboardLayout before = board.pane.getLayout();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.layout();
            board.pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false,
                    false));
            board.layout();
            assertEquals(before, board.pane.getLayout());
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertFalse(board.placeholder().isVisible());
            assertEquals(0.0, board.a.getLayoutX(), EPSILON);
            assertEquals(100.0, board.a.getLayoutX() + board.a.getTranslateX(), 0.5,
                    "glides back from where it showed");
            board.release(board.a, start.getX() + 100, start.getY());
            assertTrue(events.isEmpty());
            assertEquals(before, board.pane.getLayout());
        });
    }

    @Test
    public void blockAndLockKeepThePreviewOnTheLastAcceptedCells() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.pane.setCollisionPolicy(CollisionPolicy.BLOCK);
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX(), start.getY() + 200);
            board.drag(board.a, start.getX() + 100, start.getY() + 200);
            board.layout();
            assertEquals(new Placement(1, 2, 2, 1), board.candidate());
            board.drag(board.a, start.getX() + 100, start.getY() + 100);
            board.layout();
            assertEquals(new Placement(1, 2, 2, 1), board.candidate(), "C is in the way");
            board.release(board.a, start.getX() + 100, start.getY() + 100);
            assertPlacement(board.a, 1, 2, 2, 1);
            assertPlacement(board.c, 2, 1, 1, 1);

            Board locked = new Board();
            locked.b.setLocked(true);
            Point2D from = locked.press(locked.a, 5, 5);
            locked.drag(locked.a, from.getX() + 100, from.getY());
            locked.release(locked.a, from.getX() + 100, from.getY());
            assertPlacement(locked.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void lockedDisabledOrReadOnlyCardsDoNotDrag() throws Exception {
        fx(() -> {
            Board locked = new Board();
            locked.a.setLocked(true);
            assertNoDrag(locked);
            Board fixed = new Board();
            fixed.a.setDragEnabled(false);
            assertNoDrag(fixed);
            Board readOnly = new Board();
            readOnly.pane.setEditable(false);
            assertNoDrag(readOnly);
            Board secondary = new Board();
            Point2D start = secondary.local(secondary.a, 5, 5);
            secondary.fire(secondary.a, MouseEvent.MOUSE_PRESSED, start, MouseButton.SECONDARY);
            secondary.fire(secondary.a, MouseEvent.MOUSE_DRAGGED, start.add(100, 0), MouseButton.SECONDARY);
            assertFalse(secondary.a.getPseudoClassStates().contains(DRAGGING));
        });
    }

    @Test
    public void contentThatConsumesThePressAndDragHandlesDecideWhereADragStarts() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region consuming = new Region();
            consuming.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
            board.a.setContent(consuming);
            board.layout();
            Point2D start = board.press(consuming, 10, 10);
            board.drag(consuming, start.getX() + 100, start.getY());
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(consuming, start.getX() + 100, start.getY());

            Board handled = new Board();
            Region title = new Region();
            Region body = new Region();
            title.setPrefHeight(20);
            StackPane content = new StackPane(body, title);
            handled.a.setContent(content);
            handled.a.setDragHandle(title);
            handled.layout();
            Point2D onBody = handled.press(body, 10, 10);
            handled.drag(body, onBody.getX() + 100, onBody.getY());
            assertFalse(handled.a.getPseudoClassStates().contains(DRAGGING));
            handled.release(body, onBody.getX() + 100, onBody.getY());
            Point2D onTitle = handled.press(title, 5, 5);
            handled.drag(title, onTitle.getX() + 100, onTitle.getY());
            assertTrue(handled.a.getPseudoClassStates().contains(DRAGGING));
        });
    }

    @Test
    public void thePaneIsAsTallAsThePreviewNeeds() throws Exception {
        fx(() -> {
            Board board = new Board();
            double height = board.pane.prefHeight(-1);
            Point2D start = board.press(board.c, 5, 5);
            board.drag(board.c, start.getX(), start.getY() + 30);
            board.layout();
            assertEquals(new Placement(2, 1, 1, 1), board.candidate());
            assertEquals(height, board.pane.prefHeight(-1), EPSILON, "C has not left its row");
            board.drag(board.c, start.getX(), start.getY() + 100);
            board.layout();
            assertEquals(new Placement(2, 2, 1, 1), board.candidate());
            assertEquals(height + 100.0, board.pane.prefHeight(-1), EPSILON, "C would land a row lower");
            board.release(board.c, start.getX(), start.getY() + 100);
            assertEquals(height + 100.0, board.pane.prefHeight(-1), EPSILON);
        });
    }

    @Test
    public void thePaneSettlesAfterTheDropGlide() throws Exception {
        AtomicReference<Board> holder = new AtomicReference<>();
        fx(() -> {
            Board board = new Board();
            holder.set(board);
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 130, start.getY());
            board.layout();
            board.release(board.a, start.getX() + 130, start.getY());
            board.layout();
            assertPlacement(board.a, 1, 0, 2, 1);
            assertEquals(30.0, board.a.getTranslateX(), 0.5, "glides from where it was dropped");
        });
        Thread.sleep(600);
        fx(() -> {
            Board board = holder.get();
            for (RXDashboardCard card : List.of(board.a, board.b, board.c)) {
                assertEquals(0.0, card.getTranslateX(), EPSILON);
                assertEquals(0.0, card.getTranslateY(), EPSILON);
            }
            board.pane.layout();
            board.pane.layout();
            assertFalse(board.pane.isNeedsLayout());
            board.pane.layout();
            assertFalse(board.pane.isNeedsLayout());
        });
    }

    // ==================== Resizing ====================

    @Test
    public void theResizeGripLiesInTheCornerAndShowsOnResizableCardsUnderThePointer() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardCard card = board.a;
            Region grip = grip(card);
            Region corner = handle(card, "corner");
            assertFalse(grip.isManaged());
            assertTrue(grip.isMouseTransparent());
            assertTrue(card.getChildrenUnmodifiable().indexOf(grip) < card.getChildrenUnmodifiable().indexOf(corner),
                    "under the corner handle");
            assertEquals(card.getWidth(), grip.getLayoutX() + grip.getWidth(), EPSILON);
            assertEquals(card.getHeight(), grip.getLayoutY() + grip.getHeight(), EPSILON);
            assertTrue(grip.getWidth() > 0.0 && grip.getHeight() > 0.0);

            PseudoClass hover = PseudoClass.getPseudoClass("hover");
            assertEquals(0.0, gripOpacity(card, grip), EPSILON, "hidden until the pointer is over the card");
            card.pseudoClassStateChanged(hover, true);
            assertEquals(1.0, gripOpacity(card, grip), EPSILON, "shown under the pointer");
            card.pseudoClassStateChanged(DRAGGING, true);
            assertEquals(0.0, gripOpacity(card, grip), EPSILON, "hidden while dragged");
            card.pseudoClassStateChanged(DRAGGING, false);
            card.setLocked(true);
            assertEquals(0.0, gripOpacity(card, grip), EPSILON, "hidden on a locked card");
            card.setLocked(false);
            card.setResizeEnabled(false);
            assertEquals(0.0, gripOpacity(card, grip), EPSILON, "hidden on a card that cannot be resized");
            card.setResizeEnabled(true);
            card.pseudoClassStateChanged(hover, false);
            card.pseudoClassStateChanged(PseudoClass.getPseudoClass("resizing"), true);
            assertEquals(1.0, gripOpacity(card, grip), EPSILON, "shown while resized");
        });
    }

    @Test
    public void aNewSizeForTheGripOrAHandleLaysTheCardOutAgain() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region grip = grip(board.a);
            Region corner = handle(board.a, "corner");
            grip.setPrefSize(24.0, 24.0);
            board.layout();
            assertEquals(24.0, grip.getWidth(), EPSILON);
            assertEquals(board.a.getWidth(), grip.getLayoutX() + grip.getWidth(), EPSILON);
            corner.setPrefSize(24.0, 24.0);
            board.layout();
            assertEquals(24.0, corner.getWidth(), EPSILON, "no gap: the corner handle lies inside the card");
        });
    }

    @Test
    public void handlesLieInsideTheEdgesAndShowOnlyWhereResizingIsAllowed() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region right = handle(board.a, "right");
            Region bottom = handle(board.a, "bottom");
            Region corner = handle(board.a, "corner");
            // No gap: the handles keep their thickness inside the card, off the neighbours.
            assertTrue(right.isVisible());
            assertEquals(192.0, right.getLayoutX(), EPSILON);
            assertEquals(8.0, right.getWidth(), EPSILON);
            assertEquals(92.0, bottom.getLayoutY(), EPSILON);
            assertEquals(8.0, bottom.getHeight(), EPSILON);
            assertEquals(184.0, corner.getLayoutX(), EPSILON);
            assertEquals(16.0, corner.getWidth(), EPSILON);
            assertEquals(84.0, right.getHeight(), EPSILON);
            // Whatever the gap, they stay inside the card, the corner over the grip.
            for (double gap : new double[] {10.0, 2.0}) {
                board.pane.setHgap(gap);
                board.pane.setVgap(gap);
                board.layout();
                assertEquals(board.a.getWidth(), right.getLayoutX() + right.getWidth(), EPSILON);
                assertEquals(8.0, right.getWidth(), EPSILON);
                assertEquals(board.a.getHeight(), bottom.getLayoutY() + bottom.getHeight(), EPSILON);
                assertEquals(8.0, bottom.getHeight(), EPSILON);
                assertEquals(board.a.getWidth() - 16.0, corner.getLayoutX(), EPSILON);
                assertEquals(board.a.getHeight() - 16.0, corner.getLayoutY(), EPSILON);
                Region grip = grip(board.a);
                assertEquals(grip.getLayoutX(), corner.getLayoutX(), EPSILON);
                assertEquals(grip.getLayoutY(), corner.getLayoutY(), EPSILON);
            }
            board.pane.setHgap(0);
            board.pane.setVgap(0);
            board.layout();
            board.a.setResizeEnabled(false);
            board.layout();
            assertFalse(right.isVisible());
            board.a.setResizeEnabled(true);
            board.a.setLocked(true);
            board.layout();
            assertFalse(corner.isVisible());
            board.a.setLocked(false);
            board.pane.setEditable(false);
            board.layout();
            assertFalse(bottom.isVisible());
            assertFalse(handle(new RXDashboardCard(), "right").isVisible(), "no handles outside a pane");
        });
    }

    @Test
    public void widenFromTheRightEdgeLive() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Region right = handle(board.a, "right");
            Point2D start = board.press(right, 4, 40);
            board.drag(right, start.getX() + 70, start.getY());
            board.layout();
            board.a.applyCss();
            assertTrue(board.a.getOpacity() > 0.0 && board.a.getOpacity() < 1.0, "translucent while resizing");
            assertTrue(board.a.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
            assertEquals(270.0, board.a.getWidth(), EPSILON, "follows the pointer");
            assertEquals(100.0, board.a.getHeight(), EPSILON);
            assertEquals(new Placement(0, 0, 3, 1), board.candidate());
            assertEquals(100.0, board.b.getLayoutY(), EPSILON, "B pushed in the preview");
            board.release(right, start.getX() + 70, start.getY());
            board.layout();
            board.a.applyCss();
            assertEquals(1.0, board.a.getOpacity(), EPSILON, "opaque after release");
            assertPlacement(board.a, 0, 0, 3, 1);
            assertPlacement(board.b, 2, 1, 1, 1);
            assertPlacement(board.c, 2, 2, 1, 1);
            assertEquals(300.0, board.a.getWidth(), EPSILON, "snaps to its cells");
            assertEquals(1, events.size());
            assertFalse(board.a.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
        });
    }

    @Test
    public void growTheTrendChartFromTheCorner() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region corner = handle(board.a, "corner");
            Point2D start = board.press(corner, 12, 12);
            board.drag(corner, start.getX() + 100, start.getY() + 100);
            board.release(corner, start.getX() + 100, start.getY() + 100);
            assertPlacement(board.a, 0, 0, 3, 2);
            assertPlacement(board.b, 2, 2, 1, 1);
            assertPlacement(board.c, 2, 3, 1, 1);

            Region bottom = handle(board.c, "bottom");
            board.layout();
            Point2D from = board.press(bottom, 40, 4);
            board.drag(bottom, from.getX(), from.getY() + 160);
            board.release(bottom, from.getX(), from.getY() + 160);
            assertPlacement(board.c, 2, 3, 1, 3);
        });
    }

    @Test
    public void resizingStaysWithinSpanLimitsAndTheGrid() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.a.setMaxColumnSpan(2);
            board.a.setMinRowSpan(1);
            Region right = handle(board.a, "right");
            Point2D start = board.press(right, 4, 40);
            board.drag(right, start.getX() + 150, start.getY());
            board.layout();
            assertEquals(200.0, board.a.getWidth(), EPSILON);
            assertEquals(new Placement(0, 0, 2, 1), board.candidate());
            board.drag(right, start.getX() - 150, start.getY());
            board.layout();
            assertEquals(100.0, board.a.getWidth(), EPSILON, "never below one column");
            board.release(right, start.getX() - 150, start.getY());
            assertPlacement(board.a, 0, 0, 1, 1);

            Board wide = new Board();
            Region edge = handle(wide.c, "right");
            Point2D from = wide.press(edge, 4, 40);
            wide.drag(edge, from.getX() + 400, from.getY());
            wide.layout();
            assertEquals(200.0, wide.c.getWidth(), EPSILON, "stops at the grid's right edge");
            wide.release(edge, from.getX() + 400, from.getY());
            assertPlacement(wide.c, 2, 1, 2, 1);
        });
    }

    @Test
    public void resizingOntoALockedCardIsRejected() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.b.setLocked(true);
            List<RXDashboardEvent> events = board.events();
            Region right = handle(board.a, "right");
            Point2D start = board.press(right, 4, 40);
            board.drag(right, start.getX() + 100, start.getY());
            board.layout();
            assertEquals(new Placement(0, 0, 2, 1), board.candidate());
            board.release(right, start.getX() + 100, start.getY());
            assertPlacement(board.a, 0, 0, 2, 1);
            assertTrue(events.isEmpty());
        });
    }

    @Test
    public void withoutLiveResizeOnlyThePlaceholderFollows() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.pane.setLiveResize(false);
            Region right = handle(board.a, "right");
            Point2D start = board.press(right, 4, 40);
            board.drag(right, start.getX() + 100, start.getY());
            board.layout();
            assertEquals(200.0, board.a.getWidth(), EPSILON);
            assertEquals(300.0, board.placeholder().getWidth(), EPSILON);
            board.pane.setLiveResize(true);
            board.layout();
            assertEquals(300.0, board.a.getWidth(), EPSILON);
            board.release(right, start.getX() + 100, start.getY());
            assertPlacement(board.a, 0, 0, 3, 1);
        });
    }

    @Test
    public void escapeCancelsAResize() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Region corner = handle(board.a, "corner");
            Point2D start = board.press(corner, 12, 12);
            board.drag(corner, start.getX() + 100, start.getY() + 100);
            board.layout();
            board.a.applyCss();
            assertTrue(board.a.getOpacity() < 1.0, "translucent while resizing from the corner");
            board.pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false,
                    false));
            board.layout();
            board.a.applyCss();
            assertEquals(1.0, board.a.getOpacity(), EPSILON, "opaque after cancellation");
            assertEquals(200.0, board.a.getWidth(), EPSILON);
            assertEquals(100.0, board.a.getHeight(), EPSILON);
            board.release(corner, start.getX() + 100, start.getY() + 100);
            assertPlacement(board.a, 0, 0, 2, 1);
            assertPlacement(board.b, 2, 0, 1, 1);
            assertTrue(events.isEmpty());
        });
    }

    // ==================== Auto-scroll ====================

    @Test
    public void restingNearTheViewportEdgeScrollsUntilRelease() throws Exception {
        RXDashboardPane pane = new RXDashboardPane();
        RXDashboardCard top = new RXDashboardCard("top", null, 0, 0, 1, 1);
        ScrollPane scroller = new ScrollPane(pane);
        AtomicReference<Board> helperRef = new AtomicReference<>();
        AtomicReference<Point2D> pressed = new AtomicReference<>();
        fx(() -> {
            Board helper = new Board();
            helperRef.set(helper);
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.getCards().add(top);
            for (int row = 1; row < 8; row++) {
                pane.getCards().add(new RXDashboardCard("r" + row, null, 0, row, 1, 1));
            }
            scroller.setFitToWidth(true);
            Stage stage = new Stage();
            stage.setScene(new Scene(scroller, 400, 300));
            scroller.applyCss();
            scroller.layout();
            scroller.layout();
            Point2D start = helper.press(top, 50, 50);
            pressed.set(start);
            double bottom = scroller.localToScene(0, scroller.snappedTopInset()).getY()
                    + scroller.getViewportBounds().getHeight();
            helper.drag(top, start.getX() + 100, bottom - 4);
            assertEquals(0.0, scroller.getVvalue(), EPSILON, "scrolls on the next tick");
        });
        Thread.sleep(300);
        AtomicReference<Double> value = new AtomicReference<>();
        fx(() -> {
            assertTrue(scroller.getVvalue() > 0.0, "scrolled while the pointer rested");
            assertTrue(top.getPseudoClassStates().contains(DRAGGING));
            Point2D start = pressed.get();
            helperRef.get().release(top, start.getX() + 100, start.getY());
            value.set(scroller.getVvalue());
        });
        Thread.sleep(150);
        fx(() -> assertEquals(value.get(), scroller.getVvalue(), EPSILON, "stops with the gesture"));
    }

    @Test
    public void aResizeRestingAtTheBottomOfAScrollPaneSettles() throws Exception {
        fx(() -> {
            RXDashboardPane pane = new RXDashboardPane();
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            RXDashboardCard bottom = null;
            for (int row = 0; row < 8; row++) {
                bottom = new RXDashboardCard("r" + row, null, 0, row, 1, 1);
                pane.getCards().add(bottom);
            }
            ScrollPane scroller = new ScrollPane(pane);
            scroller.setFitToWidth(true);
            Stage stage = new Stage();
            stage.setScene(new Scene(scroller, 400, 300));
            scroller.applyCss();
            scroller.layout();
            scroller.layout();
            scroller.setVvalue(1.0);
            scroller.layout();
            scroller.layout();
            Board helper = new Board();
            Region handle = handle(bottom, "bottom");
            Point2D start = helper.press(handle, 40, handle.getHeight() / 2);
            helper.drag(handle, start.getX(), start.getY() + 8);
            helper.drag(handle, start.getX(), start.getY() + 190);
            // A scroll pane moves the pane through places in between while laying it out.
            for (int pass = 0; pass < 4; pass++) {
                scroller.layout();
            }
            for (int pass = 0; pass < 4; pass++) {
                scroller.layout();
                assertFalse(scroller.isNeedsLayout(), "pass " + pass);
                assertEquals(pane.prefHeight(-1), pane.getHeight(), EPSILON, "pass " + pass);
            }
            helper.release(handle, start.getX(), start.getY() + 190);
        });
    }

    @Test
    public void aWheelScrollUnderARestingDragGrowsThePaneOnceThePassIsOver() throws Exception {
        RXDashboardPane pane = new RXDashboardPane();
        ScrollPane scroller = new ScrollPane(pane);
        fx(() -> {
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.setAutoCompact(false);
            RXDashboardCard last = null;
            for (int row = 0; row < 12; row++) {
                last = new RXDashboardCard("r" + row, null, 0, row, 1, 1);
                pane.getCards().add(last);
            }
            scroller.setFitToWidth(true);
            Stage stage = new Stage();
            stage.setScene(new Scene(scroller, 400, 300));
            scroller.applyCss();
            scroller.layout();
            scroller.layout();
            scroller.setVvalue(1.0);
            scroller.layout();
            scroller.layout();
            Board helper = new Board();
            Point2D start = helper.press(last, 50, 50);
            helper.drag(last, start.getX() + 200, start.getY());
            for (int pass = 0; pass < 3; pass++) {
                scroller.layout();
            }
            // The pointer rests; the wheel moves the pane under it, over a row nearer the bottom.
            double scrollable = pane.getHeight() - scroller.getViewportBounds().getHeight();
            scroller.setVvalue(scroller.getVvalue() + 100.0 / scrollable);
            for (int pass = 0; pass < 4; pass++) {
                scroller.layout();
            }
        });
        // The preview worked out during the pass asks for the larger size once the pass is over.
        fx(() -> {
            for (int pass = 0; pass < 2; pass++) {
                scroller.layout();
            }
            assertEquals(pane.prefHeight(-1), pane.getHeight(), EPSILON);
        });
    }

    @Test
    public void aRestingResizeOfABottomAnchoredPaneSettlesAndCommitsWhatIsShown() throws Exception {
        fx(() -> {
            RXDashboardPane pane = new RXDashboardPane();
            pane.setAutoCompact(false);
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.setMaxHeight(Region.USE_PREF_SIZE);
            RXDashboardCard bottom = null;
            for (int row = 0; row < 4; row++) {
                bottom = new RXDashboardCard("r" + row, null, 0, row, 1, 1);
                pane.getCards().add(bottom);
            }
            // Keeps the pane's bottom edge in place: the pane moves up under the pointer as it grows.
            StackPane root = new StackPane(pane);
            root.setAlignment(Pos.BOTTOM_CENTER);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 400, 3000));
            root.applyCss();
            root.layout();
            root.layout();
            Board helper = new Board();
            Region handle = handle(bottom, "bottom");
            Point2D start = helper.press(handle, 40, handle.getHeight() / 2);
            helper.drag(handle, start.getX(), start.getY() + 8);
            root.layout();
            helper.drag(handle, start.getX(), start.getY() + 60);
            for (int pass = 0; pass < 4; pass++) {
                root.layout();
            }
            double height = pane.getHeight();
            Region placeholder = (Region) pane.getChildrenUnmodifiable().get(0);
            int shownRowSpan = (int) Math.round(placeholder.getHeight() / 100);
            for (int pass = 0; pass < 4; pass++) {
                root.layout();
                assertEquals(height, pane.getHeight(), EPSILON, "pass " + pass);
            }
            assertFalse(root.isNeedsLayout());
            helper.release(handle, start.getX(), start.getY() + 60);
            assertEquals(shownRowSpan, bottom.getRowSpan());
        });
    }

    @Test
    public void nudgesOverABottomAnchoredPaneDoNotCarryTheHeldCardAway() throws Exception {
        fx(() -> {
            for (boolean resize : new boolean[] {false, true}) {
                for (boolean borderPane : new boolean[] {false, true}) {
                    RXDashboardPane pane = new RXDashboardPane();
                    pane.setAutoCompact(false);
                    pane.setColumnCount(4);
                    pane.setRowHeight(100);
                    pane.setHgap(0);
                    pane.setVgap(0);
                    RXDashboardCard bottom = null;
                    for (int row = 0; row < 4; row++) {
                        bottom = new RXDashboardCard("r" + row, null, 0, row, 1, 1);
                        pane.getCards().add(bottom);
                    }
                    // Both keep the pane's bottom edge in place: the pane moves up under the pointer as it grows.
                    Region root;
                    if (borderPane) {
                        BorderPane border = new BorderPane();
                        border.setBottom(pane);
                        root = border;
                    } else {
                        pane.setMaxHeight(Region.USE_PREF_SIZE);
                        StackPane stack = new StackPane(pane);
                        stack.setAlignment(Pos.BOTTOM_CENTER);
                        root = stack;
                    }
                    Stage stage = new Stage();
                    stage.setScene(new Scene(root, 400, 3000));
                    root.applyCss();
                    root.layout();
                    root.layout();
                    Board helper = new Board();
                    Node target = resize ? handle(bottom, "bottom") : bottom;
                    Point2D start = resize ? helper.press(target, 40, ((Region) target).getHeight() / 2)
                            : helper.press(target, 50, 50);
                    helper.drag(target, start.getX(), start.getY() + 8);
                    root.layout();
                    root.layout();
                    helper.drag(target, start.getX(), start.getY() + 60);
                    root.layout();
                    root.layout();
                    for (int nudge = 1; nudge <= 5; nudge++) {
                        helper.drag(target, start.getX() + nudge % 2, start.getY() + 60);
                        root.layout();
                        root.layout();
                    }
                    helper.release(target, start.getX(), start.getY() + 60);
                    String parent = borderPane ? "BorderPane " : "StackPane ";
                    if (resize) {
                        assertPlacement(bottom, 0, 3, 1, 2);
                    } else {
                        assertEquals(4, bottom.getRow(), parent + "drag");
                    }
                }
            }
        });
    }

    @Test
    public void aDragOfAPressOnTheEmptyPaneLetsGoOfACardArmedEarlier() throws Exception {
        fx(() -> {
            Board board = new Board();
            boolean[] consume = {false};
            board.pane.getParent().addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                if (consume[0]) {
                    event.consume();
                }
            });
            List<RXDashboardEvent> events = board.events();
            // The release of this press goes to another window.
            board.press(board.a, 5, 5);
            consume[0] = true;
            Point2D empty = board.pane.localToScene(350, 250);
            board.fire(board.pane, MouseEvent.MOUSE_PRESSED, empty, MouseButton.PRIMARY);
            board.drag(board.pane, empty.getX() - 20, empty.getY() + 150);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(board.pane, empty.getX() - 20, empty.getY() + 150);
            assertPlacement(board.a, 0, 0, 2, 1);
            assertTrue(events.isEmpty());
        });
    }

    @Test
    public void aCardDraggedIntoFreeCellsGrowsThePaneOnlyWhereItWouldLand() throws Exception {
        fx(() -> {
            // Packing: dragged below its own cell, the card would rise back, so the pane keeps its height.
            RXDashboardPane pane = packedPane(new RXDashboardCard("A", null, 0, 0, 2, 1),
                    new RXDashboardCard("B", null, 2, 0, 1, 1));
            Board helper = new Board();
            RXDashboardCard b = pane.getCards().get(1);
            double height = pane.prefHeight(-1);
            Point2D start = helper.press(b, 50, 50);
            for (int dy = 5; dy <= 160; dy += 5) {
                helper.drag(b, start.getX(), start.getY() + dy);
                pane.layout();
            }
            assertTrue(b.getPseudoClassStates().contains(DRAGGING));
            assertEquals(height, pane.prefHeight(-1), EPSILON, "B rises back into its row");
            // Under A, the card cannot rise: the pane grows by the row it would land in, and by no more.
            for (int dx = -5; dx >= -200; dx -= 5) {
                helper.drag(b, start.getX() + dx, start.getY() + 160);
                pane.layout();
            }
            assertEquals(height + 100.0, pane.prefHeight(-1), EPSILON, "B would land under A");
            helper.release(b, start.getX() - 200, start.getY() + 160);
            assertPlacement(b, 0, 1, 1, 1);
            assertEquals(height + 100.0, pane.prefHeight(-1), EPSILON);
        });
    }

    @Test
    public void aCardDraggedOntoOthersTakesThePaneDownToTheCellsItPointsAt() throws Exception {
        fx(() -> {
            for (boolean packing : new boolean[] {false, true}) {
                assertDraggedOntoALockedCard(packing);
            }
        });
    }

    // With packing the drag goes through the stepwise path, without it through the direct one; both check the cells.
    private static void assertDraggedOntoALockedCard(boolean packing) {
        RXDashboardPane pane = new RXDashboardPane();
        pane.setAutoCompact(packing);
        pane.setColumnCount(4);
        pane.setRowHeight(100);
        pane.setHgap(0);
        pane.setVgap(0);
        RXDashboardCard tall = new RXDashboardCard("T", null, 0, 0, 1, 2);
        RXDashboardCard locked = new RXDashboardCard("L", null, 1, 1, 1, 1);
        locked.setLocked(true);
        pane.getCards().addAll(tall, locked);
        new Stage().setScene(new Scene(new StackPane(pane), 400, 600));
        pane.applyCss();
        pane.resize(400, 300);
        pane.layout();
        Board helper = new Board();
        double height = pane.prefHeight(-1);
        // Over the locked card the move is refused, but the pane reaches down to the cells pointed at, and gives
        // the rows back when the gesture ends.
        Point2D start = helper.press(tall, 50, 50);
        helper.drag(tall, start.getX() + 100, start.getY() + 100);
        assertEquals(height + 100.0, pane.prefHeight(-1), EPSILON, "T points at (1,1) to (1,2)");
        pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
        assertEquals(height, pane.prefHeight(-1), EPSILON, "cancelled");
        helper.release(tall, start.getX() + 100, start.getY() + 100);

        start = helper.press(tall, 50, 50);
        helper.drag(tall, start.getX() + 100, start.getY() + 100);
        assertEquals(height + 100.0, pane.prefHeight(-1), EPSILON, "T points at (1,1) to (1,2)");
        helper.drag(tall, start.getX() + 100, start.getY());
        assertEquals(height, pane.prefHeight(-1), EPSILON, "T points at (1,0) to (1,1)");
        // Over free cells only the preview counts.
        helper.drag(tall, start.getX() + 200, start.getY());
        assertEquals(height, pane.prefHeight(-1), EPSILON);
        helper.release(tall, start.getX() + 200, start.getY());
        assertPlacement(tall, 2, 0, 1, 2);
        assertEquals(height, pane.prefHeight(-1), EPSILON);
    }

    @Test
    public void aMoveAcceptedAfterAimingAtOtherCardsGivesTheRowsBack() throws Exception {
        fx(() -> {
            RXDashboardPane pane = new RXDashboardPane();
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.setAnimated(false);
            RXDashboardCard held = new RXDashboardCard("H", null, 1, 3, 2, 2);
            pane.getCards().addAll(new RXDashboardCard("P", null, 0, 0, 1, 1),
                    new RXDashboardCard("Q", null, 1, 0, 1, 1), new RXDashboardCard("R", null, 1, 1, 1, 2), held,
                    new RXDashboardCard("B", null, 2, 5, 2, 3));
            new Stage().setScene(new Scene(new StackPane(pane), 400, 2000));
            pane.applyCss();
            pane.resize(400, pane.prefHeight(-1));
            pane.layout();
            Board helper = new Board();
            Point2D start = helper.press(held, 20, 20);
            // A diagonal drag: first H points at cells covering B, then it rises to (2,0) and B packs under it.
            for (int step = 1; step <= 6; step++) {
                helper.drag(held, start.getX() + 9 * step, start.getY() + 15 * step);
                pane.resize(400, pane.prefHeight(-1));
                pane.layout();
            }
            Region placeholder = (Region) pane.getChildrenUnmodifiable().get(0);
            assertEquals(new Placement(2, 0, 2, 2), new Placement((int) Math.round(placeholder.getLayoutX() / 100),
                    (int) Math.round(placeholder.getLayoutY() / 100), 2, 2));
            assertEquals(500.0, pane.prefHeight(-1), EPSILON, "B ends on row 4: five rows, no more");
            helper.release(held, start.getX() + 54, start.getY() + 90);
        });
    }

    @Test
    public void resizingAddsNoRowsForTheCellsItPointsAt() throws Exception {
        fx(() -> {
            RXDashboardPane pane = new RXDashboardPane();
            pane.setAutoCompact(false);
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            RXDashboardCard top = new RXDashboardCard("T", null, 0, 0, 1, 1);
            RXDashboardCard locked = new RXDashboardCard("L", null, 0, 1, 1, 1);
            locked.setLocked(true);
            pane.getCards().addAll(top, locked);
            new Stage().setScene(new Scene(new StackPane(pane), 400, 600));
            pane.applyCss();
            pane.resize(400, 300);
            pane.layout();
            Board helper = new Board();
            double height = pane.prefHeight(-1);
            Region bottom = handle(top, "bottom");
            Point2D start = helper.press(bottom, 40, bottom.getHeight() / 2);
            helper.drag(bottom, start.getX(), start.getY() + 250);
            assertTrue(top.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
            assertEquals(height, pane.prefHeight(-1), EPSILON, "pulled over the locked card, refused");
            helper.release(bottom, start.getX(), start.getY() + 250);
            assertPlacement(top, 0, 0, 1, 1);
        });
    }

    // A 4-column pane that packs upward, with 100 px cells and no gaps, laid out in an unshown stage.
    private static RXDashboardPane packedPane(RXDashboardCard... cards) {
        RXDashboardPane pane = new RXDashboardPane();
        pane.setColumnCount(4);
        pane.setRowHeight(100);
        pane.setHgap(0);
        pane.setVgap(0);
        pane.getCards().addAll(cards);
        new Stage().setScene(new Scene(new StackPane(pane), 400, 600));
        pane.applyCss();
        pane.resize(400, 300);
        pane.layout();
        pane.layout();
        return pane;
    }

    // In both, the card's left edge ends at 148: column 1 on the grid the gesture started on, column 2 on the
    // narrower grid the scroll bar leaves. Column 1 pushes a card into a fourth row, which brings the bar up.
    @Test
    public void aScrollBarThePreviewBringsUpDoesNotMoveThePointerToAnotherColumn() throws Exception {
        fx(() -> {
            RXDashboardCard held = new RXDashboardCard("H", null, 0, 0, 1, 1);
            ScrollPane scroller = flipBoard(false, held, new RXDashboardCard("C1", null, 1, 0, 1, 1),
                    new RXDashboardCard("C2", null, 1, 1, 1, 1), new RXDashboardCard("B", null, 1, 2, 1, 1),
                    new RXDashboardCard("D", null, 2, 1, 1, 2), new RXDashboardCard("E", null, 3, 0, 1, 3));
            Board helper = new Board();
            helper.press(held, 20, 20);
            Point2D origin = scroller.getContent().localToScene(0, 0);
            for (double left = 10; left <= 148; left += 10) {
                dragTo(helper, held, scroller, origin.add(Math.min(left, 148) + 20, 20));
            }
            assertSteadyWhileJittering(helper, held, scroller, origin.add(168, 20));
        });
    }

    @Test
    public void aScrollBarThePreviewBringsUpDoesNotMoveThePointerToAnotherColumnWhilePacking() throws Exception {
        fx(() -> {
            RXDashboardCard held = new RXDashboardCard("H", null, 0, 0, 1, 2);
            ScrollPane scroller = flipBoard(true, held, new RXDashboardCard("C1", null, 1, 0, 1, 1),
                    new RXDashboardCard("C2", null, 1, 1, 1, 1), new RXDashboardCard("B", null, 1, 2, 1, 1),
                    new RXDashboardCard("D", null, 2, 0, 1, 1), new RXDashboardCard("E", null, 3, 0, 1, 3));
            Board helper = new Board();
            helper.press(held, 20, 20);
            Point2D origin = scroller.getContent().localToScene(0, 0);
            // Over to column 2, down to row 2, then left a pixel at a time.
            for (double left = 10; left <= 210; left += 10) {
                dragTo(helper, held, scroller, origin.add(left + 20, 20));
            }
            for (double top = 10; top <= 200; top += 10) {
                dragTo(helper, held, scroller, origin.add(230, top + 20));
            }
            for (double left = 209; left >= 148; left -= 1) {
                dragTo(helper, held, scroller, origin.add(left + 20, 220));
            }
            assertSteadyWhileJittering(helper, held, scroller, origin.add(168, 220));
        });
    }

    @Test
    public void onceTheScrollBarStaysTheCellsFollowTheColumnsShown() throws Exception {
        fx(() -> {
            RXDashboardCard held = new RXDashboardCard("H", null, 0, 0, 1, 2);
            RXDashboardCard last = new RXDashboardCard("E", null, 3, 0, 1, 2);
            ScrollPane scroller = flipBoard(false, held, last, new RXDashboardCard("C", null, 1, 2, 1, 1));
            Board helper = new Board();
            helper.press(held, 20, 20);
            Point2D origin = scroller.getContent().localToScene(0, 0);
            // Down to row 2: four rows bring the scroll bar up, and they stay while the card moves along the row.
            for (double top = 10; top <= 200; top += 10) {
                dragTo(helper, held, scroller, origin.add(20, top + 20));
            }
            assertTrue(verticalBar(scroller).isVisible());
            for (double left = 5; left <= 245; left += 5) {
                dragTo(helper, held, scroller, origin.add(left + 20, 220));
            }
            assertTrue(verticalBar(scroller).isVisible());
            // At 245 the card is nearer column 3 on the narrower grid shown, column 2 on the one it started on.
            Region placeholder = (Region) ((RXDashboardPane) scroller.getContent()).getChildrenUnmodifiable().get(0);
            assertEquals(last.getLayoutX(), placeholder.getLayoutX(), EPSILON);
            helper.release(held, origin.getX() + 265, origin.getY() + 220);
            assertPlacement(held, 3, 2, 1, 2);
        });
    }

    @Test
    public void aRowHeightChangedDuringADragIsTakenAtTheNextMove() throws Exception {
        fx(() -> {
            Board board = new Board();
            Point2D start = board.press(board.c, 5, 5);
            // The card's top at y 361: row 4 at 100 px rows, row 7 at 50 px rows.
            for (double dy = 10; dy <= 261; dy += 10) {
                board.drag(board.c, start.getX(), start.getY() + Math.min(dy, 261));
                board.layout();
            }
            board.drag(board.c, start.getX(), start.getY() + 261);
            board.layout();
            board.pane.setRowHeight(50);
            board.layout();
            board.drag(board.c, start.getX() + 1, start.getY() + 261);
            board.layout();
            assertEquals(350.0, board.placeholder().getLayoutY(), EPSILON, "row 7 at 50 px rows");
            board.release(board.c, start.getX() + 1, start.getY() + 261);
            assertPlacement(board.c, 2, 7, 1, 1);
        });
    }

    @Test
    public void jitterAcrossAColumnOrRowEdgeNearTheBandKeepsTheColumn() throws Exception {
        fx(() -> {
            // Across the column edge of the wider grid (150): the scroll bar and the column stay.
            assertColumnSteadyWhileJittering(directFlipBoard(), 149.5, 0.0, 150.5, 0.0, true);
            // Across a row edge in the band, directly: the row follows the pointer, the column stays.
            assertColumnSteadyWhileJittering(directFlipBoard(), 148.0, 49.0, 148.0, 51.0, false);
        });
    }

    @Test
    public void jitterAcrossARowEdgeInTheBandKeepsTheColumnWhilePacking() throws Exception {
        fx(() -> {
            RXDashboardCard held = new RXDashboardCard("H", null, 0, 0, 1, 2);
            ScrollPane scroller = flipBoard(true, held, new RXDashboardCard("C1", null, 1, 0, 1, 1),
                    new RXDashboardCard("C2", null, 1, 1, 1, 1), new RXDashboardCard("B", null, 1, 2, 1, 1),
                    new RXDashboardCard("D", null, 2, 0, 1, 1), new RXDashboardCard("E", null, 3, 0, 1, 3));
            Board helper = new Board();
            helper.press(held, 20, 20);
            Point2D origin = scroller.getContent().localToScene(0, 0);
            for (double left = 10; left <= 210; left += 10) {
                dragTo(helper, held, scroller, origin.add(left + 20, 20));
            }
            for (double top = 10; top <= 200; top += 10) {
                dragTo(helper, held, scroller, origin.add(230, top + 20));
            }
            for (double left = 209; left >= 148; left -= 1) {
                dragTo(helper, held, scroller, origin.add(left + 20, 220));
            }
            for (double top = 199; top >= 149; top -= 1) {
                dragTo(helper, held, scroller, origin.add(168, top + 20));
            }
            assertColumnSteady(helper, held, scroller, origin.add(168, 169), origin.add(168, 171), false);
        });
    }

    @Test
    public void afterTheScrollBarCameAndWentTheCellsFollowTheColumnsShownPastThatEdge() throws Exception {
        fx(() -> {
            RXDashboardCard held = new RXDashboardCard("H", null, 0, 0, 1, 1);
            RXDashboardCard last = new RXDashboardCard("E", null, 3, 0, 1, 3);
            ScrollPane scroller = flipBoard(false, held, last, new RXDashboardCard("R1", null, 1, 2, 1, 1),
                    new RXDashboardCard("R2", null, 2, 2, 1, 1));
            Board helper = new Board();
            helper.press(held, 20, 20);
            Point2D origin = scroller.getContent().localToScene(0, 0);
            for (double left = 10; left <= 100; left += 10) {
                dragTo(helper, held, scroller, origin.add(left + 20, 20));
            }
            // Down onto R1 (the bar comes up), up to the free row 1 (it goes), down again (it comes back).
            for (double top = 10; top <= 200; top += 10) {
                dragTo(helper, held, scroller, origin.add(120, top + 20));
            }
            assertTrue(verticalBar(scroller).isVisible());
            for (double top = 190; top >= 100; top -= 10) {
                dragTo(helper, held, scroller, origin.add(120, top + 20));
            }
            assertFalse(verticalBar(scroller).isVisible());
            for (double top = 110; top <= 200; top += 10) {
                dragTo(helper, held, scroller, origin.add(120, top + 20));
            }
            // Along row 2 with the bar up: past the edge between columns 1 and 2, the cells follow the columns shown,
            // so at 245 the card is over column 3 of the narrower grid, not column 2 of the wider one.
            for (double left = 101; left <= 245; left += 1) {
                dragTo(helper, held, scroller, origin.add(left + 20, 220));
            }
            assertTrue(verticalBar(scroller).isVisible());
            Region placeholder = (Region) ((RXDashboardPane) scroller.getContent()).getChildrenUnmodifiable().get(0);
            assertEquals(last.getLayoutX(), placeholder.getLayoutX(), EPSILON);
            helper.release(held, origin.getX() + 265, origin.getY() + 220);
        });
    }

    // The board of aScrollBarThePreviewBringsUpDoesNotMoveThePointerToAnotherColumn, held card pressed.
    private static ScrollPane directFlipBoard() {
        RXDashboardCard held = new RXDashboardCard("H", null, 0, 0, 1, 1);
        return flipBoard(false, held, new RXDashboardCard("C1", null, 1, 0, 1, 1),
                new RXDashboardCard("C2", null, 1, 1, 1, 1), new RXDashboardCard("B", null, 1, 2, 1, 1),
                new RXDashboardCard("D", null, 2, 1, 1, 2), new RXDashboardCard("E", null, 3, 0, 1, 3));
    }

    // Drags the held card's left edge along row 0 to (left, top) of the first point, then jitters between the two.
    private static void assertColumnSteadyWhileJittering(ScrollPane scroller, double leftA, double topA, double leftB,
                                                         double topB, boolean barSteady) {
        RXDashboardPane pane = (RXDashboardPane) scroller.getContent();
        RXDashboardCard held = pane.getCards().get(0);
        Board helper = new Board();
        helper.press(held, 20, 20);
        Point2D origin = pane.localToScene(0, 0);
        for (double left = 10; left < leftA; left += 10) {
            dragTo(helper, held, scroller, origin.add(left + 20, 20));
        }
        assertColumnSteady(helper, held, scroller, origin.add(leftA + 20, topA + 20), origin.add(leftB + 20, topB + 20),
                barSteady);
    }

    // After two moves to settle, the column the placeholder shows on the grid shown stays while the pointer jitters
    // between the two points.
    private static void assertColumnSteady(Board helper, RXDashboardCard held, ScrollPane scroller, Point2D a,
                                           Point2D b, boolean barSteady) {
        RXDashboardPane pane = (RXDashboardPane) scroller.getContent();
        Region placeholder = (Region) pane.getChildrenUnmodifiable().get(0);
        dragTo(helper, held, scroller, a);
        dragTo(helper, held, scroller, b);
        dragTo(helper, held, scroller, a);
        int column = pane.grid().nearestColumn(placeholder.getLayoutX(), 1);
        boolean bar = verticalBar(scroller).isVisible();
        for (int jitter = 1; jitter <= 10; jitter++) {
            dragTo(helper, held, scroller, jitter % 2 == 0 ? a : b);
            assertEquals(column, pane.grid().nearestColumn(placeholder.getLayoutX(), 1), "move " + jitter);
            if (barSteady) {
                assertEquals(bar, verticalBar(scroller).isVisible(), "move " + jitter);
            }
        }
        helper.release(held, a.getX(), a.getY());
    }

    // Three rows in a fit-to-width scroll pane with less than a row to spare: a fourth row brings up the vertical
    // scroll bar, which narrows the 100 px columns to about 96.
    private static ScrollPane flipBoard(boolean packing, RXDashboardCard... cards) {
        RXDashboardPane pane = new RXDashboardPane();
        pane.setAutoCompact(packing);
        pane.setAnimated(false);
        pane.setColumnCount(4);
        pane.setRowHeight(100);
        pane.setHgap(0);
        pane.setVgap(0);
        pane.getCards().addAll(cards);
        ScrollPane scroller = new ScrollPane(pane);
        scroller.setFitToWidth(true);
        new Stage().setScene(new Scene(scroller, 402, 340));
        scroller.applyCss();
        scroller.layout();
        scroller.layout();
        assertFalse(verticalBar(scroller).isVisible());
        return scroller;
    }

    private static void assertSteadyWhileJittering(Board helper, RXDashboardCard held, ScrollPane scroller,
                                                   Point2D at) {
        dragTo(helper, held, scroller, at);
        RXDashboardPane pane = (RXDashboardPane) scroller.getContent();
        Region placeholder = (Region) pane.getChildrenUnmodifiable().get(0);
        boolean bar = verticalBar(scroller).isVisible();
        double landing = placeholder.getLayoutX();
        for (int jitter = 1; jitter <= 10; jitter++) {
            dragTo(helper, held, scroller, at.add((jitter % 2) * 0.5, 0));
            assertEquals(bar, verticalBar(scroller).isVisible(), "move " + jitter);
            assertEquals(landing, placeholder.getLayoutX(), EPSILON, "move " + jitter);
        }
        helper.release(held, at.getX(), at.getY());
    }

    private static void dragTo(Board helper, RXDashboardCard held, ScrollPane scroller, Point2D at) {
        helper.drag(held, at.getX(), at.getY());
        scroller.layout();
        scroller.layout();
    }

    private static ScrollBar verticalBar(ScrollPane scroller) {
        for (Node node : scroller.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        throw new AssertionError("no vertical scroll bar");
    }

    @Test
    public void autoScrollStartsSlowlyAndBuildsUpToFullSpeed() throws Exception {
        // The default full speed: 22 px every 16 ms tick, deep in the band.
        final double fullSpeed = 22.0 / 0.016;
        RXDashboardPane pane = new RXDashboardPane();
        ScrollPane scroller = new ScrollPane(pane);
        RXDashboardCard top = new RXDashboardCard("top", null, 0, 0, 1, 1);
        AtomicReference<Point2D> resting = new AtomicReference<>();
        AtomicReference<Board> helperRef = new AtomicReference<>();
        AtomicReference<Double> startedAt = new AtomicReference<>();
        AtomicReference<Long> startTime = new AtomicReference<>();
        fx(() -> {
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.setAutoCompact(false);
            pane.getCards().add(top);
            for (int row = 1; row < 40; row++) {
                pane.getCards().add(new RXDashboardCard("r" + row, null, 0, row, 1, 1));
            }
            scroller.setFitToWidth(true);
            Stage stage = new Stage();
            stage.setScene(new Scene(scroller, 400, 300));
            scroller.applyCss();
            scroller.layout();
            scroller.layout();
            Board helper = new Board();
            helperRef.set(helper);
            Point2D start = helper.press(top, 50, 50);
            double bottom = scroller.localToScene(0, scroller.snappedTopInset()).getY()
                    + scroller.getViewportBounds().getHeight();
            // Past the viewport's bottom edge: as deep in the band as it gets.
            Point2D rest = new Point2D(start.getX() + 100, bottom + 10);
            resting.set(rest);
            helper.drag(top, start.getX() + 100, start.getY());
            helper.drag(top, rest.getX(), rest.getY());
            startedAt.set(scrolledPixels(scroller));
            startTime.set(System.nanoTime());
        });
        Thread.sleep(150);
        fx(() -> {
            double seconds = (System.nanoTime() - startTime.get()) / 1.0e9;
            double scrolled = scrolledPixels(scroller) - startedAt.get();
            assertTrue(scrolled > 0.0, "scrolls at once");
            assertTrue(scrolled < 0.5 * fullSpeed * seconds,
                    "starts slowly: " + scrolled + " px in " + seconds + " s");
        });
        Thread.sleep(700);
        fx(() -> {
            double before = scrolledPixels(scroller);
            startTime.set(System.nanoTime());
            startedAt.set(before);
        });
        Thread.sleep(200);
        fx(() -> {
            double seconds = (System.nanoTime() - startTime.get()) / 1.0e9;
            double scrolled = scrolledPixels(scroller) - startedAt.get();
            assertTrue(scrolled > 0.5 * fullSpeed * seconds,
                    "at full speed later: " + scrolled + " px in " + seconds + " s");
            helperRef.get().release(top, resting.get().getX(), resting.get().getY());
        });
    }

    @Test
    public void theAutoScrollBandsSitAtTheEdgesOfAScaledViewport() throws Exception {
        RXDashboardPane pane = new RXDashboardPane();
        ScrollPane scroller = new ScrollPane(pane);
        RXDashboardCard top = new RXDashboardCard("top", null, 0, 0, 1, 1);
        AtomicReference<Board> helperRef = new AtomicReference<>();
        AtomicReference<Point2D> bandRef = new AtomicReference<>();
        AtomicReference<Double> scrolledRef = new AtomicReference<>();
        fx(() -> {
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setAutoCompact(false);
            pane.getCards().add(top);
            for (int row = 1; row < 40; row++) {
                pane.getCards().add(new RXDashboardCard("r" + row, null, 0, row, 1, 1));
            }
            scroller.setFitToWidth(true);
            StackPane zoom = new StackPane(scroller);
            zoom.setPrefSize(400, 300);
            zoom.getTransforms().add(new Scale(1.5, 1.5));
            Stage stage = new Stage();
            stage.setScene(new Scene(new Pane(zoom), 600, 450));
            zoom.applyCss();
            zoom.getParent().layout();
            zoom.layout();
            Board helper = new Board();
            helperRef.set(helper);
            Point2D start = helper.press(top, 50, 50);
            double viewportTop = scroller.localToScene(0, scroller.snappedTopInset()).getY();
            double viewportBottom = scroller.localToScene(0, scroller.snappedTopInset()
                    + scroller.getViewportBounds().getHeight()).getY();
            // Two thirds of the way down the viewport as drawn: clear of the band at its bottom edge.
            double clear = viewportTop + (viewportBottom - viewportTop) * 2.0 / 3.0;
            bandRef.set(new Point2D(start.getX() + 100, viewportBottom - 5));
            helper.drag(top, start.getX() + 100, start.getY());
            helper.drag(top, start.getX() + 100, clear);
            scrolledRef.set(scrolledPixels(scroller));
        });
        Thread.sleep(150);
        fx(() -> {
            assertEquals(scrolledRef.get(), scrolledPixels(scroller), "no scrolling clear of the bands");
            helperRef.get().drag(top, bandRef.get().getX(), bandRef.get().getY());
        });
        Thread.sleep(150);
        fx(() -> {
            assertTrue(scrolledPixels(scroller) > scrolledRef.get(), "scrolls in the band at the drawn bottom edge");
            helperRef.get().release(top, bandRef.get().getX(), bandRef.get().getY());
        });
    }

    private static double scrolledPixels(ScrollPane scroller) {
        double scrollable = scroller.getContent().getLayoutBounds().getHeight()
                - scroller.getViewportBounds().getHeight();
        return scroller.getVvalue() * scrollable;
    }

    @Test
    public void autoScrollCarriesTheHeldCardBelowTheLastRow() throws Exception {
        RXDashboardPane pane = new RXDashboardPane();
        ScrollPane scroller = new ScrollPane(pane);
        RXDashboardCard held = new RXDashboardCard("held", null, 2, 8, 1, 1);
        AtomicReference<Point2D> resting = new AtomicReference<>();
        AtomicReference<Board> helperRef = new AtomicReference<>();
        fx(() -> {
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.setAutoCompact(false);
            for (int row = 0; row < 12; row++) {
                pane.getCards().add(new RXDashboardCard("r" + row, null, 0, row, 1, 1));
            }
            pane.getCards().add(held);
            scroller.setFitToWidth(true);
            Stage stage = new Stage();
            stage.setScene(new Scene(scroller, 400, 700));
            scroller.applyCss();
            scroller.layout();
            scroller.layout();
            scroller.setVvalue(0.7);
            scroller.layout();
            scroller.layout();
            Board helper = new Board();
            helperRef.set(helper);
            Point2D start = helper.press(held, 50, 50);
            double bottom = scroller.localToScene(0, scroller.snappedTopInset()).getY()
                    + scroller.getViewportBounds().getHeight();
            // Past the viewport's bottom edge: the card goes on below the last row once it is half a row past it.
            Point2D rest = new Point2D(start.getX(), bottom + 40);
            resting.set(rest);
            helper.drag(held, start.getX(), start.getY() + 10);
            helper.drag(held, rest.getX(), rest.getY());
            scroller.layout();
        });
        // The pointer rests past the bottom edge; the scroll pane scrolls and lays out as pulses would.
        for (int tick = 0; tick < 40; tick++) {
            Thread.sleep(40);
            fx(scroller::layout);
        }
        fx(() -> {
            // Exactly: rounding as the scroll pane places the growing pane again must not creep into the grab.
            Point2D inCard = held.sceneToLocal(resting.get());
            assertEquals(50.0, inCard.getX(), 0.5, "the card stays under the pointer");
            assertEquals(50.0, inCard.getY(), 0.5, "the card stays under the pointer");
            Region placeholder = (Region) pane.getChildrenUnmodifiable().get(0);
            assertTrue(placeholder.getLayoutY() / 100 >= 12, "below the last row: " + placeholder.getLayoutY());
            helperRef.get().release(held, resting.get().getX(), resting.get().getY());
        });
    }

    // ==================== Robustness ====================

    @Test
    public void contentThatConsumesTheReleaseCannotStrandAGesture() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region content = new Region();
            int[] clicks = {0};
            content.addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
            content.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> clicks[0]++);
            board.a.setContent(content);
            board.layout();
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(content, 10, 10);
            board.drag(content, start.getX() + 100, start.getY());
            board.release(content, start.getX() + 100, start.getY());
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertEquals(1, events.size());
            assertPlacement(board.a, 1, 0, 2, 1);
            board.fire(content, MouseEvent.MOUSE_CLICKED, new Point2D(start.getX() + 100, start.getY()),
                    MouseButton.PRIMARY);
            assertEquals(0, clicks[0], "the click that ends a drag is not the content's");
            Point2D again = board.press(content, 10, 10);
            board.release(content, again.getX(), again.getY());
            board.fire(content, MouseEvent.MOUSE_CLICKED, again, MouseButton.PRIMARY);
            assertEquals(1, clicks[0], "a plain click still is");
        });
    }

    @Test
    public void aCancelledDragDoesNotClickTheContentEither() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region content = new Region();
            int[] clicks = {0};
            content.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> clicks[0]++);
            board.a.setContent(content);
            board.layout();
            Point2D start = board.press(content, 10, 10);
            board.drag(content, start.getX() + 20, start.getY());
            board.pane.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false,
                    false));
            board.release(content, start.getX() + 20, start.getY());
            board.fire(content, MouseEvent.MOUSE_CLICKED, start, MouseButton.PRIMARY);
            assertEquals(0, clicks[0]);
        });
    }

    @Test
    public void anotherButtonDuringADragDoesNotLetTheClickThrough() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region content = new Region();
            List<MouseButton> clicks = new ArrayList<>();
            content.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> clicks.add(event.getButton()));
            board.a.setContent(content);
            board.layout();
            Point2D start = board.press(content, 10, 10);
            board.drag(content, start.getX() + 100, start.getY());
            board.fire(content, MouseEvent.MOUSE_PRESSED, start.add(100, 0), MouseButton.SECONDARY);
            board.fire(content, MouseEvent.MOUSE_RELEASED, start.add(100, 0), MouseButton.SECONDARY);
            board.fire(content, MouseEvent.MOUSE_CLICKED, start.add(100, 0), MouseButton.SECONDARY);
            board.release(content, start.getX() + 100, start.getY());
            board.fire(content, MouseEvent.MOUSE_CLICKED, start.add(100, 0), MouseButton.PRIMARY);
            assertPlacement(board.a, 1, 0, 2, 1);
            assertEquals(List.of(MouseButton.SECONDARY), clicks);
        });
    }

    @Test
    public void aGestureEndedFromItsOwnLayoutPassThrowsNothing() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.a.layoutYProperty().addListener((obs, old, value) -> board.a.setLocked(true));
            Point2D start = board.press(board.c, 5, 5);
            board.drag(board.c, start.getX() - 200, start.getY() - 100);
            board.layout();
            board.layout();
            assertFalse(board.c.getPseudoClassStates().contains(DRAGGING));

            Board resizing = new Board();
            Region right = handle(resizing.a, "right");
            resizing.a.widthProperty().addListener((obs, old, value) -> resizing.a.setLocked(true));
            Point2D from = resizing.press(right, 4, 40);
            resizing.drag(right, from.getX() + 60, from.getY());
            resizing.layout();
            resizing.layout();
            assertFalse(resizing.a.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
        });
    }

    @Test
    public void aGestureEndedWhileItsCardIsPlacedThrowsNothing() throws Exception {
        fx(() -> {
            // The pane narrows during each gesture, so its card is placed again; a listener on the card ends it.
            Board moved = new Board();
            moved.c.layoutXProperty().addListener((obs, old, value) -> moved.c.setLocked(true));
            Point2D start = moved.press(moved.c, 5, 5);
            moved.drag(moved.c, start.getX() - 150, start.getY() + 10);
            moved.pane.resize(300, moved.pane.getHeight());
            moved.pane.layout();
            assertFalse(moved.c.getPseudoClassStates().contains(DRAGGING));

            Board translated = new Board();
            start = translated.press(translated.c, 5, 5);
            translated.drag(translated.c, start.getX() - 150, start.getY() + 10);
            translated.c.translateXProperty().addListener((obs, old, value) -> translated.c.setLocked(true));
            translated.pane.resize(300, translated.pane.getHeight());
            translated.pane.layout();
            assertFalse(translated.c.getPseudoClassStates().contains(DRAGGING));

            Board resized = new Board();
            Region right = handle(resized.b, "right");
            resized.b.layoutXProperty().addListener((obs, old, value) -> resized.b.setLocked(true));
            start = resized.press(right, 4, 40);
            resized.drag(right, start.getX() + 60, start.getY());
            resized.pane.resize(300, resized.pane.getHeight());
            resized.pane.layout();
            assertFalse(resized.b.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
        });
    }

    @Test
    public void aGestureEndedByItsOwnCardsChangesThrowsNothing() throws Exception {
        fx(() -> {
            // Ended while following the pointer.
            Board followed = new Board();
            followed.c.translateXProperty().addListener((obs, old, value) -> followed.c.setLocked(true));
            Point2D start = followed.press(followed.c, 5, 5);
            followed.drag(followed.c, start.getX() - 150, start.getY() + 10);
            followed.drag(followed.c, start.getX() - 160, start.getY() + 10);
            assertFalse(followed.c.getPseudoClassStates().contains(DRAGGING));
            assertEquals(0.0, followed.c.getTranslateX());

            // Ended while the gesture starts: the card's stacking is given back.
            Board raised = new Board();
            double viewOrder = raised.c.getViewOrder();
            raised.c.viewOrderProperty().addListener((obs, old, value) -> raised.c.setLocked(true));
            start = raised.press(raised.c, 5, 5);
            raised.drag(raised.c, start.getX() - 150, start.getY() + 10);
            assertFalse(raised.c.getPseudoClassStates().contains(DRAGGING));
            assertEquals(viewOrder, raised.c.getViewOrder());

            // Ended by the release's last move.
            Board released = new Board();
            start = released.press(released.c, 5, 5);
            released.drag(released.c, start.getX() - 150, start.getY() + 10);
            released.c.translateXProperty().addListener((obs, old, value) -> released.pane.setEditable(false));
            released.release(released.c, start.getX() - 170, start.getY() + 10);
            assertFalse(released.c.getPseudoClassStates().contains(DRAGGING));
            assertPlacement(released.c, 2, 1, 1, 1);
        });
    }

    @Test
    public void anIdTheSnapshotDoesNotUseCanChangeDuringADrag() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardCard anonymous = new RXDashboardCard(null, null, 3, 0, 1, 1);
            board.pane.getCards().add(anonymous);
            board.layout();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            anonymous.setCardId("");
            assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(board.a, start.getX() + 100, start.getY());
            assertPlacement(board.a, 1, 0, 2, 1);
        });
    }

    @Test
    public void aPressDuringAGestureCancelsIt() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.press(board.c, 5, 5);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(board.c, 0, 0);
            assertTrue(events.isEmpty());
            assertPlacement(board.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void aCardFollowsThePointerWhenThePaneMovesUnderIt() throws Exception {
        fx(() -> {
            Board board = new Board();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 60, start.getY());
            board.layout();
            double shownBefore = board.a.localToScene(0, 0).getX();
            board.pane.setTranslateX(-100);
            assertEquals(shownBefore, board.a.localToScene(0, 0).getX(), EPSILON, "stays under the pointer");
            board.layout();
            assertEquals(new Placement(2, 0, 2, 1), board.candidate(), "the pointer is over other cells now");
            board.release(board.a, start.getX() + 60, start.getY());
            assertPlacement(board.a, 2, 0, 2, 1);
        });
    }

    @Test
    public void handlesFollowTheDashboardACardMovesTo() throws Exception {
        fx(() -> {
            Board editable = new Board();
            Board readOnly = new Board();
            readOnly.pane.setEditable(false);
            RXDashboardCard moved = new RXDashboardCard("M", null, 3, 0, 1, 1);
            editable.pane.getCards().add(moved);
            editable.layout();
            assertTrue(handle(moved, "right").isVisible());
            readOnly.pane.getCards().add(moved);
            readOnly.layout();
            assertFalse(handle(moved, "right").isVisible());
            editable.pane.getCards().add(moved);
            editable.layout();
            assertTrue(handle(moved, "right").isVisible());
        });
    }

    // ==================== Event handlers ====================

    @Test
    public void eventHandlersMayChangeTheLayoutAgain() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardLayout before = board.pane.getLayout();
            List<RXDashboardLayout> layouts = new ArrayList<>();
            board.pane.layoutProperty().addListener((obs, old, value) -> layouts.add(value));
            board.pane.setOnLayoutChanged(event -> board.pane.applyLayout(event.getPreviousLayout()));
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.release(board.a, start.getX() + 100, start.getY());
            assertEquals(before, board.pane.getLayout(), "rejected by the handler");
            assertEquals(2, layouts.size());
            assertEquals(before, layouts.get(1));

            Board compacting = new Board();
            compacting.pane.addEventHandler(RXDashboardEvent.LAYOUT_CHANGED, event -> compacting.pane.compact());
            Point2D from = compacting.press(compacting.a, 5, 5);
            compacting.drag(compacting.a, from.getX(), from.getY() + 300);
            compacting.release(compacting.a, from.getX(), from.getY() + 300);
            assertPlacement(compacting.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void aCardWithoutAnIdStillFiresTheEvent() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardCard anonymous = new RXDashboardCard(null, null, 3, 0, 1, 1);
            board.pane.getCards().add(anonymous);
            board.layout();
            List<RXDashboardEvent> events = board.events();
            RXDashboardLayout before = board.pane.getLayout();
            Point2D start = board.press(anonymous, 5, 5);
            board.drag(anonymous, start.getX(), start.getY() + 300);
            board.release(anonymous, start.getX(), start.getY() + 300);
            assertEquals(1, events.size());
            assertEquals(before, board.pane.getLayout());
            assertPlacement(anonymous, 3, 3, 1, 1);
        });
    }

    // ==================== Cancelling ====================

    @Test
    public void changesToThePaneCancelTheDrag() throws Exception {
        fx(() -> {
            assertCancelledBy(board -> board.pane.getCards().remove(board.c));
            assertCancelledBy(board -> board.pane.setColumnCount(6));
            assertCancelledBy(board -> board.pane.setEditable(false));
            assertCancelledBy(board -> board.pane.compact());
            assertCancelledBy(board -> board.pane.setCollisionPolicy(CollisionPolicy.BLOCK));
            assertCancelledBy(board -> board.a.setLocked(true));
            assertCancelledBy(board -> board.a.setDragEnabled(false));
            assertCancelledBy(board -> board.b.setCardId("B2"));
            assertCancelledBy(board -> ((StackPane) board.pane.getScene().getRoot()).getChildren().clear());
        });
    }

    @Test
    public void bindingsThatRecomputeTheSameValueDoNotCancel() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.pane.columnCountProperty().bind(Bindings.createIntegerBinding(
                    () -> board.pane.getWidth() < 200 ? 2 : 4, board.pane.widthProperty()));
            SimpleBooleanProperty source = new SimpleBooleanProperty(false);
            board.c.lockedProperty().bind(Bindings.createBooleanBinding(() -> false, source));
            board.c.minColumnSpanProperty().bind(Bindings.createIntegerBinding(() -> 1, source));
            board.b.cardIdProperty().bind(Bindings.createStringBinding(() -> "B", source));
            board.pane.collisionPolicyProperty().bind(Bindings.createObjectBinding(() -> CollisionPolicy.PUSH, source));
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.pane.resize(396, board.pane.getHeight());
            board.pane.layout();
            source.set(true);
            source.set(false);
            assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(board.a, start.getX() + 100, start.getY());
            assertPlacement(board.a, 1, 0, 2, 1);
        });
    }

    @Test
    public void removingTheDraggedCardCancelsAndGivesItsStateBack() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.pane.getCards().remove(board.a);
            board.release(board.a, start.getX() + 100, start.getY());
            assertTrue(events.isEmpty());
            assertEquals(0.0, board.a.getTranslateX(), EPSILON);
            assertEquals(0.0, board.a.getViewOrder(), EPSILON);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertNull(board.a.getParent());
            assertEquals(0, board.b.getRow());
        });
    }

    @Test
    public void aPressTakenByContentLetsGoOfACardArmedEarlier() throws Exception {
        fx(() -> {
            Board board = new Board();
            Region content = new Region();
            content.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
            board.b.setContent(content);
            board.layout();
            // The release of this press goes to another window.
            board.press(board.a, 5, 5);
            Point2D start = board.press(content, 5, 5);
            board.drag(content, start.getX() - 150, start.getY() + 150);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(content, start.getX() - 150, start.getY() + 150);
            assertPlacement(board.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void aPressStoppedAboveThePaneLetsGoOfACardArmedEarlier() throws Exception {
        fx(() -> {
            Board board = new Board();
            boolean[] consume = {false};
            board.pane.getParent().addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                if (consume[0]) {
                    event.consume();
                }
            });
            List<RXDashboardEvent> events = board.events();
            // The release of this press goes to another window.
            board.press(board.a, 5, 5);
            consume[0] = true;
            Point2D start = board.press(board.b, 5, 5);
            board.drag(board.b, start.getX() - 150, start.getY() + 150);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            board.release(board.b, start.getX() - 150, start.getY() + 150);
            assertPlacement(board.a, 0, 0, 2, 1);
            assertTrue(events.isEmpty());
        });
    }

    @Test
    public void aGestureWhoseReleaseWasLostEndsAtADragWithThePrimaryButtonUp() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
            board.fire(board.a, MouseEvent.MOUSE_PRESSED, start.add(100, 0), MouseButton.SECONDARY);
            board.fire(board.a, MouseEvent.MOUSE_DRAGGED, start.add(100, 200), MouseButton.SECONDARY);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertEquals(0.0, board.a.getTranslateY(), EPSILON);
            board.fire(board.a, MouseEvent.MOUSE_RELEASED, start.add(100, 200), MouseButton.SECONDARY);
            assertPlacement(board.a, 0, 0, 2, 1);
            assertTrue(events.isEmpty());
        });
    }

    @Test
    public void aDragWithThePrimaryButtonUpMovesNothing() throws Exception {
        fx(() -> {
            Board board = new Board();
            // The release of this press goes to another window.
            Point2D start = board.press(board.a, 5, 5);
            board.fire(board.a, MouseEvent.MOUSE_DRAGGED, start.add(100, 0), MouseButton.SECONDARY);
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertPlacement(board.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void aCardIsPickedWhereItPaintsNotAcrossItsOverflowingContent() throws Exception {
        fx(() -> {
            Board board = new Board();
            board.b.setContent(new Circle(150.0));
            board.layout();
            // Inside A, inside the box around B's circle, outside the circle.
            Point2D point = board.pane.localToScene(105.0, 5.0);
            assertTrue(board.b.getBoundsInParent().contains(board.pane.sceneToLocal(point)));
            assertFalse(board.b.contains(board.b.sceneToLocal(point)));
            assertTrue(board.a.contains(board.a.sceneToLocal(point)));
        });
    }

    @Test
    public void handlesStayInsideACardNarrowerThanThem() throws Exception {
        fx(() -> {
            RXDashboardPane pane = new RXDashboardPane();
            pane.setColumnCount(30);
            pane.setRowHeight(40.0);
            pane.setHgap(10.0);
            pane.setVgap(10.0);
            RXDashboardCard tall = new RXDashboardCard("L", null, 0, 0, 1, 2);
            RXDashboardCard small = new RXDashboardCard("R", null, 1, 0, 1, 1);
            pane.getCards().addAll(tall, small);
            Stage stage = new Stage();
            stage.setScene(new Scene(pane));
            pane.applyCss();
            pane.resize(400.0, 300.0);
            pane.layout();
            assertTrue(small.getWidth() < 8.0, "a card narrower than a handle: " + small.getWidth());
            for (RXDashboardCard card : List.of(tall, small)) {
                for (String edge : List.of("right", "bottom", "corner")) {
                    Region handle = handle(card, edge);
                    assertTrue(handle.getLayoutX() >= 0.0 && handle.getLayoutY() >= 0.0,
                            card.getCardId() + " " + edge + " at " + handle.getLayoutX() + "," + handle.getLayoutY());
                }
            }
        });
    }

    @Test
    public void disablingThePaneOrTheCardCancelsTheGesture() throws Exception {
        fx(() -> {
            assertCancelledBy(board -> board.pane.setDisable(true));
            assertCancelledBy(board -> board.pane.getParent().setDisable(true));

            Board resizing = new Board();
            List<RXDashboardEvent> events = resizing.events();
            Region right = handle(resizing.a, "right");
            Point2D from = resizing.press(right, 4, 40);
            resizing.drag(right, from.getX() + 60, from.getY());
            assertTrue(resizing.a.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
            resizing.a.setDisable(true);
            assertFalse(resizing.a.getPseudoClassStates().contains(PseudoClass.getPseudoClass("resizing")));
            resizing.release(right, from.getX() + 60, from.getY());
            assertTrue(events.isEmpty());
            assertPlacement(resizing.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void aCardDisabledOrHiddenAfterThePressDoesNotStartAGesture() throws Exception {
        fx(() -> {
            List<Consumer<Board>> changes = List.of(board -> board.a.setDisable(true),
                    board -> board.pane.setDisable(true), board -> board.a.setVisible(false),
                    board -> board.pane.getParent().setVisible(false));
            for (Consumer<Board> change : changes) {
                Board board = new Board();
                List<RXDashboardEvent> events = board.events();
                Point2D start = board.press(board.a, 5, 5);
                change.accept(board);
                board.drag(board.a, start.getX() + 100, start.getY());
                assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
                board.release(board.a, start.getX() + 100, start.getY());
                assertTrue(events.isEmpty());
                assertPlacement(board.a, 0, 0, 2, 1);
            }
        });
    }

    @Test
    public void hidingTheCardOrAnAncestorInAShownWindowCancelsTheGesture() throws Exception {
        fx(() -> {
            for (int hide = 0; hide < 2; hide++) {
                Board board = new Board();
                Stage stage = (Stage) board.pane.getScene().getWindow();
                stage.show();
                try {
                    List<RXDashboardEvent> events = board.events();
                    Point2D start = board.press(board.a, 5, 5);
                    board.drag(board.a, start.getX() + 100, start.getY());
                    assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
                    if (hide == 0) {
                        board.a.setVisible(false);
                    } else {
                        board.pane.getParent().setVisible(false);
                    }
                    assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
                    board.release(board.a, start.getX() + 100, start.getY());
                    assertTrue(events.isEmpty());
                    assertPlacement(board.a, 0, 0, 2, 1);
                } finally {
                    stage.hide();
                }
            }
        });
    }

    @Test
    public void theCornerHandlePointsAwayFromTheCardInEitherDirection() throws Exception {
        fx(() -> {
            for (NodeOrientation orientation : NodeOrientation.values()) {
                RXDashboardPane pane = new RXDashboardPane();
                RXDashboardCard card = new RXDashboardCard("A", null, 0, 0, 1, 1);
                pane.getCards().add(card);
                StackPane root = new StackPane(pane);
                root.setNodeOrientation(orientation);
                new Stage().setScene(new Scene(root, 400, 300));
                root.applyCss();
                Cursor expected = orientation == NodeOrientation.RIGHT_TO_LEFT ? Cursor.SW_RESIZE : Cursor.SE_RESIZE;
                assertEquals(expected, handle(card, "corner").getCursor(), orientation.toString());
            }
        });
    }

    @Test
    public void anotherSceneInTheWindowCancelsTheGesture() throws Exception {
        fx(() -> {
            Board board = new Board();
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
            Window window = board.pane.getScene().getWindow();
            ((Stage) window).setScene(new Scene(new StackPane(), 100, 100));
            assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
            assertEquals(0.0, board.a.getTranslateX(), EPSILON);
            board.release(board.a, start.getX() + 100, start.getY());
            assertTrue(events.isEmpty());
            assertPlacement(board.a, 0, 0, 2, 1);
        });
    }

    @Test
    public void aCardTakenByAnotherDashboardWhileGivenBackStaysThere() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardPane other = new RXDashboardPane();
            other.setAutoCompact(false);
            other.setColumnCount(4);
            RXDashboardCard wide = new RXDashboardCard("W", null, 0, 0, 4, 1);
            other.getCards().add(wide);
            board.a.viewOrderProperty().addListener((obs, old, value) -> {
                if (value.doubleValue() == 0.0 && !other.getCards().contains(board.a)) {
                    other.getCards().add(board.a);
                }
            });
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY() + 200);
            board.layout();
            board.release(board.a, start.getX() + 100, start.getY() + 200);
            board.layout();
            Placement shown = new Placement(board.a.getColumn(), board.a.getRow(), board.a.getColumnSpan(),
                    board.a.getRowSpan());
            assertSame(other, board.a.getParent());
            assertEquals(other.getLayout().getPlacement("A"), shown);
            assertEquals(shown, board.a.placement);
            assertNull(board.pane.getLayout().getPlacement("A"));
            assertEquals(1, events.size());
            assertNull(events.get(0).getLayout().getPlacement("A"));
            // The other dashboard goes on from where it shows the card.
            other.resizeCard(wide, 4, 1);
            assertEquals(shown, new Placement(board.a.getColumn(), board.a.getRow(), board.a.getColumnSpan(),
                    board.a.getRowSpan()));
        });
    }

    @Test
    public void aCardAddedWhileTheDraggedCardIsGivenBackIsPlacedAfterTheCommit() throws Exception {
        fx(() -> {
            Board board = new Board();
            RXDashboardCard d = new RXDashboardCard("D", null, 3, 0, 1, 1);
            board.a.viewOrderProperty().addListener((obs, old, value) -> {
                if (value.doubleValue() == 0.0 && !board.pane.getCards().contains(d)) {
                    board.pane.getCards().add(d);
                }
            });
            List<RXDashboardEvent> events = board.events();
            Point2D start = board.press(board.a, 5, 5);
            board.drag(board.a, start.getX() + 100, start.getY());
            board.layout();
            board.release(board.a, start.getX() + 100, start.getY());
            board.layout();
            assertEquals(1, events.size());
            assertPlacement(board.a, 1, 0, 2, 1);
            assertPlacement(board.b, 2, 1, 1, 1);
            assertPlacement(d, 3, 0, 1, 1);
            assertTrue(board.pane.moveCard(board.b, 0, 2));
        });
    }

    // ==================== Helpers ====================

    private static Region grip(RXDashboardCard card) {
        for (Node child : card.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("resize-grip")) {
                return (Region) child;
            }
        }
        throw new AssertionError("no resize grip");
    }

    private static double gripOpacity(RXDashboardCard card, Region grip) {
        card.applyCss();
        return grip.getOpacity();
    }

    private static Region handle(RXDashboardCard card, String edge) {
        for (Node child : card.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("resize-handle") && child.getStyleClass().contains(edge)) {
                return (Region) child;
            }
        }
        throw new AssertionError("no " + edge + " handle");
    }

    private static void assertNoDrag(Board board) {
        Point2D start = board.press(board.a, 5, 5);
        board.drag(board.a, start.getX() + 100, start.getY());
        assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
        board.release(board.a, start.getX() + 100, start.getY());
        assertPlacement(board.a, 0, 0, 2, 1);
    }

    private static void assertCancelledBy(Consumer<Board> change) {
        Board board = new Board();
        List<RXDashboardEvent> events = board.events();
        Point2D start = board.press(board.a, 5, 5);
        board.drag(board.a, start.getX() + 100, start.getY());
        assertTrue(board.a.getPseudoClassStates().contains(DRAGGING));
        change.accept(board);
        assertFalse(board.a.getPseudoClassStates().contains(DRAGGING));
        board.drag(board.a, start.getX() + 100, start.getY() + 100);
        board.release(board.a, start.getX() + 100, start.getY() + 100);
        assertTrue(events.isEmpty());
        assertEquals(0.0, board.a.getTranslateX(), 0.5);
    }

    private static void assertPlacement(RXDashboardCard card, int column, int row, int columnSpan, int rowSpan) {
        assertEquals(new Placement(column, row, columnSpan, rowSpan),
                new Placement(card.getColumn(), card.getRow(), card.getColumnSpan(), card.getRowSpan()),
                card.getCardId());
    }

    // A(0,0,2,1), B(2,0,1,1), C(2,1,1,1) on a 4-column pane with 100 px cells and no gaps, in an unshown stage.
    private static final class Board {
        final RXDashboardPane pane = new RXDashboardPane();
        final RXDashboardCard a = new RXDashboardCard("A", null, 0, 0, 2, 1);
        final RXDashboardCard b = new RXDashboardCard("B", null, 2, 0, 1, 1);
        final RXDashboardCard c = new RXDashboardCard("C", null, 2, 1, 1, 1);

        Board() {
            // These tests pin down gestures without packing; the packing ones live in their own test class.
            pane.setAutoCompact(false);
            pane.setColumnCount(4);
            pane.setRowHeight(100);
            pane.setHgap(0);
            pane.setVgap(0);
            pane.setAnimationDuration(Duration.millis(200));
            pane.getCards().addAll(a, b, c);
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(pane), 400, 600));
            pane.getScene().getRoot().applyCss();
            layout();
            layout();
        }

        void layout() {
            pane.resize(400, Math.max(300, pane.prefHeight(-1)));
            pane.layout();
        }

        Region placeholder() {
            return (Region) pane.getChildrenUnmodifiable().get(0);
        }

        Placement candidate() {
            return placementOf(placeholder());
        }

        private Placement placementOf(Region region) {
            return new Placement((int) Math.round(region.getLayoutX() / 100), (int) Math.round(region.getLayoutY() / 100),
                    (int) Math.round(region.getWidth() / 100), (int) Math.round(region.getHeight() / 100));
        }

        List<RXDashboardEvent> events() {
            List<RXDashboardEvent> events = new ArrayList<>();
            pane.addEventHandler(RXDashboardEvent.LAYOUT_CHANGED, events::add);
            return events;
        }

        Point2D local(Node target, double x, double y) {
            return target.localToScene(x, y);
        }

        Point2D press(Node target, double x, double y) {
            Point2D scene = local(target, x, y);
            fire(target, MouseEvent.MOUSE_PRESSED, scene, MouseButton.PRIMARY);
            return scene;
        }

        void drag(Node target, double sceneX, double sceneY) {
            fire(target, MouseEvent.MOUSE_DRAGGED, new Point2D(sceneX, sceneY), MouseButton.PRIMARY);
        }

        void release(Node target, double sceneX, double sceneY) {
            fire(target, MouseEvent.MOUSE_RELEASED, new Point2D(sceneX, sceneY), MouseButton.PRIMARY);
        }

        void fire(Node target, EventType<MouseEvent> type, Point2D scene, MouseButton button) {
            boolean down = type != MouseEvent.MOUSE_RELEASED;
            target.fireEvent(new MouseEvent(type, scene.getX(), scene.getY(), scene.getX(), scene.getY(), button, 1,
                    false, false, false, false, down && button == MouseButton.PRIMARY, false,
                    down && button == MouseButton.SECONDARY, false, false, true,
                    new PickResult(target, scene.getX(), scene.getY())));
        }
    }

    private static void fx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(60, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        Throwable thrown = error.get();
        if (thrown instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (thrown != null) {
            throw new RuntimeException(thrown);
        }
    }
}
