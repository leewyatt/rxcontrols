package io.github.leewyatt.rxcontrols;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Moving {@link RXTableView} columns by dragging their headers: the drop position and its
 * line, the feedback during the drag and where it is drawn, clicks that still sort,
 * groups and their children, frozen sides and the built-in columns, hidden siblings,
 * {@code reorderable}, right to left, the part of the center segment in view, scrolling
 * and a column change during the drag, and drag detection kept from the table. Each test
 * drives real (headless) layout passes and synthetic mouse events.
 */
public class RXTableViewColumnReorderTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    @Test
    public void draggingAHeaderPastTheMiddleOfANeighbourMovesTheColumnOnRelease() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2", "C3");
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            Region c2 = header(table, "C2");
            double y = middleY(c1);
            mouse(c1, MouseEvent.MOUSE_PRESSED, middleX(c1), y, true);
            mouse(c1, MouseEvent.MOUSE_DRAGGED, middleX(c2) + 5, y, false);
            pump(root);
            assertEquals(List.of("C0", "C1", "C2", "C3"), texts(table.getColumns()), "nothing moves before the drop");
            Region ghost = feedback(table, ".column-drag-header");
            assertTrue(ghost.isVisible());
            assertEquals("C1", ((Label) ghost.getChildrenUnmodifiable().get(0)).getText());
            assertTrue(feedback(table, ".column-overlay").isVisible());
            double grab = middleX(c1) - leftEdge(c1);
            assertEquals(middleX(c2) + 5 - grab, leftEdge(ghost), 1.0,
                    "the copy keeps the grab point under the pointer");
            Region overlay = feedback(table, ".column-overlay");
            assertEquals(leftEdge(c1), leftEdge(overlay), 0.5);
            assertEquals(c1.getWidth(), overlay.getWidth(), 0.5);
            assertEquals(bottomEdge(table.lookup(".header")), topEdge(overlay), 0.5,
                    "the overlay starts below the header");
            Region line = feedback(table, ".column-reorder-line");
            assertTrue(line.isVisible());
            assertEquals(rightEdge(c2), middleX(line), 1.0, "the line marks the drop after C2");
            mouse(c1, MouseEvent.MOUSE_RELEASED, middleX(c2) + 5, y, false);
            pump(root);
            assertEquals(List.of("C0", "C2", "C1", "C3"), texts(table.getColumns()));
            assertEquals(List.of("C0", "C2", "C1", "C3"), texts(table.getVisibleLeafColumns()));
            assertTrue(table.getSortOrder().isEmpty(), "a drag does not sort");
            assertFalse(ghost.isVisible());
            assertFalse(feedback(table, ".column-overlay").isVisible());
            assertFalse(line.isVisible());
        });
    }

    @Test
    public void aDropNextToItselfLeavesTheOrderAlone() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2");
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            double y = middleY(c1);
            mouse(c1, MouseEvent.MOUSE_PRESSED, middleX(c1), y, true);
            mouse(c1, MouseEvent.MOUSE_DRAGGED, middleX(c1) + 30, y, false);
            pump(root);
            assertTrue(feedback(table, ".column-drag-header").isVisible());
            assertFalse(feedback(table, ".column-reorder-line").isVisible(), "no line where nothing would move");
            mouse(c1, MouseEvent.MOUSE_RELEASED, middleX(c1) + 30, y, false);
            pump(root);
            assertEquals(List.of("C0", "C1", "C2"), texts(table.getColumns()));
            assertTrue(table.getSortOrder().isEmpty());
        });
    }

    @Test
    public void aClickThatMovesWithinTheClickToleranceStillSorts() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2");
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            double x = middleX(c1);
            double y = middleY(c1);
            mouse(c1, MouseEvent.MOUSE_PRESSED, x, y, true);
            mouse(c1, MouseEvent.MOUSE_DRAGGED, x + 2, y, true);
            pump(root);
            assertFalse(feedback(table, ".column-drag-header").isVisible());
            mouse(c1, MouseEvent.MOUSE_RELEASED, x + 2, y, true);
            pump(root);
            assertEquals(List.of("C1"), texts(table.getSortOrder()));
            assertEquals(List.of("C0", "C1", "C2"), texts(table.getColumns()));
        });
    }

    @Test
    public void theCopyOfTheHeaderStaysWithinTheHeader() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2");
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c0 = header(table, "C0");
            Region header = (Region) table.lookup(".header");
            mouse(c0, MouseEvent.MOUSE_PRESSED, middleX(c0), middleY(c0), true);
            // Half of the copy past the left edge, then past the right edge.
            mouse(c0, MouseEvent.MOUSE_DRAGGED, leftEdge(header), middleY(c0), false);
            pump(root);
            Region ghost = feedback(table, ".column-drag-header");
            assertTrue(ghost.isVisible());
            Bounds shown = ghost.localToScene(ghost.getBoundsInLocal());
            assertEquals(leftEdge(header), shown.getMinX(), 0.5, "nothing of the copy shows left of the table");
            assertTrue(shown.getWidth() > 0.0);
            mouse(c0, MouseEvent.MOUSE_DRAGGED, rightEdge(header), middleY(c0), false);
            pump(root);
            shown = ghost.localToScene(ghost.getBoundsInLocal());
            assertEquals(rightEdge(header), shown.getMaxX(), 0.5, "nothing of the copy shows right of the table");
            assertTrue(shown.getWidth() > 0.0);
            mouse(c0, MouseEvent.MOUSE_RELEASED, rightEdge(header), middleY(c0), false);
            pump(root);
            assertEquals(List.of("C1", "C2", "C0"), texts(table.getColumns()));
        });
    }

    @Test
    public void theTableDoesNotSeeADragStartInTheHeader() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2");
            int[] detected = new int[1];
            table.setOnDragDetected(event -> detected[0]++);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            mouse(c1, MouseEvent.DRAG_DETECTED, middleX(c1), middleY(c1), false);
            assertEquals(0, detected[0], "a drag in the header is the header's own");
            Node cell = table.lookup(".rx-table-cell");
            mouse(cell, MouseEvent.DRAG_DETECTED, middleX(cell), middleY(cell), false);
            assertEquals(1, detected[0], "a drag in the rows still reaches the table");
        });
    }

    @Test
    public void aNestedColumnStaysInItsGroupAndAGroupMovesWhole() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(10));
            RXTableColumn<Integer, String> group = new RXTableColumn<>("G");
            group.getColumns().addAll(List.of(column("A"), column("B")));
            table.getColumns().addAll(List.of(column("X"), group, column("Y")));
            StackPane root = host(table, 500, 300);
            pump(root);
            Region a = header(table, "A");
            drag(a, middleX(a), middleY(a), rightEdge(header(table, "Y")) + 40, root);
            assertEquals(List.of("B", "A"), texts(group.getColumns()), "dropped at the end of its group");
            assertEquals(List.of("X", "G", "Y"), texts(table.getColumns()));

            Region g = header(table, "G");
            Region yHeader = header(table, "Y");
            drag(g, middleX(g), middleY(g), middleX(yHeader) + 5, root);
            assertEquals(List.of("X", "Y", "G"), texts(table.getColumns()));
            assertEquals(List.of("X", "Y", "B", "A"), texts(table.getVisibleLeafColumns()));
        });
    }

    @Test
    public void rootColumnsMoveOnlyAmongTheColumnsFrozenAtTheSameSide() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("S1", "S2", "C0", "C1", "E1");
            table.setRowNumberColumnVisible(true);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.getColumns().get(1).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.getColumns().get(4).setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = host(table, 600, 300);
            pump(root);
            Region c1 = header(table, "C1");
            drag(c1, middleX(c1), middleY(c1), leftEdge(header(table, "S1")) - 30, root);
            assertEquals(List.of("S1", "S2", "C1", "C0", "E1"), texts(table.getColumns()),
                    "a center column stops at the start of the center");

            Region s2 = header(table, "S2");
            drag(s2, middleX(s2), middleY(s2), 2, root);
            assertEquals(List.of("S2", "S1", "C1", "C0", "E1"), texts(table.getColumns()),
                    "a frozen column drops after the row numbers, before the first frozen column of its own");
            assertEquals(RXTableColumn.FrozenSide.START, table.getColumns().get(0).getFrozenSide());

            Region e1 = header(table, "E1");
            drag(e1, middleX(e1), middleY(e1), leftEdge(header(table, "S2")), root);
            assertEquals(List.of("S2", "S1", "C1", "C0", "E1"), texts(table.getColumns()),
                    "the only column at its side has nowhere to go");
            assertEquals(RXTableColumn.FrozenSide.END, table.getColumns().get(4).getFrozenSide());

            List<RXTableColumn<Integer, ?>> leaves = new ArrayList<>(table.getVisibleLeafColumns());
            Region rowNumbers = (Region) table.lookup(".column-header.row-number-column");
            drag(rowNumbers, middleX(rowNumbers), middleY(rowNumbers), rightEdge(header(table, "C0")) - 5, root);
            assertEquals(leaves, table.getVisibleLeafColumns(), "the row numbers stay first");
        });
    }

    @Test
    public void columnsFrozenAtTheEndSwapAmongThemselves() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2", "E1", "E2");
            table.getColumns().get(3).setFrozenSide(RXTableColumn.FrozenSide.END);
            table.getColumns().get(4).setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region e1 = header(table, "E1");
            Region e2 = header(table, "E2");
            double y = middleY(e2);
            mouse(e2, MouseEvent.MOUSE_PRESSED, middleX(e2), y, true);
            mouse(e2, MouseEvent.MOUSE_DRAGGED, middleX(e1) - 5, y, false);
            pump(root);
            Region line = feedback(table, ".column-reorder-line");
            assertTrue(line.isVisible());
            assertEquals(leftEdge(e1), middleX(line), 1.0, "the line marks the drop before E1");
            mouse(e2, MouseEvent.MOUSE_RELEASED, middleX(e1) - 5, y, false);
            pump(root);
            assertEquals(List.of("C0", "C1", "C2", "E2", "E1"), texts(table.getColumns()));
        });
    }

    @Test
    public void hiddenColumnsKeepTheirPlaceBesideTheirNeighbours() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "H", "C1", "C2");
            table.getColumns().get(1).setVisible(false);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c2 = header(table, "C2");
            drag(c2, middleX(c2), middleY(c2), middleX(header(table, "C1")) - 5, root);
            assertEquals(List.of("C0", "H", "C2", "C1"), texts(table.getColumns()));
        });
    }

    @Test
    public void aColumnThatIsNotReorderableStaysButOthersDropBesideIt() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2", "C3");
            table.getColumns().get(1).setReorderable(false);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            drag(c1, middleX(c1), middleY(c1), rightEdge(header(table, "C3")), root);
            assertEquals(List.of("C0", "C1", "C2", "C3"), texts(table.getColumns()));
            assertFalse(feedback(table, ".column-drag-header").isVisible());

            Region c2 = header(table, "C2");
            drag(c2, middleX(c2), middleY(c2), middleX(c1) - 5, root);
            assertEquals(List.of("C0", "C2", "C1", "C3"), texts(table.getColumns()));
        });
    }

    @Test
    public void rightToLeftMovesTowardTheVisualLeft() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2", "C3");
            table.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            Region c2 = header(table, "C2");
            assertTrue(middleX(c2) < middleX(c1), "C2 shows to the left of C1");
            drag(c1, middleX(c1), middleY(c1), middleX(c2) - 5, root);
            assertEquals(List.of("C0", "C2", "C1", "C3"), texts(table.getColumns()));
        });
    }

    @Test
    public void aCenterColumnDropsNextToTheColumnsInView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("S", "C0", "C1", "C2", "C3", "C4", "C5", "C6", "C7");
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            StackPane root = host(table, 400, 300);
            pump(root);
            hbar(table).setValue(250);
            pump(root);
            Region c5 = header(table, "C5");
            mouse(c5, MouseEvent.MOUSE_PRESSED, middleX(c5), middleY(c5), true);
            mouse(c5, MouseEvent.MOUSE_DRAGGED, leftEdge(header(table, "S")), middleY(c5), false);
            pump(root);
            Region line = feedback(table, ".column-reorder-line");
            assertTrue(line.isVisible());
            assertEquals(rightEdge(header(table, "S")), middleX(line), 1.5, "the line stays at the edge of the view");
            mouse(c5, MouseEvent.MOUSE_RELEASED, leftEdge(header(table, "S")), middleY(c5), false);
            pump(root);
            assertEquals(List.of("S", "C0", "C1", "C2", "C5", "C3", "C4", "C6", "C7"), texts(table.getColumns()),
                    "before the first column more than half in view");
        });
    }

    @Test
    public void scrollingDuringTheDragMovesTheDrop() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("S", "C0", "C1", "C2", "C3", "C4", "C5", "C6", "C7");
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            StackPane root = host(table, 400, 300);
            pump(root);
            Region c0 = header(table, "C0");
            double y = middleY(c0);
            double x = rightEdge(header(table, "C2")) - 10;
            mouse(c0, MouseEvent.MOUSE_PRESSED, middleX(c0), y, true);
            mouse(c0, MouseEvent.MOUSE_DRAGGED, x, y, false);
            pump(root);
            Region line = feedback(table, ".column-reorder-line");
            assertEquals(rightEdge(header(table, "C2")), middleX(line), 1.0);
            // One and a half columns: the pointer is now over the first half of C4.
            hbar(table).setValue(120);
            pump(root);
            assertEquals(rightEdge(header(table, "C3")), middleX(line), 1.0, "the line follows the scrolled columns");
            mouse(c0, MouseEvent.MOUSE_RELEASED, x, y, false);
            pump(root);
            assertEquals(List.of("S", "C1", "C2", "C3", "C0", "C4", "C5", "C6", "C7"), texts(table.getColumns()));
        });
    }

    @Test
    public void aColumnChangeDuringTheDragEndsIt() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table("C0", "C1", "C2", "C3");
            StackPane root = host(table, 500, 300);
            pump(root);
            Region c1 = header(table, "C1");
            double y = middleY(c1);
            double to = middleX(header(table, "C2")) + 5;
            mouse(c1, MouseEvent.MOUSE_PRESSED, middleX(c1), y, true);
            mouse(c1, MouseEvent.MOUSE_DRAGGED, to, y, false);
            pump(root);
            table.getColumns().remove(3);
            pump(root);
            assertFalse(feedback(table, ".column-drag-header").isVisible());
            assertFalse(feedback(table, ".column-reorder-line").isVisible());
            mouse(c1, MouseEvent.MOUSE_RELEASED, to, y, false);
            pump(root);
            assertEquals(List.of("C0", "C1", "C2"), texts(table.getColumns()));
        });
    }

    // ==================== Helpers ====================

    private static RXTableView<Integer> table(String... texts) {
        RXTableView<Integer> table = new RXTableView<>(numbers(20));
        for (String text : texts) {
            table.getColumns().add(column(text));
        }
        return table;
    }

    private static RXTableColumn<Integer, String> column(String text) {
        RXTableColumn<Integer, String> column = new RXTableColumn<>(text);
        column.setPrefWidth(80);
        column.setCellValueFactory(features -> new SimpleStringProperty(text + features.getValue()));
        return column;
    }

    private static ObservableList<Integer> numbers(int count) {
        ObservableList<Integer> list = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            list.add(i);
        }
        return list;
    }

    private static List<String> texts(List<? extends RXTableColumn<?, ?>> columns) {
        List<String> texts = new ArrayList<>();
        for (RXTableColumn<?, ?> column : columns) {
            texts.add(column.getText());
        }
        return texts;
    }

    private static StackPane host(RXTableView<?> table, double w, double h) {
        StackPane root = new StackPane(table);
        new Scene(root, w, h);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    private static Region header(RXTableView<?> table, String text) {
        for (Node node : table.lookupAll(".column-header")) {
            if (node instanceof Region region && region.getParent() != null) {
                for (Node child : region.getChildrenUnmodifiable()) {
                    if (child instanceof Label label && child.getStyleClass().contains("title")
                            && text.equals(label.getText())) {
                        return region;
                    }
                }
            }
        }
        throw new AssertionError("no header " + text);
    }

    private static Region feedback(RXTableView<?> table, String selector) {
        return (Region) table.lookup(selector);
    }

    private static ScrollBar hbar(RXTableView<?> table) {
        for (Node node : table.getChildrenUnmodifiable()) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL) {
                return bar;
            }
        }
        throw new AssertionError("no horizontal scroll bar");
    }

    private static double leftEdge(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMinX();
    }

    private static double rightEdge(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMaxX();
    }

    private static double middleX(Node node) {
        return node.localToScene(node.getLayoutBounds()).getCenterX();
    }

    private static double topEdge(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMinY();
    }

    private static double bottomEdge(Node node) {
        return node.localToScene(node.getLayoutBounds()).getMaxY();
    }

    private static double middleY(Node node) {
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        return bounds.getCenterY();
    }

    // A press on the header cell, a move half way, a move to the target and a release.
    private static void drag(Region cell, double fromX, double y, double toX, Region root) {
        mouse(cell, MouseEvent.MOUSE_PRESSED, fromX, y, true);
        mouse(cell, MouseEvent.MOUSE_DRAGGED, (fromX + toX) / 2, y, false);
        pump(root);
        mouse(cell, MouseEvent.MOUSE_DRAGGED, toX, y, false);
        pump(root);
        mouse(cell, MouseEvent.MOUSE_RELEASED, toX, y, false);
        pump(root);
    }

    // Scene coordinates: the event is converted to each handler's own coordinates.
    private static void mouse(Node target, EventType<MouseEvent> type, double sceneX, double sceneY, boolean still) {
        boolean down = type == MouseEvent.MOUSE_PRESSED || type == MouseEvent.MOUSE_DRAGGED;
        target.fireEvent(new MouseEvent(type, sceneX, sceneY, sceneX, sceneY, MouseButton.PRIMARY, 1,
                false, false, false, false, down, false, false, false, false, still,
                new PickResult(target, sceneX, sceneY)));
    }

    private static void onFx(FxAction action) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError assertion) {
            throw assertion;
        }
        if (t != null) {
            throw new AssertionError(t);
        }
    }

    @FunctionalInterface
    private interface FxAction {
        void run() throws Exception;
    }
}
