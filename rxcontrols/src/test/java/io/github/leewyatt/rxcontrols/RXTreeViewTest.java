package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems;
import io.github.leewyatt.rxcontrols.skins.RXTreeViewSkin;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBoxTreeItem;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Region;
import javafx.scene.shape.Circle;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Set;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.numbered;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The properties of an {@link RXTreeView}, its cells, its placeholder and its life cycle. */
class RXTreeViewTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    private static TreeItem<String> letters() {
        return open("root", open("a", item("a1"), item("a2")), closed("b", item("b1")), item("c"));
    }

    private static boolean has(Node node, String pseudoClass) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass(pseudoClass));
    }

    // ==================== Rows and cells ====================

    @Test
    void anExistingTreeShowsAsItIs() throws Exception {
        runFx(() -> {
            TreeItem<String> root = letters();
            Circle icon = new Circle(4.0);
            root.getChildren().get(2).setGraphic(icon);
            root.getChildren().add(new CheckBoxTreeItem<>("d"));
            TreeViewTestSupport tree = new TreeViewTestSupport(root);
            assertEquals("root a a1 a2 b c d", tree.shown());
            assertSame(icon, tree.cell("c").getGraphic());
            assertTrue(tree.view.isItemVisible(tree.item("a1")));
            assertFalse(tree.view.isItemVisible(tree.item("b1")));
            assertTrue(has(tree.cell("a"), "branch") && has(tree.cell("a"), "expanded"));
            assertTrue(has(tree.cell("b"), "branch") && !has(tree.cell("b"), "expanded"));
            assertFalse(has(tree.cell("c"), "branch") || has(tree.cell("c"), "expanded"));
        });
    }

    @Test
    void everyRowKeepsTheGraphicOfItsItem() throws Exception {
        runFx(() -> {
            for (boolean ownCells : new boolean[] {false, true}) {
                TreeItem<String> root = open("root", numbered("a", "a", 20), numbered("b", "b", 20));
                for (TreeItem<String> branch : root.getChildren()) {
                    branch.setGraphic(new Circle(4.0));
                    branch.getChildren().forEach(item -> item.setGraphic(new Circle(4.0)));
                }
                TreeViewTestSupport tree = new TreeViewTestSupport(root);
                tree.view.setShowRoot(false);
                if (ownCells) {
                    tree.view.setCellFactory(view -> new RXTreeCell<>() {
                        @Override
                        protected void updateItem(String item, boolean empty) {
                            super.updateItem(item, empty);
                            setText(empty ? null : item);
                            setGraphic(empty ? null : getTreeItem().getGraphic());
                        }
                    });
                }
                tree.layout();
                assertGraphicsShown(tree);
                for (double offset : new double[] {28.0, 0.0, 300.0, 272.0}) {
                    tree.scrollToOffset(offset);
                    assertGraphicsShown(tree);
                }
                tree.scrollToOffset(0.0);
                tree.item("a").getChildren().remove(2, 6);
                tree.layout();
                assertGraphicsShown(tree);
                tree.item("a").setExpanded(false);
                tree.layout();
                assertGraphicsShown(tree);
                tree.view.setFilter(item -> item.getValue().endsWith("7"));
                tree.layout();
                assertGraphicsShown(tree);
                tree.view.setFilter(null);
                tree.layout();
                assertGraphicsShown(tree);
            }
        });
    }

    private static void assertGraphicsShown(TreeViewTestSupport tree) {
        for (String text : tree.shown().split(" ")) {
            assertSame(tree.cell(text), tree.item(text).getGraphic().getParent(), text);
        }
    }

    @Test
    void aGraphicTheCellBringsItselfStays() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(numbered("a", "a", 30));
            tree.view.setCellFactory(view -> {
                RXTreeCell<String> cell = new RXTreeCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(item);
                    }
                };
                cell.setGraphic(new Circle(4.0));
                return cell;
            });
            tree.layout();
            tree.scrollToOffset(100.0);
            assertNotNull(tree.cell("a5").getGraphic());
        });
    }

    @Test
    void theFilteredStateIsAPseudoClass() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            assertFalse(has(tree.view, "filtered"));
            tree.view.setFilter(item -> true);
            assertTrue(has(tree.view, "filtered"));
            tree.view.setFilter(null);
            assertFalse(has(tree.view, "filtered"));

            RXTreeView<String> filteredBefore = new RXTreeView<>(letters());
            filteredBefore.setFilter(item -> true);
            new TreeViewTestSupport(filteredBefore);
            assertTrue(has(filteredBefore, "filtered"));
        });
    }

    @Test
    void hidingTheRootShowsItsChildrenAsTheTopLevel() throws Exception {
        runFx(() -> {
            TreeItem<String> root = letters();
            root.setExpanded(false);
            TreeViewTestSupport tree = new TreeViewTestSupport(root);
            assertEquals("root", tree.shown());
            tree.view.setShowRoot(false);
            tree.layout();
            assertEquals("a a1 a2 b c", tree.shown());
            assertTrue(root.isExpanded());
            tree.view.setShowRoot(true);
            tree.layout();
            assertEquals("root a a1 a2 b c", tree.shown());
        });
    }

    @Test
    void theTextsFollowTheValuesAndTheConverter() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            tree.item("a1").setValue("renamed");
            tree.item("c").setValue(null);
            tree.layout();
            assertEquals("root a renamed a2 b ", tree.shown());
            tree.view.setConverter(new StringConverter<>() {
                @Override
                public String toString(String value) {
                    return value == null ? "none" : value.toUpperCase();
                }

                @Override
                public String fromString(String text) {
                    throw new AssertionError("never called");
                }
            });
            tree.layout();
            assertEquals("ROOT A RENAMED A2 B none", tree.shown());
        });
    }

    @Test
    void theContentStartsBehindTheIndentAndTheArrow() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            double level0 = textStart(tree, "root");
            double level1 = textStart(tree, "a");
            assertEquals(level1, textStart(tree, "c"), "a leaf keeps the room of the arrow");
            double level2 = textStart(tree, "a1");
            assertEquals(level1 - level0, level2 - level1, 1.0);
            assertTrue(level1 - level0 >= 17.0 && level1 - level0 <= 21.0, "1.5em, is " + (level1 - level0));
            for (RXTreeCell<String> cell : tree.cells()) {
                cell.setIndent(40.0);
            }
            tree.layout();
            assertEquals(40.0, textStart(tree, "a") - textStart(tree, "root"), 1.0);
            for (RXTreeCell<String> cell : tree.cells()) {
                cell.setIndent(Double.NaN);
            }
            tree.layout();
            assertEquals(18.0, textStart(tree, "a") - textStart(tree, "root"), 1.0);
        });
    }

    private static double textStart(TreeViewTestSupport tree, String text) {
        return tree.cell(text).lookup(".text").getBoundsInParent().getMinX();
    }

    @Test
    void aCustomCellGetsItsTreeItemAndKeepsItsNodes() throws Exception {
        runFx(() -> {
            RXTreeView<String> view = new RXTreeView<>(numbered("root", "n", 200));
            int[] created = {0};
            view.setCellFactory(owner -> {
                created[0]++;
                assertSame(view, owner);
                return new RXTreeCell<>() {
                    @Override
                    protected void updateItem(String text, boolean empty) {
                        super.updateItem(text, empty);
                        assertEquals(empty, getTreeItem() == null);
                        setText(empty ? null : getTreeItem().getValue() + "!");
                    }
                };
            });
            TreeViewTestSupport tree = new TreeViewTestSupport(view);
            for (int offset = 0; offset < 4000; offset += 130) {
                tree.scrollToOffset(offset);
            }
            assertTrue(created[0] <= 12, "created " + created[0]);
            view.setCellFactory(null);
            tree.scrollToOffset(0);
            assertEquals("n1", tree.cells().get(2).getText());
        });
    }

    // ==================== Styling ====================

    @Test
    void theRootShowsItsStatesAsPseudoClasses() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            assertFalse(has(tree.view, "empty") || has(tree.view, "multiple"));
            tree.multiple();
            assertTrue(has(tree.view, "multiple"));
            tree.view.setSelectionModel(null);
            assertFalse(has(tree.view, "multiple"));
            tree.view.setRoot(null);
            assertTrue(has(tree.view, "empty"));
        });
    }

    @Test
    void theRowOfTheCursorAndSelectedRowsAreMarked() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            tree.click("b");
            assertTrue(has(tree.cell("b"), "focused") && tree.cell("b").isSelected());
            tree.click("c");
            assertFalse(has(tree.cell("b"), "focused") || tree.cell("b").isSelected());
        });
    }

    // ==================== Placeholder ====================

    @Test
    void thePlaceholderShowsWithoutRowsAndGivesTheFocusBack() throws Exception {
        runFx(() -> {
            Button load = new Button("Load");
            RXTreeView<String> view = new RXTreeView<>();
            view.setPlaceholder(load);
            TreeViewTestSupport tree = new TreeViewTestSupport(view);
            assertTrue(load.getParent().isVisible());
            load.requestFocus();
            assertSame(load, tree.scene.getFocusOwner());
            view.setRoot(letters());
            tree.layout();
            assertNull(load.getParent());
            assertSame(view, tree.scene.getFocusOwner());
            assertEquals("root a a1 a2 b c", tree.shown());

            // A hidden root without children has no rows either.
            view.setShowRoot(false);
            view.setRoot(item("empty"));
            tree.layout();
            assertNotNull(load.getParent());
        });
    }

    // ==================== Life cycle ====================

    /** Another class, as a control ignores another skin of the same one. */
    private static final class OtherSkin extends RXTreeViewSkin<String> {
        OtherSkin(RXTreeView<String> view) {
            super(view);
        }
    }

    @Test
    void anotherSkinShowsTheSameState() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            tree.multiple();
            tree.click("a1");
            tree.click("b", TreeViewTestSupport.Held.SHORTCUT);
            OtherSkin unused = new OtherSkin(tree.view);
            tree.layout();
            assertEquals(6, tree.cells().size(), "a skin that is not installed adds nothing");
            unused.dispose();

            tree.view.setSkin(new OtherSkin(tree.view));
            tree.layout();
            assertEquals("root a a1 a2 b c", tree.shown());
            assertEquals("a1 b", tree.selected());
            assertEquals("b", tree.focused());
            assertTrue(tree.cell("a1").isSelected());
            tree.key(KeyCode.DOWN);
            assertEquals("c", tree.focused(), "one key press moves by one row");
            tree.view.setSkin(null);
            assertEquals(List.of(), tree.view.getChildrenUnmodifiable());
        });
    }

    @Test
    void aRemovedSkinGivesTheGraphicsBack() throws Exception {
        runFx(() -> {
            Circle icon = new Circle(4.0);
            TreeViewTestSupport tree = new TreeViewTestSupport(open("root", new TreeItem<>("a", icon)));
            assertSame(tree.cell("a"), icon.getParent());
            tree.view.setSkin(null);
            assertNull(icon.getParent());
            assertSame(icon, tree.item("a").getGraphic());
        });
    }

    @Test
    void aViewIsReleasedWhileItsItemsStay() throws Exception {
        TreeItem<String> root = onFx(RXTreeViewTest::letters);
        WeakReference<RXTreeView<String>> view = onFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(root);
            tree.click("a1");
            return new WeakReference<>(tree.view);
        });
        assertReleased(view);
        assertNotNull(TreeTestItems.find(root, "a1"));
    }

    static void assertReleased(WeakReference<?> reference) throws InterruptedException {
        for (int i = 0; i < 50 && reference.get() != null; i++) {
            System.gc();
            // An FX task in between drops what the last one still held on its stack.
            runFx(() -> { });
            Thread.sleep(20);
        }
        assertNull(reference.get(), "still reachable");
    }

    @Test
    void anItemThatLeftTheTreeIsReleased() throws Exception {
        TreeViewTestSupport tree = onFx(() -> new TreeViewTestSupport(letters()));
        WeakReference<TreeItem<String>> removed = onFx(() -> {
            tree.click("a1");
            TreeItem<String> a = tree.item("a");
            a.getParent().getChildren().remove(a);
            tree.layout();
            return new WeakReference<>(a);
        });
        assertReleased(removed);
        assertEquals("b", onFx(tree::selected));
    }

    @Test
    void theSizesComeFromTheRows() throws Exception {
        runFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(letters());
            assertEquals(282.0, tree.view.prefHeight(-1));
            tree.view.setFixedCellSize(40.0);
            assertEquals(402.0, tree.view.prefHeight(-1));
            assertTrue(tree.view.minWidth(-1) < 40.0);
            assertEquals(Region.USE_COMPUTED_SIZE, tree.view.getPrefWidth());
            assertEquals(Set.of(), Set.copyOf(tree.view.lookupAll(".placeholder > *")));
        });
    }
}
