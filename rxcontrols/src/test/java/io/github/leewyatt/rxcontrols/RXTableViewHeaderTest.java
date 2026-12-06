package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableFilterActionEvent;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * Header interaction of {@link RXTableView}: sorting by clicking headers and the sort
 * indicators, resizing by dragging header edges (flex columns, the end segment, groups,
 * limits, right to left), fitting a column to its content by double-clicking an edge or
 * through {@link RXTableView#autoFitColumn(RXTableColumn)}, and the filter button. Each
 * test drives real (headless) layout passes and synthetic mouse events.
 */
public class RXTableViewHeaderTest {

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

    // ==================== Sorting ====================

    @Test
    public void clickingAHeaderCyclesThroughTheSortDirections() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(descending(6), 4, 80);
            StackPane root = host(table, 500, 300);
            pump(root);
            RXTableColumn<Integer, ?> c0 = table.getColumns().get(0);
            click(header(table, "C0"), false);
            pump(root);
            assertEquals(List.of(c0), table.getSortOrder());
            assertEquals(List.of(0, 1, 2, 3, 4, 5), table.getItems());
            assertTrue(hasPseudo(header(table, "C0"), "ascending"));
            Node arrow = header(table, "C0").lookup(".arrow");
            assertTrue(arrow.isVisible());
            assertNull(header(table, "C0").lookup(".sort-order"), "one sort column has no number");
            click(header(table, "C0"), false);
            pump(root);
            assertEquals(RXTableColumn.SortType.DESCENDING, c0.getSortType());
            assertTrue(hasPseudo(header(table, "C0"), "descending"));
            assertFalse(hasPseudo(header(table, "C0"), "ascending"));
            assertEquals(List.of(5, 4, 3, 2, 1, 0), table.getItems());
            click(header(table, "C0"), false);
            pump(root);
            assertTrue(table.getSortOrder().isEmpty());
            assertFalse(arrow.isVisible());
            assertFalse(hasPseudo(header(table, "C0"), "descending"));
        });
    }

    @Test
    public void shiftClickAddsSortColumnsAndNumbersThem() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(descending(6), 4, 80);
            StackPane root = host(table, 500, 300);
            pump(root);
            RXTableColumn<Integer, ?> c0 = table.getColumns().get(0);
            RXTableColumn<Integer, ?> c2 = table.getColumns().get(2);
            click(header(table, "C0"), false);
            click(header(table, "C2"), true);
            pump(root);
            assertEquals(List.of(c0, c2), table.getSortOrder());
            assertEquals("1", orderNumber(table, "C0"));
            assertEquals("2", orderNumber(table, "C2"));
            click(header(table, "C2"), true);
            assertEquals(RXTableColumn.SortType.DESCENDING, c2.getSortType());
            click(header(table, "C2"), true);
            assertEquals(List.of(c0), table.getSortOrder());
            click(header(table, "C2"), true);
            click(header(table, "C2"), false);
            pump(root);
            assertEquals(List.of(c2), table.getSortOrder(), "a plain click keeps only that column");
            assertEquals(RXTableColumn.SortType.DESCENDING, c2.getSortType(), "and turns its direction");
            assertFalse(header(table, "C2").lookup(".sort-order").isVisible());
        });
    }

    @Test
    public void groupsAndUnsortableColumnsIgnoreClicks() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(descending(6), 3, 80);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("G");
            group.getColumns().add(column("G0", 9, 80));
            table.getColumns().add(group);
            table.getColumns().get(1).setSortable(false);
            StackPane root = host(table, 500, 300);
            pump(root);
            click(header(table, "G"), false);
            click(header(table, "C1"), false);
            assertTrue(table.getSortOrder().isEmpty());
            assertEquals(descending(6), table.getItems());
        });
    }

    @Test
    public void sortingKeepsTheSelectionAndTheFocusOnTheirItems() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(descending(6), 2, 80);
            StackPane root = host(table, 500, 300);
            pump(root);
            table.getSelectionModel().select(1);
            pump(root);
            assertEquals(4, table.getSelectionModel().getSelectedItem());
            assertEquals(1, table.getFocusedIndex());
            click(header(table, "C0"), false);
            pump(root);
            assertEquals(4, table.getSelectionModel().getSelectedItem());
            assertEquals(4, table.getSelectionModel().getSelectedIndex());
            assertEquals(4, table.getFocusedIndex());
        });
    }

    // ==================== Resizing ====================

    @Test
    public void draggingAnEdgeResizesTheColumnWithinItsLimits() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 4, 80);
            RXTableColumn<Integer, ?> c1 = table.getColumns().get(1);
            c1.setMaxWidth(150);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region tableHeader = tableHeader(table);
            double edge = rightEdge(header(table, "C1"));
            double y = middleY(header(table, "C1"));
            mouse(tableHeader, MouseEvent.MOUSE_MOVED, edge + 2, y, 0, false, false);
            assertEquals(Cursor.H_RESIZE, tableHeader.getCursor());
            mouse(tableHeader, MouseEvent.MOUSE_MOVED, edge - 20, y, 0, false, false);
            assertNull(tableHeader.getCursor());
            drag(tableHeader, edge + 2, y, 40, root);
            assertEquals(120.0, c1.getWidth(), 0.5);
            assertEquals(edge + 40, rightEdge(header(table, "C1")), 0.5, "the edge follows the pointer");
            assertTrue(table.getSortOrder().isEmpty(), "a drag does not sort");
            drag(tableHeader, rightEdge(header(table, "C1")), y, 100, root);
            assertEquals(150.0, c1.getWidth(), 0.5, "up to the max width");
            assertEquals(150.0, c1.getPrefWidth(), 0.5);
        });
    }

    @Test
    public void columnsThatAreNotResizableHaveNoEdgeToDrag() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 4, 80);
            table.getColumns().get(1).setResizable(false);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region tableHeader = tableHeader(table);
            double edge = rightEdge(header(table, "C1"));
            double y = middleY(header(table, "C1"));
            mouse(tableHeader, MouseEvent.MOUSE_MOVED, edge, y, 0, false, false);
            assertNull(tableHeader.getCursor());
            drag(tableHeader, edge, y, 40, root);
            assertEquals(80.0, table.getColumns().get(1).getWidth(), 0.5);
        });
    }

    @Test
    public void theOnlyFlexColumnFollowsThePointer() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(5), 3, 80);
            RXTableColumn<Integer, ?> c1 = table.getColumns().get(1);
            c1.setFlexGrow(1);
            StackPane root = host(table, 500, 300);
            pump(root);
            double start = c1.getWidth();
            assertTrue(start > 200, "it fills the table");
            Region tableHeader = tableHeader(table);
            double edge = rightEdge(header(table, "C1"));
            double y = middleY(header(table, "C1"));
            mouse(tableHeader, MouseEvent.MOUSE_PRESSED, edge, y, 1, false, true);
            pump(root);
            assertEquals(1.0, c1.getFlexGrow(), "a press alone changes nothing");
            mouse(tableHeader, MouseEvent.MOUSE_DRAGGED, edge - 50, y, 1, false, false);
            pump(root);
            assertEquals(0.0, c1.getFlexGrow());
            assertEquals(start - 50, c1.getWidth(), 0.5);
            assertEquals(edge - 50, rightEdge(header(table, "C1")), 0.5);
            mouse(tableHeader, MouseEvent.MOUSE_RELEASED, edge - 50, y, 1, false, false);
        });
    }

    @Test
    public void endColumnsResizeFromTheirLeadingEdge() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 8, 80);
            RXTableColumn<Integer, ?> last = table.getColumns().get(7);
            last.setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region tableHeader = tableHeader(table);
            Region cell = header(table, "C7");
            double left = leftEdge(cell);
            double right = rightEdge(cell);
            double y = middleY(cell);
            drag(tableHeader, left, y, -30, root);
            assertEquals(110.0, last.getWidth(), 0.5);
            assertEquals(left - 30, leftEdge(header(table, "C7")), 0.5, "the leading edge follows the pointer");
            assertEquals(right, rightEdge(header(table, "C7")), 0.5);
            mouse(tableHeader, MouseEvent.MOUSE_MOVED, right - 1, y, 0, false, false);
            assertNull(tableHeader.getCursor(), "its trailing edge is not a handle");
        });
    }

    @Test
    public void aGroupEdgeResizesItsOutermostLeaf() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 1, 80);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("G");
            group.getColumns().addAll(column("G0", 1, 80), column("G1", 2, 80));
            table.getColumns().add(group);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region groupHeader = header(table, "G");
            drag(tableHeader(table), rightEdge(groupHeader), middleY(groupHeader), 20, root);
            assertEquals(80.0, group.getColumns().get(0).getWidth(), 0.5);
            assertEquals(100.0, group.getColumns().get(1).getWidth(), 0.5);
        });
    }

    @Test
    public void rightToLeftDragsTheVisualLeftEdge() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 4, 80);
            table.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region cell = header(table, "C1");
            double edge = leftEdge(cell);
            drag(tableHeader(table), edge, middleY(cell), -40, root);
            assertEquals(120.0, table.getColumns().get(1).getWidth(), 0.5);
            assertEquals(edge - 40, leftEdge(header(table, "C1")), 0.5);
        });
    }

    // ==================== Fitting ====================

    @Test
    public void doubleClickingAnEdgeFitsTheColumnToItsContent() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 3, 80);
            RXTableColumn<Integer, String> c1 = cast(table.getColumns().get(1));
            c1.setCellValueFactory(features -> new SimpleStringProperty(
                    features.getValue() == 3 ? "a rather long value in row three" : "x"));
            c1.setFlexGrow(1);
            StackPane root = host(table, 800, 400);
            pump(root);
            Region tableHeader = tableHeader(table);
            double edge = rightEdge(header(table, "C1"));
            mouse(tableHeader, MouseEvent.MOUSE_CLICKED, edge, middleY(header(table, "C1")), 2, false, true);
            pump(root);
            assertEquals(0.0, c1.getFlexGrow());
            double widest = widestCell(table, c1);
            assertTrue(widest > 120, "the long value is measured");
            assertEquals(widest, c1.getWidth(), 1.0);
            assertEquals(c1.getWidth(), c1.getPrefWidth(), 1e-6);
        });
    }

    @Test
    public void autoFitMeasuresOnlyTheRowsInView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(1000), 3, 80);
            RXTableColumn<Integer, String> c1 = cast(table.getColumns().get(1));
            c1.setCellValueFactory(features -> new SimpleStringProperty(
                    features.getValue() == 500 ? "a rather long value far below" : "x"));
            StackPane root = host(table, 800, 300);
            pump(root);
            table.autoFitColumn(c1);
            pump(root);
            double narrow = c1.getWidth();
            double title = header(table, "C1").prefWidth(-1);
            assertTrue(narrow > title && narrow < title + 20.0,
                    "the header, with room for its sort arrow, is the widest in view: " + narrow);
            table.scrollTo(500);
            pump(root);
            table.autoFitColumn(c1);
            pump(root);
            assertTrue(c1.getWidth() > narrow + 40);
            assertEquals(widestCell(table, c1), c1.getWidth(), 1.0);
        });
    }

    @Test
    public void autoFitWorksBeforeTheFirstLayoutAndOutOfView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(30), 40, 80);
            RXTableColumn<Integer, String> c0 = cast(table.getColumns().get(0));
            RXTableColumn<Integer, String> c30 = cast(table.getColumns().get(30));
            for (RXTableColumn<Integer, String> column : List.of(c0, c30)) {
                column.setCellValueFactory(features -> new SimpleStringProperty("a longer value " + features.getValue()));
            }
            table.autoFitColumn(c0);
            table.autoFitColumn(c30);
            StackPane root = host(table, 500, 300);
            pump(root);
            assertTrue(c0.getWidth() > 90, "fitted on the first layout");
            assertEquals(c0.getWidth(), c30.getWidth(), 1.0, "a column out of view is measured too");
            table.scrollToColumn(c30);
            pump(root);
            assertEquals(widestCell(table, c30), c30.getWidth(), 1.0);
        });
    }

    @Test
    public void autoFitIgnoresGroupsAndHiddenColumns() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(5), 2, 80);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("G");
            group.getColumns().add(column("G0", 2, 80));
            table.getColumns().add(group);
            table.getColumns().get(1).setVisible(false);
            StackPane root = host(table, 500, 300);
            pump(root);
            table.autoFitColumn(group);
            table.autoFitColumn(table.getColumns().get(1));
            pump(root);
            assertEquals(80.0, table.getColumns().get(1).getPrefWidth());
            assertEquals(80.0, group.getColumns().get(0).getWidth(), 0.5);
        });
    }

    @Test
    public void aColumnWithABoundWidthIsNeitherResizedNorFitted() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 4, 80);
            RXTableColumn<Integer, ?> c1 = table.getColumns().get(1);
            RXTableColumn<Integer, ?> c2 = table.getColumns().get(2);
            c1.prefWidthProperty().bind(new SimpleDoubleProperty(120.0));
            c2.flexGrowProperty().bind(new SimpleDoubleProperty(0.0));
            StackPane root = host(table, 700, 300);
            pump(root);
            Region tableHeader = tableHeader(table);
            for (String text : List.of("C1", "C2")) {
                Region cell = header(table, text);
                double edge = rightEdge(cell);
                double y = middleY(cell);
                mouse(tableHeader, MouseEvent.MOUSE_MOVED, edge, y, 0, false, false);
                assertNull(tableHeader.getCursor(), text + ": its edge is not a handle");
                drag(tableHeader, edge, y, 40, root);
            }
            assertEquals(120.0, c1.getWidth(), 0.5);
            assertEquals(80.0, c2.getWidth(), 0.5);
            table.autoFitColumn(c1);
            table.autoFitColumn(c2);
            pump(root);
            assertEquals(120.0, c1.getWidth(), 0.5);
            table.getColumns().get(0).setPrefWidth(150.0);
            pump(root);
            assertEquals(150.0, table.getColumns().get(0).getWidth(), 0.5, "the table still lays out");
        });
    }

    @Test
    public void autoFitMeasuresTheRowsThisPassShows() throws Exception {
        onFx(() -> {
            ObservableList<Integer> items = numbers(2);
            RXTableView<Integer> table = table(items, 3, 80);
            RXTableColumn<Integer, String> c0 = cast(table.getColumns().get(0));
            // Each of the new rows is longer than the one before, up to the twelfth.
            c0.setCellValueFactory(features -> new SimpleStringProperty(features.getValue() >= 1000
                    ? "a much longer cell value " + "w".repeat(Math.min(12, features.getValue() - 1000)) : "v"));
            StackPane root = host(table, 700, 300);
            pump(root);

            List<Integer> replaced = new ArrayList<>();
            for (int i = 1000; i < 1100; i++) {
                replaced.add(i);
            }
            items.setAll(replaced);
            table.autoFitColumn(c0);
            pump(root);
            double fitted = widestCell(table, c0);
            assertTrue(fitted > 120.0);
            assertEquals(fitted, c0.getWidth(), 1.0, "the new rows, not the two of the last pass");

            c0.setPrefWidth(80.0);
            table.scrollTo(90, RXScrollAlignment.START);
            pump(root);
            items.setAll(replaced.subList(0, 3));
            table.autoFitColumn(c0);
            pump(root);
            assertEquals(widestCell(table, c0), c0.getWidth(), 1.0, "the rows left after a scrolled reload");
        });
    }

    @Test
    public void autoFitWaitsForATableWithRowsButNoHeight() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(20), 3, 80);
            RXTableColumn<Integer, String> c0 = cast(table.getColumns().get(0));
            c0.setCellValueFactory(features -> new SimpleStringProperty("a much longer cell value " + features.getValue()));
            c0.setFlexGrow(1.0);
            // Below the table's own minimum height, which keeps room for one row.
            table.setMinHeight(0.0);
            table.setMaxHeight(0.0);
            StackPane root = host(table, 700, 300);
            pump(root);
            table.autoFitColumn(c0);
            pump(root);
            assertEquals(80.0, c0.getPrefWidth());
            assertEquals(1.0, c0.getFlexGrow(), "the request waits");
            table.setMaxHeight(Double.MAX_VALUE);
            pump(root);
            assertEquals(0.0, c0.getFlexGrow());
            assertEquals(widestCell(table, c0), c0.getWidth(), 1.0);
        });
    }

    @Test
    public void autoFitLeavesNodeValuesInTheirCells() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(6), 2, 80);
            Map<Integer, Label> nodes = new HashMap<>();
            RXTableColumn<Integer, Label> column = new RXTableColumn<>("Node");
            column.setCellValueFactory(features -> new SimpleObjectProperty<>(
                    nodes.computeIfAbsent(features.getValue(), item -> new Label("node value " + item))));
            table.getColumns().add(column);
            StackPane root = host(table, 700, 300);
            pump(root);
            assertEquals(6, shownNodes(table, column));
            table.autoFitColumn(column);
            pump(root);
            assertEquals(6, shownNodes(table, column), "the nodes stay in the cells in view");
            assertEquals(widestCell(table, column), column.getWidth(), 1.0);
        });
    }

    @Test
    public void aFittedColumnKeepsItsTitleWhenItSorts() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(5), 2, 80);
            RXTableColumn<Integer, String> column = column("A rather long header title", 9, 80);
            column.setCellValueFactory(features -> new SimpleStringProperty("v"));
            table.getColumns().add(column);
            StackPane root = host(table, 700, 300);
            pump(root);
            table.autoFitColumn(column);
            pump(root);
            click(header(table, "A rather long header title"), false);
            pump(root);
            Label title = (Label) header(table, "A rather long header title").lookup(".title");
            assertTrue(title.getWidth() >= title.prefWidth(-1) - 0.5,
                    "title " + title.getWidth() + " of " + title.prefWidth(-1));
        });
    }

    // ==================== Filter button ====================

    @Test
    public void theFilterButtonFiresOnFilterAction() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(descending(5), 3, 80);
            RXTableColumn<Integer, ?> c1 = table.getColumns().get(1);
            List<RXTableFilterActionEvent<Integer>> events = new ArrayList<>();
            table.setOnFilterAction(events::add);
            StackPane root = host(table, 500, 300);
            pump(root);
            assertNull(header(table, "C1").lookup(".filter-button"));
            c1.setFilterButtonVisible(true);
            pump(root);
            Button button = (Button) header(table, "C1").lookup(".filter-button");
            assertNotNull(button);
            assertTrue(button.isVisible());
            assertFalse(button.isFocusTraversable());
            assertTrue(button.getWidth() > 0);
            assertFalse(hasPseudo(button, "filtered"));
            Bounds bounds = button.localToScene(button.getLayoutBounds());
            double x = bounds.getCenterX();
            double y = bounds.getCenterY();
            mouse(button, MouseEvent.MOUSE_PRESSED, x, y, 1, false, true);
            mouse(button, MouseEvent.MOUSE_RELEASED, x, y, 1, false, true);
            assertEquals(1, events.size());
            assertSame(c1, events.get(0).getColumn());
            assertSame(button, events.get(0).getAnchor());
            assertSame(table, events.get(0).getTableView());
            assertTrue(table.getSortOrder().isEmpty(), "the button does not sort");
            c1.setFiltered(true);
            assertTrue(hasPseudo(button, "filtered"));
            c1.setFilterButtonVisible(false);
            pump(root);
            assertFalse(button.isVisible());
        });
    }

    @Test
    public void aNarrowColumnKeepsItsButtonWithinItsHeaderCell() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(5), 3, 80);
            RXTableColumn<Integer, ?> c1 = table.getColumns().get(1);
            c1.setFilterButtonVisible(true);
            c1.setPrefWidth(10.0);
            StackPane root = host(table, 500, 300);
            pump(root);
            click(header(table, "C1"), false);
            pump(root);
            Region cell = header(table, "C1");
            Button button = (Button) cell.lookup(".filter-button");
            assertTrue(leftEdge(button) < leftEdge(cell), "the button reaches past the cell");
            Node clip = cell.getClip();
            assertNotNull(clip);
            Bounds shown = cell.localToScene(clip.getBoundsInParent());
            assertEquals(leftEdge(cell), shown.getMinX(), 0.5);
            assertEquals(rightEdge(cell), shown.getMaxX(), 0.5);
        });
    }

    @Test
    public void groupsShowNoFilterButton() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(numbers(5), 1, 80);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("G");
            group.getColumns().add(column("G0", 2, 80));
            group.setFilterButtonVisible(true);
            table.getColumns().add(group);
            StackPane root = host(table, 500, 300);
            pump(root);
            assertNull(header(table, "G").lookup(".filter-button"));
        });
    }

    // ==================== Helpers ====================

    private static RXTableView<Integer> table(ObservableList<Integer> items, int columns, double width) {
        RXTableView<Integer> table = new RXTableView<>(items);
        for (int c = 0; c < columns; c++) {
            table.getColumns().add(column("C" + c, c, width));
        }
        return table;
    }

    // Values that sort like their row item.
    private static RXTableColumn<Integer, String> column(String text, int number, double width) {
        RXTableColumn<Integer, String> column = new RXTableColumn<>(text);
        column.setPrefWidth(width);
        column.setCellValueFactory(features -> new SimpleStringProperty(features.getValue() + "-" + number));
        return column;
    }

    private static ObservableList<Integer> numbers(int count) {
        ObservableList<Integer> list = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            list.add(i);
        }
        return list;
    }

    private static ObservableList<Integer> descending(int count) {
        ObservableList<Integer> list = FXCollections.observableArrayList();
        for (int i = count - 1; i >= 0; i--) {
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

    private static Region tableHeader(RXTableView<?> table) {
        return (Region) table.lookup(".header");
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
        return null;
    }

    private static String orderNumber(RXTableView<?> table, String text) {
        Label label = (Label) header(table, text).lookup(".sort-order");
        return label != null && label.isVisible() ? label.getText() : null;
    }

    // The widest preferred width among the column's cells in view.
    private static double widestCell(RXTableView<?> table, RXTableColumn<?, ?> column) {
        double widest = 0.0;
        for (Node node : table.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getTableColumn() == column
                    && cell.getTableRow() != null && cell.getTableRow().isVisible() && !cell.isEmpty()) {
                widest = Math.max(widest, cell.prefWidth(-1));
            }
        }
        return widest;
    }

    // The cells of the column whose graphic is their value's node and still holds it.
    private static int shownNodes(RXTableView<?> table, RXTableColumn<?, ?> column) {
        int shown = 0;
        for (Node node : table.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getTableColumn() == column
                    && cell.getTableRow() != null && cell.getTableRow().isVisible() && !cell.isEmpty()
                    && cell.getGraphic() != null && cell.getGraphic().getParent() != null
                    && cell.getGraphic().getScene() != null) {
                shown++;
            }
        }
        return shown;
    }

    private static double leftEdge(Node node) {
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        return bounds.getMinX();
    }

    private static double rightEdge(Node node) {
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        return bounds.getMaxX();
    }

    private static double middleY(Node node) {
        return node.localToScene(node.getLayoutBounds()).getCenterY();
    }

    private static boolean hasPseudo(Node node, String name) {
        return node.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals(name));
    }

    // A still press and release on a header cell, away from its edges.
    private static void click(Region cell, boolean shift) {
        Bounds bounds = cell.localToScene(cell.getLayoutBounds());
        mouse(cell, MouseEvent.MOUSE_PRESSED, bounds.getCenterX(), bounds.getCenterY(), 1, shift, true);
        mouse(cell, MouseEvent.MOUSE_RELEASED, bounds.getCenterX(), bounds.getCenterY(), 1, shift, true);
    }

    private static void drag(Region target, double sceneX, double sceneY, double dx, Region root) {
        mouse(target, MouseEvent.MOUSE_PRESSED, sceneX, sceneY, 1, false, true);
        mouse(target, MouseEvent.MOUSE_DRAGGED, sceneX + dx / 2, sceneY, 1, false, false);
        pump(root);
        mouse(target, MouseEvent.MOUSE_DRAGGED, sceneX + dx, sceneY, 1, false, false);
        pump(root);
        mouse(target, MouseEvent.MOUSE_RELEASED, sceneX + dx, sceneY, 1, false, false);
        pump(root);
    }

    // Scene coordinates: the event is converted to each handler's own coordinates.
    private static void mouse(Node target, EventType<MouseEvent> type, double sceneX, double sceneY, int clicks,
                              boolean shift, boolean still) {
        boolean down = type == MouseEvent.MOUSE_PRESSED || type == MouseEvent.MOUSE_DRAGGED;
        target.fireEvent(new MouseEvent(type, sceneX, sceneY, sceneX, sceneY, MouseButton.PRIMARY, clicks,
                shift, false, false, false, down, false, false, false, false, still,
                new PickResult(target, sceneX, sceneY)));
    }

    @SuppressWarnings("unchecked")
    private static <T> T cast(Object value) {
        return (T) value;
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
