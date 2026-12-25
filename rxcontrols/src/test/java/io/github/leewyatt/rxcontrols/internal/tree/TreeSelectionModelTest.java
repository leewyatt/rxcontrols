package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.collections.ListChangeListener;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.find;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The selection of a tree belongs to its items, whatever happens to the rows around them. */
public class TreeSelectionModelTest {

    private final TreeRows<String> rows = new TreeRows<>();
    private final TreeSelectionModel<String> model = new TreeSelectionModel<>(rows);
    private final List<String> events = new ArrayList<>();

    private TreeItem<String> root;

    private void show(TreeItem<String> shown) {
        root = shown;
        rows.setRoot(shown, true);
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

    // ==================== Selecting ====================

    @Test
    public void singleModeKeepsOne() {
        show(open("root", item("a"), item("b")));
        assertTrue(model.isEmpty());
        assertEquals(SelectionMode.SINGLE, model.getSelectionMode());
        model.select(1);
        model.select(2);
        assertEquals("b@2 [b] [2]", state());
        assertTrue(model.isSelected(2));
        assertFalse(model.isSelected(1));
        model.selectIndices(0, 1);
        assertEquals("a@1 [a] [1]", state());
        model.selectAll();
        assertEquals("a@1 [a] [1]", state());
        model.clearSelection();
        assertEquals("-@-1 [] []", state());
    }

    @Test
    public void multipleModeKeepsTheOrderOfSelectingAndSortsTheIndices() {
        show(open("root", item("a"), item("b"), item("c")));
        model.setSelectionMode(SelectionMode.MULTIPLE);
        model.select(3);
        model.selectIndices(1, 0, 99);
        assertEquals("root@0 [c, a, root] [0, 1, 3]", state());
        model.clearSelection(0);
        assertEquals("a@1 [c, a] [1, 3]", state());
        model.clearAndSelect(2);
        assertEquals("b@2 [b] [2]", state());
        model.select(99);
        model.clearAndSelect(-1);
        assertEquals("b@2 [b] [2]", state());
        model.selectAll();
        assertEquals("b@2 [root, a, b, c] [0, 1, 2, 3]", state());
    }

    @Test
    public void aRangeIsOneChange() {
        show(open("root", item("a"), item("b"), item("c")));
        model.setSelectionMode(SelectionMode.MULTIPLE);
        model.select(0);
        record();
        model.selectRows(3, 1, false);
        assertEquals("a@1 [c, b, a] [1, 2, 3]", state());
        assertEquals(List.of("index", "item", "items", "indices"), events);
        model.selectRows(0, 0, true);
        assertEquals("root@0 [c, b, a, root] [0, 1, 2, 3]", state());
    }

    @Test
    public void theListsTellWhatWasReplaced() {
        show(open("root", item("a"), item("b"), item("c")));
        model.setSelectionMode(SelectionMode.MULTIPLE);
        List<String> changes = new ArrayList<>();
        model.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
            while (change.next()) {
                changes.add(change.getFrom() + ": " + change.getRemoved() + " -> " + change.getAddedSubList());
            }
        });
        model.selectIndices(0, 1);
        model.selectRows(3, 2, false);
        model.clearSelection();
        assertEquals(List.of("0: [] -> [0, 1]", "0: [0, 1] -> [2, 3]", "0: [2, 3] -> []"), changes);
    }

    @Test
    public void selectingAnItemOpensItsAncestors() {
        TreeItem<String> deep = item("deep");
        show(closed("root", closed("a", deep), item("b")));
        model.select(deep);
        assertEquals("deep@2 [deep] [2]", state());
        model.select(item("foreign"));
        assertEquals("deep@2 [deep] [2]", state());
        model.select(null);
        assertTrue(model.isEmpty());
    }

    @Test
    public void nextAndPreviousStartAtTheSelectedRow() {
        show(open("root", item("a"), item("b")));
        model.selectNext();
        assertEquals(0, model.getSelectedIndex());
        model.selectNext();
        assertEquals(1, model.getSelectedIndex());
        model.selectLast();
        model.selectNext();
        assertEquals(2, model.getSelectedIndex());
        model.selectPrevious();
        assertEquals(1, model.getSelectedIndex());
        model.selectFirst();
        model.selectPrevious();
        assertEquals(0, model.getSelectedIndex());
    }

    @Test
    public void leavingMultipleModeKeepsTheLead() {
        show(open("root", item("a"), item("b"), item("c")));
        model.setSelectionMode(SelectionMode.MULTIPLE);
        model.selectIndices(1, 2, 3);
        model.setSelectionMode(SelectionMode.SINGLE);
        assertEquals("c@3 [c] [3]", state());
    }

    @Test
    public void whoeverListensSeesTheWholeSelection() {
        show(open("root", item("a"), item("b")));
        model.select(1);
        List<String> seen = new ArrayList<>();
        model.getSelectedItems().addListener((ListChangeListener<TreeItem<String>>) change -> seen.add(state()));
        model.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> seen.add(state()));
        model.selectedItemProperty().addListener((observable, was, now) -> seen.add(state()));
        model.select(2);
        assertEquals(List.of("b@2 [b] [2]", "b@2 [b] [2]", "b@2 [b] [2]"), seen);
    }

    @Test
    public void aListenerThatSelectsSomethingElseHasTheLastWord() {
        show(open("root", item("a"), item("b")));
        TreeItem<String> a = find(root, "a");
        model.selectedItemProperty().addListener((observable, was, now) -> {
            if (now == a) {
                model.select(2);
            }
        });
        model.select(1);
        assertEquals("b@2 [b] [2]", state());

        model.setSelectionMode(SelectionMode.MULTIPLE);
        model.clearSelection();
        model.getSelectedItems().addListener((ListChangeListener<TreeItem<String>>) change -> {
            if (change.getList().contains(root)) {
                model.clearAndSelect(2);
            }
        });
        model.select(0);
        assertEquals("b@2 [b] [2]", state());
    }

    // ==================== Following the rows ====================

    @Test
    public void rowsThatComeAndGoElsewhereOnlyChangeTheNumbers() {
        TreeItem<String> a = open("a", item("a1"), item("a2"));
        show(open("root", a, item("b")));
        TreeItem<String> b = find(root, "b");
        model.select(b);
        record();
        a.getChildren().add(1, item("n"));
        assertEquals("b@5 [b] [5]", state());
        a.getChildren().remove(0);
        a.setExpanded(false);
        assertEquals("b@2 [b] [2]", state());
        root.getChildren().remove(a);
        assertEquals("b@1 [b] [1]", state());
        assertFalse(events.contains("item") || events.contains("items"), events.toString());
        assertSame(b, model.getSelectedItem());
    }

    @Test
    public void collapsingOverTheLeadSelectsTheCollapsedItem() {
        TreeItem<String> a = open("a", open("a1", item("a11")));
        show(open("root", a, item("b")));
        model.setSelectionMode(SelectionMode.MULTIPLE);
        model.select(find(root, "b"));
        model.select(find(root, "a11"));
        a.setExpanded(false);
        assertEquals("a@1 [b, a] [1, 2]", state());

        a.setExpanded(true);
        model.clearSelection();
        model.select(find(root, "a11"));
        model.select(find(root, "b"));
        a.setExpanded(false);
        assertEquals("b@2 [b] [2]", state(), "the lead is still shown");
    }

    @Test
    public void removingTheOnlySelectedItemSelectsItsSuccessor() {
        show(open("root", open("p", item("a"), item("b"), item("c"))));
        TreeItem<String> p = find(root, "p");
        model.select(find(root, "b"));
        record();
        p.getChildren().remove(1);
        assertEquals("c@3 [c] [3]", state());
        p.getChildren().remove(1);
        assertEquals("a@2 [a] [2]", state());
        p.getChildren().clear();
        assertEquals("p@1 [p] [1]", state());
        root.getChildren().clear();
        assertEquals("root@0 [root] [0]", state());
    }

    @Test
    public void removingOneOfSeveralKeepsTheOthers() {
        show(open("root", item("a"), item("b"), item("c"), item("d")));
        model.setSelectionMode(SelectionMode.MULTIPLE);
        model.selectIndices(1, 2, 3);
        for (TreeItem<String> selected : List.copyOf(model.getSelectedItems())) {
            root.getChildren().remove(selected);
        }
        assertEquals("d@1 [d] [1]", state());
    }

    @Test
    public void anotherTreeStartsWithoutSelection() {
        show(open("root", item("a")));
        model.select(1);
        show(open("other", item("a")));
        assertEquals("-@-1 [] []", state());

        // Also when the item is in the other tree as well.
        TreeItem<String> folder = open("folder", item("x"));
        show(open("root", folder));
        model.select(folder);
        show(folder);
        assertEquals("-@-1 [] []", state());
    }
}
