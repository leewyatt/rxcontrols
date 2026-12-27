package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import io.github.leewyatt.rxcontrols.event.RXHierarchyViewActionEvent;
import io.github.leewyatt.rxcontrols.skins.RXHierarchyViewSkin;
import javafx.event.Event;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.is;
import static io.github.leewyatt.rxcontrols.HierarchyViewTestSupport.twoLevels;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** What the keyboard, the pointer and assistive technologies do to an {@link RXHierarchyView}. */
class RXHierarchyViewInputTest {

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

    private static void test(Consumer<HierarchyViewTestSupport> test) throws InterruptedException {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setCollapsible(true);
            tree.layout();
            tree.key(KeyCode.HOME, Held.SHORTCUT);
            test.accept(tree);
        });
    }

    private static void press(HierarchyViewTestSupport tree, KeyCode code, String expected, Held... held) {
        tree.key(code, held);
        assertEquals(expected, tree.focused());
    }

    // ==================== Keyboard ====================

    @Test
    void theArrowKeysFollowTheScreen() throws Exception {
        for (Direction direction : Direction.values()) {
            for (NodeOrientation orientation : List.of(NodeOrientation.LEFT_TO_RIGHT, NodeOrientation.RIGHT_TO_LEFT)) {
                test(tree -> {
                    tree.root.setNodeOrientation(orientation);
                    tree.view.setDirection(direction);
                    tree.layout();
                    KeyCode[] keys = keysFor(direction, orientation);
                    assertEquals("R", tree.focused());
                    press(tree, keys[0], "A");
                    press(tree, keys[0], "A1");
                    press(tree, keys[0], "A1");
                    press(tree, keys[3], "A2");
                    press(tree, keys[3], "B1");
                    press(tree, keys[2], "A2");
                    press(tree, keys[1], "A");
                    press(tree, keys[2], "A");
                    press(tree, keys[1], "R");
                    press(tree, keys[1], "R");
                });
            }
        }
    }

    // To the children, back to the parent, to the card before and to the one after.
    private static KeyCode[] keysFor(Direction direction, NodeOrientation orientation) {
        boolean mirrored = orientation == NodeOrientation.RIGHT_TO_LEFT;
        KeyCode before = mirrored ? KeyCode.RIGHT : KeyCode.LEFT;
        KeyCode after = mirrored ? KeyCode.LEFT : KeyCode.RIGHT;
        return switch (direction) {
            case TOP_TO_BOTTOM -> new KeyCode[]{KeyCode.DOWN, KeyCode.UP, before, after};
            case BOTTOM_TO_TOP -> new KeyCode[]{KeyCode.UP, KeyCode.DOWN, before, after};
            case LEFT_TO_RIGHT -> new KeyCode[]{KeyCode.RIGHT, KeyCode.LEFT, KeyCode.UP, KeyCode.DOWN};
            case RIGHT_TO_LEFT -> new KeyCode[]{KeyCode.LEFT, KeyCode.RIGHT, KeyCode.UP, KeyCode.DOWN};
        };
    }

    @Test
    void theArrowToTheChildrenGoesToTheOneInTheMiddle() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(
                    open("R", item("a"), item("b"), item("c"), item("d"), item("e")));
            tree.key(KeyCode.HOME);
            press(tree, KeyCode.DOWN, "c");
            press(tree, KeyCode.END, "e");
            press(tree, KeyCode.HOME, "R");
        });
    }

    @Test
    void keysSelectAsTheyMove() throws Exception {
        test(tree -> {
            tree.key(KeyCode.DOWN);
            assertEquals("A", tree.selected());
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            assertEquals("A1", tree.focused());
            assertEquals("A", tree.selected());
            tree.key(KeyCode.SPACE);
            assertEquals("A1", tree.selected());
            tree.key(KeyCode.SPACE);
            assertEquals("", tree.selected());

            tree.multiple();
            tree.layout();
            assertTrue(is(tree.view, "multiple"));
            tree.key(KeyCode.SPACE);
            tree.key(KeyCode.RIGHT, Held.SHIFT);
            assertEquals("A1 A2", tree.selected());
            tree.key(KeyCode.A, Held.SHORTCUT);
            assertEquals(7, tree.selection().getSelectedItems().size());
            assertEquals("A2", tree.focused());
            tree.key(KeyCode.UP);
            assertEquals("A", tree.selected());
        });
    }

    @Test
    void keysOpenAndCloseBranches() throws Exception {
        test(tree -> {
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.SUBTRACT);
            assertEquals("R A B B1 B2", tree.shown());
            tree.key(KeyCode.DOWN);
            assertEquals("R A A1 A2 B B1 B2", tree.shown());
            assertEquals("A", tree.focused());
            tree.key(KeyCode.SUBTRACT);
            tree.key(KeyCode.ADD);
            assertEquals("R A A1 A2 B B1 B2", tree.shown());
            tree.item("B").setExpanded(false);
            tree.key(KeyCode.SUBTRACT);
            tree.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("R A B", tree.shown());
            tree.key(KeyCode.MULTIPLY);
            assertEquals("R A A1 A2 B B1 B2", tree.shown());

            tree.view.setCollapsible(false);
            tree.layout();
            tree.key(KeyCode.SUBTRACT);
            assertEquals("R A A1 A2 B B1 B2", tree.shown());
            assertTrue(tree.item("A").isExpanded());
        });
    }

    @Test
    void enterActivatesTheCard() throws Exception {
        test(tree -> {
            List<String> activated = new ArrayList<>();
            tree.view.setOnAction(event -> activated.add(event.getTreeItem().getValue()));
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.ENTER);
            tree.key(KeyCode.ENTER, Held.SHIFT);
            assertEquals(List.of("A"), activated);
        });
    }

    @Test
    void keysOfAControlInACardAreItsOwn() throws Exception {
        test(tree -> {
            TextField field = new TextField("text");
            tree.view.setCellFactory(view -> new RXHierarchyCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setGraphic("A".equals(item) ? field : null);
                }
            });
            tree.layout();
            tree.selection().select(tree.item("A"));
            field.requestFocus();
            KeyEvent event = TreeViewTestSupport.keyEvent(KeyCode.DOWN, "");
            field.fireEvent(event);
            assertEquals("A", tree.focused());
        });
    }

    @Test
    void theFocusAloneShowsACursorButSelectsNothing() throws Exception {
        HierarchyViewTestSupport tree = PulseTestSupport.onFx(() -> new HierarchyViewTestSupport(twoLevels()));
        Stage stage = PulseTestSupport.onFx(() -> {
            Stage shown = new Stage();
            shown.setScene(tree.scene);
            tree.root.getChildren().add(0, new Button("before"));
            tree.root.getChildren().get(0).requestFocus();
            shown.show();
            return shown;
        });
        try {
            PulseTestSupport.waitPulses(100);
            runFx(() -> {
                assertNull(tree.focused());
                tree.view.requestFocus();
                assertSame(tree.view, tree.scene.getFocusOwner());
            });
            assumeTrue(PulseTestSupport.onFx(tree.view::isFocused), "the test window did not receive focus");
            runFx(() -> {
                assertEquals("R", tree.focused());
                assertTrue(is(tree.cell("R"), "focused"));
                assertEquals("", tree.selected());
            });
        } finally {
            runFx(stage::close);
        }
    }

    // ==================== Pointer ====================

    @Test
    void aClickSelectsAndAClickBesideTheCardsClears() throws Exception {
        test(tree -> {
            tree.click("B1");
            assertEquals("B1", tree.selected());
            assertEquals("B1", tree.focused());
            assertSame(tree.view, tree.scene.getFocusOwner());
            tree.click("A", Held.SHORTCUT);
            assertEquals("A", tree.selected(), "only one with a single selection");
            tree.clickAt(tree.view.localToScene(4.0, 4.0), MouseButton.PRIMARY, 1);
            assertEquals("", tree.selected());
            assertEquals("A", tree.focused());

            tree.multiple();
            tree.click("B1");
            tree.click("B2", Held.SHORTCUT);
            tree.click("A1", Held.SHIFT);
            assertEquals("B1 B2 A1", tree.selected());
            tree.click("B2", Held.SHORTCUT);
            assertEquals("B1 A1", tree.selected());
            tree.clickAt(tree.view.localToScene(4.0, 4.0), MouseButton.PRIMARY, 1, Held.SHORTCUT);
            assertEquals("B1 A1", tree.selected());
            tree.click("R");
            assertEquals("R", tree.selected());
        });
    }

    @Test
    void draggingFromACardDoesNotSelectIt() throws Exception {
        test(tree -> {
            tree.drag("B1", 40.0, 0.0);
            assertEquals("", tree.selected());
        });
    }

    @Test
    void theSecondClickActivates() throws Exception {
        test(tree -> {
            List<String> activated = new ArrayList<>();
            tree.view.addEventHandler(RXHierarchyViewActionEvent.ACTION,
                    event -> activated.add(String.valueOf(event.getTreeItem().getValue())));
            for (int clicks = 1; clicks <= 4; clicks++) {
                tree.click(tree.cell("A"), MouseButton.PRIMARY, clicks);
            }
            assertEquals(List.of("A"), activated);
            assertTrue(tree.item("A").isExpanded());
        });
    }

    @Test
    void theContextMenuIsForTheCardUnderThePointer() throws Exception {
        test(tree -> {
            tree.multiple();
            tree.click("A1");
            tree.click("A2", Held.SHORTCUT);
            tree.click(tree.cell("A1"), MouseButton.SECONDARY, 1);
            assertEquals("A1 A2", tree.selected());
            tree.click(tree.cell("B"), MouseButton.SECONDARY, 1);
            assertEquals("B", tree.selected());
        });
    }

    @Test
    void theButtonOnlyTogglesTheBranch() throws Exception {
        test(tree -> {
            List<Event> activated = new ArrayList<>();
            tree.view.setOnAction(activated::add);
            for (int clicks = 1; clicks <= 5; clicks++) {
                tree.click(tree.arrow("A"), MouseButton.PRIMARY, clicks);
                assertEquals(clicks % 2 == 1 ? "R A B B1 B2" : "R A A1 A2 B B1 B2", tree.shown());
            }
            assertEquals("", tree.selected());
            assertTrue(activated.isEmpty());
        });
    }

    @Test
    void theButtonLeavesTheOtherButtonsAlone() throws Exception {
        test(tree -> {
            tree.click(tree.arrow("A"), MouseButton.SECONDARY, 1);
            assertEquals("R A A1 A2 B B1 B2", tree.shown());
            assertEquals("A", tree.selected());
        });
    }

    @Test
    void aButtonInACardDoesNotSelectTheCard() throws Exception {
        test(tree -> {
            List<String> fired = new ArrayList<>();
            tree.view.setCellFactory(view -> {
                Button button = new Button("Open");
                RXHierarchyCell<String> cell = new RXHierarchyCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setGraphic(empty ? null : button);
                    }
                };
                button.setOnAction(event -> fired.add(cell.getItem()));
                return cell;
            });
            tree.layout();
            tree.click(tree.cell("B2").getGraphic(), MouseButton.PRIMARY, 1);
            assertEquals(List.of("B2"), fired);
            assertEquals("", tree.selected());
        });
    }

    // ==================== Selection and changes of the tree ====================

    @Test
    void theBranchTakesOverWhenItHidesTheSelection() throws Exception {
        test(tree -> {
            tree.click("A2");
            tree.item("A").setExpanded(false);
            tree.layout();
            assertEquals("A", tree.selected());
            assertEquals("A", tree.focused());
            assertTrue(tree.cell("A").isSelected());

            tree.click("B1");
            tree.view.setCollapsible(false);
            tree.layout();
            assertEquals("B1", tree.selected());
            tree.click("A1");
            tree.view.setCollapsible(true);
            tree.layout();
            assertEquals("A", tree.selected(), "A is still collapsed");
            assertEquals("A", tree.focused());
        });
    }

    @Test
    void theNeighborTakesOverWhenTheSelectionIsRemoved() throws Exception {
        test(tree -> {
            tree.click("A1");
            tree.item("A").getChildren().remove(0);
            tree.layout();
            assertEquals("A2", tree.selected());
            assertEquals("A2", tree.focused());
            tree.item("A").getChildren().clear();
            tree.layout();
            assertEquals("A", tree.selected());
            assertEquals("A", tree.focused());
        });
    }

    @Test
    void selectingAHiddenItemOpensItsBranch() throws Exception {
        test(tree -> {
            tree.view.collapseAll();
            tree.layout();
            assertEquals("R", tree.shown());
            tree.selection().select(tree.item("B1"));
            tree.layout();
            assertEquals("R A B B1 B2", tree.shown());
            assertEquals("B1", tree.focused());
            assertTrue(tree.cell("B1").isSelected());
        });
    }

    @Test
    void theFocusComesBackToTheViewFromACardThatIsGone() throws Exception {
        runFx(() -> {
            HierarchyViewTestSupport tree = new HierarchyViewTestSupport(twoLevels());
            tree.view.setCollapsible(true);
            tree.view.setCellFactory(view -> {
                RXHierarchyCell<String> cell = new RXHierarchyCell<>() {
                    private final TextField field = new TextField();

                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setGraphic(empty ? null : field);
                    }
                };
                return cell;
            });
            tree.layout();
            Node field = tree.cell("B1").getGraphic();
            field.requestFocus();
            tree.item("A").getChildren().add(0, item("A0"));
            tree.layout();
            assertSame(field, tree.scene.getFocusOwner(), "other cards may move around it");
            tree.item("B").setExpanded(false);
            tree.layout();
            assertSame(tree.view, tree.scene.getFocusOwner());
        });
    }

    @Test
    void withoutASelectionModelTheCursorStillMoves() throws Exception {
        test(tree -> {
            tree.view.setSelectionModel(null);
            tree.click("A");
            assertEquals("A", tree.focused());
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.SPACE);
            tree.key(KeyCode.A, Held.SHORTCUT);
            assertEquals("A1", tree.focused());
            assertFalse(tree.cell("A1").isSelected());
        });
    }

    @Test
    void oneInputActsOnceAfterTheSkinWasReplaced() throws Exception {
        test(tree -> {
            tree.view.setSkin(new RXHierarchyViewSkin<>(tree.view) {
            });
            tree.layout();
            List<Event> activated = new ArrayList<>();
            tree.view.setOnAction(activated::add);
            tree.key(KeyCode.DOWN);
            assertEquals("A", tree.focused());
            tree.key(KeyCode.ENTER);
            tree.click(tree.arrow("A"), MouseButton.PRIMARY, 1);
            assertEquals("R A B B1 B2", tree.shown());
            assertEquals(1, activated.size());
        });
    }

    @Test
    void aPressOnACardThatIsRemovedMeanwhileIsNoClickBesideTheCards() throws Exception {
        test(tree -> {
            tree.click("A");
            RXHierarchyCell<String> cell = tree.cell("B2");
            Point2D at = cell.localToScene(cell.getWidth() / 2.0, cell.getHeight() / 2.0);
            tree.mouse(MouseEvent.MOUSE_PRESSED, at, MouseButton.PRIMARY, 1);
            tree.view.getRoot().getChildren().remove(tree.item("B"));
            tree.layout();
            tree.mouse(MouseEvent.MOUSE_RELEASED, at, MouseButton.PRIMARY, 1);
            assertEquals("R A A1 A2", tree.shown());
            assertEquals("A", tree.selected());
        });
    }

    @Test
    void aPressOnACardCanRemoveTheView() throws Exception {
        test(tree -> {
            Node cell = tree.cell("A");
            cell.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> tree.root.getChildren().clear());
            Point2D at = cell.localToScene(20.0, 10.0);
            tree.mouse(MouseEvent.MOUSE_PRESSED, at, MouseButton.PRIMARY, 1);
            tree.mouse(MouseEvent.MOUSE_RELEASED, at, MouseButton.PRIMARY, 1);
            assertEquals("", tree.selected());
        });
    }

    // ==================== Accessibility ====================

    @Test
    void screenReadersSeeATree() throws Exception {
        test(tree -> {
            Node a = tree.cell("A");
            assertEquals(7, tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_COUNT));
            assertSame(a, tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, 1));
            assertSame(tree.cell("R"), a.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_PARENT));
            assertEquals(2, a.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_COUNT));
            assertSame(tree.cell("A2"), a.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_AT_INDEX, 1));
            assertEquals(1, a.queryAccessibleAttribute(AccessibleAttribute.DISCLOSURE_LEVEL));
            assertEquals(true, a.queryAccessibleAttribute(AccessibleAttribute.EXPANDED));
            assertEquals(true, tree.cell("A2").queryAccessibleAttribute(AccessibleAttribute.LEAF));

            a.executeAccessibleAction(AccessibleAction.COLLAPSE);
            tree.layout();
            assertEquals("R A B B1 B2", tree.shown());
            assertEquals(false, a.queryAccessibleAttribute(AccessibleAttribute.EXPANDED));
            a.executeAccessibleAction(AccessibleAction.REQUEST_FOCUS);
            assertSame(a, tree.view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            tree.click("B");
            assertEquals(List.of(tree.cell("B")),
                    tree.view.queryAccessibleAttribute(AccessibleAttribute.SELECTED_ITEMS));
        });
    }
}
