package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagedPane.PaginationSide;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXStatePane.State;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXPagedPane} without a window: which requests it sends when the page factory
 * and the model change, which view of the state pane it shows after each outcome, what a
 * cancelled stage, a replaced request and a missing page factory do, how the parts it hands
 * out are wired, and how it loads from FXML. The source answers only when a test tells it to.
 */
public class RXPagedPaneTest {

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

    // ==================== Page factory ====================

    @Test
    public void theFirstPageFactoryLoadsThePageTheModelIsOn() {
        Source source = new Source();
        RXPagedPane<String> pane = onFx(() -> {
            RXPagedPane<String> created = new RXPagedPane<>();
            created.getModel().setPageSize(25);
            created.getModel().setTotalItems(500);
            created.getModel().setCurrentPageIndex(7);
            created.setPageFactory(source);
            return created;
        });
        flush();
        assertEquals(List.of(new Request(7, 25)), source.requests(), "one request, for the restored page");
        assertTrue(onFx(pane::isLoading));

        source.answer(source.last(), 500, "h1", "h2");
        assertEquals("h1,h2", rows(pane));
        assertEquals(new Request(7, 25), onFx(pane::getLoadedRequest));
        assertEquals(7, onFx(pane.getModel()::getCurrentPageIndex));
    }

    @Test
    public void anotherPageFactoryLoadsTheFirstPageWithOneRequest() {
        Source first = new Source();
        RXPagedPane<String> pane = paneWith(first);
        first.answer(first.last(), 200, "a");
        onFx(() -> pane.getModel().setCurrentPageIndex(3));
        Call inFlight = first.last();

        Source second = new Source();
        onFx(() -> pane.setPageFactory(second));
        flush();
        assertEquals(List.of(new Request(0, 10)), second.requests(), "back on the first page, one request");
        assertTrue(inFlight.future().isCancelled(), "the request of the old source is cancelled");
        assertEquals(0, onFx(pane.getModel()::getCurrentPageIndex));
        second.answer(second.last(), 200, "b");

        // Already on the first page: still one request.
        Source third = new Source();
        onFx(() -> pane.setPageFactory(third));
        flush();
        assertEquals(List.of(new Request(0, 10)), third.requests());
        third.answer(third.last(), 200, "c");
        assertEquals("c", rows(pane));
    }

    @Test
    public void aBindingThatGivesTheSamePageFactoryAgainLoadsNothing() {
        Source source = new Source();
        SimpleIntegerProperty trigger = new SimpleIntegerProperty();
        ObjectBinding<Function<? super Request, ? extends CompletionStage<Result<String>>>> binding =
                Bindings.createObjectBinding(() -> source, trigger);
        RXPagedPane<String> pane = onFx(() -> {
            RXPagedPane<String> created = new RXPagedPane<>();
            created.pageFactoryProperty().bind(binding);
            return created;
        });
        flush();
        assertEquals(1, source.calls.size());
        source.answer(source.last(), 200, "a");

        onFx(() -> trigger.set(1));
        onFx(() -> trigger.set(2));
        flush();
        assertEquals(1, source.calls.size(), "the same page factory again is not a new source");
        assertEquals("a", rows(pane));
    }

    @Test
    public void theItemsListStaysTheSameWhenThePageFactoryChanges() {
        Source first = new Source();
        RXPagedPane<String> pane = paneWith(first);
        Object items = onFx(pane::getItems);
        first.answer(first.last(), 200, "a");

        Source second = new Source();
        onFx(() -> pane.setPageFactory(second));
        second.answer(second.last(), 200, "b");
        assertSame(items, onFx(pane::getItems));
        assertEquals("b", rows(pane));
    }

    // ==================== No page factory ====================

    @Test
    public void withoutAPageFactoryNothingLoadsAndNoEmptyViewAppears() {
        List<Boolean> loadingLog = new CopyOnWriteArrayList<>();
        RXPagedPane<String> pane = onFx(() -> {
            RXPagedPane<String> created = new RXPagedPane<>();
            created.loadingProperty().addListener((observable, was, is) -> loadingLog.add(is));
            created.getModel().setPageSize(25);
            created.getModel().setTotalItems(500);
            created.getModel().setCurrentPageIndex(7);
            return created;
        });
        flush();
        onFx(pane::reload);
        flush();
        assertEquals(List.of(), loadingLog, "the pane is never loading without a page factory");
        assertFalse(onFx(pane::isLoading));
        assertEquals(State.CONTENT, state(pane), "no result yet is not an empty result");
        assertEquals(500, onFx(pane.getModel()::getTotalItems), "the total the application wrote stays");
        assertEquals(7, onFx(pane.getModel()::getCurrentPageIndex));
        assertNull(onFx(pane::getError));
        assertNull(onFx(pane::getLoadedRequest));
    }

    @Test
    public void removingThePageFactoryCancelsTheRequestInFlight() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "a");
        onFx(() -> pane.getModel().setCurrentPageIndex(2));
        Call inFlight = source.last();

        onFx(() -> pane.setPageFactory(null));
        flush();
        assertTrue(inFlight.future().isCancelled());
        assertFalse(onFx(pane::isLoading));
        assertNull(onFx(pane::getError));
        assertEquals(State.CONTENT, state(pane));
        assertEquals("a", rows(pane));

        // Paging without a source loads nothing.
        onFx(() -> pane.getModel().setCurrentPageIndex(3));
        flush();
        assertEquals(2, source.calls.size());
        assertEquals("a", rows(pane));
        assertEquals(200, onFx(pane.getModel()::getTotalItems));
    }

    @Test
    public void removingThePageFactoryWhileIdleLeavesLoadingAlone() {
        Source source = new Source();
        List<Boolean> loadingLog = new CopyOnWriteArrayList<>();
        RXPagedPane<String> pane = onFx(() -> {
            RXPagedPane<String> created = new RXPagedPane<>();
            // Reads the value during each load, as a skin does.
            created.loadingProperty().addListener((observable, was, is) -> loadingLog.add(is));
            created.setPageFactory(source);
            return created;
        });
        flush();
        source.answer(source.last(), 200, "a");
        assertEquals(List.of(true, false), loadingLog);
        loadingLog.clear();

        onFx(() -> pane.setPageFactory(null));
        flush();
        assertEquals(List.of(), loadingLog, "the pane does not flash loading on the way out");
        assertFalse(onFx(pane.getStatePane()::isLoading));
    }

    // ==================== What is shown ====================

    @Test
    public void theViewFollowsTheOutcomeOfALoad() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        assertEquals(State.CONTENT, state(pane), "the first load covers the content");
        assertTrue(onFx(pane.getStatePane()::isLoading), "the overlay follows the load");

        source.answer(source.last(), 200, "a", "b");
        assertEquals(State.CONTENT, state(pane));
        assertFalse(onFx(pane.getStatePane()::isLoading));

        onFx(pane::reload);
        source.answer(source.last(), 0);
        assertEquals(State.EMPTY, state(pane), "a page without rows");
        assertEquals("", rows(pane));

        onFx(pane::reload);
        flush();
        assertEquals(State.EMPTY, state(pane), "the view stays while the next load runs");
        IllegalStateException offline = new IllegalStateException("offline");
        source.fail(source.last(), offline);
        assertEquals(State.ERROR, state(pane));
        assertSame(offline, onFx(pane::getError), "an ordinary failure is reported as it is");

        onFx(pane::reload);
        flush();
        assertEquals(State.ERROR, state(pane), "the error view stays under the overlay of the retry");
        assertNull(onFx(pane::getError), "the next load clears the error");
        source.answer(source.last(), 200, "c");
        assertEquals(State.CONTENT, state(pane));
        assertEquals("c", rows(pane));
    }

    // The retry of a page sends a request equal to the failed one.
    @Test
    public void aRetryOfTheSamePageReturnsToTheContent() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "first");
        for (int round = 1; round <= 2; round++) {
            onFx(() -> pane.getModel().next());
            Call failed = source.last();
            source.fail(failed, new IllegalStateException("offline"));
            assertEquals(State.ERROR, state(pane), "round " + round);
            assertEquals(round == 1 ? "first" : "retried" + (round - 1), rows(pane),
                    "the rows of the page before stay");

            onFx(() -> pane.getStatePane().fireEvent(new Event(RXStatePane.RETRY)));
            flush();
            assertEquals(failed.request(), source.last().request(), "the retry loads the current page");
            source.answer(source.last(), 200, "retried" + round);
            assertEquals(State.CONTENT, state(pane), "round " + round);
            assertEquals("retried" + round, rows(pane));
        }
    }

    @Test
    public void aTotalThatDropsTheCurrentPageShowsOnlyTheCorrectedPage() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "first");
        onFx(() -> pane.getModel().setCurrentPageIndex(19));
        source.answer(source.last(), 200, "last");

        List<State> states = new CopyOnWriteArrayList<>();
        List<Boolean> loadingLog = new CopyOnWriteArrayList<>();
        onFx(() -> {
            pane.getStatePane().stateProperty().addListener((observable, was, is) -> states.add(is));
            pane.loadingProperty().addListener((observable, was, is) -> loadingLog.add(is));
            pane.reload();
        });
        // The server lost the last pages: no rows for this page, and a smaller total.
        source.answer(source.last(), 150);
        assertEquals(14, onFx(pane.getModel()::getCurrentPageIndex));
        assertEquals(new Request(14, 10), source.last().request());
        assertEquals("last", rows(pane), "the rows of the dropped page are never shown");
        assertEquals(List.of(true), loadingLog, "one load, without a gap");

        source.answer(source.last(), 150, "corrected");
        assertEquals("corrected", rows(pane));
        assertEquals(List.of(), states, "no empty view in between");
        assertEquals(List.of(true, false), loadingLog);
    }

    @Test
    public void aReplacedRequestChangesNothingWhenItAnswersLate() {
        Source stubborn = new Source();
        stubborn.refusesCancel = true;
        RXPagedPane<String> pane = paneWith(stubborn);
        Call replaced = stubborn.last();

        Source second = new Source();
        onFx(() -> pane.setPageFactory(second));
        second.answer(second.last(), 50, "b");

        stubborn.answer(replaced, 999, "late");
        assertEquals("b", rows(pane));
        assertEquals(50, onFx(pane.getModel()::getTotalItems));
        assertEquals(State.CONTENT, state(pane));
        assertNull(onFx(pane::getError));
    }

    // ==================== Cancelled requests ====================

    @Test
    public void aRequestTheApplicationCancelsIsShownAsAFailure() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "first");
        onFx(() -> pane.getModel().next());
        Call cancelled = source.last();

        inBackground(() -> cancelled.future().cancel(true));
        flush();
        assertEquals(State.ERROR, state(pane), "not the rows of the page before under the new page number");
        assertInstanceOf(CancellationException.class, onFx(pane::getError));
        assertFalse(onFx(pane::isLoading));
        assertEquals(new Request(0, 10), onFx(pane::getLoadedRequest));

        onFx(() -> pane.getStatePane().fireEvent(new Event(RXStatePane.RETRY)));
        flush();
        assertEquals(new Request(1, 10), source.last().request());
        source.answer(source.last(), 200, "second");
        assertEquals(State.CONTENT, state(pane));
        assertNull(onFx(pane::getError));
        assertEquals("second", rows(pane));
    }

    // A stage derived from a cancelled one fails with the cancellation wrapped, and is not
    // cancelled itself.
    @Test
    public void aDerivedStageWhoseSourceIsCancelledIsShownAsAFailure() {
        CompletableFuture<Result<String>> upstream = new CompletableFuture<>();
        CompletableFuture<Result<String>> derived = upstream.thenApply(result -> result);
        RXPagedPane<String> pane = onFx(() -> {
            RXPagedPane<String> created = new RXPagedPane<>();
            created.setPageFactory(request -> derived);
            return created;
        });
        inBackground(() -> upstream.cancel(true));
        flush();
        assertFalse(derived.isCancelled());
        assertEquals(State.ERROR, state(pane));
        assertInstanceOf(CancellationException.class, onFx(pane::getError));
    }

    @Test
    public void aRequestTheLoaderReplacesIsNotAFailure() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "first");

        onFx(() -> pane.getModel().setCurrentPageIndex(4));
        Call replaced = source.last();
        onFx(() -> pane.getModel().setCurrentPageIndex(5));
        flush();
        assertTrue(replaced.future().isCancelled(), "the cancel reaches the application's stage");
        assertNull(onFx(pane::getError));
        assertTrue(onFx(pane::isLoading));
        assertEquals(State.CONTENT, state(pane));
        source.answer(source.last(), 200, "sixth");

        // A replaced request that refused the cancel and ends with a cancellation later.
        source.refusesCancel = true;
        onFx(() -> pane.getModel().setCurrentPageIndex(6));
        Call late = source.last();
        source.refusesCancel = false;
        onFx(() -> pane.getModel().setCurrentPageIndex(7));
        inBackground(() -> late.future().completeExceptionally(new CancellationException("late")));
        flush();
        assertNull(onFx(pane::getError));
        assertEquals(State.CONTENT, state(pane));
        source.answer(source.last(), 200, "eighth");
        assertEquals("eighth", rows(pane));
    }

    // ==================== Parts ====================

    @Test
    public void thePartsHandedOutAreDrivenByThePane() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "a");
        onFx(() -> {
            assertSame(pane.getModel(), pane.getPagination().getModel());
            assertThrows(RuntimeException.class, () -> pane.getPagination().setModel(new RXPaginationModel()));
            assertSame(pane.getModel(), pane.getPagination().getModel());

            Label content = new Label("rows");
            pane.setContent(content);
            assertSame(content, pane.getStatePane().getContent());
            assertThrows(RuntimeException.class, () -> pane.getStatePane().setContent(new Label()));
            assertThrows(RuntimeException.class, () -> pane.getStatePane().showError());
            assertThrows(RuntimeException.class, () -> pane.getStatePane().showLoading());
            assertEquals(State.CONTENT, pane.getStatePane().getState());
        });

        // The retry handler is a default that the application may replace or remove.
        AtomicInteger retries = new AtomicInteger();
        onFx(() -> {
            pane.getStatePane().setOnRetry(event -> retries.incrementAndGet());
            pane.getStatePane().fireEvent(new Event(RXStatePane.RETRY));
            pane.getStatePane().setOnRetry(null);
        });
        flush();
        assertEquals(1, retries.get());
        assertEquals(1, source.calls.size(), "the replaced handler does not reload");
    }

    @Test
    public void theBarStaysUsableWhileAPageLoads() {
        Source source = new Source();
        RXPagedPane<String> pane = paneWith(source);
        source.answer(source.last(), 200, "a");
        onFx(() -> pane.getModel().next());
        assertTrue(onFx(pane.getStatePane()::isLoading));
        onFx(() -> pane.getModel().next());
        flush();
        assertEquals(new Request(2, 10), source.last().request());
        source.answer(source.last(), 200, "third");
        assertEquals("third", rows(pane));
        assertFalse(onFx(pane.getStatePane()::isLoading));
    }

    @Test
    public void aDroppedPaneCanBeCollected() throws InterruptedException {
        List<WeakReference<Object>> dropped = new ArrayList<>();
        onFx(() -> {
            RXPagedPane<String> pane = new RXPagedPane<>();
            pane.setContent(new Label("rows"));
            pane.setPageFactory(request -> CompletableFuture.completedFuture(new Result<>(List.of("a"), 30)));
            pane.getModel().next();
            dropped.add(new WeakReference<>(pane));
        });
        flush();
        for (int i = 0; i < 50 && dropped.get(0).get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(dropped.get(0).get(), "nothing has to be released");
    }

    // ==================== FXML ====================

    @Test
    public void thePaneAndItsPartsAreConfiguredInFxml() {
        String fxml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <?import io.github.leewyatt.rxcontrols.RXPagedPane?>
                <?import javafx.scene.control.Button?>
                <?import javafx.scene.control.TableView?>
                <RXPagedPane fx:id="orders" paginationSide="TOP" xmlns:fx="http://javafx.com/fxml">
                    <TableView fx:id="table" items="$orders.items"/>
                    <paginationLeading><Button fx:id="refresh" text="Refresh"/></paginationLeading>
                    <paginationTrailing><Button fx:id="export" text="Export"/></paginationTrailing>
                    <pagination displayMode="COMPACT" totalVisible="true"/>
                    <statePane loadingText="Loading orders"/>
                    <model pageSize="25"/>
                </RXPagedPane>
                """;
        onFx(() -> {
            FXMLLoader loader = new FXMLLoader();
            RXPagedPane<?> pane = loader.load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
            TableView<?> table = (TableView<?>) loader.getNamespace().get("table");
            assertSame(table, pane.getContent(), "the default property is the content");
            assertSame(pane.getItems(), table.getItems(), "the table shows the pane's rows");
            assertEquals(PaginationSide.TOP, pane.getPaginationSide());
            assertSame(loader.getNamespace().get("refresh"), pane.getPaginationLeading());
            assertSame(loader.getNamespace().get("export"), pane.getPaginationTrailing());
            assertEquals(DisplayMode.COMPACT, pane.getPagination().getDisplayMode());
            assertTrue(pane.getPagination().isTotalVisible());
            assertEquals("Loading orders", pane.getStatePane().getLoadingText());
            assertEquals(25, pane.getModel().getPageSize());
            return null;
        });
    }

    // ==================== Helpers ====================

    private record Call(Request request, CompletableFuture<Result<String>> future) {
    }

    /** A future that refuses to be cancelled, like a request that is already on the wire. */
    private static final class Stubborn<V> extends CompletableFuture<V> {
        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            return false;
        }
    }

    /** A page source that records its calls and answers when told to, from another thread. */
    private static final class Source implements Function<Request, CompletionStage<Result<String>>> {
        final List<Call> calls = new CopyOnWriteArrayList<>();
        volatile boolean refusesCancel;

        @Override
        public CompletionStage<Result<String>> apply(Request request) {
            Call call = new Call(request, refusesCancel ? new Stubborn<>() : new CompletableFuture<>());
            calls.add(call);
            return call.future();
        }

        Call last() {
            return calls.get(calls.size() - 1);
        }

        List<Request> requests() {
            return calls.stream().map(Call::request).toList();
        }

        void answer(Call call, int totalItems, String... rows) {
            inBackground(() -> call.future().complete(new Result<>(List.of(rows), totalItems)));
            flush();
        }

        void fail(Call call, Throwable failure) {
            inBackground(() -> call.future().completeExceptionally(failure));
            flush();
        }
    }

    /** A pane on the first page of a source that has not answered yet. */
    private static RXPagedPane<String> paneWith(Source source) {
        RXPagedPane<String> pane = onFx(() -> {
            RXPagedPane<String> created = new RXPagedPane<>();
            created.setPageFactory(source);
            return created;
        });
        flush();
        return pane;
    }

    private static String rows(RXPagedPane<String> pane) {
        return onFx(() -> String.join(",", pane.getItems()));
    }

    private static State state(RXPagedPane<String> pane) {
        return onFx(pane.getStatePane()::getState);
    }

    private static void inBackground(Runnable action) {
        Thread thread = new Thread(action, "page-source");
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError(ex);
        }
    }

    /** Lets the answers that hop to the FX thread arrive. */
    private static void flush() {
        for (int hop = 0; hop < 4; hop++) {
            onFx(() -> { });
        }
    }

    private static void onFx(Runnable action) {
        onFx(() -> {
            action.run();
            return null;
        });
    }

    private static <V> V onFx(Callable<V> task) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<V> result = new AtomicReference<>();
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
}
