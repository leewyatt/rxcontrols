package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPaginationModel.Snapshot;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubject;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;

/**
 * Loads the page that a {@link RXPaginationModel} asks for from a remote source, and publishes
 * the rows, the loading state and the last error as JavaFX properties.
 *
 * <p>The loader watches the model: when the page or the page size changes it asks the page
 * factory for that page, and when the answer arrives it writes the total into the model and
 * shows the rows in {@link #getItems()}. A request that a newer one has replaced is cancelled
 * and its answer is never shown, whatever order the answers arrive in. Every bar that shows
 * the model pages the same table, and one loader serves them all. The loader follows the model
 * it was created with, not a bar: a bar given another model no longer pages this loader's
 * rows.</p>
 *
 * <pre>{@code
 * RXPaginationModel model = new RXPaginationModel();
 * RXPagination top = new RXPagination(model);
 * RXPagination bottom = new RXPagination(model);
 *
 * RXPageLoader<Order> loader = new RXPageLoader<>(model, request ->
 *         orderService.find(filter, request.offset(), request.pageSize())   // a CompletableFuture
 *                 .thenApply(page -> new RXPageLoader.Result<>(page.rows(), page.total())));
 * table.setItems(loader.getItems());
 * statePane.loadingProperty().bind(loader.loadingProperty());
 * loader.reload();                       // the first load
 *
 * // after the user changes the filter that the page factory reads:
 * loader.reloadFirstPage();
 * // when the view closes:
 * loader.dispose();
 * }</pre>
 *
 * <p>The loader does not load anything until {@link #reload()} is called or the page changes.
 * The page factory reads the application's own filter and sort order; after they change, call
 * {@link #reloadFirstPage()}. After deleting rows, write the new total into the model if it is
 * known: when that moves the current page the loader loads the new page by itself, and
 * otherwise call {@link #reload()}.</p>
 *
 * <p>Cancelling the stage that the page factory returned ends the load without an error: the
 * rows stay as they are, even if the model has moved to another page, and
 * {@link #loadedRequestProperty() loadedRequest} still names the page they belong to. To report
 * a failure, complete the stage exceptionally.</p>
 *
 * <p>A loader stays registered with its model until {@link #dispose()} is called. Use it on
 * the JavaFX Application Thread; the page factory is called there too, and the work it starts
 * belongs in the returned stage.</p>
 *
 * @param <T> the row type
 */
public class RXPageLoader<T> {

    /**
     * One page that the loader asks the page factory for.
     *
     * @param pageIndex the zero-based page
     * @param pageSize  the number of items per page
     */
    public record Request(int pageIndex, int pageSize) {

        /**
         * Returns the zero-based position of the first item of this page in the whole result.
         *
         * @return {@code pageIndex * pageSize}, as a {@code long} so that it cannot overflow
         */
        public long offset() {
            return (long) pageIndex * pageSize;
        }
    }

    /**
     * One page as the source returns it.
     *
     * @param items      the rows of the page
     * @param totalItems the number of items in the whole result, as the source counted them
     *                   for this request
     * @param <T>        the row type
     */
    public record Result<T>(List<T> items, int totalItems) {

        /**
         * Creates a result.
         *
         * @throws NullPointerException     if {@code items} is {@code null}
         * @throws IllegalArgumentException if {@code totalItems} is negative
         */
        public Result {
            Objects.requireNonNull(items, "items");
            if (totalItems < 0) {
                throw new IllegalArgumentException("totalItems cannot be negative: " + totalItems);
            }
        }
    }

    /** What is loaded. The reload count makes a reload differ from the query before it. */
    private record Query(Request request, long reloadCount) {
    }

    private final RXPaginationModel model;
    private final ObservableList<T> items = FXCollections.observableArrayList();
    private final RXSubject<Long> reloads = RXStreams.subject();
    private final RXSubscription subscription;
    private long reloadCount;
    /** The request of the task that was started last: the only task whose result is delivered. */
    private Request requested;

    // ==================== Constructors ====================

    /**
     * Creates a loader that sends a request as soon as the page changes.
     *
     * @param model       the paging state that decides what is loaded
     * @param pageFactory starts loading a page and returns a stage that completes with it;
     *                    called on the JavaFX Application Thread
     * @throws NullPointerException if {@code model} or {@code pageFactory} is {@code null}
     */
    public RXPageLoader(RXPaginationModel model,
            Function<? super Request, ? extends CompletionStage<Result<T>>> pageFactory) {
        this(model, pageFactory, Duration.ZERO);
    }

    /**
     * Creates a loader that waits until the page has stayed the same for the given time before it
     * sends a request, for example while the user steps through pages with the keyboard. A request
     * that is in flight is cancelled at once when the page changes, not when the wait ends.
     *
     * @param model        the paging state that decides what is loaded
     * @param pageFactory  starts loading a page and returns a stage that completes with it;
     *                     called on the JavaFX Application Thread
     * @param requestDelay how long the page has to stay the same before a request is sent;
     *                     zero sends it at once
     * @throws NullPointerException     if an argument is {@code null}
     * @throws IllegalArgumentException if {@code requestDelay} is negative or not finite
     */
    public RXPageLoader(RXPaginationModel model,
            Function<? super Request, ? extends CompletionStage<Result<T>>> pageFactory,
            Duration requestDelay) {
        this.model = Objects.requireNonNull(model, "model");
        Objects.requireNonNull(pageFactory, "pageFactory");
        Objects.requireNonNull(requestDelay, "requestDelay");
        // The snapshot changes once per operation, after all values are final: a new page size
        // that also moves the page gives one query, not two. The query at construction is only the
        // baseline that the first change is compared with, so a total written before the first
        // reload loads nothing; the identity check drops that one object, not later equal queries.
        Query initial = new Query(currentRequest(), reloadCount);
        RXObservableStream<Query> queries = RXStreams.<Object>merge(
                        RXStreams.values(model.snapshotProperty()),
                        reloads)
                .map(trigger -> new Query(currentRequest(), reloadCount))
                .startWith(initial)
                .distinctUntilChanged()
                .filter(query -> query != initial);
        subscription = queries
                .switchMapAsync(requestDelay, query -> start(pageFactory, query.request()), this::setBusy)
                .subscribe(this::show, error::set);
    }

    private Request currentRequest() {
        Snapshot snapshot = model.getSnapshot();
        return new Request(snapshot.currentPageIndex(), snapshot.pageSize());
    }

    private CompletableFuture<Result<T>> start(
            Function<? super Request, ? extends CompletionStage<Result<T>>> pageFactory, Request request) {
        requested = request;
        CompletionStage<Result<T>> stage = Objects.requireNonNull(
                pageFactory.apply(request), "the page factory returned null");
        CompletableFuture<Result<T>> source = stage.toCompletableFuture();
        // The task is a future of the loader's own, not one chained to the application's stage:
        // some stages run a chained function even after the future it returned was cancelled.
        CompletableFuture<Result<T>> task = new CompletableFuture<>();
        source.whenComplete((result, error) -> {
            if (error != null) {
                task.completeExceptionally(error);
            } else {
                Platform.runLater(() -> accept(task, result));
            }
        });
        // The task is what gets cancelled; pass that on to the application's own future.
        task.whenComplete((result, error) -> {
            if (task.isCancelled()) {
                source.cancel(true);
            }
        });
        return task;
    }

    /**
     * Writes the total of an answer before its task completes. If the total moves the page, the
     * query for the new page replaces the task while it still counts as running: loading stays
     * true, and these rows, now obsolete, are never delivered.
     */
    private void accept(CompletableFuture<Result<T>> task, Result<T> result) {
        if (task.isDone()) {
            // Cancelled: a newer request replaced it, or the loader was disposed.
            return;
        }
        if (result == null) {
            task.completeExceptionally(new NullPointerException("the page stage completed with null"));
            return;
        }
        if (!model.totalItemsProperty().isBound()) {
            model.setTotalItems(result.totalItems());
        }
        task.complete(result);
    }

    private void setBusy(boolean busy) {
        if (busy) {
            error.set(null);
        }
        loading.set(busy);
    }

    private void show(Result<T> result) {
        // A listener on the items may move the page and start the next request.
        Request request = requested;
        items.setAll(result.items());
        loadedRequest.set(request);
    }

    // ==================== Items ====================

    /**
     * Returns the rows of the page that was shown last. Each page that arrives replaces the
     * contents with {@code setAll}; the rows stay while the next page loads or after it fails.
     *
     * @return the list to show, for example as the items of a table
     */
    public final ObservableList<T> getItems() {
        return items;
    }

    // ==================== Loading ====================

    private final ReadOnlyBooleanWrapper loading = new ReadOnlyBooleanWrapper(this, "loading");

    /**
     * Whether a request is waiting out the request delay or in flight. It becomes {@code true}
     * as soon as the page changes and {@code false} once no request is left, just before the
     * last result is shown or its error is set.
     *
     * <p>An answer whose total leaves the current page beyond the last page, for example after
     * rows were deleted on the server, is part of the same load: {@code loading} stays
     * {@code true} until the page it moves to has arrived.</p>
     *
     * @return the loading property
     */
    public final ReadOnlyBooleanProperty loadingProperty() {
        return loading.getReadOnlyProperty();
    }

    /**
     * Returns whether a request is waiting or in flight.
     *
     * @return {@code true} while loading
     */
    public final boolean isLoading() {
        return loading.get();
    }

    // ==================== Error ====================

    private final ReadOnlyObjectWrapper<Throwable> error = new ReadOnlyObjectWrapper<>(this, "error");

    /**
     * The failure of the last request, or {@code null}. It is set when the request that was
     * sent last fails, and cleared when the next load starts. A failure keeps the current page
     * and the rows that were shown; {@link #reload()} tries the page again.
     *
     * @return the error property
     */
    public final ReadOnlyObjectProperty<Throwable> errorProperty() {
        return error.getReadOnlyProperty();
    }

    /**
     * Returns the failure of the last request.
     *
     * @return the error, or {@code null}
     */
    public final Throwable getError() {
        return error.get();
    }

    // ==================== Loaded request ====================

    private final ReadOnlyObjectWrapper<Request> loadedRequest = new ReadOnlyObjectWrapper<>(this, "loadedRequest");

    /**
     * The request whose rows {@link #getItems()} holds, or {@code null} before the first page is
     * shown. While a page loads it still names the page that is shown, which can differ from the
     * model's current page.
     *
     * @return the loaded request property
     */
    public final ReadOnlyObjectProperty<Request> loadedRequestProperty() {
        return loadedRequest.getReadOnlyProperty();
    }

    /**
     * Returns the request whose rows are shown.
     *
     * @return the loaded request, or {@code null}
     */
    public final Request getLoadedRequest() {
        return loadedRequest.get();
    }

    // ==================== Actions ====================

    /**
     * Loads the current page again, even if it is already shown or loading: the first load, a
     * refresh after an edit, or a retry after an error.
     */
    public void reload() {
        reloadCount++;
        reloads.emit(reloadCount);
    }

    /**
     * Goes to the first page and loads it, with one request. Call it after the filter or sort
     * order that the page factory reads has changed.
     */
    public void reloadFirstPage() {
        reloadCount++;
        // A page change already loads with the new count, and the signal below then repeats the
        // same query, which is dropped. On the first page the signal is the only trigger.
        model.setCurrentPageIndex(0);
        reloads.emit(reloadCount);
    }

    /**
     * Stops loading and releases the model. The request in flight is cancelled, and an answer
     * that arrives later changes nothing; {@link #isLoading()} becomes {@code false}. Later page
     * changes and reloads do nothing.
     */
    public void dispose() {
        subscription.unsubscribe();
    }
}
