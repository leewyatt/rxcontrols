package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXTreeView.LoadState;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.CheckBoxTreeItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.closed;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.item;
import static io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems.open;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What an {@link RXTreeView} asks its children loader for, and what it does with the answers. */
class RXTreeViewLoadingTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        TreeViewTestSupport.startToolkit();
    }

    /** A tree view without a scene, whose loader the test answers for. */
    private static final class Tree {

        final TreeTestLoader loader = new TreeTestLoader();
        final RXTreeView<String> view = new RXTreeView<>();

        @SafeVarargs
        Tree(TreeItem<String>... items) {
            view.setChildrenLoader(loader);
            view.setRoot(open("root", items));
        }

        TreeItem<String> item(String text) {
            return TreeTestItems.find(view.getRoot(), text);
        }

        String rows() {
            return TreeTestItems.describe(TreeViewAccess.rows(view));
        }

        LoadState state(String text) {
            return view.getLoadState(item(text));
        }

        void expand(String text) {
            item(text).setExpanded(true);
        }

        void collapse(String text) {
            item(text).setExpanded(false);
        }
    }

    private static LoadState now(CompletionStage<LoadState> stage) {
        return stage.toCompletableFuture().getNow(null);
    }

    // ==================== Pages ====================

    @Test
    void aBranchLoadsPageByPage() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"));
            assertEquals("root .a .b", tree.rows());
            assertEquals(LoadState.NOT_LOADED, tree.state("a"));
            assertTrue(tree.view.hasMore(tree.item("a")));
            assertEquals(LoadState.LOADED, tree.state("root"));
            assertFalse(tree.view.hasMore(tree.item("root")));

            tree.expand("a");
            assertEquals("a", tree.loader.asked());
            assertEquals(LoadState.LOADING, tree.state("a"));
            assertEquals("root .a .b", tree.rows());

            tree.loader.answer("a", 2, "a0", "a1");
            assertEquals("root .a ..a0 ..a1 ..<MORE> .b", tree.rows());
            assertEquals(LoadState.LOADED, tree.state("a"));
            assertTrue(tree.view.hasMore(tree.item("a")));

            tree.view.loadMore(tree.item("a"));
            assertEquals("a a@2", tree.loader.asked());
            assertSame(tree.item("a"), tree.loader.requests.get(1).getParent());
            assertEquals(2, tree.loader.requests.get(1).getLoadedCount());
            assertEquals("root .a ..a0 ..a1 ..<LOADING> .b", tree.rows());

            tree.loader.answer("a@2", null, "a2");
            assertEquals("root .a ..a0 ..a1 ..a2 .b", tree.rows());
            assertFalse(tree.view.hasMore(tree.item("a")));

            tree.collapse("a");
            tree.expand("a");
            tree.view.loadMore(tree.item("a"));
            assertEquals("a a@2", tree.loader.asked());
        });
    }

    @Test
    void aPageGoesBehindEverythingBelowTheLastChild() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("p"), item("z"));
            tree.expand("p");
            tree.loader.answer("p", 2, "first", "last");
            tree.item("last").getChildren().addAll(List.of(item("x"), item("y")));
            tree.expand("last");
            tree.view.loadMore(tree.item("p"));
            tree.loader.answer("p@2", null, "next");
            assertEquals("root .p ..first ..last ...x ...y ..next .z", tree.rows());
        });
    }

    @Test
    void anEmptyFirstPageMakesALeaf() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.expand("a");
            tree.loader.answer("a", null);
            assertEquals("root .a", tree.rows());
            assertFalse(tree.view.hasMore(tree.item("a")));
            assertFalse(TreeViewAccess.rows(tree.view).isBranch(tree.item("a")));
        });
    }

    @Test
    void branchesLoadIndependently() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"), item("c"));
            tree.expand("a");
            tree.expand("b");
            tree.expand("c");
            tree.loader.answer("c", null, "c0");
            tree.loader.fail("b");
            assertEquals(LoadState.LOADING, tree.state("a"));
            tree.loader.answer("a", null, "a0");
            assertEquals("root .a ..a0 .b ..<FAILED> .c ..c0", tree.rows());
        });
    }

    // Also when the application keeps the root collapsed for another view.
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aHiddenRootLoadsAtOnceAndSaysSoInARow(boolean bound) throws Exception {
        runFx(() -> {
            RXTreeView<String> view = new RXTreeView<>(item("root"));
            if (bound) {
                view.getRoot().expandedProperty().bind(new SimpleBooleanProperty(false));
            }
            view.setShowRoot(false);
            TreeTestLoader loader = new TreeTestLoader();
            // Only items with a value are asked about; the root is there for its children.
            view.setBranchFilter(item -> item.getValue().startsWith("branch"));
            view.setChildrenLoader(loader);
            assertEquals("root", loader.asked());
            assertEquals("<LOADING>", TreeTestItems.describe(TreeViewAccess.rows(view)));
            loader.answer("root", 2, "branch", "leaf");
            assertEquals("branch leaf <MORE>", TreeTestItems.describe(TreeViewAccess.rows(view)));
            assertTrue(view.hasMore(view.getRoot().getChildren().get(0)));
            assertFalse(view.hasMore(view.getRoot().getChildren().get(1)));
            view.loadMore(view.getRoot());
            loader.answer("root@2", null, "last");
            assertEquals("branch leaf last", TreeTestItems.describe(TreeViewAccess.rows(view)));
        });
    }

    @Test
    void childrenTheApplicationAddedAreNotLoaded() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(closed("a", item("a0")), item("b"));
            tree.expand("a");
            assertEquals("", tree.loader.asked());
            assertEquals(LoadState.LOADED, tree.state("a"));

            // Nor are they asked for when the last one goes.
            tree.item("a").getChildren().clear();
            assertEquals("", tree.loader.asked());
            assertEquals(LoadState.LOADED, tree.state("a"));
            assertEquals("root .a .b", tree.rows());
            assertEquals(LoadState.LOADED, now(tree.view.loadMore(tree.item("a"))));
        });
    }

    @Test
    void anItemThatArrivesExpandedIsLoadedToo() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.expand("a");
            TreeItem<String> child = item("child");
            child.setExpanded(true);
            tree.loader.latest("a").complete(new Page<>(List.of(child), null));
            assertEquals("a child", tree.loader.asked());
            tree.loader.answer("child", null, "x");
            assertEquals("root .a ..child ...x", tree.rows());
        });
    }

    @Test
    void theBranchFilterDecidesWhatCanBeOpened() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"), closed("c", item("c0")));
            tree.view.setBranchFilter(item -> item.getValue().equals("b"));
            assertFalse(TreeViewAccess.rows(tree.view).isBranch(tree.item("a")));
            assertTrue(TreeViewAccess.rows(tree.view).isBranch(tree.item("b")));
            assertTrue(TreeViewAccess.rows(tree.view).isBranch(tree.item("c")));
            tree.expand("a");
            tree.expand("b");
            assertEquals("b", tree.loader.asked());
            assertEquals(LoadState.LOADED, tree.state("a"));

            // An open item that may have children now is asked for them.
            tree.view.setBranchFilter(null);
            assertEquals("b a", tree.loader.asked());
        });
    }

    // ==================== Failures ====================

    @Test
    void aFailedPageIsRepeatedOnRequestOnly() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            List<String> told = new ArrayList<>();
            tree.view.setChildrenLoadErrorHandler((item, error) -> told.add(item.getValue() + " " + error.getMessage()
                    + " " + tree.view.getLoadState(item)));
            tree.expand("a");
            tree.loader.answer("a", 1, "a0");
            tree.view.loadMore(tree.item("a"));
            tree.loader.latest("a@1").completeExceptionally(
                    new CompletionException(new IllegalStateException("offline")));
            assertEquals(List.of("a offline FAILED"), told);
            assertEquals("root .a ..a0 ..<FAILED>", tree.rows());
            assertEquals("offline", tree.view.getLoadError(tree.item("a")).getMessage());
            assertTrue(tree.view.hasMore(tree.item("a")));

            // Children are there, so opening it again is no reason to try.
            tree.collapse("a");
            tree.expand("a");
            assertEquals("a a@1", tree.loader.asked());

            tree.view.loadMore(tree.item("a"));
            assertEquals("a a@1 a@1", tree.loader.asked());
            assertNull(tree.view.getLoadError(tree.item("a")));
            tree.loader.answer("a@1", null, "a1");
            assertEquals("root .a ..a0 ..a1", tree.rows());
        });
    }

    @Test
    void aFailedFirstPageIsTriedAgainByOpening() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"));
            tree.expand("a");
            tree.loader.fail("a");
            assertTrue(tree.item("a").isExpanded());
            assertEquals("root .a ..<FAILED> .b", tree.rows());

            tree.collapse("a");
            assertEquals("root .a .b", tree.rows());
            tree.expand("a");
            assertEquals("a a", tree.loader.asked());
            // The row that offered to try again stays in place.
            assertEquals("root .a ..<LOADING> .b", tree.rows());
            tree.loader.answer("a", null, "a0");
            assertEquals("root .a ..a0 .b", tree.rows());
        });
    }

    @Test
    void aBranchWithoutChildrenStillFollowsItsExpandedState() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(open("p", item("a")), item("z"));
            tree.expand("a");
            tree.loader.fail("a");
            assertEquals("root .p ..a ...<FAILED> .z", tree.rows());
            tree.collapse("p");
            tree.expand("p");
            assertEquals("root .p ..a ...<FAILED> .z", tree.rows());
            tree.collapse("a");
            assertEquals("root .p ..a .z", tree.rows());

            tree.view.loadMore(tree.item("a"));
            tree.expand("a");
            assertEquals(LoadState.LOADING, tree.state("a"));
            tree.collapse("a");
            assertEquals("root .p ..a .z", tree.rows());
            tree.loader.answer("a", null, "a0");
            assertEquals("root .p ..a .z", tree.rows());
            tree.expand("a");
            assertEquals("root .p ..a ...a0 .z", tree.rows());
        });
    }

    @Test
    void oddAnswersAreFailuresToo() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"), item("c"), item("d"));
            CompletableFuture<Page<String>> cancelled = new CompletableFuture<>();
            tree.view.setChildrenLoader(request -> switch (request.getParent().getValue()) {
                case "a" -> null;
                case "b" -> CompletableFuture.completedFuture(null);
                case "c" -> throw new IllegalStateException("thrown");
                default -> cancelled;
            });
            for (String text : List.of("a", "b", "c", "d")) {
                tree.expand(text);
            }
            cancelled.cancel(true);
            assertEquals("root .a ..<FAILED> .b ..<FAILED> .c ..<FAILED> .d ..<FAILED>", tree.rows());
            assertEquals("thrown", tree.view.getLoadError(tree.item("c")).getMessage());

            tree.view.setChildrenLoader(tree.loader);
            tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a", null, "a0");
            assertEquals(LoadState.LOADED, tree.state("a"));
            assertThrows(NullPointerException.class, () -> new Page<>(null, null));
        });
    }

    @Test
    void aKeyFactoryThatThrowsIsAFailure() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.view.setItemKeyFactory(text -> Integer.valueOf(text));
            tree.expand("a");
            tree.loader.answer("a", null, "no number");
            assertEquals("root .a ..<FAILED>", tree.rows());
        });
    }

    @Test
    void whatTheErrorHandlerThrowsIsReported() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.view.setChildrenLoadErrorHandler((item, error) -> {
                throw new IllegalStateException("handler");
            });
            List<String> reported = new ArrayList<>();
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((where, thrown) -> reported.add(thrown.getMessage()));
            try {
                CompletionStage<LoadState> loaded = tree.view.loadMore(tree.item("a"));
                tree.loader.fail("a");
                assertEquals(List.of("handler"), reported);
                assertEquals(LoadState.FAILED, now(loaded));
            } finally {
                thread.setUncaughtExceptionHandler(previous);
            }
        });
    }

    // ==================== Reload ====================

    @Test
    void reloadingReplacesTheRequestOnItsWay() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"));
            tree.expand("a");
            tree.expand("b");
            tree.loader.answer("a", 2, "a0", "a1");
            tree.loader.answer("b", 1, "b0");
            tree.view.loadMore(tree.item("a"));
            tree.view.loadMore(tree.item("b"));
            CompletableFuture<Page<String>> replaced = tree.loader.latest("a@2");
            // The callback of a cancelled future runs at once, inside the call that cancels it.
            List<LoadState> seen = new ArrayList<>();
            replaced.whenComplete((page, error) -> seen.add(tree.state("a")));

            CompletionStage<LoadState> reloaded = tree.view.reload(tree.item("a"));
            assertTrue(replaced.isCancelled());
            assertEquals(1, seen.size());
            assertEquals(LoadState.LOADING, tree.state("a"));
            assertNull(tree.loader.requests.get(4).getCursor());
            assertEquals(0, tree.loader.requests.get(4).getLoadedCount());
            // What is there stays until the answer comes.
            assertEquals("root .a ..a0 ..a1 .b ..b0 ..<LOADING>", tree.rows());

            tree.loader.answer("b@1", null, "b1");
            tree.loader.answer("a", null, "a5");
            assertEquals("root .a ..a5 .b ..b0 ..b1", tree.rows());
            assertEquals(LoadState.LOADED, now(reloaded));
        });
    }

    @Test
    void theAnswerOfAReplacedRequestIsIgnored() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            List<CompletableFuture<Page<String>>> sources = new ArrayList<>();
            // The application keeps the future, so cancelling does not reach it.
            tree.view.setChildrenLoader(request -> {
                CompletableFuture<Page<String>> source = new CompletableFuture<>();
                sources.add(source);
                return source.minimalCompletionStage();
            });
            tree.expand("a");
            tree.view.reload(tree.item("a"));
            sources.get(0).complete(TreeTestLoader.page(null, "old"));
            assertEquals(LoadState.LOADING, tree.state("a"));
            sources.get(1).complete(TreeTestLoader.page(null, "new"));
            assertEquals("root .a ..new", tree.rows());
        });
    }

    @Test
    void theFirstPageTellsThePlaceOfWhatWasPutInBefore() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("x"), item("y"));
            tree.view.setItemKeyFactory(text -> text.split(" ")[0]);
            TreeItem<String> x = tree.item("x");
            tree.view.moveItem(tree.item("y"), tree.item("a"), 0);
            tree.view.moveItem(x, tree.item("a"), 0);
            tree.expand("a");
            tree.loader.answer("a", 2, "a0", "x saved", "a1");
            assertEquals("root .a ..a0 ..x saved ..y ..a1 ..<MORE>", tree.rows(),
                    "what the page does not bring stays behind its sibling");
            assertSame(x, tree.item("x saved"));
        });
    }

    @Test
    void theFirstPageOnItsWayTellsThePlaceAsWell() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("x"));
            tree.view.setItemKeyFactory(text -> text);
            tree.expand("a");
            tree.view.moveItem(tree.item("x"), tree.item("a"), 0);
            tree.loader.answer("a", null, "a0", "x", "a1");
            assertEquals("root .a ..a0 ..x ..a1", tree.rows());
        });
    }

    @Test
    void itemsWithoutAKeyAreNeverTakenForEachOther() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.view.setItemKeyFactory(text -> text.startsWith("group") ? null : text);
            tree.expand("a");
            tree.loader.answer("a", 3, "group1", "group2", "a0");
            assertEquals("root .a ..group1 ..group2 ..a0 ..<MORE>", tree.rows());
            tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a@3", null, "group3", "group4", "a0", "a1");
            assertEquals("root .a ..group1 ..group2 ..a0 ..group3 ..group4 ..a1", tree.rows());
            TreeItem<String> kept = tree.item("a0");
            tree.view.reload(tree.item("a"));
            tree.loader.answer("a", null, "group1", "group2", "a0");
            assertEquals("root .a ..group1 ..group2 ..a0", tree.rows());
            assertSame(kept, tree.item("a0"));
        });
    }

    @Test
    void anItemWithoutAKeyThatLeavesTakesNoOtherWithIt() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"));
            tree.view.setItemKeyFactory(text -> text.startsWith("group") ? null : text);
            tree.expand("a");
            tree.loader.answer("a", 1, "group1");
            tree.view.loadMore(tree.item("a"));
            tree.view.moveItem(tree.item("group1"), tree.item("b"), 0);
            tree.loader.answer("a@1", null, "group2", "a0");
            assertEquals("root .a ..group2 ..a0 .b", tree.rows());
        });
    }

    @Test
    void aPageTakesItemsOfASubclass() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            List<CheckBoxTreeItem<String>> boxes = List.of(new CheckBoxTreeItem<>("a0"), new CheckBoxTreeItem<>("a1"));
            tree.view.setChildrenLoader(request -> CompletableFuture.completedFuture(new Page<>(boxes, null)));
            tree.expand("a");
            assertEquals("root .a ..a0 ..a1", tree.rows());
        });
    }

    @Test
    void anEmptyFirstPageDoesNotAskForTheNextOneAlone() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("x"));
            tree.view.setItemKeyFactory(text -> text);
            tree.view.moveItem(tree.item("x"), tree.item("a"), 0);
            tree.expand("a");
            tree.loader.answer("a", 2);
            assertEquals("root .a ..x ..<MORE>", tree.rows());
            assertFalse(TreeViewAccess.rows(tree.view).loads().continuesAlone(tree.item("a")));
        });
    }

    @Test
    void reloadingSelectsTheBranchOfAnItemThatIsNotLoadedAgainYet() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.view.setItemKeyFactory(text -> text);
            tree.expand("a");
            tree.loader.answer("a", 2, "a0", "a1");
            tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a@2", null, "a2", "a3", "a4");
            tree.view.getSelectionModel().select(tree.item("a3"));
            tree.view.reload(tree.item("a"));
            tree.loader.answer("a", null, "a0", "a1", "a2", "a4");
            assertSame(tree.item("a4"), tree.view.getSelectionModel().getSelectedItem(), "a3 is gone");
            tree.view.reload(tree.item("a"));
            tree.loader.answer("a", 2, "a0", "a1");
            assertSame(tree.item("a"), tree.view.getSelectionModel().getSelectedItem(), "a4 may come again");
        });
    }

    @Test
    void withKeysReloadingKeepsWhatIsStillThere() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.view.setItemKeyFactory(text -> text.split(" ")[0]);
            tree.expand("a");
            tree.loader.answer("a", null, "a0", "a1", "a2");
            tree.expand("a1");
            tree.loader.answer("a1", null, "x");
            TreeItem<String> kept = tree.item("a1");
            tree.view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            tree.view.getSelectionModel().select(kept);

            tree.view.reload(tree.item("a"));
            tree.loader.answer("a", 3, "a3", "a1 renamed", "a1 twice", "a0");
            assertEquals("root .a ..a3 ..a1 renamed ...x ..a0 ..<MORE>", tree.rows());
            assertSame(kept, tree.view.getSelectionModel().getSelectedItem());

            // A page by offset can bring an item that is there already.
            tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a@3", null, "a0", "a4");
            assertEquals("root .a ..a3 ..a1 renamed ...x ..a0 ..a4", tree.rows());
        });
    }

    @Test
    void aReloadThatFailsIsRepeatedAsAReload() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.expand("a");
            tree.loader.answer("a", null, "a0");
            tree.view.reload(tree.item("a"));
            tree.loader.fail("a");
            assertEquals("root .a ..a0 ..<FAILED>", tree.rows());
            tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a", null, "a9");
            assertEquals("root .a ..a9", tree.rows());
        });
    }

    @Test
    void aListenerMayReloadWhileThePageArrives() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.expand("a");
            boolean[] reloaded = {false};
            tree.view.getRoot().addEventHandler(TreeItem.<String>childrenModificationEvent(), event -> {
                if (!reloaded[0]) {
                    reloaded[0] = true;
                    tree.view.reload(tree.item("a"));
                }
            });
            CompletionStage<LoadState> loaded = tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a", null, "a0");
            assertEquals("a a", tree.loader.asked());
            assertEquals(LoadState.LOADING, tree.state("a"));
            assertNull(now(loaded));
            tree.loader.answer("a", null, "a1");
            assertEquals("root .a ..a1", tree.rows());
            assertEquals(LoadState.LOADED, now(loaded));
        });
    }

    // ==================== Items that move or leave ====================

    @Test
    void theAnswerForAnItemThatLeftIsDropped() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"));
            TreeItem<String> a = tree.item("a");
            tree.expand("a");
            tree.loader.answer("a", 1, "a0");
            CompletionStage<LoadState> loaded = tree.view.loadMore(a);
            tree.view.getRoot().getChildren().remove(a);
            tree.loader.answer("a@1", null, "a1");
            assertEquals(1, a.getChildren().size());
            assertEquals(LoadState.NOT_LOADED, now(loaded));
            assertEquals(LoadState.NOT_LOADED, tree.view.getLoadState(a));
            assertEquals(LoadState.NOT_LOADED, now(tree.view.loadMore(a)));
            assertEquals(LoadState.NOT_LOADED, now(tree.view.reload(a)));
            assertFalse(tree.view.hasMore(a));
            assertEquals("a a@1", tree.loader.asked());

            // Back in the tree it goes on where it was.
            tree.view.getRoot().getChildren().add(a);
            assertEquals("root .b .a ..a0 ..<MORE>", tree.rows());
        });
    }

    @Test
    void theAnswerForAnItemWithAnotherParentIsAccepted() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), open("b", item("b0")));
            TreeItem<String> a = tree.item("a");
            tree.expand("a");
            tree.view.getRoot().getChildren().remove(a);
            tree.item("b").getChildren().add(a);
            tree.loader.answer("a", null, "a0");
            assertEquals("root .b ..b0 ..a ...a0", tree.rows());
        });
    }

    // ==================== Results ====================

    @Test
    void theResultTellsHowTheRequestEnded() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            CompletionStage<LoadState> first = tree.view.loadMore(tree.item("a"));
            assertFalse(tree.item("a").isExpanded());
            assertNull(now(first));
            List<Integer> childrenSeen = new ArrayList<>();
            first.thenAccept(state -> childrenSeen.add(tree.item("a").getChildren().size()));
            // While it loads nothing new is asked for, and both wait for the same answer.
            CompletionStage<LoadState> second = tree.view.loadMore(tree.item("a"));
            assertEquals("a", tree.loader.asked());
            tree.loader.answer("a", 0);
            assertEquals(LoadState.LOADED, now(first));
            assertEquals(LoadState.LOADED, now(second));
            assertEquals(List.of(0), childrenSeen);
            assertTrue(tree.view.hasMore(tree.item("a")));

            CompletionStage<LoadState> failed = tree.view.loadMore(tree.item("a"));
            tree.loader.fail("a@0");
            assertEquals(LoadState.FAILED, now(failed));

            CompletionStage<LoadState> replaced = tree.view.loadMore(tree.item("a"));
            tree.view.reload(tree.item("a"));
            assertNull(now(replaced));
            tree.loader.answer("a", null, "a0");
            assertEquals(LoadState.LOADED, now(replaced));
            assertEquals(LoadState.LOADED, now(tree.view.loadMore(tree.item("a"))));

            CompletionStage<LoadState> dropped = tree.view.reload(tree.item("a"));
            tree.view.setRoot(item("other"));
            assertEquals(LoadState.NOT_LOADED, now(dropped));
        });
    }

    @Test
    void anAnswerFromAnotherThreadIsShownOnTheFxThread() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        Tree tree = onFx(() -> new Tree(item("a")));
        List<Boolean> answeredOffThread = new ArrayList<>();
        onFx(() -> tree.view.loadMore(tree.item("a"))).thenAccept(state -> {
            answeredOffThread.add(!Platform.isFxApplicationThread());
            done.countDown();
        });
        tree.loader.answer("a", null, "a0");
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals(List.of(false), answeredOffThread);
        assertEquals(1, onFx(() -> tree.item("a").getChildren().size()));
    }

    // ==================== Settings ====================

    @Test
    void anotherLoaderKeepsWhatIsLoadedAndAsksForTheRest() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"), item("c"));
            tree.expand("a");
            tree.expand("b");
            tree.expand("c");
            tree.loader.answer("a", 1, "a0");
            tree.loader.fail("c");
            tree.view.loadMore(tree.item("a"));
            CompletableFuture<Page<String>> first = tree.loader.latest("b");
            CompletionStage<LoadState> second = tree.view.loadMore(tree.item("a"));
            CompletionStage<LoadState> again = tree.view.loadMore(tree.item("b"));

            TreeTestLoader other = new TreeTestLoader();
            tree.view.setChildrenLoader(other);
            assertTrue(first.isCancelled());
            assertEquals("b", other.asked());
            assertEquals(LoadState.LOADED, now(second), "stopped");
            assertNull(now(again), "asked for again, so not there yet");
            assertEquals("root .a ..a0 ..<MORE> .b .c ..<FAILED>", tree.rows());
            tree.view.loadMore(tree.item("a"));
            assertEquals("b a@1", other.asked());

            tree.view.setChildrenLoader(null);
            assertEquals("root .a ..a0 .b .c", tree.rows());
            assertFalse(tree.view.hasMore(tree.item("a")));
            assertFalse(TreeViewAccess.rows(tree.view).isBranch(tree.item("b")));
            assertEquals(LoadState.LOADED, now(tree.view.loadMore(tree.item("a"))));
        });
    }

    @Test
    void theLoaderCanComeAfterTheRoot() throws Exception {
        runFx(() -> {
            RXTreeView<String> view = new RXTreeView<>(open("root"));
            TreeTestLoader loader = new TreeTestLoader();
            view.setChildrenLoader(loader);
            assertEquals("root", loader.asked());
        });
    }

    @Test
    void anotherRootDropsTheRequests() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.expand("a");
            CompletableFuture<Page<String>> dropped = tree.loader.latest("a");
            TreeItem<String> old = tree.view.getRoot();
            tree.view.setRoot(open("root"));
            assertTrue(dropped.isCancelled());
            assertEquals("a root", tree.loader.asked());
            assertEquals(0, old.getChildren().get(0).getChildren().size());
        });
    }

    @Test
    void aRootThatComesBackKnowsHowFarItWasLoaded() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"), item("c"));
            TreeItem<String> browsed = tree.view.getRoot();
            tree.expand("a");
            tree.loader.answer("a", 1, "a0");
            tree.expand("b");
            tree.loader.fail("b");
            tree.expand("c");
            CompletionStage<LoadState> dropped = tree.view.loadMore(tree.item("c"));
            tree.view.setRoot(open("found", item("a9")));
            assertEquals(LoadState.NOT_LOADED, now(dropped));

            tree.view.setRoot(browsed);
            assertEquals("root .a ..a0 ..<MORE> .b ..<FAILED> .c", tree.rows());
            assertEquals("a b c c", tree.loader.asked(), "only what was on its way is asked for again");
            tree.view.loadMore(tree.item("a"));
            tree.loader.answer("a@1", null, "a1");
            assertEquals("root .a ..a0 ..a1 .b ..<FAILED> .c", tree.rows());

            // A part of the same tree.
            tree.view.setRoot(tree.item("b"));
            assertEquals("b .<FAILED>", tree.rows());
        });
    }

    @Test
    void anItemThatSaysItIsNoLeafIsLoadedToo() throws Exception {
        runFx(() -> {
            TreeItem<String> department = new TreeItem<>("sales") {
                @Override
                public boolean isLeaf() {
                    return false;
                }
            };
            Tree tree = new Tree(department, item("ann"));
            tree.view.setBranchFilter(item -> !item.isLeaf());
            assertTrue(tree.view.hasMore(department));
            assertFalse(tree.view.hasMore(tree.item("ann")));
            department.setExpanded(true);
            assertEquals("sales", tree.loader.asked());
            tree.loader.fail("sales");
            assertEquals("root .sales ..<FAILED> .ann", tree.rows());
            department.setExpanded(false);
            assertEquals("root .sales .ann", tree.rows());
            department.setExpanded(true);
            tree.loader.answer("sales", null);
            assertEquals("root .sales .ann", tree.rows());
            tree.view.reload(department);
            tree.loader.fail("sales");
            tree.view.loadMore(department);
            assertEquals("root .sales ..<LOADING> .ann", tree.rows());
            tree.loader.fail("sales");
            department.setExpanded(false);
            department.setExpanded(true);
            assertEquals("sales sales sales sales sales", tree.loader.asked(), "opened again, tried again");
            assertEquals("root .sales ..<LOADING> .ann", tree.rows());
            tree.loader.answer("sales", null, "ben");
            assertEquals("root .sales ..ben .ann", tree.rows());
        });
    }

    @Test
    void aBranchThatLostItsChildrenCanStillBeClosed() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"));
            tree.expand("a");
            tree.loader.answer("a", 1, "a0", "a1");
            tree.view.setFilter(item -> true);
            tree.view.setFilter(null);
            tree.item("a").getChildren().clear();
            assertEquals("root .a ..<MORE>", tree.rows());
            tree.collapse("a");
            assertEquals("root .a", tree.rows());
        });
    }

    @Test
    void theAsteriskOpensOnlyWhatIsLoaded() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(closed("a", item("a0")), item("b"), closed("c", item("c0")));
            TreeViewAccess.rows(tree.view).openWithSiblings(tree.item("a"));
            assertEquals("root .a ..a0 .b .c ..c0", tree.rows());
            assertEquals("", tree.loader.asked());
        });
    }

    // ==================== Selection ====================

    @Test
    void statusRowsAreNotSelectable() throws Exception {
        runFx(() -> {
            Tree tree = new Tree(item("a"), item("b"));
            tree.expand("a");
            tree.loader.answer("a", 1, "a0");
            // root .a ..a0 ..<MORE> .b
            tree.view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            tree.view.getSelectionModel().selectAll();
            assertEquals(List.of(0, 1, 2, 4), List.copyOf(tree.view.getSelectionModel().getSelectedIndices()));
            tree.view.getSelectionModel().clearAndSelect(4);
            tree.view.getSelectionModel().select(3);
            assertEquals(List.of(4), List.copyOf(tree.view.getSelectionModel().getSelectedIndices()));
            tree.view.getSelectionModel().selectPrevious();
            assertSame(tree.item("a0"), tree.view.getSelectionModel().getSelectedItem());
        });
    }
}
