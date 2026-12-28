package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.skins.RXTreeViewSkin;
import javafx.collections.ObservableList;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.TreeItem;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.ROW;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.items;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A branch that opens or closes bit by bit, and everything that puts the rows in place at once. */
class RXTreeViewAnimationTest {

    // Long enough to look at a state on the way, however slow the machine is.
    private static final Duration SLOW = Duration.seconds(3.0);
    private static final Duration FAST = Duration.millis(60.0);
    private static final long ON_THE_WAY = 400;
    private static final long OVER = 300;

    private final List<Stage> stages = new ArrayList<>();
    private TreeViewTestSupport tree;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    @AfterEach
    void hideWindows() throws InterruptedException {
        runFx(() -> stages.forEach(Stage::hide));
    }

    /** root, first, small with five children, z0, z1 ... in a window. */
    private void show(Duration duration) throws Exception {
        TreeItem<String> small = closed("small");
        small.getChildren().addAll(items("s", 5));
        TreeItem<String> root = open("root", item("first"), small);
        root.getChildren().addAll(items("z", 30));
        show(root, duration);
    }

    private void show(TreeItem<String> root, Duration duration) throws Exception {
        tree = onFx(() -> {
            TreeViewTestSupport support = new TreeViewTestSupport(root);
            support.view.setAnimationDuration(duration);
            Stage stage = new Stage();
            stage.setOpacity(0.0);
            stage.setScene(support.scene);
            stage.show();
            stages.add(stage);
            return support;
        });
        waitPulses(100);
    }

    private void layOut(Runnable change) throws InterruptedException {
        runFx(() -> {
            change.run();
            tree.layout();
        });
    }

    private double top(String text) throws Exception {
        return onFx(() -> tree.top(text));
    }

    private static double arrowAngle(RXTreeCell<String> cell) {
        Node arrow = cell.lookup(".arrow");
        return arrow.getRotate() + ((Rotate) arrow.getTransforms().get(0)).getAngle();
    }

    private double arrowAngle(String text) throws Exception {
        return onFx(() -> arrowAngle(tree.cell(text)));
    }

    /** Every row is where it belongs, all of them are there, and nothing is left at the arrows. */
    private void assertSettled() throws InterruptedException {
        runFx(() -> {
            // What the style sheets say about the arrows arrives with the next pass.
            tree.layout();
            List<RXTreeCell<String>> cells = tree.cells();
            double offset = tree.scrollBar().getValue();
            int first = (int) Math.floor(offset / ROW);
            for (int i = 0; i < cells.size(); i++) {
                RXTreeCell<String> cell = cells.get(i);
                assertEquals(first + i, cell.getIndex());
                assertEquals(cell.getIndex() * ROW - offset, cell.getLayoutY(), 0.5, cell.getText());
                assertEquals(TreeViewTestSupport.is(cell, "expanded") ? 90.0 : 0.0, arrowAngle(cell), 0.0);
            }
            double rowsBelow = TreeViewAccess.rows(tree.view).size() - first;
            assertEquals(Math.min(rowsBelow, Math.ceil((offset + 10 * ROW) / ROW) - first), cells.size());
        });
    }

    @Test
    void withoutAnimationTheRowsAreInPlaceAtOnce() throws Exception {
        show(SLOW);
        List<String> events = new ArrayList<>();
        runFx(() -> {
            tree.view.setAnimated(false);
            tree.view.getRoot().addEventHandler(TreeItem.<String>branchExpandedEvent(),
                    event -> events.add("open " + event.getTreeItem().getValue()));
            tree.view.getRoot().addEventHandler(TreeItem.<String>branchCollapsedEvent(),
                    event -> events.add("close " + event.getTreeItem().getValue()));
        });
        layOut(() -> tree.item("small").setExpanded(true));
        assertSettled();
        assertEquals("root first small s0 s1 s2 s3 s4 z0 z1", onFx(tree::shown));
        layOut(() -> tree.item("small").setExpanded(false));
        assertSettled();
        assertEquals(List.of("open small", "close small"), events);
    }

    @Test
    void noDurationIsNoAnimation() throws Exception {
        for (Duration none : new Duration[]{null, Duration.ZERO, Duration.millis(-1.0)}) {
            show(none);
            layOut(() -> tree.item("small").setExpanded(true));
            assertSettled();
        }
    }

    @Test
    void theRowsBehindMakeRoomBitByBit() throws Exception {
        show(SLOW);
        runFx(() -> {
            tree.item("small").setExpanded(true);
            assertEquals(38, TreeViewAccess.rows(tree.view).size(), "the rows do not wait");
            tree.layout();
            assertEquals("root first small z0 z1 z2 z3 z4 z5 z6", tree.shown());
            assertEquals(3 * ROW, tree.top("z0"), 0.5);
        });
        assertEquals(0.0, arrowAngle("small"), 1.0);
        waitPulses(ON_THE_WAY);
        double onTheWay = top("z0");
        assertTrue(onTheWay > 3 * ROW + 1.0 && onTheWay < 8 * ROW - 1.0, "at " + onTheWay);
        double angle = arrowAngle("small");
        assertTrue(angle > 0.5 && angle < 89.0, "at " + angle);
        waitPulses(ON_THE_WAY);
        runFx(() -> {
            assertEquals(28 * ROW, tree.scrollBar().getMax(), 0.5, "the scroll bar does not wait");
            // Rows show one after the other above the edge, and never on top of those behind it.
            double edge = tree.top("z0");
            for (int i = 0; i < 5; i++) {
                RXTreeCell<String> child = tree.cell("s" + i);
                assertEquals((4 + i) * ROW <= edge, child != null, "s" + i + " with the edge at " + edge);
            }
        });
        // Whatever the time is: at the end everything is in place.
        layOut(() -> tree.view.setAnimated(false));
        assertSettled();
    }

    @Test
    void itEndsByItself() throws Exception {
        show(FAST);
        runFx(() -> tree.item("small").setExpanded(true));
        waitPulses(OVER);
        assertSettled();
        assertEquals("root first small s0 s1 s2 s3 s4 z0 z1", onFx(tree::shown));
        runFx(() -> tree.item("small").setExpanded(false));
        waitPulses(OVER);
        assertSettled();
        assertEquals("root first small z0 z1 z2 z3 z4 z5 z6", onFx(tree::shown));
    }

    @Test
    void aBranchTurnsBackFromWhereItIs() throws Exception {
        show(SLOW);
        runFx(() -> tree.item("small").setExpanded(true));
        waitPulses(2 * ON_THE_WAY);
        double before = onFx(() -> {
            double edge = tree.top("z0");
            double angle = arrowAngle(tree.cell("small"));
            assertTrue(edge > 3 * ROW + 1.0);
            tree.item("small").setExpanded(false);
            tree.layout();
            assertEquals(edge, tree.top("z0"), 0.5);
            // Also once the style sheets know that the branch is closed.
            tree.layout();
            assertEquals(angle, arrowAngle(tree.cell("small")), 0.5);
            return edge;
        });
        waitPulses(ON_THE_WAY);
        assertTrue(top("z0") < before);
        runFx(() -> {
            double edge = tree.top("z0");
            tree.item("small").setExpanded(true);
            tree.layout();
            assertEquals(edge, tree.top("z0"), 0.5);
        });
        layOut(() -> tree.view.setAnimated(false));
        assertSettled();
    }

    @Test
    void whateverElseChangesTheViewEndsIt() throws Exception {
        List<Consumer<TreeViewTestSupport>> changes = List.of(
                support -> support.view.setAnimated(false),
                support -> support.scrollBar().setValue(40.0),
                support -> support.view.scrollTo(support.item("z9")),
                support -> support.view.scrollTo(support.item("root")),
                support -> support.view.getRoot().getChildren().remove(support.item("z2")),
                support -> support.view.getRoot().getChildren().add(0, item("new")),
                support -> support.view.setFilter(item -> !item.getValue().equals("s1")));
        for (Consumer<TreeViewTestSupport> change : changes) {
            for (boolean opens : new boolean[]{true, false}) {
                show(SLOW);
                if (!opens) {
                    layOut(() -> {
                        tree.view.setAnimated(false);
                        tree.item("small").setExpanded(true);
                    });
                    runFx(() -> tree.view.setAnimated(true));
                }
                runFx(() -> tree.item("small").setExpanded(opens));
                waitPulses(200);
                assertTrue(Math.abs(top("z0") - (opens ? 8 : 3) * ROW) > 1.0, "still on its way");
                layOut(() -> change.accept(tree));
                assertSettled();
            }
        }
    }

    @Test
    void quickTogglesAndScrollsLeaveNothingBehind() throws Exception {
        show(FAST);
        for (int i = 0; i < 12; i++) {
            int step = i;
            layOut(() -> tree.item("small").setExpanded(step % 2 == 0));
            layOut(() -> tree.scrollBar().setValue((step % 4 + 1) * 37.0));
            assertSettled();
        }
        // Two changes before the rows are laid out are no opening branch.
        layOut(() -> {
            tree.scrollBar().setValue(0.0);
            tree.item("small").setExpanded(true);
        });
        layOut(() -> tree.view.setAnimationDuration(SLOW));
        layOut(() -> {
            tree.item("small").setExpanded(false);
            tree.item("small").setExpanded(true);
        });
        assertSettled();
        layOut(() -> {
            tree.item("small").setExpanded(false);
            tree.item("z0").getChildren().add(item("y"));
        });
        layOut(() -> {
            tree.item("small").setExpanded(true);
            tree.item("z0").setExpanded(true);
        });
        assertSettled();
        layOut(() -> {
            tree.item("small").setExpanded(false);
            tree.item("small").getChildren().add(item("s5"));
            tree.view.getRoot().getChildren().remove(tree.item("first"));
        });
        assertSettled();
    }

    @Test
    void anItemThatCreatesItsChildrenWhenItIsOpenedIsAnimatedToo() throws Exception {
        TreeItem<String> folder = new TreeItem<>("folder") {
            private boolean created;

            @Override
            public boolean isLeaf() {
                return false;
            }

            @Override
            public ObservableList<TreeItem<String>> getChildren() {
                if (!created) {
                    created = true;
                    super.getChildren().setAll(items("f", 5));
                }
                return super.getChildren();
            }
        };
        show(open("root", folder, item("last")), SLOW);
        layOut(() -> tree.item("root").getChildren().get(0).setExpanded(true));
        assertEquals(2 * ROW, top("last"), 6.0);
        assertEquals(8, (int) onFx(() -> TreeViewAccess.rows(tree.view).size()));
    }

    @Test
    void onlyWhatComesAfterSwitchingItOnIsAnimated() throws Exception {
        show(SLOW);
        layOut(() -> {
            tree.view.setAnimated(false);
            tree.item("small").setExpanded(true);
            tree.view.setAnimated(true);
        });
        assertSettled();
        layOut(() -> tree.item("small").setExpanded(false));
        assertEquals(8 * ROW, top("z0"), 6.0);
    }

    @Test
    void aLongBranchTakesNoMoreCellsThanAShortOne() throws Exception {
        TreeItem<String> large = closed("large");
        large.getChildren().addAll(items("l", 5000));
        TreeItem<String> root = open("root", item("first"), large);
        root.getChildren().addAll(items("z", 30));
        show(root, SLOW);
        runFx(() -> large.setExpanded(true));
        waitPulses(2 * ON_THE_WAY);
        runFx(() -> {
            assertNotNull(tree.cell("z0"), "still on its way");
            assertNotNull(tree.cell("l0"));
            assertTrue(tree.view.lookupAll(".rx-tree-cell").size() <= 12);
        });
        layOut(() -> tree.view.setAnimated(false));
        assertSettled();
        assertEquals("root first large l0 l1 l2 l3 l4 l5 l6", onFx(tree::shown));
    }

    @Test
    void closingAtTheEndLetsTheRowsAboveSlideIn() throws Exception {
        TreeItem<String> last = open("last");
        last.getChildren().addAll(items("l", 20));
        TreeItem<String> root = open("root");
        root.getChildren().addAll(items("a", 20));
        root.getChildren().add(last);
        show(root, SLOW);
        layOut(() -> tree.scrollBar().setValue(20 * ROW));
        assertEquals(ROW, top("last"), 0.5);
        layOut(() -> last.setExpanded(false));
        assertEquals(ROW, top("last"), 6.0, "no jump at the start");
        waitPulses(2 * ON_THE_WAY);
        double onTheWay = top("last");
        assertTrue(onTheWay > ROW + 1.0 && onTheWay < 9 * ROW - 1.0, "at " + onTheWay);
        layOut(() -> tree.view.setAnimated(false));
        assertSettled();
        assertEquals(9 * ROW, top("last"), 0.5);
    }

    @Test
    void aBranchOutOfViewMovesNothing() throws Exception {
        show(SLOW);
        layOut(() -> tree.scrollBar().setValue(6 * ROW));
        double before = top("z5");
        layOut(() -> tree.item("small").setExpanded(true));
        assertEquals(before, top("z5"), 0.5);
        assertSettled();
        layOut(() -> tree.item("small").setExpanded(false));
        assertEquals(before, top("z5"), 0.5);
        assertSettled();
    }

    @Test
    void aDragFindsTheRowsWhereTheyAreShown() throws Exception {
        show(SLOW);
        List<String> moves = new ArrayList<>();
        runFx(() -> {
            tree.view.setItemDragEnabled(true);
            tree.view.setOnItemMoved(event -> moves.add(event.getMove().getPosition() + " "
                    + event.getMove().getTarget().getValue()));
            tree.item("small").setExpanded(true);
        });
        waitPulses(2 * ON_THE_WAY);
        runFx(() -> {
            RXTreeCell<String> cell = tree.cell("z1");
            assertTrue(cell.getLayoutY() < 9 * ROW - 1.0, "still on its way");
            Point2D from = tree.cell("first").localToScene(60.0, ROW / 2.0);
            // Near the upper edge of the row that is on its way.
            Point2D to = cell.localToScene(60.0, 3.0);
            tree.mouse(MouseEvent.MOUSE_PRESSED, from, MouseButton.PRIMARY, 1);
            tree.mouse(MouseEvent.MOUSE_DRAGGED, to, MouseButton.PRIMARY, 1);
            assertEquals(cell.getLayoutY(), tree.view.lookup(".drop-line").getLayoutY() + 1.0, 1.0);
            tree.mouse(MouseEvent.MOUSE_RELEASED, to, MouseButton.PRIMARY, 1);
        });
        assertEquals(List.of("BEFORE z1"), moves);
    }

    @Test
    void theNextPageIsAskedForAfterwards() throws Exception {
        show(Duration.millis(500.0));
        TreeTestLoader loader = new TreeTestLoader();
        layOut(() -> {
            tree.view.setBranchFilter(item -> item.getValue().startsWith("small"));
            tree.view.setItemKeyFactory(value -> value);
            tree.view.setChildrenLoader(loader);
            tree.view.reload(tree.item("small"));
        });
        runFx(() -> loader.answer("small", 5, "s0", "s1", "s2", "s3", "s4"));
        runFx(() -> tree.item("small").setExpanded(true));
        waitPulses(150);
        assertEquals("small", loader.asked(), "an answer would end the animation");
        waitPulses(800);
        assertEquals("small small@5", loader.asked());
    }

    @Test
    void anotherSkinStartsInPlace() throws Exception {
        show(SLOW);
        runFx(() -> tree.item("small").setExpanded(true));
        waitPulses(200);
        WeakReference<Node> oldViewport = onFx(() -> new WeakReference<>(tree.view.lookup(".viewport")));
        layOut(() -> tree.view.setSkin(new RXTreeViewSkin<>(tree.view) { }));
        assertSettled();
        // Long before the animation would have been over.
        RXTreeViewTest.assertReleased(oldViewport);
        assertSettled();
    }

    @Test
    void aViewIsReleasedWhileABranchOpens() throws Exception {
        show(FAST);
        TreeItem<String> root = onFx(() -> tree.view.getRoot());
        WeakReference<RXTreeView<String>> view = onFx(() -> {
            tree.item("small").setExpanded(true);
            tree.layout();
            // The window stays: JavaFX keeps the one that was closed last for a while.
            tree.root.getChildren().clear();
            return new WeakReference<>(tree.view);
        });
        tree = null;
        RXTreeViewTest.assertReleased(view);
        assertNotNull(root);
    }

    @Test
    void aSynchronousAnswerIsNoAnimation() throws Exception {
        show(SLOW);
        layOut(() -> {
            tree.view.setBranchFilter(item -> item.getValue().equals("z0"));
            tree.view.setChildrenLoader(request ->
                    CompletableFuture.completedFuture(new Page<>(items("n", 3), null)));
        });
        layOut(() -> tree.item("z0").setExpanded(true));
        assertSettled();
        assertEquals("root first small z0 n0 n1 n2 z1 z2 z3", onFx(tree::shown));
        assertNull(onFx(tree::statusRow));
    }
}
