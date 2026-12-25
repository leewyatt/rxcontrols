package io.github.leewyatt.rxcontrols.internal.tree;

import io.github.leewyatt.rxcontrols.RXTreeView.DropPosition;
import io.github.leewyatt.rxcontrols.RXTreeView.ItemMove;
import javafx.collections.ListChangeListener;
import javafx.scene.control.TreeItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.describe;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.find;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which moves are possible, where they lead, and how they are carried out and taken back. */
public class TreeMovesTest {

    private final TreeRows<String> rows = new TreeRows<>();
    private final TreeSelectionModel<String> model = new TreeSelectionModel<>(rows);
    private final List<ItemMove<String>> moved = new ArrayList<>();
    private final TreeMoves<String> moves = new TreeMoves<>(rows, moved::add);
    private TreeItem<String> root;

    private void show(TreeItem<String> tree) {
        root = tree;
        rows.setRoot(tree, false);
    }

    /** {@code p} with a, b, c, d; {@code q} with e; a closed {@code r} with f. */
    private void showLetters() {
        show(open("root", open("p", item("a"), item("b"), item("c"), item("d")), open("q", item("e")),
                closed("r", item("f"))));
    }

    private TreeItem<String> at(String text) {
        return find(root, text);
    }

    private ItemMove<String> propose(String item, DropPosition position, String target) {
        return moves.propose(at(item), at(target), position);
    }

    private ItemMove<String> make(String item, DropPosition position, String target) {
        ItemMove<String> move = propose(item, position, target);
        assertTrue(move.apply());
        return move;
    }

    private String children(String parent) {
        return String.join(" ", at(parent).getChildren().stream().map(TreeItem::getValue).toList());
    }

    // ==================== Index ====================

    @Test
    public void theIndexCountsWithoutTheItem() {
        showLetters();
        ItemMove<String> move = propose("a", DropPosition.AFTER, "c");
        assertEquals(2, move.getIndex());
        assertSame(at("p"), move.getOldParent());
        assertSame(at("p"), move.getNewParent());
        assertSame(at("c"), move.getTarget());
        assertTrue(move.isIndexFinal());
        assertTrue(move.apply());
        assertEquals("b c a d", children("p"));
        assertEquals(2, move.getIndex(), "where it is now");
        assertEquals(List.of(move), moved);

        assertEquals(1, propose("d", DropPosition.BEFORE, "c").getIndex());
        assertEquals(1, propose("a", DropPosition.INSIDE, "q").getIndex());
        assertEquals(3, propose("b", DropPosition.INSIDE, "p").getIndex());
    }

    @Test
    public void aMoveFromCodeCountsLikeOneByTheUser() {
        showLetters();
        assertTrue(moves.move(at("a"), at("p"), 2));
        assertEquals("b c a d", children("p"));
        assertFalse(moves.move(at("a"), at("p"), 2), "it is there already");
        assertTrue(moves.move(at("a"), at("q"), 99));
        assertEquals("e a", children("q"));
        assertTrue(moves.move(at("a"), at("q"), -1));
        assertEquals("a e", children("q"));
        assertEquals(List.of(), moved, "nobody is told");
    }

    @Test
    public void theTreeStaysATree() {
        showLetters();
        assertNull(propose("p", DropPosition.INSIDE, "p"));
        assertNull(propose("p", DropPosition.INSIDE, "a"));
        assertNull(propose("p", DropPosition.AFTER, "a"));
        assertNull(propose("root", DropPosition.INSIDE, "p"));
        assertNull(propose("a", DropPosition.AFTER, "root"));
        assertFalse(moves.move(at("p"), at("a"), 0));
        assertFalse(moves.move(root, at("a"), 0));
        assertFalse(moves.move(at("a"), item("stranger"), 0));
        assertFalse(moves.move(item("stranger"), at("p"), 0));
        assertEquals("p .a .b .c .d q .e r", describe(rows));
    }

    @Test
    public void theRootOfAPartOfALargerTreeStaysWhereItIs() {
        TreeItem<String> all = open("all", open("part", open("x", item("y")), item("z")), item("other"));
        rows.setRoot(find(all, "part"), true);
        assertNull(moves.propose(find(all, "part"), find(all, "x"), DropPosition.INSIDE));
        assertNull(moves.propose(find(all, "y"), find(all, "part"), DropPosition.AFTER));
        assertNotNull(moves.propose(find(all, "y"), find(all, "part"), DropPosition.INSIDE));
        assertFalse(moves.move(find(all, "part"), find(all, "x"), 0));
    }

    @Test
    public void theValidatorIsAskedAboutPossibleMovesOnly() {
        showLetters();
        List<String> asked = new ArrayList<>();
        moves.setValidator(move -> {
            asked.add(move.getItem().getValue() + " " + move.getPosition() + " " + move.getTarget().getValue());
            return move.getPosition() != DropPosition.INSIDE;
        });
        assertNull(propose("a", DropPosition.INSIDE, "q"));
        assertNull(propose("p", DropPosition.INSIDE, "a"));
        assertNotNull(propose("a", DropPosition.BEFORE, "q"));
        assertEquals(List.of("a INSIDE q", "a BEFORE q"), asked);
        assertTrue(moves.move(at("a"), at("q"), 0), "code is not asked");
    }

    // ==================== Where a drop goes ====================

    private String place(String item, String row, double height, int level) {
        ItemMove<String> move = moves.proposeAt(at(item), rows.indexOf(at(row)), height, level);
        return move == null ? "nowhere" : move.getPosition() + " " + move.getTarget().getValue();
    }

    @Test
    public void nothingGoesNextToAShownRoot() {
        root = open("root", open("outer", item("a")), item("x"), open("last", item("b")));
        rows.setRoot(root, true);
        assertEquals("AFTER last", place("x", "b", 0.9, 0), "as far out as there is a place");
        assertEquals("AFTER outer", place("b", "a", 0.9, 0));
        assertEquals("nowhere", place("b", "root", 0.1, 0));
    }

    @Test
    public void theHeightInTheRowAndTheLevelTellThePlace() {
        show(open("root", open("outer", open("inner", item("a"), item("b"))), item("next"), item("x")));
        assertEquals("BEFORE inner", place("x", "inner", 0.1, 9));
        assertEquals("INSIDE inner", place("x", "inner", 0.5, 9));
        assertEquals("BEFORE a", place("x", "inner", 0.9, 9), "the line is there");
        assertEquals("AFTER a", place("x", "a", 0.9, 0), "one place only between siblings");
        assertEquals("AFTER b", place("x", "b", 0.9, 2));
        assertEquals("AFTER inner", place("x", "b", 0.9, 1));
        assertEquals("AFTER outer", place("x", "b", 0.9, 0));
        assertEquals("AFTER inner", place("b", "b", 0.9, 1), "the last child itself, one level out");
        assertEquals("INSIDE a", place("x", "a", 0.5, 0), "an empty item takes one");
        assertEquals("AFTER x", place("a", "x", 0.9, 0));
        assertEquals("nowhere", place("inner", "a", 0.5, 0));
    }

    @Test
    public void whereItAlreadyIsIsNoPlace() {
        show(open("root", open("p", item("a"), item("b")), item("x")));
        assertEquals("nowhere", place("a", "a", 0.1, 1));
        assertEquals("nowhere", place("a", "a", 0.9, 1));
        assertEquals("nowhere", place("a", "b", 0.1, 1));
        assertEquals("nowhere", place("x", "b", 0.9, 0));
        assertEquals("nowhere", place("b", "p", 0.5, 0), "it is the last child already");
        assertEquals("INSIDE p", place("a", "p", 0.5, 0));
    }

    @Test
    public void theRowIsSplitInTwoWhereNothingGoesInside() {
        show(open("root", open("p", item("a"), item("b")), item("x")));
        moves.setValidator(move -> move.getPosition() != DropPosition.INSIDE);
        assertEquals("BEFORE a", place("x", "a", 0.4, 1));
        assertEquals("AFTER a", place("x", "a", 0.6, 1));
        assertEquals("BEFORE p", place("x", "p", 0.4, 0));
        assertEquals("BEFORE a", place("x", "p", 0.6, 0));
    }

    @Test
    public void belowTheLastRowIsTheEndOfTheRoot() {
        show(open("root", item("a"), open("p", item("b"))));
        assertEquals("INSIDE root", moves.proposeAt(at("a"), rows.size(), 0.1, 5).getPosition() + " root");
        assertSame(root, moves.proposeAt(at("b"), rows.size() + 3, 0.5, 0).getTarget());
        assertNull(moves.proposeAt(at("p"), rows.size(), 0.5, 0), "it is the last one already");
    }

    // ==================== One change ====================

    @Test
    public void movingIsOneChangeOfTheRowsAndKeepsTheSelection() {
        show(open("root", open("p", item("a"), open("x", item("x1"), closed("x2", item("deep")))), open("q", item("e"))));
        model.select(at("x1"));
        List<String> told = new ArrayList<>();
        rows.addListener(new TreeRowsListener<>() {
            @Override
            public void childrenRemoved(TreeItem<String> parent) {
                told.add("removed");
            }

            @Override
            public void itemMoves(TreeItem<String> item) {
                told.add("moves " + item.getValue() + " at " + rows.indexOf(item));
            }

            @Override
            public void rowsChanged(TreeItem<String> changedBranch) {
                told.add(changedBranch.getValue() + ": " + describe(rows));
            }
        });
        List<TreeItem<String>> selections = new ArrayList<>();
        model.selectedItemProperty().addListener((observable, was, now) -> selections.add(now));
        model.getSelectedItems().addListener((ListChangeListener<TreeItem<String>>) change -> selections.add(null));

        make("x", DropPosition.BEFORE, "e");
        assertEquals(List.of("moves x at 2", "q: p .a q .x ..x1 ..x2 .e"), told);
        assertEquals(List.of(), selections);
        assertEquals(4, model.getSelectedIndex());
        assertEquals(List.of(4), model.getSelectedIndices());
        assertTrue(at("x").isExpanded());
        assertFalse(at("x2").isExpanded());
    }

    @Test
    public void aClosedParentTakesTheSelection() {
        showLetters();
        model.select(at("a"));
        make("a", DropPosition.INSIDE, "r");
        assertEquals("p .b .c .d q .e r", describe(rows));
        assertFalse(at("r").isExpanded());
        assertSame(at("r"), model.getSelectedItem());

        // What is selected below the item goes there as well; other items stay as they are.
        showLetters();
        model.select(at("e"));
        make("p", DropPosition.INSIDE, "r");
        assertSame(at("e"), model.getSelectedItem());
        model.select(at("e"));
        make("q", DropPosition.INSIDE, "r");
        assertSame(at("r"), model.getSelectedItem());
    }

    @Test
    public void aHiddenItemMovesAsWell() {
        showLetters();
        make("f", DropPosition.BEFORE, "a");
        assertEquals("p .f .a .b .c .d q .e r", describe(rows));
        make("b", DropPosition.INSIDE, "r");
        make("e", DropPosition.AFTER, "b");
        assertEquals("p .f .a .c .d q r", describe(rows));
        assertEquals("b e", children("r"));
    }

    // ==================== Under a filter ====================

    @Test
    public void anItemGoesNextToTheOnePointedAt() {
        showLetters();
        make("a", DropPosition.AFTER, "c");
        rows.setFilter(item -> !item.getValue().equals("c"));
        assertEquals("p .b .a .d q .e r .f", describe(rows));
        make("d", DropPosition.AFTER, "b");
        assertEquals("p .b .d .a q .e r .f", describe(rows));
        rows.setFilter(null);
        assertEquals("p .b .d .c .a q .e r", describe(rows));
    }

    @Test
    public void aBranchClosedInTheResultsTakesTheSelection() {
        showLetters();
        rows.setFilter(item -> item.getValue().length() == 1 && item.getValue().compareTo("p") < 0);
        assertEquals("p .a .b .c .d q .e r .f", describe(rows));
        rows.setOpen(at("q"), false);
        model.select(at("a"));
        make("a", DropPosition.INSIDE, "q");
        assertEquals("p .b .c .d q r .f", describe(rows));
        assertSame(at("q"), model.getSelectedItem());
    }

    @Test
    public void anItemTheFilterHidesAtItsNewPlaceStaysSelected() {
        // The folder matches, so all of its files show; the other one only leads to a match.
        show(open("root", closed("docs", item("one"), item("two")), closed("src", item("docs.txt"))));
        rows.setFilter(item -> item.getValue().startsWith("docs"));
        rows.setOpen(at("docs"), true);
        assertEquals("docs .one .two src .docs.txt", describe(rows));
        model.select(at("one"));
        make("one", DropPosition.INSIDE, "src");
        assertEquals("docs .two src .docs.txt", describe(rows));
        assertSame(at("one"), model.getSelectedItem());
        assertEquals(-1, model.getSelectedIndex());
    }

    // ==================== Undo ====================

    @Test
    public void undoFindsTheOldPlaceAgain() {
        show(open("root", open("p", item("p1"), open("x", item("x1"), item("x2")), item("p2")), open("q", item("q1"))));
        model.select(at("x"));
        TreeItem<String> x = at("x");
        ItemMove<String> move = make("x", DropPosition.INSIDE, "q");
        assertEquals("p .p1 .p2 q .q1 .x ..x1 ..x2", describe(rows));
        List<TreeItem<String>> selections = new ArrayList<>();
        model.selectedItemProperty().addListener((observable, was, now) -> selections.add(now));
        x.setValue("renamed");
        at("p").getChildren().add(1, item("p1b"));
        assertTrue(move.undo());
        assertEquals("p .p1 .renamed ..x1 ..x2 .p1b .p2 q .q1", describe(rows));
        assertSame(x, model.getSelectedItem());
        assertEquals(List.of(), selections);
        assertEquals(1, moved.size(), "taking back is no move");
        assertFalse(move.undo(), "only once");
    }

    @Test
    public void undoWithoutTheNeighbourAbove() {
        showLetters();
        ItemMove<String> move = make("b", DropPosition.INSIDE, "q");
        at("p").getChildren().remove(at("a"));
        assertTrue(move.undo());
        assertEquals("b c d", children("p"));

        ItemMove<String> first = make("b", DropPosition.INSIDE, "q");
        at("p").getChildren().add(0, item("new"));
        assertTrue(first.undo(), "it was the first one, before c");
        assertEquals("new b c d", children("p"));

        ItemMove<String> within = make("new", DropPosition.AFTER, "c");
        assertEquals("b c new d", children("p"));
        assertTrue(within.undo());
        assertEquals("new b c d", children("p"));
    }

    @Test
    public void undoLeavesNewerFactsAlone() {
        showLetters();
        ItemMove<String> older = make("a", DropPosition.INSIDE, "q");
        ItemMove<String> newer = make("a", DropPosition.BEFORE, "e");
        assertFalse(older.undo(), "moved again since, in the same parent");
        assertTrue(newer.undo());
        assertTrue(older.undo(), "now it is the last one");
        assertEquals("a b c d", children("p"));

        ItemMove<String> byUser = make("a", DropPosition.INSIDE, "q");
        moves.move(at("a"), at("q"), 0);
        assertFalse(byUser.undo(), "code moved it since");

        ItemMove<String> deleted = make("b", DropPosition.INSIDE, "q");
        at("q").getChildren().remove(at("b"));
        assertFalse(deleted.undo());
        assertEquals("a e", children("q"));

        ItemMove<String> orphaned = make("c", DropPosition.INSIDE, "q");
        root.getChildren().remove(at("p"));
        assertFalse(orphaned.undo());
        assertEquals("a e c", children("q"));
    }

    @Test
    public void undoDoesNotCareWhereTheTargetWent() {
        showLetters();
        ItemMove<String> move = make("a", DropPosition.AFTER, "e");
        make("e", DropPosition.INSIDE, "r");
        assertTrue(move.undo());
        assertEquals("a b c d", children("p"));
    }

    // ==================== Apply later ====================

    @Test
    public void applyFindsThePlaceAgain() {
        showLetters();
        ItemMove<String> move = propose("a", DropPosition.AFTER, "e");
        assertEquals(1, move.getIndex());
        at("q").getChildren().addAll(0, List.of(item("new1"), item("new2")));
        assertTrue(move.apply());
        assertEquals("new1 new2 e a", children("q"));
        assertFalse(move.apply(), "only once");
        assertEquals(List.of(move), moved);
        assertTrue(move.undo());
        assertEquals("a b c d", children("p"));
    }

    @Test
    public void applyRefusesWhatIsNotPossibleAnymore() {
        showLetters();
        ItemMove<String> beside = propose("a", DropPosition.AFTER, "e");
        at("q").getChildren().clear();
        assertFalse(beside.apply(), "nothing to go next to");
        assertEquals(-1, beside.getIndex());

        ItemMove<String> gone = propose("a", DropPosition.INSIDE, "q");
        at("p").getChildren().remove(0);
        assertFalse(gone.apply());

        ItemMove<String> below = propose("p", DropPosition.INSIDE, "q");
        TreeItem<String> q = at("q");
        root.getChildren().remove(q);
        assertFalse(below.apply(), "the new parent left");
        at("p").getChildren().add(q);
        assertFalse(below.apply(), "it would end up below itself");
        assertEquals("p .b .c .d .q r", describe(rows));
        assertEquals(List.of(), moved);
    }

    @Test
    public void theLaterWishWinsInWhicheverOrderTheAnswersCome() {
        for (boolean inOrder : new boolean[] {true, false}) {
            showLetters();
            ItemMove<String> first = propose("a", DropPosition.INSIDE, "q");
            ItemMove<String> second = propose("a", DropPosition.INSIDE, "r");
            if (inOrder) {
                assertTrue(first.apply());
                assertTrue(second.apply(), "although the item is not where it was");
                assertSame(at("q"), second.getOldParent());
            } else {
                assertTrue(second.apply());
                assertFalse(first.apply());
            }
            assertEquals("f a", children("r"));
        }
    }
}
