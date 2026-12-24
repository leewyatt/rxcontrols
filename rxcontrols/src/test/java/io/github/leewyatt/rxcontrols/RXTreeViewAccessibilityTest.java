package io.github.leewyatt.rxcontrols;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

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

/** Compares what an {@link RXTreeView} tells a screen reader with a {@link TreeView} of the same tree. */
class RXTreeViewAccessibilityTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    private static TreeItem<String> letters() {
        return open("root",
                open("a", item("a1"), open("a2", item("a21"))),
                closed("b", item("b1")),
                item("c"));
    }

    /** The same tree in both views. A native cell with a skin is needed to answer. */
    private static final class Pair {

        final TreeViewTestSupport tree = new TreeViewTestSupport(letters());
        final TreeView<String> nativeView = new TreeView<>(letters());
        final StackPane nativeRoot = new StackPane(nativeView);

        Pair() {
            new Scene(nativeRoot, 300.0, 400.0);
            layout();
        }

        void layout() {
            tree.layout();
            nativeRoot.applyCss();
            nativeRoot.layout();
        }

        void compareRow(int row, AccessibleAttribute attribute, Object... parameters) {
            Node ours = (Node) tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, row);
            Node theirs = (Node) nativeView.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, row);
            assertEquals(describe(theirs.queryAccessibleAttribute(attribute, parameters)),
                    describe(ours.queryAccessibleAttribute(attribute, parameters)), "row " + row + " " + attribute);
        }

        void compareView(AccessibleAttribute attribute, Object... parameters) {
            assertEquals(describe(nativeView.queryAccessibleAttribute(attribute, parameters)),
                    describe(tree.view.queryAccessibleAttribute(attribute, parameters)), attribute.toString());
        }

        void compareAll() {
            compareView(AccessibleAttribute.ROLE);
            compareView(AccessibleAttribute.MULTIPLE_SELECTION);
            compareView(AccessibleAttribute.ROW_COUNT);
            compareView(AccessibleAttribute.SELECTED_ITEMS);
            int rows = nativeView.getExpandedItemCount();
            for (int row = 0; row < rows; row++) {
                compareView(AccessibleAttribute.ROW_AT_INDEX, row);
                compareRow(row, AccessibleAttribute.ROLE);
                compareRow(row, AccessibleAttribute.TEXT);
                compareRow(row, AccessibleAttribute.INDEX);
                compareRow(row, AccessibleAttribute.SELECTED);
                compareRow(row, AccessibleAttribute.LEAF);
                compareRow(row, AccessibleAttribute.EXPANDED);
                compareRow(row, AccessibleAttribute.DISCLOSURE_LEVEL);
                compareRow(row, AccessibleAttribute.TREE_ITEM_PARENT);
                compareRow(row, AccessibleAttribute.TREE_ITEM_COUNT);
                compareRow(row, AccessibleAttribute.TREE_ITEM_AT_INDEX, 0);
                compareRow(row, AccessibleAttribute.TREE_ITEM_AT_INDEX, 1);
                compareRow(row, AccessibleAttribute.TREE_ITEM_AT_INDEX, 9);
            }
        }
    }

    /** Cells of the two views are equal when they show the same text in the same row. */
    private static Object describe(Object answer) {
        if (answer instanceof IndexedCell<?> cell) {
            return cell.isEmpty() ? "empty" : cell.getIndex() + ":" + cell.getText();
        }
        if (answer instanceof List<?> list) {
            return list.stream().map(RXTreeViewAccessibilityTest::describe).toList();
        }
        return answer;
    }

    @Test
    void answersAreThoseOfTreeView() throws Exception {
        runFx(() -> {
            Pair pair = new Pair();
            assertEquals("root a a1 a2 a21 b c", pair.tree.shown());
            pair.compareAll();

            pair.tree.view.getSelectionModel().select(2);
            pair.nativeView.getSelectionModel().select(2);
            pair.layout();
            pair.compareAll();
            pair.compareView(AccessibleAttribute.FOCUS_ITEM);

            pair.tree.view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pair.nativeView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            pair.tree.view.getSelectionModel().selectIndices(1, 4);
            pair.nativeView.getSelectionModel().selectIndices(1, 4);
            pair.layout();
            pair.compareAll();
        });
    }

    @Test
    void answersAreThoseOfTreeViewWithAHiddenRoot() throws Exception {
        runFx(() -> {
            Pair pair = new Pair();
            pair.tree.view.setShowRoot(false);
            pair.nativeView.setShowRoot(false);
            pair.layout();
            assertEquals("a a1 a2 a21 b c", pair.tree.shown());
            pair.compareAll();
        });
    }

    @Test
    void childrenHiddenByAFilterAreNotCounted() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            tree.view.setFilter(item -> item.getValue().equals("a21") || item.getValue().equals("c"));
            tree.layout();
            assertEquals("root a a2 a21 c", tree.shown());
            RXTreeCell<String> root = tree.cell("root");
            assertEquals(2, root.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_COUNT));
            assertSame(tree.cell("c"), root.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_AT_INDEX, 1));
            RXTreeCell<String> a = tree.cell("a");
            assertEquals(1, a.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_COUNT));
            assertSame(tree.cell("a2"), a.queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_AT_INDEX, 0));
        });
    }

    @Test
    void withoutACursorTheFirstRowIsNamed() throws Exception {
        runFx(() -> {
            Pair pair = new Pair();
            pair.compareView(AccessibleAttribute.FOCUS_ITEM);
            pair.tree.view.setRoot(null);
            pair.layout();
            assertNull(pair.tree.view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    void actionsOpenCloseFocusAndSelect() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            tree.cell("b").executeAccessibleAction(AccessibleAction.EXPAND);
            tree.layout();
            assertEquals("root a a1 a2 a21 b b1 c", tree.shown());
            tree.cell("a").executeAccessibleAction(AccessibleAction.COLLAPSE);
            tree.layout();
            assertEquals("root a b b1 c", tree.shown());
            tree.cell("b1").executeAccessibleAction(AccessibleAction.REQUEST_FOCUS);
            assertEquals("b1", tree.focused());
            assertEquals("", tree.selected());

            tree.multiple();
            ObservableList<Node> nodes = FXCollections.observableArrayList(tree.cell("a"), tree.cell("c"));
            tree.view.executeAccessibleAction(AccessibleAction.SET_SELECTED_ITEMS, nodes);
            assertEquals("a c", tree.selected());
        });
    }

    @Test
    void onlyRowsInTheViewportHaveANode() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(numbered("root", "n", 100));
            assertEquals(101, tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_COUNT));
            assertNull(tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, 50));
            assertNull(tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, -1));
            assertNull(tree.view.queryAccessibleAttribute(AccessibleAttribute.HORIZONTAL_SCROLLBAR));
            ScrollBar bar = tree.scrollBar();
            assertSame(bar, tree.view.queryAccessibleAttribute(AccessibleAttribute.VERTICAL_SCROLLBAR));

            RXTreeCell<String> last = tree.cell("n8");
            tree.scrollToOffset(5.0);
            tree.view.executeAccessibleAction(AccessibleAction.SHOW_ITEM, last);
            tree.layout();
            assertTrue(tree.top("n8") + TreeViewTestSupport.ROW <= tree.view.getHeight());
            // The parent scrolled away, so it has no node to name.
            tree.scrollToOffset(50 * TreeViewTestSupport.ROW);
            assertNull(tree.cells().get(0).queryAccessibleAttribute(AccessibleAttribute.TREE_ITEM_PARENT));
            assertFalse(tree.cells().get(0).getText().isEmpty());
        });
    }
}
