package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXSearchEvent;
import io.github.leewyatt.rxcontrols.internal.SearchFieldAccess;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows;
import io.github.leewyatt.rxcontrols.skins.RXSearchFieldSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.control.Skin;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Search field with recent searches and asynchronous suggestions. As the user
 * types, a popup under the field lists the matching recent searches first and then
 * the suggestions the application returns, in one scrollable list: the recent
 * searches scroll away with the suggestions, and suggestions are never cut off,
 * even tens of thousands of them. Focus stays in the field while the popup is open.
 *
 * <p>Use this field for a popup of suggestions under the field, or when the user
 * picks an application object from them. Use {@link RXFilterField} when the
 * results are on the page and must stay visible while the user types, or when
 * Enter should behave as in a plain text field.
 *
 * <p>A search over plain strings:
 * <pre>{@code
 * RXSearchField<String> search = new RXSearchField<>();
 * search.setPromptText("Search documents");
 * search.setOnSubmitted(event -> runSearch(event.getQuery()));
 * // optional: query suggestions from a service
 * search.setSuggestionFactory(query -> wordService.suggest(query));
 * }</pre>
 *
 * <p>A book search, where a chosen book opens it and a typed query searches for
 * the text:
 * <pre>{@code
 * RXSearchField<Book> search = new RXSearchField<>();
 * search.setConverter(BOOK_TITLE);   // StringConverter<Book>, only toString is used
 * search.setSuggestionFactory(query ->
 *         CompletableFuture.supplyAsync(() -> catalog.search(query), executor));
 * search.setSuggestionCellFactory(view -> new BookCell());
 * search.setOnSubmitted(event -> {
 *     Book book = event.getItem();
 *     if (book != null) {
 *         openBook(book);
 *     } else {
 *         showResults(event.getQuery());
 *     }
 * });
 * }</pre>
 *
 * <h2>Submitting</h2>
 * Enter on the typed text, a click on a row, and Enter on a highlighted row each
 * fire exactly one {@link RXSearchEvent#SUBMITTED} event, the last thing the
 * submission does: the popup has closed, a chosen row's text is in the field and
 * the query has been recorded. A chosen suggestion is handed over as
 * {@link RXSearchEvent#getItem()}, and its {@link #converterProperty() converter}
 * text is the query. While the text is not blank, Enter is consumed, so the
 * inherited {@code onAction} handler does not run for it; handle
 * {@link #onSubmittedProperty() onSubmitted} instead. On a blank field Enter is
 * left alone and reaches {@code onAction} and the default button of a dialog.
 *
 * <p>A read-only field supports copying and submitting the current query with
 * Enter. Switching to read-only restores the text from before a preview, closes
 * the popup and ends any pending request. Suggestions resume on the next search
 * after editing is enabled.
 *
 * <h2>Recent searches</h2>
 * Each submission records its query at the front of {@link #historyProperty()
 * history}; an older entry equal to it apart from case, character width and
 * surrounding white space is removed, and the list is trimmed to
 * {@link #historyCapacityProperty() historyCapacity}. An empty field shows all
 * recent searches when the user clicks into it or presses Down; a field with text
 * shows the matching ones. To keep the recent searches between runs, give the
 * field a list saved in the user's preferences:
 * <pre>{@code
 * Preferences node = Preferences.userNodeForPackage(MyApp.class);
 * search.setHistory(RXPreferences.observableList(node, "search-history"));
 * }</pre>
 * Any other observable list works as well; listen to it and save it wherever the
 * application keeps its data.
 *
 * <h2>Suggestions</h2>
 * {@link #suggestionFactoryProperty() suggestionFactory} is asked once the user has
 * stopped typing for {@link #requestDelayProperty() requestDelay}. Only the answer
 * to the latest request is shown; an answer that arrives after the user went on
 * typing, closed the popup or submitted is dropped. While a request is in flight,
 * {@link #loadingProperty() loading} is {@code true} and an indicator replaces the
 * search icon; a failed request is kept in {@link #errorProperty() error}, and the
 * popup shows a message under its rows, or {@link #errorContentProperty() errorContent}
 * in its place.
 *
 * <p>Every suggestion is a row of its own, equal ones too, and the submitted event
 * hands over the very object the user chose. The one exception is a {@code String}
 * suggestion whose text matches a recent search shown above it, apart from case,
 * character width and surrounding white space: it is left out, and choosing the
 * recent search submits its text without an item. When a newer answer arrives, a
 * highlighted suggestion stays highlighted if the answer contains an equal one
 * ({@code equals}). Two editions of a book with the same title keep the highlight
 * on the right one when {@code equals} compares the ISBN; when it compares only the
 * title, the highlight may move to the other edition. Without an {@code equals} of
 * its own, a highlighted suggestion is lost when the answer is refreshed; nothing
 * else changes.
 *
 * <h2>Keyboard</h2>
 * Interactive search requires a writable {@link #textProperty() text} property.
 * Use a bidirectional binding to keep it in sync with an application model.
 * Writing a preview, restoring the original text or accepting a row resets the
 * JavaFX undo and redo history when it changes the field's text. Opening the
 * popup alone preserves that history.
 * <ul>
 *   <li>Down opens the popup without highlighting a row, then moves the highlight
 *       down; Up moves it up. Past either end the highlight goes away. Page Down and
 *       Page Up move it by a page.</li>
 *   <li>The highlighted row's text is previewed in the field; Escape, Tab, a click
 *       outside, or moving past either end puts the typed text back.</li>
 *   <li>Shift+Delete removes the highlighted recent search.</li>
 *   <li>Escape on a closed popup first drops a request that is waiting or in flight;
 *       when there is none, it clears the field if it is
 *       {@link #clearableProperty() clearable}.</li>
 *   <li>While an input method is composing text, the arrow keys, Enter and Escape
 *       go to the input method. Suggestions resume when the text is committed.</li>
 *   <li>Keys pressed with Control, Alt or Meta are left to the field and the
 *       window, so accelerators such as Shortcut+Enter still work.</li>
 * </ul>
 *
 * @param <T> the suggestion type
 * @see RXSearchEvent
 * @see RXFilterField
 */
public class RXSearchField<T> extends RXTextField {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-search-field";

    private static final PseudoClass LOADING_PSEUDO_CLASS = PseudoClass.getPseudoClass("loading");
    private static final PseudoClass POPUP_SHOWING_PSEUDO_CLASS = PseudoClass.getPseudoClass("popup-showing");

    /** Default {@link #requestDelayProperty() request delay}: 200 milliseconds. */
    public static final Duration DEFAULT_REQUEST_DELAY = Duration.millis(200.0);

    /** Default {@link #historyCapacityProperty() history capacity}. */
    public static final int DEFAULT_HISTORY_CAPACITY = 30;

    /** Default {@link #historyRowLimitProperty() history row limit}. */
    public static final int DEFAULT_HISTORY_ROW_LIMIT = 3;

    /** Default {@link #visibleRowCountProperty() visible row count}. */
    public static final int DEFAULT_VISIBLE_ROW_COUNT = 8;

    /**
     * Default {@link #historyFilterFactoryProperty() history filter}: a recent search
     * matches when it contains the query, ignoring case, character width (full-width
     * letters match half-width ones) and surrounding white space.
     */
    public static final Function<String, Predicate<String>> DEFAULT_HISTORY_FILTER_FACTORY =
            SearchRows::containsMatcher;

    static {
        SearchFieldAccess.install(new SearchFieldAccess.Bridge() {
            @Override
            public void setPopupShowing(RXSearchField<?> field, boolean showing) {
                field.setPopupShowing(showing);
            }

            @Override
            public void setLoading(RXSearchField<?> field, boolean loading) {
                field.setLoading(loading);
            }

            @Override
            public void setError(RXSearchField<?> field, Throwable error) {
                field.setError(error);
            }
        });
    }

    // ==================== Rows ====================

    /**
     * One row of the popup's list: a recent search or a suggestion.
     *
     * @param <T> the suggestion type
     */
    public sealed interface Row<T> permits HistoryRow, SuggestionRow {
    }

    /**
     * A recent search.
     *
     * @param text the stored query
     * @param <T>  the suggestion type
     */
    public record HistoryRow<T>(String text) implements Row<T> {
    }

    /**
     * A suggestion and its index in the suggestion list it came from. Record
     * equality includes the index.
     *
     * @param item  the suggestion
     * @param index its index among the suggestions
     * @param <T>   the suggestion type
     */
    public record SuggestionRow<T>(T item, int index) implements Row<T> {
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty search field; the initial text is {@code ""}, matching
     * {@code TextField()}.
     */
    public RXSearchField() {
        this("");
    }

    /**
     * Creates a search field with initial text.
     *
     * @param text the initial text, or {@code null}
     */
    public RXSearchField(String text) {
        super(text);
        getStyleClass().add(DEFAULT_STYLE_CLASS);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXSearchFieldSkin<>(this);
    }

    // ==================== Suggestion Factory ====================

    private final ObjectProperty<Function<String, CompletionStage<List<T>>>> suggestionFactory =
            new SimpleObjectProperty<>(this, "suggestionFactory");

    /**
     * Starts loading the suggestions for a query and returns a stage that completes
     * with them. {@code null} (the default) means no suggestions: the popup shows
     * only recent searches.
     *
     * <p>The factory is called on the JavaFX Application Thread with the text
     * stripped of surrounding white space, once the user has stopped typing for
     * {@link #requestDelayProperty() requestDelay}; the stage may complete on any
     * thread. Rules for the factory:
     * <ul>
     *   <li>Return a new stage on each call. A stage replaced by a newer request is
     *       cancelled with {@code toCompletableFuture().cancel(true)} when it allows
     *       that, so a factory that caches futures per query should return a stage
     *       derived from the cached one ({@code cached.thenApply(Function.identity())});
     *       cancelling it leaves the cached future intact.</li>
     *   <li>Filter large local data on an executor of the application
     *       ({@code CompletableFuture.supplyAsync(..., executor)}) rather than on the
     *       calling thread, or typing stalls.</li>
     *   <li>A factory that throws counts as a failed request, and one that returns
     *       {@code null} as an answer without suggestions; {@code null} elements of
     *       an answer are skipped.</li>
     * </ul>
     * The answer is shown as given, in its order and without a limit. Answers to
     * replaced requests are dropped, and so is an answer that arrives after the
     * user closed the popup or submitted a search. Replacing the factory (for
     * example after switching accounts) drops the answer in flight even for the
     * same text, and asks the new factory at once while the user is searching: the
     * popup is open or an answer is still to come.
     *
     * @return the suggestion-factory property
     */
    public final ObjectProperty<Function<String, CompletionStage<List<T>>>> suggestionFactoryProperty() {
        return suggestionFactory;
    }

    /**
     * Returns the suggestion factory.
     *
     * @return the suggestion factory, or {@code null}
     */
    public final Function<String, CompletionStage<List<T>>> getSuggestionFactory() {
        return suggestionFactory.get();
    }

    /**
     * Sets the suggestion factory.
     *
     * @param value the suggestion factory, or {@code null} for no suggestions
     */
    public final void setSuggestionFactory(Function<String, CompletionStage<List<T>>> value) {
        suggestionFactory.set(value);
    }

    // ==================== Request Delay ====================

    private final ObjectProperty<Duration> requestDelay =
            new SimpleObjectProperty<>(this, "requestDelay", DEFAULT_REQUEST_DELAY);

    /**
     * How long the field waits after the last edit before it asks
     * {@link #suggestionFactoryProperty() suggestionFactory}. Recent searches are
     * matched at once, without waiting. Zero or a negative duration asks at once;
     * {@code null} or a duration that is not finite ({@link Duration#UNKNOWN},
     * {@link Duration#INDEFINITE}) uses {@link #DEFAULT_REQUEST_DELAY}.
     *
     * @return the request-delay property
     */
    public final ObjectProperty<Duration> requestDelayProperty() {
        return requestDelay;
    }

    /**
     * Returns the request delay.
     *
     * @return the request delay, or {@code null}
     */
    public final Duration getRequestDelay() {
        return requestDelay.get();
    }

    /**
     * Sets the request delay.
     *
     * @param value the request delay, or {@code null} for the default
     */
    public final void setRequestDelay(Duration value) {
        requestDelay.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter =
            new SimpleObjectProperty<>(this, "converter");

    /**
     * Converts a suggestion to its text. The same text is used everywhere a
     * suggestion appears as text: the default row, the preview while the row is
     * highlighted, the query written into the field and recorded when it is chosen,
     * and what screen readers read. Only {@code toString} is used;
     * {@code fromString} is never called. {@code null} (the default) uses the
     * suggestion's own {@code toString()}.
     *
     * @return the converter property
     */
    public final ObjectProperty<StringConverter<T>> converterProperty() {
        return converter;
    }

    /**
     * Returns the converter.
     *
     * @return the converter, or {@code null}
     */
    public final StringConverter<T> getConverter() {
        return converter.get();
    }

    /**
     * Sets the converter.
     *
     * @param value the converter, or {@code null} for {@code toString()}
     */
    public final void setConverter(StringConverter<T> value) {
        converter.set(value);
    }

    // ==================== Suggestion Cell Factory ====================

    private final ObjectProperty<Callback<RXListView<T>, RXListCell<T>>> suggestionCellFactory =
            new SimpleObjectProperty<>(this, "suggestionCellFactory");

    /**
     * Creates the cells that show suggestions. {@code null} (the default) shows each
     * suggestion's {@link #converterProperty() converter} text. The popup's rows hold
     * recent searches as well as suggestions, so a cell from this factory is
     * embedded in a row of the popup's list rather than being a row itself:
     * <ul>
     *   <li>its {@code getListView()} returns a list view that is not in a scene: it
     *       holds the suggestions and the converter, but has no size and no skin;</li>
     *   <li>its {@code getIndex()} is the index among the suggestions, not the
     *       visible row;</li>
     *   <li>{@code :hover} rules written for the cell do not apply, as the row shows
     *       the hover state; {@code :selected} rules apply while the row is
     *       highlighted.</li>
     * </ul>
     * Write the cell as for any list: override {@code updateItem}, and keep its
     * sub-nodes in fields instead of creating them in {@code updateItem}, which runs
     * each time the cell shows another suggestion. A cover loaded asynchronously
     * needs an {@code ImageView} with a fixed size, so the row does not grow when
     * the image arrives. Set the image for the new suggestion in
     * {@code updateItem} itself, or, when the image comes from a callback, check
     * that {@code getItem()} is still the suggestion it was loaded for; otherwise a
     * reused cell shows the cover of the suggestion it showed before.
     *
     * @return the suggestion-cell-factory property
     */
    public final ObjectProperty<Callback<RXListView<T>, RXListCell<T>>> suggestionCellFactoryProperty() {
        return suggestionCellFactory;
    }

    /**
     * Returns the suggestion cell factory.
     *
     * @return the suggestion cell factory, or {@code null}
     */
    public final Callback<RXListView<T>, RXListCell<T>> getSuggestionCellFactory() {
        return suggestionCellFactory.get();
    }

    /**
     * Sets the suggestion cell factory.
     *
     * @param value the suggestion cell factory, or {@code null} for the built-in rows
     */
    public final void setSuggestionCellFactory(Callback<RXListView<T>, RXListCell<T>> value) {
        suggestionCellFactory.set(value);
    }

    // ==================== History Cell Factory ====================

    private final ObjectProperty<Callback<RXListView<String>, RXListCell<String>>> historyCellFactory =
            new SimpleObjectProperty<>(this, "historyCellFactory");

    /**
     * Creates the cells that show recent searches. {@code null} (the default) shows
     * each one as plain text. A cell from this factory draws the text part of a
     * history row: the history icon before it and the remove button after it stay
     * the popup's, so removing an entry works as before. The cell is embedded in
     * a row of the popup's list rather than being a row itself:
     * <ul>
     *   <li>its {@code getListView()} returns a list view that is not in a scene: it
     *       holds the entries the popup shows, but has no size and no skin;</li>
     *   <li>its {@code getIndex()} is the index among those entries;</li>
     *   <li>{@code :hover} rules written for the cell do not apply, as the row shows
     *       the hover state; {@code :selected} rules apply while the row is
     *       highlighted.</li>
     * </ul>
     * Write the cell as for any list: override {@code updateItem}, and keep its
     * sub-nodes in fields instead of creating them in {@code updateItem}, which runs
     * each time the cell shows another entry.
     *
     * @return the history-cell-factory property
     */
    public final ObjectProperty<Callback<RXListView<String>, RXListCell<String>>> historyCellFactoryProperty() {
        return historyCellFactory;
    }

    /**
     * Returns the history cell factory.
     *
     * @return the history cell factory, or {@code null}
     */
    public final Callback<RXListView<String>, RXListCell<String>> getHistoryCellFactory() {
        return historyCellFactory.get();
    }

    /**
     * Sets the history cell factory.
     *
     * @param value the history cell factory, or {@code null} for the built-in text
     */
    public final void setHistoryCellFactory(Callback<RXListView<String>, RXListCell<String>> value) {
        historyCellFactory.set(value);
    }

    // ==================== History ====================

    private final ObjectProperty<ObservableList<String>> history =
            new SimpleObjectProperty<>(this, "history", FXCollections.observableArrayList());

    /**
     * The recent searches, most recent first. Every submission records its query
     * here: an entry equal to it apart from case, character width and surrounding
     * white space is removed, the query is inserted at the front, and the list is
     * trimmed to {@link #historyCapacityProperty() historyCapacity}, all in one
     * change of the list. {@code null} and blank entries are skipped when shown and
     * left as they are.
     *
     * <p>Each field starts with an empty list of its own. Pass a modifiable list:
     * recording into an unmodifiable one throws. Several fields can share one list;
     * give them the same capacity. Changes the application makes to the list show
     * in an open popup at once. The field does not save the list itself; the class
     * description shows how to keep it between runs. {@code null} shows and records
     * no recent searches.
     *
     * @return the history property
     */
    public final ObjectProperty<ObservableList<String>> historyProperty() {
        return history;
    }

    /**
     * Returns the recent searches.
     *
     * @return the recent searches, or {@code null}
     */
    public final ObservableList<String> getHistory() {
        return history.get();
    }

    /**
     * Sets the recent searches.
     *
     * @param value the recent searches, or {@code null} for none
     */
    public final void setHistory(ObservableList<String> value) {
        history.set(value);
    }

    // ==================== History Capacity ====================

    private final IntegerProperty historyCapacity =
            new SimpleIntegerProperty(this, "historyCapacity", DEFAULT_HISTORY_CAPACITY);

    /**
     * How many recent searches are kept. Recording a query trims the list to this
     * size; lowering it takes effect at the next submission and does not trim the
     * list at once. {@code 0} shows the recent searches already there but records
     * no new ones; values below {@code 0} count as {@code 0}.
     *
     * @return the history-capacity property
     */
    public final IntegerProperty historyCapacityProperty() {
        return historyCapacity;
    }

    /**
     * Returns the history capacity.
     *
     * @return the history capacity
     */
    public final int getHistoryCapacity() {
        return historyCapacity.get();
    }

    /**
     * Sets the history capacity.
     *
     * @param value the history capacity
     */
    public final void setHistoryCapacity(int value) {
        historyCapacity.set(value);
    }

    // ==================== History Row Limit ====================

    private final IntegerProperty historyRowLimit =
            new SimpleIntegerProperty(this, "historyRowLimit", DEFAULT_HISTORY_ROW_LIMIT);

    /**
     * The most matching recent searches shown above the suggestions while the
     * field has text and a {@link #suggestionFactoryProperty() suggestionFactory}
     * is set, so the suggestions start on the first screen of the popup. An empty
     * field shows all recent searches, and without a factory all matching ones are
     * shown. {@code 0} shows no recent searches while there is text; values below
     * {@code 0} count as {@code 0}.
     *
     * @return the history-row-limit property
     */
    public final IntegerProperty historyRowLimitProperty() {
        return historyRowLimit;
    }

    /**
     * Returns the history row limit.
     *
     * @return the history row limit
     */
    public final int getHistoryRowLimit() {
        return historyRowLimit.get();
    }

    /**
     * Sets the history row limit.
     *
     * @param value the history row limit
     */
    public final void setHistoryRowLimit(int value) {
        historyRowLimit.set(value);
    }

    // ==================== History Filter Factory ====================

    private final ObjectProperty<Function<String, Predicate<String>>> historyFilterFactory =
            new SimpleObjectProperty<>(this, "historyFilterFactory", DEFAULT_HISTORY_FILTER_FACTORY);

    /**
     * Maps the query, stripped of surrounding white space, to a predicate selecting
     * the recent searches shown for it. Matching recent searches keep their order,
     * most recent first. {@code null} uses {@link #DEFAULT_HISTORY_FILTER_FACTORY}.
     *
     * @return the history-filter-factory property
     */
    public final ObjectProperty<Function<String, Predicate<String>>> historyFilterFactoryProperty() {
        return historyFilterFactory;
    }

    /**
     * Returns the history filter factory.
     *
     * @return the history filter factory, or {@code null}
     */
    public final Function<String, Predicate<String>> getHistoryFilterFactory() {
        return historyFilterFactory.get();
    }

    /**
     * Sets the history filter factory.
     *
     * @param value the history filter factory, or {@code null} for the default
     */
    public final void setHistoryFilterFactory(Function<String, Predicate<String>> value) {
        historyFilterFactory.set(value);
    }

    // ==================== Visible Row Count ====================

    private final IntegerProperty visibleRowCount =
            new SimpleIntegerProperty(this, "visibleRowCount", DEFAULT_VISIBLE_ROW_COUNT);

    /**
     * Number of rows the popup shows before it scrolls. The popup is as tall as
     * these rows measure, so rows of different heights (a one-line recent search,
     * a two-line book) fit without clipping. The message of a failed request is
     * added below them. Values below {@code 1} count as {@code 1}.
     *
     * @return the visible-row-count property
     */
    public final IntegerProperty visibleRowCountProperty() {
        return visibleRowCount;
    }

    /**
     * Returns the visible row count.
     *
     * @return the visible row count
     */
    public final int getVisibleRowCount() {
        return visibleRowCount.get();
    }

    /**
     * Sets the visible row count.
     *
     * @param value the visible row count
     */
    public final void setVisibleRowCount(int value) {
        visibleRowCount.set(value);
    }

    // ==================== Clearable ====================

    private final BooleanProperty clearable = new SimpleBooleanProperty(this, "clearable", true);

    /**
     * Whether the user can clear the field: the built-in clear button shows while
     * the field is editable, its text is not bound and not empty, and Escape on a
     * closed popup clears the text.
     *
     * @return the clearable property
     */
    public final BooleanProperty clearableProperty() {
        return clearable;
    }

    /**
     * Returns whether the user can clear the field.
     *
     * @return whether the field is clearable
     */
    public final boolean isClearable() {
        return clearable.get();
    }

    /**
     * Sets whether the user can clear the field.
     *
     * @param value whether the field is clearable
     */
    public final void setClearable(boolean value) {
        clearable.set(value);
    }

    // ==================== Search Icon Visible ====================

    private final BooleanProperty searchIconVisible = new SimpleBooleanProperty(this, "searchIconVisible", true);

    /**
     * Whether the built-in search icon is shown at the start of the field. The
     * loading indicator takes the icon's place while a request is in flight, so it
     * is hidden too when this is {@code false}; bind an indicator of your own to
     * {@link #loadingProperty() loading} in that case.
     *
     * @return the search-icon-visible property
     */
    public final BooleanProperty searchIconVisibleProperty() {
        return searchIconVisible;
    }

    /**
     * Returns whether the search icon is shown.
     *
     * @return whether the search icon is shown
     */
    public final boolean isSearchIconVisible() {
        return searchIconVisible.get();
    }

    /**
     * Sets whether the search icon is shown.
     *
     * @param value whether the search icon is shown
     */
    public final void setSearchIconVisible(boolean value) {
        searchIconVisible.set(value);
    }

    // ==================== On Submitted ====================

    private final ObjectProperty<EventHandler<RXSearchEvent<T>>> onSubmitted =
            new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXSearchEvent.submittedType(), get());
                }

                @Override
                public Object getBean() {
                    return RXSearchField.this;
                }

                @Override
                public String getName() {
                    return "onSubmitted";
                }
            };

    /**
     * The handler of {@link RXSearchEvent#SUBMITTED}, called once per submitted
     * search. The field has finished with the submission when it runs, so the
     * handler may replace the history, switch the suggestion factory or remove the
     * field from the scene.
     *
     * @return the on-submitted property
     */
    public final ObjectProperty<EventHandler<RXSearchEvent<T>>> onSubmittedProperty() {
        return onSubmitted;
    }

    /**
     * Returns the on-submitted handler.
     *
     * @return the on-submitted handler, or {@code null}
     */
    public final EventHandler<RXSearchEvent<T>> getOnSubmitted() {
        return onSubmitted.get();
    }

    /**
     * Sets the on-submitted handler.
     *
     * @param value the on-submitted handler, or {@code null}
     */
    public final void setOnSubmitted(EventHandler<RXSearchEvent<T>> value) {
        onSubmitted.set(value);
    }

    // ==================== Loading ====================

    private final ReadOnlyBooleanWrapper loading =
            new ReadOnlyBooleanWrapper(this, "loading", false) {
                @Override
                protected void invalidated() {
                    pseudoClassStateChanged(LOADING_PSEUDO_CLASS, get());
                }
            };

    /**
     * Whether a suggestion request is in flight: from the call of
     * {@link #suggestionFactoryProperty() suggestionFactory} until its answer
     * arrives or is no longer wanted. Not set while the field waits out
     * {@link #requestDelayProperty() requestDelay}. Drives the {@code :loading}
     * pseudo-class and the built-in indicator that replaces the search icon.
     *
     * @return the read-only loading property
     */
    public final ReadOnlyBooleanProperty loadingProperty() {
        return loading.getReadOnlyProperty();
    }

    /**
     * Returns whether a suggestion request is in flight.
     *
     * @return whether a request is in flight
     */
    public final boolean isLoading() {
        return loading.get();
    }

    private void setLoading(boolean value) {
        loading.set(value);
    }

    // ==================== Error ====================

    private final ReadOnlyObjectWrapper<Throwable> error = new ReadOnlyObjectWrapper<>(this, "error");

    /**
     * The failure of the current suggestion request, or {@code null}. Set when the
     * request fails (the popup then shows a message under its rows, or
     * {@link #errorContentProperty() errorContent}) and cleared as soon as that request is no longer current: when the user edits
     * the text, closes the popup or submits a search, or the factory or history is
     * replaced. A failure wrapped in a {@code CompletionException} is unwrapped.
     *
     * @return the read-only error property
     */
    public final ReadOnlyObjectProperty<Throwable> errorProperty() {
        return error.getReadOnlyProperty();
    }

    /**
     * Returns the failure of the current suggestion request.
     *
     * @return the failure, or {@code null}
     */
    public final Throwable getError() {
        return error.get();
    }

    private void setError(Throwable value) {
        error.set(value);
    }

    // ==================== Error Content ====================

    private final ObjectProperty<Node> errorContent = new SimpleObjectProperty<>(this, "errorContent");

    /**
     * The node the popup shows under its rows while {@link #errorProperty() error}
     * is set. {@code null} (the default) shows a built-in message, translated for
     * the default locale; the getter still returns {@code null}. The field decides
     * when the node shows; a node that reports the failure itself reads
     * {@link #errorProperty() error}.
     *
     * <p>The keyboard focus stays in the field while the popup is open. Controls in
     * the node are used with the mouse: make them not focus traversable
     * ({@code setFocusTraversable(false)}), so that a click on one does not take
     * the keys from the field.
     *
     * @return the error-content property
     */
    public final ObjectProperty<Node> errorContentProperty() {
        return errorContent;
    }

    /**
     * Returns the error content.
     *
     * @return the error content, or {@code null}
     */
    public final Node getErrorContent() {
        return errorContent.get();
    }

    /**
     * Sets the error content.
     *
     * @param value the error content, or {@code null} for the built-in message
     */
    public final void setErrorContent(Node value) {
        errorContent.set(value);
    }

    // ==================== Popup Showing ====================

    private final ReadOnlyBooleanWrapper popupShowing =
            new ReadOnlyBooleanWrapper(this, "popupShowing", false) {
                @Override
                protected void invalidated() {
                    pseudoClassStateChanged(POPUP_SHOWING_PSEUDO_CLASS, get());
                }
            };

    /**
     * Whether the suggestion popup is showing. Drives the {@code :popup-showing}
     * pseudo-class.
     *
     * @return the read-only popup-showing property
     */
    public final ReadOnlyBooleanProperty popupShowingProperty() {
        return popupShowing.getReadOnlyProperty();
    }

    /**
     * Returns whether the suggestion popup is showing.
     *
     * @return whether the popup is showing
     */
    public final boolean isPopupShowing() {
        return popupShowing.get();
    }

    private void setPopupShowing(boolean value) {
        popupShowing.set(value);
    }

    // ==================== Public methods ====================

    /**
     * Opens the popup as Down does on a closed popup, without highlighting a row:
     * an empty field shows all recent searches, a field with text the matching
     * rows, and suggestions are asked for at once when the text has none yet. The
     * popup opens only for a focused, editable field with rows to show, outside
     * input method composition.
     * Works with {@link RXSearchFieldSkin} or a subclass of it; does nothing with
     * no skin or another skin.
     */
    public final void showSuggestions() {
        if (getSkin() instanceof RXSearchFieldSkin<?> skin) {
            skin.showSuggestions();
        }
    }

    /**
     * Closes the popup as Escape on an open popup does: the typed text returns if a
     * row was being previewed, and a request that is waiting or in flight is
     * dropped. Never clears the text, also when the popup is already closed. Works with
     * {@link RXSearchFieldSkin} or a subclass of it; does nothing with no skin or
     * another skin.
     */
    public final void hideSuggestions() {
        if (getSkin() instanceof RXSearchFieldSkin<?> skin) {
            skin.hideSuggestions();
        }
    }
}
