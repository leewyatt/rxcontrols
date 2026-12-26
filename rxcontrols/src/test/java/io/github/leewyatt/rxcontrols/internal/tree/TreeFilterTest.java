package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.collections.ListChangeListener;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.describe;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.find;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which rows a filter leaves, and what that does to the selection. */
public class TreeFilterTest {

    private final TreeRows<String> rows = new TreeRows<>();
    private final TreeSelectionModel<String> model = new TreeSelectionModel<>(rows);
    private TreeItem<String> root;

    /** Two modules of the same shape, the second one collapsed, and a folder of documents. */
    private void showProject() {
        root = open("project",
                open("app", open("app/main", item("app/Main"), item("app/Util")), item("app/readme")),
                closed("web", closed("web/main", item("web/Main"), item("web/Util")), item("web/readme")),
                closed("docs", item("guide"), item("notes")));
        rows.setRoot(root, false);
    }

    private static Predicate<TreeItem<String>> text(String part) {
        return item -> item.getValue().contains(part);
    }

    private TreeItem<String> at(String text) {
        return find(root, text);
    }

    // ==================== Rows ====================

    @Test
    public void matchesShowWithWhatLeadsToThem() {
        showProject();
        String before = describe(rows);
        List<String> events = new ArrayList<>();
        root.addEventHandler(TreeItem.<String>treeNotificationEvent(), event -> events.add("event"));

        rows.setFilter(text("/Main"));
        assertEquals("app .app/main ..app/Main web .web/main ..web/Main", describe(rows));
        rows.setFilter(text("web/Util"));
        assertEquals("web .web/main ..web/Util", describe(rows));
        rows.setFilter(text("nothing"));
        assertEquals("", describe(rows));
        rows.setFilter(null);
        assertEquals(before, describe(rows));
        assertEquals(List.of(), events, "the items were never touched");
    }

    @Test
    public void aMatchWithoutMatchesBelowIsClosedAndOpensToAllItHas() {
        showProject();
        rows.setFilter(text("docs"));
        assertEquals("docs", describe(rows));
        assertFalse(rows.isOpen(at("docs")));
        assertTrue(rows.isBranch(at("docs")));
        rows.setOpen(at("docs"), true);
        assertEquals("docs .guide .notes", describe(rows));
        assertFalse(at("docs").isExpanded());

        // With a match below it a match shows only that.
        rows.setFilter(text("main"));
        assertEquals("app .app/main web .web/main", describe(rows));
        rows.setFilter(item -> item.getValue().equals("app/main") || item.getValue().equals("app/Util"));
        assertEquals("app .app/main ..app/Util", describe(rows));
    }

    @Test
    public void openingAndClosingLastsAsLongAsTheFilter() {
        showProject();
        String before = describe(rows);
        rows.setFilter(text("Main"));
        rows.setOpen(at("app"), false);
        assertEquals("app web .web/main ..web/Main", describe(rows));
        rows.setFilter(text("app/Main"));
        assertEquals("app", describe(rows), "the next letter does not open it again");
        // The application writes to the items as ever; that shows once the filter is gone.
        at("docs").setExpanded(true);
        assertEquals("app", describe(rows));
        assertTrue(at("app").isExpanded());
        at("docs").setExpanded(false);
        rows.setFilter(null);
        assertEquals(before, describe(rows));
        rows.setFilter(text("app/Main"));
        assertEquals("app .app/main ..app/Main", describe(rows));
    }

    @Test
    public void siblingsOpenTogetherInTheResults() {
        showProject();
        rows.setFilter(item -> !item.getValue().contains("/"));
        assertEquals("app web docs .guide .notes", describe(rows));
        rows.openWithSiblings(at("app"));
        assertEquals("app .app/main .app/readme web .web/main .web/readme docs .guide .notes", describe(rows));
        assertFalse(at("web").isExpanded());
    }

    @Test
    public void aHiddenRootIsNotTestedAndAShownOneIsLikeAnyItem() {
        root = open(null, item("a"), item("b"));
        rows.setRoot(root, false);
        rows.setFilter(text("a"));
        assertEquals("a", describe(rows));
        root.setValue("a");
        root.setValue(null);
        root.getChildren().add(item("a2"));
        assertEquals("a a2", describe(rows));
        rows.setFilter(null);

        showProject();
        rows.setFilter(text("guide"));
        rows.setRoot(root, true);
        assertEquals("project .docs ..guide", describe(rows));
        rows.setFilter(text("nothing"));
        assertEquals("", describe(rows));
        rows.setFilter(text("project"));
        assertEquals("project", describe(rows));
        rows.setOpen(root, true);
        assertEquals("project .app .web .docs", describe(rows));
    }

    @Test
    public void theFilterStaysForAnotherRoot() {
        showProject();
        rows.setFilter(text("Main"));
        root = open("other", item("Main"), item("x"));
        rows.setRoot(root, false);
        assertEquals("Main", describe(rows));
    }

    @Test
    public void ancestorsOpenOnlyForWhatTheFilterCanShow() {
        showProject();
        rows.setFilter(item -> item.getValue().contains("Main") || item.getValue().equals("docs"));
        rows.setOpen(at("web"), false);
        rows.openAncestors(at("web/Util"));
        assertEquals("app .app/main ..app/Main web docs", describe(rows));
        rows.openAncestors(at("web/Main"));
        assertEquals("app .app/main ..app/Main web .web/main ..web/Main docs", describe(rows));
        rows.openAncestors(at("guide"));
        assertEquals("app .app/main ..app/Main web .web/main ..web/Main docs .guide .notes", describe(rows));
        assertFalse(at("docs").isExpanded());
    }

    // ==================== Changes under a filter ====================

    @Test
    public void changesAreFilteredAtOnce() {
        showProject();
        rows.setFilter(text("Main"));
        at("docs").getChildren().add(item("MainDoc"));
        assertEquals("app .app/main ..app/Main web .web/main ..web/Main docs .MainDoc", describe(rows));
        at("MainDoc").setValue("doc");
        assertEquals("app .app/main ..app/Main web .web/main ..web/Main", describe(rows));
        at("app/main").getChildren().remove(at("app/Main"));
        assertEquals("web .web/main ..web/Main", describe(rows));
        at("app/Util").setValue("app/MainUtil");
        assertEquals("app .app/main ..app/MainUtil web .web/main ..web/Main", describe(rows));
        root.getChildren().add(0, closed("lib", closed("lib/src", item("lib/Main"))));
        assertEquals("lib .lib/src ..lib/Main app .app/main ..app/MainUtil web .web/main ..web/Main", describe(rows));
        rows.setFilter(null);
        assertEquals("lib app .app/main ..app/MainUtil .app/readme web docs", describe(rows));
    }

    @Test
    public void aConditionMayLookAtTheAncestors() {
        showProject();
        // Everything below a folder with that name.
        rows.setFilter(item -> {
            for (TreeItem<String> up = item; up != null; up = up.getParent()) {
                if (up.getValue().startsWith("docs")) {
                    return true;
                }
            }
            return false;
        });
        assertEquals("docs .guide .notes", describe(rows));
        at("docs").setValue("texts");
        assertEquals("", describe(rows));
        at("app/main").setValue("docs");
        assertEquals("app .docs ..app/Main ..app/Util", describe(rows));
    }

    @Test
    public void aConditionMayLookAtTheChildren() {
        showProject();
        // Folders with something urgent directly in them.
        rows.setFilter(item -> item.getChildren().stream().anyMatch(child -> child.getValue().endsWith("!")));
        assertEquals("", describe(rows));
        at("guide").setValue("guide!");
        assertEquals("docs", describe(rows));
        at("app/Main").setValue("app/Main!");
        assertEquals("app .app/main docs", describe(rows));
        at("guide!").setValue("guide");
        assertEquals("app .app/main", describe(rows));

        // Folders with it anywhere below them.
        rows.setFilter(item -> !item.isLeaf() && find(item, "web/Main!") != null);
        assertEquals("", describe(rows));
        at("web/Main").setValue("web/Main!");
        assertEquals("web .web/main", describe(rows));
        at("web/Main!").setValue("web/Main");
        assertEquals("", describe(rows));

        // Only a folder further up, while the one in between stays as it is.
        rows.setFilter(item -> item.getValue().equals("web") && find(item, "web/Main!") != null);
        at("web/Main").setValue("web/Main!");
        assertEquals("web", describe(rows));
        at("web/Main!").setValue("web/Main");
        assertEquals("", describe(rows));
    }

    @Test
    public void anItemMayBeTakenOutBecauseOfItsNewValue() {
        showProject();
        // A handler of this event alone is called before the one that follows all events.
        root.addEventHandler(TreeItem.<String>valueChangedEvent(), event -> {
            TreeItem<String> changed = event.getTreeItem();
            if (changed.getValue().endsWith("done")) {
                changed.getParent().getChildren().remove(changed);
            }
        });
        rows.setFilter(text("/Main"));
        assertEquals("app .app/main ..app/Main web .web/main ..web/Main", describe(rows));
        at("app/Main").setValue("app/Main done");
        assertEquals("web .web/main ..web/Main", describe(rows));
        at("web/Main").setValue("done");
        assertEquals("", describe(rows));
        at("guide").setValue("done");
        assertEquals("", describe(rows));
    }

    @Test
    public void aChangeTestsOnlyWhatItMayConcern() {
        List<TreeItem<String>> many = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            many.add(item("file" + i));
        }
        root = open("root", closed("big"), closed("small", item("x")));
        root.getChildren().get(0).getChildren().addAll(many);
        rows.setRoot(root, false);
        int[] tests = new int[1];
        rows.setFilter(item -> {
            tests[0]++;
            return item.getValue().contains("x");
        });
        assertEquals(1003, tests[0]);
        tests[0] = 0;
        at("small").getChildren().add(item("x2"));
        assertEquals("small .x .x2", describe(rows));
        assertEquals(2, tests[0], "the new item and its parent");

        // A value that is let through or not as before leaves the rows alone.
        List<TreeItem<String>> told = new ArrayList<>();
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                told.add(changedBranch);
            }
        });
        tests[0] = 0;
        at("file1").setValue("file1a");
        assertEquals(2, tests[0], "the item and its parent");
        assertEquals(List.of(), told);
        at("file1a").setValue("x3");
        assertEquals("big .x3 small .x .x2", describe(rows));
        assertEquals(1, told.size());
    }

    @Test
    public void whateverChangesTheRowsAreThoseOfAFreshFilter() {
        Random random = new Random(7);
        for (int run = 0; run < 40; run++) {
            root = open("r");
            List<TreeItem<String>> all = new ArrayList<>(List.of(root));
            for (int i = 0; i < 30; i++) {
                TreeItem<String> added = item(String.valueOf(random.nextInt(100)));
                added.setExpanded(random.nextBoolean());
                all.get(random.nextInt(all.size())).getChildren().add(added);
                all.add(added);
            }
            TreeRows<String> followed = new TreeRows<>();
            followed.setRoot(root, run % 2 == 0);
            Predicate<TreeItem<String>> condition = item -> item.getValue().endsWith("1")
                    || item.getParent() != null && item.getParent().getValue().endsWith("2");
            followed.setFilter(condition);
            for (int step = 0; step < 30; step++) {
                change(all.get(1 + random.nextInt(all.size() - 1)), all.get(random.nextInt(all.size())), random);
                TreeRows<String> fresh = new TreeRows<>();
                fresh.setRoot(root, run % 2 == 0);
                fresh.setFilter(condition);
                assertEquals(describe(fresh), describe(followed), "run " + run + ", step " + step);
            }
        }
    }

    // Gives an item another value, or moves it with everything below it.
    private static void change(TreeItem<String> item, TreeItem<String> target, Random random) {
        if (random.nextBoolean()) {
            item.setValue(String.valueOf(random.nextInt(100)));
            return;
        }
        for (TreeItem<String> up = target; up != null; up = up.getParent()) {
            if (up == item) {
                return;
            }
        }
        if (item.getParent() != null) {
            item.getParent().getChildren().remove(item);
        }
        target.getChildren().add(random.nextInt(target.getChildren().size() + 1), item);
    }

    // ==================== Selection ====================

    private final List<String> events = new ArrayList<>();

    /** p with a, b and c below it, and the root shown. */
    private void showLetters() {
        root = open("root", open("p", item("a"), item("b"), item("c")));
        rows.setRoot(root, true);
        model.setSelectionMode(SelectionMode.MULTIPLE);
    }

    private void record() {
        model.selectedItemProperty().addListener((observable, was, now) -> events.add("item"));
        model.getSelectedItems().addListener(
                (ListChangeListener<TreeItem<String>>) change -> events.add("items"));
        model.selectedIndexProperty().addListener((observable, was, now) -> events.add("index"));
        model.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> events.add("indices"));
    }

    private String state() {
        TreeItem<String> lead = model.getSelectedItem();
        List<String> items = model.getSelectedItems().stream().map(TreeItem::getValue).toList();
        return (lead == null ? "-" : lead.getValue()) + "@" + model.getSelectedIndex()
                + " " + items + " " + model.getSelectedIndices();
    }

    private static Predicate<TreeItem<String>> allBut(String text) {
        return item -> !item.getValue().equals(text);
    }

    @Test
    public void aHiddenItemStaysSelectedWithoutAnIndex() {
        showLetters();
        model.select(at("b"));
        record();
        assertEquals("b@3 [b] [3]", state());
        rows.setFilter(allBut("b"));
        assertEquals("b@-1 [b] []", state());
        assertFalse(model.isEmpty());
        assertEquals(List.of("index", "indices"), events);
        rows.setFilter(null);
        assertEquals("b@3 [b] [3]", state());
        assertEquals(List.of("index", "indices", "index", "indices"), events);
    }

    @Test
    public void whatTheUserSelectsNextStartsFromTheShownItems() {
        showLetters();
        model.select(at("a"));
        model.select(at("b"));
        rows.setFilter(allBut("b"));
        model.toggle(rows.indexOf(at("c")));
        assertEquals("c@3 [a, c] [2, 3]", state());

        model.select(at("b"));
        assertEquals("b@-1 [a, c, b] [2, 3]", state(), "the application may select a hidden item");
        model.toggle(rows.indexOf(at("c")));
        assertEquals("a@2 [a] [2]", state());

        model.select(at("b"));
        model.selectRows(3, 3, true);
        assertEquals("c@3 [a, c] [2, 3]", state());

        model.select(at("b"));
        model.selectAll();
        assertEquals("c@3 [root, p, a, c] [0, 1, 2, 3]", state());
    }

    @Test
    public void oneItemInSingleModeHiddenOrNot() {
        showLetters();
        model.setSelectionMode(SelectionMode.SINGLE);
        model.select(at("b"));
        rows.setFilter(allBut("b"));
        model.selectNext();
        assertEquals("root@0 [root] [0]", state());
        model.select(at("b"));
        model.toggle(3);
        assertEquals("c@3 [c] [3]", state());
        model.toggle(3);
        assertEquals("-@-1 [] []", state());
    }

    @Test
    public void closingABranchInTheResultsHandsTheSelectionOver() {
        showLetters();
        model.select(at("b"));
        rows.setFilter(allBut("a"));
        rows.setOpen(at("p"), false);
        assertEquals("p@1 [p] [1]", state());

        // What the filter hides below it is not what the user closes.
        rows.setFilter(null);
        model.clearSelection();
        model.select(at("a"));
        rows.setFilter(allBut("a"));
        rows.setOpen(at("p"), true);
        rows.setOpen(at("p"), false);
        assertEquals("a@-1 [a] []", state());
        at("p").getChildren().add(item("d"));
        assertEquals("a@-1 [a] []", state());
    }

    @Test
    public void aHiddenItemThatIsRemovedLeavesTheSelectionToItsParent() {
        showLetters();
        model.select(at("b"));
        rows.setFilter(text("nothing"));
        at("p").getChildren().remove(at("b"));
        assertEquals("p@-1 [p] []", state());
        rows.setFilter(null);
        assertEquals("p@1 [p] [1]", state());

        model.clearAndSelect(rows.indexOf(at("a")));
        rows.setFilter(allBut("root"));
        at("p").getChildren().remove(at("a"));
        assertEquals("c@2 [c] [2]", state(), "a shown one to its next sibling");
    }

    @Test
    public void selectingAShownItemBelowAClosedOneOpensIt() {
        showLetters();
        rows.setFilter(text("p"));
        assertEquals("root .p", describe(rows));
        model.select(at("a"));
        assertEquals("root .p ..a ..b ..c", describe(rows));
        assertEquals("a@2 [a] [2]", state());
    }
}
