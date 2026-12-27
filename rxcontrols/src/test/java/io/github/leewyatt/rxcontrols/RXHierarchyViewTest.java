package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import io.github.leewyatt.rxcontrols.RXHierarchyView.LevelAlignment;
import io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems;
import io.github.leewyatt.rxcontrols.skins.RXHierarchyViewSkin;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.event.Event;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Path;
import javafx.scene.text.Font;
import javafx.util.Duration;
import javafx.util.StringConverter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.is;
import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.twoLevels;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The properties of an {@link RXHierarchyView}, where its cards and lines are, and its life cycle. */
class RXHierarchyViewTest {

    private static final Map<String, double[]> SIZES = Map.of(
            "R", new double[]{132, 56}, "A", new double[]{96, 44}, "B", new double[]{230, 86},
            "A1", new double[]{190, 62}, "A2", new double[]{76, 40},
            "B1", new double[]{108, 110}, "B2", new double[]{202, 48});

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        HierarchyViewTestSupport.startToolkit();
        SpatialViewTestSupport.collectErrors();
    }

    @AfterEach
    void noErrors() throws InterruptedException {
        SpatialViewTestSupport.assertNoErrors();
    }

    @AfterAll
    static void stopCollecting() throws InterruptedException {
        SpatialViewTestSupport.stopCollecting();
    }

    // ==================== Properties ====================

    @Test
    void defaults() throws Exception {
        runFx(() -> {
            RXHierarchyView<String> view = new RXHierarchyView<>();
            assertNull(view.getRoot());
            assertTrue(view.isShowRoot());
            assertFalse(view.isCollapsible());
            assertEquals(Direction.TOP_TO_BOTTOM, view.getDirection());
            assertEquals(24.0, view.getSiblingGap());
            assertEquals(40.0, view.getBranchGap());
            assertEquals(48.0, view.getLevelGap());
            assertEquals(LevelAlignment.ROOT_SIDE, view.getLevelAlignment());
            assertEquals(6.0, view.getConnectorRadius());
            assertTrue(view.isAnimated());
            assertEquals(Duration.millis(300.0), view.getAnimationDuration());
            assertNull(view.getFocusedItem());
            assertTrue(view.isFocusTraversable());
        });
    }

    @Test
    void everyStyleablePropertyCanBeSetFromCss() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setAnimated(true);
            RXHierarchyView<String> styled = new RXHierarchyView<>(twoLevels());
            styled.setStyle("-rx-direction: left-to-right; -rx-sibling-gap: 1; -rx-branch-gap: 2; -rx-level-gap: 3;"
                    + "-rx-level-alignment: leaf-side; -rx-connector-radius: 4; -fx-animated: false; -rx-animation-duration: 50ms;");
            tree.root.getChildren().setAll(styled);
            tree.layout();
            assertEquals(Direction.LEFT_TO_RIGHT, styled.getDirection());
            assertEquals(1.0, styled.getSiblingGap());
            assertEquals(2.0, styled.getBranchGap());
            assertEquals(3.0, styled.getLevelGap());
            assertEquals(LevelAlignment.LEAF_SIDE, styled.getLevelAlignment());
            assertEquals(4.0, styled.getConnectorRadius());
            assertFalse(styled.isAnimated());
            assertEquals(Duration.millis(50.0), styled.getAnimationDuration());
            assertTrue(is(styled, "left-to-right"));
            assertFalse(is(styled, "top-to-bottom"));

            List<String> names = new ArrayList<>();
            for (CssMetaData<? extends Styleable, ?> data : RXHierarchyView.getClassCssMetaData()) {
                names.add(data.getProperty());
            }
            assertTrue(names.containsAll(List.of("-rx-direction", "-rx-sibling-gap", "-rx-branch-gap", "-rx-level-gap",
                    "-rx-level-alignment", "-rx-connector-radius", "-fx-animated", "-rx-animation-duration")));
        });
    }

    @Test
    void unusableValuesFallBack() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            double height = tree.content().prefHeight(-1);
            tree.view.setDirection(null);
            tree.view.setLevelAlignment(null);
            tree.view.setLevelGap(Double.NaN);
            tree.view.setSiblingGap(-20.0);
            tree.view.setBranchGap(Double.POSITIVE_INFINITY);
            tree.view.setConnectorRadius(-3.0);
            tree.view.setAnimated(true);
            tree.view.setAnimationDuration(null);
            tree.layout();
            assertEquals(height - 2 * 48.0, tree.content().prefHeight(-1), 0.01);
            assertEquals(400.0, tree.content().prefWidth(-1), 0.01);
            assertTrue(is(tree.view, "top-to-bottom"));
        });
    }

    // ==================== Geometry ====================

    @ParameterizedTest
    @EnumSource(Direction.class)
    void cardsOfAnySizeStandApartInEveryDirection(Direction direction) throws Exception {
        runFx(() -> {
            for (NodeOrientation orientation : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
                HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels(), SIZES);
                tree.root.setNodeOrientation(orientation);
                tree.view.setLevelGap(56.0);
                tree.view.setDirection(direction);
                tree.layout();

                Map<String, Bounds> places = placesOnScreen(tree);
                assertApart(places);
                assertGrows(direction, places, "R", "A", 56.0);
                assertGrows(direction, places, "R", "B", 56.0);
                assertGrows(direction, places, "A", "A2", 56.0);
                assertGrows(direction, places, "B", "B1", 56.0);
                assertInside(tree);
                assertLinesPassNoCard(tree);
            }
        });
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void theCardsOfALevelLineUpWhereTheyAreAligned(Direction direction) throws Exception {
        runFx(() -> {
            for (NodeOrientation orientation : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
                HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels(), SIZES);
                tree.root.setNodeOrientation(orientation);
                tree.view.setDirection(direction);
                tree.layout();
                double width = tree.view.prefWidth(-1);
                double height = tree.view.prefHeight(-1);
                for (LevelAlignment alignment : LevelAlignment.values()) {
                    tree.view.setLevelAlignment(alignment);
                    tree.layout();
                    String message = alignment + " in " + orientation;

                    Map<String, Bounds> places = placesOnScreen(tree);
                    assertLineUp(direction, alignment, places, List.of("A", "B"), message);
                    assertLineUp(direction, alignment, places, List.of("A1", "A2", "B1", "B2"), message);
                    assertApart(places);
                    assertInside(tree);
                    assertLinesPassNoCard(tree);
                    assertLinesTurnBetweenTheLevels(tree, direction, places, message);
                    assertEquals(width, tree.view.prefWidth(-1), 0.01, message);
                    assertEquals(height, tree.view.prefHeight(-1), 0.01, message);
                }
            }
        });
    }

    // The first and the last card of the lower level are shorter than their neighbors.
    @ParameterizedTest
    @EnumSource(Direction.class)
    void largeCornersStayBetweenTheLevels(Direction direction) throws Exception {
        runFx(() -> {
            Map<String, double[]> sizes = Map.of("A1", new double[]{40.0, 40.0}, "A2", new double[]{160.0, 160.0},
                    "B1", new double[]{160.0, 160.0}, "B2", new double[]{40.0, 40.0});
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels(), sizes);
            tree.view.setDirection(direction);
            tree.view.setLevelGap(24.0);
            tree.view.setConnectorRadius(120.0);
            for (LevelAlignment alignment : LevelAlignment.values()) {
                tree.view.setLevelAlignment(alignment);
                tree.layout();
                assertLinesPassNoCard(tree);
                Map<String, Bounds> places = placesOnScreen(tree);
                double level = startAlong(direction, places.get("A2"));
                for (String text : List.of("A1", "A2", "B1", "B2")) {
                    Bounds card = places.get(text);
                    Point2D into = switch (direction) {
                        case TOP_TO_BOTTOM -> new Point2D(card.getCenterX(), level - 1.0);
                        case BOTTOM_TO_TOP -> new Point2D(card.getCenterX(), 1.0 - level);
                        case LEFT_TO_RIGHT -> new Point2D(level - 1.0, card.getCenterY());
                        case RIGHT_TO_LEFT -> new Point2D(1.0 - level, card.getCenterY());
                    };
                    Point2D inContent = tree.content().sceneToLocal(into);
                    assertTrue(tree.isLineAt(inContent.getX(), inContent.getY()), text + " " + alignment);
                }
            }
        });
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    void largeCornersLeaveTheNextLineConnected(Direction direction) throws Exception {
        runFx(() -> {
            Map<String, double[]> sizes = new HashMap<>();
            TreeItem<String> root = open("R");
            for (String text : List.of("1", "2", "3", "4", "5")) {
                sizes.put(text, new double[]{40.0, 20.0});
                root.getChildren().add(item(text));
            }
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(root, sizes);
            tree.view.setDirection(direction);
            tree.view.setSiblingGap(4.0);
            tree.view.setLevelGap(240.0);
            tree.view.setConnectorRadius(200.0);
            tree.layout();
            Bounds middle = tree.cell("3").getBoundsInParent();
            for (String text : List.of("2", "4")) {
                Bounds card = tree.cell(text).getBoundsInParent();
                double x = card.getCenterX() + 3.0 * Math.signum(middle.getCenterX() - card.getCenterX());
                double y = card.getCenterY() + 3.0 * Math.signum(middle.getCenterY() - card.getCenterY());
                Point2D bar = switch (direction) {
                    case TOP_TO_BOTTOM -> new Point2D(x, card.getMinY() - 120.0);
                    case BOTTOM_TO_TOP -> new Point2D(x, card.getMaxY() + 120.0);
                    case LEFT_TO_RIGHT -> new Point2D(card.getMinX() - 120.0, y);
                    case RIGHT_TO_LEFT -> new Point2D(card.getMaxX() + 120.0, y);
                };
                assertTrue(tree.isLineAt(bar.getX(), bar.getY()), text);
            }
        });
    }

    // From the root to the leaves, whatever side of the screen the root is on.
    private static double startAlong(Direction direction, Bounds card) {
        return switch (direction) {
            case TOP_TO_BOTTOM -> card.getMinY();
            case BOTTOM_TO_TOP -> -card.getMaxY();
            case LEFT_TO_RIGHT -> card.getMinX();
            case RIGHT_TO_LEFT -> -card.getMaxX();
        };
    }

    private static double endAlong(Direction direction, Bounds card) {
        return switch (direction) {
            case TOP_TO_BOTTOM -> card.getMaxY();
            case BOTTOM_TO_TOP -> -card.getMinY();
            case LEFT_TO_RIGHT -> card.getMaxX();
            case RIGHT_TO_LEFT -> -card.getMinX();
        };
    }

    private static void assertLineUp(Direction direction, LevelAlignment alignment, Map<String, Bounds> places,
                                     List<String> level, String message) {
        double start = level.stream().mapToDouble(text -> startAlong(direction, places.get(text))).min().orElseThrow();
        double end = level.stream().mapToDouble(text -> endAlong(direction, places.get(text))).max().orElseThrow();
        for (String text : level) {
            double before = startAlong(direction, places.get(text)) - start;
            double behind = end - endAlong(direction, places.get(text));
            switch (alignment) {
                case ROOT_SIDE -> assertEquals(0.0, before, 0.01, text + " " + message);
                // Whole pixels
                case CENTER -> assertEquals(before, behind, 1.01, text + " " + message);
                case LEAF_SIDE -> assertEquals(0.0, behind, 0.01, text + " " + message);
            }
        }
    }

    // Also the line of a parent whose children are all shorter than others on their level.
    private static void assertLinesTurnBetweenTheLevels(HierarchyViewTestSupport tree, Direction direction,
                                                        Map<String, Bounds> places, String message) {
        double turn = List.of("A1", "A2", "B1", "B2").stream()
                .mapToDouble(text -> startAlong(direction, places.get(text))).min().orElseThrow() - 24.0;
        for (String[] siblings : new String[][]{{"A1", "A2"}, {"B1", "B2"}}) {
            Bounds one = places.get(siblings[0]);
            Bounds other = places.get(siblings[1]);
            Point2D between = switch (direction) {
                case TOP_TO_BOTTOM -> new Point2D((one.getCenterX() * 3.0 + other.getCenterX()) / 4.0, turn);
                case BOTTOM_TO_TOP -> new Point2D((one.getCenterX() * 3.0 + other.getCenterX()) / 4.0, -turn);
                case LEFT_TO_RIGHT -> new Point2D(turn, (one.getCenterY() * 3.0 + other.getCenterY()) / 4.0);
                case RIGHT_TO_LEFT -> new Point2D(-turn, (one.getCenterY() * 3.0 + other.getCenterY()) / 4.0);
            };
            Point2D inContent = tree.content().sceneToLocal(between);
            assertTrue(tree.isLineAt(inContent.getX(), inContent.getY()),
                    "the line to " + siblings[0] + " " + message);
        }
    }

    @Test
    void severalDirectionsLaterEverythingIsBackInPlace() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels(), SIZES);
            Map<String, Bounds> before = placesOnScreen(tree);
            for (Direction direction : List.of(Direction.LEFT_TO_RIGHT, Direction.BOTTOM_TO_TOP,
                    Direction.RIGHT_TO_LEFT, Direction.LEFT_TO_RIGHT, Direction.TOP_TO_BOTTOM)) {
                tree.view.setDirection(direction);
                tree.layout();
                assertEquals("R A A1 A2 B B1 B2", tree.shown());
            }
            assertEquals(before, placesOnScreen(tree));
        });
    }

    private static Map<String, Bounds> placesOnScreen(HierarchyViewTestSupport tree) {
        Map<String, Bounds> places = new HashMap<>();
        for (RXHierarchyCell<String> cell : tree.cells()) {
            places.put(cell.getItem(), cell.localToScene(cell.getLayoutBounds()));
        }
        return places;
    }

    private static void assertApart(Map<String, Bounds> places) {
        List<String> texts = new ArrayList<>(places.keySet());
        for (int i = 0; i < texts.size(); i++) {
            for (int k = i + 1; k < texts.size(); k++) {
                Bounds one = places.get(texts.get(i));
                Bounds other = places.get(texts.get(k));
                Bounds around = new BoundingBox(one.getMinX() - 23.9, one.getMinY() - 23.9,
                        one.getWidth() + 47.8, one.getHeight() + 47.8);
                assertFalse(around.intersects(other), texts.get(i) + " and " + texts.get(k));
            }
        }
    }

    private static void assertGrows(Direction direction, Map<String, Bounds> places, String from, String to,
                                    double gap) {
        Bounds parent = places.get(from);
        Bounds child = places.get(to);
        double distance = switch (direction) {
            case TOP_TO_BOTTOM -> child.getMinY() - parent.getMaxY();
            case BOTTOM_TO_TOP -> parent.getMinY() - child.getMaxY();
            case LEFT_TO_RIGHT -> child.getMinX() - parent.getMaxX();
            case RIGHT_TO_LEFT -> parent.getMinX() - child.getMaxX();
        };
        assertTrue(distance >= gap - 0.01, from + " to " + to + ": " + distance);
    }

    private static void assertInside(HierarchyViewTestSupport tree) {
        Bounds content = tree.content().getLayoutBounds();
        for (RXHierarchyCell<String> cell : tree.cells()) {
            assertTrue(content.contains(cell.getBoundsInParent()), cell.getItem());
        }
    }

    // A line may only touch the cards it connects, and those at their edge.
    private static void assertLinesPassNoCard(HierarchyViewTestSupport tree) {
        List<Path> connectors = tree.connectors();
        assertEquals(3, connectors.size());
        for (Path connector : connectors) {
            for (RXHierarchyCell<String> cell : tree.cells()) {
                Bounds card = cell.getBoundsInParent();
                for (double x = card.getMinX() + 2.0; x < card.getMaxX() - 2.0; x += 4.0) {
                    for (double y = card.getMinY() + 2.0; y < card.getMaxY() - 2.0; y += 4.0) {
                        assertFalse(connector.contains(x, y), "a line crosses " + cell.getItem());
                    }
                }
            }
        }
    }

    @Test
    void theLinesEndAtTheEdgesOfTheCards() throws Exception {
        runFx(() -> {
            for (Direction direction : Direction.values()) {
                HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels(), SIZES);
                tree.view.setDirection(direction);
                tree.layout();
                for (Path connector : tree.connectors()) {
                    Bounds line = connector.getLayoutBounds();
                    double length = direction == Direction.TOP_TO_BOTTOM || direction == Direction.BOTTOM_TO_TOP
                            ? line.getHeight() : line.getWidth();
                    assertTrue(length >= 48.0 - 0.01, direction + " " + length);
                }
            }
        });
    }

    @Test
    void theViewIsAsLargeAsTheCardsNeed() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            // 4 cards of 100, 24 between siblings, 40 between branches
            Insets padding = tree.view.getInsets();
            assertEquals(488.0 + padding.getLeft() + padding.getRight(), tree.view.prefWidth(-1), 0.01);
            assertEquals(3 * 40.0 + 2 * 48.0 + padding.getTop() + padding.getBottom(), tree.view.prefHeight(-1), 0.01);
            assertEquals(tree.view.prefWidth(-1), tree.view.minWidth(-1), 0.01);
            assertEquals(tree.view.prefHeight(-1), tree.view.minHeight(-1), 0.01);
            // More room: the root stays at its edge, and the rest is centered.
            assertEquals(0.0, tree.card("R").getMinY(), 0.01);
            assertEquals(tree.content().getLayoutBounds().getWidth() / 2.0, tree.card("R").getCenterX(), 1.0);
        });
    }

    @Test
    void aCardThatGrowsMovesTheOthersAtOnce() throws Exception {
        runFx(() -> {
            TreeItem<String> root = twoLevels();
            RXHierarchyView<String> view = new RXHierarchyView<>(root);
            StackPane pane = new StackPane(view);
            view.setCellFactory(owner -> new WrappingCell());
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(item("unused"));
            tree.root.getChildren().setAll(pane);
            tree.layout();
            Bounds before = cellOf(view, "A").getBoundsInParent();
            double below = cellOf(view, "A1").getBoundsInParent().getMinY();

            cellOf(view, "A").message.setText("A longer text that needs several lines in a card of this width");
            tree.layout();
            Bounds after = cellOf(view, "A").getBoundsInParent();
            assertEquals(before.getWidth(), after.getWidth(), 0.01);
            assertTrue(after.getHeight() > before.getHeight() + 20.0);
            assertEquals(cellOf(view, "A").prefHeight(after.getWidth()), after.getHeight(), 1.0);
            assertEquals(below + after.getHeight() - before.getHeight(),
                    cellOf(view, "A1").getBoundsInParent().getMinY(), 0.01);

            cellOf(view, "A").message.setFont(Font.font(24.0));
            tree.layout();
            assertTrue(cellOf(view, "A").getBoundsInParent().getHeight() > after.getHeight() + 20.0);
        });
    }

    private static final class WrappingCell extends RXHierarchyCell<String> {

        private final Label message = new Label();
        private final VBox card = new VBox(4.0, message, new Button("Open"));

        private WrappingCell() {
            message.setWrapText(true);
            card.setPrefWidth(120.0);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (!empty) {
                message.setText(item);
                setGraphic(card);
            }
        }
    }

    private static WrappingCell cellOf(RXHierarchyView<String> view, String text) {
        return (WrappingCell) view.lookupAll(".rx-hierarchy-cell").stream()
                .filter(node -> text.equals(((RXHierarchyCell<?>) node).getItem())).findFirst().orElseThrow();
    }

    // ==================== Items and cells ====================

    @Test
    void theWholeTreeIsShownAlthoughItsItemsAreCollapsed() throws Exception {
        runFx(() -> {
            Circle icon = new Circle(4.0);
            TreeItem<String> root = closed("R", closed("A", item("A1")), item("B"));
            root.getChildren().get(1).setGraphic(icon);
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(root);
            tree.view.setCellFactory(null);
            tree.layout();
            assertEquals("R A A1 B", tree.shown());
            assertEquals("A", tree.cell("A").getText());
            assertSame(icon, tree.cell("B").getGraphic());
            assertFalse(root.isExpanded());
            assertFalse(is(tree.cell("A"), "branch"), "nothing to collapse");
            assertFalse(tree.arrow("A").isVisible());

            tree.view.setCollapsible(true);
            tree.layout();
            assertEquals("R", tree.shown());
            assertTrue(is(tree.cell("R"), "branch"));
            assertFalse(is(tree.cell("R"), "expanded"));
            assertTrue(tree.arrow("R").isVisible());
            assertFalse(tree.view.isItemVisible(tree.item("A")));

            tree.view.expandToLevel(1);
            tree.layout();
            assertEquals("R A B", tree.shown());
            tree.view.expandAll();
            tree.layout();
            assertEquals("R A A1 B", tree.shown());
            assertFalse(tree.arrow("B").isVisible());
            tree.view.collapseAll();
            tree.layout();
            assertEquals("R", tree.shown());
            tree.view.setCollapsible(false);
            tree.layout();
            assertEquals("R A A1 B", tree.shown());
        });
    }

    @Test
    void withoutTheRootEveryBranchStandsOnItsOwn() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setShowRoot(false);
            tree.layout();
            assertEquals("A A1 A2 B B1 B2", tree.shown());
            assertEquals(0.0, tree.card("A").getMinY(), 0.01);
            assertEquals(0.0, tree.card("B").getMinY(), 0.01);
            assertEquals(2, tree.connectors().size());
        });
    }

    @Test
    void changesOfTheTreeAreShown() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            RXHierarchyCell<String> kept = tree.cell("A1");
            tree.item("A").getChildren().remove(tree.item("A2"));
            tree.layout();
            assertEquals("R A A1 B B1 B2", tree.shown());
            assertEquals(tree.card("A").getCenterX(), tree.card("A1").getCenterX(), 0.01);
            assertSame(kept, tree.cell("A1"));

            tree.item("A").getChildren().add(0, open("A0", item("x")));
            tree.item("B").setValue("B*");
            tree.layout();
            assertEquals("R A A0 x A1 B* B1 B2", tree.shown());
            assertSame(kept, tree.cell("A1"));
            assertEquals(4, tree.connectors().size());

            tree.item("B*").getChildren().setAll(tree.item("B2"), tree.item("B1"));
            tree.layout();
            assertEquals("R A A0 x A1 B* B2 B1", tree.shown());
            assertTrue(tree.card("B2").getMaxX() < tree.card("B1").getMinX());

            tree.view.setRoot(open("other", item("one")));
            tree.layout();
            assertEquals("other one", tree.shown());
            assertEquals(1, tree.connectors().size());
        });
    }

    @Test
    void theButtonComesAndGoesWithTheChildren() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            assertFalse(tree.arrow("A").isVisible());
            tree.view.setCollapsible(true);
            tree.layout();
            assertTrue(tree.arrow("A").isVisible());
            assertFalse(tree.arrow("A1").isVisible());

            tree.item("A1").getChildren().add(item("x"));
            tree.item("B").getChildren().clear();
            tree.layout();
            assertTrue(tree.arrow("A1").isVisible());
            assertFalse(tree.arrow("B").isVisible());

            tree.view.setCollapsible(false);
            tree.layout();
            assertFalse(tree.arrow("A").isVisible());
        });
    }

    @Test
    void whatChangesWhileAnItemIsOutOfTheTreeIsShown() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            TreeItem<String> item = tree.item("A1");
            tree.item("A").getChildren().remove(item);
            item.setValue("Z");
            tree.item("A").getChildren().add(item);
            tree.layout();
            assertEquals("R A A2 Z B B1 B2", tree.shown());

            TreeItem<String> root = tree.view.getRoot();
            tree.view.setRoot(null);
            item.setValue("Y");
            tree.view.setRoot(root);
            tree.layout();
            assertEquals("R A A2 Y B B1 B2", tree.shown());
        });
    }

    @Test
    void refreshShowsWhatChangedInsideOfAValue() throws Exception {
        runFx(() -> {
            StringBuilder name = new StringBuilder("before");
            RXHierarchyView<StringBuilder> view = new RXHierarchyView<>(new TreeItem<>(name));
            StackPane root = new StackPane(view);
            root.setPrefSize(400.0, 300.0);
            new Scene(root);
            root.applyCss();
            root.layout();
            RXHierarchyCell<?> cell = (RXHierarchyCell<?>) view.lookup(".rx-hierarchy-cell");
            assertEquals("before", cell.getText());
            double width = cell.getWidth();
            name.replace(0, name.length(), "after it was renamed");
            view.refresh();
            root.layout();
            assertEquals("after it was renamed", cell.getText());
            assertTrue(cell.getWidth() > width);
        });
    }

    @Test
    void aCardThatSetsAnotherSizeGetsIt() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            double gap = tree.card("A2").getMinX() - tree.card("A1").getMaxX();
            tree.cell("A1").setPrefSize(180.0, 70.0);
            tree.layout();
            assertEquals(180.0, tree.card("A1").getWidth());
            assertEquals(70.0, tree.card("A1").getHeight());
            assertEquals(gap, tree.card("A2").getMinX() - tree.card("A1").getMaxX(), 0.5);

            tree.cell("B1").setMinWidth(150.0);
            tree.layout();
            assertEquals(150.0, tree.card("B1").getWidth());
        });
    }

    @Test
    void whatIsTypedOnACardStaysWhenAnotherCardComes() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setCellFactory(view -> new RXHierarchyCell<>() {

                private final TextField field = new TextField();

                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    field.setText(empty ? null : item);
                    setGraphic(empty ? null : field);
                }
            });
            tree.layout();
            TextField field = (TextField) tree.cell("A1").getGraphic();
            field.setText("typed");
            tree.item("A").getChildren().add(0, item("new"));
            tree.layout();
            assertSame(field, tree.cell("A1").getGraphic());
            assertEquals("typed", field.getText());
            assertEquals("new", ((TextField) tree.cell("new").getGraphic()).getText());
        });
    }

    @Test
    void onlyTheCardOfTheItemThatChangedIsUpdated() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            List<String> updated = new ArrayList<>();
            tree.view.setCellFactory(view -> new RXHierarchyCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty ? null : item);
                    updated.add(item);
                }
            });
            tree.layout();
            updated.clear();

            tree.item("B").setValue("renamed");
            tree.layout();
            assertEquals(List.of("renamed"), updated);
            assertEquals("renamed", tree.cell("renamed").getText());

            updated.clear();
            tree.item("A1").setGraphic(new Circle(4.0));
            tree.layout();
            assertEquals(List.of("A1"), updated);

            // The way to say that something inside of the value has changed, without another value.
            updated.clear();
            TreeItem<String> item = tree.item("A2");
            Event.fireEvent(item, new TreeItem.TreeModificationEvent<>(TreeItem.<String>valueChangedEvent(), item));
            tree.layout();
            assertEquals(List.of("A2"), updated);

            updated.clear();
            tree.view.refresh();
            tree.layout();
            assertEquals(List.of("R", "A", "A1", "A2", "renamed", "B1", "B2"), updated);
        });
    }

    @Test
    void cellsAreUsedAgainAndForgetTheirItem() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.selection().select(tree.item("A1"));
            RXHierarchyCell<String> cell = tree.cell("A1");
            tree.item("A").getChildren().remove(0);
            tree.layout();
            assertNull(cell.getTreeItem());
            assertTrue(cell.isEmpty());
            assertFalse(cell.isSelected());
            assertNull(cell.getParent());

            tree.item("B").getChildren().add(item("new"));
            tree.layout();
            assertSame(cell, tree.cell("new"));
            assertFalse(is(cell, "selected"));
            assertEquals(1.0, cell.getOpacity());
            assertFalse(cell.isMouseTransparent());
        });
    }

    @Test
    void theConverterAndAnotherFactoryUpdateTheCards() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setCellFactory(null);
            tree.layout();
            double width = tree.card("A1").getWidth();
            tree.view.setConverter(new StringConverter<>() {
                @Override
                public String toString(String value) {
                    return "Department " + value;
                }

                @Override
                public String fromString(String text) {
                    throw new UnsupportedOperationException();
                }
            });
            tree.layout();
            assertEquals("Department A1", tree.cell("A1").getText());
            assertTrue(tree.card("A1").getWidth() > width + 30.0);

            RXHierarchyCell<String> before = tree.cell("A1");
            tree.view.setCellFactory(view -> new WrappingCell());
            tree.layout();
            assertNotSame(before, tree.cell("A1"));
            assertEquals("R A A1 A2 B B1 B2", tree.shown());
            assertEquals(7, tree.view.lookupAll(".rx-hierarchy-cell").size());
        });
    }

    @Test
    void theArrowPointsWhereTheChildrenAppear() throws Exception {
        runFx(() -> {
            for (NodeOrientation orientation : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
                for (Direction direction : Direction.values()) {
                    HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
                    tree.root.setNodeOrientation(orientation);
                    tree.view.setCollapsible(true);
                    tree.view.setDirection(direction);
                    tree.layout();
                    Bounds card = tree.cell("A").localToScene(tree.cell("A").getLayoutBounds());
                    Bounds arrow = tree.arrow("A").localToScene(tree.arrow("A").getLayoutBounds());
                    double[] edge = switch (direction) {
                        case TOP_TO_BOTTOM -> new double[]{card.getCenterX(), card.getMaxY()};
                        case BOTTOM_TO_TOP -> new double[]{card.getCenterX(), card.getMinY()};
                        case LEFT_TO_RIGHT -> new double[]{card.getMaxX(), card.getCenterY()};
                        case RIGHT_TO_LEFT -> new double[]{card.getMinX(), card.getCenterY()};
                    };
                    assertEquals(edge[0], arrow.getCenterX(), 1.0, orientation + " " + direction);
                    assertEquals(edge[1], arrow.getCenterY(), 1.0, orientation + " " + direction);
                }
            }
        });
    }

    @Test
    void theArrowTurnsWithTheDirectionButNotWithTheOrientation() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setCollapsible(true);
            // The orientation changes while the arrow is shown.
            for (NodeOrientation orientation : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
                tree.root.setNodeOrientation(orientation);
                for (Direction direction : Direction.values()) {
                    tree.view.setDirection(direction);
                    for (boolean expanded : new boolean[]{true, false}) {
                        tree.item("A").setExpanded(expanded);
                        tree.layout();
                        Region arrow = (Region) tree.arrow("A").lookup(".arrow");
                        Point2D tip = arrow.localToScene(arrow.getWidth() / 2.0, arrow.getHeight())
                                .subtract(arrow.localToScene(arrow.getWidth() / 2.0, 0.0)).normalize();
                        Point2D away = switch (direction) {
                            case TOP_TO_BOTTOM -> new Point2D(0.0, 1.0);
                            case BOTTOM_TO_TOP -> new Point2D(0.0, -1.0);
                            case LEFT_TO_RIGHT -> new Point2D(1.0, 0.0);
                            case RIGHT_TO_LEFT -> new Point2D(-1.0, 0.0);
                        };
                        assertEquals(expanded ? -1.0 : 1.0, tip.dotProduct(away), 0.001,
                                orientation + " " + direction + " " + expanded);
                    }
                }
            }
        });
    }

    @Test
    void theButtonOfTheLastLevelHasRoom() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(closed("R", item("A")));
            double height = tree.content().prefHeight(-1);
            assertEquals(40.0 + 48.0 + 40.0, height, 0.01);
            tree.view.setCollapsible(true);
            tree.layout();
            double button = ((Region) tree.arrow("R")).getHeight();
            assertTrue(button > 15.0);
            assertEquals(40.0 + button / 2.0, tree.content().prefHeight(-1), 1.0);
        });
    }

    // ==================== Placeholder ====================

    @Test
    void thePlaceholderShowsWithoutItems() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(null);
            Label placeholder = new Label("Nothing to show");
            tree.view.setPlaceholder(placeholder);
            tree.layout();
            assertTrue(is(tree.view, "empty"));
            assertSame(tree.view, placeholder.getParent().getParent());
            assertTrue(tree.view.prefWidth(-1) > placeholder.getWidth());

            tree.view.setRoot(twoLevels());
            tree.layout();
            assertFalse(is(tree.view, "empty"));
            assertNull(placeholder.getParent());
            assertEquals("R A A1 A2 B B1 B2", tree.shown());

            tree.view.setRoot(null);
            tree.layout();
            assertTrue(tree.cells().isEmpty());
            assertTrue(tree.connectors().isEmpty());
        });
    }

    // ==================== Life cycle ====================

    @Test
    void aRemovedSkinLeavesNothingBehind() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            RXHierarchyCell<String> cell = tree.cell("A");
            tree.view.setSkin(null);
            assertTrue(tree.view.getChildrenUnmodifiable().isEmpty());
            assertNull(cell.getTreeItem());
            tree.view.getRoot().getChildren().add(item("C"));
            tree.view.getSelectionModel().select(0);

            tree.view.setSkin(new RXHierarchyViewSkin<>(tree.view));
            tree.layout();
            assertEquals("R A A1 A2 B B1 B2 C", tree.shown());
            assertTrue(tree.cell("R").isSelected());
            assertEquals(1, tree.view.lookupAll(".connector-layer").size());
        });
    }

    @Test
    void anotherHiddenRootThatIsBoundTakesThePlaceOfTheOldOne() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setCollapsible(true);
            tree.view.setShowRoot(false);
            tree.layout();
            tree.click("B");
            TreeItem<String> old = tree.view.getRoot();
            TreeItem<String> root = closed("X", open("Y", item("Y1")), item("Z"));
            root.expandedProperty().bind(new SimpleBooleanProperty(false));
            tree.view.setRoot(root);
            old.getChildren().add(item("late"));
            tree.layout();
            assertEquals("Y Y1 Z", tree.shown());
            assertEquals("", tree.selected());
            assertFalse(root.isExpanded());
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aPressedItemThatWasRemovedIsNotKept(boolean collapsed) throws Exception {
        HierarchyViewTestSupport tree = onFx(() -> new HierarchyViewTestSupport(twoLevels()));
        WeakReference<TreeItem<String>> removed = onFx(() -> {
            tree.view.setCollapsible(true);
            tree.layout();
            tree.click("B1");
            if (collapsed) {
                tree.view.collapseAll();
                tree.layout();
            }
            TreeItem<String> item = tree.item("B1");
            item.getParent().getChildren().remove(item);
            tree.layout();
            return new WeakReference<>(item);
        });
        for (int i = 0; i < 50 && removed.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(removed.get());
        assertEquals(collapsed ? "R" : "R A A1 A2 B B2", onFx(tree::shown));
    }

    /** How a press on a card can end. */
    private enum Release {

        ON_THE_CARD,
        ON_A_CARD_THAT_CONSUMES_THE_CLICK,
        OUTSIDE_OF_THE_VIEW
    }

    @ParameterizedTest
    @EnumSource(Release.class)
    void aTreeThatWasReplacedIsNotKept(Release release) throws Exception {
        HierarchyViewTestSupport tree = onFx(() -> new HierarchyViewTestSupport(twoLevels()));
        WeakReference<TreeItem<String>> root = onFx(() -> {
            tree.view.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            tree.layout();
            switch (release) {
                case ON_THE_CARD -> tree.click("B1");
                case ON_A_CARD_THAT_CONSUMES_THE_CLICK -> {
                    tree.cell("B1").addEventHandler(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
                    tree.click("B1");
                }
                case OUTSIDE_OF_THE_VIEW -> {
                    Point2D card = tree.cell("B1").localToScene(20.0, 20.0);
                    tree.dragFrom(card, 2.0 - card.getX(), 2.0 - card.getY());
                }
            }
            assertEquals(release == Release.ON_THE_CARD ? "B1" : "", tree.selected());
            return new WeakReference<>(tree.view.getRoot());
        });
        runFx(() -> {
            tree.view.setRoot(item("another"));
            tree.layout();
        });
        for (int i = 0; i < 50 && root.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(root.get());
        assertEquals("another", onFx(tree::shown));
    }

    @Test
    void aTreeThatLivesOnDoesNotKeepTheView() throws Exception {
        TreeItem<String> root = twoLevels();
        WeakReference<RXHierarchyView<String>> view = onFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(root);
            tree.selection().select(2);
            return new WeakReference<>(tree.view);
        });
        for (int i = 0; i < 50 && view.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(view.get());
        assertEquals(2, root.getChildren().size());
    }

    @Test
    void aScrollPaneScrollsWhatDoesNotFit() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            ScrollPane pane = new ScrollPane(tree.view);
            pane.setFitToWidth(true);
            pane.setFitToHeight(true);
            tree.root.getChildren().setAll(pane);
            pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            pane.setPrefSize(300.0, 800.0);
            tree.layout();
            assertEquals(tree.view.prefWidth(-1), tree.view.getWidth(), 0.01);
            assertTrue(tree.view.getWidth() > 488.0);
            assertTrue(tree.view.getHeight() > 700.0);
            pane.setPrefSize(900.0, 800.0);
            tree.layout();
            assertTrue(tree.view.getWidth() > 850.0);
        });
    }

    @Test
    void someHundredCardsAreAllThere() throws Exception {
        runFx(() -> {
            TreeItem<String> root = TreeTestItems.open("root");
            for (int i = 0; i < 30; i++) {
                TreeItem<String> branch = TreeTestItems.open("b" + i);
                for (int k = 0; k < 15; k++) {
                    branch.getChildren().add(item("b" + i + "." + k));
                }
                root.getChildren().add(branch);
            }
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(root);
            assertEquals(481, tree.cells().size());
            tree.item("b3").getChildren().clear();
            tree.layout();
            assertEquals(466, tree.cells().size());
        });
    }
}
