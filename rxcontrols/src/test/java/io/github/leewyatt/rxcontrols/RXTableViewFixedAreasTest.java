package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableViewActionEvent;
import io.github.leewyatt.rxcontrols.skins.RXTableViewSkin;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The fixed areas of {@link RXTableView}: rows pinned above and below the body and the
 * summary row. Covers their items and indices, alignment with the body and the header,
 * selection staying with the body, summary recomputation, wheel scrolling over the areas,
 * the body's scroll range, and a column's id and inline style reaching its header and its
 * cells in every area. Each test drives real (headless) layout passes.
 */
public class RXTableViewFixedAreasTest {

    private static final double ROW = 28.0;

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

    // ==================== Pinned rows ====================

    @Test
    public void pinnedRowsShowTheirItemsWithIndexMinusOne() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 4, 80);
            table.getPinnedTopItems().setAll(100, 101);
            table.getPinnedBottomItems().add(200);
            table.setRowNumberColumnVisible(true);
            table.setSelectionColumnVisible(true);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(table, 500, 400);
            pump(root);

            List<RXTableRow<?>> top = pinnedRows(table, "top");
            List<RXTableRow<?>> bottom = pinnedRows(table, "bottom");
            assertEquals(List.of(100, 101), items(top));
            assertEquals(List.of(200), items(bottom));
            for (RXTableRow<?> row : top) {
                assertEquals(-1, row.getIndex());
                assertEquals(RXTableRow.PinnedSide.TOP, row.getPinnedSide());
                assertFalse(row.isSelected());
            }
            assertEquals(RXTableRow.PinnedSide.BOTTOM, bottom.get(0).getPinnedSide());
            RXTableCell<?, ?> cell = cellIn(top.get(1), table.getVisibleLeafColumns().get(2));
            assertEquals(-1, cell.getIndex());
            assertEquals("r101c2", cell.getText());
            for (RXTableCell<?, ?> builtIn : cellsIn(top.get(0))) {
                if (builtIn.getStyleClass().contains("row-number-column")) {
                    assertNull(builtIn.getText(), "no row number in a pinned row");
                }
                if (builtIn.getStyleClass().contains("selection-column")) {
                    assertNull(builtIn.getGraphic(), "no check box in a pinned row");
                }
            }

            Region header = (Region) table.lookup(".header");
            double headerBottom = header.localToScene(0, header.getHeight()).getY();
            assertEquals(headerBottom, sceneY(top.get(0)), 1e-6);
            assertEquals(headerBottom + 2 * ROW + 1, sceneY(bodyRow(table, 0)), 1e-6, "the body starts below them");

            table.getItems().add(0, -5);
            table.getItems().sort((a, b) -> Integer.compare(b, a));
            pump(root);
            assertEquals(List.of(100, 101), items(pinnedRows(table, "top")), "sorting the items leaves them");

            table.getPinnedTopItems().set(0, 300);
            pump(root);
            assertEquals("r300c2", cellIn(pinnedRows(table, "top").get(0), table.getVisibleLeafColumns().get(2)).getText());
            table.getPinnedTopItems().clear();
            pump(root);
            assertFalse(table.lookup(".pinned-rows.top").isVisible());
            assertEquals(headerBottom, sceneY(bodyRow(table, 0)), 1e-6);
            assertEquals(0.0, table.getLayoutY(), 1e-6, "the empty areas do not grow the table");
            assertEquals(400.0, table.getHeight(), 1e-6);
        });
    }

    @Test
    public void pinnedRowsTakeNoSelectionOrCursor() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(20, 3, 80);
            table.getPinnedTopItems().add(100);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            AtomicInteger actions = new AtomicInteger();
            table.setOnAction(event -> actions.incrementAndGet());
            StackPane root = host(table, 400, 400);
            pump(root);
            table.getSelectionModel().select(3);
            RXTableCell<?, ?> pinned = cellsIn(pinnedRows(table, "top").get(0)).get(0);
            press(pinned);
            doubleClick(pinned);
            assertEquals(List.of(3), new ArrayList<>(table.getSelectionModel().getSelectedIndices()));
            assertEquals(3, table.getFocusedIndex());
            assertEquals(0, actions.get());
            key(table, KeyCode.A, true);
            assertEquals(20, table.getSelectionModel().getSelectedIndices().size());
            pump(root);
            assertFalse(pinnedRows(table, "top").get(0).isSelected());
        });
    }

    @Test
    public void pinnedRowsAndSummaryAlignWithTheBodyBesideTheScrollBar() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(100, 12, 80);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.getColumns().get(11).setFrozenSide(RXTableColumn.FrozenSide.END);
            table.getPinnedTopItems().add(100);
            table.getPinnedBottomItems().add(200);
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 500, 400);
            pump(root);
            assertTrue(verticalBar(table).isVisible());
            // One pass after each change: the areas follow the body in the same pass.
            for (double offset : new double[] {0, 133.5, 1e6}) {
                hbar(table).setValue(Math.min(offset, hbar(table).getMax()));
                onePass(root);
                assertAreasAlignWithTheBody(table);
            }
            table.getItems().setAll(numbers(3));
            onePass(root);
            assertFalse(verticalBar(table).isVisible());
            assertAreasAlignWithTheBody(table);
            table.getItems().setAll(numbers(100));
            onePass(root);
            assertTrue(verticalBar(table).isVisible());
            assertAreasAlignWithTheBody(table);
            Region content = (Region) table.lookup(".pinned-rows.top > .content");
            Region viewport = (Region) table.lookup(".viewport");
            assertEquals(viewport.getWidth() - verticalBar(table).getWidth(), content.getWidth(), 1e-6,
                    "the rows end where the scroll bar starts");
            assertEquals(sceneX(cellIn(bodyRow(table, 0), table.getColumns().get(11))),
                    sceneX(cellIn(pinnedRows(table, "bottom").get(0), table.getColumns().get(11))), 1e-6);
        });
    }

    // ==================== Summary row ====================

    @Test
    public void theSummaryFollowsTheItemsOncePerPass() throws Exception {
        onFx(() -> {
            ObservableList<SimpleIntegerProperty> items =
                    FXCollections.observableArrayList(value -> new Observable[] {value});
            for (int i = 1; i <= 4; i++) {
                items.add(new SimpleIntegerProperty(i));
            }
            RXTableView<SimpleIntegerProperty> table = new RXTableView<>(items);
            RXTableColumn<SimpleIntegerProperty, String> amount = new RXTableColumn<>("Amount");
            amount.setCellValueFactory(features -> new SimpleStringProperty(Integer.toString(features.getValue().get())));
            AtomicInteger calls = new AtomicInteger();
            amount.setSummaryFactory(list -> {
                calls.incrementAndGet();
                return "Σ " + list.stream().mapToInt(SimpleIntegerProperty::get).sum();
            });
            RXTableColumn<SimpleIntegerProperty, String> plain = new RXTableColumn<>("Plain");
            plain.setCellValueFactory(features -> new SimpleStringProperty("p"));
            table.getColumns().addAll(List.of(amount, plain));
            table.getPinnedBottomItems().add(new SimpleIntegerProperty(1000));
            table.setRowNumberColumnVisible(true);
            StackPane root = host(table, 400, 400);
            pump(root);
            assertTrue(summaryCells(table).isEmpty(), "hidden by default");
            assertEquals(0, calls.get());

            table.setSummaryRowVisible(true);
            pump(root);
            assertEquals("Σ 10", summaryCell(table, "Amount").getText());
            assertNull(summaryCell(table, "Plain").getText());
            assertEquals(1, calls.get());

            items.add(new SimpleIntegerProperty(5));
            items.add(new SimpleIntegerProperty(6));
            items.remove(0);
            pump(root);
            assertEquals("Σ 20", summaryCell(table, "Amount").getText(), "pinned items are not counted");
            assertEquals(2, calls.get(), "three changes, one computation");

            items.get(0).set(102);
            pump(root);
            assertEquals("Σ 120", summaryCell(table, "Amount").getText(), "an extractor update counts");
            table.getSelectionModel().select(2);
            plain.setPrefWidth(120.0);
            table.scrollBy(ROW);
            pump(root);
            assertEquals(3, calls.get(), "passes without a change of the items compute nothing");

            amount.setSummaryFactory(list -> "n=" + list.size());
            pump(root);
            assertEquals("n=5", summaryCell(table, "Amount").getText());
            table.setItems(FXCollections.observableArrayList(new SimpleIntegerProperty(1)));
            pump(root);
            assertEquals("n=1", summaryCell(table, "Amount").getText());

            Region summary = (Region) table.lookup(".summary-row");
            Region viewport = (Region) table.lookup(".viewport");
            assertEquals(viewport.localToScene(0, viewport.getHeight()).getY() + ROW + 1,
                    summary.localToScene(0, 0).getY(), 1e-6, "below the pinned bottom row");
            assertEquals(table.getHeight(), summary.getLayoutY() + summary.getHeight() + table.snappedBottomInset(), 1e-6,
                    "at the bottom of the table");
        });
    }

    @Test
    public void summaryCellsOutOfViewWaitUntilShown() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 12, 80);
            AtomicInteger calls = new AtomicInteger();
            table.getColumns().get(11).setSummaryFactory(list -> {
                calls.incrementAndGet();
                return "last";
            });
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            assertEquals(0, calls.get(), "the last column is out of view");
            hbar(table).setValue(hbar(table).getMax());
            pump(root);
            assertEquals(1, calls.get());
            assertEquals("last", summaryCell(table, "C11").getText());
        });
    }

    // ==================== Scrolling ====================

    @Test
    public void theWheelOverAFixedAreaScrollsTheBody() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(200, 3, 80);
            table.setSmoothScrolling(false);
            table.getPinnedTopItems().add(1000);
            table.getPinnedBottomItems().add(2000);
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 400, 400);
            pump(root);
            double offset = verticalBar(table).getValue();
            wheel(cellsIn(pinnedRows(table, "top").get(0)).get(0), -3 * ROW);
            pump(root);
            double afterTop = verticalBar(table).getValue();
            assertTrue(afterTop > offset, "over a pinned top row");
            wheel(cellsIn(pinnedRows(table, "bottom").get(0)).get(0), -3 * ROW);
            pump(root);
            double afterBottom = verticalBar(table).getValue();
            assertTrue(afterBottom > afterTop, "over a pinned bottom row");
            wheel(summaryCells(table).get(0), -3 * ROW);
            pump(root);
            assertTrue(verticalBar(table).getValue() > afterBottom, "over the summary row");
        });
    }

    @Test
    public void autoFitMeasuresOnlyTheBodyRowsBetweenTheFixedAreas() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(100, 3, 80);
            RXTableColumn<Integer, String> column = new RXTableColumn<>("Fit");
            table.getColumns().add(column);
            table.getPinnedTopItems().addAll(1000, 1001);
            table.getPinnedBottomItems().add(2000);
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 600, 500);
            pump(root);
            int below = 0;
            while (bodyRow(table, below) != null) {
                below++;
            }
            int firstBelow = below;
            column.setCellValueFactory(features -> new SimpleStringProperty(
                    features.getValue() == firstBelow ? "a much longer value below the body" : "v"));
            table.autoFitColumn(column);
            pump(root);
            assertTrue(column.getWidth() < 60.0, "only the rows in view are measured: " + column.getWidth());
        });
    }

    @Test
    public void theBodyScrollsToItsLastRowAboveTheBottomAreas() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(100, 3, 80);
            table.setSmoothScrolling(false);
            table.getPinnedTopItems().addAll(1000, 1001);
            table.getPinnedBottomItems().add(2000);
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 400, 400);
            pump(root);
            table.scrollTo(99);
            pump(root);
            Region viewport = (Region) table.lookup(".viewport");
            double bodyBottom = viewport.localToScene(0, viewport.getHeight()).getY();
            RXTableRow<?> last = bodyRow(table, 99);
            assertNotNull(last);
            assertEquals(bodyBottom, sceneY(last) + last.getHeight(), 1e-6);
            assertEquals(sceneY(pinnedRows(table, "bottom").get(0)), bodyBottom + 1, 1e-6);

            double before = viewport.getHeight();
            table.getPinnedBottomItems().add(2001);
            pump(root);
            assertEquals(before - ROW, viewport.getHeight(), 1e-6, "a pinned row takes room from the body");
            table.scrollTo(99);
            pump(root);
            last = bodyRow(table, 99);
            assertEquals(viewport.localToScene(0, viewport.getHeight()).getY(), sceneY(last) + last.getHeight(), 1e-6);
        });
    }

    @Test
    public void aRowTakenOffThePinnedListIsEmptied() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            table.getPinnedTopItems().addAll(100, 101);
            StackPane root = host(table, 400, 300);
            pump(root);
            List<RXTableRow<?>> before = pinnedRows(table, "top");
            table.getPinnedTopItems().remove(Integer.valueOf(100));
            pump(root);
            List<RXTableRow<?>> after = pinnedRows(table, "top");
            assertEquals(List.of(101), items(after));
            for (RXTableRow<?> row : before) {
                if (!after.contains(row)) {
                    assertTrue(row.isEmpty(), "a row that follows its item gets the empty update");
                    assertNull(row.getItem());
                }
            }
        });
    }

    @Test
    public void autoFitMeasuresThePinnedRowsAndTheSummary() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(5, 0, 80);
            RXTableColumn<Integer, String> pinnedWide = new RXTableColumn<>("P");
            pinnedWide.setCellValueFactory(features -> new SimpleStringProperty(
                    features.getValue() >= 100 ? "a pinned row with a long value" : "v"));
            RXTableColumn<Integer, String> summaryWide = new RXTableColumn<>("S");
            summaryWide.setCellValueFactory(features -> new SimpleStringProperty("v"));
            summaryWide.setSummaryFactory(list -> "the total of every row in the table");
            for (RXTableColumn<Integer, String> column : List.of(pinnedWide, summaryWide)) {
                column.setPrefWidth(300.0);
                table.getColumns().add(column);
            }
            table.getPinnedTopItems().add(100);
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 900, 400);
            pump(root);
            table.autoFitColumn(pinnedWide);
            table.autoFitColumn(summaryWide);
            pump(root);
            assertTrue(pinnedWide.getWidth() < 300.0 && summaryWide.getWidth() < 300.0, "both fitted");
            RXTableCell<?, ?> pinned = cellIn(pinnedRows(table, "top").get(0), pinnedWide);
            assertEquals(pinned.getText(), ((Text) pinned.lookup(".text")).getText(), "the pinned row shows in full");
            Label summary = summaryCell(table, "S");
            assertEquals(summary.getText(), ((Text) summary.lookup(".text")).getText(), "the summary shows in full");
        });
    }

    @Test
    public void aShortTableKeepsRoomForOneBodyRow() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 8, 80);
            table.getPinnedTopItems().add(100);
            table.getPinnedBottomItems().addAll(200, 201);
            table.setSummaryRowVisible(true);
            Label below = new Label("below");
            VBox root = new VBox(table, below);
            VBox.setVgrow(table, Priority.ALWAYS);
            new Scene(root, 400, 150);
            pump(root);
            Region viewport = (Region) table.lookup(".viewport");
            assertTrue(viewport.getHeight() >= ROW - hbar(table).getHeight() - 1e-6, "the body keeps a row");
            for (Node area : List.of(table.lookup(".pinned-rows.bottom"), table.lookup(".summary-row"), hbar(table))) {
                assertTrue(area.getBoundsInParent().getMaxY() <= table.getHeight() + 1e-6, "inside the table");
            }
            assertTrue(below.getLayoutY() >= table.getLayoutY() + table.getHeight() - 1e-6, "nothing drawn over the label");
            assertFalse(cellsIn(pinnedRows(table, "top").get(0)).isEmpty(), "the columns are laid out");
        });
    }

    @Test
    public void aSummaryFactoryThatThrowsIsReportedAndTheTableKeepsLayingOut() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 2, 80);
            RXTableColumn<Integer, String> c0 = cast(table.getColumns().get(0));
            c0.setSummaryFactory(list -> "max " + list.stream().mapToInt(Integer::intValue).max().getAsInt());
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            assertEquals("max 9", summaryCell(table, "C0").getText());

            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
            List<Throwable> reported = new ArrayList<>();
            thread.setUncaughtExceptionHandler((t, e) -> reported.add(e));
            try {
                table.getItems().clear();
                pump(root);
            } finally {
                thread.setUncaughtExceptionHandler(previous);
            }
            assertEquals(1, reported.size());
            assertTrue(reported.get(0) instanceof NoSuchElementException);
            assertNull(summaryCell(table, "C0").getText(), "the cell is left empty");

            table.getItems().setAll(numbers(5));
            pump(root);
            assertEquals("max 4", summaryCell(table, "C0").getText());
            assertNotNull(bodyRow(table, 4), "the table lays out again");
        });
    }

    // ==================== Column styles ====================

    @Test
    public void aColumnStyleReachesItsHeaderAndEveryCellOfTheColumn() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            RXTableColumn<Integer, String> price = cast(table.getColumns().get(1));
            price.setId("price");
            price.setStyle("-fx-alignment: center-right;");
            price.setSummaryFactory(list -> "total");
            table.getPinnedTopItems().add(100);
            table.setSummaryRowVisible(true);
            StackPane root = host(table, 400, 300);
            pump(root);
            assertSame(header(table, "C1"), table.lookup("#price"), "the header takes the id");
            assertEquals("-fx-alignment: center-right;", header(table, "C1").getStyle());
            assertEquals(Pos.CENTER_RIGHT, cellIn(bodyRow(table, 0), price).getAlignment());
            assertEquals(Pos.CENTER_RIGHT, cellIn(pinnedRows(table, "top").get(0), price).getAlignment());
            assertEquals(Pos.CENTER_RIGHT, summaryCell(table, "C1").getAlignment());
            assertEquals(Pos.CENTER_LEFT, cellIn(bodyRow(table, 0), table.getColumns().get(0)).getAlignment());

            price.setStyle("-fx-alignment: center;");
            pump(root);
            assertEquals("-fx-alignment: center;", header(table, "C1").getStyle());
            assertEquals(Pos.CENTER, cellIn(bodyRow(table, 0), price).getAlignment());
            assertEquals(Pos.CENTER, cellIn(pinnedRows(table, "top").get(0), price).getAlignment());
            assertEquals(Pos.CENTER, summaryCell(table, "C1").getAlignment());

            // Default cells move between columns: a cell the column gives back gives up its style.
            Set<RXTableCell<?, ?>> priceCells = Collections.newSetFromMap(new IdentityHashMap<>());
            for (int row = 0; bodyRow(table, row) != null; row++) {
                priceCells.add(cellIn(bodyRow(table, row), price));
            }
            table.getColumns().remove(price);
            RXTableColumn<Integer, String> added = new RXTableColumn<>("Added");
            added.setCellValueFactory(features -> new SimpleStringProperty("a"));
            table.getColumns().add(added);
            pump(root);
            boolean reused = false;
            for (int row = 0; bodyRow(table, row) != null; row++) {
                for (RXTableCell<?, ?> cell : cellsIn(bodyRow(table, row))) {
                    reused |= priceCells.contains(cell);
                    assertEquals("", cell.getStyle());
                    assertEquals(Pos.CENTER_LEFT, cell.getAlignment());
                }
            }
            assertTrue(reused, "cells of the removed column show other columns");

            // A style the cell factory gives stays.
            RXTableColumn<Integer, String> own = cast(table.getColumns().get(0));
            own.setCellFactory(column -> {
                RXTableCell<Integer, String> cell = new RXTableCell<>();
                cell.setStyle("-fx-alignment: center;");
                return cell;
            });
            own.setStyle("-fx-alignment: center-right;");
            pump(root);
            assertEquals("-fx-alignment: center;", cellIn(bodyRow(table, 0), own).getStyle());
            assertEquals(Pos.CENTER, cellIn(bodyRow(table, 0), own).getAlignment());
        });
    }

    @Test
    public void aCellFactoryMayBindTheCellStyle() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            RXTableColumn<Integer, String> c0 = cast(table.getColumns().get(0));
            c0.setCellFactory(column -> {
                RXTableCell<Integer, String> cell = new RXTableCell<>();
                cell.styleProperty().bind(Bindings.when(cell.indexProperty().isEqualTo(2))
                        .then("-fx-alignment: center-right;").otherwise(""));
                return cell;
            });
            StackPane root = host(table, 400, 300);
            pump(root);
            assertEquals(Pos.CENTER_RIGHT, cellIn(bodyRow(table, 2), c0).getAlignment());
            assertEquals(Pos.CENTER_LEFT, cellIn(bodyRow(table, 3), c0).getAlignment());
            c0.setStyle("-fx-alignment: center;");
            pump(root);
            assertEquals(Pos.CENTER_LEFT, cellIn(bodyRow(table, 3), c0).getAlignment());
            assertNotNull(bodyRow(table, 9), "the table lays out every row");
        });
    }

    // ==================== Lifecycle ====================

    @Test
    public void aNewRowFactoryOrSkinRebuildsThePinnedRows() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            table.getPinnedTopItems().add(100);
            StackPane root = host(table, 400, 300);
            pump(root);
            RXTableRow<?> first = pinnedRows(table, "top").get(0);
            table.setRowFactory(view -> {
                RXTableRow<Integer> row = new RXTableRow<>();
                row.getStyleClass().add("custom");
                return row;
            });
            pump(root);
            RXTableRow<?> row = pinnedRows(table, "top").get(0);
            assertTrue(row.getStyleClass().contains("custom"));
            assertEquals(100, row.getItem());
            assertTrue(first.isEmpty(), "the replaced row is emptied");
            assertNull(first.getItem());

            RXTableColumn<Integer, String> c0 = cast(table.getColumns().get(0));
            c0.setCellValueFactory(features -> new SimpleStringProperty("new " + features.getValue()));
            pump(root);
            assertEquals("new 100", cellsIn(pinnedRows(table, "top").get(0)).get(0).getText());

            Node oldArea = table.lookup(".pinned-rows.top");
            // A subclass: setSkin ignores a second skin of the installed class.
            table.setSkin(new RXTableViewSkin<>(table) { });
            pump(root);
            assertEquals(1, table.lookupAll(".pinned-rows.top").size(), "the old skin's area is gone");
            assertNotSame(oldArea, table.lookup(".pinned-rows.top"));
            assertTrue(row.isEmpty(), "the old skin's row is emptied");
            RXTableRow<?> rebuilt = pinnedRows(table, "top").get(0);
            assertEquals(100, rebuilt.getItem());
            assertEquals("new 100", cellsIn(rebuilt).get(0).getText());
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

    private static void onePass(Region root) {
        root.applyCss();
        root.layout();
    }

    private static void assertAreasAlignWithTheBody(RXTableView<?> table) {
        RXTableRow<?> body = bodyRow(table, 0);
        for (RXTableRow<?> pinned : List.of(pinnedRows(table, "top").get(0), pinnedRows(table, "bottom").get(0))) {
            for (RXTableCell<?, ?> cell : cellsIn(pinned)) {
                RXTableCell<?, ?> twin = cellIn(body, cell.getTableColumn());
                assertNotNull(twin, "the body shows the same columns: " + cell.getTableColumn().getText());
                assertEquals(sceneX(twin), sceneX(cell), 1e-6);
                assertEquals(twin.getWidth(), cell.getWidth(), 1e-6);
            }
            assertEquals(cellsIn(body).size(), cellsIn(pinned).size());
        }
        for (Label cell : summaryCells(table)) {
            Region header = header(table, columnTextOf(table, cell));
            assertEquals(sceneX(header), sceneX(cell), 1e-6);
            assertEquals(header.getWidth(), cell.getWidth(), 1e-6);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> RXTableColumn<Integer, T> cast(RXTableColumn<Integer, ?> column) {
        return (RXTableColumn<Integer, T>) column;
    }

    private static List<RXTableRow<?>> pinnedRows(RXTableView<?> table, String side) {
        List<RXTableRow<?>> rows = new ArrayList<>();
        Node content = table.lookup(".pinned-rows." + side + " > .content");
        for (Node node : ((Parent) content).getChildrenUnmodifiable()) {
            if (node instanceof RXTableRow<?> row) {
                rows.add(row);
            }
        }
        rows.sort((a, b) -> Double.compare(a.getLayoutY(), b.getLayoutY()));
        return rows;
    }

    private static List<Object> items(List<RXTableRow<?>> rows) {
        List<Object> items = new ArrayList<>();
        for (RXTableRow<?> row : rows) {
            items.add(row.getItem());
        }
        return items;
    }

    private static RXTableRow<?> bodyRow(RXTableView<?> table, int index) {
        for (Node node : table.lookup(".viewport").lookupAll(".rx-table-row")) {
            if (node instanceof RXTableRow<?> row && row.isVisible() && row.getIndex() == index) {
                return row;
            }
        }
        return null;
    }

    private static List<RXTableCell<?, ?>> cellsIn(RXTableRow<?> row) {
        List<RXTableCell<?, ?>> cells = new ArrayList<>();
        for (Node node : row.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getParent() != null) {
                cells.add(cell);
            }
        }
        cells.sort((a, b) -> Double.compare(sceneX(a), sceneX(b)));
        return cells;
    }

    private static RXTableCell<?, ?> cellIn(RXTableRow<?> row, RXTableColumn<?, ?> column) {
        for (RXTableCell<?, ?> cell : cellsIn(row)) {
            if (cell.getTableColumn() == column) {
                return cell;
            }
        }
        return null;
    }

    private static List<Label> summaryCells(RXTableView<?> table) {
        List<Label> cells = new ArrayList<>();
        for (Node node : table.lookupAll(".summary-cell")) {
            if (node instanceof Label label && label.getParent() != null && label.getParent().getParent() != null) {
                cells.add(label);
            }
        }
        return cells;
    }

    private static Label summaryCell(RXTableView<?> table, String columnText) {
        for (Label cell : summaryCells(table)) {
            if (columnTextOf(table, cell).equals(columnText)) {
                return cell;
            }
        }
        return null;
    }

    // Summary cells are matched to their column by position: the header cell at the
    // same scene x.
    private static String columnTextOf(RXTableView<?> table, Label cell) {
        for (Node node : table.lookupAll(".column-header")) {
            if (node instanceof Region header && header.isVisible() && Math.abs(sceneX(header) - sceneX(cell)) < 1e-6) {
                Label title = (Label) header.getChildrenUnmodifiable().get(0);
                return title.getText() == null ? "" : title.getText();
            }
        }
        return "";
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

    private static ScrollBar hbar(RXTableView<?> table) {
        for (Node node : table.getChildrenUnmodifiable()) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL) {
                return bar;
            }
        }
        throw new AssertionError("no horizontal scroll bar");
    }

    private static ScrollBar verticalBar(RXTableView<?> table) {
        for (Node node : table.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        throw new AssertionError("no vertical scroll bar");
    }

    private static double sceneX(Node node) {
        return node.localToScene(0, 0).getX();
    }

    private static double sceneY(Node node) {
        return node.localToScene(0, 0).getY();
    }

    private static void press(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void doubleClick(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    // shortcut maps to both control and meta so isShortcutDown() is true on any platform.
    private static void key(Node target, KeyCode code, boolean shortcut) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, shortcut, false, shortcut));
    }

    private static void wheel(Node target, double deltaY) {
        target.fireEvent(new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                false, false,
                0.0, deltaY, 0.0, deltaY,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null));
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
