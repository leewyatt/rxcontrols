package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableViewActionEvent;
import io.github.leewyatt.rxcontrols.skins.RXTableRowSkin;
import io.github.leewyatt.rxcontrols.skins.RXTableViewSkin;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Skin tests of {@link RXTableView}: header and row alignment, the two scroll bars,
 * horizontal and vertical virtualization, scrolling from the header, keyboard and mouse
 * selection, value and structure changes, scroll requests, style class mirroring and
 * skin disposal. Each test drives real (headless) layout passes.
 */
public class RXTableViewSkinTest {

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
        // Pin modena so the scroll bars get a real measured breadth.
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    // ==================== Alignment ====================

    @Test
    public void headerAndCellsShareColumnEdges() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(300, 12, 80);
            StackPane root = host(table, 500, 300);
            pump(root);
            assertColumnsAligned(table);
            hbar(table).setValue(137.5);
            pump(root);
            assertColumnsAligned(table);
            assertEquals(80.0, table.getColumns().get(3).getWidth(), "the laid-out width is published");
        });
    }

    @Test
    public void scrollBarsAreDecidedTogether() throws Exception {
        onFx(() -> {
            double[] chrome = measureChrome();
            double vbarWidth = chrome[0];
            double hbarHeight = chrome[1];
            double headerHeight = chrome[2];
            double columns = 5 * 80;

            // The columns fit only without the vertical bar, and the rows need it.
            RXTableView<Integer> narrow = table(100, 5, 80);
            Pane narrowRoot = unmanagedHost(narrow, 2 + columns + vbarWidth / 2, 200);
            assertTrue(isShown(verticalBar(narrow)));
            assertTrue(isShown(hbar(narrow)), "the vertical bar takes the width the columns needed");
            assertEquals(vbarWidth, filler(narrow).getWidth(), 0.5, "the filler covers the vertical bar");
            assertColumnsAligned(narrow);

            // The rows fit only without the horizontal bar, and the columns overflow.
            int rows = 6;
            RXTableView<Integer> shallow = table(rows, 8, 80);
            double height = 2 + headerHeight + rows * ROW + hbarHeight / 2;
            unmanagedHost(shallow, 300, height);
            assertTrue(isShown(hbar(shallow)));
            assertTrue(isShown(verticalBar(shallow)), "the horizontal bar takes the height the rows needed");
            assertColumnsAligned(shallow);

            // Both fit without bars: neither bar shows.
            RXTableView<Integer> exact = table(rows, 5, 80);
            unmanagedHost(exact, 2 + columns, 2 + headerHeight + rows * ROW);
            assertFalse(isShown(hbar(exact)));
            assertFalse(isShown(verticalBar(exact)));
            assertFalse(filler(exact).isVisible());
            assertTrue(narrowRoot.getChildren().contains(narrow));
        });
    }

    @Test
    public void nestedHeadersSpanTheirLeaves() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(10));
            RXTableColumn<Integer, String> id = column("Id", 0, 60);
            RXTableColumn<Integer, String> group = new RXTableColumn<>("Address");
            group.getColumns().addAll(column("Street", 1, 100), column("City", 2, 70));
            table.getColumns().addAll(id, group);
            pump(host(table, 400, 300));
            Region idHeader = header(table, "Id");
            Region groupHeader = header(table, "Address");
            Region street = header(table, "Street");
            Region city = header(table, "City");
            assertEquals(170.0, groupHeader.getWidth(), 0.01);
            assertEquals(sceneX(street), sceneX(groupHeader), 0.01);
            assertEquals(groupHeader.getHeight(), street.getHeight(), 0.5, "header rows share one height");
            assertEquals(street.getLayoutY(), city.getLayoutY(), 0.01);
            assertTrue(street.getLayoutY() >= groupHeader.getLayoutY() + groupHeader.getHeight() - 0.5);
            assertEquals(street.getLayoutY() + street.getHeight(), idHeader.getHeight(), 0.5,
                    "a shallow leaf spans both header rows");
            assertTrue(hasPseudo(groupHeader, "nested"));
            assertFalse(hasPseudo(street, "nested"));
            assertEquals(170.0, group.getWidth(), 0.01, "a group's width is its leaves'");
        });
    }

    // ==================== Frozen columns ====================

    @Test
    public void frozenColumnsStayPutWhileTheCenterScrolls() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(300, 12, 80);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.getColumns().get(11).setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = host(table, 500, 300);
            pump(root);
            double startX = sceneX(header(table, "C0"));
            double endX = sceneX(header(table, "C11"));
            assertEquals(sceneX(verticalBar(table)), endX + 80, 0.5, "the end column sits by the vertical bar");
            for (double offset : new double[] {0, 137.5, hbar(table).getMax()}) {
                hbar(table).setValue(offset);
                pump(root);
                int row = firstShownRow(table);
                assertEquals(startX, sceneX(header(table, "C0")), 1e-6);
                assertEquals(endX, sceneX(header(table, "C11")), 1e-6);
                assertEquals(startX, sceneX(cellAt(table, row, 0)), 1e-6);
                assertEquals(endX, sceneX(cellAt(table, row, 11)), 1e-6);
                assertColumnsAligned(table);
            }
            assertNotNull(((Region) cellAt(table, firstShownRow(table), 10).getParent()).getClip(),
                    "the scrolling cells are clipped where the frozen ones sit");
        });
    }

    @Test
    public void startColumnsFreezeAtTheRightInRightToLeft() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 12, 80);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region viewport = (Region) table.lookup(".viewport");
            double right = viewport.localToScene(viewport.getLayoutBounds()).getMaxX();
            Region start = header(table, "C0");
            hbar(table).setValue(200);
            pump(root);
            assertEquals(right, start.localToScene(start.getLayoutBounds()).getMaxX(), 1e-6);
            assertColumnsAligned(table);
        });
    }

    @Test
    public void changingTheFrozenSideMovesTheColumnToItsEdge() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 8, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            RXTableColumn<Integer, ?> moved = table.getColumns().get(5);
            moved.setFrozenSide(RXTableColumn.FrozenSide.START);
            pump(root);
            assertSame(moved, table.getVisibleLeafColumns().get(0));
            assertEquals(sceneX(table.lookup(".viewport")), sceneX(header(table, "C5")), 1e-6);
            assertEquals("start-segment", segmentOf(cellAt(table, 0, 0)));
            assertColumnsAligned(table);
            moved.setFrozenSide(RXTableColumn.FrozenSide.END);
            pump(root);
            assertSame(moved, table.getVisibleLeafColumns().get(7));
            assertEquals("end-segment", segmentOf(cellAt(table, 0, 7)));
            assertColumnsAligned(table);
            moved.setFrozenSide(RXTableColumn.FrozenSide.NONE);
            pump(root);
            assertSame(moved, table.getVisibleLeafColumns().get(5));
            assertEquals("center-segment", segmentOf(header(table, "C5")));
        });
    }

    @Test
    public void tooWideFrozenColumnsScrollUntilThereIsRoom() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(5, 6, 80);
            RXTableColumn<Integer, ?> start = table.getColumns().get(0);
            RXTableColumn<Integer, ?> end = table.getColumns().get(5);
            start.setPrefWidth(150);
            start.setFrozenSide(RXTableColumn.FrozenSide.START);
            end.setPrefWidth(120);
            end.setFrozenSide(RXTableColumn.FrozenSide.END);
            Pane root = unmanagedHost(table, 2 + 400, 300);
            assertEquals("start-segment", segmentOf(header(table, "C0")));
            assertEquals("end-segment", segmentOf(header(table, "C5")));

            table.resize(2 + 260, 300);
            pump(root);
            assertEquals("start-segment", segmentOf(header(table, "C0")));
            assertEquals("center-segment", segmentOf(header(table, "C5")), "the end segment scrolls first");
            assertFalse(shadow(table, "end").isVisible(), "a scrolling segment casts no shadow");
            hbar(table).setValue(hbar(table).getMax());
            pump(root);
            assertNotNull(cellAt(table, 0, 5), "and can be scrolled to");
            assertColumnsAligned(table);

            table.resize(2 + 140, 300);
            pump(root);
            assertEquals("center-segment", segmentOf(header(table, "C0")), "then the start segment");
            assertColumnsAligned(table);

            table.resize(2 + 400, 300);
            pump(root);
            assertEquals("start-segment", segmentOf(header(table, "C0")));
            assertEquals("end-segment", segmentOf(header(table, "C5")));
            assertEquals("end-segment", segmentOf(cellAt(table, 0, 5)));
            assertColumnsAligned(table);
            assertEquals(RXTableColumn.FrozenSide.END, end.getFrozenSide(), "the property keeps its value");
        });
    }

    @Test
    public void frozenShadowsShowWhileColumnsScrollUnderThem() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 12, 80);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.getColumns().get(11).setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region start = shadow(table, "start");
            Region end = shadow(table, "end");
            assertFalse(start.isVisible(), "nothing is under the start segment yet");
            assertTrue(end.isVisible());
            assertEquals(sceneX(header(table, "C11")), sceneX(end) + end.getWidth(), 1e-6);
            assertTrue(end.getWidth() > 0);
            assertEquals(table.lookup(".header").localToScene(0, 0).getY(), end.localToScene(0, 0).getY(), 1e-6,
                    "the shadow starts at the top of the header");
            hbar(table).setValue(hbar(table).getMax());
            pump(root);
            assertTrue(start.isVisible());
            assertFalse(end.isVisible(), "nothing is left to scroll under the end segment");
            assertEquals(sceneX(header(table, "C0")) + 80, sceneX(start), 1e-6);

            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.NONE);
            table.getColumns().get(11).setFrozenSide(RXTableColumn.FrozenSide.NONE);
            hbar(table).setValue(100);
            pump(root);
            assertFalse(start.isVisible());
            assertFalse(end.isVisible());
        });
    }

    @Test
    public void framesFitOnAFractionalScaleWithoutAnythingToScroll() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(5));
            table.getColumns().add(column("Id", 0, 90));
            table.getColumns().add(column("Name", 1, 120));
            table.getColumns().add(column("Amount", 2, 100));
            table.getColumns().add(column("Action", 3, 50));
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            table.getColumns().get(1).setFlexGrow(1);
            table.getColumns().get(3).setFrozenSide(RXTableColumn.FrozenSide.END);
            StackPane root = new StackPane(table);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 600, 300));
            for (double scale : new double[] {1.25, 1.5, 1.75}) {
                stage.setRenderScaleX(scale);
                stage.setRenderScaleY(scale);
                for (int pixels = 0; pixels < 60; pixels++) {
                    double width = (Math.round(600 * scale) + pixels) / scale;
                    String at = width + " at " + scale;
                    root.resize(width, 300);
                    pump(root);
                    assertFalse(isShown(hbar(table)), "every column fits, " + at);
                    assertFalse(shadow(table, "end").isVisible(), "no end shadow, " + at);
                    key(table, KeyCode.RIGHT, false, false);
                    pump(root);
                    assertFalse(shadow(table, "start").isVisible(), "nothing scrolled, " + at);
                    double centerRight = sceneX(header(table, "Amount")) + header(table, "Amount").getWidth();
                    assertEquals(sceneX(header(table, "Action")), centerRight, 1e-3, "no gap or overlap, " + at);
                }
            }
        });
    }

    @Test
    public void aGroupThatBecomesALeafTakesItsWholeHeaderBack() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(5));
            RXTableColumn<Integer, String> group = new RXTableColumn<>("Wide");
            for (int c = 1; c <= 4; c++) {
                group.getColumns().add(column("G" + c, c, 150));
            }
            group.setCellValueFactory(features -> new SimpleStringProperty("w"));
            table.getColumns().add(column("C0", 0, 80));
            table.getColumns().add(group);
            table.getColumns().add(column("C5", 5, 80));
            StackPane root = host(table, 400, 300);
            pump(root);
            hbar(table).setValue(300);
            pump(root);
            group.getColumns().clear();
            group.setPrefWidth(120);
            hbar(table).setValue(0);
            pump(root);
            Region cell = header(table, "Wide");
            Region plain = header(table, "C0");
            Label title = (Label) cell.getChildrenUnmodifiable().get(0);
            Label plainTitle = (Label) plain.getChildrenUnmodifiable().get(0);
            assertEquals(plainTitle.getLayoutX(), title.getLayoutX(), 1e-6);
            assertEquals(cell.getWidth() - plain.getWidth(), title.getWidth() - plainTitle.getWidth(), 1e-6);
        });
    }

    @Test
    public void aWideGroupKeepsItsTitleInView() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = new RXTableView<>(numbers(5));
            RXTableColumn<Integer, String> group = new RXTableColumn<>("Wide");
            for (int c = 1; c <= 4; c++) {
                group.getColumns().add(column("G" + c, c, 150));
            }
            table.getColumns().add(column("C0", 0, 80));
            table.getColumns().add(group);
            for (int c = 5; c < 9; c++) {
                table.getColumns().add(column("C" + c, c, 80));
            }
            StackPane root = host(table, 400, 300);
            pump(root);
            Region viewport = (Region) table.lookup(".viewport");
            double left = sceneX(viewport);
            double right = left + viewport.getWidth();
            Label title = (Label) header(table, "Wide").getChildrenUnmodifiable().get(0);
            for (double offset : new double[] {0, 300, 500}) {
                hbar(table).setValue(offset);
                pump(root);
                double titleLeft = sceneX(title);
                assertTrue(titleLeft >= left - 0.5, "title left edge in view at offset " + offset);
                assertTrue(titleLeft + title.getWidth() <= right + 0.5, "title right edge in view at offset " + offset);
            }
        });
    }

    @Test
    public void scrollingToAFrozenColumnKeepsTheOffset() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 12, 80);
            table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
            StackPane root = host(table, 400, 300);
            pump(root);
            key(table, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(80.0, hbar(table).getValue(), 0.01, "the side arrows step through the scrolling columns");
            table.scrollToColumn(table.getColumns().get(0));
            pump(root);
            assertEquals(80.0, hbar(table).getValue(), 0.01, "a frozen column is always in view");
        });
    }

    // ==================== Virtualization ====================

    @Test
    public void onlyColumnsInViewHaveCells() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(100_000, 200, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            int rowsInView = (int) Math.ceil(300 / ROW) + 1;
            int columnsInView = (int) Math.ceil(400 / 80.0) + 1;
            assertTrue(cells(table).size() <= rowsInView * columnsInView,
                    "cells exist only for columns and rows in view, was " + cells(table).size());
            hbar(table).setValue(80 * 100 + 30);
            pump(root);
            for (RXTableCell<?, ?> cell : cells(table)) {
                int column = table.getVisibleLeafColumns().indexOf(cell.getTableColumn());
                assertTrue(column >= 100 && column <= 106, "column " + column + " is in view");
            }
        });
    }

    @Test
    public void defaultCellsAreReusedAndFactoryCellsAreNot() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 40, 80);
            AtomicInteger created = new AtomicInteger();
            RXTableColumn<Integer, String> custom = column("Custom", 99, 80);
            custom.setCellFactory(c -> {
                created.incrementAndGet();
                return new RXTableCell<>();
            });
            table.getColumns().add(0, custom);
            StackPane root = host(table, 400, 300);
            pump(root);
            int initial = created.get();
            assertTrue(initial > 0);
            Set<RXTableCell<?, ?>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (int step = 1; step <= 20; step++) {
                hbar(table).setValue(step * 80.0);
                pump(root);
                seen.addAll(cells(table));
            }
            int perFrame = cells(table).size();
            assertTrue(seen.size() <= 2 * perFrame,
                    "default cells are reused across columns: " + seen.size() + " distinct for " + perFrame);
            hbar(table).setValue(0);
            pump(root);
            assertTrue(created.get() > initial, "factory cells are created again for their column");
        });
    }

    @Test
    public void factoryCellsNeverServeAnotherColumn() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 30, 80);
            RXTableColumn<Integer, String> custom = column("Custom", 99, 80);
            table.getColumns().set(1, custom);
            List<RXTableCell<?, ?>> made = new ArrayList<>();
            custom.setCellFactory(c -> {
                RXTableCell<Integer, String> cell = new RXTableCell<>();
                made.add(cell);
                return cell;
            });
            StackPane root = host(table, 400, 300);
            pump(root);
            assertFalse(made.isEmpty());
            assertTrue(made.contains(cellAt(table, 0, 1)), "the column shows its factory cells");
            // Switching the factory off swaps the column back to default cells.
            custom.setCellFactory(null);
            pump(root);
            assertFalse(made.contains(cellAt(table, 0, 1)));
            for (int step = 1; step <= 20; step++) {
                hbar(table).setValue(step * 80.0);
                pump(root);
                for (RXTableCell<?, ?> cell : cells(table)) {
                    assertFalse(made.contains(cell), "a factory cell shows " + cell.getTableColumn().getText());
                }
            }
        });
    }

    @Test
    public void fractionalOffsetsStillFillTheRightEdge() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(5, 10, 100);
            StackPane root = host(table, 500, 300);
            pump(root);
            Region viewport = (Region) table.lookup(".viewport");
            double right = sceneX(viewport) + viewport.getWidth();
            for (double offset : new double[] {102.4, 102.6, 150.5, 233.7}) {
                hbar(table).setValue(offset);
                pump(root);
                double reach = 0.0;
                for (RXTableCell<?, ?> cell : cells(table)) {
                    if (cell.getIndex() == 0) {
                        reach = Math.max(reach, sceneX(cell) + cell.getWidth());
                    }
                }
                assertTrue(reach >= right, "cells reach the right edge at offset " + offset);
                assertColumnsAligned(table);
            }
        });
    }

    @Test
    public void headerFollowsItsCellsContent() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 3, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            Region header = (Region) table.lookup(".header");
            double plain = header.getHeight();
            Region tall = new Region();
            tall.setMinSize(10, 60);
            tall.setPrefSize(10, 60);
            table.getColumns().get(1).setGraphic(tall);
            pump(root);
            assertTrue(header.getHeight() >= 60.0, "a taller header cell makes the header taller");
            table.getColumns().get(1).setGraphic(null);
            pump(root);
            assertEquals(plain, header.getHeight(), 1e-6, "and a shorter one makes it shorter again");
        });
    }

    @Test
    public void aSkinThatIsNeverInstalledStaysOut() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 3, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            int children = table.getChildrenUnmodifiable().size();
            // A second skin of the installed class is ignored by setSkin.
            table.setSkin(new RXTableViewSkin<>(table));
            pump(root);
            assertEquals(children, table.getChildrenUnmodifiable().size());
            key(table, KeyCode.DOWN, false, false);
            key(table, KeyCode.DOWN, false, false);
            assertEquals(1, table.getSelectionModel().getSelectedIndex(), "each key press moves one row");

            RXTableRow<Integer> row = new RXTableRow<>();
            row.setSkin(new RXTableRowSkin<>(row));
            int rowChildren = row.getChildrenUnmodifiable().size();
            row.setSkin(new RXTableRowSkin<>(row));
            assertEquals(rowChildren, row.getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void scrollingDownOneRowRebindsOneRow() throws Exception {
        onFx(() -> {
            AtomicInteger rebinds = new AtomicInteger();
            RXTableView<Integer> table = table(1000, 5, 80);
            table.setSmoothScrolling(false);
            table.setRowFactory(t -> new RXTableRow<>() {
                @Override
                public void updateIndex(int i) {
                    super.updateIndex(i);
                    if (i >= 0) {
                        rebinds.incrementAndGet();
                    }
                }
            });
            StackPane root = host(table, 400, 300);
            pump(root);
            rebinds.set(0);
            table.scrollBy(ROW);
            pump(root);
            assertEquals(1, rebinds.get(), "rows that stay in view keep their index");
        });
    }

    // ==================== Scrolling ====================

    @Test
    public void wheelOverTheHeaderScrollsTheBody() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(1000, 20, 80);
            table.setSmoothScrolling(false);
            StackPane root = host(table, 400, 300);
            pump(root);
            Node header = table.lookup(".header");
            wheel(header, 0.0, -3 * ROW);
            pump(root);
            assertTrue(firstShownRow(table) > 0, "the rows scrolled");
            wheel(header, -100.0, 0.0);
            pump(root);
            assertTrue(hbar(table).getValue() > 0.0, "the columns scrolled");
            assertColumnsAligned(table);
        });
    }

    @Test
    public void scrollRequestsShowTheRowAndTheColumn() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(5000, 60, 80);
            table.scrollTo(2500);
            table.scrollToColumn(table.getColumns().get(30));
            StackPane root = host(table, 400, 300);
            pump(root);
            assertNotNull(cellAt(table, 2500, 30), "requests made before the first layout apply on it");
            table.scrollTo(10, RXScrollAlignment.START);
            pump(root);
            assertEquals(10, firstShownRow(table));
            table.scrollToColumn(table.getColumns().get(2));
            pump(root);
            assertEquals(160.0, hbar(table).getValue(), 0.01, "the column lands at the near edge");
        });
    }

    // An application that keeps the current row in the middle.
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void scrollRequestedWhileAKeyMovesTheCursorWins(boolean selecting) throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(500, 3, 80);
            if (!selecting) {
                table.setSelectionModel(null);
            }
            StackPane root = host(table, 400, 300);
            table.scrollTo(250, RXScrollAlignment.CENTER);
            pump(root);
            press(cellAt(table, 250, 0), false, false);
            double middle = cellAt(table, 250, 0).localToScene(0, 0).getY();
            ReadOnlyIntegerProperty current = selecting
                    ? table.getSelectionModel().selectedIndexProperty() : table.focusedIndexProperty();
            current.addListener((observable, old, index) ->
                    table.scrollTo(index.intValue(), RXScrollAlignment.CENTER));
            for (int i = 0; i < 3; i++) {
                key(table, KeyCode.DOWN, false, false);
                pump(root);
            }
            assertEquals(253, current.get());
            assertEquals(middle, cellAt(table, 253, 0).localToScene(0, 0).getY(), 0.01, "in the middle, as requested");
        });
    }

    @Test
    public void sideArrowsStepThroughColumns() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(50, 20, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            key(table, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(80.0, hbar(table).getValue(), 0.01);
            key(table, KeyCode.LEFT, false, false);
            pump(root);
            assertEquals(0.0, hbar(table).getValue(), 0.01);
            table.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            pump(root);
            key(table, KeyCode.LEFT, false, false);
            pump(root);
            assertEquals(80.0, hbar(table).getValue(), 0.01, "right-to-left swaps the side arrows");
        });
    }

    // ==================== Selection ====================

    @Test
    public void keyboardMovesTheCursorAndSelection() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(500, 4, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            AtomicReference<RXTableViewActionEvent<Integer>> action = new AtomicReference<>();
            table.setOnAction(action::set);
            StackPane root = host(table, 400, 300);
            pump(root);
            key(table, KeyCode.DOWN, false, false);
            assertEquals(0, table.getSelectionModel().getSelectedIndex());
            key(table, KeyCode.DOWN, false, false);
            key(table, KeyCode.DOWN, true, false);
            key(table, KeyCode.DOWN, true, false);
            assertEquals(List.of(1, 2, 3), sortedSelection(table));
            assertEquals(3, table.getFocusedIndex());
            key(table, KeyCode.END, false, false);
            pump(root);
            assertEquals(List.of(499), sortedSelection(table));
            assertNotNull(cellAt(table, 499, 0), "the cursor row is scrolled into view");
            assertTrue(hasPseudo(rowAt(table, 499), "focused"));
            assertTrue(rowAt(table, 499).isSelected());
            key(table, KeyCode.ENTER, false, false);
            assertNotNull(action.get());
            assertEquals(499, action.get().getIndex());
            assertEquals(499, action.get().getItem());
            key(table, KeyCode.A, false, true);
            assertEquals(500, table.getSelectionModel().getSelectedIndices().size());
        });
    }

    @Test
    public void mouseSelectsRows() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(100, 4, 80);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            AtomicReference<RXTableViewActionEvent<Integer>> action = new AtomicReference<>();
            table.setOnAction(action::set);
            StackPane root = host(table, 400, 300);
            pump(root);
            press(cellAt(table, 3, 1), false, false);
            assertEquals(List.of(3), sortedSelection(table));
            assertEquals(3, table.getFocusedIndex());
            press(cellAt(table, 5, 2), false, true);
            assertEquals(List.of(3, 5), sortedSelection(table));
            press(cellAt(table, 7, 0), true, false);
            assertEquals(List.of(5, 6, 7), sortedSelection(table), "Shift extends from the last pressed row");
            doubleClick(cellAt(table, 6, 3));
            assertNotNull(action.get());
            assertEquals(6, action.get().getIndex());
        });
    }

    @Test
    public void aPressSelectsItsRowWhenAListenerOfTheCursorRemovesARow() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(20, 2, 80);
            StackPane root = host(table, 300, 300);
            pump(root);
            table.getSelectionModel().select(0);
            // As a blank draft row that is removed when the cursor leaves it.
            table.focusedIndexProperty().addListener((observable, old, now) -> {
                if (old.intValue() == 0 && table.getItems().get(0) == 0) {
                    table.getItems().remove(0);
                }
            });
            press(cellAt(table, 3, 1), false, false);
            assertEquals(3, table.getSelectionModel().getSelectedItem(), "the pressed row, one index up now");
            assertEquals(2, table.getFocusedIndex());
        });
    }

    @Test
    public void anArrowKeySelectsTheNextRowWhenAListenerOfTheCursorRemovesARow() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(20, 2, 80);
            StackPane root = host(table, 300, 300);
            pump(root);
            table.getSelectionModel().select(0);
            table.focusedIndexProperty().addListener((observable, old, now) -> {
                if (old.intValue() == 0 && table.getItems().get(0) == 0) {
                    table.getItems().remove(0);
                }
            });
            key(table, KeyCode.DOWN, false, false);
            assertEquals(1, table.getSelectionModel().getSelectedItem(), "the next row, one index up now");
            assertEquals(0, table.getFocusedIndex());
        });
    }

    // ==================== Changes ====================

    @Test
    public void cellsFollowValueChanges() throws Exception {
        onFx(() -> {
            ObservableList<SimpleStringProperty> items = FXCollections.observableArrayList();
            for (int i = 0; i < 20; i++) {
                items.add(new SimpleStringProperty("v" + i));
            }
            RXTableView<SimpleStringProperty> table = new RXTableView<>(items);
            RXTableColumn<SimpleStringProperty, String> value = new RXTableColumn<>("Value");
            value.setCellValueFactory(features -> features.getValue());
            table.getColumns().add(value);
            StackPane root = host(table, 300, 300);
            pump(root);
            items.get(2).set("changed");
            assertEquals("changed", cellAt(table, 2, 0).getText(), "a value change shows at once");
            value.setConverter(new StringConverter<>() {
                @Override
                public String toString(String object) {
                    return "<" + object + ">";
                }

                @Override
                public String fromString(String string) {
                    return string;
                }
            });
            pump(root);
            assertEquals("<v3>", cellAt(table, 3, 0).getText());
            value.setCellValueFactory(features -> new SimpleStringProperty("x"));
            pump(root);
            assertEquals("<x>", cellAt(table, 3, 0).getText());
        });
    }

    @Test
    public void itemAndColumnChangesRebindTheRows() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 4, 80);
            StackPane root = host(table, 400, 300);
            pump(root);
            table.getSelectionModel().select(2);
            table.getItems().add(0, 100);
            pump(root);
            assertEquals("r100c0", cellAt(table, 0, 0).getText());
            assertEquals(3, table.getSelectionModel().getSelectedIndex(), "the selection follows its item");
            assertTrue(rowAt(table, 3).isSelected());
            assertFalse(rowAt(table, 2).isSelected());
            RXTableColumn<Integer, ?> removed = table.getColumns().remove(1);
            pump(root);
            for (RXTableCell<?, ?> cell : cells(table)) {
                assertTrue(cell.getTableColumn() != removed, "no cell of a removed column stays");
            }
            assertNull(header(table, "C1"));
            assertColumnsAligned(table);
            table.setItems(numbers(5));
            pump(root);
            assertEquals("r4c0", cellAt(table, 4, 0).getText());
            assertEquals(2, table.getSelectionModel().getSelectedIndex(),
                    "a new list keeps the selected item where it is found");
            assertTrue(rowAt(table, 2).isSelected());
            assertFalse(rowAt(table, 3).isSelected());
        });
    }

    @Test
    public void emptyTableShowsPlaceholderBelowTheHeader() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(0, 3, 80);
            Label placeholder = new Label("Nothing");
            table.setPlaceholder(placeholder);
            StackPane root = host(table, 400, 300);
            pump(root);
            assertTrue(placeholder.isVisible() && placeholder.getParent().isVisible());
            assertTrue(hasPseudo(table, "empty"));
            assertTrue(table.lookup(".header").getLayoutBounds().getHeight() > 0, "the header stays");
            table.getItems().add(1);
            pump(root);
            assertFalse(table.lookup(".placeholder").isVisible());
            assertNull(placeholder.getParent(), "the placeholder node is let go");
            assertNotNull(cellAt(table, 0, 0));
        });
    }

    @Test
    public void fixedCellSizeSetsTheRowHeight() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(30, 3, 80);
            table.setFixedCellSize(40);
            StackPane root = host(table, 400, 300);
            pump(root);
            assertEquals(40.0, rowAt(table, 1).getHeight(), 0.01);
            table.setFixedCellSize(-5);
            pump(root);
            assertEquals(RXTableView.DEFAULT_FIXED_CELL_SIZE, rowAt(table, 1).getHeight(), 0.01,
                    "a non-positive size uses the default");
        });
    }

    @Test
    public void columnStyleClassesAreMirrored() throws Exception {
        onFx(() -> {
            RXTableView<Integer> table = table(10, 3, 80);
            RXTableColumn<Integer, ?> price = table.getColumns().get(1);
            price.getStyleClass().add("price");
            StackPane root = host(table, 400, 300);
            pump(root);
            assertTrue(cellAt(table, 0, 1).getStyleClass().contains("price"));
            assertTrue(header(table, "C1").getStyleClass().contains("price"));
            assertFalse(cellAt(table, 0, 0).getStyleClass().contains("price"));
            price.getStyleClass().remove("price");
            assertFalse(cellAt(table, 0, 1).getStyleClass().contains("price"));
            assertTrue(cellAt(table, 0, 1).getStyleClass().contains("rx-table-cell"));
            assertFalse(header(table, "C1").getStyleClass().contains("price"));
        });
    }

    // ==================== Disposal ====================

    @Test
    public void disposedSkinIsCollectable() throws Exception {
        List<WeakReference<Object>> disposed = new ArrayList<>();
        List<Object> kept = new ArrayList<>();
        onFx(() -> {
            RXTableView<Integer> table = table(50, 6, 80);
            StackPane root = host(table, 300, 200);
            pump(root);
            key(table, KeyCode.DOWN, false, false);
            disposed.add(new WeakReference<>(table.getSkin()));
            assertEquals(0, table.getFocusedIndex());
            table.setSkin(null);
            assertTrue(table.getChildrenUnmodifiable().isEmpty(), "the skin's nodes are removed");
            assertEquals(-1, table.getFocusedIndex());
            // The next CSS pass installs a fresh default skin.
            pump(root);
            kept.add(table);
            kept.addAll(table.getColumns());
        });
        for (int i = 0; i < 50 && disposed.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(disposed.get(0).get(), "the columns and the table do not keep the disposed skin");
        assertEquals(7, kept.size());
    }

    @Test
    public void itemsListDoesNotKeepTheTable() throws Exception {
        ObservableList<Integer> shared = numbers(50);
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXTableView<Integer> table = table(0, 3, 80);
            table.setItems(shared);
            pump(host(table, 300, 200));
            dropped.add(new WeakReference<>(table));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get());
        assertEquals(50, shared.size());
    }

    @Test
    public void selectionModelDoesNotKeepTheTable() throws Exception {
        ObservableList<Integer> shared = numbers(50);
        List<RXIndexedSelectionModel<Integer>> models = new ArrayList<>();
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXIndexedSelectionModel<Integer> model = new RXIndexedSelectionModel<>(new SimpleObjectProperty<>(shared));
            models.add(model);
            RXTableView<Integer> table = table(0, 3, 80);
            table.setItems(shared);
            table.setSelectionModel(model);
            StackPane root = host(table, 300, 200);
            pump(root);
            model.select(2);
            pump(root);
            assertTrue(rowAt(table, 2).isSelected(), "the table follows the application's model");
            dropped.add(new WeakReference<>(table));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get());
        assertEquals(List.of(2), models.get(0).getSelectedIndices());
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

    // Lays the table out at an exact size, outside of any parent layout.
    private static Pane unmanagedHost(RXTableView<?> table, double w, double h) {
        Pane root = new Pane(table);
        new Scene(root, 1000, 1000);
        table.setManaged(false);
        pump(root);
        table.resize(w, h);
        pump(root);
        return root;
    }

    // The vertical bar breadth, the horizontal bar height and the header height of a
    // plain table under Modena.
    private static double[] measureChrome() {
        RXTableView<Integer> probe = table(1000, 20, 80);
        unmanagedHost(probe, 300, 200);
        return new double[] {
                verticalBar(probe).getWidth(),
                hbar(probe).getHeight(),
                probe.lookup(".header").getLayoutBounds().getHeight()
        };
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

    private static ScrollBar verticalBar(RXTableView<?> table) {
        for (Node node : table.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.VERTICAL) {
                return bar;
            }
        }
        throw new AssertionError("no vertical scroll bar");
    }

    private static boolean isShown(ScrollBar bar) {
        return bar.isVisible() && bar.getWidth() > 0 && bar.getHeight() > 0;
    }

    private static Region filler(RXTableView<?> table) {
        return (Region) table.lookup(".header > .filler");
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

    private static List<RXTableCell<?, ?>> cells(RXTableView<?> table) {
        List<RXTableCell<?, ?>> cells = new ArrayList<>();
        for (Node node : table.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getTableRow() != null && cell.getTableRow().isVisible()) {
                cells.add(cell);
            }
        }
        return cells;
    }

    private static RXTableRow<?> rowAt(RXTableView<?> table, int index) {
        for (Node node : table.lookupAll(".rx-table-row")) {
            if (node instanceof RXTableRow<?> row && row.isVisible() && row.getIndex() == index) {
                return row;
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

    private static int firstShownRow(RXTableView<?> table) {
        int first = Integer.MAX_VALUE;
        for (Node node : table.lookupAll(".rx-table-row")) {
            if (node instanceof RXTableRow<?> row && row.isVisible() && !row.isEmpty()
                    && row.localToScene(0, row.getHeight()).getY() > table.lookup(".viewport").localToScene(0, 0).getY()) {
                first = Math.min(first, row.getIndex());
            }
        }
        return first;
    }

    private static List<Integer> sortedSelection(RXTableView<?> table) {
        List<Integer> selected = new ArrayList<>(table.getSelectionModel().getSelectedIndices());
        Collections.sort(selected);
        return selected;
    }

    // Every cell in view starts and ends where its column's header does.
    private static void assertColumnsAligned(RXTableView<?> table) {
        List<RXTableCell<?, ?>> cells = cells(table);
        assertFalse(cells.isEmpty());
        for (RXTableCell<?, ?> cell : cells) {
            Region header = header(table, cell.getTableColumn().getText());
            assertNotNull(header, "a column with cells has a header");
            assertTrue(header.isVisible(), "the header of a column in view is shown");
            assertEquals(sceneX(header), sceneX(cell), 1e-6, "left edge of " + cell.getTableColumn().getText());
            assertEquals(header.getWidth(), cell.getWidth(), 1e-6, "width of " + cell.getTableColumn().getText());
        }
    }

    // The segment a cell or a header cell sits in.
    private static String segmentOf(Node node) {
        for (String name : List.of("start-segment", "center-segment", "end-segment")) {
            if (node.getParent().getStyleClass().contains(name)) {
                return name;
            }
        }
        return null;
    }

    private static Region shadow(RXTableView<?> table, String side) {
        for (Node node : table.getChildrenUnmodifiable()) {
            if (node.getStyleClass().contains("frozen-shadow") && node.getStyleClass().contains(side)) {
                return (Region) node;
            }
        }
        throw new AssertionError("no " + side + " shadow");
    }

    private static double sceneX(Node node) {
        return node.localToScene(0, 0).getX();
    }

    private static boolean hasPseudo(Node node, String name) {
        return node.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals(name));
    }

    private static void press(Node target, boolean shift, boolean shortcut) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                shift, shortcut, false, shortcut, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    // Both presses and the click that reports the double-click, as the platform sends them.
    private static void doubleClick(Node target) {
        press(target, false, false);
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                false, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    // shortcut maps to both control and meta so isShortcutDown() is true on any platform.
    private static void key(Node target, KeyCode code, boolean shift, boolean shortcut) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut, false, shortcut));
    }

    private static void wheel(Node target, double deltaX, double deltaY) {
        target.fireEvent(new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                false, false,
                deltaX, deltaY, deltaX, deltaY,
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
