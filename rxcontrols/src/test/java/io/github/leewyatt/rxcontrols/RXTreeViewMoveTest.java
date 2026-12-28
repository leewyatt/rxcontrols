package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.RXTreeView.DropPosition;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import io.github.leewyatt.rxcontrols.RXTreeView.LoadState;
import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import io.github.leewyatt.rxcontrols.event.RXTreeViewMoveEvent;
import javafx.event.Event;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.ROW;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.is;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.numbered;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Moving items of an {@link RXTreeView} with the pointer, with the keyboard and while they load. */
class RXTreeViewMoveTest {

    // Longer than a branch waits for the pointer before it opens.
    private static final long HOVER_DUE = 950;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    /** A hidden root with {@code p} (a, b, c), {@code q} (d) and a closed {@code r} (e). */
    private static TreeViewTestSupport letters() {
        TreeViewTestSupport support = new TreeViewTestSupport(open("root", open("p", item("a"), item("b"), item("c")),
                open("q", item("d")), closed("r", item("e"))));
        support.view.setShowRoot(false);
        support.view.setItemDragEnabled(true);
        support.layout();
        return support;
    }

    private static List<String> recordEvents(RXTreeView<String> view) {
        List<String> events = new ArrayList<>();
        view.setOnItemMoveRequest(event -> events.add("request " + describe(event.getMove())));
        view.setOnItemMoved(event -> events.add("moved " + describe(event.getMove())));
        return events;
    }

    private static String describe(ItemMove<String> move) {
        return move.getItem().getValue() + " " + move.getPosition() + " " + move.getTarget().getValue();
    }

    // ==================== Gesture ====================

    /** A point of a row: a height from 0 to 1, over the content of a level. */
    private static Point2D at(TreeViewTestSupport support, String text, double height, int level) {
        RXTreeCell<String> cell = support.cell(text);
        return cell.localToScene((level + 0.5) * cell.getIndent(), height * cell.getHeight());
    }

    private static void press(TreeViewTestSupport support, String text) {
        support.mouse(MouseEvent.MOUSE_PRESSED, at(support, text, 0.5, 3), MouseButton.PRIMARY, 1);
    }

    private static void dragTo(TreeViewTestSupport support, Point2D point) {
        support.mouse(MouseEvent.MOUSE_DRAGGED, point, MouseButton.PRIMARY, 1);
        support.layout();
    }

    private static void release(TreeViewTestSupport support, Point2D point) {
        support.mouse(MouseEvent.MOUSE_RELEASED, point, MouseButton.PRIMARY, 1);
        support.layout();
    }

    private static void drag(TreeViewTestSupport support, String text, String target, double height, int level) {
        press(support, text);
        Point2D point = at(support, target, height, level);
        dragTo(support, point);
        release(support, point);
    }

    private static Node line(TreeViewTestSupport support) {
        Node line = support.view.lookup(".drop-line");
        return line.isVisible() ? line : null;
    }

    private static Node overlay(TreeViewTestSupport support) {
        return support.view.lookup(".drag-overlay");
    }

    @Test
    void aDropMovesTheItemAndTellsBothHandlers() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            drag(support, "a", "d", 0.9, 1);
            assertEquals("p b c q d a r", support.shown());
            assertEquals(List.of("request a AFTER d", "moved a AFTER d"), events);
            assertEquals("a", support.selected());
            assertEquals("a", support.focused());

            // Into a closed branch, which then stands for it.
            drag(support, "b", "r", 0.5, 1);
            assertEquals("p c q d a r", support.shown());
            assertEquals("r", support.selected());
            assertEquals("r", support.focused());
            assertEquals(2, support.item("r").getChildren().size());
        });
    }

    @Test
    void theHintShowsThePlace() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            double indent = support.cell("a").getIndent();
            press(support, "a");
            dragTo(support, at(support, "q", 0.5, 1));
            assertTrue(is(support.cell("q"), "drop-inside"));
            assertNull(line(support));
            assertTrue(overlay(support).isVisible());

            dragTo(support, at(support, "q", 0.1, 1));
            assertFalse(is(support.cell("q"), "drop-inside"));
            assertEquals(4 * ROW, line(support).getLayoutY() + 1.0, 0.5);
            assertEquals(0.0, line(support).getLayoutX(), 0.5);

            // Behind the last child of p the level decides.
            dragTo(support, at(support, "c", 0.9, 1));
            assertEquals(4 * ROW, line(support).getLayoutY() + 1.0, 0.5);
            assertEquals(indent, line(support).getLayoutX(), 0.5);
            dragTo(support, at(support, "c", 0.9, 0));
            assertEquals(0.0, line(support).getLayoutX(), 0.5);

            // Below the rows is the end of the root.
            Point2D below = support.view.localToScene(100.0, 8 * ROW + 5.0);
            dragTo(support, below);
            assertEquals(7 * ROW, line(support).getLayoutY() + 1.0, 0.5);
            release(support, below);
            assertEquals("p b c q d r a", support.shown());
            assertNull(line(support));
            assertFalse(overlay(support).isVisible());
        });
    }

    @Test
    void nothingHappensWhereNothingCanGo() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            drag(support, "p", "a", 0.5, 1);
            drag(support, "a", "b", 0.1, 1);
            press(support, "a");
            Point2D outside = support.view.localToScene(-20.0, 3 * ROW);
            dragTo(support, outside);
            assertNull(line(support));
            release(support, outside);
            // A press that hardly moves is a click.
            press(support, "a");
            Point2D near = at(support, "a", 0.5, 3).add(4.0, 0.0);
            dragTo(support, near);
            assertFalse(overlay(support).isVisible());
            release(support, near);
            assertEquals("p a b c q d r", support.shown());
            assertEquals(List.of(), events);

            support.view.setShowRoot(true);
            support.layout();
            press(support, "root");
            dragTo(support, at(support, "d", 0.5, 1));
            assertFalse(overlay(support).isVisible(), "the root stays where it is");
            release(support, at(support, "d", 0.5, 1));
            assertEquals(List.of(), events);
        });
    }

    @Test
    void theValidatorAndTheBranchFilterAreAsked() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            support.view.setDropValidator(move -> !"q".equals(move.getNewParent().getValue()));
            press(support, "a");
            dragTo(support, at(support, "q", 0.5, 1));
            assertFalse(is(support.cell("q"), "drop-inside"));
            release(support, at(support, "q", 0.5, 1));
            assertEquals("p a b c q d r", support.shown(), "the lower half is before its first child");
            drag(support, "a", "q", 0.4, 0);
            assertEquals("p b c a q d r", support.shown());

            support.view.setDropValidator(null);
            support.view.setBranchFilter(item -> item.getValue().compareTo("p") >= 0);
            drag(support, "a", "d", 0.4, 1);
            assertEquals("p b c q a d r", support.shown(), "a leaf takes nothing in");
        });
    }

    @Test
    void escapeCancelsADragAndIsFreeOtherwise() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            List<KeyCode> passed = new ArrayList<>();
            support.root.setOnKeyPressed(event -> passed.add(event.getCode()));
            press(support, "a");
            Point2D point = at(support, "d", 0.9, 1);
            dragTo(support, point);
            support.key(KeyCode.ESCAPE);
            assertEquals(List.of(), passed);
            assertFalse(overlay(support).isVisible());
            assertNull(line(support));
            dragTo(support, point);
            release(support, point);
            assertEquals(List.of(), events);
            support.key(KeyCode.ESCAPE);
            assertEquals(List.of(KeyCode.ESCAPE), passed);
        });
    }

    @Test
    void anItemIsNotDroppedWhereTheUserHasNotSeenIt() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            press(support, "a");
            Point2D point = at(support, "d", 0.9, 1);
            dragTo(support, point);
            // Not laid out yet, so the line still belongs to the rows from before.
            support.item("q").getChildren().add(0, item("new"));
            release(support, point);
            assertEquals("p a b c q new d r", support.shown());
            assertEquals(List.of(), events);

            press(support, "a");
            dragTo(support, point);
            assertEquals(5 * ROW + ROW, line(support).getLayoutY() + 1.0, 0.5);
            support.item("p").getChildren().add(item("c2"));
            support.layout();
            // The rows moved on below the pointer, and the hint shows it.
            release(support, point);
            assertEquals(List.of("request a BEFORE new", "moved a BEFORE new"), events);

            press(support, "a");
            dragTo(support, at(support, "d", 0.9, 1));
            support.item("a").getParent().getChildren().remove(support.item("a"));
            support.layout();
            assertFalse(overlay(support).isVisible(), "the item is gone, and the drag with it");
        });
    }

    @Test
    void holdingThePointerOverABranchOpensIt() throws Exception {
        TreeViewTestSupport support = onFx(RXTreeViewMoveTest::letters);
        runFx(() -> {
            press(support, "a");
            dragTo(support, at(support, "r", 0.9, 0));
        });
        waitPulses(HOVER_DUE);
        runFx(() -> {
            assertFalse(support.item("r").isExpanded(), "the edge is for the place beside it");
            dragTo(support, at(support, "r", 0.5, 0));
        });
        waitPulses(HOVER_DUE / 2);
        runFx(() -> {
            support.key(KeyCode.ESCAPE);
            release(support, at(support, "r", 0.5, 0));
        });
        waitPulses(HOVER_DUE);
        runFx(() -> {
            assertFalse(support.item("r").isExpanded(), "canceled with the drag");
            press(support, "a");
            dragTo(support, at(support, "r", 0.5, 0));
        });
        waitPulses(HOVER_DUE);
        runFx(() -> {
            support.layout();
            assertEquals("p a b c q d r e", support.shown());
            Point2D point = at(support, "e", 0.1, 1);
            dragTo(support, point);
            release(support, point);
            assertEquals("p b c q d r a e", support.shown());
        });
    }

    @Test
    void aDragEndsWithTheViewItIsIn() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            press(support, "a");
            Point2D point = at(support, "d", 0.9, 1);
            dragTo(support, point);
            support.view.setVisible(false);
            assertFalse(overlay(support).isVisible());
            support.view.setVisible(true);
            release(support, point);
            assertEquals(List.of(), events);
        });
    }

    @Test
    void aFingerScrollsInsteadOfDragging() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            Point2D from = at(support, "a", 0.5, 3);
            SceneHelper.processMouseEvent(support.scene, new MouseEvent(MouseEvent.MOUSE_PRESSED,
                    from.getX(), from.getY(), from.getX(), from.getY(), MouseButton.PRIMARY, 1,
                    false, false, false, false, true, false, false, true, false, true, null));
            Point2D point = at(support, "d", 0.9, 1);
            dragTo(support, point);
            assertFalse(overlay(support).isVisible());
            release(support, point);
            assertEquals("p a b c q d r", support.shown());
        });
    }

    @Test
    void aDragAfterAClickIsNoDoubleClick() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> actions = new ArrayList<>();
            support.view.setOnAction(event -> actions.add(event.getTreeItem().getValue()));
            support.doubleClick("a");
            assertEquals(List.of("a"), actions);
            // Dropped on its own row: the item stays, and the second click ends on it.
            support.click("b");
            // Where the first click was, or it would not count as the second one.
            Point2D from = support.cell("b").localToScene(support.cell("b").getWidth() / 2.0, ROW / 2.0);
            support.mouse(MouseEvent.MOUSE_PRESSED, from, MouseButton.PRIMARY, 2);
            dragTo(support, from.add(30.0, 0.0));
            assertTrue(overlay(support).isVisible());
            support.mouse(MouseEvent.MOUSE_RELEASED, from.add(30.0, 0.0), MouseButton.PRIMARY, 2);
            assertEquals(List.of("a"), actions);
        });
    }

    @Test
    void draggingNearTheEdgeScrolls() throws Exception {
        Stage[] stage = new Stage[1];
        TreeViewTestSupport support = onFx(() -> {
            TreeViewTestSupport shown = new TreeViewTestSupport(TreeViewTestSupport.numbered("root", "i", 200));
            shown.view.setItemDragEnabled(true);
            stage[0] = new Stage();
            stage[0].setOpacity(0.0);
            stage[0].setScene(shown.scene);
            stage[0].show();
            return shown;
        });
        try {
            waitPulses(100);
            runFx(() -> {
                support.layout();
                press(support, "i2");
                dragTo(support, support.view.localToScene(100.0, 10 * ROW - 2.0));
            });
            waitPulses(300);
            double scrolled = onFx(() -> support.scrollBar().getValue());
            assertTrue(scrolled > 3 * ROW, "scrolled by " + scrolled);
            runFx(() -> {
                assertNotNull(line(support) != null ? line(support) : support.view.lookup(".rx-tree-cell:drop-inside"));
                support.key(KeyCode.ESCAPE);
            });
            waitPulses(100);
            double stopped = onFx(() -> support.scrollBar().getValue());
            waitPulses(150);
            assertEquals(stopped, onFx(() -> support.scrollBar().getValue()), 0.0);
        } finally {
            runFx(() -> stage[0].hide());
        }
    }

    @Test
    void theLevelsAreMirroredWithTheRows() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            support.root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            support.layout();
            press(support, "a");
            // At the right edge, where the rows of the topmost level start.
            Point2D point = support.view.localToScene(8.0, 4 * ROW - 2.0);
            assertTrue(point.getX() > 250.0);
            dragTo(support, point);
            release(support, point);
            assertEquals("p b c a q d r", support.shown());
            assertSame(support.view.getRoot(), support.item("a").getParent());
        });
    }

    @Test
    void theRowsInViewStayWhereTheyAre() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = new TreeViewTestSupport(open("root",
                    TreeViewTestSupport.numbered("p", "p", 40), TreeViewTestSupport.numbered("q", "q", 5)));
            support.scrollToOffset(10 * ROW + 5.0);
            assertTrue(support.shown().startsWith("p8 p9"));
            double before = support.top("p9");
            // The topmost row in view is the one that moves away.
            assertTrue(support.view.moveItem(support.item("p8"), support.item("q"), 0));
            support.layout();
            assertEquals(before, support.top("p9"), 0.01);
            support.view.moveItem(support.item("p8"), support.item("p"), 2);
            support.layout();
            assertEquals(before, support.top("p9"), 0.01);
        });
    }

    // ==================== Keyboard ====================

    @Test
    void altShiftAndTheArrowsMoveTheItem() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            support.click("b");
            support.key(KeyCode.UP, Held.ALT, Held.SHIFT);
            assertEquals("p b a c q d r", support.shown());
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            assertEquals("p a c b q d r", support.shown());
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            assertEquals("p a c b q d r", support.shown(), "it is the last one");
            support.key(KeyCode.LEFT, Held.ALT, Held.SHIFT);
            assertEquals("p a c b q d r", support.shown());
            assertSame(support.view.getRoot(), support.item("b").getParent());
            support.key(KeyCode.LEFT, Held.ALT, Held.SHIFT);
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            assertEquals("p a c q d r b", support.shown());
            // Into a closed branch, and out again: the keys stay with the item.
            support.key(KeyCode.RIGHT, Held.ALT, Held.SHIFT);
            assertEquals("p a c q d r e b", support.shown());
            assertSame(support.item("r"), support.item("b").getParent());
            assertEquals("b", support.selected());
            assertEquals("b", support.focused());
            support.key(KeyCode.LEFT, Held.ALT, Held.SHIFT);
            assertSame(support.view.getRoot(), support.item("b").getParent());
            assertEquals(16, events.size());
            assertEquals("request b BEFORE a", events.get(0));
            assertEquals("moved b AFTER r", events.get(15));
        });
    }

    @Test
    void aScrollMadeWhileAKeyMovesTheItemCounts() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = new TreeViewTestSupport(numbered("root", "n", 40));
            support.view.setItemDragEnabled(true);
            support.selection().select(support.item("n20"));
            support.view.scrollTo(support.item("n20"), RXScrollAlignment.CENTER);
            support.layout();
            support.view.setOnItemMoved(event ->
                    support.view.scrollTo(event.getMove().getItem(), RXScrollAlignment.START));
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            assertEquals(21, support.view.getRoot().getChildren().indexOf(support.item("n20")));
            assertEquals(0.0, support.top("n20"));

            support.view.setOnItemMoveRequest(Event::consume);
            support.view.scrollTo(support.item("n5"), RXScrollAlignment.START);
            support.key(KeyCode.DOWN, Held.ALT, Held.SHIFT);
            assertEquals(0.0, support.top("n5"), "nothing was moved");
        });
    }

    @Test
    void theArrowsAreMirroredAndTheRulesAreTheSame() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            support.root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            support.click("b");
            support.key(KeyCode.LEFT, Held.ALT, Held.SHIFT);
            assertSame(support.item("a"), support.item("b").getParent());
            support.key(KeyCode.RIGHT, Held.ALT, Held.SHIFT);
            assertSame(support.item("p"), support.item("b").getParent());

            support.view.setDropValidator(move -> move.getPosition() != DropPosition.INSIDE);
            support.key(KeyCode.LEFT, Held.ALT, Held.SHIFT);
            assertSame(support.item("p"), support.item("b").getParent());
            support.view.setOnItemMoveRequest(Event::consume);
            support.key(KeyCode.UP, Held.ALT, Held.SHIFT);
            assertEquals("p a b c q d r", support.shown());
        });
    }

    // ==================== Switched off ====================

    @Test
    void withoutItemDragNothingMoves() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            support.view.setItemDragEnabled(false);
            List<String> events = recordEvents(support.view);
            List<KeyCode> passed = new ArrayList<>();
            support.root.setOnKeyPressed(event -> passed.add(event.getCode()));
            drag(support, "a", "d", 0.9, 1);
            support.click("b");
            support.key(KeyCode.UP, Held.ALT, Held.SHIFT);
            assertEquals("p a b c q d r", support.shown());
            assertEquals(List.of(), events);
            assertEquals(List.of(KeyCode.UP), passed, "the key is free for the application");

            support.view.setItemDragEnabled(true);
            press(support, "a");
            dragTo(support, at(support, "d", 0.9, 1));
            support.view.setItemDragEnabled(false);
            release(support, at(support, "d", 0.9, 1));
            assertEquals(List.of(), events);
            assertTrue(support.view.moveItem(support.item("a"), support.item("q"), 0), "code still can");
        });
    }

    // ==================== Confirmed later ====================

    @Test
    void aParentOfTheViewCanRefuse() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<String> events = recordEvents(support.view);
            support.root.addEventHandler(RXTreeViewMoveEvent.MOVE_REQUEST, Event::consume);
            drag(support, "a", "d", 0.9, 1);
            assertEquals("p a b c q d r", support.shown());
            assertEquals(List.of("request a AFTER d"), events);
        });
    }

    @Test
    void aConsumedRequestIsAppliedOnceItIsConfirmed() throws InterruptedException {
        runFx(() -> {
            TreeViewTestSupport support = letters();
            List<ItemMove<String>> requests = new ArrayList<>();
            List<String> moved = new ArrayList<>();
            support.view.setOnItemMoveRequest(event -> {
                event.consume();
                requests.add(event.getMove());
            });
            support.view.setOnItemMoved(event -> moved.add(describe(event.getMove())));
            drag(support, "a", "d", 0.9, 1);
            assertEquals("p a b c q d r", support.shown());
            support.item("q").getChildren().add(0, item("new"));
            assertTrue(requests.get(0).apply());
            support.layout();
            assertEquals("p b c q new d a r", support.shown());
            assertEquals(List.of("a AFTER d"), moved);
            assertTrue(requests.get(0).undo());
            support.layout();
            assertEquals("p a b c q new d r", support.shown());
        });
    }

    // ==================== Loading ====================

    private static TreeViewTestSupport loading(TreeTestLoader loader, TreeItem<String> root) {
        RXTreeView<String> view = new RXTreeView<>();
        view.setShowRoot(false);
        view.setChildrenLoader(loader);
        view.setItemKeyFactory(value -> value);
        view.setItemDragEnabled(true);
        view.setAutoLoadMore(false);
        view.setRoot(root);
        return new TreeViewTestSupport(view);
    }

    @Test
    void whatIsPutIntoAnUnloadedParentWaitsForItsPage() throws InterruptedException {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeItem<String> x = item("x");
            TreeViewTestSupport support = loading(loader, open("root", open("p", x, item("y")), item("q")));
            List<ItemMove<String>> moves = new ArrayList<>();
            support.view.setOnItemMoved(event -> moves.add(event.getMove()));
            drag(support, "x", "q", 0.5, 0);
            assertFalse(moves.get(0).isIndexFinal(), "only the server knows the end");
            TreeItem<String> q = support.item("q");
            assertEquals(LoadState.NOT_LOADED, support.view.getLoadState(q));
            assertEquals("", loader.asked());

            q.setExpanded(true);
            assertEquals("q", loader.asked());
            loader.fail("q");
            q.setExpanded(false);
            q.setExpanded(true);
            assertEquals("q q", loader.asked(), "opening it asks again, although it has a child");
            loader.answer("q", "2", "q1");
            support.view.loadMore(q);
            loader.answer("q@2", null, "x", "q2");
            support.layout();
            assertEquals("p y q x q1 q2", support.shown());
            assertSame(q, x.getParent());
            assertFalse(support.view.hasMore(q));
            assertFalse(moves.get(0).isIndexFinal(), "what came later does not tell where it was put");
        });
    }

    @Test
    void withoutKeysOnlyACompleteParentTakesAnItem() throws InterruptedException {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeViewTestSupport support = loading(loader, open("root", open("p", item("x"), item("y")), item("q")));
            support.view.setItemKeyFactory(null);
            TreeItem<String> q = support.item("q");
            TreeItem<String> x = support.item("x");
            assertFalse(support.view.moveItem(x, q, 0));
            q.setExpanded(true);
            assertFalse(support.view.moveItem(x, q, 0));
            loader.answer("q", "2", "q1");
            assertFalse(support.view.moveItem(x, q, 0));
            support.layout();
            drag(support, "x", "q1", 0.1, 1);
            assertSame(support.item("p"), x.getParent());
            support.view.loadMore(q);
            loader.answer("q@2", null, "q2");
            assertTrue(support.view.moveItem(x, q, 1));
            support.layout();
            assertEquals("p y q q1 x q2", support.shown());

            support.view.reload(q);
            assertFalse(support.view.moveItem(x, support.item("p"), 0), "the answer would bring it back");
            loader.answer("q", null, "q1");
            assertEquals("p y q q1", describeShown(support));
        });
    }

    @Test
    void withoutKeysNothingGoesBackIntoAnAnswer() throws InterruptedException {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeItem<String> x = item("x");
            TreeItem<String> p = open("p", x, item("y"));
            TreeItem<String> q = open("q", item("q1"));
            TreeViewTestSupport support = loading(loader, open("root", p, q));
            support.view.setItemKeyFactory(null);
            List<ItemMove<String>> moves = new ArrayList<>();
            support.view.setOnItemMoved(event -> moves.add(event.getMove()));
            drag(support, "x", "q1", 0.9, 1);
            support.view.reload(p);
            assertFalse(moves.get(0).undo(), "the answer would take it away again");
            loader.answer("p", null, "y");
            assertEquals("p y q q1 x", describeShown(support));
            support.view.reload(q);
            assertFalse(moves.get(0).undo(), "the answer would bring a second one");
            loader.answer("q", null, "q1", "x");
            assertEquals("p y q q1 x", describeShown(support));

            // The next page of the old parent does not matter.
            support.view.reload(p);
            loader.answer("p", "2", "a", "b");
            assertEquals("p a b q q1 x", describeShown(support));
            drag(support, "a", "q1", 0.9, 1);
            support.view.loadMore(p);
            assertTrue(moves.get(1).undo());
            loader.answer("p@2", null, "c");
            assertEquals("p a b c q q1 x", describeShown(support));
        });
    }

    @Test
    void withKeysItGoesBackWhileAParentIsReloaded() throws InterruptedException {
        runFx(() -> {
            for (String reloaded : List.of("p", "q")) {
                TreeTestLoader loader = new TreeTestLoader();
                TreeItem<String> x = item("x");
                TreeViewTestSupport support =
                        loading(loader, open("root", open("p", x, item("y")), open("q", item("q1"))));
                List<ItemMove<String>> moves = new ArrayList<>();
                support.view.setOnItemMoved(event -> moves.add(event.getMove()));
                drag(support, "x", "q1", 0.9, 1);
                assertEquals("p y q q1 x", describeShown(support));
                support.view.reload(support.item(reloaded));
                assertTrue(moves.get(0).undo(), reloaded);
                // Both were read while the server had the move.
                if (reloaded.equals("p")) {
                    loader.answer("p", null, "y");
                } else {
                    loader.answer("q", null, "q1", "x");
                }
                assertEquals("p x y q q1", describeShown(support));
                assertSame(support.item("p"), x.getParent());
            }
        });
    }

    private static String describeShown(TreeViewTestSupport support) {
        support.layout();
        return support.shown();
    }

    @Test
    void anAnswerFromBeforeTheMoveDoesNotTakeItBack() throws InterruptedException {
        runFx(() -> {
            for (boolean oldParentFirst : new boolean[] {true, false}) {
                TreeTestLoader loader = new TreeTestLoader();
                TreeItem<String> x = open("x", item("x1"));
                TreeItem<String> p = open("p", item("p1"), x);
                TreeItem<String> q = open("q", item("q1"));
                TreeViewTestSupport support = loading(loader, open("root", p, q));
                support.selection().select(x);
                support.view.reload(p);
                support.view.reload(q);
                assertTrue(support.view.moveItem(x, q, 1));
                List<TreeItem<String>> selections = new ArrayList<>();
                support.selection().selectedItemProperty().addListener((observable, was, now) -> selections.add(now));
                if (oldParentFirst) {
                    loader.answer("p", null, "p1", "x", "p2");
                }
                loader.answer("q", null, "q1", "q2");
                if (!oldParentFirst) {
                    loader.answer("p", null, "p1", "x", "p2");
                }
                assertEquals("p p1 p2 q q1 x x1 q2", describeShown(support));
                assertSame(q, x.getParent());
                assertSame(x, support.selection().getSelectedItem());
                assertEquals(List.of(), selections);

                // What is asked for after the move is believed.
                support.view.reload(q);
                loader.answer("q", null, "q1", "q2");
                assertEquals("p p1 p2 q q1 q2", describeShown(support));
            }
        });
    }

    @Test
    void anAnswerFromBeforeTheMoveKeepsTheNewOrder() throws InterruptedException {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeItem<String> p = open("p", item("a"), item("b"), item("c"));
            TreeItem<String> q = open("q", item("d"));
            TreeViewTestSupport support = loading(loader, open("root", p, q));
            support.view.reload(p);
            TreeItem<String> a = support.item("a");
            support.view.moveItem(a, p, 2);
            loader.answer("p", null, "a", "b", "b2", "c");
            assertEquals("p b b2 c a q d", describeShown(support));

            // There and back again, to another place than before.
            support.view.reload(p);
            support.view.moveItem(a, q, 0);
            support.view.moveItem(a, p, 0);
            loader.answer("p", null, "b", "b2", "c", "a");
            assertEquals("p a b b2 c q d", describeShown(support));
        });
    }

    @Test
    void anItemTakesItsRequestAlong() throws InterruptedException {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeViewTestSupport support = loading(loader, open("root", open("p", item("x"), item("p1")), open("q", item("q1"))));
            TreeItem<String> x = support.item("x");
            x.setExpanded(true);
            assertTrue(support.view.moveItem(x, support.item("q"), 1));
            assertEquals(LoadState.LOADING, support.view.getLoadState(x));
            loader.answer("x", null, "x1", "x2");
            assertEquals("p p1 q q1 x x1 x2", describeShown(support));
        });
    }
}
