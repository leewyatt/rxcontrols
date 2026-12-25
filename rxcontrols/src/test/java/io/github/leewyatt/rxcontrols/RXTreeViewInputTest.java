package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Button;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.numbered;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the keys and the pointer do in an {@link RXTreeView} with a local tree. */
class RXTreeViewInputTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    private static TreeViewTestSupport letters() {
        return new TreeViewTestSupport(open("root",
                open("a", item("a1"), item("a2")),
                closed("b", item("b1"), closed("b2", item("b21"))),
                item("c")));
    }

    // ==================== Keyboard ====================

    @Test
    void arrowsSelectTheRowTheyMoveTo() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            assertEquals("root a a1 a2 b c", tree.shown());
            tree.key(KeyCode.DOWN);
            assertEquals("root", tree.selected());
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.DOWN);
            assertEquals("a1", tree.selected());
            assertEquals("a1", tree.focused());
            tree.key(KeyCode.UP);
            assertEquals("a", tree.selected());
            tree.key(KeyCode.END);
            assertEquals("c", tree.selected());
            tree.key(KeyCode.DOWN);
            assertEquals("c", tree.selected());
            tree.key(KeyCode.HOME);
            assertEquals("root", tree.selected());
        });
    }

    @Test
    void rightOpensThenGoesInAndLeftClosesThenGoesOut() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.click("b");
            tree.key(KeyCode.RIGHT);
            assertEquals("root a a1 a2 b b1 b2 c", tree.shown());
            assertEquals("b", tree.focused());
            tree.key(KeyCode.RIGHT);
            assertEquals("b1", tree.selected());
            tree.key(KeyCode.RIGHT);
            assertEquals("b1", tree.selected(), "a leaf stays");
            tree.key(KeyCode.LEFT);
            assertEquals("b", tree.selected());
            tree.key(KeyCode.LEFT);
            assertFalse(tree.item("b").isExpanded());
            assertEquals("b", tree.selected());
            tree.key(KeyCode.LEFT);
            assertEquals("root", tree.selected());
        });
    }

    @Test
    void leftAndRightSwapFromRightToLeft() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            tree.click("b");
            tree.key(KeyCode.LEFT);
            assertTrue(tree.item("b").isExpanded());
            tree.key(KeyCode.RIGHT);
            assertFalse(tree.item("b").isExpanded());
            tree.key(KeyCode.ADD);
            assertTrue(tree.item("b").isExpanded());
            tree.key(KeyCode.SUBTRACT);
            assertFalse(tree.item("b").isExpanded());
        });
    }

    @Test
    void starOpensTheBranchAndItsSiblingsOnly() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.item("a").setExpanded(false);
            tree.layout();
            tree.click("a");
            tree.keyText(KeyCode.DIGIT8, "*", Held.SHIFT);
            assertEquals("root a a1 a2 b b1 b2 c", tree.shown());
            assertFalse(tree.item("b2").isExpanded());
            assertEquals("a", tree.selected());
        });
    }

    @Test
    void shiftExtendsFromWhereTheRangeStarted() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a1");
            tree.key(KeyCode.DOWN, Held.SHIFT);
            tree.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("a1 a2 b", tree.selected());
            tree.key(KeyCode.UP, Held.SHIFT);
            assertEquals("a1 a2", tree.selected());
            tree.key(KeyCode.HOME, Held.SHIFT);
            assertEquals("a1 a root", tree.selected());
            tree.key(KeyCode.END, Held.SHIFT);
            assertEquals("a1 a2 b c", tree.selected());
            tree.key(KeyCode.END);
            assertEquals("c", tree.selected());
        });
    }

    @Test
    void aRangeStartsAtTheCursorOnceItsStartIsHidden() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a1");
            tree.click("a", Held.SHORTCUT);
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            tree.click("a2");
            tree.item("a").setExpanded(false);
            tree.layout();
            assertEquals("a", tree.selected());
            tree.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("a b", tree.selected());
        });
    }

    @Test
    void theShortcutKeyMovesOnlyTheCursor() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a");
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            assertEquals("a", tree.selected());
            assertEquals("a2", tree.focused());
            tree.key(KeyCode.SPACE);
            assertEquals("a a2", tree.selected());
            tree.key(KeyCode.SPACE);
            assertEquals("a", tree.selected());
            assertEquals("a2", tree.focused(), "toggling off leaves the cursor");
            tree.key(KeyCode.END, Held.SHORTCUT);
            assertEquals("c", tree.focused());
            tree.key(KeyCode.UP, Held.SHORTCUT, Held.SHIFT);
            assertEquals("a a2 b", tree.selected(), "keeps the others");
        });
    }

    @Test
    void shiftAndSpaceSelectFromTheStartToTheCursor() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a");
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            tree.key(KeyCode.SPACE, Held.SHIFT);
            assertEquals("a a1 a2", tree.selected());
        });
    }

    @Test
    void selectAllTakesEveryShownItemAndLeavesTheCursor() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.A, Held.SHORTCUT);
            assertEquals("root", tree.selected(), "single selection");
            tree.multiple();
            tree.click("a1");
            tree.key(KeyCode.A, Held.SHORTCUT);
            assertEquals("root a a1 a2 b c", tree.selected());
            assertEquals("a1", tree.focused());
        });
    }

    @Test
    void pageKeysGoToTheEdgeFirstThenScroll() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(numbered("root", "n", 40));
            tree.view.setShowRoot(false);
            tree.layout();
            tree.key(KeyCode.PAGE_DOWN);
            assertEquals("n0", tree.focused());
            tree.key(KeyCode.PAGE_DOWN);
            assertEquals("n9", tree.focused());
            assertEquals(0.0, tree.top("n0"));
            tree.key(KeyCode.PAGE_DOWN);
            assertEquals("n18", tree.focused());
            assertEquals(9 * TreeViewTestSupport.ROW, tree.top("n18"));
            tree.key(KeyCode.PAGE_UP);
            assertEquals("n9", tree.focused());
            tree.key(KeyCode.PAGE_UP);
            assertEquals("n0", tree.focused());
            tree.key(KeyCode.END);
            assertEquals("n39", tree.focused());
            assertEquals(9 * TreeViewTestSupport.ROW, tree.top("n39"));
        });
    }

    @Test
    void enterTogglesABranchAndActivates() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            List<String> activated = new ArrayList<>();
            tree.view.setOnAction(event -> activated.add(event.getTreeItem().getValue()));
            tree.click("b");
            tree.key(KeyCode.ENTER);
            assertTrue(tree.item("b").isExpanded());
            tree.key(KeyCode.ENTER);
            assertFalse(tree.item("b").isExpanded());
            tree.click("c");
            tree.key(KeyCode.ENTER);
            assertEquals(List.of("b", "b", "c"), activated);
        });
    }

    @Test
    void keysTheTreeDoesNotUseGoOn() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            List<KeyCode> passed = new ArrayList<>();
            tree.root.addEventHandler(KeyEvent.KEY_PRESSED, event -> passed.add(event.getCode()));
            tree.click("a");
            tree.key(KeyCode.ESCAPE);
            tree.key(KeyCode.F2);
            tree.key(KeyCode.LEFT, Held.ALT);
            tree.key(KeyCode.TAB);
            tree.key(KeyCode.UP);
            tree.key(KeyCode.UP);
            assertEquals(List.of(KeyCode.ESCAPE, KeyCode.F2, KeyCode.LEFT, KeyCode.TAB), passed);
            assertTrue(tree.item("a").isExpanded());

            passed.clear();
            tree.view.setRoot(null);
            tree.layout();
            tree.key(KeyCode.DOWN);
            assertEquals(List.of(KeyCode.DOWN), passed, "an empty tree uses no key");
        });
    }

    @Test
    void keysOfAControlInsideARowAreNotForTheTree() throws Exception {
        runFx(() -> {
            RXTreeView<String> view = new RXTreeView<>(open("root", item("a"), item("b")));
            Button button = new Button("Edit");
            view.setCellFactory(owner -> new RXTreeCell<>() {
                @Override
                protected void updateItem(String text, boolean empty) {
                    super.updateItem(text, empty);
                    setText(empty ? null : text);
                    setGraphic("a".equals(text) ? button : null);
                }
            });
            TreeViewTestSupport tree = new TreeViewTestSupport(view);
            tree.click("b");
            button.fireEvent(TreeViewTestSupport.keyEvent(KeyCode.HOME, ""));
            assertEquals("b", tree.selected());
            tree.click(button, MouseButton.PRIMARY, 1);
            assertEquals("b", tree.selected(), "a press on the button does not select");
        });
    }

    @Test
    void withoutASelectionModelTheCursorStillMoves() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.view.setSelectionModel(null);
            tree.click("a1");
            assertEquals("a1", tree.focused());
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.SPACE);
            tree.key(KeyCode.A, Held.SHORTCUT);
            tree.key(KeyCode.UP, Held.SHIFT);
            assertEquals("a1", tree.focused());
        });
    }

    // ==================== Mouse ====================

    @Test
    void clicksReplaceToggleAndExtend() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a");
            tree.click("c");
            assertEquals("c", tree.selected());
            tree.click("a1", Held.SHORTCUT);
            assertEquals("c a1", tree.selected());
            tree.click("c", Held.SHORTCUT);
            assertEquals("a1", tree.selected());
            assertEquals("c", tree.focused());
            tree.click("a");
            tree.click("b", Held.SHIFT);
            assertEquals("a a1 a2 b", tree.selected());
            tree.click("root", Held.SHIFT);
            assertEquals("a root", tree.selected());
        });
    }

    @Test
    void whoeverFollowsTheSelectionMayCloseTheOtherBranches() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.view.setAnimated(false);
            tree.selection().selectedItemProperty().addListener((observable, was, now) -> {
                for (TreeItem<String> branch : tree.view.getRoot().getChildren()) {
                    branch.setExpanded(branch == now);
                }
            });
            tree.click("a");
            assertEquals("root a a1 a2 b c", tree.shown());
            tree.click("b");
            assertEquals("root a b b1 b2 c", tree.shown());
            assertEquals("b", tree.selected());
            assertEquals("b", tree.focused());
            tree.click("a");
            tree.multiple();
            tree.click("b", Held.SHORTCUT);
            assertEquals("root a b b1 b2 c", tree.shown());
            assertEquals("a b", tree.selected());
            assertEquals("b", tree.focused());
            tree.key(KeyCode.UP);
            assertEquals("root a a1 a2 b c", tree.shown());
            assertEquals("a", tree.selected());
        });
    }

    /** Closes a as soon as the cursor is on another letter. */
    private static TreeViewTestSupport closingBehindTheCursor(String selected) {
        TreeViewTestSupport tree = letters();
        tree.view.setAnimated(false);
        tree.view.getRoot().getChildren().addAll(List.of(item("d"), item("e")));
        tree.multiple();
        tree.layout();
        tree.click(selected);
        TreeItem<String> a = tree.item("a");
        tree.view.focusedItemProperty().addListener((observable, was, now) -> {
            if (now != a && now != null && now.getParent() == a.getParent()) {
                a.setExpanded(false);
            }
        });
        return tree;
    }

    private static void assertClosed(TreeViewTestSupport tree, String selected, String focused) {
        assertEquals("root a b c d e", tree.shown());
        assertEquals(selected, tree.selected());
        assertEquals(focused, tree.focused());
    }

    @Test
    void whoeverFollowsTheCursorMayCloseTheOtherBranches() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = closingBehindTheCursor("a");
            tree.click("b");
            assertClosed(tree, "b", "b");
            tree = closingBehindTheCursor("a");
            tree.click("b", Held.SHORTCUT);
            assertClosed(tree, "a b", "b");
            tree = closingBehindTheCursor("a");
            tree.click("b", Held.SHIFT);
            assertClosed(tree, "a b", "b");
            tree = closingBehindTheCursor("a");
            tree.key(KeyCode.END);
            assertClosed(tree, "e", "e");
            tree = closingBehindTheCursor("a");
            tree.key(KeyCode.END, Held.SHIFT);
            assertClosed(tree, "a b c d e", "e");

            // What was selected in the branch is not shown anymore, the branch stands in for it.
            tree = closingBehindTheCursor("a2");
            tree.key(KeyCode.DOWN);
            assertClosed(tree, "b", "b");
            tree = closingBehindTheCursor("a2");
            tree.click("b");
            assertClosed(tree, "b", "b");
            tree = closingBehindTheCursor("a2");
            tree.click("b", Held.SHIFT);
            assertClosed(tree, "a b", "b");
            tree = closingBehindTheCursor("a2");
            tree.key(KeyCode.DOWN, Held.SHIFT);
            assertClosed(tree, "a b", "b");
            tree = closingBehindTheCursor("a2");
            tree.key(KeyCode.DOWN, Held.SHORTCUT);
            assertClosed(tree, "a", "b");
            tree.key(KeyCode.SPACE, Held.SHIFT);
            assertClosed(tree, "a b", "b");
        });
    }

    @Test
    void aRangeStartsWhereTheSelectionWasToggled() throws Exception {
        runFx(() -> {
            for (Held[] held : new Held[][] {{}, {Held.SHIFT, Held.SHORTCUT}}) {
                TreeViewTestSupport tree = letters();
                tree.view.setAnimated(false);
                tree.view.getRoot().getChildren().addAll(List.of(item("d"), item("e")));
                tree.multiple();
                tree.layout();
                tree.click("a2");
                tree.key(KeyCode.DOWN, Held.SHORTCUT);
                TreeItem<String> a = tree.item("a");
                TreeItem<String> b = tree.item("b");
                tree.selection().selectedItemProperty().addListener((observable, was, now) -> {
                    if (now == b) {
                        a.setExpanded(false);
                    }
                });
                tree.key(KeyCode.SPACE, held);
                assertEquals("root a b c d e", tree.shown());
                assertTrue(tree.selection().getSelectedItems().contains(b));
                tree.key(KeyCode.DOWN, Held.SHIFT);
                assertEquals("b c", tree.selected());
            }
        });
    }

    @Test
    void theArrowOnlyOpensAndCloses() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            List<String> activated = new ArrayList<>();
            tree.view.setOnAction(event -> activated.add(event.getTreeItem().getValue()));
            tree.click("c");
            tree.click(tree.arrow("b"), MouseButton.PRIMARY, 1);
            assertTrue(tree.item("b").isExpanded());
            tree.click(tree.arrow("b"), MouseButton.PRIMARY, 2);
            assertFalse(tree.item("b").isExpanded());
            assertEquals("c", tree.selected());
            assertEquals("c", tree.focused());
            assertEquals(List.of(), activated);
            assertFalse(tree.arrow("c").isVisible(), "a leaf has no arrow");
        });
    }

    @Test
    void aDoubleClickTogglesABranchAndActivates() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            List<String> activated = new ArrayList<>();
            tree.view.setOnAction(event -> activated.add(event.getTreeItem().getValue()));
            tree.doubleClick("b");
            assertTrue(tree.item("b").isExpanded());
            tree.doubleClick("c");
            assertEquals(List.of("b", "c"), activated);
        });
    }

    @Test
    void everySecondOfManyQuickClicksToggles() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            List<String> activated = new ArrayList<>();
            tree.view.setOnAction(event -> activated.add(event.getTreeItem().getValue()));
            for (int click = 1; click <= 8; click++) {
                tree.click(tree.cell("b"), MouseButton.PRIMARY, click);
                assertEquals(click / 2 % 2 == 1, tree.item("b").isExpanded(), "after click " + click);
            }
            for (int click = 1; click <= 4; click++) {
                tree.click(tree.cell("c"), MouseButton.PRIMARY, click);
            }
            assertEquals(List.of("b", "c"), activated, "nothing is opened twice");
            for (int click = 1; click <= 5; click++) {
                tree.click(tree.arrow("b"), MouseButton.PRIMARY, click);
                assertEquals(click % 2 == 1, tree.item("b").isExpanded(), "after click " + click + " on the arrow");
            }
        });
    }

    @Test
    void aSecondaryPressKeepsASelectionItIsOn() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a");
            tree.click("b", Held.SHIFT);
            tree.click(tree.cell("a1"), MouseButton.SECONDARY, 1);
            assertEquals("a a1 a2 b", tree.selected());
            tree.click(tree.cell("c"), MouseButton.SECONDARY, 1);
            assertEquals("c", tree.selected());
        });
    }

    @Test
    void aPressMovesTheFocusToTheTree() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            Button other = new Button();
            tree.root.getChildren().add(0, other);
            other.requestFocus();
            tree.click(tree.arrow("b"), MouseButton.PRIMARY, 1);
            assertSame(tree.view, tree.scene.getFocusOwner());
            assertNull(tree.focused());
        });
    }

    // ==================== Cursor ====================

    @Test
    void theCursorFollowsASelectionFromCodeAndARangeStartsThere() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.multiple();
            tree.click("a");
            tree.selection().clearAndSelect(3);
            assertEquals("a2", tree.focused());
            tree.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("a2 b", tree.selected());
        });
    }

    @Test
    void theCursorLeavesARowThatGoesAway() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = letters();
            tree.click("a1");
            tree.item("a").setExpanded(false);
            assertEquals("a", tree.focused());

            tree.item("a").setExpanded(true);
            tree.layout();
            tree.click("a1");
            TreeItem<String> a = tree.item("a");
            a.getChildren().remove(0);
            assertEquals("a2", tree.focused());
            assertEquals("a2", tree.selected());
            a.getChildren().remove(0);
            assertEquals("a", tree.focused());

            tree.view.setSelectionModel(null);
            tree.root.requestFocus();
            tree.layout();
            tree.click("c");
            tree.view.getRoot().getChildren().remove(2);
            assertEquals("b", tree.focused());
        });
    }
}
