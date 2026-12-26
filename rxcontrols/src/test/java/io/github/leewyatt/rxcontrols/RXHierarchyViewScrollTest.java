package io.github.leewyatt.rxcontrols;

import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.twoLevels;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a {@link ScrollPane} or an {@link RXZoomPane} around an {@link RXHierarchyView} shows. */
class RXHierarchyViewScrollTest {

    private static final Duration FAST = Duration.millis(120.0);
    private static final long FAST_DONE = 500;

    private HierarchyViewTestSupport tree;
    private Stage stage;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        HierarchyViewTestSupport.startToolkit();
        SpatialViewTestSupport.collectErrors();
    }

    @AfterEach
    void close() throws InterruptedException {
        runFx(() -> {
            if (stage != null) {
                stage.close();
            }
        });
        SpatialViewTestSupport.assertNoErrors();
    }

    @AfterAll
    static void stopCollecting() throws InterruptedException {
        SpatialViewTestSupport.stopCollecting();
    }

    private void show(TreeItem<String> root, Duration duration) throws InterruptedException {
        runFx(() -> {
            tree = new HierarchyViewTestSupport(root);
            tree.view.setCollapsible(true);
            tree.view.setAnimationDuration(duration);
            stage = new Stage();
            stage.setScene(tree.scene);
            stage.show();
            tree.layout();
            tree.view.setAnimated(true);
        });
        waitPulses(100);
    }

    private void change(Runnable change) throws InterruptedException {
        runFx(() -> {
            change.run();
            tree.layout();
        });
    }

    private static TreeItem<String> wide() {
        TreeItem<String> root = open("R");
        for (String branch : List.of("A", "B", "C", "D", "E")) {
            root.getChildren().add(open(branch, item(branch + 1), item(branch + 2), item(branch + 3),
                    item(branch + 4)));
        }
        return root;
    }

    private ScrollPane showInScrollPane(NodeOrientation orientation) throws InterruptedException {
        show(wide(), Duration.millis(400.0));
        ScrollPane pane = onFx(() -> {
            ScrollPane scrollPane = new ScrollPane(tree.view);
            scrollPane.setFitToWidth(true);
            scrollPane.setFitToHeight(true);
            scrollPane.setMaxSize(500.0, 200.0);
            tree.root.setNodeOrientation(orientation);
            tree.root.getChildren().setAll(scrollPane);
            return scrollPane;
        });
        waitPulses(100);
        return pane;
    }

    private Point2D onScreen(String text) {
        return tree.cell(text).localToScene(0.0, 0.0);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theCollapsedCardStaysWhereItIsInAScrollPane(boolean rightToLeft) throws Exception {
        ScrollPane pane = showInScrollPane(rightToLeft ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            pane.setHvalue(0.5);
            pane.setVvalue(0.3);
        });
        waitPulses(60);
        Point2D before = onFx(() -> onScreen("C"));
        for (boolean expanded : new boolean[]{false, true}) {
            runFx(() -> tree.item("C").setExpanded(expanded));
            for (int i = 0; i < 12; i++) {
                waitPulses(50);
                Point2D now = onFx(() -> onScreen("C"));
                assertEquals(before.getX(), now.getX(), 0.6, "step " + i);
                assertEquals(before.getY(), now.getY(), 0.6, "step " + i);
            }
        }
    }

    @Test
    void theCollapsedCardStaysWhereItIsInAZoomPane() throws Exception {
        show(wide(), Duration.millis(400.0));
        RXZoomPane pane = onFx(() -> {
            RXZoomPane zoomPane = new RXZoomPane(tree.view);
            zoomPane.setMaxSize(500.0, 200.0);
            tree.root.getChildren().setAll(zoomPane);
            return zoomPane;
        });
        waitPulses(100);
        runFx(() -> {
            pane.zoomTo(1.4);
            tree.layout();
            pane.centerOn(tree.cell("C"));
        });
        waitPulses(60);
        Point2D before = onFx(() -> onScreen("C"));
        runFx(() -> tree.item("C").setExpanded(false));
        for (int i = 0; i < 12; i++) {
            waitPulses(50);
            Point2D now = onFx(() -> onScreen("C"));
            assertEquals(before.getX(), now.getX(), 1.0, "step " + i);
            assertEquals(before.getY(), now.getY(), 1.0, "step " + i);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aBranchOutOfSightGrowsWithoutMovingTheOthers(boolean selected) throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            if (selected) {
                tree.selection().select(tree.item("D"));
                tree.view.requestFocus();
            }
            pane.setHvalue(0.7);
            pane.setVvalue(0.5);
        });
        waitPulses(60);
        Point2D before = onFx(() -> onScreen("D"));
        runFx(() -> {
            assertInViewport(pane, "D", "before");
            tree.item("A").getChildren().addAll(List.of(item("A5"), item("A6"), item("A7")));
        });
        for (int i = 0; i < 12; i++) {
            waitPulses(50);
            Point2D now = onFx(() -> onScreen("D"));
            assertEquals(before.getX(), now.getX(), 0.6, "step " + i);
            assertEquals(before.getY(), now.getY(), 0.6, "step " + i);
        }
    }

    @Test
    void anotherRootAppearsWhereItBelongs() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            pane.setFitToWidth(false);
            tree.view.setAnimated(false);
            tree.view.setRoot(open("small", item("one")));
        });
        waitPulses(60);
        double old = onFx(() -> onScreen("small").getX());
        runFx(() -> {
            tree.view.setAnimated(true);
            tree.view.setRoot(wide());
        });
        waitPulses(200);
        double other = onFx(() -> onScreen("R").getX());
        assertEquals(old, onFx(() -> onScreen("small").getX()), 1.0);
        waitPulses(500);
        assertEquals(other, onFx(() -> onScreen("R").getX()), 1.0);
    }

    @Test
    void theUserCanScrollAwayMeanwhile() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> pane.setHvalue(0.5));
        waitPulses(60);
        runFx(() -> tree.item("C").setExpanded(false));
        waitPulses(120);
        runFx(() -> pane.setHvalue(0.0));
        waitPulses(700);
        assertEquals(0.0, onFx(pane::getHvalue), 0.001);
    }

    @Test
    void scrollToOpensTheBranchAndShowsTheCard() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        for (boolean animated : new boolean[]{false, true}) {
            for (RXScrollAlignment alignment : RXScrollAlignment.values()) {
                runFx(() -> {
                    tree.view.setAnimated(false);
                    tree.item("E").setExpanded(false);
                    pane.setHvalue(0.0);
                    pane.setVvalue(0.0);
                });
                waitPulses(60);
                runFx(() -> {
                    tree.view.setAnimated(animated);
                    tree.view.scrollTo(tree.item("E2"), alignment);
                });
                waitPulses(animated ? 700 : 80);
                runFx(() -> assertInViewport(pane, "E2", alignment + " " + animated));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void scrollToArrivesWhenTheTreeChangesMeanwhile(boolean zoomed) throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        for (long after : new long[]{60, 200}) {
            runFx(() -> {
                tree.view.setAnimated(false);
                tree.view.setRoot(wide());
                tree.item("E").setExpanded(false);
                if (zoomed) {
                    RXZoomPane zoomPane = new RXZoomPane(tree.view);
                    zoomPane.setInitialZoom(1.0);
                    zoomPane.setMaxSize(500.0, 200.0);
                    tree.root.getChildren().setAll(zoomPane);
                }
            });
            waitPulses(100);
            runFx(() -> {
                tree.view.setAnimated(true);
                tree.view.scrollTo(tree.item("E4"), RXScrollAlignment.CENTER);
            });
            waitPulses(after);
            runFx(() -> tree.item("E4").getChildren().setAll(List.of(item("E41"), item("E42"))));
            waitPulses(700);
            runFx(() -> {
                Bounds card = tree.cell("E4").localToScene(tree.cell("E4").getLayoutBounds());
                Bounds visible = zoomed ? tree.root.getChildren().get(0).getBoundsInParent() : onViewport(pane);
                assertTrue(visible.contains(card), () -> after + " ms: " + card + " in " + visible);
            });
        }
    }

    @Test
    void scrollToGoesOnWhenACardGrowsMeanwhile() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            tree.view.setCellFactory(view -> new RXHierarchyCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty ? null : item);
                    setPrefSize(empty ? 0.0 : 100.0 + item.length(), 40.0);
                }
            });
            tree.view.setAnimated(false);
            tree.item("C").setExpanded(false);
        });
        waitPulses(100);
        double start = onFx(() -> onScreen("C")).getX();
        runFx(() -> {
            tree.view.setAnimated(true);
            tree.view.scrollTo(tree.item("C2"), RXScrollAlignment.CENTER);
            tree.layout();
        });
        double before = start;
        for (int i = 0; i < 100 && before > start - 200.0; i++) {
            waitPulses(10);
            before = onFx(() -> onScreen("C2")).getX();
        }
        assertTrue(before <= start - 200.0, before + " after " + start);
        runFx(() -> tree.item("A2").setValue("A2 and more"));
        waitPulses(20);
        double after = onFx(() -> onScreen("C2")).getX();
        assertTrue(after < before + 10.0, after + " after " + before);
        waitPulses(700);
        runFx(() -> assertInViewport(pane, "C2", "at the end"));
    }

    @Test
    void theCursorStaysInView() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        for (KeyCode code : List.of(KeyCode.HOME, KeyCode.END, KeyCode.UP, KeyCode.DOWN, KeyCode.LEFT, KeyCode.HOME)) {
            runFx(() -> tree.key(code));
            waitPulses(60);
            runFx(() -> assertInViewport(pane, tree.focused(), code.getName()));
        }
    }

    @Test
    void scrollToWorksBeforeTheWindowIsShown() throws Exception {
        ScrollPane pane = onFx(() -> {
            RXHierarchyView<String> view = new RXHierarchyView<>(wide());
            ScrollPane scrollPane = new ScrollPane(view);
            scrollPane.setFitToWidth(true);
            scrollPane.setFitToHeight(true);
            view.scrollTo(view.getRoot(), RXScrollAlignment.CENTER);
            stage = new Stage();
            stage.setScene(new Scene(scrollPane, 300.0, 200.0));
            stage.show();
            return scrollPane;
        });
        waitPulses(200);
        assertTrue(onFx(() -> stage.getScene().getFocusOwner() instanceof RXHierarchyView));
        assertEquals(0.5, onFx(pane::getHvalue), 0.02);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theFocusDoesNotScrollAViewLargerThanTheScrollPane(boolean rightToLeft) throws Exception {
        for (RXHierarchyView.Direction direction : RXHierarchyView.Direction.values()) {
            ScrollPane pane = showInScrollPane(rightToLeft ? NodeOrientation.RIGHT_TO_LEFT
                    : NodeOrientation.LEFT_TO_RIGHT);
            runFx(() -> {
                pane.setMaxSize(300.0, 80.0);
                tree.view.setDirection(direction);
                addButtonBefore(pane);
            });
            waitPulses(600);
            runFx(() -> {
                pane.setHvalue(0.4);
                pane.setVvalue(0.6);
            });
            waitPulses(60);
            runFx(this::pressTab);
            waitPulses(60);
            assertTrue(onFx(() -> tree.scene.getFocusOwner() == tree.view), "" + direction);
            assertEquals(0.4, onFx(pane::getHvalue), 0.001, "" + direction);
            assertEquals(0.6, onFx(pane::getVvalue), 0.001, "" + direction);
            runFx(stage::close);
        }
    }

    // How much a scroll pane leaves at the end depends on its size and is rounded to whole pixels.
    @Test
    void theFocusDoesNotScrollAVeryWideView() throws Exception {
        TreeItem<String> root = open("R");
        for (int i = 0; i < 250; i++) {
            root.getChildren().add(item("" + i));
        }
        show(root, FAST);
        ScrollPane pane = onFx(() -> {
            ScrollPane scrollPane = new ScrollPane(tree.view);
            addButtonBefore(scrollPane);
            return scrollPane;
        });
        for (double width = 500.0; width < 524.0; width++) {
            double size = width;
            runFx(() -> {
                tree.root.getChildren().get(0).lookup(".button").requestFocus();
                pane.setMaxSize(size, 200.0);
                tree.layout();
                pane.setHvalue(0.4);
                tree.layout();
                pressTab();
                tree.layout();
                assertTrue(tree.view.isFocused() || tree.scene.getFocusOwner() == tree.view);
                assertEquals(0.4, pane.getHvalue(), 0.001, "width " + size);
            });
        }
    }

    @Test
    void theCollapsedCardStaysWhenTheFocusComesMeanwhile() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> addButtonBefore(pane));
        waitPulses(100);
        runFx(() -> pane.setHvalue(0.5));
        waitPulses(60);
        Point2D before = onFx(() -> onScreen("C"));
        runFx(() -> tree.item("C").setExpanded(false));
        waitPulses(100);
        runFx(this::pressTab);
        waitPulses(700);
        assertTrue(onFx(() -> tree.scene.getFocusOwner() == tree.view));
        assertEquals(before.getX(), onFx(() -> onScreen("C")).getX(), 0.6);
    }

    @Test
    void theFocusScrollsToAViewFurtherDown() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            Region text = new Region();
            text.setMinHeight(600.0);
            pane.setContent(null);
            pane.setContent(new VBox(text, tree.view));
            addButtonBefore(pane);
        });
        waitPulses(100);
        assertEquals(0.0, onFx(pane::getVvalue));
        runFx(this::pressTab);
        waitPulses(60);
        runFx(() -> assertTrue(onScreen("R").getY() < onViewport(pane).getMaxY() - 20.0,
                () -> onScreen("R") + " in " + onViewport(pane)));
    }

    private void addButtonBefore(ScrollPane pane) {
        Button button = new Button("Before");
        tree.root.getChildren().setAll(new VBox(button, pane));
        button.requestFocus();
    }

    private void pressTab() {
        tree.scene.getFocusOwner().fireEvent(TreeViewTestSupport.keyEvent(KeyCode.TAB, ""));
    }

    private static Bounds onViewport(ScrollPane pane) {
        Node viewport = pane.lookup(".viewport");
        return viewport.localToScene(viewport.getLayoutBounds());
    }

    private void assertInViewport(ScrollPane pane, String text, String message) {
        Node cell = tree.cell(text);
        Bounds card = cell.localToScene(cell.getLayoutBounds());
        Bounds visible = onViewport(pane);
        assertTrue(visible.contains(card), message + ": " + card + " in " + visible);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void draggingMovesAScrollPaneThatAllowsIt(boolean rightToLeft) throws Exception {
        ScrollPane pane = showInScrollPane(rightToLeft ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            pane.setHvalue(0.5);
            pane.setVvalue(0.5);
        });
        waitPulses(60);
        runFx(() -> {
            Point2D before = onScreen("C");
            tree.drag("C", -40.0, 0.0);
            assertEquals(before, onScreen("C"), "not pannable");
            pane.setPannable(true);
            tree.drag("C", -40.0, 0.0);
            assertEquals(before.getX() - 40.0, onScreen("C").getX(), 1.0);
            assertEquals(before.getY(), onScreen("C").getY(), 1.0);
            Point2D nextToTheCards = tree.cell("C").localToScene(-10.0, 5.0);
            tree.dragFrom(nextToTheCards, 70.0, 0.0);
            assertEquals(before.getX() + 30.0, onScreen("C").getX(), 1.0);
            assertTrue(tree.view.getSelectionModel().isEmpty());
            assertTrue(tree.view.isFocused(), "the scroll pane does not take the focus");
        });
    }

    @Test
    void draggingMovesAZoomPane() throws Exception {
        show(wide(), FAST);
        RXZoomPane pane = onFx(() -> {
            RXZoomPane zoomPane = new RXZoomPane(tree.view);
            zoomPane.setMaxSize(500.0, 200.0);
            tree.root.getChildren().setAll(zoomPane);
            return zoomPane;
        });
        waitPulses(100);
        runFx(() -> {
            pane.zoomTo(1.5);
            tree.layout();
            pane.centerOn(tree.cell("C"));
        });
        waitPulses(60);
        runFx(() -> {
            Point2D before = onScreen("C");
            tree.drag("C", -40.0, 0.0);
            assertEquals(before.getX() - 40.0, onScreen("C").getX(), 1.0);
            assertEquals(before.getY(), onScreen("C").getY(), 1.0);
            tree.click("C");
            assertEquals("C", tree.selected());
            assertTrue(tree.view.isFocused());
        });
    }

    @Test
    void withoutAnythingToScrollNothingHappens() throws Exception {
        show(twoLevels(), FAST);
        change(() -> {
            tree.view.collapseAll();
            tree.view.scrollTo(tree.item("B2"));
        });
        waitPulses(FAST_DONE);
        runFx(() -> {
            assertEquals("R A B B1 B2", tree.shown());
            tree.view.scrollTo(item("elsewhere"));
            tree.view.scrollTo(null);
            tree.layout();
        });
    }
}
