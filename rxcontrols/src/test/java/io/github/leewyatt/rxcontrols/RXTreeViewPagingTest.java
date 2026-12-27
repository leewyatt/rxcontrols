package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXTreeView.LoadState;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import io.github.leewyatt.rxcontrols.skins.RXTreeViewSkin;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.ROW;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.is;
import static io.github.leewyatt.rxcontrols.TreeViewTestSupport.numbered;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When an {@link RXTreeView} asks for pages by itself, and what its status rows do. */
class RXTreeViewPagingTest {

    // Longer than a loading indicator is held back.
    private static final long INDICATOR_DUE = 260;

    private Locale locale;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    @BeforeEach
    void useEnglish() {
        locale = Locale.getDefault();
        Locale.setDefault(Locale.ENGLISH);
    }

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(locale);
    }

    /** A tree view in a scene whose loader the test answers for. */
    private static final class Tree {

        final TreeTestLoader loader = new TreeTestLoader();
        final TreeViewTestSupport shown;
        final RXTreeView<String> view;

        @SafeVarargs
        Tree(TreeItem<String>... items) {
            shown = new TreeViewTestSupport(open("root", items));
            view = shown.view;
            view.setChildrenLoader(loader);
            shown.layout();
        }

        void expand(String text) {
            shown.item(text).setExpanded(true);
            shown.layout();
        }
    }

    /** a with one child and a page to come that nobody asks for by itself, and b behind it. */
    private static Tree waiting() {
        Tree tree = new Tree(item("a"), item("b"));
        tree.view.setAutoLoadMore(false);
        tree.expand("a");
        tree.loader.answer("a", 1, "a0");
        tree.shown.layout();
        assertEquals("root a a0 b", tree.shown.shown());
        assertEquals("Load more", tree.shown.said());
        return tree;
    }

    // ==================== Asking ahead ====================

    /** rd with 50 children and sales with 100, both with more to come. */
    private static Tree departments() throws InterruptedException {
        Tree tree = onFx(() -> {
            Tree created = new Tree(item("rd"), item("sales"));
            created.view.setAutoLoadMore(false);
            created.expand("rd");
            created.expand("sales");
            created.loader.answerNumbered("rd", 50, "rd-", 0, 50);
            created.loader.answerNumbered("sales", 100, "sales-", 0, 100);
            created.view.setAutoLoadMore(true);
            return created;
        });
        tree.shown.settle();
        assertEquals("rd sales", tree.loader.asked());
        return tree;
    }

    // root and rd are above rd-0.
    private static double offsetOfRd(int index) {
        return (2 + index) * ROW;
    }

    private static double offsetOfSales(int index) {
        // rd-0 .. rd-49, the status row and sales are in between.
        return offsetOfRd(52 + index);
    }

    @Test
    void theEndOfABranchInTheMiddleIsAskedForOnce() throws Exception {
        Tree tree = departments();
        // The end is more than a viewport below the last visible row.
        runFx(() -> tree.shown.scrollToOffset(offsetOfRd(25)));
        tree.shown.settle();
        assertEquals("rd sales", tree.loader.asked());
        for (int i = 0; i < 10; i++) {
            runFx(() -> tree.shown.scrollToOffset(offsetOfRd(35)));
            tree.shown.settle();
            runFx(() -> tree.shown.scrollToOffset(offsetOfRd(0)));
            tree.shown.settle();
        }
        assertEquals("rd sales rd@50", tree.loader.asked());
    }

    @Test
    void anEndAboveTheViewportIsNotAskedFor() throws Exception {
        Tree tree = departments();
        runFx(() -> tree.shown.scrollToOffset(offsetOfSales(20)));
        tree.shown.settle();
        assertEquals("rd sales", tree.loader.asked());
    }

    @Test
    void twoBranchesLoadAtOnceAndTheReaderStays() throws Exception {
        Tree tree = departments();
        runFx(() -> tree.shown.scrollToOffset(offsetOfRd(40)));
        tree.shown.settle();
        runFx(() -> tree.shown.scrollToOffset(offsetOfSales(85) + 10.0));
        tree.shown.settle();
        assertEquals("rd sales rd@50 sales@100", tree.loader.asked());
        runFx(() -> {
            String before = tree.shown.shown();
            double top = tree.shown.top("sales-85");
            assertEquals(-10.0, top);
            tree.loader.answerNumbered("sales@100", null, "sales-", 100, 50);
            tree.shown.layout();
            tree.loader.answerNumbered("rd@50", null, "rd-", 50, 50);
            tree.shown.layout();
            assertEquals(top, tree.shown.top("sales-85"));
            assertEquals(before, tree.shown.shown());
            assertEquals(100, tree.shown.item("rd").getChildren().size());
            assertEquals(150, tree.shown.item("sales").getChildren().size());
        });
    }

    @Test
    void smallPagesFillTheViewportAndTheOneBelow() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        TreeViewTestSupport tree = onFx(() -> {
            RXTreeView<String> view = new RXTreeView<>(item("root"));
            view.setShowRoot(false);
            view.setBranchFilter(item -> false);
            view.setChildrenLoader(request -> {
                requests.incrementAndGet();
                int from = request.getLoadedCount();
                return CompletableFuture.completedFuture(
                        TreeTestLoader.page(from + 2, "n" + from, "n" + (from + 1)));
            });
            return new TreeViewTestSupport(view);
        });
        for (int i = 0; i < 10; i++) {
            tree.settle();
        }
        // Ten rows are visible, and the end is behind the ten rows after them.
        assertEquals(10, requests.get());
        assertEquals(20, tree.view.getRoot().getChildren().size());
    }

    @Test
    void afterAnEmptyPageOrAFailureTheUserIsAsked() throws Exception {
        Tree tree = onFx(() -> {
            Tree created = new Tree(item("a"));
            created.expand("a");
            return created;
        });
        runFx(() -> tree.loader.answer("a", 7));
        tree.shown.settle();
        assertEquals("a", tree.loader.asked());
        runFx(() -> {
            assertEquals("Load more", tree.shown.said());
            tree.shown.click(tree.shown.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals("a a@7", tree.loader.asked());
            tree.loader.fail("a@7");
        });
        tree.shown.settle();
        runFx(() -> {
            assertEquals("a a@7", tree.loader.asked());
            assertEquals("Couldn't load, Retry", tree.shown.said());
            assertTrue(is(tree.shown.statusRow(), "failed"));
            tree.shown.click(tree.shown.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals("a a@7 a@7", tree.loader.asked());
            tree.loader.answer("a@7", 8, "a0");
        });
        // The page after one that brought something comes by itself again.
        tree.shown.settle();
        assertEquals("a a@7 a@7 a@8", tree.loader.asked());
    }

    @Test
    void withoutAutoLoadMoreOnlyTheUserAsks() throws Exception {
        Tree tree = onFx(RXTreeViewPagingTest::waiting);
        tree.shown.settle();
        assertEquals("a", tree.loader.asked());
        runFx(() -> tree.view.setAutoLoadMore(true));
        tree.shown.settle();
        assertEquals("a a@1", tree.loader.asked());
    }

    @Test
    void anotherSkinGoesOnWhereTheFirstOneWas() throws Exception {
        Tree tree = onFx(() -> {
            Tree created = waiting();
            created.view.setAutoLoadMore(true);
            // The look ahead of this pass is still to come when the skin goes.
            created.shown.layout();
            created.view.setSkin(null);
            return created;
        });
        runFx(() -> assertEquals("a", tree.loader.asked()));
        runFx(() -> tree.view.setSkin(new RXTreeViewSkin<>(tree.view)));
        tree.shown.settle();
        assertEquals("a a@1", tree.loader.asked());
        runFx(() -> {
            tree.loader.answer("a@1", null, "a1");
            tree.shown.layout();
            assertEquals("root a a0 a1 b", tree.shown.shown());
        });
    }

    // ==================== Indicators ====================

    @Test
    void onlyASlowFirstPageShowsAnIndicatorAtTheArrow() throws Exception {
        Tree tree = onFx(() -> {
            Tree created = new Tree(item("a"), item("b"));
            created.shown.mouse(MouseEvent.MOUSE_PRESSED,
                    created.shown.arrow("a").localToScene(5.0, 5.0), MouseButton.PRIMARY, 1);
            created.shown.layout();
            assertEquals(LoadState.LOADING, created.view.getLoadState(created.shown.item("a")));
            assertFalse(is(created.shown.cell("a"), "loading"));
            assertNull(created.shown.cell("a").lookup(".loading-indicator"));
            return created;
        });
        Thread.sleep(INDICATOR_DUE);
        runFx(() -> {
            // Nothing but the time that went by asks for this pass.
            assertTrue(tree.view.lookup(".viewport") instanceof Parent viewport && viewport.isNeedsLayout());
            tree.shown.layout();
            RXTreeCell<String> cell = tree.shown.cell("a");
            assertTrue(is(cell, "loading"));
            assertTrue(is(cell, "expanded"));
            assertNotNull(cell.lookup(".loading-indicator"));
            assertTrue(cell.lookup(".loading-graphic-slot").isVisible());
            assertFalse(cell.lookup(".arrow").isVisible());
            assertFalse(is(tree.shown.cell("b"), "loading"));

            // The press on the arrow still collapses the branch.
            tree.shown.click(tree.shown.arrow("a"), MouseButton.PRIMARY, 1);
            assertFalse(tree.shown.item("a").isExpanded());
            tree.loader.answer("a", null, "a0");
            tree.shown.layout();
            assertFalse(is(tree.shown.cell("a"), "loading"));
            assertFalse(tree.shown.cell("a").lookup(".loading-graphic-slot").isVisible());
            assertTrue(tree.shown.cell("a").lookup(".arrow").isVisible());
        });
    }

    @Test
    void aStatusRowChangesOnlyWhenTheAnswerTakesLong() throws Exception {
        Tree tree = onFx(() -> {
            Tree created = waiting();
            created.shown.click(created.shown.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals("a a@1", created.loader.asked());
            assertEquals("Load more", created.shown.said());
            return created;
        });
        Thread.sleep(INDICATOR_DUE);
        runFx(() -> {
            tree.shown.layout();
            assertEquals("Loading…", tree.shown.said());
            assertTrue(is(tree.shown.statusRow(), "loading"));
            assertNotNull(tree.shown.statusRow().lookup(".loading-indicator"));
            assertTrue(tree.shown.statusRow().lookup(".loading-graphic-slot").isVisible());
            // Nothing more to ask for while it loads.
            tree.shown.click(tree.shown.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals("a a@1", tree.loader.asked());
        });
    }

    @Test
    void theStatusRowStandsWithTheChildrenOfItsBranch() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            Node text = tree.shown.cell("a0").lookup(".text");
            Node action = tree.shown.statusRow().lookup(".action").lookup(".text");
            for (int size = 11; size <= 18; size++) {
                tree.view.setStyle("-fx-font-size: " + size + "px;");
                tree.shown.layout();
                assertEquals(text.localToScene(0.0, 0.0).getX(), action.localToScene(0.0, 0.0).getX(), 0.01,
                        size + "px");
            }
            assertEquals(3 * ROW, tree.shown.statusRow().getLayoutY());
            assertEquals(ROW, tree.shown.statusRow().getLayoutBounds().getHeight());
        });
    }

    // ==================== Texts ====================

    /** a, whose first page failed, and b with a page to come. */
    private static Tree failedAndWaiting() {
        Tree tree = new Tree(item("a"), item("b"));
        tree.view.setAutoLoadMore(false);
        tree.expand("a");
        tree.loader.fail("a");
        tree.expand("b");
        tree.loader.answer("b", 1, "b0");
        tree.shown.layout();
        assertEquals("Couldn't load, Retry | Load more", tree.shown.said());
        return tree;
    }

    /** What is painted in the status rows, from the top. */
    private static String painted(Tree tree) {
        return String.join(" | ", tree.shown.statusRows().stream()
                .map(row -> String.join(" ", row.lookupAll(".label").stream().filter(Node::isVisible)
                        .map(label -> ((Label) label).getText()).toList())).toList());
    }

    @Test
    void theApplicationSaysWhatTheStatusRowsSay() throws Exception {
        Tree tree = onFx(() -> {
            Tree created = failedAndWaiting();
            created.view.setLoadFailedText("No answer");
            created.shown.layout();
            assertEquals("No answer Retry | Load more", painted(created));
            created.view.setRetryButtonText("Once more");
            created.shown.layout();
            assertEquals("No answer Once more | Load more", painted(created));
            created.view.setLoadMoreButtonText("More people");
            created.shown.layout();
            assertEquals("No answer Once more | More people", painted(created));
            assertEquals("No answer, Once more | More people", created.shown.said());
            created.shown.click(created.shown.statusRows().get(1), MouseButton.PRIMARY, 1);
            return created;
        });
        Thread.sleep(INDICATOR_DUE);
        runFx(() -> {
            tree.shown.layout();
            assertEquals("No answer Once more | Loading…", painted(tree));
            tree.view.setLoadingText("Loading people");
            tree.shown.layout();
            assertEquals("No answer Once more | Loading people", painted(tree));
            assertEquals("No answer, Once more | Loading people", tree.shown.said());
        });
    }

    @Test
    void aStatusRowThatCanBeClickedIsNeverBlank() throws Exception {
        for (String none : new String[]{null, ""}) {
            Tree tree = onFx(() -> {
                Tree created = failedAndWaiting();
                created.view.setLoadFailedText(none);
                created.view.setRetryButtonText(none);
                created.view.setLoadMoreButtonText(none);
                created.view.setLoadingText(none);
                created.shown.layout();
                assertEquals("Retry | Load more", painted(created));
                assertEquals("Retry | Load more", created.shown.said());
                created.shown.click(created.shown.statusRows().get(1), MouseButton.PRIMARY, 1);
                return created;
            });
            Thread.sleep(INDICATOR_DUE);
            runFx(() -> {
                tree.shown.layout();
                // The indicator is left, and what a screen reader says.
                assertEquals("Retry | ", painted(tree));
                assertEquals("Retry | Loading…", tree.shown.said());
            });
        }
    }

    // ==================== Loading Graphic ====================

    /** Makes graphics that would stretch and take clicks if they were left alone. */
    private static final class Graphics implements Supplier<Node> {

        final List<Region> made = new ArrayList<>();

        @Override
        public Node get() {
            Region graphic = new Region();
            graphic.setPrefSize(10.0, 6.0);
            graphic.setStyle("-fx-background-color: red;");
            made.add(graphic);
            return graphic;
        }
    }

    /** a, whose second page is on its way, and b and c that wait for their first one. */
    private static Tree loadingInThreePlaces(Supplier<Node> factory) throws Exception {
        Tree tree = onFx(() -> {
            Tree created = new Tree(item("a"), item("b"), item("c"));
            created.view.setAutoLoadMore(false);
            created.view.setLoadingGraphicFactory(factory);
            created.expand("a");
            created.loader.answer("a", 1, "a0");
            created.shown.layout();
            created.shown.click(created.shown.statusRow(), MouseButton.PRIMARY, 1);
            created.expand("b");
            created.expand("c");
            return created;
        });
        Thread.sleep(INDICATOR_DUE);
        runFx(tree.shown::layout);
        return tree;
    }

    private static double textX(Node row, String label) {
        return row.lookup(label).lookup(".text").localToScene(0.0, 0.0).getX();
    }

    @Test
    void everyPlaceThatLoadsGetsAGraphicOfItsOwn() throws Exception {
        Graphics graphics = new Graphics();
        Tree tree = loadingInThreePlaces(graphics);
        runFx(() -> {
            assertEquals(3, graphics.made.size());
            for (Node place : List.of(tree.shown.statusRow(), tree.shown.cell("b"), tree.shown.cell("c"))) {
                assertNull(place.lookup(".loading-indicator"));
                Region graphic = (Region) ((Parent) place.lookup(".loading-graphic-slot")).getChildrenUnmodifiable()
                        .get(0);
                assertTrue(graphics.made.remove(graphic));
                assertEquals(10.0, graphic.getWidth());
                assertEquals(6.0, graphic.getHeight());
                Point2D center = graphic.localToScene(5.0, 3.0);
                assertEquals(place.localToScene(0.0, ROW / 2.0).getY(), center.getY(), 1.0);
            }
            // The texts stay where they are without a graphic.
            assertEquals(textX(tree.shown.cell("a"), ".text"), textX(tree.shown.cell("b"), ".text"));
            assertEquals(textX(tree.shown.cell("a0"), ".text"), textX(tree.shown.statusRow(), ".message"), 0.01);
        });
    }

    @Test
    void aClickOnTheGraphicIsAClickOnTheArrow() throws Exception {
        Graphics graphics = new Graphics();
        Tree tree = loadingInThreePlaces(graphics);
        runFx(() -> {
            Node graphic = tree.shown.cell("b").lookup(".loading-graphic-slot");
            tree.shown.click(graphic, MouseButton.PRIMARY, 1);
            assertFalse(tree.shown.item("b").isExpanded());
            assertEquals("", tree.shown.selected());
        });
    }

    @Test
    void aRowKeepsItsGraphicAndHidesItInBetween() throws Exception {
        Graphics graphics = new Graphics();
        Tree tree = loadingInThreePlaces(graphics);
        Stage stage = onFx(() -> {
            Stage created = new Stage();
            created.setOpacity(0.0);
            created.setScene(tree.shown.scene);
            created.show();
            return created;
        });
        try {
            runFx(() -> {
                assertTrue(graphics.made.stream().allMatch(RXTreeShowingProperty::isTreeShowing));
                tree.loader.answer("a@1", 2, "a1");
                tree.loader.answer("c", null, "c0");
                tree.loader.answer("b", null);
                tree.shown.layout();
                assertEquals("root a a0 a1 b c c0", tree.shown.shown());
                assertTrue(graphics.made.stream().noneMatch(RXTreeShowingProperty::isTreeShowing));
                tree.shown.click(tree.shown.statusRow(), MouseButton.PRIMARY, 1);
            });
            Thread.sleep(INDICATOR_DUE);
            runFx(() -> {
                tree.shown.layout();
                assertEquals("Loading…", tree.shown.said());
                assertEquals(3, graphics.made.size());
                assertEquals(1, graphics.made.stream().filter(RXTreeShowingProperty::isTreeShowing).count());
            });
        } finally {
            runFx(stage::hide);
        }
    }

    @Test
    void anotherFactoryReplacesTheGraphicsThatShow() throws Exception {
        Graphics first = new Graphics();
        Graphics second = new Graphics();
        Tree tree = loadingInThreePlaces(first);
        runFx(() -> {
            tree.view.setLoadingGraphicFactory(second);
            tree.shown.layout();
            assertTrue(first.made.stream().allMatch(graphic -> graphic.getScene() == null));
            assertEquals(3, second.made.size());
            assertTrue(second.made.stream().allMatch(graphic -> graphic.getScene() == tree.shown.scene));
            assertEquals("root a a0 b c", tree.shown.shown());
            assertEquals("Loading…", tree.shown.said());

            for (Supplier<Node> none : Arrays.<Supplier<Node>>asList(null, () -> null)) {
                tree.view.setLoadingGraphicFactory(second);
                tree.view.setLoadingGraphicFactory(none);
                tree.shown.layout();
                assertEquals(3, tree.view.lookupAll(".loading-indicator").size());
            }
        });
    }

    // ==================== Keyboard ====================

    @Test
    void theArrowKeysStopAtAStatusRowWithoutSelectingIt() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            tree.shown.click("a0");
            tree.shown.key(KeyCode.DOWN);
            assertNull(tree.view.getFocusedItem());
            assertTrue(is(tree.shown.statusRow(), "focused"));
            assertEquals("a0", tree.shown.selected());
            tree.shown.key(KeyCode.RIGHT);
            assertTrue(is(tree.shown.statusRow(), "focused"));

            tree.shown.key(KeyCode.DOWN);
            assertEquals("b", tree.shown.focused());
            assertEquals("b", tree.shown.selected());
            assertFalse(is(tree.shown.statusRow(), "focused"));

            tree.shown.key(KeyCode.UP);
            assertTrue(is(tree.shown.statusRow(), "focused"));
            tree.shown.key(KeyCode.LEFT);
            assertEquals("a", tree.shown.focused());

            tree.shown.key(KeyCode.DOWN);
            tree.shown.key(KeyCode.DOWN);
            tree.shown.key(KeyCode.HOME);
            assertEquals("root", tree.shown.focused());
            assertFalse(is(tree.shown.statusRow(), "focused"));
            assertEquals("a", tree.loader.asked());
        });
    }

    @Test
    void rangesAndLongJumpsSkipStatusRows() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            tree.shown.multiple();
            tree.shown.click("a0");
            tree.shown.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("a0 b", tree.shown.selected());
            tree.shown.key(KeyCode.UP, Held.SHIFT);
            assertEquals("a0", tree.shown.selected());

            // From the status row the range still starts where the last one did.
            tree.shown.key(KeyCode.DOWN);
            assertNull(tree.view.getFocusedItem());
            tree.shown.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("a0 b", tree.shown.selected());
            tree.shown.key(KeyCode.A, Held.SHORTCUT);
            assertEquals("root a a0 b", tree.shown.selected());

            tree.shown.item("root").getChildren().remove(1);
            tree.shown.layout();
            // root a a0 <more>
            tree.shown.key(KeyCode.HOME);
            tree.shown.key(KeyCode.END);
            assertEquals("a0", tree.shown.focused());
            tree.shown.key(KeyCode.DOWN, Held.SHIFT);
            assertEquals("a0", tree.shown.focused());
            tree.shown.key(KeyCode.HOME);
            tree.shown.key(KeyCode.PAGE_DOWN);
            assertEquals("a0", tree.shown.focused());
            assertEquals("a", tree.loader.asked());
        });
    }

    @Test
    void enterLoadsMoreAndTheCursorGoesToTheFirstNewItem() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            tree.shown.click("a0");
            tree.shown.key(KeyCode.DOWN);
            List<String> actions = new ArrayList<>();
            tree.view.setOnAction(event -> actions.add(event.getTreeItem().getValue()));
            tree.shown.key(KeyCode.ENTER);
            assertEquals("a a@1", tree.loader.asked());
            assertTrue(is(tree.shown.statusRow(), "focused"));

            tree.loader.fail("a@1");
            tree.shown.layout();
            assertTrue(is(tree.shown.statusRow(), "focused"));
            tree.shown.key(KeyCode.SPACE);
            assertEquals("a a@1 a@1", tree.loader.asked());

            tree.loader.answer("a@1", 3, "a1", "a2");
            tree.shown.layout();
            assertEquals("a1", tree.shown.focused());
            assertEquals("a0", tree.shown.selected());
            assertFalse(is(tree.shown.statusRow(), "focused"));
            assertEquals(List.of(), actions);
        });
    }

    @Test
    void aScrollMadeWhenTheCursorGoesToANewItemCounts() throws Exception {
        runFx(() -> {
            TreeViewTestSupport shown = new TreeViewTestSupport(numbered("root", "n", 40));
            TreeItem<String> branch = item("a");
            shown.view.getRoot().getChildren().add(20, branch);
            TreeTestLoader loader = new TreeTestLoader();
            shown.view.setAutoLoadMore(false);
            shown.view.setChildrenLoader(loader);
            branch.setExpanded(true);
            loader.answer("a", 1, "a0");
            shown.view.scrollTo(branch, RXScrollAlignment.CENTER);
            shown.layout();
            shown.click("a0");
            shown.key(KeyCode.DOWN);
            shown.key(KeyCode.ENTER);
            shown.view.focusedItemProperty().addListener((observable, old, item) ->
                    shown.view.scrollTo(item, RXScrollAlignment.START));
            loader.answer("a@1", null, "a1");
            shown.layout();
            assertEquals("a1", shown.focused());
            assertEquals(0.0, shown.top("a1"));
        });
    }

    @Test
    void withoutANewItemTheCursorGoesBackToTheBranch() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            tree.shown.click("a0");
            tree.shown.key(KeyCode.DOWN);
            tree.shown.key(KeyCode.ENTER);
            tree.loader.answer("a@1", null);
            tree.shown.layout();
            assertEquals("a0", tree.shown.focused());

            tree.expand("b");
            tree.loader.fail("b");
            tree.shown.layout();
            tree.shown.click("b");
            tree.shown.key(KeyCode.DOWN);
            assertNull(tree.view.getFocusedItem());
            tree.shown.key(KeyCode.ENTER);
            tree.loader.answer("b", null);
            tree.shown.layout();
            assertEquals("b", tree.shown.focused());
        });
    }

    @Test
    void aCursorOnAStatusRowSurvivesTheEndOfItsBranch() throws Exception {
        runFx(() -> {
            Tree collapsed = waiting();
            collapsed.shown.click("a0");
            collapsed.shown.key(KeyCode.DOWN);
            collapsed.shown.item("a").setExpanded(false);
            assertEquals("a", collapsed.shown.focused());

            Tree removed = waiting();
            removed.shown.click("a0");
            removed.shown.key(KeyCode.DOWN);
            removed.view.getRoot().getChildren().remove(0);
            assertEquals("b", removed.shown.focused());

            Tree replaced = waiting();
            replaced.shown.click("a0");
            replaced.shown.key(KeyCode.DOWN);
            replaced.view.setRoot(open("other", item("x")));
            replaced.shown.layout();
            assertNull(replaced.view.getFocusedItem());
            replaced.shown.key(KeyCode.DOWN);
            assertEquals("other", replaced.shown.focused());
        });
    }

    // ==================== Mouse ====================

    @Test
    void aClickLoadsMoreAndKeepsTheSelection() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            tree.shown.click("b");
            tree.shown.click(tree.shown.statusRow(), MouseButton.SECONDARY, 1);
            assertEquals("a", tree.loader.asked());
            tree.shown.click(tree.shown.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals("a a@1", tree.loader.asked());
            assertEquals("b", tree.shown.selected());
            assertNull(tree.view.getFocusedItem());
            tree.loader.answer("a@1", null, "a1");
            assertEquals("a1", tree.shown.focused());
            assertEquals("b", tree.shown.selected());
        });
    }

    @Test
    void aDoubleClickOnAStatusRowDoesNotOpenTheItemThatTakesItsPlace() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            List<String> actions = new ArrayList<>();
            tree.view.setOnAction(event -> actions.add(event.getTreeItem().getValue()));
            tree.view.setChildrenLoader(request ->
                    CompletableFuture.completedFuture(TreeTestLoader.page(null, "a1", "a2")));
            tree.shown.click(tree.shown.statusRow(), MouseButton.PRIMARY, 1);
            assertEquals(3 * ROW, tree.shown.top("a1"));
            tree.shown.click(tree.shown.cell("a1"), MouseButton.PRIMARY, 2);
            assertEquals(List.of(), actions);
            assertFalse(tree.shown.item("a1").isExpanded());
            // The scene goes on counting clicks at the same place.
            tree.shown.doubleClick("a2");
            assertEquals(List.of("a2"), actions);
        });
    }

    @Test
    void aTouchThatScrollsDoesNotUseTheStatusRowItEndsOn() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            tap(tree.shown.statusRow(), false);
            assertEquals("a", tree.loader.asked(), "the row went with the finger");
            tap(tree.shown.statusRow(), true);
            assertEquals("a a@1", tree.loader.asked());
        });
    }

    private static void tap(Node node, boolean stillSincePress) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0.0, 0.0, 0.0, 0.0, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, true, false, stillSincePress, null));
    }

    // ==================== Accessibility ====================

    @Test
    void aStatusRowIsAButtonThatWorks() throws Exception {
        runFx(() -> {
            Tree tree = waiting();
            Node row = (Node) tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, 3);
            assertSame(tree.shown.statusRow(), row);
            assertEquals(AccessibleRole.BUTTON, row.getAccessibleRole());
            assertEquals(5, tree.view.queryAccessibleAttribute(AccessibleAttribute.ROW_COUNT));
            tree.shown.click("a0");
            tree.shown.key(KeyCode.DOWN);
            assertSame(row, tree.view.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            row.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals("a a@1", tree.loader.asked());
        });
    }

    // ==================== Release ====================

    @Test
    void aViewWithALoaderIsReleased() throws Exception {
        List<CompletableFuture<Page<String>>> pending = new ArrayList<>();
        TreeItem<String> root = onFx(() -> open("root", item("a"), item("b")));
        WeakReference<RXTreeView<String>> view = onFx(() -> {
            TreeViewTestSupport tree = new TreeViewTestSupport(root);
            tree.view.setChildrenLoader(request -> {
                CompletableFuture<Page<String>> future = new CompletableFuture<>();
                pending.add(future);
                return future;
            });
            tree.item("a").setExpanded(true);
            tree.layout();
            pending.get(0).complete(TreeTestLoader.page(1, "a0"));
            tree.item("b").setExpanded(true);
            tree.layout();
            return new WeakReference<>(tree.view);
        });
        assertNotNull(view.get());
        // A request on its way keeps the view until it is answered.
        for (CompletableFuture<Page<String>> future : List.copyOf(pending)) {
            runFx(() -> future.complete(TreeTestLoader.page(null, "late")));
        }
        pending.clear();
        RXTreeViewTest.assertReleased(view);
        assertEquals(2, root.getChildren().size());
    }
}
