package io.github.leewyatt.rxcontrols;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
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
 * Row-level features of {@link RXTableView}: the row number and selection columns and
 * their click and key rules, copying the selected rows as tab-separated text, and the
 * answers to assistive technologies by row and column. Each test drives real (headless)
 * layout passes.
 */
public class RXTableViewRowFeaturesTest {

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

    // ==================== Row number column ====================

    @Test
    public void rowNumbersShowTheIndexAndWidenWithTheCount() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(9, 3, 80);
            table.setRowNumberColumnVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            List<RXTableCell<?, ?>> numbers = builtInCells(table, "row-number-column");
            assertEquals(9, numbers.size());
            for (RXTableCell<?, ?> cell : numbers) {
                assertEquals(Integer.toString(cell.getIndex() + 1), cell.getText());
                assertEquals("start-segment", cell.getParent().getStyleClass().get(0));
                assertTrue(sceneX(cell) < sceneX(cellAt(table, cell.getIndex(), 0)), "before the first column");
            }
            double narrow = numbers.get(0).getWidth();
            assertTrue(narrow > 0);

            table.setItems(numbers(100_000));
            pump(root);
            RXTableCell<?, ?> first = builtInCells(table, "row-number-column").get(0);
            assertTrue(first.getWidth() > narrow, "six digits need more room than one");
            assertColumnsAligned(table);

            table.setRowNumberColumnVisible(false);
            pump(root);
            assertTrue(builtInCells(table, "row-number-column").isEmpty());
            assertEquals(sceneX(table.lookup(".viewport")), sceneX(cellAt(table, 0, 0)), 1e-6);
        });
    }

    @Test
    public void everyRowNumberShowsInFull() throws Exception {
        onFx(() -> {
            // Counts whose own digits are narrower than those of smaller numbers in fonts
            // with proportional digits ("111" against "106").
            for (int count : new int[] {11, 111, 211}) {
                RXTableView<Integer> table = table(count, 2, 80);
                table.setRowNumberColumnVisible(true);
                StackPane root = host(table, 400, 300);
                pump(root);
                for (int at = 0; at < count; at += 5) {
                    table.scrollTo(at);
                    pump(root);
                    for (RXTableCell<?, ?> cell : builtInCells(table, "row-number-column")) {
                        Text shown = (Text) cell.lookup(".text");
                        assertEquals(cell.getText(), shown.getText(), count + " rows");
                    }
                }
            }
        });
    }

    @Test
    public void aTableSizedByItsParentCountsTheBuiltInColumnsFromTheFirstPass() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(99, 3, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            HBox root = new HBox(table);
            new Scene(root, 900, 400);
            root.applyCss();
            root.layout();
            double first = table.getWidth();
            pump(root);
            assertEquals(table.getWidth(), first, 1e-6, "the first pass already had the built-in columns");

            table.getItems().add(99);
            root.applyCss();
            root.layout();
            assertTrue(table.getWidth() > first, "a third digit widens the table");
            assertFalse(hbar(table).isVisible(), "the wider row numbers fit without scrolling");
        });
    }

    // ==================== Selection column ====================

    @Test
    public void theSelectionColumnFollowsTheSelectionBothWays() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(6, 3, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            List<RXTableCell<?, ?>> checks = builtInCells(table, "selection-column");
            assertEquals(6, checks.size());
            assertTrue(sceneX(builtInCells(table, "row-number-column").get(0)) < sceneX(checks.get(0)),
                    "the row numbers come first");
            CheckBox all = selectAll(table);
            assertNotNull(all);
            assertFalse(all.isSelected());
            assertFalse(all.isIndeterminate());

            table.getSelectionModel().selectIndices(1, 3);
            pump(root);
            for (RXTableCell<?, ?> cell : builtInCells(table, "selection-column")) {
                boolean selected = cell.getIndex() == 1 || cell.getIndex() == 3;
                assertEquals(selected, ((CheckBox) cell.getGraphic()).isSelected(), "row " + cell.getIndex());
            }
            assertTrue(all.isIndeterminate());

            table.getSelectionModel().selectAll();
            assertTrue(all.isSelected());
            assertFalse(all.isIndeterminate());
            table.getItems().add(6);
            assertTrue(all.isIndeterminate(), "a new row is not selected");

            all.fire();
            assertEquals(7, table.getSelectionModel().getSelectedIndices().size(), "some selected: select all");
            assertTrue(all.isSelected());
            assertFalse(all.isIndeterminate());
            all.fire();
            assertTrue(table.getSelectionModel().getSelectedIndices().isEmpty(), "all selected: select none");
            assertFalse(all.isSelected());
            all.fire();
            assertEquals(7, table.getSelectionModel().getSelectedIndices().size());
            pump(root);
            for (RXTableCell<?, ?> cell : builtInCells(table, "selection-column")) {
                assertTrue(((CheckBox) cell.getGraphic()).isSelected());
            }
        });
    }

    @Test
    public void aPlainClickChecksRowsWhileTheSelectionColumnShows() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(20, 3, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 400, 500);
            pump(root);
            press(cellAt(table, 1, 0), MouseButton.PRIMARY, false, false);
            press(cellAt(table, 3, 2), MouseButton.PRIMARY, false, false);
            press(builtInCell(table, "selection-column", 5), MouseButton.PRIMARY, false, false);
            assertEquals(List.of(1, 3, 5), sortedSelection(table), "earlier checks stay");
            press(cellAt(table, 3, 1), MouseButton.PRIMARY, false, false);
            assertEquals(List.of(1, 5), sortedSelection(table));
            assertEquals(3, table.getFocusedIndex());

            key(table, KeyCode.DOWN, false, false);
            key(table, KeyCode.DOWN, false, false);
            assertEquals(5, table.getFocusedIndex());
            assertEquals(List.of(1, 5), sortedSelection(table), "a plain arrow only moves the cursor");
            key(table, KeyCode.SPACE, false, false);
            assertEquals(List.of(1), sortedSelection(table));

            press(cellAt(table, 8, 0), MouseButton.SECONDARY, false, false);
            assertEquals(8, table.getFocusedIndex());
            assertEquals(List.of(1), sortedSelection(table), "a secondary press leaves the checks");

            press(cellAt(table, 10, 0), MouseButton.PRIMARY, true, false);
            assertEquals(List.of(8, 9, 10), sortedSelection(table), "Shift still selects a range");

            table.setSelectionColumnVisible(false);
            press(cellAt(table, 2, 0), MouseButton.PRIMARY, false, false);
            assertEquals(List.of(2), sortedSelection(table), "without the column a click replaces");
            key(table, KeyCode.DOWN, false, false);
            assertEquals(List.of(3), sortedSelection(table), "and an arrow selects");
        });
    }

    @Test
    public void singleSelectionShowsNoHeaderCheckBox() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            assertNull(selectAll(table));
            press(cellAt(table, 1, 0), MouseButton.PRIMARY, false, false);
            press(cellAt(table, 4, 0), MouseButton.PRIMARY, false, false);
            assertEquals(List.of(4), sortedSelection(table), "a click replaces in single selection");
            key(table, KeyCode.DOWN, false, false);
            assertEquals(List.of(5), sortedSelection(table));

            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(root);
            assertNotNull(selectAll(table));
            table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
            pump(root);
            assertNull(selectAll(table));
        });
    }

    @Test
    public void builtInColumnsScrollWithAnAbandonedStartSegment() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 4, 120);
            table.getColumns().get(0).setPrefWidth(400);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 300, 300);
            pump(root);
            RXTableCell<?, ?> number = builtInCell(table, "row-number-column", 0);
            RXTableCell<?, ?> check = builtInCell(table, "selection-column", 0);
            assertEquals("center-segment", number.getParent().getStyleClass().get(0));
            assertEquals("center-segment", check.getParent().getStyleClass().get(0));
            double before = sceneX(cellAt(table, 0, 0));
            hbar(table).setValue(20);
            pump(root);
            assertEquals(before - 20, sceneX(cellAt(table, 0, 0)), 1e-6);
            assertEquals(sceneX(cellAt(table, 0, 0)) - check.getWidth(), sceneX(builtInCell(table, "selection-column", 0)), 1e-6,
                    "the selection column moves with the columns");

            root.resize(900, 300);
            pump(root);
            assertEquals("start-segment", builtInCell(table, "row-number-column", 0).getParent().getStyleClass().get(0));
        });
    }

    // ==================== Copy ====================

    @Test
    public void copyWritesTheSelectedRowsAsTabSeparatedText() throws Exception {
        AtomicReference<String> copied = new AtomicReference<>();
        AtomicReference<String> byKey = new AtomicReference<>();
        AtomicReference<String> untouched = new AtomicReference<>();
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(5));
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            RXTableColumn<Integer, Integer> amount = new RXTableColumn<>("Amount");
            amount.setCellValueFactory(features -> new SimpleObjectProperty<>(features.getValue() * 10));
            amount.setConverter(new StringConverter<>() {
                @Override
                public String toString(Integer value) {
                    return "#" + value;
                }

                @Override
                public Integer fromString(String text) {
                    throw new UnsupportedOperationException();
                }
            });
            RXTableColumn<Integer, String> note = new RXTableColumn<>("Note");
            note.setCellValueFactory(features -> new SimpleStringProperty(switch (features.getValue()) {
                case 1 -> "a\tb";
                case 3 -> "say \"hi\"\nthere";
                default -> null;
            }));
            RXTableColumn<Integer, String> hidden = new RXTableColumn<>("Hidden");
            hidden.setCellValueFactory(features -> new SimpleStringProperty("x"));
            hidden.setVisible(false);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("Group");
            group.getColumns().add(column("G0", 0, 60));
            group.getColumns().add(column("G1", 1, 60));
            table.getColumns().addAll(List.of(amount, hidden, group, note));
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 500, 300);
            pump(root);

            table.getSelectionModel().selectIndices(3, 1);
            table.copy();
            copied.set(Clipboard.getSystemClipboard().getString());

            table.getSelectionModel().clearAndSelect(0);
            key(table, KeyCode.C, false, true);
            byKey.set(Clipboard.getSystemClipboard().getString());

            ClipboardContent sentinel = new ClipboardContent();
            sentinel.putString("sentinel");
            Clipboard.getSystemClipboard().setContent(sentinel);
            table.getSelectionModel().clearSelection();
            key(table, KeyCode.C, false, true);
            untouched.set(Clipboard.getSystemClipboard().getString());
        });
        assertEquals("#10\tr1c0\tr1c1\t\"a\tb\"\n#30\tr3c0\tr3c1\t\"say \"\"hi\"\"\nthere\"", copied.get());
        assertEquals("#0\tr0c0\tr0c1\t", byKey.get());
        assertEquals("sentinel", untouched.get(), "nothing selected, nothing copied");
    }

    @Test
    public void copyKeepsALineForEveryRowWithEmptyFields() throws Exception {
        AtomicReference<String> copied = new AtomicReference<>();
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(4));
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            RXTableColumn<Integer, String> note = new RXTableColumn<>("Note");
            note.setCellValueFactory(features -> new SimpleStringProperty(
                    features.getValue() < 2 ? null : "v" + features.getValue()));
            table.getColumns().add(note);
            StackPane root = host(table, 300, 300);
            pump(root);
            table.getSelectionModel().selectAll();
            table.copy();
            copied.set(Clipboard.getSystemClipboard().getString());
        });
        assertEquals("\n\nv2\nv3", copied.get());
    }

    // ==================== Accessibility ====================

    @Test
    public void assistiveTechnologiesReachCellsByRowAndColumn() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 3, 80);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("Group");
            group.getColumns().add(column("G0", 3, 80));
            table.getColumns().add(group);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 500, 300);
            pump(root);

            assertSame(cellAt(table, 2, 1), table.queryAccessibleAttribute(AccessibleAttribute.CELL_AT_ROW_COLUMN, 2, 1));
            assertSame(cellAt(table, 2, 3), table.queryAccessibleAttribute(AccessibleAttribute.CELL_AT_ROW_COLUMN, 2, 3));
            assertNull(table.queryAccessibleAttribute(AccessibleAttribute.CELL_AT_ROW_COLUMN, 2, 4));
            assertNull(table.queryAccessibleAttribute(AccessibleAttribute.CELL_AT_ROW_COLUMN, 29, 0),
                    "a row out of view has no node");
            assertSame(rowAt(table, 3), table.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, 3));
            assertEquals(1, cellAt(table, 2, 1).queryAccessibleAttribute(AccessibleAttribute.COLUMN_INDEX));
            assertEquals(2, cellAt(table, 2, 1).queryAccessibleAttribute(AccessibleAttribute.ROW_INDEX));
            assertNull(builtInCell(table, "row-number-column", 2).queryAccessibleAttribute(AccessibleAttribute.COLUMN_INDEX),
                    "the built-in columns are not counted");
            assertEquals(4, table.queryAccessibleAttribute(AccessibleAttribute.COLUMN_COUNT));

            Node header = (Node) table.queryAccessibleAttribute(AccessibleAttribute.COLUMN_AT_INDEX, 3);
            assertSame(header(table, "G0"), header);
            assertEquals(AccessibleRole.TABLE_COLUMN, header.getAccessibleRole());
            assertEquals("G0", header.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals(3, header.queryAccessibleAttribute(AccessibleAttribute.INDEX));
            assertNull(header(table, "Group").queryAccessibleAttribute(AccessibleAttribute.INDEX));
            assertSame(table.lookup(".header"), table.queryAccessibleAttribute(AccessibleAttribute.HEADER));

            table.getSelectionModel().selectIndices(4, 6);
            pump(root);
            assertSame(cellAt(table, 6, 0), table.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            @SuppressWarnings("unchecked")
            List<Node> selected = (List<Node>) table.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS);
            assertEquals(List.of(cellAt(table, 4, 0), cellAt(table, 6, 0)), selected);

            root.resize(250, 300);
            pump(root);
            hbar(table).setValue(hbar(table).getMax());
            pump(root);
            assertNull(cellAt(table, 6, 0), "the first column scrolled out");
            assertSame(rowAt(table, 6), table.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "the row stands in for a cell out of view");
        });
    }

    @Test
    public void aScreenReaderPressOnARowCheckBoxSelectsTheRow() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            table.getSelectionModel().select(1);
            CheckBox box = (CheckBox) builtInCell(table, "selection-column", 3).getGraphic();
            box.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(1, 3), sortedSelection(table));
            assertTrue(box.isSelected());
            assertEquals(3, table.getFocusedIndex(), "the cursor moves to the pressed row");
            box.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(1), sortedSelection(table));
            assertFalse(box.isSelected());
            assertEquals(3, table.getFocusedIndex(), "unchecking leaves the cursor on the row, as a click does");

            table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
            box.executeAccessibleAction(AccessibleAction.FIRE);
            box.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(3), sortedSelection(table), "single selection never empties");
            assertTrue(box.isSelected());
        });
    }

    @Test
    public void aScreenReaderPressOnARowCheckBoxSelectsTheItemItsRowShows() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            // Until the next layout pass binds the rows again, the check box is in the
            // row that shows the item 3.
            CheckBox box = (CheckBox) builtInCell(table, "selection-column", 3).getGraphic();
            table.getItems().add(0, 100);
            box.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(4), sortedSelection(table), "the item is one index down");

            pump(root);
            table.getSelectionModel().clearSelection();
            box = (CheckBox) builtInCell(table, "selection-column", 3).getGraphic();
            table.getItems().remove(3);
            box.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(), sortedSelection(table), "the item that came to its index is not selected");
        });
    }

    @Test
    public void aScreenReaderPressOnARowCheckBoxSelectsItsItemWhenAListenerOfTheCursorRemovesARow() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            table.setSelectionColumnVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            table.getSelectionModel().select(0);
            table.focusedIndexProperty().addListener((observable, old, now) -> {
                if (old.intValue() == 0 && table.getItems().get(0) == 0) {
                    table.getItems().remove(0);
                }
            });
            CheckBox box = (CheckBox) builtInCell(table, "selection-column", 3).getGraphic();
            box.executeAccessibleAction(AccessibleAction.FIRE);
            assertTrue(table.getSelectionModel().getSelectedItems().contains(3));
            assertFalse(table.getSelectionModel().getSelectedItems().contains(4));
        });
    }

    // ==================== Helpers ====================

    private static RXTableView<Integer> table(int rows, int columns, double width) {
        RXTableView<Integer> table = new RXTableView<>(numbers(rows));
        for (int c = 0; c < columns; c++) {
            table.getColumns().add(column("C" + c, c, width));
        }
        return table;
    }

    private static RXTableColumn<Integer, String> column(String text, int number, double width) {
        RXTableColumn<Integer, String> column = new RXTableColumn<>(text);
        column.setPrefWidth(width);
        column.setCellValueFactory(features -> new SimpleStringProperty("r" + features.getValue() + "c" + number));
        return column;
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

    private static Region header(RXTableView<?> table, String text) {
        for (Node node : table.lookupAll(".column-header")) {
            if (node instanceof Region region && region.getParent() != null) {
                for (Node child : region.getChildrenUnmodifiable()) {
                    if (child instanceof Label label && text.equals(label.getText())) {
                        return region;
                    }
                }
            }
        }
        return null;
    }

    private static CheckBox selectAll(RXTableView<?> table) {
        Node header = table.lookup(".column-header.selection-column");
        return header == null ? null : (CheckBox) ((Label) ((Region) header).getChildrenUnmodifiable().get(0)).getGraphic();
    }

    // The cells shown in rows in view, in row order.
    private static List<RXTableCell<?, ?>> cells(RXTableView<?> table) {
        List<RXTableCell<?, ?>> cells = new ArrayList<>();
        for (Node node : table.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getParent() != null && cell.getTableRow() != null
                    && cell.getTableRow().isVisible() && !cell.isEmpty()) {
                cells.add(cell);
            }
        }
        cells.sort((a, b) -> Integer.compare(a.getIndex(), b.getIndex()));
        return cells;
    }

    private static List<RXTableCell<?, ?>> builtInCells(RXTableView<?> table, String styleClass) {
        List<RXTableCell<?, ?>> found = new ArrayList<>();
        for (RXTableCell<?, ?> cell : cells(table)) {
            if (cell.getStyleClass().contains(styleClass)) {
                found.add(cell);
            }
        }
        return found;
    }

    private static RXTableCell<?, ?> builtInCell(RXTableView<?> table, String styleClass, int row) {
        for (RXTableCell<?, ?> cell : builtInCells(table, styleClass)) {
            if (cell.getIndex() == row) {
                return cell;
            }
        }
        return null;
    }

    private static RXTableCell<?, ?> cellAt(RXTableView<?> table, int row, int column) {
        RXTableColumn<?, ?> leaf = table.getVisibleLeafColumns().get(column);
        for (RXTableCell<?, ?> cell : cells(table)) {
            if (cell.getIndex() == row && cell.getTableColumn() == leaf) {
                return cell;
            }
        }
        return null;
    }

    private static RXTableRow<?> rowAt(RXTableView<?> table, int index) {
        for (Node node : table.lookupAll(".rx-table-row")) {
            if (node instanceof RXTableRow<?> row && row.isVisible() && row.getIndex() == index) {
                return row;
            }
        }
        return null;
    }

    // Every cell in view starts and ends where its column's header does.
    private static void assertColumnsAligned(RXTableView<?> table) {
        for (RXTableCell<?, ?> cell : cells(table)) {
            if (cell.getTableColumn().getTableView() == null) {
                continue;
            }
            Region header = header(table, cell.getTableColumn().getText());
            assertNotNull(header);
            assertEquals(sceneX(header), sceneX(cell), 1e-6, "left edge of " + cell.getTableColumn().getText());
            assertEquals(header.getWidth(), cell.getWidth(), 1e-6, "width of " + cell.getTableColumn().getText());
        }
    }

    private static List<Integer> sortedSelection(RXTableView<?> table) {
        List<Integer> selected = new ArrayList<>(table.getSelectionModel().getSelectedIndices());
        Collections.sort(selected);
        return selected;
    }

    private static double sceneX(Node node) {
        return node.localToScene(0, 0).getX();
    }

    private static void press(Node target, MouseButton button, boolean shift, boolean shortcut) {
        boolean primary = button == MouseButton.PRIMARY;
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, button, 1,
                shift, shortcut, false, shortcut, primary, false, !primary, false, false, true,
                new PickResult(target, 5, 5)));
    }

    // shortcut maps to both control and meta so isShortcutDown() is true on any platform.
    private static void key(Node target, KeyCode code, boolean shift, boolean shortcut) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut, false, shortcut));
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
