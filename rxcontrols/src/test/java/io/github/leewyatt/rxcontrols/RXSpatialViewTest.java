package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Bay;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.BayCell;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Log;
import io.github.leewyatt.rxcontrols.skins.RXSpatialViewSkin;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cell;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cells;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.content;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.expectedIds;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.floor;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.ids;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.laidOut;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.layout;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.mouse;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.view;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests what a spatial view loads, where it puts it and how the visible area is moved. */
class RXSpatialViewTest {

    private static final double BUFFER = 200;

    @BeforeAll
    static void start() throws InterruptedException {
        SpatialViewTestSupport.collectErrors();
    }

    @AfterEach
    void noListenerFailed() throws InterruptedException {
        SpatialViewTestSupport.assertNoErrors();
    }

    @AfterAll
    static void stop() throws InterruptedException {
        SpatialViewTestSupport.stopCollecting();
    }

    private static void assertLoaded(RXSpatialView<Bay> view) {
        assertArrayEquals(expectedIds(view, BUFFER), ids(view), "loaded, in the order of the list");
        int[] visible = cells(view).stream().filter(Node::isVisible).mapToInt(cell -> cell.getItem().id).toArray();
        assertArrayEquals(expectedIds(view, 0), visible, "visible");
        Rectangle2D v = view.getVisibleBounds();
        for (RXSpatialCell<Bay> cell : cells(view)) {
            Point2D at = cell.localToScene(0, 0);
            assertEquals(cell.getItem().bounds.getMinX() - v.getMinX(), at.getX(), 1.01, "x of " + cell.getItem());
            assertEquals(cell.getItem().bounds.getMinY() - v.getMinY(), at.getY(), 1.01, "y of " + cell.getItem());
        }
    }

    private static void assertView(double x, double y, RXSpatialView<?> view) {
        assertEquals(new Rectangle2D(x, y, view.getWidth(), view.getHeight()), view.getVisibleBounds());
    }

    // ==================== Defaults ====================

    @Test
    void defaults() throws Exception {
        runFx(() -> {
            RXSpatialView<String> view = new RXSpatialView<>();
            assertEquals(List.of("rx-spatial-view"), view.getStyleClass());
            assertEquals(AccessibleRole.LIST_VIEW, view.getAccessibleRole());
            assertTrue(view.isFocusTraversable());
            assertTrue(view.getItems().isEmpty());
            assertNull(view.getItemBoundsFactory());
            assertNull(view.getItemKeyFactory());
            assertNull(view.getCellFactory());
            assertNull(view.getWorldBounds());
            assertNull(view.getPlaceholder());
            assertEquals(Rectangle2D.EMPTY, view.getVisibleBounds());
            RXSpatialCell<String> cell = new RXSpatialCell<>();
            assertEquals(List.of("indexed-cell", "rx-spatial-cell"), cell.getStyleClass());
            assertFalse(cell.isFocusTraversable());
            assertNull(cell.getSpatialView());
        });
    }

    @Test
    void theSizeDoesNotDependOnTheWorld() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), new Log()));
            view.setStyle(null);
            view.setPadding(new Insets(1, 2, 3, 4));
            layout(view);
            assertEquals(6, view.minWidth(-1));
            assertEquals(4, view.minHeight(-1));
            assertEquals(406, view.prefWidth(-1));
            assertEquals(304, view.prefHeight(-1));
            assertEquals(Double.MAX_VALUE, view.maxWidth(-1));
            assertEquals(new Rectangle2D(0, 0, 1194, 796), view.getVisibleBounds());
            assertEquals(new Point2D(4, 1), cell(view, 0).localToScene(0, 0));
        });
    }

    @Test
    void aViewWithoutCellFactoryShowsTheText() throws Exception {
        runFx(() -> {
            RXSpatialView<String> view = new RXSpatialView<>(FXCollections.observableArrayList("one", null, "two"));
            view.setItemBoundsFactory(item -> new Rectangle2D(0, item.equals("one") ? 0 : 100, 80, 40));
            laidOut(view);
            assertEquals(List.of("one", "two"), cells(view).stream().map(RXSpatialCell::getText).toList());
            assertEquals(List.of(0, 2), cells(view).stream().map(RXSpatialCell::getIndex).toList());
            assertSame(view, cells(view).get(0).getSpatialView());
        });
    }

    // ==================== What is loaded ====================

    /** The pseudo random items of the measurements, so that the numbers can be compared. */
    private static ObservableList<Bay> scattered() {
        long[] state = {91226};
        List<Bay> bays = new ArrayList<>();
        for (int i = 0; i < 100_000; i++) {
            int w = 60 + next(state, 161);
            int h = 40 + next(state, 101);
            int x = next(state, 60001 - w);
            int y = next(state, 40001 - h);
            bays.add(new Bay(i, new Rectangle2D(x, y, w, h), "ready"));
        }
        return FXCollections.observableArrayList(bays);
    }

    private static int next(long[] state, int n) {
        state[0] = (1664525L * state[0] + 1013904223L) & 0xFFFFFFFFL;
        return (int) (state[0] * n >>> 32);
    }

    @Test
    void aStepReleasesBeforeItBinds() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = view(scattered(), log);
            view.setWorldBounds(new Rectangle2D(0, 0, 60000, 40000));
            view.centerOn(new Point2D(30600, 20400));
            laidOut(view);
            assertView(30000, 20000, view);
            assertEquals(90, cells(view).size());
            assertEquals(90, log.created);
            log.reset();
            view.scrollBy(320, 200);
            layout(view);
            assertView(30320, 20200, view);
            assertEquals(101, cells(view).size());
            assertEquals(21, log.cleared);
            assertEquals(32, log.bound);
            assertEquals(11, log.created);
            assertLoaded(view);
        });
    }

    @Test
    void aRandomWalkNeverMissesAnItem() throws Exception {
        runFx(() -> {
            Log log = new Log();
            AtomicInteger reads = new AtomicInteger();
            RXSpatialView<Bay> view = view(scattered(), log);
            view.setItemBoundsFactory(bay -> {
                reads.incrementAndGet();
                return bay.bounds;
            });
            laidOut(view);
            assertEquals(100_000, reads.get());
            Random random = new Random(7);
            double x = 20000;
            double y = 15000;
            for (int i = 0; i < 120; i++) {
                // Flicks, reversals and now and then a jump far beyond the buffer.
                double reach = i % 20 == 19 ? 9000 : 700;
                x = Math.max(600, Math.min(59400, x + (random.nextDouble() - 0.5) * 2 * reach));
                y = Math.max(400, Math.min(39600, y + (random.nextDouble() - 0.5) * 2 * reach));
                view.centerOn(new Point2D(x, y));
                layout(view);
                assertLoaded(view);
            }
            assertEquals(100_000, reads.get(), "moving the view reads no rectangle");
            assertTrue(content(view).getChildren().size() <= 2 * cells(view).size() + 32, "idle cells are limited");
        });
    }

    @Test
    void movingBackAndForthCreatesNoCells() throws Exception {
        runFx(() -> {
            Log log = new Log();
            AtomicInteger keys = new AtomicInteger();
            RXSpatialView<Bay> view = view(floor(100, 100), log);
            view.setItemKeyFactory(bay -> {
                keys.incrementAndGet();
                return bay.id;
            });
            laidOut(view);
            view.centerOn(new Point2D(6000, 6000));
            layout(view);
            view.centerOn(new Point2D(9000, 9000));
            layout(view);
            log.reset();
            for (int i = 0; i < 40; i++) {
                view.scrollBy(i % 2 == 0 ? 700 : -700, i % 4 < 2 ? 500 : -500);
                layout(view);
            }
            assertEquals(0, log.created);
            assertTrue(log.bound > 0);
            assertEquals(0, keys.get());
        });
    }

    @Test
    void theIdleCellsOfADenseAreaAreDropped() throws Exception {
        runFx(() -> {
            List<Bay> bays = new ArrayList<>();
            for (int i = 0; i < 1500; i++) {
                bays.add(new Bay(i, new Rectangle2D(i % 50 * 20, i / 50 * 20, 16, 16), ""));
            }
            for (int i = 0; i < 40; i++) {
                bays.add(new Bay(1500 + i, new Rectangle2D(5000 + i % 8 * 100, 5000 + i / 8 * 100, 80, 80), ""));
            }
            RXSpatialView<Bay> view = laidOut(view(FXCollections.observableArrayList(bays), new Log()));
            assertEquals(1500, cells(view).size());
            view.scrollTo(1520, RXScrollAlignment.CENTER);
            layout(view);
            assertEquals(40, cells(view).size());
            assertEquals(80, content(view).getChildren().size());
        });
    }

    @Test
    void itemsWithoutAUsableRectangleAreNotShown() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(4, 1);
            bays.get(0).bounds = null;
            bays.get(1).bounds = new Rectangle2D(Double.NaN, 0, 10, 10);
            bays.get(2).bounds = new Rectangle2D(300, 0, 0, 100);
            bays.add(null);
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            assertArrayEquals(new int[] {3}, ids(view));
            view.scrollTo(0, RXScrollAlignment.START);
            Rectangle2D before = view.getVisibleBounds();
            layout(view);
            assertEquals(before, view.getVisibleBounds(), "an item without a position is no target");
            bays.get(0).bounds = new Rectangle2D(0, 0, 200, 144);
            view.refresh(bays.get(0));
            layout(view);
            assertArrayEquals(new int[] {0, 3}, ids(view));
            view.setItemBoundsFactory(null);
            layout(view);
            assertEquals(0, cells(view).size());
            view.setItems(null);
            layout(view);
            assertEquals(0, cells(view).size());
        });
    }

    @Test
    void laterItemsAreAboveEarlierOnes() throws Exception {
        runFx(() -> {
            Bay low = new Bay(1, new Rectangle2D(0, 0, 200, 200), "");
            Bay high = new Bay(2, new Rectangle2D(50, 50, 200, 200), "");
            ObservableList<Bay> bays = FXCollections.observableArrayList(low, high);
            Log log = new Log();
            RXSpatialView<Bay> view = laidOut(view(bays, log));
            assertEquals(high, picked(view));
            layout(view);
            log.reset();
            bays.sort(Comparator.comparingInt(bay -> -bay.id));
            layout(view);
            assertEquals(low, picked(view));
            assertEquals(0, log.bound, "only the order changed");
            assertEquals(List.of(0, 1), cells(view).stream().map(RXSpatialCell::getIndex).toList());
        });
    }

    /** Presses the mouse where the two cards overlap and returns the item that is hit. */
    private static Bay picked(RXSpatialView<Bay> view) {
        Bay[] hit = new Bay[1];
        EventHandler<MouseEvent> handler = event -> {
            Node node = event.getPickResult().getIntersectedNode();
            while (!(node instanceof BayCell)) {
                node = node.getParent();
            }
            hit[0] = ((BayCell) node).getItem();
        };
        view.addEventFilter(MouseEvent.MOUSE_PRESSED, handler);
        mouse(cell(view, 1), MouseEvent.MOUSE_PRESSED, 190, 190);
        mouse(cell(view, 1), MouseEvent.MOUSE_RELEASED, 190, 190);
        view.removeEventFilter(MouseEvent.MOUSE_PRESSED, handler);
        return hit[0];
    }

    // ==================== Position ====================

    @Test
    void aSmallWorldIsCentered() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(1, 1), new Log()));
            assertView(-500, -328, view);
            view.scrollBy(300, 300);
            view.scrollTo(0, RXScrollAlignment.START);
            layout(view);
            assertView(-500, -328, view);
            assertEquals(new Point2D(500, 328), cell(view, 0).localToScene(0, 0));
        });
    }

    @Test
    void theViewStartsInTheTopLeftCornerOfTheWorld() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> withMargin = view(floor(100, 100), new Log());
            withMargin.setWorldBounds(new Rectangle2D(-30, -20, 9000, 9000));
            assertView(-30, -20, laidOut(withMargin));

            // The items arrive after the first layout, and start left of and above the origin.
            RXSpatialView<Bay> filledLater = laidOut(view(FXCollections.observableArrayList(), new Log()));
            assertView(0, 0, filledLater);
            filledLater.setItemBoundsFactory(bay -> new Rectangle2D(bay.id * 100 - 5000, bay.id * 100 - 3000, 80, 80));
            filledLater.getItems().setAll(floor(100, 1));
            layout(filledLater);
            assertView(-5000, -3000, filledLater);

            // From then on the position stays, also while there are no items.
            filledLater.scrollBy(700, 400);
            layout(filledLater);
            filledLater.getItems().clear();
            layout(filledLater);
            assertView(-4300, -2600, filledLater);
            filledLater.getItems().setAll(floor(100, 1));
            layout(filledLater);
            assertView(-4300, -2600, filledLater);
        });
    }

    @Test
    void theViewStaysInsideTheWorld() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), new Log()));
            view.setWorldBounds(new Rectangle2D(-1000, -500, 4000, 3000));
            view.scrollBy(-9000, -9000);
            layout(view);
            assertView(-1000, -500, view);
            view.scrollBy(9000, 9000);
            layout(view);
            assertView(1800, 1700, view);
            assertTrue(ids(view).length > 0);
            view.setWorldBounds(new Rectangle2D(Double.NaN, 0, 1, 1));
            view.scrollBy(99999, 99999);
            layout(view);
            assertView(99 * 240 + 200 - 1200, 99 * 184 + 144 - 800, view);
        });
    }

    @Test
    void itemsOutsideTheWorldBoundsAreShown() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(floor(3, 1), new Log());
            view.setWorldBounds(new Rectangle2D(0, 0, 200, 144));
            laidOut(view);
            assertView(-500, -328, view);
            assertArrayEquals(new int[] {0, 1, 2}, ids(view));
            assertTrue(cell(view, 2).isVisible());
        });
    }

    @Test
    void scrollToAlignsBothAxes() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), new Log()));
            int target = 50 * 100 + 40;
            double x = 40 * 240;
            double y = 50 * 184;
            view.scrollTo(target, RXScrollAlignment.START);
            layout(view);
            assertView(x, y, view);
            view.scrollTo(target, RXScrollAlignment.END);
            layout(view);
            assertView(x + 200 - 1200, y + 144 - 800, view);
            view.scrollTo(target, RXScrollAlignment.CENTER);
            layout(view);
            assertView(x + 100 - 600, y + 72 - 400, view);
            view.scrollTo(target);
            layout(view);
            assertView(x + 100 - 600, y + 72 - 400, view);
            view.scrollBy(-3000, 3000);
            layout(view);
            view.scrollTo(view.getItems().get(target), null);
            layout(view);
            assertView(x + 200 - 1200, y, view);
        });
    }

    @Test
    void nearestLetsALargeItemFillTheView() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(100, 100);
            bays.add(new Bay(77777, new Rectangle2D(5000, 5000, 3000, 2400), ""));
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            int large = bays.size() - 1;
            view.scrollTo(large);
            layout(view);
            assertView(5000, 5000, view);
            view.scrollBy(700, 900);
            layout(view);
            view.scrollTo(large);
            layout(view);
            assertView(5700, 5900, view);
            view.centerOn(new Point2D(12000, 12000));
            layout(view);
            view.scrollTo(large);
            layout(view);
            assertView(8000 - 1200, 7400 - 800, view);
        });
    }

    @Test
    void requestsAddUpUntilTheNextPass() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(floor(100, 100), new Log());
            view.scrollTo(9999);
            view.centerOn(new Point2D(5000, 5000));
            view.scrollBy(10, 20);
            view.scrollBy(1, 2);
            view.scrollBy(Double.NaN, 0);
            view.centerOn(null);
            view.centerOn(new Point2D(Double.NaN, 0));
            view.scrollTo(-1);
            view.scrollTo(new Bay(5, null, ""));
            laidOut(view);
            assertView(4411, 4622, view);
            view.scrollTo(10_000);
            layout(view);
            assertView(4411, 4622, view);
        });
    }

    @Test
    void aViewWithoutSizeKeepsTheRequest() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), new Log()));
            view.resize(0, 800);
            view.centerOn(new Point2D(5000, 5000));
            layout(view);
            assertEquals(Rectangle2D.EMPTY, view.getVisibleBounds());
            assertEquals(0, cells(view).size());
            view.resize(1200, 800);
            layout(view);
            assertView(4400, 4600, view);
            assertLoaded(view);
        });
    }

    @Test
    void aPointCanBeCenteredBeforeThereAreItems() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(FXCollections.observableArrayList(), new Log());
            view.centerOn(new Point2D(5000, 5000));
            laidOut(view);
            layout(view);
            view.getItems().setAll(floor(100, 100));
            layout(view);
            assertView(4400, 4600, view);
            assertLoaded(view);

            view.getItems().clear();
            layout(view);
            view.centerOn(new Point2D(-5000, 0));
            layout(view);
            view.getItems().setAll(floor(100, 100));
            layout(view);
            assertView(0, 0, view);
        });
    }

    @Test
    void resizingKeepsTheTopLeftCorner() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), new Log()));
            view.centerOn(new Point2D(5000, 5000));
            layout(view);
            view.resize(1500, 600);
            layout(view);
            assertView(4400, 4600, view);
            assertLoaded(view);
        });
    }

    private static void locate(Consumer<ObservableList<Bay>> change, int id) {
        ObservableList<Bay> bays = floor(40, 40);
        RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
        change.accept(bays);
        Bay target = bays.stream().filter(bay -> bay.id == id).findFirst().orElseThrow();
        view.scrollTo(target, RXScrollAlignment.CENTER);
        layout(view);
        assertView(target.bounds.getMinX() + 100 - 600, target.bounds.getMinY() + 72 - 400, view);
        assertLoaded(view);
    }

    @Test
    void aListChangedJustBeforeIsLocatedRight() throws Exception {
        runFx(() -> {
            Rectangle2D far = new Rectangle2D(5000, 4000, 200, 144);
            locate(bays -> bays.add(new Bay(77777, far, "")), 77777);
            locate(bays -> {
                bays.add(new Bay(77777, new Rectangle2D(0, 0, 200, 144), ""));
                bays.set(bays.size() - 1, new Bay(77778, far, ""));
            }, 77778);
            locate(bays -> {
                bays.add(new Bay(77777, far, ""));
                bays.remove(0);
            }, 77777);
            locate(bays -> {
                bays.add(new Bay(77777, far, ""));
                FXCollections.reverse(bays);
            }, 77777);
        });
    }

    @Test
    void removingManyItemsReadsTheRectanglesOnce() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = scattered();
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            AtomicInteger reads = new AtomicInteger();
            view.setItemBoundsFactory(bay -> {
                reads.incrementAndGet();
                return bay.bounds;
            });
            layout(view);
            reads.set(0);
            bays.removeIf(bay -> bay.id % 20 == 0);
            assertEquals(0, reads.get());
            layout(view);
            assertEquals(95_000, reads.get());
            assertLoaded(view);
            reads.set(0);
            bays.set(7, bays.get(7).with("moved"));
            bays.set(9, bays.get(9).with("moved"));
            layout(view);
            assertEquals(2, reads.get());
        });
    }

    @Test
    void farCoordinatesKeepTheirPrecision() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(100, 100);
            double far = 1e9;
            for (Bay bay : bays) {
                bay.bounds = new Rectangle2D(bay.bounds.getMinX() + far, bay.bounds.getMinY() + far, 200, 144);
            }
            bays.add(new Bay(77777, new Rectangle2D(0, 0, 10, 10), ""));
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            view.scrollTo(5050, RXScrollAlignment.START);
            layout(view);
            assertEquals(new Point2D(0, 0), cell(view, 5050).localToScene(0, 0));
            assertEquals(new Point2D(240, 0), cell(view, 5051).localToScene(0, 0));
            assertLoaded(view);
        });
    }

    // ==================== Refresh ====================

    @Test
    void refreshFindsMovedAndChangedItems() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(100, 100);
            Log log = new Log();
            RXSpatialView<Bay> view = laidOut(view(bays, log));
            log.reset();
            Bay outside = bays.get(9999);
            outside.bounds = new Rectangle2D(300, 300, 260, 90);
            view.refresh(outside);
            Bay inside = bays.get(0);
            BayCell cell = cell(view, 0);
            inside.state = "alarm";
            view.refresh(inside);
            view.refresh(inside);
            view.refresh(new Bay(1, null, "not in the list"));
            view.refresh(null);
            assertEquals(0, log.bound);
            layout(view);
            assertEquals(2, log.bound);
            assertSame(cell, cell(view, 0));
            assertEquals("#0 alarm", cell.title.getText());
            assertEquals(260, cell(view, 9999).getWidth());
            assertLoaded(view);
            outside.bounds = new Rectangle2D(9000, 9000, 260, 90);
            view.refresh(outside);
            layout(view);
            assertNull(cell(view, 9999));
            log.reset();
            bays.forEach(bay -> bay.bounds = new Rectangle2D(bay.bounds.getMinX() + 10, bay.bounds.getMinY(), 200, 144));
            view.refresh();
            view.refresh(inside);
            layout(view);
            assertLoaded(view);
            assertEquals(cells(view).size(), log.bound);
        });
    }

    @Test
    void anItemInTheListTwiceIsRefreshedTwice() throws Exception {
        runFx(() -> {
            Bay bay = new Bay(1, new Rectangle2D(0, 0, 100, 100), "");
            RXSpatialView<Bay> view = laidOut(view(FXCollections.observableArrayList(bay, bay), new Log()));
            assertEquals(2, cells(view).size());
            bay.bounds = new Rectangle2D(0, 0, 50, 50);
            view.refresh(bay);
            layout(view);
            assertEquals(List.of(50.0, 50.0), cells(view).stream().map(RXSpatialCell::getWidth).toList());
        });
    }

    @Test
    void anExtractorReportsAnUpdateOfTheItem() throws Exception {
        runFx(() -> {
            ObservableList<Label> labels = FXCollections.observableArrayList(
                    label -> new Observable[] {label.textProperty()});
            labels.addAll(new Label("a"), new Label("b"));
            RXSpatialView<Label> view = new RXSpatialView<>(labels);
            view.setItemBoundsFactory(label -> new Rectangle2D(label.getText().length() * 100, 0, 50, 50));
            laidOut(view);
            RXSpatialCell<Label> cell = cells(view).get(0);
            labels.get(0).setText("aaa");
            layout(view);
            assertSame(cell, cells(view).get(0));
            assertEquals(200, cells(view).get(0).localToScene(0, 0).getX() - cells(view).get(1).localToScene(0, 0).getX());
        });
    }

    // ==================== Visible bounds ====================

    @Test
    void visibleBoundsAreReportedLastAndOnlyWhenTheyChange() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(floor(100, 100), new Log());
            List<Rectangle2D> reported = new ArrayList<>();
            view.visibleBoundsProperty().addListener((observable, old, bounds) -> {
                reported.add(bounds);
                assertLoaded(view);
            });
            laidOut(view);
            assertEquals(1, reported.size());
            view.refresh();
            view.scrollBy(-10, -10);
            layout(view);
            assertEquals(1, reported.size());
            view.scrollBy(10, 0);
            layout(view);
            assertEquals(new Rectangle2D(10, 0, 1200, 800), reported.get(1));
        });
    }

    @Test
    void requestsFromAVisibleBoundsListenerAreNotLost() throws Exception {
        ObservableList<Bay> bays = floor(100, 100);
        RXSpatialView<Bay> view = onFx(() -> view(bays, new Log()));
        Stage stage = onFx(() -> {
            Stage shown = PulseTestSupport.show(new StackPane(view));
            shown.setWidth(700);
            shown.setHeight(500);
            return shown;
        });
        waitPulses(200);
        runFx(() -> {
            boolean[] done = new boolean[1];
            view.visibleBoundsProperty().addListener((observable, old, bounds) -> {
                if (!done[0]) {
                    done[0] = true;
                    bays.get(9999).bounds = new Rectangle2D(2100, 2100, 50, 50);
                    view.refresh(bays.get(9999));
                    bays.remove(0);
                    view.scrollBy(2000, 2000);
                }
            });
            view.scrollBy(10, 10);
        });
        waitPulses(200);
        runFx(() -> {
            assertEquals(2010, view.getVisibleBounds().getMinX());
            assertNotNull(cell(view, 9999));
            assertLoadedIds(view);
            stage.close();
        });
    }

    private static void assertLoadedIds(RXSpatialView<Bay> view) {
        assertArrayEquals(expectedIds(view, BUFFER), ids(view));
    }

    @Test
    void aStillViewIsNotLaidOut() throws Exception {
        Log log = new Log();
        AtomicInteger layouts = new AtomicInteger();
        RXSpatialView<Bay> view = onFx(() -> new RXSpatialView<>(floor(100, 100)) {
            @Override
            protected void layoutChildren() {
                layouts.incrementAndGet();
                super.layoutChildren();
            }
        });
        Stage stage = onFx(() -> {
            view.setItemBoundsFactory(bay -> bay.bounds);
            view.setCellFactory(v -> new BayCell(log));
            return PulseTestSupport.show(new StackPane(view));
        });
        waitPulses(300);
        runFx(() -> {
            layouts.set(0);
            view.scrollBy(3000, 3000);
        });
        waitPulses(200);
        AtomicInteger pulses = new AtomicInteger();
        AtomicInteger dirty = new AtomicInteger();
        Runnable count = () -> {
            pulses.incrementAndGet();
            if (((Parent) view.lookup(".viewport")).isNeedsLayout() || view.isNeedsLayout()) {
                dirty.incrementAndGet();
            }
        };
        runFx(() -> {
            assertEquals(1, layouts.get(), "one pass for one move");
            layouts.set(0);
            log.reset();
            view.getScene().addPreLayoutPulseListener(count);
            cell(view, ids(view)[5]).title.setText("changed by the cell itself");
        });
        for (int i = 0; i < 5; i++) {
            runFx(Platform::requestNextPulse);
            waitPulses(30);
        }
        runFx(() -> {
            assertTrue(pulses.get() >= 3);
            assertEquals(0, dirty.get());
            assertEquals(0, layouts.get());
            assertEquals(0, log.bound);
            stage.close();
        });
    }

    // ==================== Placeholder ====================

    @Test
    void thePlaceholderStandsForAnEmptyList() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(2, 2);
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            Button retry = new Button("Retry");
            view.setPlaceholder(retry);
            layout(view);
            assertNull(retry.getScene());
            assertFalse(view.getPseudoClassStates().toString().contains("empty"));
            bays.clear();
            layout(view);
            assertTrue(view.getPseudoClassStates().toString().contains("empty"));
            assertSame(view.getScene(), retry.getScene());
            assertFalse(view.lookup(".viewport").isVisible());
            retry.requestFocus();
            assertSame(retry, view.getScene().getFocusOwner());
            bays.add(new Bay(1, new Rectangle2D(0, 0, 10, 10), ""));
            layout(view);
            assertNull(retry.getScene());
            assertSame(view, view.getScene().getFocusOwner());
            assertTrue(view.lookup(".viewport").isVisible());
            assertEquals(1, cells(view).size());
            view.setItems(null);
            layout(view);
            assertSame(view.getScene(), retry.getScene());
            view.setPlaceholder(null);
            layout(view);
            assertNull(retry.getScene());
            assertTrue(view.lookup(".viewport").isVisible());
        });
    }

    // ==================== Skin ====================

    /** Another skin class, because a control ignores a second skin of the same class. */
    private static final class OtherSkin extends RXSpatialViewSkin<Bay> {
        private OtherSkin(RXSpatialView<Bay> view) {
            super(view);
        }
    }

    @Test
    void aNewSkinShowsTheSameArea() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(100, 100);
            Log log = new Log();
            RXSpatialView<Bay> view = laidOut(view(bays, log));
            view.centerOn(new Point2D(5000, 5000));
            layout(view);
            Rectangle2D before = view.getVisibleBounds();
            List<RXSpatialCell<Bay>> old = cells(view);
            Label placeholder = new Label("nothing");
            view.setPlaceholder(placeholder);
            OtherSkin unused = new OtherSkin(view);
            assertEquals(2, view.getChildrenUnmodifiable().size(), "a skin that is not installed adds nothing");
            unused.dispose();
            view.setSkin(new OtherSkin(view));
            assertTrue(old.stream().allMatch(RXSpatialCell::isEmpty));
            layout(view);
            assertEquals(before, view.getVisibleBounds());
            assertLoaded(view);
            assertNotSame(old.get(0), cells(view).get(0));
            assertEquals(2, view.getChildrenUnmodifiable().size());
            log.reset();
            bays.set(5050, bays.get(5050).with("new"));
            layout(view);
            assertTrue(log.bound <= 1, "the old skin still follows the list");
            view.setSkin(null);
            assertEquals(0, view.getChildrenUnmodifiable().size());
            Collections.reverse(bays);
            view.scrollBy(5, 5);
            view.refresh();
        });
    }
}
