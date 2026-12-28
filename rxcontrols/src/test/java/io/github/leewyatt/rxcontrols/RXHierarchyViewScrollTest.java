package io.github.leewyatt.rxcontrols;

import javafx.beans.property.SimpleDoubleProperty;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.twoLevels;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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

    /** What the view can be in. */
    private enum Around {

        SCROLL_PANE,
        BOX_IN_A_SCROLL_PANE,
        ZOOM_PANE,
        ZOOMED_ZOOM_PANE
    }

    // The view runs the other way than what is around it.
    private Region showMixed(Around around, NodeOrientation outside) throws InterruptedException {
        show(wide(), Duration.millis(400.0));
        Region pane = onFx(() -> {
            tree.root.setNodeOrientation(outside);
            tree.view.setNodeOrientation(outside == NodeOrientation.LEFT_TO_RIGHT
                    ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
            Region created = switch (around) {
                case SCROLL_PANE -> new ScrollPane(tree.view);
                case BOX_IN_A_SCROLL_PANE -> new ScrollPane(new VBox(tree.view));
                case ZOOM_PANE, ZOOMED_ZOOM_PANE -> new RXZoomPane(tree.view);
            };
            created.setMaxSize(500.0, 200.0);
            tree.root.getChildren().setAll(created);
            return created;
        });
        waitPulses(100);
        if (pane instanceof RXZoomPane zoomPane) {
            runFx(() -> zoomPane.zoomTo(around == Around.ZOOM_PANE ? 1.0 : 1.5));
            waitPulses(60);
        }
        return pane;
    }

    private Bounds cardOnScreen(String text) {
        return tree.cell(text).localToScene(tree.cell(text).getLayoutBounds());
    }

    @ParameterizedTest
    @EnumSource(Around.class)
    void scrollToFindsTheCardOfAViewThatRunsTheOtherWay(Around around) throws Exception {
        for (NodeOrientation outside : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
            Region pane = showMixed(around, outside);
            boolean fromTheRight = outside == NodeOrientation.LEFT_TO_RIGHT;
            for (RXScrollAlignment alignment : RXScrollAlignment.values()) {
                runFx(() -> tree.view.scrollTo(tree.item("A1"), RXScrollAlignment.CENTER));
                waitPulses(40);
                runFx(() -> tree.view.scrollTo(tree.item("C2"), alignment));
                waitPulses(40);
                runFx(() -> {
                    String message = alignment + " with " + outside + " outside";
                    Bounds card = cardOnScreen("C2");
                    Bounds visible = pane.localToScene(pane.getLayoutBounds());
                    assertTrue(visible.contains(card), message + ": " + card + " in " + visible);
                    double left = card.getMinX() - visible.getMinX();
                    double right = visible.getMaxX() - card.getMaxX();
                    double start = fromTheRight ? right : left;
                    double end = fromTheRight ? left : right;
                    // A scroll bar can be on one side.
                    switch (alignment) {
                        case CENTER -> assertEquals(start, end, 20.0, message);
                        case START -> assertTrue(start < 30.0, message);
                        // Coming from the first card, the last edge is reached first.
                        case END, NEAREST -> assertTrue(end < 30.0, message);
                    }
                });
            }
            runFx(stage::close);
        }
    }

    @ParameterizedTest
    @EnumSource(Around.class)
    void theCollapsedCardStaysInAViewThatRunsTheOtherWay(Around around) throws Exception {
        for (NodeOrientation outside : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
            showMixed(around, outside);
            runFx(() -> tree.view.scrollTo(tree.item("C"), RXScrollAlignment.CENTER));
            waitPulses(40);
            Bounds before = onFx(() -> cardOnScreen("C"));
            runFx(() -> tree.item("C").setExpanded(false));
            for (int i = 0; i < 10; i++) {
                waitPulses(50);
                Bounds now = onFx(() -> cardOnScreen("C"));
                assertEquals(before.getMinX(), now.getMinX(), 1.0, "step " + i + " with " + outside + " outside");
                assertEquals(before.getMinY(), now.getMinY(), 1.0, "step " + i + " with " + outside + " outside");
            }
            runFx(stage::close);
        }
    }

    @ParameterizedTest
    @EnumSource(Around.class)
    void draggingMovesAViewThatRunsTheOtherWay(Around around) throws Exception {
        for (NodeOrientation outside : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
            Region pane = showMixed(around, outside);
            runFx(() -> {
                if (pane instanceof ScrollPane scrollPane) {
                    scrollPane.setPannable(true);
                }
                tree.view.scrollTo(tree.item("C"), RXScrollAlignment.CENTER);
            });
            waitPulses(40);
            runFx(() -> {
                double before = cardOnScreen("C").getMinX();
                tree.drag("C", -40.0, 0.0);
                assertEquals(before - 40.0, cardOnScreen("C").getMinX(), 1.0, outside + " outside");
                tree.drag("C", 70.0, 0.0);
                assertEquals(before + 30.0, cardOnScreen("C").getMinX(), 1.0, outside + " outside");
            });
            runFx(stage::close);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aZoomPaneCanDisappearMeanwhile(boolean flat) throws Exception {
        show(wide(), Duration.millis(400.0));
        RXZoomPane pane = onFx(() -> {
            RXZoomPane zoomPane = new RXZoomPane(tree.view);
            zoomPane.setMaxSize(500.0, 200.0);
            tree.root.getChildren().setAll(zoomPane);
            return zoomPane;
        });
        waitPulses(100);
        runFx(() -> pane.zoomTo(1.0));
        waitPulses(60);
        runFx(() -> tree.item("C").setExpanded(false));
        waitPulses(100);
        runFx(() -> pane.setMaxSize(flat ? 500.0 : 0.0, flat ? 0.0 : 200.0));
        waitPulses(100);
        assertNull(onFx(pane::getView));
        runFx(() -> pane.setMaxSize(500.0, 200.0));
        waitPulses(500);
        runFx(() -> {
            assertEquals("R A A1 A2 A3 A4 B B1 B2 B3 B4 C D D1 D2 D3 D4 E E1 E2 E3 E4", tree.shown());
            tree.view.scrollTo(tree.item("E4"));
        });
        waitPulses(40);
        runFx(() -> assertTrue(pane.localToScene(pane.getLayoutBounds()).contains(cardOnScreen("E4"))));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aListenerDecidesWhereTheCardGoesThatAKeySelects(boolean zoomed) throws Exception {
        show(wide(), FAST);
        Region pane = onFx(() -> {
            Region created = zoomed ? new RXZoomPane(tree.view) : new ScrollPane(tree.view);
            created.setMaxSize(500.0, 200.0);
            tree.root.getChildren().setAll(created);
            return created;
        });
        waitPulses(100);
        runFx(() -> {
            if (pane instanceof RXZoomPane zoomPane) {
                zoomPane.zoomTo(1.0);
            }
            tree.selection().select(tree.item("B"));
        });
        waitPulses(40);
        runFx(() -> tree.selection().selectedItemProperty().addListener((obs, old, item) ->
                tree.view.scrollTo(item, RXScrollAlignment.CENTER)));
        for (KeyCode code : List.of(KeyCode.RIGHT, KeyCode.RIGHT, KeyCode.LEFT)) {
            runFx(() -> tree.key(code));
            waitPulses(40);
            runFx(() -> {
                Node area = zoomed ? pane : pane.lookup(".viewport");
                Bounds visible = area.localToScene(area.getLayoutBounds());
                assertEquals(visible.getCenterX(), cardOnScreen(tree.focused()).getCenterX(), 2.0, tree.focused());
            });
        }
    }

    // Asked for before the key was pressed, and not laid out yet.
    @Test
    void aKeyLeavesNoEarlierRequestBehind() throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        runFx(() -> {
            tree.selection().select(tree.item("A"));
            tree.view.scrollTo(tree.item("E4"));
            tree.key(KeyCode.RIGHT);
        });
        waitPulses(60);
        runFx(() -> assertInViewport(pane, "B", "the card with the cursor"));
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

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theFocusCanComeWhileAScrollValueIsBound(boolean vertical) throws Exception {
        ScrollPane pane = showInScrollPane(NodeOrientation.LEFT_TO_RIGHT);
        SimpleDoubleProperty shared = new SimpleDoubleProperty(0.5);
        runFx(() -> {
            pane.setMaxSize(300.0, 80.0);
            addButtonBefore(pane);
            (vertical ? pane.vvalueProperty() : pane.hvalueProperty()).bind(shared);
            (vertical ? pane.hvalueProperty() : pane.vvalueProperty()).set(0.4);
        });
        waitPulses(100);
        runFx(this::pressTab);
        waitPulses(60);
        runFx(() -> {
            assertSame(tree.view, tree.scene.getFocusOwner());
            assertEquals(0.5, vertical ? pane.getVvalue() : pane.getHvalue());
            assertEquals(0.4, vertical ? pane.getHvalue() : pane.getVvalue(), 0.001);
            tree.item("C").getChildren().add(item("new"));
        });
        waitPulses(500);
        assertTrue(onFx(() -> tree.cell("new") != null));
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
            assertSame(tree.view, tree.scene.getFocusOwner(), "the scroll pane does not take the focus");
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
            assertSame(tree.view, tree.scene.getFocusOwner());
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
