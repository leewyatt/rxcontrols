package io.github.leewyatt.rxcontrols.internal.tree;

import io.github.leewyatt.rxcontrols.RXTreeView.LoadRequest;
import io.github.leewyatt.rxcontrols.RXTreeView.LoadState;
import io.github.leewyatt.rxcontrols.RXTreeView.Page;
import javafx.application.Platform;
import javafx.scene.control.TreeItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Loads the children of the branches of a tree page by page. Every branch has a request of its
 * own, so refreshing one never touches the answer another one waits for. A number tells the
 * answer to the current request from one that was replaced; cancelling the replaced one is
 * only a courtesy to the application.
 *
 * <p>An item without a record is unloaded while it has no children and may have some, and
 * loaded otherwise: children the application put there are never asked for.</p>
 *
 * @param <T> the value type of the tree items
 */
public final class BranchLoads<T> {

    private static final long NANOS_PER_MILLI = 1_000_000L;

    // An answer that is there sooner never shows a loading indicator.
    private static final double INDICATOR_DELAY = 200.0;

    private record Request(Object cursor, boolean replacing) {

        private static final Request FIRST_PAGE = new Request(null, false);
        private static final Request REFRESH = new Request(null, true);
    }

    static final class Branch {

        private LoadState state;
        // What the branch goes back to when its request is dropped.
        private LoadState settledState;
        // Where the next page starts, null when there is none.
        private Object nextCursor;
        // The request that is on its way, or the one that failed.
        private Request request;
        private int requestNumber;
        private long requestedAt;
        private CompletableFuture<?> source;
        private Throwable error;
        // After an empty page only the user asks for the next one.
        private boolean paused;
        // What was moved since the request was made, whose answer may be from before that: the
        // keys of the items that left, and the items that came or changed their place.
        private final Set<Object> movedOut = new HashSet<>();
        private final Set<TreeItem<?>> movedIn = new HashSet<>();
        // Completed once the branch does not load anymore, whichever request ended it.
        private CompletableFuture<LoadState> settled;

        private Branch(LoadState state) {
            this.state = state;
        }
    }

    // Weak: an item that is gone takes its record along, and one that is only on its way to
    // another parent finds it again.
    private final Map<TreeItem<T>, Branch> branches = new WeakHashMap<>();
    private final TreeRows<T> rows;

    private Function<LoadRequest<T>, CompletionStage<Page<T>>> loader;
    private Predicate<TreeItem<T>> branchFilter;
    private Function<T, Object> keyFactory;
    private BiConsumer<TreeItem<T>, Throwable> errorHandler;

    /**
     * Creates the loads of a tree; nothing is loaded until there is a loader.
     *
     * @param rows the rows of the tree
     */
    BranchLoads(TreeRows<T> rows) {
        this.rows = rows;
    }

    // ==================== Settings ====================

    /**
     * Sets the function that loads a page. Requests on their way are dropped; what is loaded
     * stays, as the items belong to the application. Open branches that are still unloaded are
     * asked for at once.
     *
     * @param loader the loader, or {@code null} to load nothing
     */
    public void setLoader(Function<LoadRequest<T>, CompletionStage<Page<T>>> loader) {
        List<Branch> stopped = stopRequests();
        this.loader = loader;
        rows.rebuild();
        stopped.forEach(branch -> settleStopped(branch, branch.state));
    }

    /**
     * Sets which items without children may have some.
     *
     * @param branchFilter the filter, or {@code null} when that is not known
     */
    public void setBranchFilter(Predicate<TreeItem<T>> branchFilter) {
        this.branchFilter = branchFilter;
        rows.rebuild();
    }

    /**
     * Sets what tells whether two values are the same object of the application.
     *
     * @param keyFactory the key factory, or {@code null} to merge nothing
     */
    public void setKeyFactory(Function<T, Object> keyFactory) {
        this.keyFactory = keyFactory;
    }

    /**
     * Sets what is told about a failure, after the branch shows it.
     *
     * @param errorHandler the handler, or {@code null}
     */
    public void setErrorHandler(BiConsumer<TreeItem<T>, Throwable> errorHandler) {
        this.errorHandler = errorHandler;
    }

    // ==================== State ====================

    /**
     * Returns how far the children of an item are loaded.
     *
     * @param item an item of the tree
     * @return the state
     */
    public LoadState stateOf(TreeItem<T> item) {
        Branch branch = branches.get(item);
        if (branch != null) {
            return branch.state;
        }
        return isUnloaded(item) ? LoadState.NOT_LOADED : LoadState.LOADED;
    }

    /**
     * Returns why the last request of a branch failed.
     *
     * @param item an item of the tree
     * @return the failure, or {@code null} unless the state is {@code FAILED}
     */
    public Throwable errorOf(TreeItem<T> item) {
        Branch branch = branches.get(item);
        return branch == null || branch.state != LoadState.FAILED ? null : branch.error;
    }

    /**
     * Returns whether children of an item are still to come.
     *
     * @param item an item of the tree
     * @return {@code true} unless everything is there
     */
    public boolean hasMore(TreeItem<T> item) {
        if (loader == null) {
            return false;
        }
        Branch branch = branches.get(item);
        return branch == null ? isUnloaded(item) : branch.state != LoadState.LOADED || branch.nextCursor != null;
    }

    /** Whether the first page has never been asked for. */
    boolean isUnloaded(TreeItem<T> item) {
        if (loader == null) {
            return false;
        }
        Branch branch = branches.get(item);
        if (branch != null) {
            return branch.state == LoadState.NOT_LOADED;
        }
        // A hidden root is there for its children, whatever the application says about it.
        return isEmpty(item) && (branchFilter == null || rows.isHiddenRoot(item) || branchFilter.test(item));
    }

    // An item of the application may say that it is no leaf although its children are still to come.
    private static boolean isEmpty(TreeItem<?> item) {
        return item.isLeaf() || item.getChildren().isEmpty();
    }

    /** Whether opening an item asks for its first page: it never came, or it failed. */
    boolean asksWhenOpened(TreeItem<T> item) {
        Branch branch = branches.get(item);
        return isUnloaded(item) || loader != null && branch != null && branch.state == LoadState.FAILED
                && (isEmpty(item) || branch.request.equals(Request.FIRST_PAGE));
    }

    /** What the row at the end of an open branch shows, or {@code null} for no such row. */
    TreeRow.Kind statusKindOf(TreeItem<T> item) {
        Branch branch = branches.get(item);
        if (loader == null || branch == null) {
            return null;
        }
        return switch (branch.state) {
            case NOT_LOADED -> null;
            case LOADING -> {
                // A first page shows at the arrow, so no row comes and goes for it. A repeated
                // one keeps the row that offered to try again, and the cursor may be on it. A
                // hidden root has no arrow.
                boolean row = branch.request.cursor() != null
                        || (isEmpty(item) || !branch.request.replacing())
                        && (rows.isHiddenRoot(item) || branch.settledState == LoadState.FAILED);
                yield row ? TreeRow.Kind.LOADING : null;
            }
            case FAILED -> TreeRow.Kind.FAILED;
            case LOADED -> branch.nextCursor == null ? null : TreeRow.Kind.MORE;
        };
    }

    /**
     * Returns what a status row says at this moment. Until its loading indicator is due it says
     * what it did before the request.
     *
     * @param row a status row
     * @return the kind to show, or {@code null} to say nothing yet
     */
    public TreeRow.Kind shownKindOf(TreeRow<T> row) {
        if (row.kind() != TreeRow.Kind.LOADING || indicatorDelayOf(row.item()) <= 0.0) {
            return row.kind();
        }
        Branch branch = branches.get(row.item());
        if (branch.settledState == LoadState.FAILED) {
            return TreeRow.Kind.FAILED;
        }
        return branch.request.cursor() == null ? null : TreeRow.Kind.MORE;
    }

    /** Whether the first page of an item is on its way, for the first time or again. */
    boolean isLoadingFirstPage(TreeItem<T> item) {
        Branch branch = branches.get(item);
        return branch != null && branch.state == LoadState.LOADING && branch.request.cursor() == null;
    }

    /**
     * Returns how long it takes until a branch shows that it is loading.
     *
     * @param item an item of the tree
     * @return the time in milliseconds, {@code 0} once the indicator is due or when nothing loads
     */
    public double indicatorDelayOf(TreeItem<T> item) {
        Branch branch = branches.get(item);
        if (branch == null || branch.state != LoadState.LOADING) {
            return 0.0;
        }
        double elapsed = (double) (System.nanoTime() - branch.requestedAt) / NANOS_PER_MILLI;
        return Math.max(0.0, INDICATOR_DELAY - elapsed);
    }

    /**
     * Returns whether the next page of a branch may be asked for without the user, because its
     * end comes into view. After a failure or an empty page only the user does.
     *
     * @param item an item of the tree
     * @return {@code true} if there is a next page to go on with
     */
    public boolean continuesAlone(TreeItem<T> item) {
        Branch branch = branches.get(item);
        return loader != null && branch != null && branch.state == LoadState.LOADED
                && branch.nextCursor != null && !branch.paused;
    }

    /** Notes that the last child of an item was taken out: that is no reason to ask for new ones. */
    void childrenGone(TreeItem<T> item) {
        if (loader != null && item.isLeaf()) {
            branches.computeIfAbsent(item, key -> new Branch(LoadState.LOADED));
        }
    }

    // ==================== Moves ====================

    /** Whether something can be put into an item: not into one the application calls a leaf. */
    boolean mayHaveChildren(TreeItem<T> item) {
        return !item.isLeaf() || branchFilter == null || rows.isHiddenRoot(item) || branchFilter.test(item);
    }

    /**
     * Whether an item may move from one parent to another. Without keys an answer cannot be
     * matched with an item that was moved, so everything has to be there already, and the old
     * parent must not be loaded again meanwhile.
     */
    boolean allowsMove(TreeItem<T> from, TreeItem<T> to) {
        return keyFactory != null || !hasMore(to) && !isReloading(from);
    }

    /**
     * Whether an item may go back to the parent it was moved from. That one does not have to be
     * complete, as the item was there before, but without keys neither of the two may be loaded
     * again meanwhile.
     */
    boolean allowsReturn(TreeItem<T> from, TreeItem<T> to) {
        return keyFactory != null || !isReloading(from) && !isReloading(to);
    }

    private boolean isReloading(TreeItem<T> item) {
        Branch branch = branches.get(item);
        return branch != null && branch.state == LoadState.LOADING && branch.request.replacing();
    }

    /** Notes a move that is about to be made, for the answers that are on their way. */
    void itemMoves(TreeItem<T> item, TreeItem<T> from, TreeItem<T> to) {
        if (isUnloaded(to)) {
            // With its first child it would count as loaded.
            branches.putIfAbsent(to, new Branch(LoadState.NOT_LOADED));
        }
        if (keyFactory == null) {
            return;
        }
        Branch source = branches.get(from);
        if (source != null && source.state == LoadState.LOADING) {
            Object key = keyFactory.apply(item.getValue());
            if (key != null) {
                source.movedOut.add(key);
            }
        }
        Branch goal = branches.get(to);
        if (goal != null && goal.state == LoadState.LOADING) {
            goal.movedIn.add(item);
        }
    }

    // ==================== Requests ====================

    /** Asks for the first page if opening the item does that. */
    void loadFirst(TreeItem<T> item) {
        if (asksWhenOpened(item)) {
            start(item, Request.FIRST_PAGE);
        }
    }

    /**
     * Loads the first page of an unloaded branch, the next page of a loaded one, or repeats the
     * request that failed.
     *
     * @param item an item of the tree
     * @return completes on the JavaFX thread once the answer is in the tree, never
     *         exceptionally; complete already when there is nothing to load
     */
    public CompletionStage<LoadState> loadMore(TreeItem<T> item) {
        Branch branch = branches.get(item);
        if (isUnloaded(item)) {
            start(item, Request.FIRST_PAGE);
        } else if (loader != null && branch != null) {
            if (branch.state == LoadState.FAILED) {
                start(item, branch.request);
            } else if (branch.state == LoadState.LOADED && branch.nextCursor != null) {
                start(item, new Request(branch.nextCursor, false));
            }
        }
        return settledStageOf(item);
    }

    /**
     * Loads a branch again from its first page. The children it has stay until the answer is
     * there.
     *
     * @param item an item of the tree
     * @return completes like that of {@link #loadMore}
     */
    public CompletionStage<LoadState> reload(TreeItem<T> item) {
        if (loader != null) {
            start(item, Request.REFRESH);
        }
        return settledStageOf(item);
    }

    /**
     * Drops every request, for another loader or another tree. A branch is again as it was before
     * the request, so an item that comes back later still knows how far it was loaded.
     *
     * @return the branches that were loading, to be told by {@link #settleStopped}
     */
    List<Branch> stopRequests() {
        List<Branch> stopped = branches.values().stream().filter(branch -> branch.state == LoadState.LOADING).toList();
        for (Branch branch : stopped) {
            drop(branch);
            branch.state = branch.settledState;
        }
        return stopped;
    }

    /** Tells who waits for a stopped request, unless there is a new one to wait for by now. */
    void settleStopped(Branch branch, LoadState state) {
        if (branch.state != LoadState.LOADING) {
            settle(branch, state);
        }
    }

    private void start(TreeItem<T> item, Request request) {
        Branch branch = branches.computeIfAbsent(item, key -> new Branch(stateOf(key)));
        drop(branch);
        int number = branch.requestNumber;
        if (branch.state != LoadState.LOADING) {
            branch.settledState = branch.state;
        }
        branch.state = LoadState.LOADING;
        branch.request = request;
        branch.requestedAt = System.nanoTime();
        branch.movedOut.clear();
        branch.movedIn.clear();
        rows.loadChanged(item);

        CompletableFuture<Page<T>> source;
        try {
            int loaded = request.cursor() == null ? 0 : item.getChildren().size();
            // The future of the application itself where it has one, so that cancelling reaches it.
            source = Objects.requireNonNull(loader.apply(new LoadRequest<>(item, request.cursor(), loaded)),
                    "The children loader returned null").toCompletableFuture();
        } catch (RuntimeException failure) {
            source = CompletableFuture.failedFuture(failure);
        }
        branch.source = source;
        source.whenComplete((page, failure) -> onFxThread(() -> finish(item, number, page, failure)));
    }

    // The number first: cancelling runs the callback of the request at once.
    private void drop(Branch branch) {
        branch.requestNumber++;
        CompletableFuture<?> source = branch.source;
        branch.source = null;
        if (source != null) {
            source.cancel(true);
        }
    }

    private static void onFxThread(Runnable action) {
        if (!Platform.isFxApplicationThread()) {
            // An answer that came on a thread of the application.
            Platform.runLater(action);
            return;
        }
        try {
            action.run();
        } catch (RuntimeException failure) {
            // Thrown by a handler of the application. The future that called back would hide it.
            Thread thread = Thread.currentThread();
            thread.getUncaughtExceptionHandler().uncaughtException(thread, failure);
        }
    }

    // ==================== Answers ====================

    private void finish(TreeItem<T> item, int number, Page<T> page, Throwable thrown) {
        Branch branch = branches.get(item);
        if (branch == null || branch.requestNumber != number) {
            return;
        }
        branch.source = null;
        if (!rows.isInTree(item)) {
            branch.state = branch.settledState;
            settle(branch, LoadState.NOT_LOADED);
            return;
        }
        try {
            if (thrown != null || page == null) {
                // Without a page nobody can tell whether there is more, so null is no empty branch.
                fail(item, branch, thrown == null ? new NullPointerException("The page is null") : causeOf(thrown));
            } else {
                accept(item, branch, page);
            }
        } finally {
            // Whoever was told may have started the next request already.
            if (branch.state != LoadState.LOADING) {
                settle(branch, branch.state);
            }
        }
    }

    private void fail(TreeItem<T> item, Branch branch, Throwable failure) {
        branch.state = LoadState.FAILED;
        branch.error = failure;
        rows.loadChanged(item);
        if (errorHandler != null) {
            errorHandler.accept(item, failure);
        }
    }

    private void accept(TreeItem<T> item, Branch branch, Page<T> page) {
        List<TreeItem<T>> children = item.getChildren();
        // The page may bring what was put into the branch before, and tells its place then.
        boolean replacing = branch.request.replacing();
        boolean merges = replacing || keyFactory != null && branch.request.cursor() == null;
        List<TreeItem<T>> answered;
        try {
            answered = page.getItems();
            if (!branch.movedOut.isEmpty()) {
                answered = answered.stream()
                        .filter(child -> !branch.movedOut.contains(keyFactory.apply(child.getValue()))).toList();
            }
            answered = merges
                    ? merged(children, answered, replacing ? branch.movedIn : new HashSet<>(children))
                    : unknown(children, answered);
        } catch (RuntimeException failure) {
            // The key factory cannot tell the items apart.
            fail(item, branch, failure);
            return;
        }
        // The state is complete before the children change: whoever follows them may reload.
        branch.state = LoadState.LOADED;
        branch.error = null;
        branch.nextCursor = page.getNextCursor();
        branch.paused = answered.isEmpty() || page.getItems().isEmpty();
        if (merges) {
            rows.replaceChildren(item, answered);
        } else {
            rows.appendChildren(item, answered);
        }
        rows.loadChanged(item);
    }

    // Keeps the items that are still there, and with them what is selected and expanded. Those
    // the answer cannot know stay behind the sibling they are behind now. An item without a key
    // is never another one.
    private List<TreeItem<T>> merged(List<TreeItem<T>> children, List<TreeItem<T>> answered,
                                     Set<TreeItem<?>> movedIn) {
        if (keyFactory == null) {
            return answered;
        }
        Map<Object, TreeItem<T>> known = new HashMap<>();
        for (TreeItem<T> child : children) {
            Object key = keyFactory.apply(child.getValue());
            if (key != null) {
                known.put(key, child);
            }
        }
        Set<Object> seen = new HashSet<>();
        List<TreeItem<T>> merged = new ArrayList<>(answered.size());
        for (TreeItem<T> item : answered) {
            Object key = keyFactory.apply(item.getValue());
            if (key == null || seen.add(key)) {
                TreeItem<T> old = known.get(key);
                if (old != null) {
                    old.setValue(item.getValue());
                }
                merged.add(old != null ? old : item);
            }
        }
        for (int i = 0; i < children.size(); i++) {
            if (movedIn.contains(children.get(i)) && !merged.contains(children.get(i))) {
                int above = i - 1;
                while (above >= 0 && !merged.contains(children.get(above))) {
                    above--;
                }
                merged.add(above < 0 ? 0 : merged.indexOf(children.get(above)) + 1, children.get(i));
            }
        }
        return merged;
    }

    // A page by offset repeats items when others were inserted before them.
    private List<TreeItem<T>> unknown(List<TreeItem<T>> children, List<TreeItem<T>> answered) {
        if (keyFactory == null) {
            return answered;
        }
        Set<Object> known = new HashSet<>();
        for (TreeItem<T> child : children) {
            known.add(keyFactory.apply(child.getValue()));
        }
        return answered.stream().filter(item -> {
            Object key = keyFactory.apply(item.getValue());
            return key == null || known.add(key);
        }).toList();
    }

    private static Throwable causeOf(Throwable failure) {
        Throwable cause = failure;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    // ==================== Results ====================

    private CompletionStage<LoadState> settledStageOf(TreeItem<T> item) {
        Branch branch = branches.get(item);
        if (branch == null || branch.state != LoadState.LOADING) {
            return CompletableFuture.completedStage(stateOf(item));
        }
        if (branch.settled == null) {
            branch.settled = new CompletableFuture<>();
        }
        return branch.settled.minimalCompletionStage();
    }

    private void settle(Branch branch, LoadState state) {
        branch.movedOut.clear();
        branch.movedIn.clear();
        CompletableFuture<LoadState> settled = branch.settled;
        branch.settled = null;
        if (settled != null) {
            settled.complete(state);
        }
    }
}
