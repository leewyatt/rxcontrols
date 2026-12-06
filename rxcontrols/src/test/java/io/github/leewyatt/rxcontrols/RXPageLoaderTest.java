package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import javafx.application.Platform;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.ListChangeListener;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXPageLoader} step by step: which requests it sends, which answers it shows, and
 * what the model, the rows, {@code loading} and {@code error} hold after each step, when answers
 * arrive out of order, totals change, requests fail, two bars share the model, and the loader is
 * disposed. The source answers only when a test tells it to; only the request delay tests wait
 * for real time.
 */
public class RXPageLoaderTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    // ==================== Out of order answers ====================

    @Test
    public void onlyTheAnswerForTheLatestPageIsShown() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        onFx(() -> {
            for (int i = 0; i < 10; i++) {
                f.model.next();
            }
        });
        assertEquals(11, f.page(), "no click is lost while loading");
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 8, 9, 10, 11), f.source.requestedPages(1));
        assertEquals(9, f.source.cancelRequests(), "every replaced request is asked to stop");
        assertTrue(f.loading());

        f.answer(f.source.callFor(5));
        assertEquals("p1", f.shownPage(), "a replaced answer is dropped");
        f.answer(f.source.callFor(11));
        assertEquals("p11", f.shownPage());
        assertEquals("v1|p11|#101", f.firstRow());
        assertFalse(f.loading());

        f.answer(f.source.callFor(8));
        f.answerWithTotal(f.source.callFor(2), 150);
        f.fail(f.source.callFor(3));
        assertEquals("p11", f.shownPage());
        assertEquals(200, f.total(), "a replaced answer does not change the total");
        assertNull(f.error(), "a replaced failure is not reported");
        assertEquals(11, f.source.calls().size());
    }

    @Test
    public void aReplacedRequestThatCanBeCancelledIsCancelled() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        f.source.cancellable = true;
        onFx(() -> {
            f.model.setCurrentPageIndex(2);
            f.model.setCurrentPageIndex(5);
        });
        assertTrue(f.source.callFor(3).future.isCancelled());
    }

    @Test
    public void theSamePageAnsweredTwiceShowsTheAnswerToTheLatestRequest() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        onFx(() -> f.model.setCurrentPageIndex(2));
        onFx(() -> f.model.setCurrentPageIndex(4));
        f.source.version++;
        onFx(() -> f.model.setCurrentPageIndex(2));
        assertEquals(List.of(3, 5, 3), f.source.requestedPages(1));

        f.answer(f.source.callFor(3, 2));
        f.answer(f.source.callFor(3, 1));
        f.answer(f.source.callFor(5));
        assertEquals("v2|p3|#21", f.firstRow(), "the older answer for the same page is dropped");

        // A reload of the page that is shown sends a request; the earlier reload is replaced.
        int calls = f.source.calls().size();
        f.source.version++;
        onFx(f.loader::reload);
        Call first = f.source.lastCall();
        f.source.version++;
        onFx(f.loader::reload);
        Call second = f.source.lastCall();
        assertEquals(calls + 2, f.source.calls().size());
        f.answer(second);
        f.answer(first);
        assertEquals("v4|p3|#21", f.firstRow());
    }

    @Test
    public void aListenerThatMovesOnWhenRowsArriveKeepsTheLoadedRequestOnThoseRows() {
        // The application looks for a row page by page: page 2 does not hold it, so the listener
        // on the rows asks for page 3 while page 2 is being shown.
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        onFx(() -> f.loader.getItems().addListener((ListChangeListener<String>) change -> {
            if (f.model.getCurrentPageIndex() == 1) {
                f.model.next();
            }
        }));
        onFx(() -> f.model.setCurrentPageIndex(1));
        f.answer(f.source.lastCall());
        assertEquals(3, f.page());
        assertTrue(f.loading());
        assertEquals("v1|p2|#11", f.firstRow());
        assertEquals("p2", f.shownPage(), "the rows shown are page 2's");
    }

    // ==================== Query changes ====================

    @Test
    public void aNewFilterOrPageSizeCostsOneRequest() {
        Fixture f = new Fixture(200, 20, Duration.ZERO);
        onFx(() -> f.model.setCurrentPageIndex(4));
        f.answer(f.source.lastCall());

        int calls = f.source.calls().size();
        f.source.filter = "open";
        onFx(f.loader::reloadFirstPage);
        assertEquals(calls + 1, f.source.calls().size(), "the page change and the reload are one request");
        f.answer(f.source.lastCall());
        assertEquals("open|v1|p1|#1", f.firstRow());

        // Already on the first page, with a reload in flight.
        onFx(f.loader::reload);
        Call inFlight = f.source.lastCall();
        f.source.filter = "closed";
        onFx(f.loader::reloadFirstPage);
        assertEquals(calls + 3, f.source.calls().size());
        f.answer(f.source.lastCall());
        f.answer(inFlight);
        assertEquals("closed|v1|p1|#1", f.firstRow());

        // Page 4 at 20 a page shows items 61 to 80; at 5 a page that is page 13.
        onFx(() -> f.model.setCurrentPageIndex(3));
        f.answer(f.source.lastCall());
        calls = f.source.calls().size();
        onFx(() -> f.model.setPageSize(5));
        assertEquals(calls + 1, f.source.calls().size(), "the page and the page size change together");
        assertEquals(new Request(12, 5), f.source.lastCall().request);
        f.answer(f.source.lastCall());
        assertEquals("closed|v1|p13|#61", f.firstRow());
        assertEquals(5, f.rows());
    }

    // ==================== Totals ====================

    @Test
    public void aShrinkingTotalLoadsThePageItMovesTo() {
        // The application deletes the only item of the last page and writes the new total.
        Fixture f = new Fixture(41, 20, Duration.ZERO);
        onFx(() -> f.model.setCurrentPageIndex(2));
        f.answer(f.source.lastCall());
        assertEquals(1, f.rows());
        int calls = f.source.calls().size();
        f.source.total = 40;
        onFx(() -> f.model.setTotalItems(40));
        assertEquals(2, f.page());
        assertEquals(calls + 1, f.source.calls().size());
        f.answer(f.source.lastCall());
        assertEquals("p2", f.shownPage());
        assertEquals(20, f.rows());

        // The server reports fewer items than the page asked for: each answer moves the page back.
        Fixture g = new Fixture(200, 10, Duration.ZERO);
        onFx(() -> g.model.setCurrentPageIndex(14));
        calls = g.source.calls().size();
        g.answerWithTotal(g.source.lastCall(), 95);
        assertEquals(10, g.page());
        assertEquals(calls + 1, g.source.calls().size());
        assertEquals("p1", g.shownPage(), "the rows of a page that is gone are not shown");
        assertTrue(g.loading());
        g.answerWithTotal(g.source.lastCall(), 45);
        assertEquals(5, g.page());
        g.answerWithTotal(g.source.lastCall(), 45);
        assertEquals(calls + 2, g.source.calls().size());
        assertEquals("p5", g.shownPage());
        assertFalse(g.loading());
    }

    @Test
    public void loadingStaysOnWhileTheServerTotalMovesThePage() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        List<Boolean> loading = new ArrayList<>();
        onFx(() -> f.loader.loadingProperty().addListener((observable, was, is) -> loading.add(is)));
        onFx(() -> f.model.setCurrentPageIndex(14));
        f.answerWithTotal(f.source.lastCall(), 95);
        f.answerWithTotal(f.source.lastCall(), 45);
        assertEquals(List.of(true), onFx(() -> List.copyOf(loading)), "page 15 and page 10 are gone: one load");
        f.answerWithTotal(f.source.lastCall(), 45);
        assertEquals("p5", f.shownPage());
        assertEquals(List.of(true, false), onFx(() -> List.copyOf(loading)));
    }

    @Test
    public void aBoundTotalIsNotWritten() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        SimpleIntegerProperty total = new SimpleIntegerProperty(200);
        onFx(() -> {
            f.model.totalItemsProperty().bind(total);
            f.model.setCurrentPageIndex(1);
        });
        f.answerWithTotal(f.source.lastCall(), 30);
        assertEquals(200, f.total());
        assertEquals("p2", f.shownPage());
    }

    // ==================== Failure ====================

    @Test
    public void aFailureKeepsThePageAndTheRowsAndReloadTriesAgain() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        onFx(() -> f.model.setCurrentPageIndex(3));
        f.fail(f.source.lastCall());
        assertEquals(4, f.page(), "the page does not go back");
        assertEquals("p1", f.shownPage(), "the old rows stay");
        assertFalse(f.loading());
        assertInstanceOf(IllegalStateException.class, f.error());

        int calls = f.source.calls().size();
        onFx(f.loader::reload);
        assertEquals(calls + 1, f.source.calls().size());
        assertNull(f.error(), "a new load clears the error");
        assertTrue(f.loading());
        f.answer(f.source.lastCall());
        assertEquals("p4", f.shownPage());

        // A failure does not stop the user from paging on.
        onFx(() -> f.model.setCurrentPageIndex(5));
        f.fail(f.source.lastCall());
        onFx(() -> f.model.setCurrentPageIndex(6));
        assertNull(f.error());
        f.answer(f.source.lastCall());
        assertEquals("p7", f.shownPage());

        // A failure that arrives after the next request was sent is not reported.
        onFx(() -> f.model.setCurrentPageIndex(4));
        Call replaced = f.source.lastCall();
        onFx(() -> f.model.setCurrentPageIndex(5));
        f.fail(replaced);
        assertNull(f.error());
        assertTrue(f.loading());
    }

    @Test
    public void aRequestTheApplicationCancelsEndsTheLoadWithoutAnError() {
        Fixture f = new Fixture(200, 10, Duration.ZERO);
        f.source.cancellable = true;
        onFx(() -> f.model.setCurrentPageIndex(3));
        Call call = f.source.lastCall();
        runInBackground(() -> call.future.cancel(true));
        flushFx();
        assertFalse(f.loading());
        assertNull(f.error());
        assertEquals("p1", f.shownPage());
    }

    @Test
    public void aPageFactoryThatFailsOrReturnsNothingReportsAnError() {
        RXPaginationModel model = onFx(RXPaginationModel::new);
        RXPageLoader<String> throwing = onFx(() -> new RXPageLoader<String>(model, request -> {
            throw new IllegalStateException("offline");
        }));
        onFx(throwing::reload);
        assertEquals("offline", onFx(() -> throwing.getError().getMessage()));
        assertFalse(onFx(throwing::isLoading));
        onFx(throwing::dispose);

        RXPageLoader<String> empty = onFx(() -> new RXPageLoader<String>(model, request -> null));
        onFx(empty::reload);
        assertInstanceOf(NullPointerException.class, onFx(empty::getError));
        onFx(empty::dispose);

        RXPageLoader<String> nothing = onFx(() -> new RXPageLoader<String>(model,
                request -> CompletableFuture.completedFuture(null)));
        onFx(nothing::reload);
        waitUntil(() -> nothing.getError() != null);
        assertInstanceOf(NullPointerException.class, onFx(nothing::getError));
        assertFalse(onFx(nothing::isLoading));
        onFx(nothing::dispose);

        RXPageLoader<String> negative = onFx(() -> new RXPageLoader<String>(model,
                request -> CompletableFuture.supplyAsync(() -> new Result<>(List.of(), -1))));
        onFx(negative::reload);
        waitUntil(() -> negative.getError() != null);
        assertInstanceOf(IllegalArgumentException.class, onFx(negative::getError));
        assertEquals(0, onFx(model::getTotalItems));
        onFx(negative::dispose);
    }

    // ==================== Request delay ====================

    @Test
    public void aDelayedRequestIsSentOnceThePageStaysTheSame() {
        Fixture f = new Fixture(200, 10, Duration.millis(200));
        int calls = f.source.calls().size();
        onFx(() -> {
            for (int i = 0; i < 10; i++) {
                f.model.next();
            }
            assertTrue(f.loader.isLoading(), "loading starts with the wait");
            assertEquals(calls, f.source.calls().size(), "nothing is sent during the wait");
        });
        assertEquals(11, f.page(), "the page moves at once");
        waitUntil(() -> f.source.calls().size() > calls);
        assertEquals(List.of(11), f.source.requestedPages(calls));
        f.answer(f.source.lastCall());
        assertEquals("p11", f.shownPage());

        // A new page replaces the request in flight at once, not when the wait ends.
        onFx(() -> f.model.setCurrentPageIndex(7));
        waitUntil(() -> f.source.calls().size() > calls + 1);
        Call eight = f.source.lastCall();
        onFx(() -> {
            f.model.setCurrentPageIndex(9);
            assertTrue(eight.cancelRequested, "the request for page 8 is cancelled when the page changes");
            assertEquals(calls + 2, f.source.calls().size(), "the request for page 10 waits");
        });
        f.answer(eight);
        assertEquals("p11", f.shownPage(), "the answer for page 8 is not shown");
        assertTrue(f.loading());
        waitUntil(() -> f.source.calls().size() > calls + 2);
        f.answer(f.source.lastCall());
        assertEquals("p10", f.shownPage());
        assertFalse(f.loading());
    }

    // ==================== Sharing and lifetime ====================

    @Test
    public void twoBarsOnTheModelLoadOncePerNavigation() {
        Fixture f = new Fixture(200, 20, Duration.ZERO);
        RXPagination[] bars = onFx(() -> {
            RXPagination top = new RXPagination(f.model);
            RXPagination bottom = new RXPagination(f.model);
            bottom.setDisplayMode(RXPagination.DisplayMode.COMPACT_EDITABLE);
            VBox root = new VBox(top, bottom);
            new Scene(root);
            root.applyCss();
            root.layout();
            return new RXPagination[] {top, bottom};
        });
        int calls = f.source.calls().size();
        onFx(() -> ((Button) bars[1].lookup(".next-button")).fire());
        assertEquals(calls + 1, f.source.calls().size());
        assertEquals(1, onFx(bars[0]::getCurrentPageIndex));

        onFx(() -> bars[0].setCurrentPageIndex(3));
        calls = f.source.calls().size();
        onFx(() -> bars[1].setPageSize(5));
        assertEquals(calls + 1, f.source.calls().size());
        assertEquals(12, onFx(bars[0]::getCurrentPageIndex));
    }

    @Test
    public void nothingIsLoadedBeforeTheFirstReloadOrAfterDispose() {
        Source source = new Source(200);
        RXPaginationModel model = onFx(RXPaginationModel::new);
        RXPageLoader<String> loader = onFx(() -> new RXPageLoader<>(model, source));
        onFx(() -> model.setTotalItems(200));
        assertEquals(0, source.calls().size(), "creating a loader or writing a total sends nothing");

        onFx(() -> model.setCurrentPageIndex(4));
        onFx(() -> model.setCurrentPageIndex(0));
        assertEquals(2, source.calls().size(), "going back to the first page is a page change");
        Call inFlight = source.lastCall();
        onFx(loader::dispose);
        assertTrue(inFlight.cancelRequested);
        assertFalse(onFx(loader::isLoading));
        complete(inFlight, inFlight.result(50));
        assertTrue(onFx(() -> loader.getItems().isEmpty()), "a late answer is not shown");
        assertEquals(200, onFx(model::getTotalItems), "a late answer does not write its total");
        onFx(() -> {
            model.setCurrentPageIndex(7);
            loader.reload();
        });
        assertEquals(2, source.calls().size());

        // A loader disposed while it waits out its delay never sends the request.
        Source delayedSource = new Source(200);
        onFx(() -> {
            RXPageLoader<String> delayed = new RXPageLoader<>(model, delayedSource, Duration.millis(100));
            model.setCurrentPageIndex(3);
            delayed.dispose();
        });
        sleep(300);
        flushFx();
        assertEquals(0, delayedSource.calls().size());
    }

    @Test
    public void argumentsAreChecked() {
        RXPaginationModel model = new RXPaginationModel();
        Source source = new Source(10);
        assertThrows(NullPointerException.class, () -> new RXPageLoader<>(null, source));
        assertThrows(NullPointerException.class, () -> new RXPageLoader<String>(model, null));
        assertThrows(NullPointerException.class, () -> new RXPageLoader<>(model, source, null));
        assertThrows(IllegalArgumentException.class, () -> new RXPageLoader<>(model, source, Duration.millis(-1)));
        assertThrows(NullPointerException.class, () -> new Result<String>(null, 0));
        assertThrows(IllegalArgumentException.class, () -> new Result<>(List.of(), -1));
        assertEquals(3_000_000_000L, new Request(30_000_000, 100).offset());
    }

    // ==================== Fixture ====================

    /** A model, a loader and a source, with the first page loaded. */
    private static final class Fixture {

        final Source source;
        final RXPaginationModel model;
        final RXPageLoader<String> loader;

        Fixture(int total, int pageSize, Duration requestDelay) {
            source = new Source(total);
            model = onFx(RXPaginationModel::new);
            loader = onFx(() -> {
                model.setPageSize(pageSize);
                model.setTotalItems(total);
                RXPageLoader<String> created = new RXPageLoader<>(model, source, requestDelay);
                created.reload();
                return created;
            });
            if (requestDelay.greaterThan(Duration.ZERO)) {
                waitUntil(() -> !source.calls().isEmpty());
            }
            answer(source.call(1));
        }

        void answer(Call call) {
            answerWithTotal(call, call.total);
        }

        void answerWithTotal(Call call, int total) {
            complete(call, call.result(total));
        }

        void fail(Call call) {
            runInBackground(() -> call.future.completeExceptionally(new IllegalStateException("failed " + call)));
            flushFx();
        }

        int page() {
            return onFx(() -> model.getCurrentPageIndex() + 1);
        }

        int total() {
            return onFx(model::getTotalItems);
        }

        boolean loading() {
            return onFx(loader::isLoading);
        }

        Throwable error() {
            return onFx(loader::getError);
        }

        /** The page whose rows are shown, as {@code p<one-based page>}. */
        String shownPage() {
            return onFx(() -> "p" + (loader.getLoadedRequest().pageIndex() + 1));
        }

        String firstRow() {
            return onFx(() -> loader.getItems().get(0));
        }

        int rows() {
            return onFx(() -> loader.getItems().size());
        }
    }

    /**
     * A source that answers only when the test tells it to. Its requests cannot be cancelled
     * unless the test says so, and a function chained to a request runs even after the stage it
     * returned was cancelled, as the futures of some caches do: the worst case for a client. Each
     * row names the filter, the data version and the page it was read for.
     */
    private static final class Source implements Function<Request, CompletableFuture<Result<String>>> {

        private final List<Call> calls = new CopyOnWriteArrayList<>();
        volatile int total;
        volatile int version = 1;
        volatile String filter = "";
        volatile boolean cancellable;

        Source(int total) {
            this.total = total;
        }

        @Override
        public CompletableFuture<Result<String>> apply(Request request) {
            Call call = new Call(this, request);
            calls.add(call);
            return call.future;
        }

        List<Call> calls() {
            return calls;
        }

        Call call(int number) {
            return calls.get(number - 1);
        }

        Call lastCall() {
            return calls.get(calls.size() - 1);
        }

        Call callFor(int page) {
            return callFor(page, 1);
        }

        /** Returns the n-th request (one-based) for a one-based page. */
        Call callFor(int page, int occurrence) {
            int seen = 0;
            for (Call call : calls) {
                if (call.request.pageIndex() + 1 == page && ++seen == occurrence) {
                    return call;
                }
            }
            throw new AssertionError("no request " + occurrence + " for page " + page);
        }

        /** The one-based pages requested, skipping the given number of requests. */
        List<Integer> requestedPages(int skip) {
            List<Integer> pages = new ArrayList<>();
            for (Call call : calls.subList(skip, calls.size())) {
                pages.add(call.request.pageIndex() + 1);
            }
            return pages;
        }

        int cancelRequests() {
            int count = 0;
            for (Call call : calls) {
                if (call.cancelRequested) {
                    count++;
                }
            }
            return count;
        }
    }

    /** One request the source has received, with what the source held when it arrived. */
    private static final class Call {

        final Request request;
        final int total;
        final int version;
        final String filter;
        volatile boolean cancelRequested;
        final CompletableFuture<Result<String>> future;

        Call(Source source, Request request) {
            this.request = request;
            this.total = source.total;
            this.version = source.version;
            this.filter = source.filter;
            this.future = new CompletableFuture<>() {
                @Override
                public boolean cancel(boolean mayInterruptIfRunning) {
                    cancelRequested = true;
                    return source.cancellable && super.cancel(mayInterruptIfRunning);
                }

                @Override
                public <U> CompletableFuture<U> thenApplyAsync(
                        Function<? super Result<String>, ? extends U> fn, Executor executor) {
                    CompletableFuture<U> dependent = new CompletableFuture<>();
                    whenComplete((value, error) -> {
                        if (error != null) {
                            dependent.completeExceptionally(error);
                        } else {
                            executor.execute(() -> dependent.complete(fn.apply(value)));
                        }
                    });
                    return dependent;
                }
            };
        }

        Result<String> result(int reportedTotal) {
            List<String> rows = new ArrayList<>();
            long to = Math.min(reportedTotal, request.offset() + request.pageSize());
            String prefix = (filter.isEmpty() ? "" : filter + "|") + "v" + version + "|p" + (request.pageIndex() + 1);
            for (long i = request.offset(); i < to; i++) {
                rows.add(prefix + "|#" + (i + 1));
            }
            return new Result<>(rows, reportedTotal);
        }

        @Override
        public String toString() {
            return "p" + (request.pageIndex() + 1);
        }
    }

    // ==================== Threads ====================

    /** Completes a request from another thread; the loader has handled it when this returns. */
    private static void complete(Call call, Result<String> result) {
        runInBackground(() -> call.future.complete(result));
        // An answer reaches the FX thread twice: once to write the total, once to show the rows.
        flushFx();
        flushFx();
    }

    private static void runInBackground(Runnable action) {
        Thread thread = new Thread(action, "page-source");
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }

    private static void onFx(Runnable action) {
        onFx(() -> {
            action.run();
            return null;
        });
    }

    private static <T> T onFx(Callable<T> task) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                result.set(task.call());
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new AssertionError("FX task timed out");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
        if (error.get() instanceof AssertionError assertion) {
            throw assertion;
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
        return result.get();
    }

    private static void flushFx() {
        onFx(() -> { });
    }

    private static void waitUntil(Callable<Boolean> condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            if (onFx(condition)) {
                return;
            }
            sleep(10);
        }
        throw new AssertionError("condition not met within 10 seconds");
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }
}
