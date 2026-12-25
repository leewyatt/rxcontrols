package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXTreeView.LoadState;
import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import io.github.leewyatt.rxcontrols.skins.RXTreeViewSkin;
import javafx.collections.ListChangeListener;
import javafx.scene.AccessibleAttribute;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.ROW;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.is;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.find;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An {@link RXTreeView} with a filter: what is in view and selected before, meanwhile and afterwards. */
class RXTreeViewFilterTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    private static Predicate<TreeItem<String>> text(String part) {
        return item -> item.getValue().contains(part);
    }

    /** Six modules m0 to m5 with 30 files each, m1 and m3 open, and scrolled to the middle of m3. */
    private static TreeViewTestSupport project() {
        TreeItem<String> root = open("project");
        for (int m = 0; m < 6; m++) {
            String module = "m" + m;
            TreeItem<String> added = closed(module);
            added.getChildren().addAll(IntStream.range(0, 30).mapToObj(i -> item(module + "/f" + i)).toList());
            added.setExpanded(m == 1 || m == 3);
            root.getChildren().add(added);
        }
        TreeViewTestSupport tree = new TreeViewTestSupport(root);
        // project, m0, m1 with its files, m2, m3 and ten files are above.
        tree.scrollToOffset(45 * ROW + 7.0);
        assertEquals(-7.0, tree.top("m3/f10"));
        return tree;
    }

    private static String expanded(TreeItem<String> root) {
        return String.join(" ", root.getChildren().stream()
                .filter(TreeItem::isExpanded).map(TreeItem::getValue).toList());
    }

    // ==================== Going back ====================

    @Test
    void clearingShowsWhatWasShownBefore() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.getSelectionModel().select(tree.item("m3/f12"));
            tree.layout();
            String before = tree.shown();
            List<String> events = new ArrayList<>();
            tree.selection().selectedItemProperty().addListener((observable, was, now) -> events.add("item"));
            tree.selection().getSelectedItems().addListener(
                    (ListChangeListener<TreeItem<String>>) change -> events.add("items"));

            tree.view.setFilter(text("m5/f1"));
            tree.layout();
            assertEquals("project m5 m5/f1 m5/f10 m5/f11 m5/f12 m5/f13 m5/f14 m5/f15 m5/f16", tree.shown());
            assertFalse(tree.view.isItemVisible(tree.item("m3/f12")));
            assertEquals("m3/f12", tree.selected());
            tree.view.setFilter(text("nothing at all"));
            tree.layout();
            tree.view.setFilter(null);
            tree.layout();

            assertEquals(before, tree.shown());
            assertEquals(-7.0, tree.top("m3/f10"));
            assertEquals("m1 m3", expanded(tree.view.getRoot()));
            assertEquals("m3/f12", tree.selected());
            assertEquals("m3/f12", tree.focused());
            assertTrue(tree.cell("m3/f12").isSelected());
            assertEquals(List.of(), events);
        });
    }

    @Test
    void changesMeanwhileDoNotMoveThePlaceToGoBackTo() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.setFilter(text("f1"));
            tree.layout();
            tree.item("m1").getChildren().remove(0, 5);
            tree.item("m1").getChildren().add(item("m1/new"));
            tree.item("m3").getChildren().remove(tree.item("m3/f10"));
            tree.view.setFixedCellSize(2 * ROW);
            tree.layout();
            tree.view.setFixedCellSize(ROW);
            tree.view.setFilter(null);
            tree.layout();
            assertEquals(ROW - 7.0, tree.top("m3/f11"));
        });
    }

    @Test
    void whatWasPickedInTheResultsIsShownAfterwards() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.multiple();
            tree.view.getSelectionModel().select(tree.item("m3/f12"));
            tree.view.setFilter(item -> item.getValue().matches("m[05]/f25"));
            tree.layout();
            assertEquals("project m0 m0/f25 m5 m5/f25", tree.shown());
            tree.click("m0/f25");
            tree.click("m5/f25", Held.SHORTCUT);
            assertEquals("m0/f25 m5/f25", tree.selected());
            assertEquals("m1 m3", expanded(tree.view.getRoot()));
            tree.view.setFilter(null);
            tree.layout();
            assertEquals("m0/f25 m5/f25", tree.selected());
            assertEquals("m0 m1 m3 m5", expanded(tree.view.getRoot()));
            assertEquals(9 * ROW, tree.top("m5/f25"));
            assertEquals("m5/f25", tree.focused());
        });
    }

    @Test
    void aPickedItemThatIsInViewAgainDoesNotMoveIt() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.setFilter(text("m3/f15"));
            tree.layout();
            tree.click("m3/f15");
            tree.view.setFilter(null);
            tree.layout();
            assertEquals(-7.0, tree.top("m3/f10"));
            assertTrue(tree.cell("m3/f15").isSelected());
        });
    }

    @Test
    void aBranchTheApplicationCollapsedMeanwhileTakesTheSelection() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.getSelectionModel().select(tree.item("m3/f12"));
            tree.view.setFilter(text("m5"));
            tree.layout();
            tree.item("m3").setExpanded(false);
            tree.view.setFilter(null);
            tree.layout();
            assertEquals("m3", tree.selected());
            assertEquals("m3", tree.focused());
            assertFalse(tree.item("m3").isExpanded());
        });
    }

    @Test
    void anotherRootMeanwhileStartsAtItsTop() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.getSelectionModel().select(tree.item("m3/f12"));
            tree.view.setFilter(text("1"));
            tree.layout();
            tree.view.setRoot(TreeViewTestSupport.numbered("other", "n", 60));
            tree.layout();
            assertEquals("other n1 n10 n11 n12 n13 n14 n15 n16 n17", tree.shown());
            tree.view.setFilter(null);
            tree.layout();
            assertEquals(0.0, tree.top("other"));
            assertEquals("", tree.selected());
        });
    }

    // ==================== The results ====================

    @Test
    void theResultsStartWhereTheReaderIsOrAtTheTop() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.setShowRoot(false);
            tree.layout();
            double top = tree.top("m3/f12");
            tree.view.setFilter(text("2"));
            tree.layout();
            assertEquals(top, tree.top("m3/f12"), "m3/f12 was in view and still is a row");

            tree.view.setFilter(null);
            tree.layout();
            tree.view.setFilter(text("m5"));
            tree.layout();
            assertEquals(0.0, tree.top("m5"));
        });
    }

    @Test
    void thePlaceholderShowsWithoutResults() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            Label nothing = new Label("Nothing found");
            tree.view.setPlaceholder(nothing);
            tree.view.setFilter(text("no such file"));
            tree.layout();
            assertTrue(is(tree.view, "empty"));
            assertSame(tree.view, nothing.getParent().getParent());
            assertEquals("", tree.shown());
            tree.view.setFilter(null);
            tree.layout();
            assertFalse(is(tree.view, "empty"));
            assertNull(nothing.getParent());
            assertEquals(-7.0, tree.top("m3/f10"));
        });
    }

    @Test
    void openingInTheResultsLeavesTheItemsAlone() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.setFilter(item -> item.getValue().equals("m0") || item.getValue().equals("m3/f3"));
            tree.layout();
            assertEquals("project m0 m3 m3/f3", tree.shown());
            assertFalse(is(tree.cell("m0"), "expanded"));
            assertTrue(is(tree.cell("m3"), "expanded"));
            tree.click(tree.arrow("m0"), MouseButton.PRIMARY, 1);
            assertEquals("project m0 m0/f0 m0/f1 m0/f2 m0/f3 m0/f4 m0/f5 m0/f6 m0/f7", tree.shown());
            tree.doubleClick("m0");
            tree.key(KeyCode.DOWN);
            tree.key(KeyCode.LEFT);
            assertEquals("project m0 m3", tree.shown());
            assertEquals("m1 m3", expanded(tree.view.getRoot()));
            tree.view.setFilter(null);
            tree.layout();
            assertEquals("m1 m3", expanded(tree.view.getRoot()));
        });
    }

    @Test
    void theArrowKeysStartAtTheFirstResultWhileTheCursorIsHidden() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.click("m3/f12");
            tree.view.setFilter(text("m5/f2"));
            tree.layout();
            assertEquals("m3/f12", tree.focused());
            assertSame(tree.cell("project"), tree.view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            tree.key(KeyCode.ENTER);
            tree.key(KeyCode.DOWN);
            assertEquals("project", tree.selected());
            tree.click("m5/f2");
            tree.view.setFilter(null);
            tree.layout();
            assertEquals("m5/f2", tree.focused());
        });
    }

    @Test
    void scrollToFindsOnlyWhatTheFilterCanShow() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.setFilter(text("f1"));
            tree.layout();
            String before = tree.shown();
            tree.view.scrollTo(tree.item("m5/f2"));
            tree.layout();
            assertEquals(before, tree.shown());
            tree.view.scrollTo(tree.item("m5/f19"), RXScrollAlignment.END);
            tree.layout();
            assertEquals(9 * ROW, tree.top("m5/f19"));
            assertFalse(tree.item("m5").isExpanded());
        });
    }

    @Test
    void anotherSkinGoesOnWithTheResults() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = project();
            tree.view.setFilter(text("m5/f1"));
            tree.layout();
            String results = tree.shown();
            tree.view.setSkin(new RXTreeViewSkin<>(tree.view) { });
            tree.layout();
            assertEquals(results, tree.shown());
            tree.view.setFilter(null);
            tree.layout();
            assertTrue(tree.view.isItemVisible(tree.item("m3/f10")));
        });
    }

    // ==================== Loading ====================

    /** root with sales, loaded up to s29 with more to come, and rd without its first page. */
    private static TreeViewTestSupport company(TreeTestLoader loader) {
        TreeViewTestSupport tree = new TreeViewTestSupport(open("root", item("sales"), item("rd")));
        tree.view.setBranchFilter(item -> !item.getValue().matches(".*\\d"));
        tree.view.setChildrenLoader(loader);
        tree.layout();
        tree.item("sales").setExpanded(true);
        loader.answerNumbered("sales", 30, "s", 0, 30);
        tree.layout();
        assertEquals("sales", loader.asked());
        return tree;
    }

    @Test
    void aFilterNeverLoadsByItself() throws Exception {
        TreeTestLoader loader = new TreeTestLoader();
        TreeViewTestSupport tree = onFx(() -> {
            TreeViewTestSupport created = company(loader);
            created.view.setFilter(text("s7"));
            return created;
        });
        tree.settle();
        runFx(() -> {
            assertEquals("root sales s7", tree.shown());
            assertEquals(1, tree.statusRows().size(), "the end of sales is in view");
            assertEquals("sales", loader.asked());
            tree.click(tree.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals("sales sales@30", loader.asked());
            loader.latest("sales@30").complete(TreeTestLoader.page(60, "s70", "s8", "s71"));
            tree.layout();
            assertEquals("root sales s7 s70 s71", tree.shown());
            assertEquals("s70", tree.focused(), "the first new row, not the first new item");
        });
        tree.settle();
        runFx(() -> {
            assertEquals("sales sales@30", loader.asked());
            assertEquals(LoadState.NOT_LOADED, tree.view.getLoadState(tree.item("rd")));
            tree.view.setFilter(null);
            tree.scrollToOffset(20 * ROW);
        });
        tree.settle();
        assertEquals("sales sales@30 sales@60", onFx(loader::asked), "afterwards it goes on");
    }

    @Test
    void aBranchOpenedInTheResultsLoadsAndIsFiltered() throws Exception {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeViewTestSupport tree = company(loader);
            tree.view.setFilter(text("rd"));
            tree.layout();
            assertEquals("root rd", tree.shown());
            tree.click(tree.arrow("rd"), MouseButton.PRIMARY, 1);
            assertEquals("sales rd", loader.asked());
            loader.answer("rd", null, "x1", "rd2");
            tree.layout();
            assertEquals("root rd rd2", tree.shown());
            tree.view.setFilter(null);
            tree.layout();
            assertFalse(tree.item("rd").isExpanded());
            assertEquals(LoadState.LOADED, tree.view.getLoadState(tree.item("rd")));
        });
    }

    @Test
    void aBranchExpandedByCodeLoadsWhenItShowsAgain() throws Exception {
        runFx(() -> {
            TreeTestLoader loader = new TreeTestLoader();
            TreeViewTestSupport tree = company(loader);
            tree.view.setFilter(text("rd"));
            tree.layout();
            tree.item("rd").setExpanded(true);
            tree.layout();
            assertEquals("sales", loader.asked());
            tree.view.setFilter(null);
            assertEquals("sales rd", loader.asked());
        });
    }

    @Test
    void aSharedRootIsReadOnlyBelowIt() throws Exception {
        runFx(() -> {
            TreeItem<String> whole = open(null, project().view.getRoot());
            TreeItem<String> part = find(whole.getChildren().get(0), "m1");
            TreeViewTestSupport tree = new TreeViewTestSupport(part);
            tree.view.setFilter(text("f29"));
            tree.layout();
            assertEquals("m1 m1/f29", tree.shown());
            part.getChildren().add(item("m1/f290"));
            tree.layout();
            assertEquals("m1 m1/f29 m1/f290", tree.shown());
        });
    }
}
