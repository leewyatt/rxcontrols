package io.github.leewyatt.rxcontrols;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of the cell cursor of {@link RXTableView}: the side arrows and clicks put the
 * keyboard cursor on a cell of the cursor row ({@code focusedColumn}), the cursor follows
 * the columns as shown and scrolls its cell into view, the focus ring moves from the row
 * to that cell and stays on one cell while cells are reused, the cursor column is handed
 * on when its column goes, and a screen reader finds the cursor cell.
 */
public class RXTableViewCellCursorTest {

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
        // Pin modena so the scroll bars get a real measured breadth.
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    @Test
    public void sideArrowsMoveTheCursorFromCellToCell() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 60);
            StackPane root = host(table, 600, 300);
            pump(root);
            press(cellAt(table, 2, 1));
            pump(root);
            assertEquals(2, table.getFocusedIndex());
            assertSame(table.getColumns().get(1), table.getFocusedColumn());
            assertRingOn(table, 2, 1);
            key(table, KeyCode.RIGHT);
            pump(root);
            assertSame(table.getColumns().get(2), table.getFocusedColumn());
            assertRingOn(table, 2, 2);
            for (int i = 0; i < 3; i++) {
                key(table, KeyCode.LEFT);
            }
            pump(root);
            assertSame(table.getColumns().get(0), table.getFocusedColumn(), "the cursor stops at the first column");
            assertRingOn(table, 2, 0);
            assertEquals(List.of(2), table.getSelectionModel().getSelectedIndices(), "the selection stays");
            assertEquals(2, table.getFocusedIndex());
        });
    }

    @Test
    public void theCursorCellScrollsJustIntoView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 20, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            press(cellAt(table, 0, 4));
            pump(root);
            assertEquals(0.0, hbar(table).getValue(), 0.01, "a click does not scroll its cell into view");
            press(cellAt(table, 0, 0));
            key(table, KeyCode.RIGHT);
            pump(root);
            assertEquals(0.0, hbar(table).getValue(), 0.01, "a cell in view does not scroll");
            for (int i = 0; i < 4; i++) {
                key(table, KeyCode.RIGHT);
            }
            pump(root);
            RXTableCell<?, ?> cell = cellAt(table, 0, 5);
            assertNotNull(cell);
            assertEquals(columnsRight(table), sceneX(cell) + cell.getWidth(), 1.0, "the cell ends at the edge");
            for (int i = 0; i < 5; i++) {
                key(table, KeyCode.LEFT);
            }
            pump(root);
            assertEquals(0.0, hbar(table).getValue(), 0.01);
            assertRingOn(table, 0, 0);
        });
    }

    @Test
    public void theArrowsFollowTheColumnsAsShownAcrossFrozenSegments() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 10, 80);
            RXTableColumn<Integer, ?> start = table.getColumns().get(5);
            RXTableColumn<Integer, ?> end = table.getColumns().get(9);
            start.setFrozenSide(RXTableColumn.FrozenSide.START);
            end.setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = host(table, 500, 300);
            pump(root);
            press(cellIn(table, 0, start));
            hbar(table).setValue(hbar(table).getMax());
            pump(root);
            key(table, KeyCode.RIGHT);
            pump(root);
            assertSame(table.getColumns().get(0), table.getFocusedColumn(), "from the start segment into the center");
            assertEquals(0.0, hbar(table).getValue(), 0.01, "the center scrolls back to its first column");
            for (int i = 0; i < 7; i++) {
                key(table, KeyCode.RIGHT);
            }
            pump(root);
            assertSame(table.getColumns().get(8), table.getFocusedColumn());
            double scrolled = hbar(table).getValue();
            assertEquals(hbar(table).getMax(), scrolled, 0.01, "the last center column is in view");
            key(table, KeyCode.RIGHT);
            pump(root);
            assertSame(end, table.getFocusedColumn());
            assertEquals(scrolled, hbar(table).getValue(), 0.01, "a frozen column needs no scroll");
            key(table, KeyCode.RIGHT);
            pump(root);
            assertSame(end, table.getFocusedColumn(), "the cursor stops at the last column");
        });
    }

    @Test
    public void rightToLeftMirrorsTheArrows() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 60);
            table.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            StackPane root = host(table, 600, 300);
            pump(root);
            press(cellAt(table, 1, 1));
            key(table, KeyCode.LEFT);
            pump(root);
            assertSame(table.getColumns().get(2), table.getFocusedColumn(), "left goes toward the end");
            key(table, KeyCode.RIGHT);
            key(table, KeyCode.RIGHT);
            pump(root);
            assertSame(table.getColumns().get(0), table.getFocusedColumn());
        });
    }

    @Test
    public void theBuiltInColumnsAreNotCursorColumns() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 60);
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 700, 300);
            pump(root);
            press(cellAt(table, 0, 1));
            key(table, KeyCode.LEFT);
            key(table, KeyCode.LEFT);
            pump(root);
            assertSame(table.getColumns().get(0), table.getFocusedColumn(), "the row number column is skipped");
            press(builtInCell(table, "row-number-column", 3));
            pump(root);
            assertEquals(3, table.getFocusedIndex());
            assertSame(table.getColumns().get(0), table.getFocusedColumn(), "a press there keeps the column");
            assertRingOn(table, 3, 0);
        });
    }

    @Test
    public void withoutACursorColumnTheRowHasTheRingUntilAnArrowPutsItOnTheFirstCellInView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 20, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            key(table, KeyCode.DOWN);
            pump(root);
            assertEquals(0, table.getFocusedIndex());
            assertNull(table.getFocusedColumn());
            assertTrue(hasPseudo(rowAt(table, 0), "focused"), "the ring is on the row");
            assertTrue(focusedCells(table).isEmpty());
            hbar(table).setValue(200.0);
            pump(root);
            key(table, KeyCode.RIGHT);
            pump(root);
            assertSame(table.getColumns().get(3), table.getFocusedColumn(),
                    "C2 is scrolled partly out; C3 starts in view");
            assertEquals(200.0, hbar(table).getValue(), 0.01, "the first press does not move or scroll");
            assertRingOn(table, 0, 3);

            RXTableView<Integer> frozen = table(50, 20, 80);
            frozen.getColumns().get(7).setFrozenSide(RXTableColumn.FrozenSide.START);
            StackPane frozenRoot = host(frozen, 400, 300);
            pump(frozenRoot);
            key(frozen, KeyCode.DOWN);
            key(frozen, KeyCode.RIGHT);
            pump(frozenRoot);
            assertSame(frozen.getColumns().get(7), frozen.getFocusedColumn(), "a frozen column comes first");
        });
    }

    @Test
    public void withoutACursorRowTheArrowsScrollTheColumns() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 20, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            key(table, KeyCode.RIGHT);
            pump(root);
            assertEquals(80.0, hbar(table).getValue(), 0.01);
            assertNull(table.getFocusedColumn());

            RXTableView<Integer> empty = table(0, 20, 80);
            StackPane emptyRoot = host(empty, 400, 300);
            pump(emptyRoot);
            key(empty, KeyCode.RIGHT);
            pump(emptyRoot);
            assertEquals(80.0, hbar(empty).getValue(), 0.01, "an empty table scrolls its header");
            assertNull(empty.getFocusedColumn());
        });
    }

    @Test
    public void upAndDownKeepTheColumnAndBringItBackIntoView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 20, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            press(cellAt(table, 0, 1));
            hbar(table).setValue(hbar(table).getMax());
            pump(root);
            assertNull(cellAt(table, 0, 1), "the cursor column scrolled out");
            key(table, KeyCode.DOWN);
            pump(root);
            assertEquals(1, table.getFocusedIndex());
            assertSame(table.getColumns().get(1), table.getFocusedColumn());
            assertEquals(80.0, hbar(table).getValue(), 0.01, "the cursor cell's start is back at the edge");
            assertRingOn(table, 1, 1);
        });
    }

    @Test
    public void theRingStaysOnOneCellWhileCellsAreReused() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(500, 30, 80);
            table.getPinnedTopItems().add(2);
            StackPane root = host(table, 400, 300);
            pump(root);
            press(cellAt(table, 2, 1));
            pump(root);
            assertRingOn(table, 2, 1);
            for (double offset : new double[] {400.0, 1200.0, 40.0, 0.0}) {
                hbar(table).setValue(offset);
                pump(root);
                if (cellAt(table, 2, 1) != null) {
                    assertRingOn(table, 2, 1);
                } else {
                    assertTrue(focusedCells(table).isEmpty(), "no other cell has the ring at " + offset);
                }
            }
            table.scrollTo(300);
            pump(root);
            assertTrue(focusedCells(table).isEmpty(), "the reused rows and cells dropped the ring");
            table.scrollTo(0);
            pump(root);
            assertRingOn(table, 2, 1);
            assertFalse(hasPseudo(rowAt(table, 2), "focused"));
        });
    }

    @Test
    public void aRowCreatedForTheCursorRowShowsTheRing() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(500, 6, 60);
            StackPane root = host(table, 600, 300);
            pump(root);
            table.scrollTo(12);
            pump(root);
            press(cellAt(table, 12, 1));
            table.scrollTo(0);
            pump(root);
            assertNull(rowAt(table, 12), "the cursor row is out of view");
            // A taller table needs more rows than it has: the cursor row is bound to a new one.
            root.resize(600, 700);
            pump(root);
            assertRingOn(table, 12, 1);
        });
    }

    @Test
    public void aCursorColumnThatGoesHandsTheCursorToTheNextColumnStillShown() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 8, 60);
            List<RXTableColumn<Integer, ?>> c = new ArrayList<>(table.getColumns());
            RXTableColumn<Integer, Object> group = new RXTableColumn<>("G");
            table.getColumns().removeAll(c.get(2), c.get(3), c.get(4));
            group.getColumns().addAll(c.get(2), c.get(3), c.get(4));
            table.getColumns().add(2, group);
            StackPane root = host(table, 600, 300);
            pump(root);
            press(cellIn(table, 0, c.get(3)));
            pump(root);
            group.setVisible(false);
            pump(root);
            assertSame(c.get(5), table.getFocusedColumn(), "the first column after the hidden group");
            assertRingOn(table, 0, 2);
            table.getColumns().remove(c.get(5));
            pump(root);
            assertSame(c.get(6), table.getFocusedColumn());
            List<RXTableColumn<Integer, ?>> reordered = new ArrayList<>(table.getColumns());
            reordered.remove(c.get(6));
            reordered.add(0, c.get(6));
            table.getColumns().setAll(reordered);
            pump(root);
            assertSame(c.get(6), table.getFocusedColumn(), "a moved column keeps the cursor");
            assertRingOn(table, 0, 0);
            press(cellIn(table, 0, c.get(7)));
            pump(root);
            table.getColumns().remove(c.get(7));
            pump(root);
            assertSame(c.get(1), table.getFocusedColumn(), "the last column, with none after");
            table.getColumns().clear();
            pump(root);
            assertNull(table.getFocusedColumn());
            assertTrue(hasPseudo(rowAt(table, 0), "focused"), "the ring is back on the row");
        });
    }

    @Test
    public void aSecondaryPressMovesTheCursorColumnOnlyWhereItMovesTheCursor() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 60);
            StackPane root = host(table, 600, 300);
            pump(root);
            press(cellAt(table, 0, 1));
            pump(root);
            secondaryPress(cellAt(table, 0, 3));
            pump(root);
            assertSame(table.getColumns().get(1), table.getFocusedColumn(), "the selected row keeps it all");
            secondaryPress(cellAt(table, 2, 3));
            pump(root);
            assertEquals(2, table.getFocusedIndex());
            assertSame(table.getColumns().get(3), table.getFocusedColumn());

            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setSelectionColumnVisible(true);
            pump(root);
            List<Integer> selected = List.copyOf(table.getSelectionModel().getSelectedIndices());
            secondaryPress(cellAt(table, 4, 2));
            pump(root);
            assertEquals(4, table.getFocusedIndex());
            assertSame(table.getColumns().get(2), table.getFocusedColumn(), "with checks too");
            assertEquals(selected, table.getSelectionModel().getSelectedIndices(), "the checks stay");
            assertRingOn(table, 4, 2);
        });
    }

    @Test
    public void theLaterOfAKeyAndScrollToColumnWins() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 20, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            RXTableColumn<Integer, ?> c2 = table.getColumns().get(2);
            press(cellAt(table, 0, 1));
            pump(root);
            key(table, KeyCode.RIGHT);
            table.scrollToColumn(table.getColumns().get(15));
            pump(root);
            // A later layout pass does not bring the earlier request back.
            table.requestLayout();
            pump(root);
            assertSame(c2, table.getFocusedColumn());
            assertNotNull(cellIn(table, 0, table.getColumns().get(15)), "scrollToColumn came later");
            assertNull(cellIn(table, 0, c2));

            table.scrollToColumn(table.getColumns().get(19));
            key(table, KeyCode.DOWN);
            pump(root);
            table.requestLayout();
            pump(root);
            assertNotNull(cellIn(table, 1, c2), "the key came later");
            assertNull(cellIn(table, 1, table.getColumns().get(19)));
            assertRingOn(table, 1, 2);
        });
    }

    @Test
    public void aScreenReaderFindsTheCursorCell() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 60);
            StackPane root = host(table, 600, 300);
            pump(root);
            press(cellAt(table, 2, 3));
            pump(root);
            assertSame(cellAt(table, 2, 3), table.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void replacingTheSkinClearsTheFocusedColumn() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 60);
            StackPane root = host(table, 600, 300);
            pump(root);
            press(cellAt(table, 2, 3));
            assertSame(table.getColumns().get(3), table.getFocusedColumn());
            table.setSkin(null);
            assertNull(table.getFocusedColumn());
        });
    }

    // ==================== Helpers ====================

    private static RXTableView<Integer> table(int rows, int columns, double width) {
        RXTableView<Integer> table = new RXTableView<>(numbers(rows));
        for (int c = 0; c < columns; c++) {
            RXTableColumn<Integer, String> column = new RXTableColumn<>("C" + c);
            column.setPrefWidth(width);
            int number = c;
            column.setCellValueFactory(features -> new SimpleStringProperty("r" + features.getValue() + "c" + number));
            table.getColumns().add(column);
        }
        return table;
    }

    private static ObservableList<Integer> numbers(int count) {
        ObservableList<Integer> list = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            list.add(i);
        }
        return list;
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

    private static ScrollBar hbar(RXTableView<?> table) {
        for (Node node : table.getChildrenUnmodifiable()) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL) {
                return bar;
            }
        }
        throw new AssertionError("no horizontal scroll bar");
    }

    // The scene x where the center columns end: the body's right edge, less its scroll bar.
    private static double columnsRight(RXTableView<?> table) {
        Region viewport = (Region) table.lookup(".viewport");
        double right = sceneX(viewport) + viewport.getWidth();
        for (Node node : table.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL && bar.isVisible()) {
                right -= bar.getWidth();
            }
        }
        return right;
    }

    // The cells of the body and the pinned rows, built-in columns included.
    private static List<RXTableCell<?, ?>> cells(RXTableView<?> table) {
        List<RXTableCell<?, ?>> cells = new ArrayList<>();
        for (Node node : table.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getTableRow() != null
                    && cell.getTableRow().isVisible()) {
                cells.add(cell);
            }
        }
        return cells;
    }

    private static List<RXTableCell<?, ?>> focusedCells(RXTableView<?> table) {
        List<RXTableCell<?, ?>> focused = new ArrayList<>();
        for (RXTableCell<?, ?> cell : cells(table)) {
            if (hasPseudo(cell, "focused")) {
                focused.add(cell);
            }
        }
        return focused;
    }

    // Exactly the cell of the row and the column at the given visible index has the
    // ring, and its row does not.
    private static void assertRingOn(RXTableView<?> table, int row, int column) {
        RXTableCell<?, ?> cell = cellAt(table, row, column);
        assertNotNull(cell, "the cursor cell is in view");
        assertEquals(List.of(cell), focusedCells(table), "only the cursor cell has the ring");
        assertFalse(hasPseudo(rowAt(table, row), "focused"), "the row gives the ring to the cell");
    }

    private static RXTableRow<?> rowAt(RXTableView<?> table, int index) {
        for (Node node : table.lookupAll(".rx-table-row")) {
            if (node instanceof RXTableRow<?> row && row.isVisible() && row.getIndex() == index
                    && row.getPinnedSide() == RXTableRow.PinnedSide.NONE) {
                return row;
            }
        }
        return null;
    }

    private static RXTableCell<?, ?> cellAt(RXTableView<?> table, int row, int column) {
        return cellIn(table, row, table.getVisibleLeafColumns().get(column));
    }

    private static RXTableCell<?, ?> cellIn(RXTableView<?> table, int row, RXTableColumn<?, ?> column) {
        for (RXTableCell<?, ?> cell : cells(table)) {
            if (cell.getIndex() == row && cell.getTableColumn() == column
                    && cell.getTableRow().getPinnedSide() == RXTableRow.PinnedSide.NONE) {
                return cell;
            }
        }
        return null;
    }

    private static RXTableCell<?, ?> builtInCell(RXTableView<?> table, String styleClass, int row) {
        for (RXTableCell<?, ?> cell : cells(table)) {
            if (cell.getStyleClass().contains(styleClass) && cell.getIndex() == row) {
                return cell;
            }
        }
        throw new AssertionError("no " + styleClass + " cell in row " + row);
    }

    private static double sceneX(Node node) {
        return node.localToScene(0, 0).getX();
    }

    private static boolean hasPseudo(Node node, String name) {
        return node.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals(name));
    }

    private static void press(Node target) {
        assertNotNull(target, "a press target");
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void secondaryPress(Node target) {
        assertNotNull(target, "a press target");
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.SECONDARY, 1,
                false, false, false, false, false, false, true, false, true, true,
                new PickResult(target, 5, 5)));
    }

    private static void key(Node target, KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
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
