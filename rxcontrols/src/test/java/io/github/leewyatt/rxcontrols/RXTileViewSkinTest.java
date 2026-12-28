package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTileViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.TileViewAccess;
import io.github.leewyatt.rxcontrols.skins.RXTileViewSkin;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Skin / virtualization tests for {@link RXTileView}: column derivation, the
 * item-index to row/column mapping, large-list virtualization, scroll-bar width
 * accounting, scrolling (pending requests, wheel, NEAREST), the resize anchor,
 * churn discipline, in-row layout and the placeholder. Each test drives a real
 * (headless) layout pass.
 */
public class RXTileViewSkinTest {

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
        // Pin modena so the inner ScrollBar gets a real measured breadth.
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    // ==================== Column derivation & metrics ====================

    @Test
    public void emptyViewReportsEmptyMetricsAndPseudoClass() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            pump(host(view, 400, 300));
            assertEquals(0, view.getRowCount());
            assertTrue(view.getActualColumnCount() >= 1);
            assertTrue(view.getVisibleRange().isEmpty());
            assertTrue(view.getPseudoClassStates().stream()
                    .anyMatch(pc -> pc.getPseudoClassName().equals("empty")));
        });
    }

    @Test
    public void columnCountDerivedFromWidthWithoutScrollBar() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(6);
            view.setPrefTileWidth(100);
            view.setPrefTileHeight(100);
            view.setHgap(10);
            view.setVgap(10);
            pump(host(view, 350, 300));
            // floor((350 + 10) / (100 + 10)) = 3
            assertEquals(3, view.getActualColumnCount());
            assertEquals(2, view.getRowCount());
        });
    }

    @Test
    public void maxColumnsCapsDerivedCount() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(5);
            pump(host(view, 800, 300));
            assertEquals(5, view.getActualColumnCount());
            assertEquals(4, view.getRowCount());
        });
    }

    @Test
    public void maxColumnsClampsDerivedCount() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setPrefTileWidth(50);
            view.setHgap(0);
            StackPane root = host(view, 800, 300);
            pump(root);
            assertTrue(view.getActualColumnCount() > 2, "unclamped width yields many columns");

            view.setMaxColumns(2);
            pump(root);
            assertEquals(2, view.getActualColumnCount(), "maxColumns clamps the derived count");
        });
    }

    @Test
    public void maxColumnsCanBeSetFromCss() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setPrefTileWidth(50);
            view.setHgap(0);
            view.setStyle("-rx-max-columns: 3;");
            StackPane root = host(view, 800, 300);
            pump(root);
            assertEquals(3, view.getMaxColumns(), "max columns is settable from CSS");
            assertEquals(3, view.getActualColumnCount(), "the CSS cap drives the derived column count");
        });
    }

    @Test
    public void hgapParticipatesInColumnCount() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(6);
            view.setPrefTileWidth(100);
            view.setHgap(0);
            StackPane root = host(view, 350, 300);
            pump(root);
            assertEquals(3, view.getActualColumnCount());

            view.setHgap(60);
            pump(root);
            // floor((350 + 60) / (100 + 60)) = floor(410 / 160) = 2
            assertEquals(2, view.getActualColumnCount());
        });
    }

    @Test
    public void lenientSizesAndGapsResolveAtLayoutUseSites() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(6);
            // prefTileWidth / prefTileHeight are lenient too now: an illegal value resolves
            // to the default (100) at the layout use-site, exactly like the gaps.
            view.setPrefTileWidth(0.0);
            view.setPrefTileHeight(-50.0);
            view.setHgap(Double.NaN);
            view.setVgap(Double.POSITIVE_INFINITY);
            pump(host(view, 350, 300));
            // floor((350 + 0) / (100 + 0)) = 3 — illegal prefTileWidth / hgap fall back to defaults.
            assertEquals(3, view.getActualColumnCount());
            RXTileCell<?> cell = cellByIndex(view, 0);
            assertNotNull(cell);
            assertEquals(100.0, cell.getWidth(), 1.0);
            assertEquals(100.0, cell.getHeight(), 1.0);
        });
    }

    // ==================== Virtualization & geometry ====================

    @Test
    public void cellKnowsItsRowAndColumn() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            pump(host(view, 400, 400));
            RXTileCell<?> cell = cellByIndex(view, 7);
            assertNotNull(cell, "cell for index 7 should be realized");
            assertEquals(2, cell.getRowIndex(), "7 / 3 = row 2");
            assertEquals(1, cell.getColumnIndex(), "7 % 3 = column 1");
        });
    }

    @Test
    public void largeListRealizesOnlyVisibleCells() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(10_000);
            view.setMaxColumns(4);
            view.setPrefTileHeight(100);
            view.setVgap(10);
            pump(host(view, 500, 400));
            int realized = view.lookupAll(".rx-tile-cell").size();
            assertTrue(realized > 0, "some cells are realized");
            assertTrue(realized < 100,
                    "only the visible window is realized, not all 10000 items (was " + realized + ")");
        });
    }

    @Test
    public void doublePrecisionGeometryAtMillionRows() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(1_000_000);
            view.setMaxColumns(1);
            view.setPrefTileHeight(100);
            view.setVgap(10);
            StackPane root = host(view, 300, 400);
            pump(root);
            view.scrollTo(999_999);
            pump(root);
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertFalse(range.isEmpty());
            assertEquals(999_999, range.lastIndex(), "the last item is reachable with no precision loss");
            assertTrue(range.firstIndex() > 999_000, "scrolled to the very end");
        });
    }

    @Test
    public void shortFinalRowHasNoStaleCells() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(7);
            view.setMaxColumns(3);
            pump(host(view, 400, 600));
            // 7 items, 3 columns: rows 0-1 full (6 cells), row 2 holds only index 6.
            assertEquals(1, rowCells(view, 2).size(), "the short final row holds exactly one cell");
            assertNull(cellByIndex(view, 7), "no stale cell past the last item");
        });
    }

    @Test
    public void parkedCellReportsEmptyGridPositionDuringUpdateItem() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(7);
            view.setMaxColumns(3);
            AtomicInteger emptyUpdates = new AtomicInteger();
            AtomicInteger emptyRow = new AtomicInteger(Integer.MIN_VALUE);
            AtomicInteger emptyColumn = new AtomicInteger(Integer.MIN_VALUE);
            view.setCellFactory(tile -> new RXTileCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty) {
                        emptyUpdates.incrementAndGet();
                        emptyRow.set(getRowIndex());
                        emptyColumn.set(getColumnIndex());
                    }
                }
            });
            StackPane root = host(view, 400, 600);
            pump(root);

            int before = emptyUpdates.get();
            emptyRow.set(Integer.MIN_VALUE);
            emptyColumn.set(Integer.MIN_VALUE);
            view.getItems().setAll("Item 0");
            pump(root);

            assertTrue(emptyUpdates.get() > before, "shrinking the list parks previously realized cells");
            assertEquals(-1, emptyRow.get(), "empty cells report no data row during updateItem");
            assertEquals(-1, emptyColumn.get(), "empty cells report no column during updateItem");
        });
    }

    @Test
    public void visibleRangeTailIsClampedToItemCount() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(7);
            view.setMaxColumns(3);
            pump(host(view, 400, 600));
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertEquals(0, range.firstIndex());
            assertEquals(6, range.lastIndex(), "tail clamps to itemCount-1, not lastRow*cols+cols-1");
            assertEquals(7, range.size());
        });
    }

    @Test
    public void equalVisibleRangeDoesNotFireRepeatedNotifications() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 600);
            pump(root);

            AtomicInteger changes = new AtomicInteger();
            view.visibleRangeProperty().addListener((obs, oldRange, newRange) -> changes.incrementAndGet());

            view.requestLayout();
            pump(root);
            assertEquals(0, changes.get(), "an equal immutable range should not notify listeners again");
        });
    }

    @Test
    public void scrollBarWidthIsAccountedForInColumnCount() throws Exception {
        onFx(() -> {
            RXTileView<String> noBar = tiles(6);
            noBar.setPrefTileWidth(40);
            noBar.setHgap(0);
            // RXTileView's Modena-like chrome has 1px left/right padding, so an
            // outer width of 322 leaves the 320px content width this fixture needs.
            pump(host(noBar, 322, 600)); // 6 items fit without a vertical scroll bar
            int colsNoBar = noBar.getActualColumnCount();
            assertEquals(8, colsNoBar, "320 / 40 = 8 columns without a scroll bar");

            RXTileView<String> withBar = tiles(2000);
            withBar.setPrefTileWidth(40);
            withBar.setHgap(0);
            StackPane root = host(withBar, 322, 300); // overflow forces the scroll bar
            pump(root);
            int colsWithBar = withBar.getActualColumnCount();
            assertTrue(colsWithBar < colsNoBar,
                    "the measured scroll-bar breadth reduces the content width (no 18px hack)");
            pump(root);
            assertEquals(colsWithBar, withBar.getActualColumnCount(), "column count is stable, not oscillating");
        });
    }

    @Test
    public void minWidthReservesTinyContentViewportAndVerticalScrollBar() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(100);
            view.setPrefTileHeight(70);
            view.setHgap(0);
            view.setVgap(0);
            StackPane root = host(view, 80, 220);
            pump(root);

            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            assertNotNull(vbar, "the vertical scroll bar is present");
            assertTrue(vbar.isVisible(), "fixture must overflow vertically");

            double expectedMinWidth = view.getInsets().getLeft()
                    + 2.0
                    + vbar.prefWidth(-1)
                    + view.getInsets().getRight();
            assertEquals(expectedMinWidth, view.minWidth(-1), 1.0,
                    "computed min width reserves a tiny content viewport beside the internal scroll bar");
            assertTrue(view.getWidth() < view.getPrefTileWidth() + vbar.prefWidth(-1),
                    "a normal parent may allocate less than one target-width cell");

            Node contentLayer = view.lookup(".viewport > .content");
            assertTrue(contentLayer instanceof Region, "cells are hosted in a content layer");
            assertTrue(((Region) contentLayer).getWidth() > 0.0,
                    "the content area does not collapse to zero width");
            assertTrue(((Region) contentLayer).getWidth() < view.getPrefTileWidth(),
                    "the content area shrinks below the target cell width");
        });
    }

    @Test
    public void maxColumnsDoesNotExpandMinimumWidth() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(100);
            view.setPrefTileHeight(70);
            view.setHgap(0);
            view.setVgap(0);
            view.setMaxColumns(4);
            view.setItemsJustify(RXItemsJustify.START);
            StackPane root = host(view, 80, 220);
            pump(root);

            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            assertNotNull(vbar, "the vertical scroll bar is present");
            assertTrue(vbar.isVisible(), "fixture must overflow vertically");

            double expectedMinWidth = view.getInsets().getLeft()
                    + 2.0
                    + vbar.prefWidth(-1)
                    + view.getInsets().getRight();
            assertEquals(expectedMinWidth, view.minWidth(-1), 1.0,
                    "maxColumns does not expand min width beyond tiny content viewport and scroll bar");

            double expectedPrefWidth = view.getInsets().getLeft()
                    + 3.0 * view.getPrefTileWidth()
                    + vbar.prefWidth(-1)
                    + view.getInsets().getRight();
            assertEquals(expectedPrefWidth, view.prefWidth(-1), 1.0,
                    "pref width uses the default preferred columns when maxColumns is higher");
            assertEquals(1, view.getActualColumnCount(), "the narrow viewport derives one column");

            RXTileCell<?> cell = cellByIndex(view, 0);
            assertNotNull(cell);
            assertTrue(cell.getWidth() < view.getPrefTileWidth(),
                    "one derived column shrinks below the target width when the view is narrow");
        });
    }

    @Test
    public void stretchShrinksOneDerivedColumnWhenViewportIsNarrow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(100);
            view.setPrefTileHeight(70);
            view.setHgap(0);
            view.setVgap(0);
            view.setMaxColumns(4);
            view.setItemsJustify(RXItemsJustify.STRETCH);
            StackPane root = host(view, 80, 220);
            pump(root);

            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            assertNotNull(vbar, "the vertical scroll bar is present");
            assertTrue(vbar.isVisible(), "fixture must overflow vertically");

            double expectedMinWidth = view.getInsets().getLeft()
                    + 2.0
                    + vbar.prefWidth(-1)
                    + view.getInsets().getRight();
            assertEquals(expectedMinWidth, view.minWidth(-1), 1.0,
                    "min width remains tiny content viewport plus scroll bar in STRETCH");
            assertEquals(1, view.getActualColumnCount(), "the narrow viewport derives one column");

            RXTileCell<?> cell = cellByIndex(view, 0);
            assertNotNull(cell);
            assertTrue(cell.getWidth() < view.getPrefTileWidth(),
                    "STRETCH also shrinks the single column when the view is narrower than the target width");
        });
    }

    @Test
    public void fixedCellsShrinkBeforeVerticalScrollBarWhenViewportIsNarrow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(180);
            view.setPrefTileHeight(70);
            view.setHgap(0);
            view.setVgap(0);
            view.setItemsJustify(RXItemsJustify.START);
            StackPane root = host(view, 160, 220);
            pump(root);

            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            assertNotNull(vbar, "the vertical scroll bar is present");
            assertTrue(vbar.isVisible(), "fixture must overflow vertically");

            Node contentLayer = view.lookup(".viewport > .content");
            assertNotNull(contentLayer, "cells are hosted in a clipped content layer");
            RXTileCell<?> cell = cellByIndex(view, 0);
            assertNotNull(cell);
            assertTrue(cell.getWidth() < view.getPrefTileWidth(),
                    "forced allocation below target width shrinks the cell for this layout pass");

            assertTrue(contentLayer.getClip() instanceof Rectangle, "content layer has its own clip");
            Rectangle clip = (Rectangle) contentLayer.getClip();
            assertEquals(vbar.getLayoutX(), clip.getWidth(), 1.0,
                    "content rendering stops before the vertical scroll bar");
            assertTrue(cell.getWidth() <= clip.getWidth() + 1.0,
                    "the shrunken cell stays inside the scrollbar-free content area");

            Node viewport = view.lookup(".viewport");
            assertEquals(-viewport.getLayoutY(), vbar.getLayoutY(), 0.5,
                    "the scroll bar extends through the top chrome like ScrollPaneSkin");
            assertEquals(view.getHeight(), vbar.getHeight(), 1.0,
                    "the scroll bar spans the content height plus top/bottom chrome");
            List<Node> viewportChildren = ((Region) viewport).getChildrenUnmodifiable();
            assertTrue(viewportChildren.indexOf(vbar) > viewportChildren.indexOf(contentLayer),
                    "the scroll bar is rendered above the clipped content layer");
        });
    }

    @Test
    public void narrowSingleColumnFillsContentWidthWithConfiguredGap() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(180);
            view.setPrefTileHeight(70);
            // A configured gap must not be scaled or subtracted out of the lone
            // emergency-shrunk column: the single cell fills the full content width.
            view.setHgap(24);
            view.setVgap(0);
            view.setItemsJustify(RXItemsJustify.START);
            StackPane root = host(view, 140, 220);
            pump(root);

            assertEquals(1, view.getActualColumnCount(),
                    "a viewport narrower than one target-width column derives a single column");
            Region contentLayer = (Region) view.lookup(".viewport > .content");
            assertNotNull(contentLayer);
            RXTileCell<?> cell = cellByIndex(view, 0);
            assertNotNull(cell);
            assertTrue(cell.getWidth() < view.getPrefTileWidth(),
                    "the lone over-wide column shrinks below its target width");
            assertEquals(contentLayer.getWidth(), cell.getWidth(), 1.0,
                    "the shrunken cell fills the full content width; the configured gap is preserved, not "
                            + "scaled or subtracted out of the one-column row");
        });
    }

    // ==================== Scrolling & resize ====================

    @Test
    public void scrollToConsumesPendingRequestOnce() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(150);
            pump(root);
            assertFalse(TileViewAccess.hasPendingScroll(view), "the pending request is consumed on the next pass");
            assertTrue(view.getVisibleRange().firstIndex() > 0, "scrolled away from the top");
        });
    }

    @Test
    public void scrollToItemScrollsThroughTheSkin() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo("Item 300");
            pump(root);
            assertFalse(TileViewAccess.hasPendingScroll(view));
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertTrue(range.firstIndex() <= 300 && 300 <= range.lastIndex(),
                    "the requested item is in the visible range");
        });
    }

    @Test
    public void cellCssChangedByUpdateItemAppliesDuringScrollLayout() throws Exception {
        onFx(() -> {
            ObservableList<Integer> items = FXCollections.observableArrayList();
            for (int i = 0; i < 100; i++) {
                items.add(i);
            }
            RXTileView<Integer> view = new RXTileView<>(items);
            view.setMaxColumns(1);
            view.setPrefTileWidth(100);
            view.setPrefTileHeight(20);
            view.setVgap(0);
            view.setCellFactory(tile -> new RXTileCell<>() {
                @Override
                protected void updateItem(Integer item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                        setStyle("");
                    } else {
                        setText(Integer.toString(item));
                        setStyle("-fx-background-color: hsb(" + item + ", 55%, 80%);");
                    }
                }
            });

            StackPane root = host(view, 120, 100);
            pump(root);
            RXTileCell<?> firstCell = cellByIndex(view, 0);
            assertNotNull(firstCell);
            assertEquals(Color.hsb(0, 0.55, 0.80), cellFill(firstCell));

            view.scrollTo(30);
            root.applyCss();
            root.layout();

            RXTileCell<?> reusedCell = cellByIndex(view, 30);
            assertNotNull(reusedCell);
            assertEquals(Color.hsb(30, 0.55, 0.80), cellFill(reusedCell),
                    "cell CSS changed from updateItem must be applied in the same layout pass");
        });
    }

    @Test
    public void nearestAlignmentLeavesVisibleItemPut() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);

            view.scrollTo(2, RXScrollAlignment.NEAREST);
            pump(root);
            assertEquals(0, view.getVisibleRange().firstIndex(), "an already-visible target does not move");

            view.scrollTo(100, RXScrollAlignment.NEAREST);
            pump(root);
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertTrue(range.firstIndex() <= 100 && 100 <= range.lastIndex(),
                    "an off-screen NEAREST target scrolls just enough to reveal it");
        });
    }

    @Test
    public void centerAndEndAlignmentPositionTargetItemRow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(120);
            view.setMaxColumns(1);
            view.setPrefTileWidth(80);
            view.setPrefTileHeight(20);
            view.setVgap(0);
            StackPane root = host(view, 122, 202); // 1px chrome leaves 200px viewport height.
            pump(root);

            view.scrollTo(50, RXScrollAlignment.CENTER);
            pump(root);
            RXTileCell<?> centered = cellByIndex(view, 50);
            assertNotNull(centered);
            assertEquals(90.0, centered.getLayoutY(), 1.0,
                    "CENTER puts the 20px row in the middle of the 200px viewport");

            view.scrollTo(50, RXScrollAlignment.END);
            pump(root);
            RXTileCell<?> ended = cellByIndex(view, 50);
            assertNotNull(ended);
            assertEquals(180.0, ended.getLayoutY(), 1.0,
                    "END puts the 20px row at the bottom of the 200px viewport");
        });
    }

    @Test
    public void wheelScrollMovesViewportAndClamps() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setSmoothScrolling(false);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            Node viewport = view.lookup(".viewport");
            assertNotNull(viewport, "viewport node present");

            // Wheel down (negative deltaY) reveals lower content.
            fireWheel(viewport, -400);
            pump(root);
            assertTrue(view.getVisibleRange().firstIndex() > 0, "wheel scrolled down");

            // Wheel up past the top clamps at zero.
            fireWheel(viewport, 100_000);
            pump(root);
            assertEquals(0, view.getVisibleRange().firstIndex(), "clamped at the top");
        });
    }

    @Test
    public void emptyViewportReleasesWheelAfterPreviouslyScrollable() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setSmoothScrolling(false);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            Node viewport = view.lookup(".viewport");
            assertNotNull(viewport, "viewport node present");
            AtomicInteger bubbledWheelEvents = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbledWheelEvents.incrementAndGet());

            fireWheel(viewport, -400);
            pump(root);
            assertEquals(0, bubbledWheelEvents.get(), "scrollable viewport consumes wheel events");
            assertTrue(view.getVisibleRange().firstIndex() > 0, "wheel scrolled down");

            view.getItems().clear();
            pump(root);
            assertTrue(view.getVisibleRange().isEmpty(), "empty view publishes an empty range");
            fireWheel(viewport, -400);
            assertEquals(1, bubbledWheelEvents.get(), "empty viewport leaves wheel events for an enclosing scroller");
        });
    }

    @Test
    public void actualColumnCountChangeKeepsTopItemStable() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(100);
            view.setPrefTileWidth(50);
            view.setHgap(0);
            view.setMaxColumns(4);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(40, RXScrollAlignment.START); // pin to top (the default is NEAREST)
            pump(root);
            assertEquals(40, view.getVisibleRange().firstIndex());

            // Reflow to 6 columns: the previously-top item must stay visible.
            view.setMaxColumns(6);
            pump(root);
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertTrue(range.firstIndex() <= 40 && 40 <= range.lastIndex(),
                    "the resize anchor keeps the top item visible across a reflow (was " + range + ")");
        });
    }

    @Test
    public void lastPageClampOnShrink() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(400);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(399);
            pump(root);
            assertTrue(view.getVisibleRange().firstIndex() > 0);

            items.remove(5, items.size());
            pump(root);
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertFalse(range.isEmpty(), "the viewport is not left blank after a shrink");
            assertEquals(0, range.firstIndex(), "scroll clamped back to the top for the smaller list");
        });
    }

    // ==================== Churn discipline ====================

    @Test
    public void changingPrefTileWidthReusesCellsWhileFactoryChangeRecreates() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 600);
            pump(root);
            List<Node> before = new ArrayList<>(view.lookupAll(".rx-tile-cell"));
            assertFalse(before.isEmpty());

            view.setPrefTileHeight(80);
            pump(root);
            List<Node> afterResize = new ArrayList<>(view.lookupAll(".rx-tile-cell"));
            assertTrue(afterResize.containsAll(before), "a size change reuses the same cell instances");

            view.setCellFactory(v -> new RXTileCell<>());
            pump(root);
            List<Node> afterFactory = new ArrayList<>(view.lookupAll(".rx-tile-cell"));
            assertTrue(afterFactory.stream().noneMatch(before::contains),
                    "a cell-factory change recreates the pool (disjoint instances)");
        });
    }

    @Test
    public void itemMutationsUpdateRowCountAndContent() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(6);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 600);
            pump(root);
            assertEquals(2, view.getRowCount());

            items.addAll("Item 6", "Item 7", "Item 8");
            pump(root);
            assertEquals(3, view.getRowCount());
            assertNotNull(cellByIndex(view, 8), "a newly added item is realized");

            items.remove(5, items.size());
            pump(root);
            assertEquals(2, view.getRowCount());
            assertNull(cellByIndex(view, 8), "a removed item leaves no cell behind");
        });
    }

    @Test
    public void disposeStopsReactingToItemMutations() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(6);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 600);
            pump(root);
            int rowsBefore = view.getRowCount();

            view.setSkin(null); // disposes the current skin
            items.addAll("Item 6", "Item 7", "Item 8"); // must not be observed by the disposed skin
            assertEquals(rowsBefore, view.getRowCount(),
                    "a disposed skin no longer reacts to item mutations");
        });
    }

    // ==================== In-row layout ====================

    @Test
    public void stretchModeFillsTheRowEqually() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(3);
            view.setPrefTileWidth(90);
            view.setMaxColumns(3);
            view.setHgap(10);
            view.setItemsJustify(RXItemsJustify.STRETCH);
            pump(host(view, 320, 300));
            List<RXTileCell<?>> cells = rowCells(view, 0);
            assertEquals(3, cells.size());
            // (320 - 2*10) / 3 = 100 each, flush to the leading edge.
            assertEquals(0.0, cells.get(0).getLayoutX(), 1.0);
            assertEquals(100.0, cells.get(0).getWidth(), 1.5);
            assertEquals(100.0, cells.get(1).getWidth(), 1.5);
        });
    }

    @Test
    public void itemsJustifyPositionsTheBlock() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(2);
            view.setMaxColumns(2);
            view.setPrefTileWidth(100);
            view.setHgap(0);

            view.setItemsJustify(RXItemsJustify.START);
            StackPane root = host(view, 400, 300);
            pump(root);
            double startX = rowCells(view, 0).get(0).getLayoutX();
            assertEquals(0.0, startX, 1.0, "START hugs the leading edge");

            view.setItemsJustify(RXItemsJustify.CENTER);
            pump(root);
            double centerX = rowCells(view, 0).get(0).getLayoutX();

            view.setItemsJustify(RXItemsJustify.END);
            pump(root);
            double endX = rowCells(view, 0).get(0).getLayoutX();

            assertTrue(centerX > startX && endX > centerX, "CENTER and END shift the block right");
            assertEquals(endX / 2.0, centerX, 1.0, "CENTER offset is half of END");
        });
    }

    /**
     * Verifies a single partial data row justifies by the actual cells, not the
     * resolvable column count — mirroring RXTilePane, so sparse content centers
     * like CSS justify-content instead of hugging a phantom full row.
     */
    @Test
    public void sparseSingleRowJustifiesByActualCells() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(3);
            view.setPrefTileWidth(100);
            view.setHgap(0);
            view.setItemsJustify(RXItemsJustify.CENTER);
            StackPane root = host(view, 820, 300);
            pump(root);

            // 820 px resolves 8 columns; the 3-cell block (300) centers at about
            // 260 (minus the viewport chrome) — a phantom full-row block would
            // leave it at ~10.
            double centerX = firstCellX(view);
            assertEquals(260.0, centerX, 2.0, "CENTER centers the actual cells");

            view.setItemsJustify(RXItemsJustify.END);
            pump(root);
            assertEquals(2.0 * centerX, firstCellX(view), 2.0, "END slack is twice the CENTER slack");
        });
    }

    @Test
    public void spaceModesDistributeRowSlack() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(8);
            view.setMaxColumns(4);
            view.setPrefTileWidth(60);
            view.setHgap(10);
            StackPane root = host(view, 400, 400);

            // Fixture: N=4, prefTileWidth=60, hgap=10, no scroll bar; the slack is
            // S = content width - (4*60 + 3*10), read from the clipped content area
            // (the view's chrome leaves less than 400). Absolute values pin each
            // divisor. Each cell x is snapped on its own (no accumulated rounding), so
            // an edge is within half a pixel of exact and a gap within one pixel.
            view.setItemsJustify(RXItemsJustify.SPACE_BETWEEN);
            pump(root);
            double slack = ((Rectangle) view.lookup(".viewport > .content").getClip()).getWidth()
                    - (4 * 60.0 + 3 * 10.0);
            double betweenEdge = firstCellX(view);
            double betweenGap = firstGap(view);
            assertEquals(0.0, betweenEdge, 0.5, "SPACE_BETWEEN keeps the edges flush");
            assertEquals(10.0 + slack / 3.0, betweenGap, 1.0, "between gap = hgap + S/(N-1)");

            view.setItemsJustify(RXItemsJustify.SPACE_AROUND);
            pump(root);
            double aroundEdge = firstCellX(view);
            double aroundGap = firstGap(view);
            assertEquals(slack / 8.0, aroundEdge, 0.5, "AROUND edge = S/(2N)");
            assertEquals(10.0 + slack / 4.0, aroundGap, 1.0, "AROUND gap = hgap + S/N");

            view.setItemsJustify(RXItemsJustify.SPACE_EVENLY);
            pump(root);
            double evenlyEdge = firstCellX(view);
            double evenlyGap = firstGap(view);
            assertEquals(slack / 5.0, evenlyEdge, 0.5, "EVENLY edge = S/(N+1)");
            assertEquals(10.0 + slack / 5.0, evenlyGap, 1.0, "EVENLY gap = hgap + S/(N+1)");

            assertTrue(betweenEdge < aroundEdge && aroundEdge < evenlyEdge,
                    "the edge gap grows BETWEEN < AROUND < EVENLY");
        });
    }

    @Test
    public void stretchReachesTheClipEdgeWithFractionalPadding() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(4);
            view.setPadding(new Insets(0.0, 0.6, 0.0, 0.6));
            view.setPrefTileWidth(60);
            view.setHgap(0);
            view.setItemsJustify(RXItemsJustify.STRETCH);
            StackPane root = new StackPane(view);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 400, 400));
            double scale = 1.5;
            stage.setRenderScaleX(scale);
            // 452 device pixels: the clip edge computes to 299.99999999999994, a rounding error
            // below the grid line at 300.
            double width = 452 / scale;
            root.resize(width, 400);
            pump(root);
            Rectangle clip = (Rectangle) view.lookup(".viewport > .content").getClip();
            double clipRight = clip.getX() + clip.getWidth();
            // The row may only end short of the clip by the part that is off the grid.
            double gridRight = Math.floor(clipRight * scale + 1e-6) / scale;
            List<RXTileCell<?>> row = rowCells(view, 0);
            RXTileCell<?> last = row.get(row.size() - 1);
            assertEquals(gridRight, last.getLayoutX() + last.getWidth(), 1e-6,
                    "width " + width + ": last cell edge, clip " + clipRight);
        });
    }

    /**
     * Verifies a view at its own preferred width shows its preferred column count at
     * every render scale while the vertical scroll bar shows: the preferred width adds
     * up the snapped tile width and gap the columns are counted with, and the count keeps
     * a column the row exactly fits despite the division's rounding noise.
     */
    @Test
    public void preferredWidthShowsThePreferredColumnsAtEveryScale() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(60);
            view.setPrefTileHeight(40);
            view.setHgap(10);
            view.setPrefColumns(4);
            StackPane root = new StackPane(view);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 600, 200));
            pump(root);
            for (double scale : new double[] {1.0, 1.25, 1.5, 1.75, 2.0}) {
                stage.setRenderScaleX(scale);
                double width = view.prefWidth(-1);
                root.resize(width, 200);
                view.requestLayout();
                pump(root);
                assertEquals(4, view.getActualColumnCount(), "scale " + scale + ", width " + width);
            }
        });
    }

    /**
     * Verifies a parent laying the view out at its preferred width gets a fresh one after
     * snapToPixel or the render scale changes: Region re-lays out only the parent on the
     * first and nothing on the second, while the preferred width adds up snapped sizes.
     * A 9 px gap snaps to 8.8 at 1.25, so a stale preferred width loses a column.
     */
    @Test
    public void preferredWidthFollowsSnappingAndRenderScale() throws Exception {
        onFx(() -> {
            RXTileView<String> snapped = scaledTiles(4);
            HBox snappedRoot = new HBox(snapped);
            Stage snappedStage = new Stage();
            snappedStage.setScene(new Scene(snappedRoot, 900, 300));
            snappedStage.setRenderScaleX(1.25);
            settle(snappedRoot, 300);
            snapped.setSnapToPixel(false);
            settle(snappedRoot, 280);
            assertEquals(4, snapped.getActualColumnCount(), "snapToPixel off at 1.25");

            RXTileView<String> rescaled = scaledTiles(8);
            HBox rescaledRoot = new HBox(rescaled);
            Stage rescaledStage = new Stage();
            rescaledStage.setScene(new Scene(rescaledRoot, 900, 300));
            rescaledStage.setRenderScaleX(1.25);
            settle(rescaledRoot, 300);
            rescaledStage.setRenderScaleX(1.0);
            settle(rescaledRoot, 280);
            assertEquals(8, rescaled.getActualColumnCount(), "from 1.25 to 1.0");
        });
    }

    /**
     * Verifies a disposed skin no longer watches the render scale or snapToPixel: the
     * view, still reachable, does not keep it. The view is taken out of its scene first,
     * as JavaFX keeps a parent's removed children until its next render sync, which a
     * scene that is not shown never runs.
     */
    @Test
    public void disposedSkinStopsWatchingTheRenderScale() throws Exception {
        List<WeakReference<Object>> disposed = new ArrayList<>();
        List<Object> kept = new ArrayList<>();
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            StackPane root = new StackPane(view);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 300, 200));
            stage.setRenderScaleX(1.25);
            pump(root);
            disposed.add(new WeakReference<>(view.getSkin()));
            view.setSkin(null);
            pump(root);
            root.getChildren().remove(view);
            kept.add(view);
        });
        for (int i = 0; i < 50 && disposed.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(disposed.get(0).get(), "the disposed skin is not kept by the view");
        assertEquals(1, kept.size(), "the view itself is still reachable");
    }

    /**
     * Verifies a view switched to a new render scale lays out like one built at that scale
     * within the same fixed width. The scroll bar measured at 1.25 reports 14.4 px, which
     * snaps to 15 at 1.0 and takes the pixel the eighth column needs, unless the switch
     * has the bar measure itself again.
     */
    @Test
    public void scaleSwitchMeasuresTheScrollBarAgain() throws Exception {
        onFx(() -> {
            RXTileView<String> fresh = scaledTiles(8);
            StackPane freshRoot = new StackPane(fresh);
            Stage freshStage = new Stage();
            freshStage.setScene(new Scene(freshRoot, 900, 180));
            freshStage.setRenderScaleX(1.0);
            pump(freshRoot);
            double width = fresh.prefWidth(-1);
            freshRoot.resize(width, 180);
            pump(freshRoot);

            RXTileView<String> switched = scaledTiles(8);
            StackPane root = new StackPane(switched);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 900, 180));
            stage.setRenderScaleX(1.25);
            stage.setRenderScaleY(1.25);
            root.resize(width, 180);
            pump(root);
            stage.setRenderScaleX(1.0);
            stage.setRenderScaleY(1.0);
            pump(root);
            assertEquals(8, fresh.getActualColumnCount(), "setup: a view built at 1.0 fits eight columns");
            assertEquals(scrollBarWidth(fresh), scrollBarWidth(switched), 1e-9, "the scroll bar breadth");
            assertEquals(8, switched.getActualColumnCount(), "the switched view fits eight columns too");
        });
    }

    /**
     * Verifies a view that does not snap to pixels places its tiles with the unsnapped
     * widths its columns were counted with, clear of the scroll bar. At 1.25, tiles of
     * 60.1 px and a 9.4 px gap snap to 60.8 and 9.6: a viewport still snapping them put
     * the eighth tile under the bar. Checked at every render scale, with snapping off
     * from the start and turned off after a layout.
     */
    @Test
    public void unsnappedViewKeepsItsTilesClearOfTheScrollBar() throws Exception {
        onFx(() -> {
            for (double scale : new double[] {1.0, 1.25, 1.5, 1.75, 2.0}) {
                for (boolean fromTheStart : new boolean[] {true, false}) {
                    String at = "scale " + scale + (fromTheStart ? ", off from the start" : ", turned off after a layout");
                    RXTileView<String> view = tiles(200);
                    view.setPrefTileWidth(60.1);
                    view.setPrefTileHeight(40);
                    view.setHgap(9.4);
                    view.setPrefColumns(8);
                    if (fromTheStart) {
                        view.setSnapToPixel(false);
                    }
                    HBox root = new HBox(view);
                    Stage stage = new Stage();
                    stage.setScene(new Scene(root, 900, 180));
                    stage.setRenderScaleX(scale);
                    settle(root, 180);
                    if (!fromTheStart) {
                        view.setSnapToPixel(false);
                        settle(root, 170);
                    }
                    List<RXTileCell<?>> row = rowCells(view, 0);
                    assertEquals(8, view.getActualColumnCount(), at + ": the preferred width fits eight columns");
                    assertEquals(8, row.size(), at + ": the first row is full");
                    RXTileCell<?> last = row.get(7);
                    Region bar = (Region) view.lookup(".scroll-bar");
                    double tileRight = last.localToScene(last.getBoundsInLocal()).getMaxX();
                    double barLeft = bar.localToScene(bar.getBoundsInLocal()).getMinX();
                    // Scene bounds carry float precision.
                    assertTrue(tileRight <= barLeft + 1e-3,
                            at + ": last tile ends at " + tileRight + ", bar starts at " + barLeft);
                    assertEquals(60.1, last.getWidth(), 1e-9, at + ": tile width is not snapped");
                    assertEquals(69.5, row.get(1).getLayoutX() - row.get(0).getLayoutX(), 1e-9,
                            at + ": the step is not snapped");
                }
            }
        });
    }

    /**
     * Verifies a view whose snapping is turned back on places its tiles on the pixel
     * grid again, as a view that always snapped does.
     */
    @Test
    public void snappingTurnedBackOnPlacesTheTilesOnTheGridAgain() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(60.1);
            view.setPrefTileHeight(40);
            view.setHgap(9.4);
            view.setPrefColumns(8);
            view.setSnapToPixel(false);
            HBox root = new HBox(view);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 900, 180));
            stage.setRenderScaleX(1.25);
            settle(root, 180);
            view.setSnapToPixel(true);
            settle(root, 170);
            List<RXTileCell<?>> row = rowCells(view, 0);
            assertEquals(8, row.size(), "the first row is full");
            RXTileCell<?> last = row.get(7);
            Region bar = (Region) view.lookup(".scroll-bar");
            double tileRight = last.localToScene(last.getBoundsInLocal()).getMaxX();
            double barLeft = bar.localToScene(bar.getBoundsInLocal()).getMinX();
            // Scene bounds carry float precision.
            assertTrue(tileRight <= barLeft + 1e-3, "last tile ends at " + tileRight + ", bar starts at " + barLeft);
            assertEquals(60.8, last.getWidth(), 1e-9, "tile width is snapped again");
            assertEquals(70.4, row.get(1).getLayoutX() - row.get(0).getLayoutX(), 1e-9, "the step is snapped again");
        });
    }

    /**
     * Verifies a snapping change places the tiles again in a view whose size and insets
     * stay as they were: at scale 1 nothing else asks the viewport for a layout.
     */
    @Test
    public void snappingChangePlacesTheTilesAgainAtAnUnchangedSize() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setPrefTileWidth(60.1);
            view.setPrefTileHeight(40);
            view.setHgap(9.4);
            StackPane root = host(view, 600, 180);
            pump(root);
            List<RXTileCell<?>> row = rowCells(view, 0);
            assertEquals(61.0, row.get(0).getWidth(), 1e-9, "tile width is snapped");
            assertEquals(70.0, row.get(1).getLayoutX() - row.get(0).getLayoutX(), 1e-9, "the step is snapped");

            view.setSnapToPixel(false);
            pump(root);
            row = rowCells(view, 0);
            assertEquals(60.1, row.get(0).getWidth(), 1e-9, "tile width is no longer snapped");
            assertEquals(69.5, row.get(1).getLayoutX() - row.get(0).getLayoutX(), 1e-9,
                    "the step is no longer snapped");

            view.setSnapToPixel(true);
            pump(root);
            row = rowCells(view, 0);
            assertEquals(61.0, row.get(0).getWidth(), 1e-9, "tile width is snapped again");
            assertEquals(70.0, row.get(1).getLayoutX() - row.get(0).getLayoutX(), 1e-9, "the step is snapped again");
        });
    }

    /**
     * Verifies a view that does not snap to pixels sizes its rows and section headers
     * as its row plan measured them: unsnapped. At 1.25, a header of 32.3 px drawn at
     * its snapped 32.8 px covered the top of the row below it.
     */
    @Test
    public void unsnappedViewKeepsItsRowsClearOfTheSectionHeaders() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(6, 7);
            view.setPrefTileWidth(60);
            view.setPrefTileHeight(40.3);
            view.setVgap(3.4);
            view.setSectionHeaderHeight(32.3);
            view.setSectionSpacing(5.3);
            view.setStickySectionHeader(false);
            view.setSnapToPixel(false);
            StackPane root = new StackPane(view);
            Stage stage = new Stage();
            stage.setScene(new Scene(root, 400, 300));
            stage.setRenderScaleX(1.25);
            stage.setRenderScaleY(1.25);
            root.resize(400, 300);
            pump(root);

            List<RXTileSectionHeaderCell> shown = headers(view);
            assertTrue(shown.size() >= 2, "several section headers are in view");
            for (RXTileSectionHeaderCell header : shown) {
                assertEquals(32.3, header.getHeight(), 1e-9, "header height is not snapped");
                double headerTop = header.getLayoutY();
                double headerBottom = headerTop + header.getHeight();
                for (Node node : view.lookupAll(".rx-tile-cell")) {
                    if (node instanceof RXTileCell<?> cell && !cell.isEmpty()) {
                        double cellTop = cell.getLayoutY();
                        double cellBottom = cellTop + cell.getHeight();
                        assertTrue(cellTop >= headerBottom - 1e-9 || cellBottom <= headerTop + 1e-9,
                                "row " + cellTop + ".." + cellBottom + " meets header " + headerTop + ".." + headerBottom);
                    }
                }
            }
            assertEquals(43.7, rowCells(view, 1).get(0).getLayoutY() - rowCells(view, 0).get(0).getLayoutY(), 1e-9,
                    "the row step is not snapped");
        });
    }

    private static double scrollBarWidth(Region view) {
        return ((Region) view.lookup(".scroll-bar")).getWidth();
    }

    private static RXTileView<String> scaledTiles(int columns) {
        RXTileView<String> view = tiles(200);
        view.setPrefTileWidth(60);
        view.setPrefTileHeight(40);
        view.setHgap(9);
        view.setPrefColumns(columns);
        return view;
    }

    // A new height makes the parent lay the view out again without touching the view's
    // cached preferred width.
    private static void settle(Region root, double height) {
        root.resize(900, height);
        pump(root);
    }

    @Test
    public void justifiedRowsNeverOverrunTheContentClip() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(30);
            view.setPrefTileWidth(60);
            view.setHgap(10);
            StackPane root = host(view, 400, 400);
            for (RXItemsJustify mode : List.of(RXItemsJustify.STRETCH, RXItemsJustify.CENTER, RXItemsJustify.END,
                    RXItemsJustify.SPACE_BETWEEN, RXItemsJustify.SPACE_AROUND, RXItemsJustify.SPACE_EVENLY)) {
                view.setItemsJustify(mode);
                // Most widths leave a fractional cell width or justify gap that must not
                // round the last column past the clipped content area.
                for (int width = 300; width <= 700; width++) {
                    root.resize(width, 400);
                    pump(root);
                    Node contentLayer = view.lookup(".viewport > .content");
                    Rectangle clip = (Rectangle) contentLayer.getClip();
                    List<RXTileCell<?>> row = rowCells(view, 0);
                    RXTileCell<?> last = row.get(row.size() - 1);
                    assertSame(contentLayer, last.getParent(), "cells live in the clipped content layer");
                    for (int i = 1; i < row.size(); i++) {
                        double gap = row.get(i).getLayoutX() - (row.get(i - 1).getLayoutX() + row.get(i - 1).getWidth());
                        assertTrue(gap >= 10.0 - 1e-9, mode + " at width " + width + ": cell gap " + gap + " < hgap");
                    }
                    double edge = last.getLayoutX() + last.getWidth();
                    double clipRight = clip.getX() + clip.getWidth();
                    assertTrue(edge <= clipRight + 1e-9, mode + " at width " + width
                            + ": last cell edge " + edge + " > clip " + clipRight);
                    if (mode == RXItemsJustify.STRETCH) {
                        // An uncapped stretch fills the row edge to edge.
                        assertEquals(0.0, row.get(0).getLayoutX(), 1e-9, "STRETCH first cell x at width " + width);
                        assertTrue(edge >= clipRight - 1.0, "STRETCH fills the row at width " + width
                                + ": last cell edge " + edge + " < clip " + clipRight);
                    }
                }
            }
        });
    }

    @Test
    public void maxTileWidthCapsAndCentersStretch() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(4);
            view.setMaxColumns(2);
            view.setPrefTileWidth(60);
            view.setHgap(10);
            view.setItemsJustify(RXItemsJustify.STRETCH);
            StackPane root = host(view, 400, 400);
            pump(root);

            assertTrue(rowCells(view, 0).get(0).getWidth() > 100.0,
                    "uncapped STRETCH grows cells to fill the row");
            assertEquals(0.0, firstCellX(view), 1.0, "uncapped STRETCH starts at the leading edge");

            view.setMaxTileWidth(Double.NaN);
            pump(root);
            assertTrue(rowCells(view, 0).get(0).getWidth() > 100.0,
                    "non-finite maxTileWidth behaves as unbounded");
            assertEquals(0.0, firstCellX(view), 1.0,
                    "non-finite maxTileWidth does not create a centered cap");

            view.setMaxTileWidth(80);
            pump(root);
            List<RXTileCell<?>> capped = rowCells(view, 0);
            assertEquals(80.0, capped.get(0).getWidth(), 1.0, "STRETCH is capped at maxTileWidth");
            assertEquals(115.0, firstCellX(view), 1.0, "the capped block is centered");

            view.setMaxTileWidth(40);
            pump(root);
            assertEquals(60.0, rowCells(view, 0).get(0).getWidth(), 1.0,
                    "a cap below prefTileWidth leaves cells at prefTileWidth");
        });
    }

    @Test
    public void nullItemRendersNonEmpty() throws Exception {
        onFx(() -> {
            ObservableList<String> items = FXCollections.observableArrayList("a", null, "c");
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            pump(host(view, 400, 300));
            RXTileCell<?> cell = cellByIndex(view, 1);
            assertNotNull(cell, "the null-item cell is realized");
            assertFalse(cell.isEmpty(), "a null at a valid index is a value, not an empty cell");
            assertNull(cell.getItem());
        });
    }

    @Test
    public void placeholderShownOnlyWhenEmpty() throws Exception {
        onFx(() -> {
            ObservableList<String> items = FXCollections.observableArrayList();
            RXTileView<String> view = new RXTileView<>(items);
            Region placeholder = new Region();
            placeholder.getStyleClass().add("my-placeholder");
            view.setPlaceholder(placeholder);
            StackPane root = host(view, 400, 300);
            pump(root);
            assertNotNull(view.lookup(".my-placeholder"), "placeholder shows while empty");
            assertTrue(placeholder.isVisible());

            items.add("first");
            pump(root);
            assertNull(view.lookup(".my-placeholder"), "placeholder is removed once items appear");
            assertNotNull(cellByIndex(view, 0));
        });
    }

    @Test
    public void firstItemsUseTheDisplayedPlaceholder() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            Button retry = new Button("Retry");
            view.setPlaceholder(new StackPane(retry));
            Region noMatches = new Region();
            view.getItems().addListener((ListChangeListener<String>) change -> {
                if (!change.getList().isEmpty()) {
                    view.setPlaceholder(noMatches);
                }
            });
            StackPane root = host(view, 400, 300);
            pump(root);
            retry.requestFocus();
            assertSame(retry, root.getScene().getFocusOwner());

            view.getItems().add("First");
            assertSame(noMatches, view.getPlaceholder());
            assertSame(view, root.getScene().getFocusOwner());
            assertEquals(-1, view.getFocusedIndex());
            assertEquals(-1, view.getSelectionModel().getSelectedIndex());
        });
    }

    @Test
    public void firstItemsTakeFocusFromRetryWithoutSelecting() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            Button retry = new Button("Retry");
            view.setPlaceholder(new StackPane(retry));
            StackPane root = host(view, 400, 300);
            pump(root);
            retry.requestFocus();
            assertSame(retry, root.getScene().getFocusOwner());

            view.setItems(FXCollections.observableArrayList("First"));
            pump(root);
            assertSame(view, root.getScene().getFocusOwner());
            assertEquals(-1, view.getFocusedIndex());
            assertEquals(-1, view.getSelectionModel().getSelectedIndex());

            fireKey(view, KeyCode.DOWN, false, false);
            assertEquals(0, view.getFocusedIndex());
            assertEquals(0, view.getSelectionModel().getSelectedIndex());
        });
    }

    @Test
    public void firstItemsKeepFocusSetByAnItemsListener() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            view.getItems().addListener((ListChangeListener<String>) change -> {
                if (view.getSelectionModel().isEmpty()) {
                    view.getSelectionModel().select("C");
                }
            });
            pump(host(view, 400, 300));

            view.getItems().addAll("A", "B", "C", "D");
            assertEquals(2, view.getSelectionModel().getSelectedIndex());
            assertEquals(2, view.getFocusedIndex());

            view.getItems().add(0, "Earlier");
            assertEquals(3, view.getFocusedIndex());
            assertEquals("C", view.getSelectionModel().getSelectedItem());
        });
    }

    @Test
    public void selectionRestoredOnFocusSurvivesModelAndItemsSwaps() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            Button retry = new Button("Retry");
            view.setPlaceholder(retry);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.setSelectionModel(new RXIndexedSelectionModel<>(view.itemsProperty()));
            view.setItems(FXCollections.observableArrayList());
            retry.requestFocus();
            root.getScene().focusOwnerProperty().addListener((obs, previous, current) -> {
                if (current == view) {
                    view.getSelectionModel().select("C");
                }
            });

            view.getItems().addAll("A", "B", "C", "D");
            assertSame(view, root.getScene().getFocusOwner());
            assertEquals(List.of(2), view.getSelectionModel().getSelectedIndices());
            assertEquals(List.of("C"), view.getSelectionModel().getSelectedItems());
            assertEquals(2, view.getFocusedIndex());
        });
    }

    @Test
    public void replacingAnEmptyPlaceholderDoesNotFocusTheView() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            Button retry = new Button("Retry");
            view.setPlaceholder(retry);
            pump(host(view, 400, 300));
            retry.requestFocus();
            assertSame(retry, view.getScene().getFocusOwner());

            view.setPlaceholder(new Button("Reload"));
            assertNotSame(view, view.getScene().getFocusOwner());
        });
    }

    // ==================== Animation-hook inertness ====================

    @Test
    public void noTranslationLeftOnCellsWithoutAnimation() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(40);
            view.setAnimated(false);
            view.setMaxColumns(4);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            RXTileCell<?> cell = cellByIndex(view, 0);
            assertNotNull(cell);
            assertEquals(0.0, cell.getTranslateX(), 0.0001, "no translate written with animation off");
            assertEquals(0.0, cell.getTranslateY(), 0.0001);
        });
    }

    @Test
    public void nearestAlignmentScrollsUpToRevealItemAboveTheWindow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(200);
            pump(root);
            assertTrue(view.getVisibleRange().firstIndex() > 20, "scrolled well down first");

            // Target a row above the window: NEAREST scrolls UP just enough.
            view.scrollTo(10, RXScrollAlignment.NEAREST);
            pump(root);
            assertEquals(10, view.getVisibleRange().firstIndex(),
                    "NEAREST scrolls backwards to land the target at the top edge");
        });
    }

    @Test
    public void itemsListSwapRebindsAndDetachesOldList() throws Exception {
        onFx(() -> {
            ObservableList<String> listA = items(6);
            RXTileView<String> view = new RXTileView<>(listA);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 600);
            pump(root);
            assertEquals(3, view.getRowCount());

            ObservableList<String> listB = items(20);
            view.setItems(listB);
            pump(root);
            assertEquals(10, view.getRowCount(), "the view reflects the new list");

            // Mutating the OLD list must no longer affect the view (listener detached).
            assertFalse(root.isNeedsLayout(), "setup: the layout has settled");
            listA.clear();
            assertFalse(root.isNeedsLayout(), "the old list no longer drives the view");
            pump(root);
            assertEquals(10, view.getRowCount(), "the old list's ChangeListener was detached on swap");

            listB.addAll("x", "y");
            assertTrue(root.isNeedsLayout(), "the new list drives the view");
            pump(root);
            assertEquals(11, view.getRowCount(), "the view reflects the new list's additions");
        });
    }

    /**
     * Verifies a long-lived items list, still reachable, does not keep a view that was
     * laid out in a scene and then dropped.
     */
    @Test
    public void longLivedItemsListDoesNotKeepTheView() throws Exception {
        ObservableList<String> shared = items(50);
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(shared);
            pump(host(view, 400, 300));
            dropped.add(new WeakReference<>(view));
        });
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get(), "the items list does not keep the view");
        assertEquals(50, shared.size(), "the items list itself is still reachable");
    }

    @Test
    public void scrollBarDragMovesViewportWithoutOscillating() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            assertNotNull(vbar, "the viewport's vertical scroll bar is present");
            assertTrue(vbar.getMax() > 0, "content overflows so the bar has a range");
            int colsBefore = view.getActualColumnCount();

            vbar.setValue(vbar.getMax() / 2.0);
            pump(root);
            assertTrue(view.getVisibleRange().firstIndex() > 0, "dragging the bar scrolls the viewport");

            pump(root);
            assertEquals(colsBefore, view.getActualColumnCount(),
                    "the bar-value feedback guard prevents column oscillation");
        });
    }

    @Test
    public void shortFinalRowStaysColumnAligned() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(7);
            view.setMaxColumns(3);
            view.setPrefTileWidth(100);
            view.setHgap(0);
            view.setItemsJustify(RXItemsJustify.CENTER);
            pump(host(view, 400, 600));
            double fullRowX = rowCells(view, 0).get(0).getLayoutX();
            double shortRowX = rowCells(view, 2).get(0).getLayoutX();
            assertEquals(fullRowX, shortRowX, 1.0,
                    "the short final row uses the full column count, so its cell stays column-aligned");
        });
    }

    @Test
    public void sizingContractIsVirtualizedNotProportional() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(1000);
            view.setPrefTileWidth(100);
            view.setPrefTileHeight(80);
            view.setHgap(10);
            view.setVgap(10);
            pump(host(view, 400, 300));
            double slot = 80 + 10;
            assertTrue(view.prefHeight(-1) < 20 * slot,
                    "prefHeight is a few rows, never proportional to itemCount (was " + view.prefHeight(-1) + ")");
            assertEquals(Double.MAX_VALUE, view.maxWidth(-1), 0.0, "container max width");
            assertEquals(Double.MAX_VALUE, view.maxHeight(-1), 0.0, "container max height");
        });
    }

    @Test
    public void singleSectionKeyGroupsAllItemsUnderOneHeader() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(10);
            view.setMaxColumns(2);
            view.setSectionKeyFactory(item -> "group");
            pump(host(view, 400, 600));
            assertEquals(1, view.getSections().size(), "all items share one key -> one section");
            assertEquals("group", view.getSections().get(0).key());
            // 1 header row + ceil(10 / 2) = 5 data rows = 6 visual rows.
            assertEquals(6, view.getRowCount(), "rowCount counts the header row plus data rows");
            assertNotNull(view.getVisibleSection(), "the visible section is published");
            assertNotNull(cellByIndex(view, 0), "cells render below the header");
        });
    }

    @Test
    public void pendingScrollSurvivesZeroHeightPass() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            view.scrollTo(100);
            // A layout pass at zero height cannot apply the scroll; the request must
            // survive (not be consumed-and-lost) so a later sized pass can honor it.
            StackPane root = host(view, 400, 0);
            pump(root);
            assertTrue(TileViewAccess.hasPendingScroll(view),
                    "a scroll request is kept armed across a zero-height consume pass");
        });
    }

    @Test
    public void temporaryZeroSizePreservesScrollPosition() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(150);
            pump(root);
            RXTileView.VisibleRange before = view.getVisibleRange();
            assertTrue(before.firstIndex() <= 150 && 150 <= before.lastIndex());

            view.resize(400, 0);
            view.layout();
            assertTrue(view.getVisibleRange().isEmpty(), "zero-height layout publishes an empty visible range");

            view.resize(400, 300);
            view.layout();
            pump(root);
            RXTileView.VisibleRange after = view.getVisibleRange();
            assertTrue(after.firstIndex() <= 150 && 150 <= after.lastIndex(),
                    "restoring a non-empty view after zero height keeps the previous scroll position");
        });
    }

    // ==================== Sections ====================

    @Test
    public void headerRowsRealizedWhenGrouped() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            pump(host(view, 400, 600));
            assertEquals(2, view.getSections().size());
            assertEquals(2, headers(view).size(), "one header per visible section");
            assertNotNull(cellByIndex(view, 0));
            assertNotNull(cellByIndex(view, 3));
        });
    }

    @Test
    public void rowCountCountsHeadersButVisibleRangeRowsAreDataOnly() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            pump(host(view, 400, 600));
            // each section: 1 header row + 1 data row -> 4 visual rows
            assertEquals(4, view.getRowCount(), "rowCount counts header rows");
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertEquals(0, range.firstIndex());
            assertEquals(3, range.lastIndex());
            assertEquals(0, range.firstRow(), "visibleRange rows exclude header rows");
            assertEquals(1, range.lastRow());
        });
    }

    @Test
    public void threeStateSectionHeadersVisible() throws Exception {
        onFx(() -> {
            RXTileView<String> flat = tiles(4);
            flat.setMaxColumns(2);
            pump(host(flat, 400, 600));
            assertEquals(0, headers(flat).size(), "A: no factory -> no headers");
            assertEquals(2, flat.getRowCount());
            assertNull(flat.getVisibleSection());

            RXTileView<String> shown = grouped4();
            pump(host(shown, 400, 600));
            assertEquals(2, headers(shown).size(), "B: factory + show -> header rows");
            assertNotNull(shown.getVisibleSection());

            RXTileView<String> hidden = grouped4();
            hidden.setSectionHeadersVisible(false);
            pump(host(hidden, 400, 600));
            assertEquals(0, headers(hidden).size(), "C: factory + hide -> no header rows");
            assertEquals(2, hidden.getSections().size(), "C: sections still computed");
            assertNotNull(hidden.getVisibleSection(), "C: visibleSection still works");
        });
    }

    @Test
    public void eachSectionStartsAFreshRow() throws Exception {
        onFx(() -> {
            // a: 5 items, b: 3 items; cols 3, headers off for a clean row check.
            ObservableList<String> items = FXCollections.observableArrayList(
                    "a0", "a1", "a2", "a3", "a4", "b0", "b1", "b2");
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            view.setSectionKeyFactory(s -> s.substring(0, 1));
            view.setSectionHeadersVisible(false);
            pump(host(view, 400, 600));
            RXTileCell<?> a4 = cellByIndex(view, 4);
            RXTileCell<?> b0 = cellByIndex(view, 5);
            assertNotNull(a4);
            assertNotNull(b0);
            assertEquals(0, b0.getColumnIndex(), "section B's first item starts at column 0");
            assertTrue(b0.getRowIndex() > a4.getRowIndex(),
                    "B starts a fresh data row below A's short last row");
        });
    }

    @Test
    public void defaultHeaderShowsSectionKeyText() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            pump(host(view, 400, 600));
            assertTrue(headers(view).stream().anyMatch(h -> "a".equals(h.getText())),
                    "the default header renders the section key as text");
        });
    }

    @Test
    public void sectionHeaderFactoryChangeRecreatesHeaderPool() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            StackPane root = host(view, 400, 600);
            pump(root);
            List<Node> before = new ArrayList<>(view.lookupAll(".rx-tile-section-header-cell"));
            assertFalse(before.isEmpty());
            view.setSectionHeaderFactory(v -> new RXTileSectionHeaderCell());
            pump(root);
            List<Node> after = new ArrayList<>(view.lookupAll(".rx-tile-section-header-cell"));
            assertTrue(after.stream().noneMatch(before::contains),
                    "a header-factory change recreates the header pool");
        });
    }

    @Test
    public void headersRecycledOnScroll() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(200, 4);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            assertEquals(200, view.getSections().size());
            assertTrue(headers(view).size() < 30,
                    "bounded header realization at the top (was " + headers(view).size() + ")");

            view.scrollToSection("s150");
            pump(root);
            assertTrue(headers(view).size() < 30,
                    "still bounded after scrolling deep (was " + headers(view).size() + ")");
            assertEquals("s150", view.getVisibleSection().key(), "scrolled to the deep section");
        });
    }

    @Test
    public void scrollToSectionLandsTheSection() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(10, 4);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollToSection("s5");
            pump(root);
            assertNotNull(view.getVisibleSection());
            assertEquals("s5", view.getVisibleSection().key(), "the requested section is at the top");
            RXTileSectionHeaderCell header = headers(view).stream()
                    .filter(cell -> "s5".equals(cell.getItem().key()))
                    .findFirst()
                    .orElse(null);
            assertNotNull(header, "the requested section header is realized");
            assertEquals(0.0, header.getLayoutY(), 0.0001, "the section header lands at the viewport top");
        });
    }

    @Test
    public void centerAndEndAlignmentPositionTargetSectionHeader() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(20, 4);
            view.setMaxColumns(2);
            view.setPrefTileHeight(20);
            view.setVgap(0);
            view.setSectionHeaderHeight(40);
            StackPane root = host(view, 220, 202); // 1px chrome leaves 200px viewport height.
            pump(root);

            view.scrollToSection("s10", RXScrollAlignment.CENTER);
            pump(root);
            RXTileSectionHeaderCell centered = headerByKey(view, "s10");
            assertNotNull(centered);
            assertEquals(80.0, centered.getLayoutY(), 1.0,
                    "CENTER puts the 40px header in the middle of the 200px viewport");

            view.scrollToSection("s10", RXScrollAlignment.END);
            pump(root);
            RXTileSectionHeaderCell ended = headerByKey(view, "s10");
            assertNotNull(ended);
            assertEquals(160.0, ended.getLayoutY(), 1.0,
                    "END puts the 40px header at the bottom of the 200px viewport");
        });
    }

    @Test
    public void scrollToSectionIndexDistinguishesDuplicateKeys() throws Exception {
        onFx(() -> {
            // keys x, y, x, z — "x" appears in two non-adjacent sections. The trailing
            // z section supplies enough content below the second "x" so scrolling to it
            // is not clamped (a last section could never reach the top).
            ObservableList<String> items = FXCollections.observableArrayList(
                    "x0", "x1", "y0", "y1", "x2", "x3");
            for (int i = 0; i < 10; i++) {
                items.add("z" + i);
            }
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(2);
            view.setSectionKeyFactory(s -> s.substring(0, 1));
            StackPane root = host(view, 400, 250);
            pump(root);
            assertEquals(4, view.getSections().size());
            view.scrollToSectionIndex(2); // the SECOND "x" section (sectionIndex 2)
            pump(root);
            assertEquals(2, view.getVisibleSection().sectionIndex(),
                    "scrollToSectionIndex targets the duplicate by position, not the first key match");
        });
    }

    @Test
    public void visibleSectionTracksScrolling() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(10, 4);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 250);
            pump(root);
            assertEquals("s0", view.getVisibleSection().key(), "starts at the first section");
            view.scrollTo(36, RXScrollAlignment.START); // item in section s9 (9 * 4), pinned to top
            pump(root);
            assertEquals("s9", view.getVisibleSection().key(), "tracks to the scrolled section");
        });
    }

    @Test
    public void scrollToItemAccountsForHeaderOffset() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(20, 6);
            view.setMaxColumns(2);
            view.setPrefTileHeight(60);
            view.setVgap(0);
            view.setSectionHeaderHeight(40);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(100); // deep item; many section headers precede it
            pump(root);
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertTrue(range.firstIndex() <= 100 && 100 <= range.lastIndex(),
                    "the item is visible despite the preceding header heights");
        });
    }

    @Test
    public void sectionHeaderHeightShiftsCellGeometry() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4(); // 2 sections x 2 items, cols 2
            view.setPrefTileHeight(100);
            view.setVgap(0);
            view.setSectionHeaderHeight(20);
            StackPane root = host(view, 400, 600);
            pump(root);
            double yShort = cellByIndex(view, 2).getLayoutY(); // first cell of section b
            view.setSectionHeaderHeight(80);
            pump(root);
            double yTall = cellByIndex(view, 2).getLayoutY();
            // Two section headers (a's and b's) precede section b's first cell, so its
            // Y grows by twice the header-height delta — proving the height feeds geometry.
            assertEquals(2 * (80 - 20), yTall - yShort, 1.0,
                    "section-header height flows into cell geometry by the right magnitude");
        });
    }

    @Test
    public void sectionSpacingPushesLaterHeadersDownButNotTheFirst() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4(); // 2 sections x 2 items, cols 2
            view.setPrefTileHeight(60);
            view.setVgap(0);
            StackPane root = host(view, 400, 600);
            pump(root);
            double firstY0 = headerByKey(view, "a").getLayoutY();
            double secondY0 = headerByKey(view, "b").getLayoutY();

            view.setSectionSpacing(40);
            pump(root);
            assertEquals(firstY0, headerByKey(view, "a").getLayoutY(), 1.0,
                    "the first group's header gets no extra spacing above it");
            assertEquals(secondY0 + 40.0, headerByKey(view, "b").getLayoutY(), 1.0,
                    "later group headers are pushed down by sectionSpacing");
        });
    }

    @Test
    public void sectionSpacingHasNoEffectWithSingleGroup() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(
                    FXCollections.observableArrayList("a", "b", "c", "d"));
            view.setSectionKeyFactory(s -> "G"); // exactly one group
            view.setMaxColumns(2);
            view.setVgap(0);
            StackPane root = host(view, 400, 400);
            pump(root);
            double y0 = headerByKey(view, "G").getLayoutY();
            view.setSectionSpacing(60);
            pump(root);
            assertEquals(y0, headerByKey(view, "G").getLayoutY(), 1.0,
                    "a single group gets no spacing — it only separates groups after the first");
        });
    }

    @Test
    public void sectionSpacingCanBeSetFromCss() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStyle("-rx-section-spacing: 18;");
            StackPane root = host(view, 400, 600);
            pump(root);
            assertEquals(18.0, view.getSectionSpacing(), 0.5, "section spacing is settable from CSS");
        });
    }

    @Test
    public void stateCRowCountIsPerSectionNotFlat() throws Exception {
        onFx(() -> {
            // Two single-item sections, cols 3: flat would pack both in one row (ceil(2/3)=1),
            // but grouped (headers hidden) each section forces its own data row.
            RXTileView<String> view = new RXTileView<>(FXCollections.observableArrayList("a", "b"));
            view.setMaxColumns(3);
            view.setSectionKeyFactory(s -> s);
            view.setSectionHeadersVisible(false);
            pump(host(view, 400, 600));
            assertEquals(2, view.getSections().size());
            assertEquals(2, view.getRowCount(),
                    "each section forces its own data row even with headers hidden (flat would be 1)");
        });
    }

    @Test
    public void visibleSectionAtExactSectionTopBoundary() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(5, 4);
            view.setMaxColumns(2);
            view.setPrefTileHeight(100);
            view.setVgap(0);
            view.setSectionHeaderHeight(30);
            StackPane root = host(view, 400, 200);
            pump(root);
            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            assertNotNull(vbar);
            // Each section is 30 (header) + 2*100 (data rows) = 230 px; section 2 top = 460.
            vbar.setValue(460.0);
            pump(root);
            assertEquals(2, view.getVisibleSection().sectionIndex(),
                    "landing exactly on a section top selects that section (<= boundary), not the previous one");
        });
    }

    @Test
    public void defaultHeaderRendersEmptyForNullKey() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(FXCollections.observableArrayList("a", "b"));
            view.setMaxColumns(2);
            view.setSectionKeyFactory(s -> null); // one section, null key
            pump(host(view, 400, 600));
            assertEquals(1, view.getSections().size());
            assertNull(view.getSections().get(0).key());
            List<RXTileSectionHeaderCell> headers = headers(view);
            assertEquals(1, headers.size());
            assertEquals("", headers.get(0).getText(), "a null section key renders as empty text");
        });
    }

    // ==================== Selection / keyboard / mouse ====================

    @Test
    public void arrowKeysMoveFocusAndSelection() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireKey(view, KeyCode.DOWN, false, false); // no focus yet -> first item
            pump(root);
            assertEquals(0, sm.getSelectedIndex());
            assertTrue(isSelected(cellByIndex(view, 0)));
            assertTrue(hasFocusRing(cellByIndex(view, 0)));

            fireKey(view, KeyCode.DOWN, false, false); // + actual column count
            pump(root);
            assertEquals(3, sm.getSelectedIndex());
            assertTrue(isSelected(cellByIndex(view, 3)));
            assertFalse(isSelected(cellByIndex(view, 0)), "SINGLE selection moved off index 0");

            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(4, sm.getSelectedIndex(), "RIGHT moves by one");
        });
    }

    @Test
    public void verticalArrowStopsAtFirstRow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 5), false, false);
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(2, sm.getSelectedIndex());

            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(2, sm.getSelectedIndex(),
                    "UP from the first row keeps the same item instead of clamping to index 0");
            assertFalse(isSelected(cellByIndex(view, 0)));
        });
    }

    @Test
    public void verticalArrowStopsAtIncompleteLastRow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(8);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 3), false, false);
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(6, sm.getSelectedIndex());

            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(6, sm.getSelectedIndex(),
                    "DOWN from an incomplete last row keeps the same column instead of clamping to the last item");
            assertFalse(isSelected(cellByIndex(view, 7)));

            fireMousePressed(cellByIndex(view, 5), false, false);
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(5, sm.getSelectedIndex(),
                    "flat grids still do not clamp to a short final row's last item");
        });
    }

    @Test
    public void arrowDownSkipsSectionHeaders() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(3, 4); // sections of 4, cols 2 -> 2 data rows each
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 3), false, false); // focus last item of section 0
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false); // 3 + 2 cols = item 5 (section 1)
            pump(root);
            assertEquals(5, sm.getSelectedIndex(),
                    "DOWN lands on a section-1 item, never a header (navigation is by item index)");
            assertTrue(isSelected(cellByIndex(view, 5)));
        });
    }

    // An application that keeps the current row at the top.
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void scrollRequestedWhileAKeyMovesTheCursorWins(boolean selecting) throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            if (!selecting) {
                view.setSelectionModel(null);
            }
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(100, RXScrollAlignment.START);
            pump(root);
            fireMousePressed(cellByIndex(view, 100), false, false);
            ReadOnlyIntegerProperty current = selecting
                    ? view.getSelectionModel().selectedIndexProperty() : view.focusedIndexProperty();
            current.addListener((observable, old, index) ->
                    view.scrollTo(index.intValue(), RXScrollAlignment.START));
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(102, current.get());
            assertEquals(0.0, cellByIndex(view, 102).getLayoutY(), 0.5, "at the top, as requested");
        });
    }

    @Test
    public void sectionScrolledToWhenAKeyEntersItLands() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(10, 4);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollToSection("s5");
            pump(root);
            fireMousePressed(cellByIndex(view, 22), false, false);
            view.getSelectionModel().selectedIndexProperty().addListener((observable, old, index) ->
                    view.scrollToSectionIndex(index.intValue() / 4));
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(24, view.getSelectionModel().getSelectedIndex());
            assertEquals("s6", view.getVisibleSection().key(), "at the top, as requested");
        });
    }

    @Test
    public void keyReplacesAnEarlierScrollRequest() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            fireMousePressed(cellByIndex(view, 0), false, false);
            view.scrollTo(300, RXScrollAlignment.START);
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(2, view.getSelectionModel().getSelectedIndex());
            assertEquals(0, view.getVisibleRange().firstIndex(), "the row was visible already");
        });
    }

    @Test
    public void verticalArrowPreservesColumnAcrossUnevenSections() throws Exception {
        onFx(() -> {
            ObservableList<String> items = FXCollections.observableArrayList(
                    "a0", "a1", "a2", "a3", "a4", "b0", "b1", "b2");
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            view.setSectionKeyFactory(s -> s.substring(0, 1));
            StackPane root = host(view, 400, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 3), false, false);
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(5, sm.getSelectedIndex(),
                    "DOWN from a short section tail lands on the next section's same visual column");

            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(3, sm.getSelectedIndex(),
                    "UP returns to the previous section's same visual column");

            fireMousePressed(cellByIndex(view, 7), false, false);
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(4, sm.getSelectedIndex(),
                    "UP across a section boundary clamps to the previous section tail when the column is absent");
        });
    }

    @Test
    public void verticalArrowKeepsPreferredColumnAcrossSectionTailClamp() throws Exception {
        onFx(() -> {
            RXTileView<String> view = unevenSectionsForPreferredColumn();
            StackPane root = host(view, 260, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            assertEquals(6, view.getActualColumnCount());

            fireMousePressed(cellByIndex(view, 10), false, false); // logical item 502, column 2
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(7, sm.getSelectedIndex(), "502 UP clamps to 499");

            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(10, sm.getSelectedIndex(), "499 DOWN restores the preferred column at 502");

            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(2, sm.getSelectedIndex(),
                    "499 UP still uses 502's preferred column, so it lands on 494");

            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(7, sm.getSelectedIndex(),
                    "494 DOWN returns to the short row's clamped landing point");

            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(10, sm.getSelectedIndex(), "499 DOWN restores the preferred column at 502 again");
        });
    }

    @Test
    public void groupedVerticalArrowClampsToSectionTailWithoutPriorClampContext() throws Exception {
        onFx(() -> {
            RXTileView<String> view = unevenSectionsForPreferredColumn();
            StackPane root = host(view, 260, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 2), false, false); // logical item 494, column 2
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(7, sm.getSelectedIndex(),
                    "grouped DOWN from 494 clamps to the same section tail when that row has no column 2");
        });
    }

    @Test
    public void mousePressResetsPreferredColumnAfterSectionTailClamp() throws Exception {
        onFx(() -> {
            RXTileView<String> view = unevenSectionsForPreferredColumn();
            StackPane root = host(view, 260, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 10), false, false); // logical item 502, column 2
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(7, sm.getSelectedIndex(), "502 UP clamps to 499");

            fireMousePressed(cellByIndex(view, 7), false, false); // explicit selection makes column 1 the new intent
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(1, sm.getSelectedIndex(), "a fresh click on 499 makes UP land on 493");
        });
    }

    @Test
    public void reflowResetsPreferredColumnWhenFocusedCellPositionChanges() throws Exception {
        onFx(() -> {
            RXTileView<String> view = unevenSectionsForPreferredColumn();
            StackPane root = host(view, 260, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 10), false, false); // logical item 502, column 2
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(7, sm.getSelectedIndex(), "502 UP clamps to 499");

            root.resize(180, 600);
            pump(root);
            assertEquals(4, view.getActualColumnCount());

            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(3, sm.getSelectedIndex(),
                    "after reflow, 499's real column is 3, so UP follows the new layout");
        });
    }

    @Test
    public void reflowResetsPreferredColumnWhenActualColumnCountChangesOnly() throws Exception {
        onFx(() -> {
            RXTileView<String> view = shortThenWideSectionsForPreferredColumn();
            StackPane root = host(view, 260, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            assertEquals(6, view.getActualColumnCount());

            fireMousePressed(cellByIndex(view, 7), false, false); // b5, column 5
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(1, sm.getSelectedIndex(), "b5 UP clamps to a1");

            root.resize(180, 600);
            pump(root);
            assertEquals(4, view.getActualColumnCount());

            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(3, sm.getSelectedIndex(),
                    "after column-count change, a1's real column is 1, so DOWN lands on b1");
        });
    }

    @Test
    public void heightChangeKeepsPreferredColumnWhenFocusedCellPositionIsUnchanged() throws Exception {
        onFx(() -> {
            RXTileView<String> view = unevenSectionsForPreferredColumn();
            StackPane root = host(view, 260, 600);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 10), false, false); // logical item 502, column 2
            pump(root);
            fireKey(view, KeyCode.UP, false, false);
            pump(root);
            assertEquals(7, sm.getSelectedIndex(), "502 UP clamps to 499");

            root.resize(260, 500);
            pump(root);
            assertEquals(6, view.getActualColumnCount());

            fireKey(view, KeyCode.DOWN, false, false);
            pump(root);
            assertEquals(10, sm.getSelectedIndex(),
                    "height-only relayout keeps the preferred column when the focused cell slot is unchanged");
        });
    }

    @Test
    public void homeAndEndSelectFirstAndLast() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(50);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 300);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            fireKey(view, KeyCode.END, false, false);
            pump(root);
            assertEquals(49, sm.getSelectedIndex());
            fireKey(view, KeyCode.HOME, false, false);
            pump(root);
            assertEquals(0, sm.getSelectedIndex());
        });
    }

    @Test
    public void shiftArrowExtendsRangeFromAnchor() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            fireMousePressed(cellByIndex(view, 0), false, false); // anchor + select 0
            pump(root);
            fireKey(view, KeyCode.DOWN, true, false); // shift+down -> range 0..3
            pump(root);
            assertEquals(List.of(0, 1, 2, 3), sm.getSelectedIndices(),
                    "shift extends the range from the anchor to the target inclusive");
        });
    }

    @Test
    public void shiftArrowExtendsRangeAfterAnchorReset() throws Exception {
        // Regression: the anchor must be captured from the current focus BEFORE the
        // arrow moves it, and the fallback anchor must be persisted, so Shift-extend
        // works (and keeps one origin) after an item mutation resets the anchor.
        onFx(() -> {
            RXTileView<String> view = tiles(30);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            fireMousePressed(cellByIndex(view, 2), false, false); // focus=2, anchor stored
            pump(root);
            view.getItems().add(0, "x"); // mutation: focus shifts to 3, the anchor resets
            pump(root);
            fireKey(view, KeyCode.DOWN, true, false); // shift+down -> range 3..6
            pump(root);
            assertEquals(List.of(3, 4, 5, 6), sm.getSelectedIndices(),
                    "Shift extends from the (shifted) focus, not collapsing to the target");
            fireKey(view, KeyCode.DOWN, true, false); // shift+down -> range 3..9
            pump(root);
            assertEquals(List.of(3, 4, 5, 6, 7, 8, 9), sm.getSelectedIndices(),
                    "consecutive Shift-extends keep growing from the same origin");
        });
    }

    @Test
    public void shiftArrowReplacesRangeWithoutIntermediateClear() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            List<List<Integer>> snapshots = new ArrayList<>();
            sm.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
                while (change.next()) {
                    snapshots.add(List.copyOf(sm.getSelectedIndices()));
                }
            });

            fireMousePressed(cellByIndex(view, 0), false, false);
            pump(root);
            fireKey(view, KeyCode.RIGHT, true, false);
            pump(root);
            fireKey(view, KeyCode.RIGHT, true, false);
            pump(root);
            fireKey(view, KeyCode.RIGHT, true, false);
            pump(root);

            assertEquals(List.of(
                    List.of(0),
                    List.of(0, 1),
                    List.of(0, 1, 2),
                    List.of(0, 1, 2, 3)
            ), snapshots);
        });
    }

    @Test
    public void marqueeDragFromBlankGapSelectsIntersectingCellsWithoutIntermediateClear() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(30);
            view.setHgap(10);
            view.setVgap(10);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 160, 180);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            sm.select(0);
            List<List<Integer>> snapshots = new ArrayList<>();
            sm.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
                while (change.next()) {
                    snapshots.add(List.copyOf(sm.getSelectedIndices()));
                }
            });

            Node viewport = view.lookup(".viewport");
            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 45, 5, true);
            fireMouse(viewport, MouseEvent.MOUSE_DRAGGED, 88, 110, true);
            fireMouse(viewport, MouseEvent.MOUSE_RELEASED, 88, 110, false);
            pump(root);

            assertEquals(List.of(1, 4, 7), sm.getSelectedIndices());
            assertEquals(7, sm.getSelectedIndex());
            assertEquals(List.of(List.of(1, 4, 7)), snapshots);
            assertFalse(selectionRectangle(view).isVisible(), "marquee overlay is hidden after release");
        });
    }

    @Test
    public void marqueeCanStartFromControlPadding() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setPadding(new Insets(30.0));
            view.setMaxColumns(3);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(30);
            view.setHgap(10);
            view.setVgap(10);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 220, 220);
            pump(root);

            Node viewport = view.lookup(".viewport");
            fireMouse(view, MouseEvent.MOUSE_PRESSED,
                    viewport.getLayoutX() - 12.0, viewport.getLayoutY() + 5.0, true);
            fireMouse(view, MouseEvent.MOUSE_DRAGGED,
                    viewport.getLayoutX() + 88.0, viewport.getLayoutY() + 110.0, true);
            Rectangle overlay = (Rectangle) selectionRectangle(view);
            assertTrue(overlay.isVisible(), "marquee overlay is visible during drag");
            assertTrue(overlay.getX() < viewport.getLayoutX(), "overlay extends into the padding start area");
            fireMouse(view, MouseEvent.MOUSE_RELEASED,
                    viewport.getLayoutX() + 88.0, viewport.getLayoutY() + 110.0, false);
            pump(root);

            assertEquals(List.of(0, 1, 3, 4, 6, 7), view.getSelectionModel().getSelectedIndices(),
                    "left padding is usable marquee-start whitespace");
            assertFalse(selectionRectangle(view).isVisible(), "marquee overlay is hidden after release");
        });
    }

    @Test
    public void marqueeOverlayDoesNotCoverVerticalScrollBar() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setStyle("-fx-padding: 0 50 0 0;");
            view.setMaxColumns(3);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(30);
            view.setHgap(10);
            view.setVgap(10);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            view.setPrefSize(230, 160);
            view.setMaxSize(230, 160);
            StackPane root = host(view, 230, 160);
            pump(root);

            Node viewport = view.lookup(".viewport");
            ScrollBar vbar = (ScrollBar) view.lookup(".scroll-bar");
            double barLeft = vbar.getLayoutX();
            assertTrue(vbar.isVisible(), "setup has a vertical scroll bar");

            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 45, 5, true);
            fireMouse(view, MouseEvent.MOUSE_DRAGGED,
                    view.getWidth(),
                    viewport.getLayoutY() + 120.0, true);

            Rectangle overlay = (Rectangle) selectionRectangle(view);
            assertTrue(overlay.isVisible(), "marquee overlay is visible during drag");
            double overlayRight = overlay.getX() + overlay.getWidth();
            assertTrue(overlayRight > barLeft + vbar.getWidth() - 0.1,
                    "overlay reaches past the scroll bar into the right padding");
            List<Node> children = ((Parent) viewport).getChildrenUnmodifiable();
            assertTrue(children.indexOf(overlay) < children.indexOf(vbar),
                    "the scroll bar is rendered above the marquee overlay");
        });
    }

    @Test
    public void marqueeDragSkipsSectionHeaders() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(
                    FXCollections.observableArrayList("a0", "a1", "b0", "b1"));
            view.setSectionKeyFactory(item -> item.substring(0, 1));
            view.setMaxColumns(2);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(20);
            view.setHgap(10);
            view.setVgap(0);
            view.setSectionHeaderHeight(20);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 140, 120);
            pump(root);

            Node viewport = view.lookup(".viewport");
            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 45, 30, true);
            fireMouse(viewport, MouseEvent.MOUSE_DRAGGED, 88, 75, true);
            fireMouse(viewport, MouseEvent.MOUSE_RELEASED, 88, 75, false);
            pump(root);

            assertEquals(List.of(1, 3), view.getSelectionModel().getSelectedIndices(),
                    "the header row between sections is not selectable");
        });
    }

    @Test
    public void marqueeDoesNotStartFromSectionHeader() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(
                    FXCollections.observableArrayList("a0", "a1", "b0", "b1"));
            view.setSectionKeyFactory(item -> item.substring(0, 1));
            view.setMaxColumns(2);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(20);
            view.setHgap(10);
            view.setSectionHeaderHeight(20);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            view.getSelectionModel().select(1);
            StackPane root = host(view, 140, 120);
            pump(root);

            Node viewport = view.lookup(".viewport");
            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 10, 10, true);
            fireMouse(viewport, MouseEvent.MOUSE_DRAGGED, 88, 75, true);
            fireMouse(viewport, MouseEvent.MOUSE_RELEASED, 88, 75, false);
            pump(root);

            assertEquals(List.of(1), view.getSelectionModel().getSelectedIndices());
        });
    }

    @Test
    public void marqueeAutoScrollExtendsSelectionBeyondInitialViewport() throws Exception {
        AtomicReference<RXTileView<String>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setMaxColumns(3);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(30);
            view.setHgap(10);
            view.setVgap(0);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 160, 120);
            pump(root);
            viewRef.set(view);
            rootRef.set(root);

            Node viewport = view.lookup(".viewport");
            fireMouse(viewport, MouseEvent.MOUSE_PRESSED, 45, 5, true);
            fireMouse(viewport, MouseEvent.MOUSE_DRAGGED, 88, 180, true);
        });

        waitForFx(220);

        onFx(() -> {
            RXTileView<String> view = viewRef.get();
            StackPane root = rootRef.get();
            pump(root);
            Node viewport = view.lookup(".viewport");
            fireMouse(viewport, MouseEvent.MOUSE_RELEASED, 88, 180, false);
            pump(root);

            List<Integer> selected = view.getSelectionModel().getSelectedIndices();
            assertTrue(view.getVisibleRange().firstIndex() > 0, "dragging beyond the viewport auto-scrolls");
            assertTrue(selected.get(selected.size() - 1) > 10,
                    "selection expands into rows that were not initially visible");
        });
    }

    @Test
    public void shortcutArrowMovesFocusOnly() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            fireMousePressed(cellByIndex(view, 0), false, false); // select + focus 0
            pump(root);
            fireKey(view, KeyCode.DOWN, false, true); // ctrl/cmd+down: focus only
            pump(root);
            assertEquals(0, sm.getSelectedIndex(), "selection unchanged under Ctrl/Cmd navigation");
            assertTrue(hasFocusRing(cellByIndex(view, 3)), "focus ring moved");
            assertFalse(isSelected(cellByIndex(view, 3)), "but index 3 is not selected");
            assertTrue(isSelected(cellByIndex(view, 0)));
        });
    }

    @Test
    public void removingFocusOnlyItemDoesNotJumpBackToSelectionLead() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 0), false, false);
            pump(root);
            fireKey(view, KeyCode.DOWN, false, true);
            pump(root);
            assertEquals(0, sm.getSelectedIndex(), "Shortcut+Down leaves selection at 0");
            assertTrue(hasFocusRing(cellByIndex(view, 3)), "Shortcut+Down moves focus only to 3");

            items.remove(3);
            pump(root);
            assertEquals(0, sm.getSelectedIndex(), "deleting a focus-only item keeps selection unchanged");
            assertTrue(hasFocusRing(cellByIndex(view, 2)),
                    "focus falls back near the deleted index instead of jumping to selection lead");
            assertFalse(hasFocusRing(cellByIndex(view, 0)));

            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(3, sm.getSelectedIndex(), "the next arrow continues from the reanchored focus");
        });
    }

    @Test
    public void programmaticSelectionMovesKeyboardFocus() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 3), false, false);
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 3)));

            sm.clearAndSelect(0);
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 0)), "programmatic selection moves the keyboard focus");
            assertFalse(hasFocusRing(cellByIndex(view, 3)));

            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(1, sm.getSelectedIndex(), "the next arrow continues from the selected item");
        });
    }

    @Test
    public void programmaticLeadChangeMovesKeyboardFocus() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 5), false, false);
            pump(root);
            sm.select(1);
            sm.select(5);
            assertEquals(List.of(1, 5), sm.getSelectedIndices());
            assertTrue(hasFocusRing(cellByIndex(view, 5)));

            sm.select(1);
            assertEquals(List.of(1, 5), sm.getSelectedIndices(),
                    "selecting an already-selected item only changes the lead");
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 1)), "the focus follows the new lead");
            assertFalse(hasFocusRing(cellByIndex(view, 5)));

            items.remove(5);
            pump(root);
            assertEquals(List.of(1), sm.getSelectedIndices());
            assertTrue(hasFocusRing(cellByIndex(view, 1)), "removing another item leaves the focus on the lead");
        });
    }

    @Test
    public void shortcutDeselectAndSelectAllKeepTheFocus() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 2), false, false);
            fireMousePressed(cellByIndex(view, 5), false, true);
            fireMousePressed(cellByIndex(view, 5), false, true);   // Shortcut-click deselects
            pump(root);
            assertEquals(List.of(2), sm.getSelectedIndices());
            assertTrue(hasFocusRing(cellByIndex(view, 5)), "the focus stays on the deselected item");

            fireKey(view, KeyCode.A, false, true);
            pump(root);
            assertEquals(20, sm.getSelectedIndices().size());
            assertTrue(hasFocusRing(cellByIndex(view, 5)), "select-all leaves the focus where it is");
        });
    }

    @Test
    public void horizontalArrowsFollowTheMirroredTilesInRightToLeft() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            fireMousePressed(cellByIndex(view, 1), false, false);
            fireKey(view, KeyCode.LEFT, false, false);
            assertEquals(2, sm.getSelectedIndex(), "LEFT moves to the tile drawn on the left");
            fireKey(view, KeyCode.RIGHT, false, false);
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(0, sm.getSelectedIndex(), "RIGHT moves back");
            fireKey(view, KeyCode.LEFT, true, false);
            assertEquals(List.of(0, 1), sm.getSelectedIndices(), "Shift+LEFT extends the same way");
        });
    }

    // ==================== Changes made from published properties ====================

    @Test
    public void pageAppendedFromVisibleRangeListenerIsLaidOut() throws Exception {
        ObservableList<String> items = items(40);
        AtomicReference<RXTileView<String>> viewRef = new AtomicReference<>();
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(4);
            view.setPrefTileWidth(80);
            view.setPrefTileHeight(40);
            // Infinite scrolling: the next page loads once the last item is in view.
            view.visibleRangeProperty().addListener((obs, oldRange, range) -> {
                if (range.lastIndex() == items.size() - 1 && items.size() < 80) {
                    List<String> page = new ArrayList<>();
                    for (int i = items.size(); i < 80; i++) {
                        page.add("Item " + i);
                    }
                    items.addAll(page);
                }
            });
            // Left showing: hiding the last window would end the toolkit for the tests after it.
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(view), 420, 300));
            stage.show();
            viewRef.set(view);
        });
        waitForFx(100);
        onFx(() -> viewRef.get().scrollTo(39));
        waitForFx(400);
        onFx(() -> {
            RXTileView<String> view = viewRef.get();
            assertEquals(80, items.size(), "setup: the listener loaded the next page");
            assertEquals(20, view.getRowCount(), "the rows of the new page are laid out");
        });
    }

    @Test
    public void shortcutAClampedToSelectionMode() throws Exception {
        onFx(() -> {
            RXTileView<String> single = tiles(8);
            single.setMaxColumns(4);
            pump(host(single, 400, 400));
            fireKey(single, KeyCode.A, false, true);
            assertTrue(single.getSelectionModel().isEmpty(), "Ctrl/Cmd+A is a no-op in SINGLE mode");

            RXTileView<String> multi = tiles(8);
            multi.setMaxColumns(4);
            multi.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pump(host(multi, 400, 400));
            fireKey(multi, KeyCode.A, false, true);
            assertEquals(8, multi.getSelectionModel().getSelectedIndices().size(), "Ctrl/Cmd+A selects all");
        });
    }

    @Test
    public void focusOffscreenScrollsIntoView() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            fireMousePressed(cellByIndex(view, 0), false, false);
            pump(root);
            fireKey(view, KeyCode.END, false, false); // focus last; should scroll in
            pump(root);
            RXTileView.VisibleRange range = view.getVisibleRange();
            assertEquals(399, view.getSelectionModel().getSelectedIndex());
            assertTrue(range.firstIndex() <= 399 && 399 <= range.lastIndex(),
                    "the focused item is scrolled into view");
        });
    }

    @Test
    public void selectionReAppliesToRecycledCells() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            fireMousePressed(cellByIndex(view, 0), false, false);
            pump(root);
            assertTrue(isSelected(cellByIndex(view, 0)));

            view.scrollTo(300);
            pump(root);
            assertNull(cellByIndex(view, 0), "index 0 is recycled offscreen");
            RXTileCell<?> recycled = cellByIndex(view, 300);
            assertNotNull(recycled);
            assertFalse(isSelected(recycled), "the recycled cell shows an unselected index");

            view.scrollTo(0);
            pump(root);
            assertTrue(isSelected(cellByIndex(view, 0)), ":selected is re-applied on the cell rebound to index 0");
        });
    }

    @Test
    public void onActionFiresOnEnterAndDoubleClick() throws Exception {
        AtomicReference<RXTileViewActionEvent<String>> received = new AtomicReference<>();
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.setOnAction(received::set);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 2), false, false); // focus 2
            pump(root);
            fireKey(view, KeyCode.ENTER, false, false);
            assertNotNull(received.get(), "Enter activates the focused item");
            assertEquals(2, received.get().getIndex());

            received.set(null);
            fireDoubleClick(cellByIndex(view, 5));
            assertNotNull(received.get(), "double-click activates the clicked item");
            assertEquals(5, received.get().getIndex());
        });
    }

    @Test
    public void clickSelectsAndCtrlClickToggles() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 0), false, false);
            pump(root);
            assertEquals(List.of(0), sm.getSelectedIndices());

            fireMousePressed(cellByIndex(view, 2), false, true); // ctrl+click adds 2
            pump(root);
            assertEquals(List.of(0, 2), sm.getSelectedIndices());

            fireMousePressed(cellByIndex(view, 0), false, true); // ctrl+click removes 0
            pump(root);
            assertEquals(List.of(2), sm.getSelectedIndices());
        });
    }

    @Test
    public void eventFilterCanDisableAKey() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                if (e.getCode() == KeyCode.DOWN) {
                    e.consume();
                }
            });
            StackPane root = host(view, 400, 400);
            pump(root);
            fireMousePressed(cellByIndex(view, 0), false, false); // focus + select 0
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false); // consumed by the filter
            pump(root);
            assertEquals(0, view.getSelectionModel().getSelectedIndex(),
                    "a capture-phase filter consumes the key before the skin handler runs");
        });
    }

    @Test
    public void selectionModelSwapReWiresState() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            view.getSelectionModel().select(0);
            pump(root);
            assertTrue(isSelected(cellByIndex(view, 0)));

            RXIndexedSelectionModel<String> newModel = new RXIndexedSelectionModel<>(view.itemsProperty());
            view.setSelectionModel(newModel);
            pump(root);
            assertFalse(isSelected(cellByIndex(view, 0)), "the old selection is gone after the swap");

            newModel.select(2);
            pump(root);
            assertTrue(isSelected(cellByIndex(view, 2)), "the new model's selection applies (listener re-wired)");
        });
    }

    @Test
    public void shiftClickSelectsRangeFromAnchor() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 2), false, false); // anchor at 2
            pump(root);
            fireMousePressed(cellByIndex(view, 6), true, false); // shift+click -> range 2..6
            pump(root);
            assertEquals(List.of(2, 3, 4, 5, 6), sm.getSelectedIndices());

            fireMousePressed(cellByIndex(view, 0), true, false); // shift+click from the SAME anchor
            pump(root);
            assertEquals(List.of(0, 1, 2), sm.getSelectedIndices(),
                    "the anchor is not moved by shift-click, so the range flips around index 2");
        });
    }

    @Test
    public void shiftClickSelectsRangeAfterAnchorReset() throws Exception {
        // Mouse-path variant of shiftArrowExtendsRangeAfterAnchorReset.
        onFx(() -> {
            RXTileView<String> view = tiles(30);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();
            fireMousePressed(cellByIndex(view, 2), false, false); // focus=2, anchor stored
            pump(root);
            view.getItems().add(0, "x"); // mutation: focus shifts to 3, the anchor resets
            pump(root);
            fireMousePressed(cellByIndex(view, 6), true, false); // shift-click, no stored anchor
            pump(root);
            assertEquals(List.of(3, 4, 5, 6), sm.getSelectedIndices(),
                    "Shift-click extends from the (shifted) focus, not collapsing to the clicked tile");
            fireMousePressed(cellByIndex(view, 8), true, false); // the fallback anchor was persisted
            pump(root);
            assertEquals(List.of(3, 4, 5, 6, 7, 8), sm.getSelectedIndices(),
                    "consecutive Shift-clicks keep growing from the same origin");
        });
    }

    @Test
    public void pageDownSinksToVisibleBottomThenPages() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(2);
            StackPane root = host(view, 400, 300);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 0), false, false); // focus + select 0
            pump(root);
            RXTileView.VisibleRange before = view.getVisibleRange();

            // First PageDown: ListView-style "sink" — the selection drops to the bottom
            // visible row in the current column; it does not leap a whole page off-screen.
            fireKey(view, KeyCode.PAGE_DOWN, false, false);
            pump(root);
            int afterSink = sm.getSelectedIndex();
            assertTrue(afterSink > before.firstIndex(), "PageDown moves the selection down");
            assertTrue(afterSink <= before.lastIndex(),
                    "the first PageDown sinks within the visible region, not a full page off-screen");
            // Exact landing: the bottom visible data row, same (leftmost) column as the
            // focus — pins the sink distance against any off-by-one regression. (Flat
            // view, so item index = dataRow * columns + column, with column 0 here.)
            assertEquals(before.lastRow() * view.getActualColumnCount(), afterSink,
                    "the sink lands on the first column of the bottom visible row");

            // Continued PageDowns page the viewport and keep advancing the selection.
            fireKey(view, KeyCode.PAGE_DOWN, false, false);
            pump(root);
            fireKey(view, KeyCode.PAGE_DOWN, false, false);
            pump(root);
            int afterPaging = sm.getSelectedIndex();
            assertTrue(afterPaging > afterSink, "subsequent PageDowns keep advancing");
            assertTrue(view.getVisibleRange().firstIndex() > before.firstIndex(),
                    "continued paging scrolls the viewport");

            fireKey(view, KeyCode.PAGE_UP, false, false);
            pump(root);
            assertTrue(sm.getSelectedIndex() < afterPaging, "PageUp moves back toward the top");
        });
    }

    @Test
    public void selectedCellShowsSelectionRingOverCustomBackground() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(40);
            view.setMaxColumns(4);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            // A cell that paints its own inline background, like a real tile/card. An
            // inline -fx-background-color masks the :selected background, so selection
            // must show as a border ring (which an inline background cannot override).
            view.setCellFactory(v -> new RXTileCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty ? null : item);
                    setStyle(empty ? "" : "-fx-background-color: teal;");
                }
            });
            StackPane root = host(view, 500, 400);
            pump(root);

            view.getSelectionModel().selectIndices(0, 1, 2); // lead (focus) becomes 2
            pump(root);

            // Cells 0 and 1 are selected but not the focused lead, so any border they
            // carry comes from :selected, not :focused — the selection ring is visible
            // despite each cell's own opaque background.
            for (int i = 0; i <= 1; i++) {
                RXTileCell<?> cell = cellByIndex(view, i);
                assertNotNull(cell);
                assertTrue(cell.isSelected(), "cell " + i + " is selected");
                assertNotNull(cell.getBorder(), "selected cell " + i + " has a ring");
                assertFalse(cell.getBorder().getStrokes().isEmpty(),
                        "selected cell " + i + " shows the selection ring over its custom background");
            }
        });
    }

    @Test
    public void anchorIsResetOnItemsSwap() throws Exception {
        onFx(() -> {
            ObservableList<String> listA = FXCollections.observableArrayList();
            for (int i = 0; i < 20; i++) {
                listA.add("A" + i);
            }
            RXTileView<String> view = new RXTileView<>(listA);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 8), false, false); // anchor + focus at 8
            pump(root);

            ObservableList<String> listB = FXCollections.observableArrayList();
            for (int i = 0; i < 20; i++) {
                listB.add("B" + i); // disjoint: "A8" is absent, so focus clears and anchor must reset
            }
            view.setItems(listB);
            pump(root);

            fireMousePressed(cellByIndex(view, 3), true, false); // shift+click is the first post-swap action
            pump(root);
            // With the stale anchor 8 retained, this would extend to [3,4,5,6,7,8]. After the
            // reset the anchor falls back to the current focus — cleared by the disjoint swap,
            // clamped to the list start — so the range grows from index 0.
            assertEquals(List.of(0, 1, 2, 3), view.getSelectionModel().getSelectedIndices(),
                    "the stale anchor was dropped on swap; shift+click does not extend from index 8");
        });
    }

    @Test
    public void anchorIsResetOnItemsContentChange() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 8), false, false); // anchor + focus at 8
            pump(root);
            items.remove(0); // focus follows the item to 7; the anchor resets
            pump(root);

            fireMousePressed(cellByIndex(view, 3), true, false);
            pump(root);
            // With the stale anchor 8 retained, this would extend to [3..8]; instead the
            // range grows from the (shifted) focus 7.
            assertEquals(List.of(3, 4, 5, 6, 7), view.getSelectionModel().getSelectedIndices(),
                    "same-list mutations drop the stale anchor before the next shift gesture");
        });
    }

    @Test
    public void anchorIsResetOnSelectionModelSwap() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 2), false, false); // anchor at 2
            fireMousePressed(cellByIndex(view, 8), true, false);  // range 2..8; anchor stays 2, focus 8
            pump(root);

            RXIndexedSelectionModel<String> newModel = new RXIndexedSelectionModel<>(view.itemsProperty());
            newModel.setSelectionMode(SelectionMode.MULTIPLE);
            view.setSelectionModel(newModel);
            pump(root);

            fireMousePressed(cellByIndex(view, 5), true, false);
            pump(root);
            // With the stale anchor 2 retained, this would select [2..5]; instead the range
            // re-bases at the current focus 8.
            assertEquals(List.of(5, 6, 7, 8), view.getSelectionModel().getSelectedIndices(),
                    "selection model swaps drop the stale range anchor");
        });
    }

    @Test
    public void focusRingReResolvesByItemOnSwap() throws Exception {
        onFx(() -> {
            ObservableList<String> listA = FXCollections.observableArrayList("a", "b", "c", "d");
            RXTileView<String> view = new RXTileView<>(listA);
            view.setMaxColumns(4);
            StackPane root = host(view, 400, 200);
            pump(root);
            fireMousePressed(cellByIndex(view, 1), false, false); // focus "b" at index 1
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 1)));

            view.setItems(FXCollections.observableArrayList("x", "y", "z", "b")); // "b" now at index 3
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 3)), "the focus ring follows item 'b' to its new index");
            assertFalse(hasFocusRing(cellByIndex(view, 1)), "the stale numeric index no longer carries the ring");
        });
    }

    @Test
    public void focusRingReResolvesNullItemOnSwap() throws Exception {
        onFx(() -> {
            ObservableList<String> listA = FXCollections.observableArrayList("a", null, "c", "d");
            RXTileView<String> view = new RXTileView<>(listA);
            view.setMaxColumns(4);
            StackPane root = host(view, 400, 200);
            pump(root);
            fireMousePressed(cellByIndex(view, 1), false, false);
            pump(root);
            assertTrue(hasFocusRing(cellByIndex(view, 1)));
            assertEquals(1, view.getSelectionModel().getSelectedIndex());

            view.setItems(FXCollections.observableArrayList("x", "y", null, "z"));
            pump(root);

            assertTrue(hasFocusRing(cellByIndex(view, 2)), "the focus ring follows the selected null item");
            assertFalse(hasFocusRing(cellByIndex(view, 1)), "the stale numeric index no longer carries the ring");
            assertEquals(2, view.getSelectionModel().getSelectedIndex(),
                    "selection follows the selected null item to its new index");
        });
    }

    @Test
    public void removingFocusedItemReanchorsFocusToSelectionLead() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 8), false, false);
            pump(root);
            items.remove(8);
            pump(root);

            assertEquals(7, view.getSelectionModel().getSelectedIndex(),
                    "selection falls back to the prior row after deleting the lead");
            assertTrue(hasFocusRing(cellByIndex(view, 7)),
                    "keyboard focus follows the selection lead instead of clearing");

            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(8, view.getSelectionModel().getSelectedIndex(),
                    "the next arrow key continues from the reanchored focus");
        });
    }

    @Test
    public void removingFocusedMultipleSelectionLeadReanchorsFocusToSurvivorLead() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 1), false, false);
            pump(root);
            fireMousePressed(cellByIndex(view, 5), false, true);
            pump(root);
            assertEquals(List.of(1, 5), view.getSelectionModel().getSelectedIndices());
            assertTrue(hasFocusRing(cellByIndex(view, 5)));

            items.remove(5);
            pump(root);

            assertEquals(1, view.getSelectionModel().getSelectedIndex(),
                    "multiple selection promotes the surviving selected index as lead");
            assertTrue(hasFocusRing(cellByIndex(view, 1)),
                    "focus follows the surviving selection lead instead of the prior row");

            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertEquals(2, view.getSelectionModel().getSelectedIndex(),
                    "the next arrow key continues from the survivor lead");
        });
    }

    @Test
    public void removingFocusedMultipleSelectionLeadFollowsShiftedSuccessorLead() throws Exception {
        onFx(() -> {
            ObservableList<String> items = items(20);
            RXTileView<String> view = new RXTileView<>(items);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 400);
            pump(root);

            fireMousePressed(cellByIndex(view, 6), false, false);
            pump(root);
            fireMousePressed(cellByIndex(view, 5), false, true);
            pump(root);
            assertEquals(List.of(5, 6), view.getSelectionModel().getSelectedIndices());
            assertEquals(5, view.getSelectionModel().getSelectedIndex());
            assertTrue(hasFocusRing(cellByIndex(view, 5)));

            items.remove(5);
            pump(root);

            assertEquals(List.of(5), view.getSelectionModel().getSelectedIndices());
            assertEquals(5, view.getSelectionModel().getSelectedIndex(),
                    "the successor selected item shifts into the removed lead's index");
            assertTrue(hasFocusRing(cellByIndex(view, 5)),
                    "focus follows the shifted successor lead, not the prior row");
            assertFalse(hasFocusRing(cellByIndex(view, 4)));
        });
    }

    @Test
    public void replacementSelectionModelTracksItemsSwapWithSkinInstalled() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);

            RXIndexedSelectionModel<String> newModel = new RXIndexedSelectionModel<>(view.itemsProperty());
            newModel.setSelectionMode(SelectionMode.MULTIPLE);
            view.setSelectionModel(newModel);
            ObservableList<String> newItems = items(20);
            view.setItems(newItems);
            pump(root);

            newModel.selectIndices(6, 5);
            newItems.remove(5);

            assertEquals(List.of(5), newModel.getSelectedIndices());
            assertEquals(5, newModel.getSelectedIndex());
        });
    }

    @Test
    public void removingFocusedLeadAfterSelectionModelAndItemsSwapFollowsSelectionLead() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);

            RXIndexedSelectionModel<String> newModel = new RXIndexedSelectionModel<>(view.itemsProperty());
            newModel.setSelectionMode(SelectionMode.MULTIPLE);
            view.setSelectionModel(newModel);
            ObservableList<String> newItems = items(20);
            view.setItems(newItems);
            pump(root);

            fireMousePressed(cellByIndex(view, 6), false, false);
            pump(root);
            fireMousePressed(cellByIndex(view, 5), false, true);
            pump(root);
            assertEquals(List.of(5, 6), view.getSelectionModel().getSelectedIndices());
            assertEquals(5, view.getSelectionModel().getSelectedIndex());

            newItems.remove(5);
            pump(root);

            assertEquals(List.of(5), view.getSelectionModel().getSelectedIndices());
            assertEquals(5, view.getSelectionModel().getSelectedIndex());
            assertTrue(hasFocusRing(cellByIndex(view, 5)),
                    "focus observes items after selection and follows the maintained lead");
        });
    }

    @Test
    public void removingFocusedNullLeadAfterSelectionModelAndItemsSwapReanchorsToPriorRow() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(3);
            view.setMaxColumns(4);
            StackPane root = host(view, 500, 240);
            pump(root);

            RXIndexedSelectionModel<String> newModel = new RXIndexedSelectionModel<>(view.itemsProperty());
            view.setSelectionModel(newModel);
            ObservableList<String> items = FXCollections.observableArrayList(
                    "0", "1", "2", "3", "4", null, null, "7");
            view.setItems(items);
            pump(root);

            fireMousePressed(cellByIndex(view, 5), false, false);
            pump(root);
            assertEquals(5, view.getSelectionModel().getSelectedIndex());
            assertTrue(hasFocusRing(cellByIndex(view, 5)));

            items.remove(5);
            pump(root);

            assertEquals(List.of(4), view.getSelectionModel().getSelectedIndices());
            assertEquals(4, view.getSelectionModel().getSelectedIndex(),
                    "deleting the sole selected null lead falls back to the previous row");
            assertTrue(hasFocusRing(cellByIndex(view, 4)),
                    "focus follows the fallback selection lead, not the next null item");
            assertFalse(hasFocusRing(cellByIndex(view, 5)));
        });
    }

    @Test
    public void spaceTogglesSelectionWithoutActivating() throws Exception {
        AtomicReference<RXTileViewActionEvent<String>> activated = new AtomicReference<>();
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            view.setOnAction(activated::set);
            StackPane root = host(view, 400, 400);
            pump(root);
            MultipleSelectionModel<String> sm = view.getSelectionModel();

            fireMousePressed(cellByIndex(view, 0), false, false); // select + focus 0
            pump(root);
            fireKey(view, KeyCode.SPACE, false, false); // toggles 0 off
            pump(root);
            assertTrue(sm.isEmpty(), "Space toggles the focused item's selection");
            fireKey(view, KeyCode.SPACE, false, false); // toggles 0 back on
            pump(root);
            assertEquals(List.of(0), sm.getSelectedIndices());
            assertNull(activated.get(), "Space toggles selection; it does not activate (unlike ListView)");
        });
    }

    @Test
    public void doubleClickOnEmptySpaceDoesNotActivate() throws Exception {
        AtomicReference<RXTileViewActionEvent<String>> activated = new AtomicReference<>();
        onFx(() -> {
            RXTileView<String> view = tiles(3); // few items: lots of empty viewport below
            view.setMaxColumns(3);
            view.setOnAction(activated::set);
            StackPane root = host(view, 400, 400);
            pump(root);
            Node viewport = view.lookup(".viewport");
            assertNotNull(viewport);
            fireDoubleClick(viewport); // target is the viewport itself, no cell underneath
            assertNull(activated.get(), "double-click on empty space neither activates nor throws");
        });
    }

    @Test
    public void tabIsNotConsumedByTheKeyHandler() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            KeyEvent tab = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB, false, false, false, false);
            view.fireEvent(tab);
            assertFalse(tab.isConsumed(), "Tab stays available for focus traversal (the view is one Tab stop)");
        });
    }

    // ==================== Reorder animation ====================

    @Test
    public void actualColumnCountChangeWithAnimationEngagesGlide() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12); // 12 cells fit without scrolling
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            assertFalse(anyCellTranslated(view, 12), "no glide before a column change");

            view.setMaxColumns(6);
            pump(root); // sets the start translate synchronously; no pulse clears it
            assertTrue(anyCellTranslated(view, 12),
                    "a 4->6 reflow with animated=true sets a transient translate on moved cells");
        });
    }

    @Test
    public void glidingCellsAreNotParkedMidFlight() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            RXTileCell<?> moved = cellByIndex(view, 5);
            assertNotNull(moved, "the cell for item 5 stays realized");
            assertTrue(moved.isVisible(), "a gliding cell is pinned, not parked");
        });
    }

    @Test
    public void noGlideWhenAnimationDisabled() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setAnimated(false);
            view.setMaxColumns(4);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            assertFalse(anyCellTranslated(view, 12), "cells snap to new slots when animation is off");
        });
    }

    @Test
    public void disablingAnimationMidGlideSnaps() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            assertTrue(anyCellTranslated(view, 12), "glide engaged");

            view.setAnimated(false); // listener snaps in-flight glides synchronously
            assertFalse(anyCellTranslated(view, 12), "disabling animation mid-glide snaps to final");
        });
    }

    @Test
    public void nonPositiveDurationDisablesGlide() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            view.setAnimationDuration(Duration.ZERO);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            assertFalse(anyCellTranslated(view, 12), "a non-positive duration disables the glide");
        });
    }

    /**
     * Verifies a reorder pass during which a moving cell's first glide write turns
     * animation off, by a null duration or by animated=false, completes with every
     * cell at its slot.
     */
    @Test
    public void turningAnimationOffDuringAReorderPassSnapsTheRestOfIt() throws Exception {
        List<Consumer<RXTileView<String>>> turnOffs =
                List.of(v -> v.setAnimationDuration(null), v -> v.setAnimated(false));
        onFx(() -> {
            for (Consumer<RXTileView<String>> turnOff : turnOffs) {
                RXTileView<String> view = tiles(12);
                view.setMaxColumns(4);
                view.setAnimated(true);
                StackPane root = host(view, 700, 400);
                pump(root);
                RXTileCell<?> moving = cellByIndex(view, 5);
                AtomicBoolean fired = new AtomicBoolean();
                moving.translateXProperty().addListener((obs, was, now) -> {
                    if (!fired.getAndSet(true)) {
                        turnOff.accept(view);
                    }
                });

                view.setMaxColumns(6);
                pump(root);

                assertTrue(fired.get(), "setup: the cell for item 5 started to glide");
                assertFalse(anyCellTranslated(view, 12), "every cell sits at its slot once animation is off");
            }
        });
    }

    /**
     * Verifies a skin whose reorder glide failed on a bound cell translate still
     * disposes completely.
     */
    @Test
    public void skinDisposesAfterAGlideFailedOnABoundTranslate() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            RXTileCell<?> moving = cellByIndex(view, 5);
            moving.translateXProperty().bind(new SimpleDoubleProperty(0.0));

            view.setMaxColumns(6);
            assertThrows(RuntimeException.class, () -> pump(root),
                    "the glide's start write into the bound translate is reported");

            Skin<?> skin = view.getSkin();
            assertDoesNotThrow(skin::dispose, "the failed glide left nothing for dispose to reset");
            assertNull(moving.getParent(), "dispose released the cells");
        });
    }

    /**
     * Verifies a cell whose glide failed on its bound translateY, after X was already
     * written, is back on its slot once the binding is gone and the view relays out.
     */
    @Test
    public void cellIsBackOnItsSlotAfterAGlideFailedOnItsSecondAxis() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            RXTileCell<?> moving = cellByIndex(view, 5);
            moving.translateYProperty().bind(new SimpleDoubleProperty(0.0));

            view.setMaxColumns(6);
            assertThrows(RuntimeException.class, () -> pump(root),
                    "the glide's start write into the bound translateY is reported");
            moving.translateYProperty().unbind();
            view.setAnimated(false);
            pump(root);

            assertEquals(0.0, moving.getTranslateX(), 1e-9, "the X written before the failure is undone");
            assertFalse(anyCellTranslated(view, 12), "every cell sits at its slot");
        });
    }

    /**
     * Verifies a skin disposes completely when a cell's translate is bound after
     * its glide started.
     */
    @Test
    public void skinDisposesWhenATranslateIsBoundMidGlide() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            view.setAnimationDuration(Duration.seconds(30.0));
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            RXTileCell<?> moving = cellByIndex(view, 5);
            assertTrue(Math.abs(moving.getTranslateX()) > 0.5, "setup: the cell for item 5 is gliding");
            moving.translateXProperty().bind(new SimpleDoubleProperty(0.0));

            Skin<?> skin = view.getSkin();
            assertDoesNotThrow(skin::dispose, "dispose leaves the bound axis to its binding");
            assertNull(moving.getParent(), "dispose released the cells");
            assertEquals(0.0, moving.getTranslateY(), 1e-9, "the other axis is back on its slot");
        });
    }

    @Test
    public void sectionHeadersGlideVerticallyOnReorder() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(3, 6); // 6 items/section: 2 cols -> 3 rows, 3 cols -> 2 rows
            view.setMaxColumns(2);
            view.setAnimated(true);
            StackPane root = host(view, 400, 700);
            pump(root);
            view.setMaxColumns(3); // shrinks section 0's rows, shifting later headers up
            pump(root);

            boolean headerGliding = false;
            for (RXTileSectionHeaderCell header : headers(view)) {
                if (Math.abs(header.getTranslateY()) > 0.5 && Math.abs(header.getTranslateX()) < 0.5) {
                    headerGliding = true;
                    break;
                }
            }
            assertTrue(headerGliding, "section headers glide vertically (not horizontally) on a reorder");
        });
    }

    @Test
    public void nonColumnChangeRelayoutDoesNotGlide() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setVgap(30); // relayout, but the column count is unchanged
            pump(root);
            assertFalse(anyCellTranslated(view, 12), "only a column-count change glides; other relayouts snap");
        });
    }

    @Test
    public void disposeSnapsInFlightGlides() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(12);
            view.setMaxColumns(4);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6);
            pump(root);
            RXTileCell<?> moved = cellByIndex(view, 5);
            assertNotNull(moved);

            view.setSkin(null); // disposes the skin -> viewport.dispose() -> snapAllGlides()
            assertEquals(0.0, moved.getTranslateX(), 0.0001, "dispose snaps in-flight glides (no pinned leak)");
            assertEquals(0.0, moved.getTranslateY(), 0.0001);
        });
    }

    /**
     * Verifies scrolling while a reorder glide is in flight neither rebinds a
     * gliding cell with its leftover translate nor leaves a gliding cell visible
     * outside the published range.
     */
    @Test
    public void scrollMidGlideDoesNotRebindGlidingCells() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(4);
            view.setPrefTileHeight(100);
            view.setAnimationDuration(Duration.seconds(30.0)); // freeze the mid-glide state
            StackPane root = host(view, 700, 400);
            pump(root);

            view.setMaxColumns(3); // column change -> reorder glide in flight
            pump(root);
            assertTrue(anyCellTranslated(view, 40), "setup: a reorder glide is in flight");

            view.scrollTo(120);
            pump(root);
            assertNoStaleVisibleCells(view, "mid-list jump");

            // The short last row shrinks the visible set, so cells the pass no
            // longer binds go through the park path (not the rebind guard).
            view.setMaxColumns(4); // re-arm a glide
            pump(root);
            view.setMaxColumns(3);
            pump(root);
            view.scrollTo(399);
            pump(root);
            assertNoStaleVisibleCells(view, "end-of-list jump");
        });
    }

    private static void assertNoStaleVisibleCells(RXTileView<?> view, String phase) {
        RXTileView.VisibleRange range = view.getVisibleRange();
        for (Node node : view.lookupAll(".rx-tile-cell")) {
            RXTileCell<?> cell = (RXTileCell<?>) node;
            if (!cell.isVisible() || cell.getIndex() < 0) {
                continue;
            }
            assertTrue(cell.getIndex() >= range.firstIndex() && cell.getIndex() <= range.lastIndex(),
                    phase + ": no visible cell outside the published range: " + cell.getIndex());
            assertEquals(0.0, Math.abs(cell.getTranslateX()) + Math.abs(cell.getTranslateY()), 0.5,
                    phase + ": no rebound cell carries glide residue: index " + cell.getIndex());
        }
    }

    /**
     * Verifies an items mutation while a reorder glide is in flight snaps every
     * glide: no cell lingers on a removed item and no translate residue survives.
     */
    @Test
    public void itemsMutationMidGlideSnapsAndLeavesNoGhosts() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(4);
            view.setPrefTileHeight(100);
            view.setAnimationDuration(Duration.seconds(30.0));
            StackPane root = host(view, 700, 400);
            pump(root);

            view.setMaxColumns(3);
            pump(root);
            assertTrue(anyCellTranslated(view, 40), "setup: a reorder glide is in flight");

            view.getItems().remove(6, 400); // shrink mid-glide
            pump(root);
            for (Node node : view.lookupAll(".rx-tile-cell")) {
                RXTileCell<?> cell = (RXTileCell<?>) node;
                if (cell.isVisible()) {
                    assertTrue(cell.getIndex() >= 0 && cell.getIndex() < view.getItems().size(),
                            "no ghost cell shows a removed item: " + cell.getIndex());
                }
            }
            assertFalse(anyCellTranslated(view, 6), "the items change snapped every glide");
        });
    }

    /**
     * Verifies a deep scroll while headers glide neither leaves a rebound header
     * with the old glide's translate nor a stale header visible.
     */
    @Test
    public void scrollMidGlideDoesNotLeaveHeaderResidue() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(30, 8);
            view.setMaxColumns(4);
            view.setPrefTileHeight(100);
            view.setAnimationDuration(Duration.seconds(30.0));
            StackPane root = host(view, 700, 400);
            pump(root);

            view.setMaxColumns(3); // headers glide vertically on the reflow
            pump(root);
            boolean headerGliding = false;
            for (RXTileSectionHeaderCell header : poolHeaders(view)) {
                if (Math.abs(header.getTranslateY()) > 0.5) {
                    headerGliding = true;
                    break;
                }
            }
            assertTrue(headerGliding, "setup: a header glide is in flight");

            view.scrollTo(200); // deep jump rebinds the header pool
            pump(root);
            for (RXTileSectionHeaderCell header : poolHeaders(view)) {
                if (header.isVisible()) {
                    assertEquals(0.0,
                            Math.abs(header.getTranslateX()) + Math.abs(header.getTranslateY()), 0.5,
                            "no rebound header carries glide residue");
                }
            }
        });
    }

    /**
     * Verifies a column change and a deep items shrink landing in the SAME pass
     * stay graceful: the resize anchor points at an item index that no longer
     * exists, and the pass must clamp instead of throwing or publishing a stale
     * range.
     */
    @Test
    public void columnChangeWithItemsShrinkInSamePassStaysGraceful() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(400);
            view.setMaxColumns(4);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 400, 300);
            pump(root);
            view.scrollTo(300, RXScrollAlignment.START);
            pump(root);
            assertTrue(view.getVisibleRange().firstIndex() >= 200, "setup: scrolled deep");

            // One pass sees both: the reorder anchor (column change) and a shrink
            // that removes the anchor item itself.
            view.setMaxColumns(3);
            view.getItems().remove(20, 400);
            pump(root);

            RXTileView.VisibleRange range = view.getVisibleRange();
            assertFalse(range.isEmpty(), "the shrunken list still publishes a range");
            assertTrue(range.lastIndex() < 20, "the range is clamped into the shrunken list");
            assertNoStaleVisibleCells(view, "column change + shrink in one pass");
        });
    }

    /**
     * Verifies the reorder pass keeps header identity by section: a header node
     * that is rebound to a DIFFERENT section on a column change must pop in at its
     * slot (no translate), never glide in from the old section's position.
     */
    @Test
    public void headerReflowKeepsSectionIdentityForGlides() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(40, 8);
            view.setStickySectionHeader(false);
            view.setMaxColumns(4);
            view.setPrefTileHeight(100);
            view.setSmoothScrolling(false);
            view.setAnimationDuration(Duration.seconds(30.0));
            StackPane root = host(view, 700, 400);
            pump(root);
            // Pin a section header exactly at the top. The reflow anchor snaps the
            // scroll to the top of the first ITEM row, pushing this header out of
            // the window, so the visible header set shifts by one slot.
            view.scrollToSectionIndex(15);
            pump(root);

            Map<RXTileSectionHeaderCell, Object> sectionBefore = new IdentityHashMap<>();
            for (RXTileSectionHeaderCell header : poolHeaders(view)) {
                if (header.isVisible()) {
                    sectionBefore.put(header, header.getItem());
                }
            }
            assertFalse(sectionBefore.isEmpty(), "setup: at least one header is visible");

            view.setMaxColumns(3); // reflow stretches sections; the header set shifts
            pump(root);
            for (RXTileSectionHeaderCell header : poolHeaders(view)) {
                if (!header.isVisible()) {
                    continue;
                }
                Object before = sectionBefore.get(header);
                if (before != null && before != header.getItem()) {
                    assertEquals(0.0,
                            Math.abs(header.getTranslateX()) + Math.abs(header.getTranslateY()), 0.5,
                            "a header rebound to another section must pop, not glide from "
                                    + before + " to " + header.getItem());
                }
            }
        });
    }

    @Test
    public void spaceKeepsSelectionInSingleMode() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            fireKey(view, KeyCode.DOWN, false, false); // focus + select 0 (SINGLE default)
            assertTrue(view.getSelectionModel().isSelected(0));
            fireKey(view, KeyCode.SPACE, false, false);
            assertTrue(view.getSelectionModel().isSelected(0),
                    "Space on the selected tile never empties SINGLE mode");
        });
    }

    @Test
    public void nullSelectionModelKeepsNavigationAndActivationAlive() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.setSelectionModel(null);
            StackPane root = host(view, 400, 400);
            pump(root);
            AtomicReference<RXTileViewActionEvent<String>> activated = new AtomicReference<>();
            view.setOnAction(activated::set);
            fireKey(view, KeyCode.RIGHT, false, false);
            fireKey(view, KeyCode.RIGHT, false, false);
            assertEquals(1, view.getFocusedIndex(), "arrows move the focus cursor without a model");
            fireKey(view, KeyCode.ENTER, false, false);
            assertNotNull(activated.get(), "Enter activates the focused item without a model");
            assertEquals(1, activated.get().getIndex());
            fireMousePressed(cellByIndex(view, 4), false, false);
            assertEquals(4, view.getFocusedIndex(), "a click moves the focus cursor without a model");
            fireKey(view, KeyCode.ENTER, false, false);
            assertEquals(4, activated.get().getIndex(), "Enter then activates the clicked item");
        });
    }

    @Test
    public void scrollByMovesTheViewportAndClears() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setMaxColumns(2);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 400, 300);
            pump(root);
            assertEquals(0, view.getVisibleRange().firstIndex());
            view.scrollBy(400.0);
            pump(root);
            assertFalse(TileViewAccess.hasPendingScroll(view), "the delta is consumed on the layout pass");
            assertTrue(view.getVisibleRange().firstIndex() > 0, "the viewport scrolled down");
            view.scrollBy(-10_000.0); // clamps at the top
            pump(root);
            assertFalse(TileViewAccess.hasPendingScroll(view), "an edge-clamped delta is still consumed");
            assertEquals(0, view.getVisibleRange().firstIndex());
        });
    }

    @Test
    public void cellsReportIndexAndSelectionToAccessibility() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            StackPane root = host(view, 400, 400);
            pump(root);
            view.getSelectionModel().select(1);
            pump(root);
            RXTileCell<?> cell = cellByIndex(view, 1);
            assertEquals(AccessibleRole.LIST_ITEM, cell.getAccessibleRole());
            assertEquals(1, cell.queryAccessibleAttribute(AccessibleAttribute.INDEX));
            assertEquals(Boolean.TRUE, cell.queryAccessibleAttribute(AccessibleAttribute.SELECTED));
            assertEquals(Boolean.FALSE,
                    cellByIndex(view, 0).queryAccessibleAttribute(AccessibleAttribute.SELECTED));
        });
    }

    /**
     * Verifies a secondary-button press on an unselected tile selects and focuses it, as
     * a primary press does (ListView's behavior, so a context menu acts on that tile).
     */
    @Test
    public void secondaryPressOnAnUnselectedTileSelectsIt() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            pump(host(view, 400, 400));
            view.getSelectionModel().select(1);
            fireSecondaryPress(cellByIndex(view, 4));
            assertEquals(List.of(4), view.getSelectionModel().getSelectedIndices());
            assertEquals(4, view.getFocusedIndex());
        });
    }

    /**
     * Verifies a secondary-button press on a selected tile keeps the selection and the
     * focus, as ListView does.
     */
    @Test
    public void secondaryPressOnASelectedTileKeepsTheSelection() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(20);
            view.setMaxColumns(3);
            view.setSelectionMode(SelectionMode.MULTIPLE);
            pump(host(view, 400, 400));
            fireMousePressed(cellByIndex(view, 2), false, false);
            fireMousePressed(cellByIndex(view, 5), false, true);
            fireSecondaryPress(cellByIndex(view, 2));
            assertEquals(List.of(2, 5), view.getSelectionModel().getSelectedIndices());
            assertEquals(5, view.getFocusedIndex());
        });
    }

    /**
     * Verifies the view reports its focused item, item count and realized items to
     * assistive technologies, as ListView does. An item without a realized cell reports
     * none.
     */
    @Test
    public void reportsFocusItemItemCountAndRealizedItems() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(200);
            view.setMaxColumns(3);
            view.setSelectionMode(SelectionMode.MULTIPLE);
            StackPane root = host(view, 400, 300);
            pump(root);
            assertSame(cellByIndex(view, 0), view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "without a focused item the first item stands in, as in ListView");
            fireMousePressed(cellByIndex(view, 3), false, false);
            assertSame(cellByIndex(view, 3), view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            fireKey(view, KeyCode.RIGHT, false, false);
            pump(root);
            assertSame(cellByIndex(view, 4), view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

            assertEquals(200, view.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
            assertSame(cellByIndex(view, 2), view.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 2));
            assertNull(view.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 190),
                    "an item outside the window has no cell");

            view.getSelectionModel().selectIndices(2, 190);
            List<?> selected = (List<?>) view.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS);
            assertEquals(Set.of(cellByIndex(view, 2), cellByIndex(view, 4)), new HashSet<>(selected),
                    "the selected items with a realized cell");
        });
    }

    /**
     * Verifies an empty view reports its placeholder as the focus item, as ListView does.
     */
    @Test
    public void emptyViewReportsThePlaceholderAsTheFocusItem() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>();
            Region placeholder = new Region();
            view.setPlaceholder(placeholder);
            pump(host(view, 400, 300));
            assertSame(placeholder, view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            assertEquals(0, view.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
        });
    }

    // ==================== Sticky section header ====================

    @Test
    public void stickySectionHeaderDefaultsOn() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            assertTrue(view.isStickySectionHeader(), "sticky is on by default, like the whole view family");
            boolean hasMeta = RXTileView.getClassCssMetaData().stream()
                    .anyMatch(m -> "-rx-sticky-section-header".equals(m.getProperty()));
            assertTrue(hasMeta, "the sticky property is exposed to CSS");
        });
    }

    @Test
    public void stickyDisabledAddsNoNode() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(false);
            pump(host(view, 400, 600));
            assertNull(view.lookup(".rx-tile-section-header-cell.sticky"),
                    "while disabled the sticky adds no node");
        });
    }

    @Test
    public void stickyEnabledRendersTopSectionHeader() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(true);
            pump(host(view, 400, 600));
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertNotNull(sticky, "enabling sticky realizes one pinned header");
            assertTrue(sticky.isVisible());
            assertNotNull(sticky.getItem());
            assertEquals("a", sticky.getItem().key(), "sticky shows the top section");
            assertEquals(0.0, sticky.getLayoutY(), 1.0, "it rests at the viewport top");
        });
    }

    @Test
    public void stickySkipsTopSectionInflowHeader() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(true);
            pump(host(view, 400, 600));
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertEquals("a", sticky.getItem().key());
            List<RXTileSectionHeaderCell> inflow = poolHeaders(view);
            assertTrue(inflow.stream().noneMatch(h -> "a".equals(h.getItem().key())),
                    "the top section's in-flow header is suppressed; only the sticky shows it");
            assertTrue(inflow.stream().anyMatch(h -> "b".equals(h.getItem().key())),
                    "other sections still render their in-flow headers");
        });
    }

    @Test
    public void stickyHandoffPushesUpAtBoundary() throws Exception {
        onFx(() -> {
            RXTileView<String> view = stickyGeometry();
            view.setSmoothScrolling(false);
            StackPane root = host(view, 400, 60);
            pump(root);
            Node viewport = view.lookup(".viewport");
            fireWheel(viewport, -30); // scroll down 30px
            pump(root);
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertEquals("s0", sticky.getItem().key(), "top section is still s0 at scrollY=30");
            // s1 header top=40, nextY=10 < stickyH=20 -> pushed up by 10
            assertEquals(-10.0, sticky.getLayoutY(), 1.0, "the arriving header pushes the sticky up");
            assertTrue(isPinned(sticky), "content scrolled under -> :pinned");
        });
    }

    @Test
    public void stickyHandoffSwitchesSection() throws Exception {
        onFx(() -> {
            RXTileView<String> view = stickyGeometry();
            view.setSmoothScrolling(false);
            StackPane root = host(view, 400, 60);
            pump(root);
            Node viewport = view.lookup(".viewport");
            fireWheel(viewport, -40); // scrollY=40 == s1 top
            pump(root);
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertEquals("s1", sticky.getItem().key(), "crossing the boundary hands off to s1");
            assertEquals(0.0, sticky.getLayoutY(), 1.0, "the new sticky rests at the top");
        });
    }

    @Test
    public void stickyPinnedOnlyAfterScroll() throws Exception {
        onFx(() -> {
            RXTileView<String> view = stickyGeometry();
            view.setSmoothScrolling(false);
            StackPane root = host(view, 400, 60);
            pump(root);
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertFalse(isPinned(sticky), "at rest (section top) the sticky is not elevated");
            Node viewport = view.lookup(".viewport");
            fireWheel(viewport, -10); // scrollY=10, content scrolled under s0 header
            pump(root);
            assertTrue(isPinned(sticky), "after scrolling under it, the sticky is :pinned");
        });
    }

    @Test
    public void scrollToItemLandsBelowStickyHeader() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(10, 4); // s0..s9, 4 items each
            view.setMaxColumns(2);
            view.setPrefTileWidth(40);
            view.setPrefTileHeight(20);
            view.setHgap(10);
            view.setVgap(0);
            view.setSectionHeaderHeight(20);
            view.setSectionSpacing(0);
            view.setStickySectionHeader(true);
            StackPane root = host(view, 400, 200);
            pump(root);
            // Item 20 (s5#0) START would land at y=0 under the pinned header without the
            // sticky inset; it must instead land at/just below the sticky's bottom.
            view.scrollTo(20, RXScrollAlignment.START);
            pump(root);
            RXTileCell<?> cell = cellByIndex(view, 20);
            assertNotNull(cell, "the target item is realized");
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertNotNull(sticky);
            double stickyBottom = sticky.getLayoutY() + sticky.getHeight();
            assertTrue(cell.getLayoutY() >= stickyBottom - 0.5,
                    "item top " + cell.getLayoutY() + " must be at/below the sticky bottom " + stickyBottom);
        });
    }

    @Test
    public void stickyEnablingAtRuntimeAddsNode() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(false);
            StackPane root = host(view, 400, 600);
            pump(root);
            assertNull(view.lookup(".rx-tile-section-header-cell.sticky"));
            view.setStickySectionHeader(true);
            pump(root);
            assertNotNull(stickyHeader(view), "enabling at runtime adds the sticky");
        });
    }

    @Test
    public void stickyDisablingRemovesNode() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(true);
            StackPane root = host(view, 400, 600);
            pump(root);
            assertNotNull(stickyHeader(view));
            view.setStickySectionHeader(false);
            pump(root);
            assertNull(view.lookup(".rx-tile-section-header-cell.sticky"),
                    "disabling removes the sticky node entirely");
        });
    }

    @Test
    public void stickyFactoryChangeReplacesStickyNode() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(true);
            StackPane root = host(view, 400, 600);
            pump(root);
            RXTileSectionHeaderCell before = stickyHeader(view);
            assertNotNull(before);
            view.setSectionHeaderFactory(v -> new RXTileSectionHeaderCell());
            pump(root);
            RXTileSectionHeaderCell after = stickyHeader(view);
            assertNotNull(after);
            assertNotSame(before, after, "a header-factory change recreates the sticky");
            assertTrue(after.getStyleClass().contains("sticky"));
        });
    }

    @Test
    public void stickyRendersAboveMarqueeBelowScrollBar() throws Exception {
        onFx(() -> {
            RXTileView<String> view = stickyGeometry(); // scrollable, grouped, sticky on
            StackPane root = host(view, 400, 60);
            pump(root);
            Node viewport = view.lookup(".viewport");
            Node sticky = stickyHeader(view);
            Node marquee = selectionRectangle(view);
            Node vbar = view.lookup(".scroll-bar");
            List<Node> children = ((Parent) viewport).getChildrenUnmodifiable();
            assertTrue(children.indexOf(marquee) < children.indexOf(sticky),
                    "the sticky renders above the marquee overlay");
            assertTrue(children.indexOf(sticky) < children.indexOf(vbar),
                    "the scroll bar renders above the sticky");
        });
    }

    @Test
    public void stickyParkedWhenHeadersHidden() throws Exception {
        onFx(() -> {
            RXTileView<String> view = grouped4();
            view.setStickySectionHeader(true);
            view.setSectionHeadersVisible(false);
            pump(host(view, 400, 600));
            Node node = view.lookup(".rx-tile-section-header-cell.sticky");
            assertNotNull(node, "enabled -> node exists");
            assertFalse(node.isVisible(), "headers hidden -> sticky parked (not shown)");
        });
    }

    @Test
    public void stickyParkedWhenFlat() throws Exception {
        onFx(() -> {
            RXTileView<String> view = new RXTileView<>(items(20));
            view.setStickySectionHeader(true); // no sectionKeyFactory -> flat
            pump(host(view, 400, 300));
            Node node = view.lookup(".rx-tile-section-header-cell.sticky");
            assertNotNull(node);
            assertFalse(node.isVisible(), "flat view -> sticky parked");
        });
    }

    @Test
    public void stickyShowsForSingleSection() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(1, 40);
            view.setMaxColumns(2);
            view.setPrefTileHeight(20);
            view.setVgap(0);
            view.setSectionHeaderHeight(20);
            view.setStickySectionHeader(true);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 400, 100);
            pump(root);
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertNotNull(sticky);
            assertEquals("s0", sticky.getItem().key());
            Node viewport = view.lookup(".viewport");
            fireWheel(viewport, -60);
            pump(root);
            assertEquals("s0", sticky.getItem().key(), "a single long section stays pinned");
            assertTrue(isPinned(sticky));
        });
    }

    @Test
    public void togglingStickyMidGlideSnapsReorder() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(3, 12);
            view.setMaxColumns(4);
            view.setPrefTileWidth(80);
            view.setPrefTileHeight(40);
            view.setAnimated(true);
            StackPane root = host(view, 700, 400);
            pump(root);
            view.setMaxColumns(6); // column change -> reorder glide in flight
            pump(root);
            assertTrue(anyCellTranslated(view, 36), "setup: a reorder glide is in flight");
            view.setStickySectionHeader(false); // default is on; either direction snaps
            pump(root);
            assertFalse(anyCellTranslated(view, 36),
                    "toggling sticky snaps any in-flight glide (like recreateHeaders / dispose)");
        });
    }

    @Test
    public void replacedSkinTakesItsNodesAlong() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(50);
            StackPane root = host(view, 400, 300);
            pump(root);
            // Another skin class: JavaFX ignores setSkin with a skin of the same class.
            view.setSkin(new RXTileViewSkin<>(view) {
            });
            pump(root);
            assertEquals(2, view.getChildrenUnmodifiable().size(), "only the new viewport and placeholder");
            assertEquals(1, view.lookupAll(".viewport").size());
        });
    }

    // ==================== Heights as planned ====================

    /**
     * Verifies section headers are as high as the row plan has them, for a height JavaFX 17
     * moves a device pixel further when it is snapped twice: at 1.75, 128.5 snaps to 225
     * device pixels and 225 to 226. The viewport snapped the planned height again, and a
     * header lay a device pixel over the first row of its section. The sticky header keeps
     * the planned height too, and a row scrolled to the top lands right below it.
     */
    @Test
    public void plannedHeaderHeightIsNotSnappedAgain() throws Exception {
        onFx(() -> {
            for (boolean sticky : new boolean[] {false, true}) {
                RXTileView<String> view = manySections(4, 12);
                view.setSectionHeaderHeight(128.5);
                view.setPrefTileHeight(40.0);
                view.setVgap(0.0);
                view.setSectionSpacing(0.0);
                view.setStickySectionHeader(sticky);
                StackPane root = new StackPane(view);
                Stage stage = new Stage();
                stage.setScene(new Scene(root, 520, 700));
                stage.setRenderScaleX(1.75);
                stage.setRenderScaleY(1.75);
                root.resize(520, 700);
                pump(root);
                if (!sticky) {
                    RXTileSectionHeaderCell header = headerByKey(view, "s0");
                    assertEquals(225.0, header.getHeight() * 1.75, 1e-6, "the height of the header in device pixels");
                    assertEquals(yInViewport(header) + header.getHeight(), yInViewport(cellByIndex(view, 0)), 1e-9,
                            "the first row starts where the header ends");
                } else {
                    view.scrollTo(12, RXScrollAlignment.START);
                    pump(root);
                    RXTileSectionHeaderCell pinned = stickyHeader(view);
                    assertEquals(225.0, pinned.getHeight() * 1.75, 1e-6, "the height of the sticky header");
                    assertEquals(yInViewport(pinned) + pinned.getHeight(), yInViewport(cellByIndex(view, 12)), 1e-9,
                            "the row scrolled to starts where the sticky header ends");
                }
            }
        });
    }

    // The node's top in the viewport, through the layers between them.
    private static double yInViewport(Node node) {
        double y = 0.0;
        for (Node n = node; !n.getStyleClass().contains("viewport"); n = n.getParent()) {
            y += n.getLayoutY() + n.getTranslateY();
        }
        return y;
    }

    @Test
    public void cellFactoryChangeEmptiesDiscardedCells() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tiles(40);
            StackPane root = host(view, 300, 200);
            pump(root);
            List<RXTileCell<?>> discarded = new ArrayList<>();
            for (Node node : view.lookupAll(".rx-tile-cell")) {
                if (node instanceof RXTileCell<?> cell && !cell.isEmpty()) {
                    discarded.add(cell);
                }
            }
            assertFalse(discarded.isEmpty());

            view.setCellFactory(v -> new RXTileCell<>());
            pump(root);

            for (RXTileCell<?> cell : discarded) {
                assertEquals(-1, cell.getIndex(), "discarded cell is parked");
                assertTrue(cell.isEmpty(), "discarded cell received the empty update");
            }
        });
    }

    @Test
    public void sectionHeaderFactoryChangeEmptiesDiscardedHeaders() throws Exception {
        onFx(() -> {
            RXTileView<String> view = manySections(6, 8);
            StackPane root = host(view, 300, 200);
            pump(root);
            view.scrollTo(10);
            pump(root);
            List<RXTileSectionHeaderCell> discarded = new ArrayList<>(headers(view));
            RXTileSectionHeaderCell sticky = stickyHeader(view);
            assertNotNull(sticky);
            assertNotNull(sticky.getItem(), "sticky header shows a section");

            view.setSectionHeaderFactory(v -> new RXTileSectionHeaderCell());
            pump(root);

            for (RXTileSectionHeaderCell header : discarded) {
                assertNull(header.getItem(), "discarded header received the empty update");
            }
        });
    }

    // ==================== Helpers ====================

    private static RXTileView<String> stickyGeometry() {
        RXTileView<String> view = manySections(3, 2);
        view.setMaxColumns(2);
        view.setPrefTileWidth(40);
        view.setPrefTileHeight(20);
        view.setHgap(10);
        view.setVgap(0);
        view.setSectionHeaderHeight(20);
        view.setSectionSpacing(0);
        view.setStickySectionHeader(true);
        return view;
    }

    private static RXTileSectionHeaderCell stickyHeader(RXTileView<?> view) {
        Node node = view.lookup(".rx-tile-section-header-cell.sticky");
        return node instanceof RXTileSectionHeaderCell sticky ? sticky : null;
    }

    private static List<RXTileSectionHeaderCell> poolHeaders(RXTileView<?> view) {
        List<RXTileSectionHeaderCell> result = new ArrayList<>();
        for (Node node : view.lookupAll(".rx-tile-section-header-cell")) {
            if (node instanceof RXTileSectionHeaderCell header && !header.isEmpty()
                    && !header.getStyleClass().contains("sticky")) {
                result.add(header);
            }
        }
        return result;
    }

    private static boolean isPinned(RXTileSectionHeaderCell sticky) {
        return sticky != null && sticky.getPseudoClassStates().stream()
                .anyMatch(pc -> pc.getPseudoClassName().equals("pinned"));
    }

    private static boolean anyCellTranslated(RXTileView<?> view, int itemCount) {
        for (int i = 0; i < itemCount; i++) {
            RXTileCell<?> cell = cellByIndex(view, i);
            if (cell != null && (Math.abs(cell.getTranslateX()) > 0.5 || Math.abs(cell.getTranslateY()) > 0.5)) {
                return true;
            }
        }
        return false;
    }

    private static ObservableList<String> items(int count) {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add("Item " + i);
        }
        return items;
    }

    private static RXTileView<String> tiles(int count) {
        return new RXTileView<>(items(count));
    }

    private static RXTileView<String> grouped4() {
        RXTileView<String> view = new RXTileView<>(
                FXCollections.observableArrayList("a1", "a2", "b1", "b2"));
        view.setMaxColumns(2);
        view.setSectionKeyFactory(s -> s.substring(0, 1));
        return view;
    }

    private static RXTileView<String> manySections(int sectionCount, int perSection) {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (int s = 0; s < sectionCount; s++) {
            for (int i = 0; i < perSection; i++) {
                items.add("s" + s + "#" + i);
            }
        }
        RXTileView<String> view = new RXTileView<>(items);
        view.setSectionKeyFactory(item -> item.substring(0, item.indexOf('#')));
        return view;
    }

    private static RXTileView<String> unevenSectionsForPreferredColumn() {
        ObservableList<String> items = FXCollections.observableArrayList(
                "g0#492", "g0#493", "g0#494", "g0#495", "g0#496", "g0#497", "g0#498", "g0#499",
                "g1#500", "g1#501", "g1#502", "g1#503", "g1#504", "g1#505");
        RXTileView<String> view = new RXTileView<>(items);
        view.setPrefTileWidth(40);
        view.setHgap(0);
        view.setSectionKeyFactory(item -> item.substring(0, item.indexOf('#')));
        return view;
    }

    private static RXTileView<String> shortThenWideSectionsForPreferredColumn() {
        ObservableList<String> items = FXCollections.observableArrayList(
                "g0#a0", "g0#a1",
                "g1#b0", "g1#b1", "g1#b2", "g1#b3", "g1#b4", "g1#b5");
        RXTileView<String> view = new RXTileView<>(items);
        view.setPrefTileWidth(40);
        view.setHgap(0);
        view.setSectionKeyFactory(item -> item.substring(0, item.indexOf('#')));
        return view;
    }

    private static List<RXTileSectionHeaderCell> headers(RXTileView<?> view) {
        List<RXTileSectionHeaderCell> result = new ArrayList<>();
        for (Node node : view.lookupAll(".rx-tile-section-header-cell")) {
            if (node instanceof RXTileSectionHeaderCell header && !header.isEmpty()) {
                result.add(header);
            }
        }
        return result;
    }

    private static RXTileSectionHeaderCell headerByKey(RXTileView<?> view, Object key) {
        return headers(view).stream()
                .filter(header -> header.getItem() != null && key.equals(header.getItem().key()))
                .findFirst()
                .orElse(null);
    }

    private static StackPane host(RXTileView<?> view, double w, double h) {
        StackPane root = new StackPane(view);
        new Scene(root, w, h);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    private static void fireWheel(Node target, double deltaY) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0, 0, 0, 0, false, false, false, false, false, false,
                0, deltaY, 0, deltaY,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0,
                0, new PickResult(target, 0, 0));
        target.fireEvent(event);
    }

    private static void fireMouse(Node target, EventType<MouseEvent> type, double x, double y,
                                  boolean primaryDown) {
        target.fireEvent(new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1,
                false, false, false, false,
                primaryDown, false, false, false, false, false,
                new PickResult(target, x, y)));
    }

    private static RXTileCell<?> cellByIndex(RXTileView<?> view, int index) {
        for (Node node : view.lookupAll(".rx-tile-cell")) {
            if (node instanceof RXTileCell<?> cell && cell.getIndex() == index && !cell.isEmpty()) {
                return cell;
            }
        }
        return null;
    }

    private static Color cellFill(RXTileCell<?> cell) {
        return (Color) cell.getBackground().getFills().get(0).getFill();
    }

    private static List<RXTileCell<?>> rowCells(RXTileView<?> view, int row) {
        List<RXTileCell<?>> cells = new ArrayList<>();
        for (Node node : view.lookupAll(".rx-tile-cell")) {
            if (node instanceof RXTileCell<?> cell && !cell.isEmpty() && cell.getRowIndex() == row) {
                cells.add(cell);
            }
        }
        cells.sort(Comparator.comparingInt((RXTileCell<?> cell) -> cell.getColumnIndex()));
        return cells;
    }

    private static double firstCellX(RXTileView<?> view) {
        return rowCells(view, 0).get(0).getLayoutX();
    }

    private static double firstGap(RXTileView<?> view) {
        List<RXTileCell<?>> cells = rowCells(view, 0);
        RXTileCell<?> first = cells.get(0);
        RXTileCell<?> second = cells.get(1);
        return second.getLayoutX() - (first.getLayoutX() + first.getWidth());
    }

    // shortcut maps to both control and meta so isShortcutDown() is true on any platform.
    private static void fireKey(Node target, KeyCode code, boolean shift, boolean shortcut) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut, false, shortcut));
    }

    private static void fireMousePressed(Node target, boolean shift, boolean shortcut) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                shift, shortcut, false, shortcut, true, false, false, false, false, true,
                new PickResult(target, 0, 0)));
    }

    private static void fireSecondaryPress(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.SECONDARY, 1,
                false, false, false, false, false, false, true, false, true, true,
                new PickResult(target, 0, 0)));
    }

    private static void fireDoubleClick(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 0, 0)));
    }

    private static Node selectionRectangle(RXTileView<?> view) {
        Node rectangle = view.lookup(".selection-rectangle");
        assertNotNull(rectangle);
        return rectangle;
    }

    private static boolean isSelected(RXTileCell<?> cell) {
        return cell != null && cell.getPseudoClassStates().stream()
                .anyMatch(pc -> pc.getPseudoClassName().equals("selected"));
    }

    private static boolean hasFocusRing(RXTileCell<?> cell) {
        return cell != null && cell.getPseudoClassStates().stream()
                .anyMatch(pc -> pc.getPseudoClassName().equals("focused"));
    }

    private static void onFx(Runnable body) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception exception) {
            throw exception;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }

    private static void waitForFx(double millis) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            PauseTransition pause = new PauseTransition(Duration.millis(millis));
            pause.setOnFinished(event -> latch.countDown());
            pause.play();
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX delay did not complete");
        }
    }
}
