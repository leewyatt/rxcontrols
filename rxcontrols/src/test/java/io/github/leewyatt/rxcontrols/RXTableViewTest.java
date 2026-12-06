package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableViewActionEvent;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Scene;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Control-level tests of {@link RXTableView} and {@link RXTableColumn}: defaults, the
 * column tree (owner and parent links, the shown leaf columns), cell values, the
 * {@code -fx-fixed-cell-size} CSS property, the action event and the accessibility
 * attributes.
 */
public class RXTableViewTest {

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
    }

    // ==================== Defaults ====================

    @Test
    public void defaults() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>();
            assertTrue(table.getStyleClass().contains("rx-table-view"));
            assertNotNull(table.getItems());
            assertTrue(table.getItems().isEmpty());
            assertEquals(RXTableView.DEFAULT_FIXED_CELL_SIZE, table.getFixedCellSize());
            assertTrue(table.isSmoothScrolling());
            assertInstanceOf(RXIndexedSelectionModel.class, table.getSelectionModel());
            assertEquals(SelectionMode.SINGLE, table.getSelectionModel().getSelectionMode());
            assertEquals(-1, table.getFocusedIndex());
            assertEquals(AccessibleRole.TABLE_VIEW, table.getAccessibleRole());
            assertTrue(table.isFocusTraversable());
            RXTableColumn<String, String> column = new RXTableColumn<>();
            assertEquals("", column.getText());
            assertTrue(column.isVisible());
            assertEquals(RXTableColumn.FrozenSide.NONE, column.getFrozenSide());
            assertEquals(0.0, column.getWidth(), "no width before the first layout");
            assertTrue(column.getStyleClass().contains("rx-table-column"));
        });
    }

    // ==================== Column tree ====================

    @Test
    public void columnsKnowTheirTableAndParent() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>();
            RXTableColumn<String, String> group = new RXTableColumn<>("Group");
            RXTableColumn<String, String> child = new RXTableColumn<>("Child");
            group.getColumns().add(child);
            assertSame(group, child.getParentColumn());
            assertNull(child.getTableView());
            table.getColumns().add(group);
            assertSame(table, group.getTableView());
            assertSame(table, child.getTableView(), "the subtree joins the table");
            assertNull(group.getParentColumn());
            RXTableColumn<String, String> late = new RXTableColumn<>("Late");
            group.getColumns().add(late);
            assertSame(table, late.getTableView(), "a child added later joins too");
            table.getColumns().remove(group);
            assertNull(group.getTableView());
            assertNull(child.getTableView(), "the subtree leaves with its root");
            assertSame(group, child.getParentColumn(), "the subtree itself stays intact");
        });
    }

    @Test
    public void reorderingRootColumnsKeepsThemInTheTable() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>();
            RXTableColumn<String, String> a = new RXTableColumn<>("A");
            RXTableColumn<String, String> b = new RXTableColumn<>("B");
            table.getColumns().addAll(a, b);
            table.getColumns().setAll(List.of(b, a));
            assertSame(table, a.getTableView());
            assertSame(table, b.getTableView());
            assertEquals(List.of(b, a), table.getVisibleLeafColumns());
        });
    }

    @Test
    public void movingAChildToTheRootUpdatesItsParent() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>();
            RXTableColumn<String, String> group = new RXTableColumn<>("Group");
            RXTableColumn<String, String> child = new RXTableColumn<>("Child");
            group.getColumns().add(child);
            table.getColumns().add(group);
            group.getColumns().remove(child);
            assertNull(child.getParentColumn());
            assertNull(child.getTableView());
            table.getColumns().add(child);
            assertNull(child.getParentColumn());
            assertSame(table, child.getTableView());
            assertEquals(List.of(group, child), table.getVisibleLeafColumns(),
                    "the emptied group is a leaf again");
        });
    }

    @Test
    public void visibleLeafColumnsFollowTheTree() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>();
            RXTableColumn<String, String> name = new RXTableColumn<>("Name");
            RXTableColumn<String, String> group = new RXTableColumn<>("Address");
            RXTableColumn<String, String> street = new RXTableColumn<>("Street");
            RXTableColumn<String, String> city = new RXTableColumn<>("City");
            group.getColumns().addAll(street, city);
            table.getColumns().addAll(name, group);
            assertEquals(List.of(name, street, city), table.getVisibleLeafColumns());
            street.setVisible(false);
            assertEquals(List.of(name, city), table.getVisibleLeafColumns());
            group.setVisible(false);
            assertEquals(List.of(name), table.getVisibleLeafColumns(), "a hidden group hides its leaves");
            street.setVisible(true);
            assertEquals(List.of(name), table.getVisibleLeafColumns());
            group.setVisible(true);
            assertEquals(List.of(name, street, city), table.getVisibleLeafColumns(),
                    "leaves changed while their group was hidden show again");
            RXTableColumn<String, String> zip = new RXTableColumn<>("Zip");
            group.getColumns().add(zip);
            assertEquals(List.of(name, street, city, zip), table.getVisibleLeafColumns());
            assertThrows(UnsupportedOperationException.class, () -> table.getVisibleLeafColumns().clear());
        });
    }

    @Test
    public void frozenRootsLeadAndTrailTheVisibleLeaves() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>();
            RXTableColumn<String, String> a = new RXTableColumn<>("A");
            RXTableColumn<String, String> actions = new RXTableColumn<>("Actions");
            RXTableColumn<String, String> group = new RXTableColumn<>("Group");
            RXTableColumn<String, String> first = new RXTableColumn<>("First");
            RXTableColumn<String, String> second = new RXTableColumn<>("Second");
            group.getColumns().addAll(first, second);
            table.getColumns().addAll(a, actions, group);
            assertEquals(List.of(a, actions, first, second), table.getVisibleLeafColumns());
            actions.setFrozenSide(RXTableColumn.FrozenSide.END);
            group.setFrozenSide(RXTableColumn.FrozenSide.START);
            assertEquals(List.of(first, second, a, actions), table.getVisibleLeafColumns());
            second.setFrozenSide(RXTableColumn.FrozenSide.END);
            assertEquals(List.of(first, second, a, actions), table.getVisibleLeafColumns(),
                    "a nested column's side is ignored");
            group.setFrozenSide(null);
            assertEquals(List.of(a, first, second, actions), table.getVisibleLeafColumns(), "null means NONE");
            group.setFrozenSide(RXTableColumn.FrozenSide.START);
            assertEquals(List.of(first, second, a, actions), table.getVisibleLeafColumns(),
                    "every later change is heard");
        });
    }

    // ==================== Cell values ====================

    @Test
    public void cellDataComesFromTheCellValueFactory() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>(FXCollections.observableArrayList("apple", "kiwi"));
            RXTableColumn<String, Integer> length = new RXTableColumn<>("Length");
            table.getColumns().add(length);
            assertNull(length.getCellData(0), "no factory, no value");
            length.setCellValueFactory(features -> {
                assertSame(table, features.getTableView());
                assertSame(length, features.getTableColumn());
                return new SimpleStringProperty(features.getValue()).length().asObject();
            });
            assertEquals(5, length.getCellData(0));
            assertEquals(4, length.getCellData("kiwi"));
            assertNull(length.getCellData(7), "out of range");
        });
    }

    // ==================== CSS ====================

    @Test
    public void fixedCellSizeIsStyleable() throws Exception {
        onFx(() -> {
            boolean listed = false;
            for (CssMetaData<? extends Styleable, ?> meta : RXTableView.getClassCssMetaData()) {
                listed |= meta.getProperty().equals("-fx-fixed-cell-size");
            }
            assertTrue(listed);
            RXTableView<String> table = new RXTableView<>();
            new Scene(new StackPane(table));
            table.setStyle("-fx-fixed-cell-size: 40;");
            table.applyCss();
            assertEquals(40.0, table.getFixedCellSize());
        });
    }

    // ==================== Action and accessibility ====================

    @Test
    public void onActionReceivesTheActionEvent() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>(FXCollections.observableArrayList("a", "b"));
            AtomicReference<RXTableViewActionEvent<String>> received = new AtomicReference<>();
            table.setOnAction(received::set);
            table.fireEvent(new RXTableViewActionEvent<>(table, "b", 1));
            assertNotNull(received.get());
            assertEquals("b", received.get().getItem());
            assertEquals(1, received.get().getIndex());
            assertSame(table, received.get().getTableView());
            table.setOnAction(null);
            received.set(null);
            table.fireEvent(new RXTableViewActionEvent<>(table, "a", 0));
            assertNull(received.get());
        });
    }

    @Test
    public void accessibilityReportsRowAndColumnCounts() throws Exception {
        onFx(() -> {
            RXTableView<String> table = new RXTableView<>(FXCollections.observableArrayList("a", "b", "c"));
            table.getColumns().addAll(new RXTableColumn<>("One"), new RXTableColumn<>("Two"));
            assertEquals(2, table.queryAccessibleAttribute(AccessibleAttribute.COLUMN_COUNT));
            assertEquals(3, table.queryAccessibleAttribute(AccessibleAttribute.ROW_COUNT));
            assertEquals(false, table.queryAccessibleAttribute(AccessibleAttribute.MULTIPLE_SELECTION));
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            assertEquals(true, table.queryAccessibleAttribute(AccessibleAttribute.MULTIPLE_SELECTION));
            table.setItems(null);
            assertEquals(0, table.queryAccessibleAttribute(AccessibleAttribute.ROW_COUNT));
            table.setSelectionModel(null);
            assertFalse((Boolean) table.queryAccessibleAttribute(AccessibleAttribute.MULTIPLE_SELECTION));
        });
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
