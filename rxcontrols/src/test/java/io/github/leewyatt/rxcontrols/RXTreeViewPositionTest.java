package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.ROW;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.items;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.numbered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the rows of an {@link RXTreeView} are while it scrolls and while the tree changes. */
class RXTreeViewPositionTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    /** A root with p (30 children, open) and q (30 children, open), scrolled so that q5 is the first whole row. */
    private static TreeViewTestSupport scrolledToQ5() {
        TreeItem<String> root = new TreeItem<>("root");
        root.setExpanded(true);
        root.getChildren().addAll(List.of(numbered("p", "p", 30), numbered("q", "q", 30)));
        TreeViewTestSupport tree = new TreeViewTestSupport(root);
        // root, p, 30 children, q, q0 .. q4 are above.
        tree.scrollToOffset(38 * ROW - 10.0);
        assertEquals(10.0, tree.top("q5"));
        return tree;
    }

    @Test
    void rowsInsertedAboveDoNotMoveTheVisibleOnes() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            String before = tree.shown();
            tree.item("p").getChildren().addAll(items("new", 50));
            tree.layout();
            assertEquals(before, tree.shown());
            assertEquals(10.0, tree.top("q5"));

            tree.item("p").getChildren().remove(0, 40);
            tree.layout();
            assertEquals(before, tree.shown());
            assertEquals(10.0, tree.top("q5"));

            tree.item("p").setExpanded(false);
            tree.layout();
            assertEquals(before, tree.shown());
            assertEquals(10.0, tree.top("q5"));
        });
    }

    @Test
    void theNextVisibleRowIsKeptWhenTheFirstOneGoes() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.item("q").getChildren().removeAll(List.of(tree.item("q3"), tree.item("q4"), tree.item("q5")));
            tree.layout();
            assertEquals(10.0 + ROW, tree.top("q6"));
        });
    }

    @Test
    void collapsingTheBranchInViewShowsItAtTheTop() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.item("root").getChildren().addAll(items("r", 30));
            tree.layout();
            tree.item("q").setExpanded(false);
            tree.layout();
            assertEquals(0.0, tree.top("q"));
        });
    }

    @Test
    void newRowsAtTheVeryTopShowUp() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(numbered("root", "n", 40));
            tree.view.setShowRoot(false);
            tree.layout();
            tree.view.getRoot().getChildren().add(0, new TreeItem<>("first"));
            tree.layout();
            assertEquals(0.0, tree.top("first"));
        });
    }

    @Test
    void aScrollMadeWithTheChangeStillCounts() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.item("p").getChildren().addAll(items("new", 50));
            tree.view.scrollTo(tree.item("q20"), RXScrollAlignment.START);
            tree.layout();
            assertEquals(0.0, tree.top("q20"));
        });
    }

    @Test
    void anotherRowHeightKeepsThePlace() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.view.setFixedCellSize(56.0);
            tree.layout();
            assertEquals(20.0, tree.top("q5"));
            assertEquals(56.0, tree.cell("q5").getHeight());
            tree.view.setFixedCellSize(-1.0);
            tree.layout();
            assertEquals(10.0, tree.top("q5"));
        });
    }

    @Test
    void scrollToOpensTheAncestorsAndAligns() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.item("p").setExpanded(false);
            tree.item("root").setExpanded(false);
            tree.layout();
            assertFalse(tree.view.isItemVisible(tree.item("p20")));
            tree.view.scrollTo(tree.item("p20"), RXScrollAlignment.CENTER);
            tree.layout();
            assertTrue(tree.view.isItemVisible(tree.item("p20")));
            assertEquals(4.5 * ROW, tree.top("p20"));
            tree.view.scrollTo(tree.item("p21"));
            tree.layout();
            assertEquals(5.5 * ROW, tree.top("p21"), "a visible row does not move");
            tree.view.scrollTo(tree.item("q20"));
            tree.layout();
            assertEquals(9 * ROW, tree.top("q20"));
        });
    }

    // An application that keeps the current item in the middle.
    @ParameterizedTest
    @CsvSource({"UP, q14", "DOWN, q16", "PAGE_UP, q11", "PAGE_DOWN, q19", "LEFT, q"})
    void aScrollMadeWhileAKeySelectsAnItemCounts(KeyCode key, String expected) throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.selection().selectedItemProperty().addListener((observable, old, item) ->
                    tree.view.scrollTo(item, RXScrollAlignment.CENTER));
            tree.selection().select(tree.item("q15"));
            tree.layout();
            assertEquals(4.5 * ROW, tree.top("q15"));
            tree.key(key);
            assertEquals(expected, tree.selected());
            assertEquals(4.5 * ROW, tree.top(expected));
        });
    }

    @ParameterizedTest
    @EnumSource(value = Held.class, names = {"SHIFT", "SHORTCUT"})
    void aScrollMadeWhileAKeyMovesTheCursorCounts(Held held) throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.multiple();
            tree.view.focusedItemProperty().addListener((observable, old, item) ->
                    tree.view.scrollTo(item, RXScrollAlignment.CENTER));
            tree.selection().select(tree.item("q15"));
            tree.key(KeyCode.DOWN, held);
            assertEquals("q16", tree.focused());
            assertEquals(held == Held.SHIFT ? "q15 q16" : "q15", tree.selected());
            assertEquals(4.5 * ROW, tree.top("q16"));
        });
    }

    @Test
    void aKeyTakesThePlaceOfAnEarlierScroll() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.selection().select(tree.item("q7"));
            tree.view.scrollTo(tree.item("p"), RXScrollAlignment.START);
            tree.key(KeyCode.DOWN);
            assertEquals("q8", tree.selected());
            assertEquals(10.0, tree.top("q5"), "the row was visible already");
        });
    }

    @Test
    void scrollToAnItemThatIsNotInTheTreeDoesNothing() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.view.scrollTo(new TreeItem<>("other"));
            tree.view.scrollTo(null);
            tree.layout();
            assertEquals(10.0, tree.top("q5"));
        });
    }

    @Test
    void aRequestBeforeTheFirstLayoutIsKept() throws Exception {
        runFx(() -> {
            RXTreeView<String> view = new RXTreeView<>(numbered("root", "n", 100));
            view.scrollTo(view.getRoot().getChildren().get(50), RXScrollAlignment.START);
            TreeViewTestSupport tree = new TreeViewTestSupport(view);
            assertEquals(0.0, tree.top("n50"));
        });
    }

    @Test
    void anotherRootStartsAtTheTop() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = scrolledToQ5();
            tree.view.setRoot(numbered("other", "n", 100));
            tree.layout();
            assertEquals(0.0, tree.top("other"));
            assertNull(tree.focused());
        });
    }

    @Test
    void onlyVisibleRowsHaveACell() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(numbered("root", "n", 5000));
            assertEquals(10, tree.cells().size());
            tree.scrollToOffset(2000 * ROW + 3.0);
            assertEquals(11, tree.cells().size());
            assertTrue(tree.view.lookupAll(".rx-tree-cell").size() <= 12);
        });
    }
}
