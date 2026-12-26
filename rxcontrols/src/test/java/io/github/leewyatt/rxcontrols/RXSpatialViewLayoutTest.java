package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Bay;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.BayCell;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Log;
import javafx.collections.FXCollections;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.atomic.AtomicReference;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cell;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cells;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.drag;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.floor;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.key;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.layout;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests of the scroll bars, the orientation and the pixel grid of an {@link RXSpatialView}. */
public class RXSpatialViewLayoutTest {

    private static final double W = 500;
    private static final double H = 400;

    @BeforeAll
    static void start() throws InterruptedException {
        SpatialViewTestSupport.collectErrors();
    }

    @AfterEach
    void noErrors() throws InterruptedException {
        SpatialViewTestSupport.assertNoErrors();
    }

    @AfterAll
    static void stop() throws InterruptedException {
        SpatialViewTestSupport.stopCollecting();
    }

    /** Puts a view of 500 x 400 with ordinary scroll bars into a scene without a window. */
    private static <T> RXSpatialView<T> small(RXSpatialView<T> view) {
        view.setManaged(false);
        view.setStyle("-fx-padding: 0;");
        new Scene(new Group(view), W, H);
        view.resize(W, H);
        layout(view);
        return view;
    }

    private static ScrollBar bar(RXSpatialView<?> view, Orientation orientation) {
        for (Node node : view.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == orientation) {
                return bar;
            }
        }
        throw new AssertionError("no scroll bar");
    }

    private static void assertRect(double x, double y, double width, double height, Rectangle2D actual) {
        assertEquals(x, actual.getMinX(), 0.01, "x");
        assertEquals(y, actual.getMinY(), 0.01, "y");
        assertEquals(width, actual.getWidth(), 0.01, "width");
        assertEquals(height, actual.getHeight(), 0.01, "height");
    }

    // ==================== Scroll bars ====================

    @Test
    void scrollBarsAppearWhenTheyAreNeededAndTakeRoom() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = small(view(floor(1, 1), new Log()));
            ScrollBar horizontal = bar(view, Orientation.HORIZONTAL);
            ScrollBar vertical = bar(view, Orientation.VERTICAL);
            double b = vertical.prefWidth(-1);
            assertTrue(b > 5, "the bar is styled: " + b);
            Object[][] cases = {
                    // world width, world height, horizontal bar, vertical bar
                    {W, H, false, false},
                    {W + 1, H - b, true, false},
                    {W + 1, H - b + 1, true, true},
                    {W - b, H + 1, false, true},
                    {W - b + 1, H + 1, true, true},
                    {W + 1, H + 1, true, true},
                    {W - 1, H - 1, false, false},
            };
            for (Object[] c : cases) {
                double width = (Double) c[0];
                double height = (Double) c[1];
                view.setWorldBounds(new Rectangle2D(0, 0, width, height));
                for (int pass = 0; pass < 3; pass++) {
                    layout(view);
                    String name = width + " x " + height + ", pass " + pass;
                    assertEquals(c[2], horizontal.isVisible(), name);
                    assertEquals(c[3], vertical.isVisible(), name);
                    double visibleWidth = vertical.isVisible() ? W - b : W;
                    double visibleHeight = horizontal.isVisible() ? H - b : H;
                    assertRect(Math.min(0, (width - visibleWidth) / 2), Math.min(0, (height - visibleHeight) / 2),
                            visibleWidth, visibleHeight, view.getVisibleBounds());
                    view.requestLayout();
                }
            }
        });
    }

    @Test
    void theThumbShowsTheVisibleArea() throws Exception {
        runFx(() -> {
            // The world is 2360 x 1800 and starts at a negative position.
            RXSpatialView<Bay> view = view(floor(10, 10), new Log());
            view.setWorldBounds(new Rectangle2D(-300, -200, 2660, 2000));
            view.setSmoothScrolling(false);
            small(view);
            view.scrollBy(300, 200);
            layout(view);
            ScrollBar horizontal = bar(view, Orientation.HORIZONTAL);
            ScrollBar vertical = bar(view, Orientation.VERTICAL);
            Rectangle2D visible = view.getVisibleBounds();
            assertEquals(2660 - visible.getWidth(), horizontal.getMax(), 0.01);
            assertEquals(2000 - visible.getHeight(), vertical.getMax(), 0.01);
            assertEquals(300, horizontal.getValue(), 0.01);
            assertEquals(200, vertical.getValue(), 0.01);
            assertEquals(visible.getWidth() / 2660, horizontal.getVisibleAmount() / horizontal.getMax(), 1e-6);
            assertEquals(visible.getHeight() / 2000, vertical.getVisibleAmount() / vertical.getMax(), 1e-6);

            horizontal.setValue(1000);
            vertical.setValue(900);
            layout(view);
            assertRect(700, 700, visible.getWidth(), visible.getHeight(), view.getVisibleBounds());
            view.scrollBy(-50, 60);
            layout(view);
            assertEquals(950, horizontal.getValue(), 0.01);
            assertEquals(960, vertical.getValue(), 0.01);
            horizontal.increment();
            vertical.decrement();
            layout(view);
            assertRect(690, 720, visible.getWidth(), visible.getHeight(), view.getVisibleBounds());

            view.requestFocus();
            key(view, KeyCode.PAGE_UP);
            assertEquals(720 - visible.getHeight(), view.getVisibleBounds().getMinY(), 0.01);
            key(view, KeyCode.END);
            assertEquals(horizontal.getMax(), horizontal.getValue(), 0.01);
            assertEquals(vertical.getMax(), vertical.getValue(), 0.01);
            assertEquals(2360, view.getVisibleBounds().getMaxX(), 0.01);
        });
    }

    @Test
    void theBarsStopAGlide() throws Exception {
        AtomicReference<RXSpatialView<Bay>> ref = new AtomicReference<>();
        runFx(() -> {
            RXSpatialView<Bay> view = small(view(floor(100, 100), new Log()));
            ref.set(view);
            SpatialViewTestSupport.wheel(view.lookup(".viewport"), 0, -400);
        });
        waitPulses(50);
        runFx(() -> bar(ref.get(), Orientation.VERTICAL).setValue(5000));
        waitPulses(120);
        runFx(() -> {
            layout(ref.get());
            assertEquals(5000, ref.get().getVisibleBounds().getMinY(), 0.01);
        });
    }

    @Test
    void removingTheOutermostItemsKeepsTheViewInTheWorld() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = small(view(floor(10, 10), new Log()));
            view.scrollTo(99);
            layout(view);
            assertEquals(2360, view.getVisibleBounds().getMaxX(), 0.01);
            view.getItems().removeIf(bay -> bay.id >= 50);
            layout(view);
            Rectangle2D visible = view.getVisibleBounds();
            assertEquals(4 * 184 + 144, visible.getMaxY(), 0.01);
            assertEquals(visible.getMinY(), bar(view, Orientation.VERTICAL).getValue(), 0.01);

            view.getItems().removeIf(bay -> bay.id != 7);
            layout(view);
            assertFalse(bar(view, Orientation.VERTICAL).isVisible());
            assertFalse(bar(view, Orientation.HORIZONTAL).isVisible());
            assertFalse(view.lookup(".corner").isVisible());
            Bounds card = view.sceneToLocal(cell(view, 7).localToScene(cell(view, 7).getLayoutBounds()));
            assertEquals((W - 200) / 2, card.getMinX(), 0.5);
            assertEquals((H - 144) / 2, card.getMinY(), 0.5);

            view.getItems().clear();
            layout(view);
            assertFalse(bar(view, Orientation.VERTICAL).isVisible());
            assertRect(card(7).getMinX() - 150, card(7).getMinY() - 128, W, H, view.getVisibleBounds());
        });
    }

    private static Rectangle2D card(int id) {
        return new Rectangle2D(id % 10 * 240, id / 10 * 184, 200, 144);
    }

    @Test
    void aViewWithoutRoomShowsNothingUntilItHasSome() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(floor(100, 100), new Log());
            view.setManaged(false);
            new Scene(new Group(view), W, H);
            view.scrollTo(5050, RXScrollAlignment.CENTER);
            layout(view);
            assertEquals(0, cells(view).size());
            for (double size : new double[] {1, 8, 15, 40}) {
                view.resize(size, size);
                layout(view);
            }
            view.resize(W, H);
            layout(view);
            assertTrue(view.getVisibleBounds().getWidth() > 400);
            assertTrue(view.getVisibleBounds().intersects(cell(view, 5050).getItem().bounds));
            view.resize(0, 0);
            layout(view);
            assertEquals(0, cells(view).size());
            assertEquals(Rectangle2D.EMPTY, view.getVisibleBounds());
        });
    }

    // ==================== Orientation ====================

    private static Bounds inView(RXSpatialView<?> view, Node node) {
        Bounds scene = node.localToScene(node.getLayoutBounds());
        // The view starts at the origin of the scene. Its own coordinates run from right to left.
        return new BoundingBox(scene.getMinX(), scene.getMinY(), scene.getWidth(), scene.getHeight());
    }

    @Test
    void aRightToLeftViewMirrorsTheCellsButNotTheWorld() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(floor(100, 100), new Log());
            view.setSmoothScrolling(false);
            small(view);
            ScrollBar horizontal = bar(view, Orientation.HORIZONTAL);
            ScrollBar vertical = bar(view, Orientation.VERTICAL);
            double b = vertical.getWidth();
            assertEquals(W - b, inView(view, vertical).getMinX(), 0.01);
            BayCell first = cell(view, 0);
            assertEquals(0, inView(view, first).getMinX(), 0.01);
            assertTrue(inView(view, first.button).getMinX() < 50);

            view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            layout(view);
            assertEquals(0, inView(view, vertical).getMinX(), 0.01);
            assertEquals(b, inView(view, horizontal).getMinX(), 0.01);
            assertEquals(b, inView(view, first).getMinX(), 0.01);
            assertEquals(b + 240, inView(view, cell(view, 1)).getMinX(), 0.01);
            assertTrue(inView(view, first.button).getMaxX() > b + 150, "the card itself is mirrored");
            assertTrue(inView(view, horizontal.lookup(".thumb")).getMaxX() < W / 2, "the thumb starts on the left");

            drag(view, MouseButton.PRIMARY, W - 100, 160, W - 200, 100);
            // The pointer of drag() moves in the coordinates of the view, 100 pixels to the right.
            assertRect(0, 60, W - b, H - b, view.getVisibleBounds());
            drag(view, MouseButton.PRIMARY, 100, 160, 200, 160);
            assertRect(100, 60, W - b, H - b, view.getVisibleBounds());
            assertEquals(100, horizontal.getValue(), 0.01);

            view.requestFocus();
            key(view, KeyCode.RIGHT);
            assertEquals(140, view.getVisibleBounds().getMinX(), 0.01);
            assertEquals(b - 140, inView(view, first).getMinX(), 0.01);

            view.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            layout(view);
            assertEquals(-140, inView(view, first).getMinX(), 0.01);
            assertTrue(inView(view, first.button).getMinX() < -90);
        });
    }

    @Test
    void theFocusIsFollowedInARightToLeftView() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(FXCollections.observableArrayList(
                    new Bay(0, new Rectangle2D(1000, 0, 3000, 300), "wide"),
                    new Bay(1, new Rectangle2D(6000, 0, 200, 144), "far")), new Log());
            small(view);
            view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            view.scrollTo(0, RXScrollAlignment.START);
            layout(view);
            // The content of the mirrored card starts at its right end.
            BayCell wide = cell(view, 0);
            wide.button.requestFocus();
            layout(view);
            Bounds button = inView(view, wide.button);
            assertTrue(button.getMinX() >= 0 && button.getMaxX() <= W, "in view: " + button);
            assertTrue(view.getVisibleBounds().getMinX() > 3000);
        });
    }

    // ==================== Pixel grid ====================

    private static void assertOnPixel(double value, double scale, String name) {
        assertEquals(Math.rint(value * scale), value * scale, 1e-3, name + " at " + value);
    }

    @ParameterizedTest
    @ValueSource(doubles = {1, 1.25, 1.5, 2})
    void cellsLieOnThePixelsOfTheScreen(double scale) throws Exception {
        AtomicReference<Stage> stageRef = new AtomicReference<>();
        AtomicReference<RXSpatialView<Bay>> ref = new AtomicReference<>();
        runFx(() -> {
            // Neighbours that touch, at positions that are never whole.
            Bay[] bays = new Bay[400];
            for (int i = 0; i < bays.length; i++) {
                bays[i] = new Bay(i, new Rectangle2D(i % 20 * 33.37, i / 20 * 27.91, 33.37, 27.91), "");
            }
            RXSpatialView<Bay> view = new RXSpatialView<>(FXCollections.observableArrayList(bays));
            view.setItemBoundsFactory(bay -> bay.bounds);
            ref.set(view);
            stageRef.set(PulseTestSupport.show(new StackPane(view)));
        });
        waitPulses(100);
        try {
            runFx(() -> {
                stageRef.get().setRenderScaleX(scale);
                stageRef.get().setRenderScaleY(scale);
            });
            // Only the change of the scale leads to the new layout.
            waitPulses(100);
            runFx(() -> assertCellsOnPixels(ref.get(), scale));
            runFx(() -> ref.get().scrollBy(77.77, 55.55));
            waitPulses(100);
            runFx(() -> {
                assertEquals(77.77, ref.get().getVisibleBounds().getMinX(), 1e-6);
                assertCellsOnPixels(ref.get(), scale);
            });
        } finally {
            runFx(() -> stageRef.get().close());
        }
    }

    private static void assertCellsOnPixels(RXSpatialView<Bay> view, double scale) {
        assertTrue(cells(view).size() > 20);
        for (RXSpatialCell<Bay> cell : cells(view)) {
            Bounds bounds = cell.localToScene(cell.getLayoutBounds());
            assertOnPixel(bounds.getMinX(), scale, "left");
            assertOnPixel(bounds.getMinY(), scale, "top");
            assertOnPixel(bounds.getMaxX(), scale, "right");
            assertOnPixel(bounds.getMaxY(), scale, "bottom");
            Bay right = view.getItems().get(Math.min(cell.getIndex() + 1, 399));
            RXSpatialCell<Bay> neighbour = cells(view).stream()
                    .filter(other -> other.getItem() == right).findFirst().orElse(null);
            if (neighbour != null && right.bounds.getMinX() > cell.getItem().bounds.getMinX()) {
                Point2D left = neighbour.localToScene(0, 0);
                assertEquals(bounds.getMaxX(), left.getX(), 1e-3, "no gap and no overlap");
            }
        }
    }
}
