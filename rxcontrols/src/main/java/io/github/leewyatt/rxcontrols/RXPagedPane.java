package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.transition.ContentBias;
import io.github.leewyatt.rxcontrols.skins.RXPagedPaneSkin;
import javafx.beans.DefaultProperty;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.EnumConverter;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;

/**
 * Shows one page of a remote result at a time, with a pagination row above or below the
 * content. The application gives the node that shows the rows and a function that loads a page.
 * The pane loads the first page, follows the bar, covers the content while a page loads,
 * and shows an empty or an error view in its place.
 *
 * <pre>{@code
 * RXPagedPane<Order> paged = new RXPagedPane<>();
 * TableView<Order> table = new TableView<>(paged.getItems());
 * paged.setContent(table);
 * Button refresh = new Button("Refresh");
 * refresh.setOnAction(event -> paged.reload());
 * paged.setPaginationLeading(refresh);
 * paged.setPageFactory(request ->
 *         orderService.find(filter, request.offset(), request.pageSize())   // a CompletableFuture
 *                 .thenApply(page -> new RXPageLoader.Result<>(page.rows(), page.total())));
 *
 * // after the user changes the filter that the page factory reads:
 * paged.reloadFirstPage();
 * }</pre>
 *
 * <p><b>Parts.</b> The pane is made of a {@link RXPaginationModel}, a {@link RXPagination},
 * a {@link RXStatePane} and a {@link RXPageLoader} that it creates and wires. The model,
 * the bar and the state pane are handed out to be configured: {@link #getModel()},
 * {@link #getPagination()}, {@link #getStatePane()}. The model cannot be replaced, and it
 * belongs to this pane; a second bar, for example above the content, is
 * {@code new RXPagination(paged.getModel())}, and it should live and go with the pane. A
 * view that has to show a model of the application's own is built from the parts
 * instead.</p>
 *
 * <p><b>Pagination row.</b> The row sits below the content by default. Move it with
 * {@link #paginationSideProperty() paginationSide}. The optional
 * {@link #paginationLeadingProperty() leading} and {@link #paginationTrailingProperty() trailing}
 * nodes sit at opposite ends of the row, mirrored in right-to-left layouts. They stay
 * available while the content loads. The row centers its parts vertically and keeps them
 * on one line. The row reserves the preferred height of each slot with
 * {@link Orientation#VERTICAL vertical content bias}. This keeps a vertical
 * {@code FlowPane} from adding columns as the pane gets shorter. Missing or unmanaged
 * parts take no space. If none are managed the entire row collapses. For narrow views,
 * choose a compact {@link RXPagination.DisplayMode}.</p>
 *
 * <p><b>Loading.</b> Setting the {@link #pageFactoryProperty() page factory} loads the
 * current page, so configure the model first: its page size, and its total and page when a
 * view returns to where the user left it. Another page factory is another source and loads
 * the first page; a page factory that reads the application's filter and sort order stays
 * the same, and {@link #reloadFirstPage()} is called after they change. Nothing has to be
 * released when the pane is dropped, and the pane does not reload when it is shown again:
 * call {@link #reload()} where that is wanted.</p>
 *
 * <p><b>What is shown.</b> The view changes when a load ends, not when it starts: while a
 * page loads, the loading overlay of the state pane covers the view that is there, and the
 * bar stays usable.</p>
 * <ul>
 *   <li>A page with rows shows the content.</li>
 *   <li>A page without rows shows the empty view. Before the first page has arrived the
 *       content is shown, with no rows.</li>
 *   <li>A request that fails shows the error view; its retry button loads the current page
 *       again. The rows of the page before stay in {@link #getItems()}.</li>
 *   <li>A stage that the application cancels counts as a failure, with the
 *       {@link CancellationException} as the {@link #errorProperty() error}. A
 *       {@link RXPageLoader} used on its own ends such a load without an error.</li>
 * </ul>
 * <p>So with a page factory set, once a load has ended, {@link #getItems()} holds the rows of
 * the current page when {@link #isLoading()} is {@code false} and {@link #getError()} is
 * {@code null}. A button that acts on the rows checks both. This does not
 * hold yet inside the pane's notifications: {@code loading} becomes {@code false} before the
 * rows or the error arrive. To act on the rows of each page that arrives, listen to
 * {@link #loadedRequestProperty() loadedRequest} with an invalidation listener that reads
 * the value; to act on a failure, listen to {@link #errorProperty() error}.</p>
 *
 * <p><b>Tables.</b> A {@code TableView} sorts the list it shows, which here is one page.
 * To sort the whole result, give the table a sort policy that stores the sort order for
 * the page factory and calls {@link #reloadFirstPage()}, or make the columns not
 * sortable.</p>
 *
 * <p><b>CSS.</b> The root {@code .rx-paged-pane} contains {@code .rx-state-pane} and
 * {@code .pagination-row}. The row has the {@code :top} or {@code :bottom} pseudo-class.
 * Its padding separates it from the content. Its spacing separates the
 * {@code .leading-slot}, {@code .pagination-wrapper} (containing {@code .rx-pagination})
 * and {@code .trailing-slot}.</p>
 *
 * <p>Use the pane on the JavaFX Application Thread; the page factory is called there too,
 * and the work it starts belongs in the returned stage.</p>
 *
 * @param <T> the row type
 */
@DefaultProperty("content")
public class RXPagedPane<T> extends Control {

    /** The side of the content on which the pagination row appears. */
    public enum PaginationSide {
        /** Above the content. */
        TOP,
        /** Below the content. */
        BOTTOM
    }

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-paged-pane";

    /** The initial side of the pagination row, also used when the side is null. */
    public static final PaginationSide DEFAULT_PAGINATION_SIDE = PaginationSide.BOTTOM;

    /**
     * The initial {@link #paginationHalignmentProperty() paginationHalignment}, and the value
     * that stands in for {@code null}.
     */
    public static final HPos DEFAULT_PAGINATION_HALIGNMENT = HPos.RIGHT;

    // ==================== Parts ====================

    private final RXPaginationModel model = new RXPaginationModel();
    private final RXPageLoader<T> loader = new RXPageLoader<>(model, this::loadPage);
    private final RXPagination pagination = new RXPagination(model);
    private final RXStatePane statePane = new RXStatePane();
    /** The view of the state pane; it changes only when a load ends with a page or a failure. */
    private final ObjectProperty<RXStatePane.State> view = new SimpleObjectProperty<>(RXStatePane.State.CONTENT);
    /** The page factory that was acted on last, to tell a new one from a binding that gave the same again. */
    private Function<? super Request, ? extends CompletionStage<Result<T>>> actedPageFactory;

    // ==================== Constructors ====================

    /**
     * Creates a pane with no content and no page factory. It loads nothing until a page
     * factory is set.
     */
    public RXPagedPane() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.NODE);
        // A pure container is not a Tab stop (Control defaults to true).
        setFocusTraversable(false);

        // Bound, so that giving the bar another model fails at once; it would otherwise page
        // a model that the loader does not watch.
        pagination.modelProperty().bind(new SimpleObjectProperty<>(model));

        // Without a page factory the loader still runs a load that ends with nothing, one
        // turn of the event loop later; the pane is not loading then. The page factory is read
        // here, not through a binding of its own: removing it starts that load from the
        // property's invalidated(), before such a binding would hear of the change.
        loading.bind(Bindings.createBooleanBinding(() -> loader.isLoading() && getPageFactory() != null,
                loader.loadingProperty(), pageFactory));
        error.bind(Bindings.createObjectBinding(() -> {
            Throwable failure = loader.getError();
            return failure instanceof CancelledRequest ? failure.getCause() : failure;
        }, loader.errorProperty()));
        loadedRequest.bind(loader.loadedRequestProperty());

        statePane.contentProperty().bind(content);
        statePane.loadingProperty().bind(loading);
        statePane.stateProperty().bind(view);
        statePane.setOnRetry(event -> reload());

        loader.errorProperty().addListener((observable, was, is) -> {
            if (is != null) {
                view.set(RXStatePane.State.ERROR);
            }
        });
        // The value is read so that the next page notifies too: a property that was
        // invalidated and never read does not notify again. A change listener would miss a
        // reload of the same page, whose request equals the one before it.
        loader.loadedRequestProperty().addListener(observable -> {
            loader.getLoadedRequest();
            view.set(loader.getItems().isEmpty() ? RXStatePane.State.EMPTY : RXStatePane.State.CONTENT);
        });
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXPagedPaneSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Combines the current view's bias with that of the managed nodes in the pagination
     * row. Horizontal bias takes precedence so wrapping content is measured at its given width.</p>
     */
    @Override
    public Orientation getContentBias() {
        Orientation slots = ContentBias.merge(managedBias(getPaginationLeading()),
                managedBias(getPaginationTrailing()));
        return ContentBias.merge(statePane.getContentBias(), slots);
    }

    private static Orientation managedBias(Node node) {
        return node != null && node.isManaged() ? node.getContentBias() : null;
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content");

    /**
     * The node that shows the rows of the current page, for example a table whose items are
     * {@link #getItems()}. The pane does not give it the rows; the application does, as in
     * {@code new TableView<>(paged.getItems())}. It is the content of the
     * {@link #getStatePane() state pane}.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the node that shows the rows.
     *
     * @return the content, or {@code null}
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the node that shows the rows.
     *
     * @param value the content, or {@code null}
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Page factory ====================

    private final ObjectProperty<Function<? super Request, ? extends CompletionStage<Result<T>>>> pageFactory =
            new SimpleObjectProperty<>(this, "pageFactory") {
                @Override
                protected void invalidated() {
                    Function<? super Request, ? extends CompletionStage<Result<T>>> value = get();
                    Function<? super Request, ? extends CompletionStage<Result<T>>> acted = actedPageFactory;
                    if (value == acted) {
                        return;
                    }
                    actedPageFactory = value;
                    if (value != null && acted != null) {
                        loader.reloadFirstPage();
                    } else {
                        // The first source loads the page the model is on. Without a source
                        // this ends the request in flight.
                        loader.reload();
                    }
                }
            };

    /**
     * Starts loading a page and returns a stage that completes with it; called on the JavaFX
     * Application Thread.
     *
     * <p>Setting the first page factory loads the page the model is on. Setting another
     * function goes to the first page and loads it; setting the same function again does
     * nothing. A lambda or method reference evaluated again may give the same function (one
     * that captures nothing usually does), so to load again call {@link #reload()} or
     * {@link #reloadFirstPage()}. With {@code null} the request in flight is cancelled and
     * nothing is loaded: the rows stay as they are, and changing the page loads nothing.</p>
     *
     * @return the page factory property
     */
    public final ObjectProperty<Function<? super Request, ? extends CompletionStage<Result<T>>>> pageFactoryProperty() {
        return pageFactory;
    }

    /**
     * Returns the function that loads a page.
     *
     * @return the page factory, or {@code null}
     */
    public final Function<? super Request, ? extends CompletionStage<Result<T>>> getPageFactory() {
        return pageFactory.get();
    }

    /**
     * Sets the function that loads a page.
     *
     * @param value the page factory, or {@code null} to load nothing
     */
    public final void setPageFactory(Function<? super Request, ? extends CompletionStage<Result<T>>> value) {
        pageFactory.set(value);
    }

    // ==================== Pagination side ====================

    private final ObjectProperty<PaginationSide> paginationSide =
            new StyleableObjectProperty<>(DEFAULT_PAGINATION_SIDE) {
                @Override
                public CssMetaData<? extends Styleable, PaginationSide> getCssMetaData() {
                    return StyleableProperties.PAGINATION_SIDE;
                }

                @Override
                public Object getBean() {
                    return RXPagedPane.this;
                }

                @Override
                public String getName() {
                    return "paginationSide";
                }
            };

    /**
     * Where the pagination row appears relative to the content. The initial value is
     * {@link #DEFAULT_PAGINATION_SIDE}. A null value displays the row on that side.
     * Settable in CSS as {@code -rx-pagination-side} ({@code top} or {@code bottom}).
     *
     * @return the pagination side property
     */
    public final ObjectProperty<PaginationSide> paginationSideProperty() {
        return paginationSide;
    }

    /**
     * Returns the configured side of the pagination row.
     *
     * @return the side, or {@code null}
     */
    public final PaginationSide getPaginationSide() {
        return paginationSide.get();
    }

    /**
     * Sets the side of the pagination row.
     *
     * @param value the side, or {@code null} for the default
     */
    public final void setPaginationSide(PaginationSide value) {
        paginationSide.set(value);
    }

    // ==================== Pagination halignment ====================

    private final ObjectProperty<HPos> paginationHalignment =
            new StyleableObjectProperty<>(DEFAULT_PAGINATION_HALIGNMENT) {
                @Override
                public CssMetaData<? extends Styleable, HPos> getCssMetaData() {
                    return StyleableProperties.PAGINATION_HALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXPagedPane.this;
                }

                @Override
                public String getName() {
                    return "paginationHalignment";
                }
            };

    /**
     * Aligns the pagination bar in the space remaining between the leading and trailing
     * nodes. The bar keeps its preferred width when it fits. The initial value is
     * {@link #DEFAULT_PAGINATION_HALIGNMENT}, also used for {@code null}.
     * Settable in CSS as {@code -rx-pagination-halignment}.
     *
     * @return the pagination halignment property
     */
    public final ObjectProperty<HPos> paginationHalignmentProperty() {
        return paginationHalignment;
    }

    /**
     * Returns the horizontal alignment of the pagination bar within the row.
     *
     * @return the horizontal position, or {@code null}
     */
    public final HPos getPaginationHalignment() {
        return paginationHalignment.get();
    }

    /**
     * Sets the horizontal alignment of the pagination bar within the row.
     *
     * @param value the horizontal position, or {@code null} for the default
     */
    public final void setPaginationHalignment(HPos value) {
        paginationHalignment.set(value);
    }

    // ==================== Pagination leading ====================

    private final ObjectProperty<Node> paginationLeading = new SimpleObjectProperty<>(this, "paginationLeading");

    /**
     * The node at the start of the pagination row, on the left in a left-to-right layout.
     * Use an {@code HBox} for several actions. Initially {@code null}.
     *
     * @return the leading node property
     */
    public final ObjectProperty<Node> paginationLeadingProperty() {
        return paginationLeading;
    }

    /**
     * Returns the node at the start of the pagination row.
     *
     * @return the leading node, or {@code null}
     */
    public final Node getPaginationLeading() {
        return paginationLeading.get();
    }

    /**
     * Sets the node at the start of the pagination row.
     *
     * @param value the leading node, or {@code null} to clear the slot
     */
    public final void setPaginationLeading(Node value) {
        paginationLeading.set(value);
    }

    // ==================== Pagination trailing ====================

    private final ObjectProperty<Node> paginationTrailing = new SimpleObjectProperty<>(this, "paginationTrailing");

    /**
     * The node at the end of the pagination row, on the right in a left-to-right layout.
     * Use an {@code HBox} for several actions. Initially {@code null}.
     *
     * @return the trailing node property
     */
    public final ObjectProperty<Node> paginationTrailingProperty() {
        return paginationTrailing;
    }

    /**
     * Returns the node at the end of the pagination row.
     *
     * @return the trailing node, or {@code null}
     */
    public final Node getPaginationTrailing() {
        return paginationTrailing.get();
    }

    /**
     * Sets the node at the end of the pagination row.
     *
     * @param value the trailing node, or {@code null} to clear the slot
     */
    public final void setPaginationTrailing(Node value) {
        paginationTrailing.set(value);
    }

    // ==================== Parts handed out ====================

    /**
     * Returns the paging state of this pane: the page size, the total and the current page.
     * It is the same object for the life of the pane.
     *
     * @return the model
     */
    public final RXPaginationModel getModel() {
        return model;
    }

    /**
     * Returns the pagination bar, to set its display mode, parts and texts.
     * Its {@code model} property is bound to {@link #getModel()}: setting it throws.
     *
     * @return the pagination bar
     */
    public final RXPagination getPagination() {
        return pagination;
    }

    /**
     * Returns the state pane that holds the content, to set its empty and error views and how
     * loading is shown. The pane binds its {@code content}, {@code loading} and {@code state}
     * properties: setting them throws. Its {@code onRetry} handler calls {@link #reload()};
     * the application may replace it, or set it to {@code null} to show no retry button.
     *
     * @return the state pane
     */
    public final RXStatePane getStatePane() {
        return statePane;
    }

    /**
     * Returns the rows of the page that arrived last, to give to the content, for example as
     * the items of a table. It is the same list for the life of the pane; each page that
     * arrives replaces its contents. The rows stay while the next page loads and after it
     * fails.
     *
     * @return the rows
     */
    public final ObservableList<T> getItems() {
        return loader.getItems();
    }

    // ==================== Loading ====================

    private final ReadOnlyBooleanWrapper loading = new ReadOnlyBooleanWrapper(this, "loading");

    /**
     * Whether a page is being loaded. It becomes {@code true} as soon as the page changes and
     * {@code false} once no request is left, just before the rows are shown or the error is
     * set. It is {@code false} while there is no page factory.
     *
     * @return the loading property
     */
    public final ReadOnlyBooleanProperty loadingProperty() {
        return loading.getReadOnlyProperty();
    }

    /**
     * Returns whether a page is being loaded.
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
     * sent last fails, and cleared when the next load starts. When the application cancelled
     * the stage, it is the {@link CancellationException}.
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
     * The request whose rows {@link #getItems()} holds, or {@code null} before the first page
     * has arrived. While a page loads and after it fails, it still names the page of the rows,
     * which can differ from the model's current page.
     *
     * <p>Each page that arrives sets it, after its rows are in {@link #getItems()}. A reload
     * of the same page sets an equal request, which a change listener does not hear; an
     * invalidation listener that reads the value hears every page.</p>
     *
     * @return the loaded request property
     */
    public final ReadOnlyObjectProperty<Request> loadedRequestProperty() {
        return loadedRequest.getReadOnlyProperty();
    }

    /**
     * Returns the request whose rows {@link #getItems()} holds.
     *
     * @return the loaded request, or {@code null}
     */
    public final Request getLoadedRequest() {
        return loadedRequest.get();
    }

    // ==================== Actions ====================

    /**
     * Loads the current page again, even if it is already shown or loading: a refresh after an
     * edit, or a retry after an error.
     */
    public void reload() {
        loader.reload();
    }

    /**
     * Goes to the first page and loads it, with one request. Call it after the filter or sort
     * order that the page factory reads has changed.
     */
    public void reloadFirstPage() {
        loader.reloadFirstPage();
    }

    // ==================== Requests ====================

    /** Carries a cancellation to the loader as a failure; the loader ends a cancelled request with nothing. */
    private static final class CancelledRequest extends RuntimeException {

        CancelledRequest(Throwable cancellation) {
            super(cancellation);
        }
    }

    /**
     * The page factory of the loader. It hands the loader a future of the pane's own, so that
     * a stage the application cancelled can be told from a request the loader replaced: the
     * loader cancels the pane's future, the application its own stage.
     */
    private CompletionStage<Result<T>> loadPage(Request request) {
        Function<? super Request, ? extends CompletionStage<Result<T>>> factory = getPageFactory();
        if (factory == null) {
            // No source: the loader ends this load with no rows, no total and no error.
            CompletableFuture<Result<T>> nothing = new CompletableFuture<>();
            nothing.cancel(false);
            return nothing;
        }
        CompletableFuture<Result<T>> source = Objects.requireNonNull(
                factory.apply(request), "the page factory returned null").toCompletableFuture();
        CompletableFuture<Result<T>> task = new CompletableFuture<>();
        source.whenComplete((result, failure) -> {
            if (failure == null) {
                task.complete(result);
            } else {
                Throwable cause = unwrap(failure);
                task.completeExceptionally(cause instanceof CancellationException
                        ? new CancelledRequest(cause) : failure);
            }
        });
        // The loader cancelled the task because a newer request replaced it; pass that on.
        task.whenComplete((result, failure) -> {
            if (task.isCancelled()) {
                source.cancel(true);
            }
        });
        return task;
    }

    /** A stage derived from a cancelled one fails with the cancellation wrapped. */
    private static Throwable unwrap(Throwable failure) {
        Throwable current = failure;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    // ==================== CSS metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXPagedPane<?>, PaginationSide> PAGINATION_SIDE =
                new CssMetaData<>("-rx-pagination-side",
                        new EnumConverter<>(PaginationSide.class), DEFAULT_PAGINATION_SIDE) {
                    @Override
                    public boolean isSettable(RXPagedPane<?> pane) {
                        return pane.paginationSide == null || !pane.paginationSide.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<PaginationSide> getStyleableProperty(RXPagedPane<?> pane) {
                        return (StyleableProperty<PaginationSide>) pane.paginationSideProperty();
                    }
                };

        private static final CssMetaData<RXPagedPane<?>, HPos> PAGINATION_HALIGNMENT =
                new CssMetaData<>("-rx-pagination-halignment",
                        new EnumConverter<>(HPos.class), DEFAULT_PAGINATION_HALIGNMENT) {
                    @Override
                    public boolean isSettable(RXPagedPane<?> pane) {
                        return !pane.paginationHalignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<HPos> getStyleableProperty(RXPagedPane<?> pane) {
                        return (StyleableProperty<HPos>) pane.paginationHalignmentProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(PAGINATION_SIDE);
            styleables.add(PAGINATION_HALIGNMENT);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata of this class: the inherited {@link Control} metadata plus the
     * pane's own properties.
     *
     * @return the CSS metadata list
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /** {@inheritDoc} */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
