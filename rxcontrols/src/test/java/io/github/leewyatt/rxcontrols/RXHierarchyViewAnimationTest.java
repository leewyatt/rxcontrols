package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import io.github.leewyatt.rxcontrols.RXHierarchyView.LevelAlignment;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.twoLevels;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the cards of an {@link RXHierarchyView} get to their places. */
class RXHierarchyViewAnimationTest {

    // Long enough to look at the cards on their way, and short enough to wait for.
    private static final Duration SLOW = Duration.seconds(20.0);
    private static final Duration FAST = Duration.millis(120.0);
    private static final long ON_THE_WAY = 250;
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
        show(root, Map.of(), duration);
    }

    private void show(TreeItem<String> root, Map<String, double[]> sizes, Duration duration)
            throws InterruptedException {
        runFx(() -> {
            tree = new HierarchyViewTestSupport(root, sizes);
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

    /** Where all cards are, also those on their way out. */
    private Map<String, Bounds> places() {
        Map<String, Bounds> places = new HashMap<>();
        tree.cells().forEach(cell -> places.put(cell.getItem(), tree.card(cell.getItem())));
        return places;
    }

    // Without a window, that is with a render scale of its own: the buttons, which stick out of the
    // cards, may have another size there.
    private Map<String, Bounds> placesWithoutAnimation(TreeItem<String> root, Direction direction) {
        HierarchyViewTestSupport other = new HierarchyViewTestSupport(root);
        other.view.setCollapsible(true);
        other.view.setDirection(direction);
        other.layout();
        Map<String, Bounds> places = new HashMap<>();
        other.cells().forEach(cell -> places.put(cell.getItem(), other.card(cell.getItem())));
        return places;
    }

    private void assertSettled(Direction direction) {
        assertEquals(placesWithoutAnimation(tree.view.getRoot(), direction), places());
        assertTrue(tree.cells().stream().allMatch(cell -> cell.getOpacity() == 1.0 && !cell.isMouseTransparent()));
        assertTrue(tree.connectors().stream().allMatch(line -> line.getOpacity() == 1.0));
    }

    // ==================== Movement ====================

    @Test
    void aCollapsedBranchGoesBackIntoItsCard() throws Exception {
        show(twoLevels(), SLOW);
        Map<String, Bounds> before = onFx(this::places);
        runFx(() -> {
            tree.item("A").setExpanded(false);
            tree.layout();
            assertEquals(before, places(), "nothing jumps");
        });
        waitPulses(ON_THE_WAY);
        runFx(() -> {
            RXHierarchyCell<String> leaving = tree.cell("A1");
            assertTrue(leaving.getOpacity() < 1.0 && leaving.getOpacity() > 0.0);
            assertTrue(leaving.isMouseTransparent());
            assertTrue(tree.card("A1").getMinY() < before.get("A1").getMinY());
            assertEquals(before.get("A1").getWidth(), tree.card("A1").getWidth(), 0.01);
            assertFalse(tree.view.isItemVisible(leaving.getTreeItem()));
        });
        change(() -> tree.view.setAnimated(false));
        runFx(() -> {
            assertEquals("R A B B1 B2", tree.shown());
            assertSettled(Direction.TOP_TO_BOTTOM);
        });
    }

    @Test
    void anExpandedBranchComesOutOfItsCard() throws Exception {
        TreeItem<String> root = twoLevels();
        root.getChildren().get(0).setExpanded(false);
        show(root, SLOW);
        change(() -> tree.item("A").setExpanded(true));
        runFx(() -> {
            assertEquals(0.0, tree.cell("A1").getOpacity(), 0.05);
            assertEquals(tree.card("A").getCenterX(), tree.card("A1").getCenterX(), 1.0);
            assertEquals(tree.card("A").getMaxY(), tree.card("A1").getCenterY(), 1.0);
        });
        change(() -> tree.view.setAnimated(false));
        runFx(() -> assertSettled(Direction.TOP_TO_BOTTOM));
    }

    @Test
    void aNewSiblingLeavesTheLineOfTheOthersAlone() throws Exception {
        show(twoLevels(), SLOW);
        change(() -> tree.view.getRoot().getChildren().add(1, open("C", item("C1"))));
        runFx(() -> {
            assertTrue(tree.cell("C").getOpacity() < 0.05);
            assertTrue(tree.cell("C").getViewOrder() > tree.cell("A").getViewOrder(), "behind the others");
            double bottom = tree.card("R").getMaxY();
            assertTrue(tree.connectors().stream().filter(line -> line.getOpacity() == 1.0)
                    .allMatch(line -> line.getLayoutBounds().getMinY() >= bottom - 1.0), "the bar is below the card");
        });
        change(() -> tree.view.setAnimated(false));
        runFx(() -> assertSettled(Direction.TOP_TO_BOTTOM));
    }

    @Test
    void cardsCanBeSeenWhileOthersKeepComing() throws Exception {
        show(twoLevels(), Duration.millis(300.0));
        for (int i = 0; i < 12; i++) {
            int number = i;
            change(() -> tree.item("A").getChildren().add(item("new" + number)));
            waitPulses(100);
        }
        runFx(() -> assertTrue(tree.cell("new0").getOpacity() > 0.9, () -> "" + tree.cell("new0").getOpacity()));
    }

    @Test
    void reversingStartsFromWhatIsSeen() throws Exception {
        show(twoLevels(), Duration.seconds(2.0));
        change(() -> tree.item("A").setExpanded(false));
        waitPulses(700);
        runFx(() -> {
            Map<String, Bounds> before = places();
            double opacity = tree.cell("A1").getOpacity();
            RXHierarchyCell<String> cell = tree.cell("A1");
            assertTrue(opacity < 0.95);
            tree.item("A").setExpanded(true);
            tree.layout();
            for (Map.Entry<String, Bounds> place : places().entrySet()) {
                assertEquals(before.get(place.getKey()).getMinX(), place.getValue().getMinX(), 0.5, place.getKey());
                assertEquals(before.get(place.getKey()).getMinY(), place.getValue().getMinY(), 0.5, place.getKey());
            }
            assertSame(cell, tree.cell("A1"));
            assertEquals(opacity, cell.getOpacity(), 0.02);
            assertFalse(cell.isMouseTransparent());
            tree.view.setAnimated(false);
            tree.layout();
            assertSettled(Direction.TOP_TO_BOTTOM);
        });
    }

    @Test
    void whateverComesInBetweenEndsInTheRightPlace() throws Exception {
        show(twoLevels(), FAST);
        change(() -> tree.view.setDirection(Direction.LEFT_TO_RIGHT));
        waitPulses(40);
        change(() -> tree.item("B").setExpanded(false));
        waitPulses(40);
        change(() -> tree.view.setDirection(Direction.BOTTOM_TO_TOP));
        waitPulses(40);
        change(() -> {
            tree.item("A").getChildren().remove(tree.item("A2"));
            tree.view.getRoot().getChildren().add(1, open("C", item("C1")));
        });
        waitPulses(40);
        change(() -> tree.item("B").setExpanded(true));
        waitPulses(FAST_DONE);
        runFx(() -> {
            assertEquals("R A A1 C C1 B B1 B2", tree.shown());
            assertSettled(Direction.BOTTOM_TO_TOP);
            assertEquals(8, tree.view.lookupAll(".connector").size());
        });
    }

    @Test
    void theCardsGlideToAnotherPlaceOnTheirLevel() throws Exception {
        show(twoLevels(), Map.of("B1", new double[]{100.0, 120.0}), Duration.seconds(2.0));
        Map<String, Bounds> before = onFx(this::places);
        runFx(() -> {
            tree.view.setLevelAlignment(LevelAlignment.LEAF_SIDE);
            tree.layout();
            assertEquals(before, places(), "nothing jumps");
        });
        waitPulses(1000);
        runFx(() -> {
            double moved = tree.card("A1").getMinY() - before.get("A1").getMinY();
            assertTrue(moved > 1.0 && moved < 79.0, "" + moved);
            assertEquals(before.get("B1"), tree.card("B1"));
        });
        change(() -> tree.view.setAnimated(false));
        runFx(() -> {
            assertEquals(before.get("A1").getMinY() + 80.0, tree.card("A1").getMinY(), 0.01);
            assertEquals(tree.card("B1").getMaxY(), tree.card("A1").getMaxY(), 0.01);
        });
    }

    @Test
    void theLinesStayWhenTheLongestCardOfALevelGoes() throws Exception {
        show(twoLevels(), Map.of("B1", new double[]{100.0, 120.0}), Duration.seconds(2.0));
        change(() -> {
            tree.view.setAnimated(false);
            tree.view.setLevelAlignment(LevelAlignment.CENTER);
        });
        double level = onFx(() -> tree.card("B1").getMinY());
        change(() -> {
            tree.view.setAnimated(true);
            tree.item("B").setExpanded(false);
        });
        waitPulses(1000);
        runFx(() -> {
            double inset = tree.card("A1").getMinY() - level;
            assertTrue(inset > 1.0 && inset < 39.0, "" + inset);
            double x = (tree.card("A1").getCenterX() * 3.0 + tree.card("A2").getCenterX()) / 4.0;
            assertTrue(tree.isLineAt(x, level - 24.0), "the bar has moved");
        });
        change(() -> tree.view.setAnimated(false));
        runFx(() -> assertEquals(level, tree.card("A1").getMinY(), 0.01));
    }

    // Buttons on A and what is below it, which tell what they were pressed for.
    private List<String> showButtons() throws InterruptedException {
        List<String> pressed = new ArrayList<>();
        show(twoLevels(), SLOW);
        change(() -> tree.view.setCellFactory(view -> new RXHierarchyCell<>() {

            private final Button button = new Button("Contact");

            {
                button.setOnAction(event -> pressed.add(getItem()));
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || !item.startsWith("A") ? null : button);
            }
        }));
        return pressed;
    }

    // Also of a view that is no tab stop, because its cards are.
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aCardThatLeavesLosesTheFocus(boolean tabStop) throws Exception {
        showButtons();
        change(() -> {
            tree.view.setFocusTraversable(tabStop);
            tree.cell("A").getGraphic().requestFocus();
        });
        change(() -> tree.view.getRoot().getChildren().remove(tree.item("A")));
        runFx(() -> {
            assertTrue(tree.cell("A") != null, "on its way out");
            assertSame(tree.view, tree.scene.getFocusOwner());
            tree.view.getRoot().getChildren().add(0, open("A", item("A1")));
            tree.view.setAnimated(false);
            tree.layout();
            tree.scene.getFocusOwner().fireEvent(TreeViewTestSupport.keyEvent(KeyCode.TAB, ""));
            assertSame(tree.cell("A").getGraphic(), tree.scene.getFocusOwner());
        });
    }

    @Test
    void theFocusDoesNotGoToACardThatLeaves() throws Exception {
        List<String> pressed = showButtons();
        change(() -> tree.view.requestFocus());
        change(() -> tree.view.getRoot().getChildren().remove(tree.item("A")));
        waitPulses(ON_THE_WAY);
        runFx(() -> {
            assertTrue(tree.cell("A").getOpacity() < 1.0);
            tree.scene.getFocusOwner().fireEvent(TreeViewTestSupport.keyEvent(KeyCode.TAB, ""));
            assertSame(tree.view, tree.scene.getFocusOwner());
        });
        change(() -> {
            tree.view.getRoot().getChildren().add(0, open("A", item("A1")));
            tree.view.setAnimated(false);
        });
        runFx(() -> {
            tree.scene.getFocusOwner().fireEvent(TreeViewTestSupport.keyEvent(KeyCode.TAB, ""));
            assertSame(tree.cell("A").getGraphic(), tree.scene.getFocusOwner());
            ((Button) tree.scene.getFocusOwner()).fire();
            assertEquals(List.of("A"), pressed);
        });
    }

    @Test
    void anotherRootFadesInWhileTheOldOneFadesOut() throws Exception {
        show(twoLevels(), FAST);
        change(() -> tree.view.setDirection(Direction.LEFT_TO_RIGHT));
        waitPulses(40);
        change(() -> tree.view.setRoot(open("X", item("Y"))));
        waitPulses(FAST_DONE);
        runFx(() -> {
            assertEquals("X Y", tree.shown());
            assertSettled(Direction.LEFT_TO_RIGHT);
        });
        change(() -> tree.view.setRoot(null));
        waitPulses(FAST_DONE);
        runFx(() -> assertTrue(tree.cells().isEmpty()));
    }

    @Test
    void aSkinRemovedOnTheWayStopsEverything() throws Exception {
        show(twoLevels(), FAST);
        change(() -> tree.item("A").setExpanded(false));
        waitPulses(40);
        List<RXHierarchyCell<String>> cells = onFx(tree::cells);
        runFx(() -> tree.view.setSkin(null));
        waitPulses(FAST_DONE);
        runFx(() -> cells.forEach(cell -> {
            assertNull(cell.getTreeItem());
            assertNull(cell.getParent());
        }));
    }

    @Test
    void aHiddenViewIsAlreadyThereWhenItIsShownAgain() throws Exception {
        show(twoLevels(), SLOW);
        runFx(() -> {
            tree.view.setVisible(false);
            tree.item("A").setExpanded(false);
            tree.layout();
            assertSettled(Direction.TOP_TO_BOTTOM);
        });
    }

    @Test
    void theSceneCanChangeOnTheWay() throws Exception {
        show(twoLevels(), FAST);
        change(() -> tree.item("A").setExpanded(false));
        waitPulses(40);
        runFx(() -> {
            tree.root.getChildren().clear();
            StackPane other = new StackPane(tree.view);
            stage.setScene(new Scene(other, 800.0, 600.0));
        });
        waitPulses(FAST_DONE);
        runFx(() -> assertEquals("R A B B1 B2", tree.shown()));
    }
}
