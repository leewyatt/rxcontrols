package io.github.leewyatt.rxcontrols;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.css.CssMetaData;
import javafx.css.StyleOrigin;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smooth wheel scrolling integration tests for the Rx virtual viewport controls.
 */
public class RXVirtualSmoothScrollingTest {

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
    public void virtualControlsDefaultSmoothScrollingToTrue() throws Exception {
        onFx(() -> {
            assertTrue(new RXListView<>().isSmoothScrolling());
            assertTrue(new RXTileView<>().isSmoothScrolling());
            assertTrue(new RXMasonryView<>().isSmoothScrolling());
            assertTrue(new RXKanbanView<>().isSmoothScrolling());
            assertTrue(new RXSpatialView<>().isSmoothScrolling());
            assertTrue(new RXTableView<>().isSmoothScrolling());
            assertEquals(RXSmoothScrollMode.MOMENTUM, new RXListView<>().getSmoothScrollMode());
            assertEquals(RXSmoothScrollMode.MOMENTUM, new RXTileView<>().getSmoothScrollMode());
            assertEquals(RXSmoothScrollMode.MOMENTUM, new RXMasonryView<>().getSmoothScrollMode());
            assertEquals(RXSmoothScrollMode.MOMENTUM, new RXKanbanView<>().getSmoothScrollMode());
            assertEquals(RXSmoothScrollMode.MOMENTUM, new RXSpatialView<>().getSmoothScrollMode());
            assertEquals(RXSmoothScrollMode.MOMENTUM, new RXTableView<>().getSmoothScrollMode());
        });
    }

    @Test
    public void listSmoothWheelAdvancesAfterPulse() throws Exception {
        AtomicReference<RXListView<String>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            Node viewport = view.lookup(".viewport");
            fireWheel(viewport, -120.0);
            assertEquals(0, view.getVisibleRange().firstIndex(),
                    "smooth scrolling does not jump in the same event turn");
            viewRef.set(view);
            rootRef.set(root);
        });

        waitForFx(220.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(viewRef.get().getVisibleRange().firstIndex() > 0,
                    "smooth animation advances the visible range on later pulses");
        });
    }

    @Test
    public void tileSmoothWheelAdvancesAfterPulse() throws Exception {
        AtomicReference<RXTileView<String>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXTileView<String> view = tile(200);
            view.setMaxColumns(2);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            fireWheel(view.lookup(".viewport"), -360.0);
            assertEquals(0, view.getVisibleRange().firstIndex(),
                    "smooth scrolling does not jump in the same event turn");
            viewRef.set(view);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(viewRef.get().getVisibleRange().firstIndex() > 0,
                    "tile smooth animation advances the visible range on later pulses");
        });
    }

    @Test
    public void masonrySmoothWheelAdvancesAfterPulse() throws Exception {
        AtomicReference<RXMasonryView<Integer>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXMasonryView<Integer> view = masonry(200);
            view.setColumnCount(2);
            StackPane root = host(view, 360.0, 220.0);
            pump(root);
            fireWheel(view.lookup(".viewport"), -360.0);
            assertEquals(0, view.getFirstVisibleIndex(),
                    "smooth scrolling does not jump in the same event turn");
            viewRef.set(view);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(viewRef.get().getFirstVisibleIndex() > 0,
                    "masonry smooth animation is not cancelled by anchor correction");
        });
    }

    @Test
    public void kanbanSmoothWheelAdvancesAfterPulse() throws Exception {
        AtomicReference<RXKanbanView<String>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        onFx(() -> {
            RXKanbanView<String> view = kanban(200);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            fireWheel(view.lookup(".viewport"), -180.0);
            assertEquals(0, firstVisibleKanbanIndex(view),
                    "smooth scrolling does not jump in the same event turn");
            viewRef.set(view);
            rootRef.set(root);
        });

        waitForFx(260.0);

        onFx(() -> {
            pump(rootRef.get());
            assertTrue(firstVisibleKanbanIndex(viewRef.get()) > 0,
                    "kanban column smooth animation advances the visible cards on later pulses");
        });
    }

    @Test
    public void virtualViewportPicksBlankAreasForWheelInput() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = masonry(200);
            StackPane root = host(view, 360.0, 220.0);
            pump(root);
            Node viewport = view.lookup(".viewport");
            Node content = view.lookup(".content");

            assertTrue(viewport.isPickOnBounds(), "viewport receives wheel events in blank areas");
            assertTrue(content.isPickOnBounds(), "content layer receives wheel events in item gaps");
        });
    }

    @Test
    public void listImmediatePathChainsAtBoundary() throws Exception {
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());
            Node viewport = view.lookup(".viewport");

            ScrollEvent boundary = fireWheel(viewport, 80.0);
            assertFalse(boundary.isConsumed(), "top boundary chains to parent");
            assertEquals(1, bubbled.get());

            fireWheel(viewport, -120.0);
            pump(root);
            assertEquals(1, bubbled.get(), "usable immediate wheel input is consumed");
            assertTrue(view.getVisibleRange().firstIndex() > 0);
        });
    }

    @Test
    public void listLineTextDeltaUsesRowHeight() throws Exception {
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);

            fireLineWheel(view.lookup(".viewport"), -3.0);
            pump(root);

            assertEquals(3, view.getVisibleRange().firstIndex(),
                    "three line units map to three fixed-height rows");
        });
    }

    @Test
    public void listDirectTouchUsesImmediateBoundaryPolicy() throws Exception {
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());
            Node viewport = view.lookup(".viewport");

            fireWheel(viewport, 80.0, true);
            assertEquals(1, bubbled.get(), "direct touch at the top boundary chains");

            fireWheel(viewport, -120.0, true);
            pump(root);

            assertEquals(1, bubbled.get(), "direct touch that can scroll is consumed");
            assertTrue(view.getVisibleRange().firstIndex() > 0);
        });
    }

    @Test
    public void tileImmediatePathChainsAtBoundary() throws Exception {
        onFx(() -> {
            RXTileView<String> view = tile(200);
            view.setMaxColumns(2);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            ScrollEvent boundary = fireWheel(view.lookup(".viewport"), 80.0);

            assertFalse(boundary.isConsumed(), "top boundary chains to parent");
            assertEquals(1, bubbled.get());
        });
    }

    @Test
    public void masonryImmediatePathChainsAtBoundary() throws Exception {
        onFx(() -> {
            RXMasonryView<Integer> view = masonry(200);
            view.setColumnCount(2);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 360.0, 220.0);
            pump(root);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());

            ScrollEvent boundary = fireWheel(view.lookup(".viewport"), 80.0);

            assertFalse(boundary.isConsumed(), "top boundary chains to parent");
            assertEquals(1, bubbled.get());
        });
    }

    @Test
    public void kanbanImmediatePathChainsAtBoundary() throws Exception {
        onFx(() -> {
            RXKanbanView<String> view = kanban(200);
            view.setSmoothScrolling(false);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            AtomicInteger bubbled = new AtomicInteger();
            root.addEventHandler(ScrollEvent.SCROLL, event -> bubbled.incrementAndGet());
            Node viewport = view.lookup(".viewport");

            ScrollEvent boundary = fireWheel(viewport, 80.0);
            assertFalse(boundary.isConsumed(), "top boundary chains to parent");
            assertEquals(1, bubbled.get());

            fireWheel(viewport, -120.0);
            pump(root);
            assertEquals(1, bubbled.get(), "usable immediate wheel input is consumed");
            assertTrue(firstVisibleKanbanIndex(view) > 0);
        });
    }

    @Test
    public void wheelMultiplierScalesWheelDistance() throws Exception {
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            view.setSmoothScrolling(false);
            assertEquals(RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER, view.getWheelMultiplier());
            view.setWheelMultiplier(2.0);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);

            fireLineWheel(view.lookup(".viewport"), -3.0);
            pump(root);

            assertEquals(6, view.getVisibleRange().firstIndex(), "three lines at twice the distance");
        });
    }

    @Test
    public void directTouchIgnoresWheelMultiplier() throws Exception {
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            view.setWheelMultiplier(3.0);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);

            fireWheel(view.lookup(".viewport"), -40.0, true);
            pump(root);

            assertEquals(2, view.getVisibleRange().firstIndex(), "a touch drag follows the finger");
        });
    }

    @Test
    public void tileAndMasonryWheelMultiplierScalesWheelDistance() throws Exception {
        onFx(() -> {
            int[] tileFirst = new int[2];
            int[] masonryFirst = new int[2];
            double[] multipliers = {1.0, 3.0};
            for (int i = 0; i < multipliers.length; i++) {
                RXTileView<String> tile = tile(200);
                tile.setMaxColumns(2);
                tile.setSmoothScrolling(false);
                tile.setWheelMultiplier(multipliers[i]);
                StackPane tileRoot = host(tile, 300.0, 200.0);
                pump(tileRoot);
                fireWheel(tile.lookup(".viewport"), -100.0);
                pump(tileRoot);
                tileFirst[i] = tile.getVisibleRange().firstIndex();

                RXMasonryView<Integer> masonry = masonry(200);
                masonry.setColumnCount(2);
                masonry.setSmoothScrolling(false);
                masonry.setWheelMultiplier(multipliers[i]);
                StackPane masonryRoot = host(masonry, 360.0, 220.0);
                pump(masonryRoot);
                fireWheel(masonry.lookup(".viewport"), -100.0);
                pump(masonryRoot);
                masonryFirst[i] = masonry.getFirstVisibleIndex();
            }
            assertTrue(tileFirst[1] > tileFirst[0], "tile scrolls further at a higher multiplier");
            assertTrue(masonryFirst[1] > masonryFirst[0], "masonry scrolls further at a higher multiplier");
        });
    }

    @Test
    public void kanbanWheelMultiplierScalesColumnsAndBoard() throws Exception {
        onFx(() -> {
            RXKanbanColumn<String> first = new RXKanbanColumn<>("A");
            for (int i = 0; i < 200; i++) {
                first.getCards().add("card-" + i);
            }
            ObservableList<RXKanbanColumn<String>> columns = FXCollections.observableArrayList(first);
            for (String title : new String[]{"B", "C", "D", "E"}) {
                columns.add(new RXKanbanColumn<>(title));
            }
            RXKanbanView<String> view = new RXKanbanView<>(columns);
            view.setPrefCardHeight(20.0);
            view.setCardSpacing(0.0);
            view.setPrefColumnWidth(280.0);
            view.setSmoothScrolling(false);
            view.setWheelMultiplier(2.0);
            StackPane root = host(view, 400.0, 300.0);
            pump(root);

            fireWheel(view.lookup(".viewport"), -40.0);
            pump(root);
            assertEquals(4, firstVisibleKanbanIndex(view), "two cards at twice the distance");

            fireHorizontalWheel(view, -40.0);
            pump(root);
            assertEquals(80.0, horizontalScrollBar(view).getValue(), 0.5,
                    "the board scrolls twice the distance");
        });
    }

    // ==================== A press holds a running scroll still ====================

    // A click selects on the press and goes to the node under the release: a scroll still
    // running would carry the pressed row away from the pointer in between.
    @Test
    public void aPressHoldsARunningListScrollStill() throws Exception {
        AtomicReference<RXListView<String>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        AtomicInteger atPress = new AtomicInteger();
        onFx(() -> {
            RXListView<String> view = list(400);
            view.setFixedCellSize(20.0);
            StackPane root = host(view, 300.0, 200.0);
            pump(root);
            fireWheel(view.lookup(".viewport"), -600.0);
            viewRef.set(view);
            rootRef.set(root);
        });
        waitForFx(100.0);
        onFx(() -> {
            pump(rootRef.get());
            RXListView<String> view = viewRef.get();
            assertTrue(view.getVisibleRange().firstIndex() > 0, "precondition: the scroll is running");
            RXListCell<?> cell = shownCell(view);
            firePress(cell);
            assertEquals(cell.getItem(), view.getSelectionModel().getSelectedItem(), "the press selects the row");
            atPress.set(view.getVisibleRange().firstIndex());
        });
        waitForFx(250.0);
        onFx(() -> {
            pump(rootRef.get());
            assertEquals(atPress.get(), viewRef.get().getVisibleRange().firstIndex(), "the press stopped the scroll");
        });
    }

    @Test
    public void aPressHoldsARunningKanbanBoardScrollStill() throws Exception {
        AtomicReference<RXKanbanView<String>> viewRef = new AtomicReference<>();
        AtomicReference<StackPane> rootRef = new AtomicReference<>();
        AtomicReference<Double> atPress = new AtomicReference<>();
        onFx(() -> {
            ObservableList<RXKanbanColumn<String>> columns = FXCollections.observableArrayList();
            for (String title : new String[]{"A", "B", "C", "D", "E", "F"}) {
                RXKanbanColumn<String> column = new RXKanbanColumn<>(title);
                column.getCards().add(title + "-1");
                columns.add(column);
            }
            RXKanbanView<String> view = new RXKanbanView<>(columns);
            view.setPrefColumnWidth(280.0);
            StackPane root = host(view, 400.0, 300.0);
            pump(root);
            fireHorizontalWheel(view, -600.0);
            viewRef.set(view);
            rootRef.set(root);
        });
        waitForFx(100.0);
        onFx(() -> {
            pump(rootRef.get());
            ScrollBar bar = horizontalScrollBar(viewRef.get());
            assertTrue(bar.getValue() > 0.0, "precondition: the board scroll is running");
            firePress(viewRef.get().lookup(".viewport"));
            atPress.set(bar.getValue());
        });
        waitForFx(250.0);
        onFx(() -> {
            pump(rootRef.get());
            assertEquals(atPress.get(), horizontalScrollBar(viewRef.get()).getValue(), 0.0,
                    "the press stopped the board scroll");
        });
    }

    // ==================== Stylesheet control ====================

    private static final String VIEW_SELECTOR =
            ".rx-list-view, .rx-tile-view, .rx-masonry-view, .rx-kanban-view, .rx-spatial-view, .rx-table-view";

    private static final List<String> SCROLL_PROPERTIES =
            List.of("-rx-smooth-scrolling", "-rx-smooth-scroll-mode", "-rx-wheel-multiplier");

    private static final String SCROLL_RULE =
            "{-rx-smooth-scrolling: false; -rx-smooth-scroll-mode: target; -rx-wheel-multiplier: 2.5;}";

    @Test
    public void stylesheetSetsScrollPropertiesOnAllViews() throws Exception {
        onFx(() -> {
            List<ScrollProperties> views = allViews();
            StackPane root = hostAll(views);
            root.getStylesheets().add(stylesheet(VIEW_SELECTOR + SCROLL_RULE));
            root.applyCss();

            for (ScrollProperties view : views) {
                assertFalse(view.smooth().get(), view.name());
                assertEquals(RXSmoothScrollMode.TARGET, view.mode().get(), view.name());
                assertEquals(2.5, view.multiplier().get(), view.name());
                assertEquals(StyleOrigin.AUTHOR, origin(view.smooth()), view.name());
                assertEquals(StyleOrigin.AUTHOR, origin(view.mode()), view.name());
                assertEquals(StyleOrigin.AUTHOR, origin(view.multiplier()), view.name());
            }
        });
    }

    @Test
    public void stylesheetOverridesSetterAndRemovalRestoresTheSetterValue() throws Exception {
        onFx(() -> {
            List<ScrollProperties> views = allViews();
            for (ScrollProperties view : views) {
                view.multiplier().set(1.5);
            }
            StackPane root = hostAll(views);
            root.getStylesheets().add(stylesheet(VIEW_SELECTOR + SCROLL_RULE));
            root.applyCss();
            for (ScrollProperties view : views) {
                assertEquals(2.5, view.multiplier().get(), view.name() + ": an author rule beats a setter");
            }

            root.getStylesheets().clear();
            root.applyCss();
            for (ScrollProperties view : views) {
                assertTrue(view.smooth().get(), view.name());
                assertEquals(RXSmoothScrollMode.MOMENTUM, view.mode().get(), view.name());
                assertEquals(1.5, view.multiplier().get(), view.name());
            }
        });
    }

    @Test
    public void boundScrollPropertiesIgnoreTheStylesheet() throws Exception {
        onFx(() -> {
            List<ScrollProperties> views = allViews();
            BooleanProperty smooth = new SimpleBooleanProperty(true);
            ObjectProperty<RXSmoothScrollMode> mode = new SimpleObjectProperty<>(RXSmoothScrollMode.MOMENTUM);
            DoubleProperty multiplier = new SimpleDoubleProperty(1.5);
            for (ScrollProperties view : views) {
                for (String property : SCROLL_PROPERTIES) {
                    assertTrue(settable(view.node(), property), view.name() + " " + property);
                }
                view.smooth().bind(smooth);
                view.mode().bind(mode);
                view.multiplier().bind(multiplier);
                for (String property : SCROLL_PROPERTIES) {
                    // JavaFX swallows a CSS write to a bound property, so the values alone cannot show the guard.
                    assertFalse(settable(view.node(), property), view.name() + " " + property);
                }
            }
            StackPane root = hostAll(views);
            root.getStylesheets().add(stylesheet(VIEW_SELECTOR + SCROLL_RULE));
            root.applyCss();

            for (ScrollProperties view : views) {
                assertTrue(view.smooth().get(), view.name());
                assertEquals(RXSmoothScrollMode.MOMENTUM, view.mode().get(), view.name());
                assertEquals(1.5, view.multiplier().get(), view.name());
            }
        });
    }

    @Test
    public void stylesheetMultiplierScalesWheelDistance() throws Exception {
        onFx(() -> {
            RXListView<String> view = list(200);
            view.setFixedCellSize(20.0);
            StackPane root = host(view, 300.0, 200.0);
            root.getStylesheets().add(
                    stylesheet(".rx-list-view {-rx-smooth-scrolling: false; -rx-wheel-multiplier: 2;}"));
            pump(root);

            fireLineWheel(view.lookup(".viewport"), -3.0);
            pump(root);

            assertEquals(6, view.getVisibleRange().firstIndex(), "three lines at twice the distance");
        });
    }

    @Test
    public void stylesheetReachesTheListsInsideAnotherControl() throws Exception {
        onFx(() -> {
            RXTransferView<String, String> transfer = new RXTransferView<>(Function.identity());
            transfer.load(List.of("A", "B", "C"), List.of());
            StackPane root = host(transfer, 500.0, 300.0);
            root.getStylesheets().add(stylesheet(".rx-transfer-view .rx-list-view {-rx-smooth-scrolling: false;}"));
            pump(root);

            Set<Node> lists = transfer.lookupAll(".rx-list-view");
            assertTrue(lists.size() >= 2, "precondition: the source and target lists are found");
            for (Node node : lists) {
                assertFalse(((RXListView<?>) node).isSmoothScrolling());
            }
        });
    }

    private record ScrollProperties(String name, BooleanProperty smooth, ObjectProperty<RXSmoothScrollMode> mode,
                                    DoubleProperty multiplier, Node node) {
    }

    private static List<ScrollProperties> allViews() {
        RXListView<String> list = new RXListView<>();
        RXTileView<String> tile = new RXTileView<>();
        RXMasonryView<String> masonry = new RXMasonryView<>();
        RXKanbanView<String> kanban = new RXKanbanView<>();
        RXSpatialView<String> spatial = new RXSpatialView<>();
        RXTableView<String> table = new RXTableView<>();
        return List.of(
                new ScrollProperties("RXListView", list.smoothScrollingProperty(), list.smoothScrollModeProperty(),
                        list.wheelMultiplierProperty(), list),
                new ScrollProperties("RXTileView", tile.smoothScrollingProperty(), tile.smoothScrollModeProperty(),
                        tile.wheelMultiplierProperty(), tile),
                new ScrollProperties("RXMasonryView", masonry.smoothScrollingProperty(),
                        masonry.smoothScrollModeProperty(), masonry.wheelMultiplierProperty(), masonry),
                new ScrollProperties("RXKanbanView", kanban.smoothScrollingProperty(),
                        kanban.smoothScrollModeProperty(), kanban.wheelMultiplierProperty(), kanban),
                new ScrollProperties("RXSpatialView", spatial.smoothScrollingProperty(),
                        spatial.smoothScrollModeProperty(), spatial.wheelMultiplierProperty(), spatial),
                new ScrollProperties("RXTableView", table.smoothScrollingProperty(),
                        table.smoothScrollModeProperty(), table.wheelMultiplierProperty(), table));
    }

    private static StackPane hostAll(List<ScrollProperties> views) {
        StackPane root = new StackPane();
        for (ScrollProperties view : views) {
            root.getChildren().add(view.node());
        }
        new Scene(root, 300.0, 200.0);
        return root;
    }

    private static String stylesheet(String css) {
        return "data:text/css;base64," + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }

    private static StyleOrigin origin(Property<?> property) {
        return ((StyleableProperty<?>) property).getStyleOrigin();
    }

    @SuppressWarnings("unchecked")
    private static boolean settable(Node node, String property) {
        for (CssMetaData<? extends Styleable, ?> metaData : node.getCssMetaData()) {
            if (property.equals(metaData.getProperty())) {
                return ((CssMetaData<Styleable, ?>) metaData).isSettable(node);
            }
        }
        throw new AssertionError("no CSS metadata for " + property);
    }

    private static RXListCell<?> shownCell(RXListView<?> view) {
        for (Node node : view.lookupAll(".rx-list-cell")) {
            if (node instanceof RXListCell<?> cell && cell.isVisible() && cell.getItem() != null) {
                return cell;
            }
        }
        throw new AssertionError("no row is shown");
    }

    private static void firePress(Node target) {
        Point2D point = target.localToScene(4.0, 4.0);
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, point.getX(), point.getY(), point.getX(),
                point.getY(), MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true,
                false, false, new PickResult(target, point.getX(), point.getY())));
    }

    private static RXListView<String> list(int count) {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add("Item " + i);
        }
        return new RXListView<>(items);
    }

    private static RXTileView<String> tile(int count) {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add("Item " + i);
        }
        return new RXTileView<>(items);
    }

    private static RXMasonryView<Integer> masonry(int count) {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add(i);
        }
        RXMasonryView<Integer> view = new RXMasonryView<>(items);
        view.setCellHeightProvider(context -> 120.0);
        return view;
    }

    private static RXKanbanView<String> kanban(int count) {
        RXKanbanColumn<String> column = new RXKanbanColumn<>("Backlog");
        for (int i = 0; i < count; i++) {
            column.getCards().add("card-" + i);
        }
        RXKanbanView<String> view = new RXKanbanView<>(FXCollections.observableArrayList(column));
        view.setPrefCardHeight(20.0);
        view.setCardSpacing(0.0);
        return view;
    }

    private static int firstVisibleKanbanIndex(RXKanbanView<String> view) {
        int first = Integer.MAX_VALUE;
        for (Node node : view.lookupAll(".rx-kanban-card-cell")) {
            if (node instanceof RXKanbanCardCell<?> cell && cell.isVisible() && !cell.isEmpty()
                    && cell.getIndex() >= 0) {
                first = Math.min(first, cell.getIndex());
            }
        }
        return first == Integer.MAX_VALUE ? -1 : first;
    }

    private static StackPane host(Node node, double w, double h) {
        StackPane root = new StackPane(node);
        new Scene(root, w, h);
        root.resize(w, h);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    private static ScrollEvent fireWheel(Node target, double deltaY) {
        return fireWheel(target, deltaY, false);
    }

    private static ScrollEvent fireWheel(Node target, double deltaY, boolean direct) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                direct, false,
                0.0, deltaY, 0.0, deltaY,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null);
        target.fireEvent(event);
        return event;
    }

    private static ScrollEvent fireHorizontalWheel(Node target, double deltaX) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                false, false,
                deltaX, 0.0, deltaX, 0.0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                0,
                null);
        target.fireEvent(event);
        return event;
    }

    private static ScrollBar horizontalScrollBar(Node view) {
        for (Node node : view.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL) {
                return bar;
            }
        }
        throw new AssertionError("no horizontal scroll bar");
    }

    private static ScrollEvent fireLineWheel(Node target, double textDeltaY) {
        ScrollEvent event = new ScrollEvent(ScrollEvent.SCROLL,
                0.0, 0.0, 0.0, 0.0,
                false, false, false, false,
                false, false,
                0.0, 0.0, 0.0, 0.0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.LINES, textDeltaY,
                0,
                null);
        target.fireEvent(event);
        return event;
    }

    private static void waitForFx(double millis) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            PauseTransition pause = new PauseTransition(Duration.millis(millis));
            pause.setOnFinished(event -> latch.countDown());
            pause.play();
        });
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Timed out waiting for JavaFX pulse");
        }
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
}
