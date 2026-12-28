package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.ObservableList;
import javafx.scene.control.TreeItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.describe;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.find;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rows of a tree follow every change of its items. */
public class TreeRowsTest {

    private final TreeRows<String> rows = new TreeRows<>();

    // ==================== Showing ====================

    @Test
    public void showsTheOpenBranchesOnly() {
        rows.setRoot(open("root", closed("a", item("a1")), open("b", item("b1"))), true);
        assertEquals("root .a .b ..b1", describe(rows));
        assertNull(rows.get(-1));
        assertNull(rows.get(4));
        assertNull(rows.itemAt(4));
        assertEquals(-1, rows.indexOf(null));
    }

    @Test
    public void aHiddenRootIsOpenAndItsChildrenAreTheFirstLevel() {
        TreeItem<String> root = closed("root", open("a", item("a1")), item("b"));
        rows.setRoot(root, false);
        assertEquals("a .a1 b", describe(rows));
        assertTrue(root.isExpanded(), "as with TreeView");

        root.getChildren().add(1, item("n"));
        assertEquals("a .a1 n b", describe(rows));
        root.setExpanded(false);
        assertEquals("a .a1 n b", describe(rows), "the user could not open it again");

        rows.setRoot(root, true);
        assertEquals("root", describe(rows));
        rows.setRoot(null, true);
        assertEquals(0, rows.size());
    }

    @Test
    public void aTreeThatWasReplacedIsNotFollowed() {
        TreeItem<String> old = open("old", item("a"));
        rows.setRoot(old, true);
        rows.setRoot(open("new", item("b")), true);
        int[] told = new int[1];
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                told[0]++;
            }
        });
        old.getChildren().add(item("c"));
        assertEquals("new .b", describe(rows));
        assertEquals(0, told[0]);
    }

    @Test
    public void equalTextsAreDifferentItems() {
        TreeItem<String> first = item("same");
        TreeItem<String> second = item("same");
        rows.setRoot(open("root", first, second), true);
        assertEquals(1, rows.indexOf(first));
        assertEquals(2, rows.indexOf(second));
        assertSame(second, rows.itemAt(2));
    }

    // ==================== Following ====================

    @Test
    public void expandingAndCollapsingShowsAndHidesTheWholeBranch() {
        TreeItem<String> a = closed("a", open("a1", item("a11")), item("a2"));
        rows.setRoot(open("root", a, item("b")), true);
        a.setExpanded(true);
        assertEquals("root .a ..a1 ...a11 ..a2 .b", describe(rows));
        a.setExpanded(false);
        assertEquals("root .a .b", describe(rows));
        a.getChildren().get(0).setExpanded(false);
        assertEquals("root .a .b", describe(rows), "a change below a closed item");
        a.setExpanded(true);
        assertEquals("root .a ..a1 ..a2 .b", describe(rows));
    }

    @Test
    public void childrenAppendedBehindAnOpenOneFollowItsWholeBranch() {
        TreeItem<String> a = open("a", open("last", item("x"), open("y", item("z"))));
        rows.setRoot(open("root", a, item("b")), true);
        a.getChildren().addAll(List.of(item("n1"), open("n2", item("n21"))));
        assertEquals("root .a ..last ...x ...y ....z ..n1 ..n2 ...n21 .b", describe(rows));
    }

    @Test
    public void anItemAddedElsewhereBeforeItIsRemovedIsShownThere() {
        TreeItem<String> x = open("x", item("x1"));
        TreeItem<String> from = open("from", item("a"), x);
        TreeItem<String> to = open("to", item("b"));
        rows.setRoot(open("root", from, to), false);
        to.getChildren().add(x);
        from.getChildren().remove(x);
        assertEquals("from .a to .b .x ..x1", describe(rows));
        from.getChildren().add(0, x);
        to.getChildren().remove(x);
        assertEquals("from .x ..x1 .a to .b", describe(rows));

        // One level deeper, still among the rows below the old parent.
        TreeItem<String> inner = open("inner");
        from.getChildren().add(inner);
        inner.getChildren().add(x);
        from.getChildren().remove(x);
        assertEquals("from .a .inner ..x ...x1 to .b", describe(rows));
    }

    @Test
    public void openingTheAncestorsChangesTheRowsOnce() {
        TreeItem<String> deep = item("deep");
        rows.setRoot(closed("root", closed("a", closed("b", deep))), true);
        List<TreeItem<String>> changed = new ArrayList<>();
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                changed.add(changedBranch);
            }
        });
        rows.openAncestors(deep);
        assertEquals("root .a ..b ...deep", describe(rows));
        assertEquals(1, changed.size());
    }

    @Test
    public void allItemsCanBeShownWithoutExpandingThem() {
        TreeItem<String> root = closed("root", closed("a", item("a1")), item("b"));
        rows.setAllOpen(true);
        rows.setRoot(root, true);
        assertEquals("root .a ..a1 .b", describe(rows));
        assertFalse(root.isExpanded());

        List<TreeItem<String>> changes = new ArrayList<>();
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                changes.add(changedBranch);
            }
        });
        find(root, "a").setExpanded(true);
        find(root, "a").setExpanded(false);
        rows.openAncestors(find(root, "a1"));
        assertEquals("root .a ..a1 .b", describe(rows));
        assertTrue(changes.isEmpty(), "nothing has changed for the rows");
        assertFalse(root.isExpanded());

        find(root, "a").getChildren().add(closed("a2", item("x")));
        assertEquals("root .a ..a1 ..a2 ...x .b", describe(rows));

        root.setExpanded(true);
        rows.setAllOpen(false);
        assertEquals("root .a .b", describe(rows), "the items say what is shown again");
    }

    @Test
    public void hidingTheRootDoesNotExpandItWhileAllItemsAreShown() {
        TreeItem<String> root = closed("root", closed("a", item("a1")), item("b"));
        rows.setAllOpen(true);
        rows.setRoot(root, true);
        rows.setRoot(root, false);
        assertEquals("a .a1 b", describe(rows));
        assertFalse(root.isExpanded());

        rows.setAllOpen(false);
        assertEquals("a b", describe(rows), "a hidden root is open even so");
        rows.setRoot(root, true);
        assertEquals("root", describe(rows));
        rows.setRoot(root, false);
        assertTrue(root.isExpanded());
    }

    // The application keeps one branch open.
    @Test
    public void anItemThatIsOpenAlreadyIsNotExpandedAgain() {
        TreeItem<String> root = closed("root", closed("a", item("a1")), item("b"));
        rows.setRoot(root, true);
        find(root, "a").expandedProperty().bind(new SimpleBooleanProperty(true));
        rows.openToLevel(Integer.MAX_VALUE);
        assertEquals("root .a ..a1 .b", describe(rows));
        rows.openAncestors(find(root, "a1"));
        root.setExpanded(false);
        rows.openAncestors(find(root, "a1"));
        assertEquals("root .a ..a1 .b", describe(rows));
    }

    // It is the application that decides about such an item. What has changed until then is shown.
    @Test
    public void theRowsFollowTheItemsWhenOneOfManyCannotBeExpanded() {
        TreeItem<String> root = closed("root", closed("a", item("a1")), closed("b", item("b1")));
        rows.setRoot(root, true);
        find(root, "b").expandedProperty().bind(new SimpleBooleanProperty(false));
        assertThrows(RuntimeException.class, () -> rows.openToLevel(Integer.MAX_VALUE));
        assertEquals("root .a ..a1 .b", describe(rows));

        find(root, "a").setExpanded(false);
        assertThrows(RuntimeException.class, () -> rows.openWithSiblings(find(root, "a")));
        assertEquals("root .a ..a1 .b", describe(rows));

        find(root, "b").expandedProperty().unbind();
        find(root, "b").expandedProperty().bind(new SimpleBooleanProperty(true));
        assertEquals("root .a ..a1 .b ..b1", describe(rows));
        assertThrows(RuntimeException.class, () -> rows.openToLevel(0));
        assertEquals("root", describe(rows));
        root.setExpanded(true);
        assertEquals("root .a .b ..b1", describe(rows), "changes are followed again");
    }

    @Test
    public void aHiddenRootIsNotExpandedAgain() {
        TreeItem<String> root = open("root", closed("a", item("a1")));
        root.expandedProperty().bind(new SimpleBooleanProperty(true));
        rows.setRoot(open("old", item("o")), false);
        rows.setRoot(root, false);
        assertEquals("a", describe(rows));
        rows.setRoot(root, true);
        rows.setRoot(root, false);
        assertEquals("a", describe(rows));

        root.expandedProperty().unbind();
        root.setExpanded(false);
        rows.openAncestors(find(root, "a1"));
        assertEquals("a .a1", describe(rows));
        assertFalse(root.isExpanded(), "its children are shown even so");
    }

    // Another view may keep the same item collapsed.
    @Test
    public void aHiddenRootThatCannotBeExpandedShowsItsChildren() {
        TreeItem<String> old = open("old", item("o"));
        rows.setRoot(old, false);
        TreeItem<String> root = closed("root", closed("a", item("a1")), item("b"));
        root.expandedProperty().bind(new SimpleBooleanProperty(false));
        rows.setRoot(root, false);
        assertEquals("a b", describe(rows));
        old.getChildren().add(item("o2"));
        assertEquals("a b", describe(rows));
        root.getChildren().add(item("c"));
        assertEquals("a b c", describe(rows));

        rows.setRoot(root, true);
        assertEquals("root", describe(rows));
        rows.setRoot(root, false);
        assertEquals("a b c", describe(rows));
        assertFalse(root.isExpanded());
    }

    @Test
    public void openingToALevelChangesTheRowsOnce() {
        TreeItem<String> root = closed("root", closed("a", closed("a1", item("x"))), open("b", open("b1", item("y"))));
        rows.setRoot(root, true);
        List<String> changes = new ArrayList<>();
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                changes.add(describe(rows));
            }
        });

        rows.openToLevel(2);
        assertEquals(List.of("root .a ..a1 .b ..b1"), changes);
        assertFalse(find(root, "b1").isExpanded(), "below the level");
        assertFalse(find(root, "x").isExpanded(), "an item without children stays as it is");

        rows.openToLevel(Integer.MAX_VALUE);
        assertEquals("root .a ..a1 ...x .b ..b1 ...y", describe(rows));
        rows.openToLevel(0);
        assertEquals("root", describe(rows));

        rows.setRoot(root, false);
        rows.openToLevel(0);
        assertEquals("a b", describe(rows), "a hidden root stays open");
        assertTrue(root.isExpanded());
    }

    @Test
    public void openingToALevelDoesNotCreateChildrenBelowIt() {
        int[] asked = new int[1];
        TreeItem<String> lazy = new TreeItem<>("lazy") {
            @Override
            public boolean isLeaf() {
                return false;
            }

            @Override
            public ObservableList<TreeItem<String>> getChildren() {
                asked[0]++;
                return super.getChildren();
            }
        };
        rows.setRoot(open("root", lazy), true);
        asked[0] = 0;

        rows.openToLevel(1);
        assertEquals("root .lazy", describe(rows));
        assertEquals(0, asked[0]);
        rows.openToLevel(2);
        assertTrue(asked[0] > 0);
    }

    @Test
    public void aValueOrGraphicOnlyRendersAgain() {
        TreeItem<String> a = closed("a", item("a1"));
        rows.setRoot(open("root", a), true);
        List<String> told = new ArrayList<>();
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                told.add("rows");
            }

            @Override
            public void itemChanged(TreeItem<String> item) {
                told.add(item == null ? "all" : item.getValue());
            }
        });
        a.setValue("renamed");
        assertEquals(List.of("renamed"), told);
        a.getChildren().get(0).setValue("hidden");
        assertEquals(List.of("renamed"), told);
        rows.refresh();
        assertEquals(List.of("renamed", "all"), told);
    }

    // A handler on an item runs before the one on the root, so a change it makes arrives first.
    @Test
    public void changesMadeWhileAnotherIsBeingToldStillAddUp() {
        TreeItem<String> p = open("p", item("p1"), item("p2"));
        TreeItem<String> q = open("q", item("q1"));
        TreeItem<String> root = open("root", p, q);
        rows.setRoot(root, true);
        p.addEventHandler(TreeItem.<String>childrenModificationEvent(), event -> {
            if (event.wasRemoved()) {
                q.getChildren().addAll(event.getRemovedChildren());
            }
        });
        p.getChildren().remove(0);
        assertEquals("root .p ..p2 .q ..q1 ..p1", describe(rows));
        assertIndicesMatch(root);

        q.addEventHandler(TreeItem.<String>childrenModificationEvent(), event -> {
            if (event.wasAdded() && q.getChildren().size() < 6) {
                q.getChildren().add(0, item("extra" + q.getChildren().size()));
            }
        });
        q.getChildren().add(item("q2"));
        assertEquals("root .p ..p2 .q ..extra5 ..extra4 ..extra3 ..q1 ..p1 ..q2", describe(rows));
        assertIndicesMatch(root);
    }

    @Test
    public void anyRowOfChangesLeavesTheRowsOfAFreshWalk() {
        for (int seed = 0; seed < 40; seed++) {
            Random random = new Random(seed);
            TreeItem<String> root = open("root", item("a"), item("b"));
            boolean showRoot = seed % 2 == 0;
            TreeRows<String> followed = new TreeRows<>();
            followed.setRoot(root, showRoot);
            for (int step = 0; step < 150; step++) {
                change(root, random, "s" + step);
                TreeRows<String> fresh = new TreeRows<>();
                fresh.setRoot(root, showRoot);
                assertEquals(describe(fresh), describe(followed), "seed " + seed + ", step " + step);
                for (int i = 0; i < followed.size(); i++) {
                    assertEquals(i, followed.get(i).index());
                    assertSame(followed.get(i), followed.rowOf(followed.itemAt(i)));
                }
            }
        }
    }

    private static void change(TreeItem<String> root, Random random, String name) {
        List<TreeItem<String>> all = new ArrayList<>();
        collect(root, all);
        TreeItem<String> target = all.get(random.nextInt(all.size()));
        List<TreeItem<String>> children = target.getChildren();
        switch (random.nextInt(6)) {
            case 0, 1 -> {
                List<TreeItem<String>> added = new ArrayList<>();
                for (int i = 0; i <= random.nextInt(4); i++) {
                    added.add(open(name + "-" + i, item(name + "-" + i + "-0")));
                }
                children.addAll(random.nextInt(children.size() + 1), added);
            }
            case 2 -> {
                if (!children.isEmpty()) {
                    children.remove(random.nextInt(children.size()));
                }
            }
            case 3 -> {
                if (children.size() > 1) {
                    int from = random.nextInt(children.size() - 1);
                    children.subList(from, from + 2).clear();
                }
            }
            case 4 -> Collections.shuffle(children, random);
            default -> target.setExpanded(!target.isExpanded());
        }
    }

    private static void collect(TreeItem<String> item, List<TreeItem<String>> out) {
        out.add(item);
        item.getChildren().forEach(child -> collect(child, out));
    }

    private void assertIndicesMatch(TreeItem<String> root) {
        TreeRows<String> fresh = new TreeRows<>();
        fresh.setRoot(root, true);
        assertEquals(describe(fresh), describe(rows));
        for (int i = 0; i < rows.size(); i++) {
            assertEquals(i, rows.indexOf(rows.itemAt(i)));
        }
    }

    // ==================== Listeners ====================

    @Test
    public void aListenerRemovedMeanwhileIsNotTold() {
        rows.setRoot(open("root"), true);
        List<String> told = new ArrayList<>();
        TreeRowsListener<String> second = new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                told.add("second");
            }
        };
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                told.add("first");
                rows.removeListener(second);
            }
        });
        rows.addListener(second);
        rows.setRoot(null, true);
        assertEquals(List.of("first"), told);
    }

    // ==================== Successor ====================

    @Test
    public void theNextSiblingThenThePreviousThenTheParentTakesOver() {
        TreeItem<String> root = open("root",
                open("p", open("a", item("a1")), open("b", item("b1")), open("c", item("c1"))), item("q"));
        rows.setRoot(root, true);
        assertEquals("c", successorAfterRemoving(root, "b", "b1"));
        assertEquals("a", successorAfterRemoving(root, "c", "c"));
        assertEquals("p", successorAfterRemoving(root, "a", "a1"));
        assertEquals("q", successorAfterRemoving(root, "p", "p"));
        assertEquals("root", successorAfterRemoving(root, "q", "q"));
    }

    @Test
    public void severalRemovedTogetherLeaveTheNextOneThatStays() {
        TreeItem<String> root = open("root", item("a"), item("b"), item("c"), item("d"));
        rows.setRoot(root, true);
        TreeItem<String> b = find(root, "b");
        String[] successor = new String[1];
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void childrenRemoved(TreeItem<String> parent) {
                assertFalse(rows.isInTree(b));
                successor[0] = rows.successorOf(b, parent).getValue();
            }
        });
        root.getChildren().subList(1, 3).clear();
        assertEquals("d", successor[0]);
        root.getChildren().setAll(List.of(item("x"), item("y")));
        assertEquals("root", successor[0], "nobody stayed");
    }

    private String successorAfterRemoving(TreeItem<String> root, String removed, String asked) {
        TreeItem<String> askedItem = find(root, asked);
        String[] successor = new String[1];
        TreeRowsListener<String> listener = new TreeRowsListener<>() {
            @Override
            public void childrenRemoved(TreeItem<String> parent) {
                successor[0] = rows.successorOf(askedItem, parent).getValue();
            }
        };
        rows.addListener(listener);
        TreeItem<String> item = find(root, removed);
        item.getParent().getChildren().remove(item);
        rows.removeListener(listener);
        return successor[0];
    }
}
