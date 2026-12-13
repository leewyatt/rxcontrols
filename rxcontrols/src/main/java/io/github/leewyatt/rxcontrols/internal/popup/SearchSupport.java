package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.event.RXSearchEvent;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.SuggestionRow;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The behavior of a search field: when its popup opens and closes, the keys, the
 * preview of the highlighted row, submission and recording, and the asynchronous
 * suggestion requests. Depends only on a {@link TextField}; the configuration is
 * read through {@link Config}, and the owner reports configuration changes through
 * the matching methods. Use on the JavaFX Application Thread.
 *
 * @param <T> the suggestion type
 */
public final class SearchSupport<T> {

    /**
     * The configuration the support reads when it needs it.
     *
     * @param <T> the suggestion type
     */
    public interface Config<T> {

        /**
         * Returns the suggestion factory.
         *
         * @return the factory, or {@code null} for no suggestions
         */
        Function<String, CompletionStage<List<T>>> suggestionFactory();

        /**
         * Returns the request delay.
         *
         * @return the delay, or {@code null} for the default
         */
        Duration requestDelay();

        /**
         * Returns the recent searches.
         *
         * @return the list, or {@code null} for none
         */
        ObservableList<String> history();

        /**
         * Returns how many recent searches are kept.
         *
         * @return the capacity
         */
        int historyCapacity();

        /**
         * Returns the most recent searches shown above suggestions.
         *
         * @return the row limit
         */
        int historyRowLimit();

        /**
         * Returns the history filter factory.
         *
         * @return the factory, or {@code null} for the default
         */
        Function<String, Predicate<String>> historyFilterFactory();

        /**
         * Returns whether Escape on a closed popup may clear the field.
         *
         * @return whether the field is clearable
         */
        boolean clearable();
    }

    // ==================== Fields ====================

    private static final String POPUP_STYLE_CLASS = "rx-search-field-popup";
    private static final double POPUP_GAP = 4.0;

    private final TextField field;
    private final Config<T> config;
    private final Duration defaultRequestDelay;
    private final SearchPopupContent<T> content;
    private final PopupSupport popup;
    private final PauseTransition timer = new PauseTransition();
    private final RXSkinDisposer disposer = new RXSkinDisposer();

    private final ReadOnlyBooleanWrapper loading = new ReadOnlyBooleanWrapper(this, "loading");
    private final ReadOnlyObjectWrapper<Throwable> error = new ReadOnlyObjectWrapper<>(this, "error");

    // Every request carries the generation it was made in; an answer of an older
    // generation is dropped.
    private int generation;
    // The generation the running timer belongs to, -1 while it is not running: a
    // stopped PauseTransition may still finish in the frame it was stopped in.
    private int timerGeneration = -1;
    private AtomicReference<SearchSupport<T>> receiver;
    private CompletionStage<List<T>> pendingStage;

    private List<T> pool = List.of();
    // The query the pool answers, null when it answers none.
    private String poolQuery;

    // Whether the support has the popup open; a hide while this is true came from
    // outside (a click elsewhere, the window hiding).
    private boolean open;
    // Set while the support writes the field itself (a preview, a chosen row), so
    // the text change is not taken for the user's edit.
    private boolean writing;
    // The field may have held null before the first preview.
    private boolean previewing;
    private String originalText;
    // Whether an input method is composing text in the field, and the composed text.
    private boolean composing;
    private String composedText = "";

    private ObservableList<String> observedHistory;
    private final ListChangeListener<String> historyListener = change -> onHistoryChanged();
    // Weak on the application's list: a list shared by several fields must not keep a
    // field that has left its scene.
    private final WeakListChangeListener<String> weakHistoryListener = new WeakListChangeListener<>(historyListener);

    private boolean disposed;

    // ==================== Constructor ====================

    /**
     * Creates the behavior for a field.
     *
     * @param field               the field
     * @param config              reads the configuration
     * @param defaultRequestDelay the delay used for a {@code null} or not finite one
     */
    public SearchSupport(TextField field, Config<T> config, Duration defaultRequestDelay) {
        this.field = Objects.requireNonNull(field, "field");
        this.config = Objects.requireNonNull(config, "config");
        this.defaultRequestDelay = Objects.requireNonNull(defaultRequestDelay, "defaultRequestDelay");

        timer.setOnFinished(event -> onTimerFinished());
        content = new SearchPopupContent<>(field);
        content.setOnSubmit(this::submitRow);
        content.setOnRemove(this::removeHistory);
        popup = new PopupSupport(content);
        popup.setPopupStyleClass(POPUP_STYLE_CLASS);
        popup.setOffset(0.0, POPUP_GAP);
        // Escape is the field's: the key filter closes the popup and consumes the key,
        // so the key does not go on to a dialog's cancel button.
        popup.setHideOnEscape(false);
        popup.setOnHidden(this::onPopupHidden);

        // Change listeners: an early return must not leave the property invalid, which
        // would silence the next change.
        disposer.registerListener(field.textProperty(), (obs, oldText, newText) -> onTextChanged());
        disposer.registerListener(field.focusedProperty(), (obs, wasFocused, focused) -> onEditingStateChanged());
        disposer.registerListener(field.editableProperty(), (obs, wasEditable, editable) -> onEditingStateChanged());
        disposer.registerEventFilter(field, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventFilter(field, InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, this::onInputMethod);
        disposer.registerEventHandler(field, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        observeHistory();
    }

    // ==================== State ====================

    /**
     * Returns whether the popup is showing.
     *
     * @return the read-only showing property
     */
    public ReadOnlyBooleanProperty popupShowingProperty() {
        return popup.showingProperty();
    }

    /**
     * Returns whether a request is in flight.
     *
     * @return the read-only loading property
     */
    public ReadOnlyBooleanProperty loadingProperty() {
        return loading.getReadOnlyProperty();
    }

    /**
     * Returns the failure of the current request.
     *
     * @return the read-only error property
     */
    public ReadOnlyObjectProperty<Throwable> errorProperty() {
        return error.getReadOnlyProperty();
    }

    /**
     * Returns the content of the popup, for the owner's accessibility answers.
     *
     * @return the content of the popup
     */
    public SearchPopupContent<T> popupContent() {
        return content;
    }

    // ==================== Configuration changes ====================

    /**
     * Sets the converter of the suggestion text.
     *
     * @param value the converter, or {@code null}
     */
    public void setConverter(StringConverter<T> value) {
        if (disposed) {
            return;
        }
        content.setConverter(value);
        rowsChanged();
    }

    /**
     * Sets the factory of the application's suggestion cells.
     *
     * @param value the factory, or {@code null}
     */
    public void setSuggestionCellFactory(Callback<RXListView<T>, RXListCell<T>> value) {
        if (!disposed) {
            content.setSuggestionCellFactory(value);
        }
    }

    /**
     * Sets the factory of the application's history cells.
     *
     * @param value the factory, or {@code null}
     */
    public void setHistoryCellFactory(Callback<RXListView<String>, RXListCell<String>> value) {
        if (!disposed) {
            content.setHistoryCellFactory(value);
        }
    }

    /**
     * Sets the node shown under the rows after a failed request.
     *
     * @param value the node, or {@code null} for the built-in message
     */
    public void setErrorContent(Node value) {
        if (!disposed) {
            content.setStatusContent(value);
        }
    }

    /**
     * Sets how many rows the popup shows before it scrolls.
     *
     * @param value the visible row count
     */
    public void setVisibleRowCount(int value) {
        if (!disposed) {
            content.setVisibleRowCount(value);
        }
    }

    /**
     * Reports that the history filter factory or the history row limit changed.
     */
    public void rowsChanged() {
        if (!disposed && open) {
            recompute();
        }
    }

    /**
     * Reports that the history list was replaced: the answer in flight is dropped,
     * and the suggestions are asked for again while the user is searching.
     */
    public void historyReplaced() {
        if (disposed) {
            return;
        }
        observeHistory();
        sourceReplaced();
    }

    /**
     * Reports that the suggestion factory was replaced: the answer in flight is
     * dropped even for the same text, and the new factory is asked at once while the
     * user is searching.
     */
    public void suggestionFactoryReplaced() {
        if (!disposed) {
            sourceReplaced();
        }
    }

    // Asks the new source only while the user is searching: the popup is open or the
    // round's answer is still to come. After a submission or Escape it waits for the
    // next edit or Down, so the popup does not open again by itself.
    private void sourceReplaced() {
        if (composing) {
            // The input method owns the composed range until it commits.
            endSearch(false);
            return;
        }
        boolean searching = open || isRoundPending();
        advance(true);
        if (open) {
            recompute();
        }
        if (searching && field.isFocused() && !query().isEmpty() && config.suggestionFactory() != null) {
            request();
        }
    }

    // ==================== Programmatic show / hide ====================

    /**
     * Opens the popup as Down does on a closed popup, without highlighting a row.
     */
    public void showSuggestions() {
        if (!disposed && !open) {
            openPopup();
        }
    }

    /**
     * Closes the popup as the user does.
     */
    public void hideSuggestions() {
        if (!disposed) {
            endSearch(true);
        }
    }

    // ==================== Dispose ====================

    /**
     * Drops the request in flight, stops the timer, removes the listeners and
     * releases the popup. A previewed row's text is replaced by the typed text.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        endPreview(true);
        disposed = true;
        open = false;
        advance(true);
        if (observedHistory != null) {
            observedHistory.removeListener(weakHistoryListener);
            observedHistory = null;
        }
        disposer.dispose();
        popup.dispose();
        content.dispose();
    }

    // ==================== Field events ====================

    private void onTextChanged() {
        if (disposed || writing || composing) {
            return;
        }
        // The user's edit starts a new round: the highlight goes, the typed text is
        // the new original, and the previous suggestions stay until the answer.
        endPreview(false);
        advance(false);
        if (!field.isFocused() || !field.isEditable()) {
            return;
        }
        int editGeneration = generation;
        boolean blank = query().isEmpty();
        if (!blank || open) {
            refreshRows();
            showOrHide();
        }
        // Rows first: an answer that completes at once then is not overwritten. A
        // showing listener may have edited the text again, which made its own request.
        if (!blank && !disposed && generation == editGeneration && config.suggestionFactory() != null) {
            schedule();
        }
    }

    private void onEditingStateChanged() {
        if (!disposed && (!field.isFocused() || !field.isEditable())) {
            composing = false;
            composedText = "";
            endSearch(true);
        }
    }

    private void onMousePressed(MouseEvent event) {
        // A handler, not a filter: the field's own handler has given it focus by now.
        if (!disposed && event.getButton() == MouseButton.PRIMARY && !open) {
            openPopup();
        }
    }

    // Runs before the field puts the composed or committed text in.
    private void onInputMethod(InputMethodEvent event) {
        if (event.getTarget() != field || !field.isEditable()) {
            return;
        }
        StringBuilder composed = new StringBuilder();
        for (InputMethodTextRun run : event.getComposed()) {
            composed.append(run.getText());
        }
        boolean starting = !composing && composed.length() > 0;
        boolean ending = composing && composed.length() == 0;
        composing = composed.length() > 0;
        String previous = composedText;
        composedText = composed.toString();
        if (starting && isRoundPending()) {
            advance(false);
        }
        if (ending && event.getCommitted().equals(previous)) {
            // The committed text replaces equal composed text: the field's text does
            // not change, so no change reports the commit. Handle it here, once.
            onTextChanged();
        }
        // Otherwise the commit changes the text, and that change is the user's edit.
    }

    private void onKeyPressed(KeyEvent event) {
        // A key with Control, Alt or Meta is left alone, as a text field leaves it, so
        // accelerators such as Shortcut+Enter still reach the window.
        if (disposed || event.getTarget() != field || composing
                || event.isControlDown() || event.isAltDown() || event.isMetaDown()
                || (!field.isEditable() && event.getCode() != KeyCode.ENTER)) {
            return;
        }
        switch (event.getCode()) {
            case DOWN -> {
                if (open) {
                    content.moveDown();
                    preview();
                } else {
                    openPopup();
                }
                event.consume();
            }
            case UP -> {
                if (open) {
                    content.moveUp();
                    preview();
                    event.consume();
                }
            }
            case PAGE_DOWN, PAGE_UP -> {
                if (open) {
                    content.page(event.getCode() == KeyCode.PAGE_DOWN ? 1 : -1);
                    preview();
                    event.consume();
                }
            }
            case ENTER -> onEnter(event);
            case ESCAPE -> onEscape(event);
            case DELETE -> {
                if (open && event.isShiftDown() && content.highlightedRow() instanceof HistoryRow<?>) {
                    removeHighlightedHistory();
                    event.consume();
                }
            }
            case TAB -> {
                if (open) {
                    // Not consumed: focus moves on as usual.
                    endSearch(true);
                }
            }
            default -> {
            }
        }
    }

    private void onEnter(KeyEvent event) {
        Row<T> row = open ? content.highlightedRow() : null;
        if (row != null) {
            event.consume();
            submitRow(row);
        } else if (!query().isEmpty()) {
            // Consumed, so the field fires no ActionEvent for the same key.
            event.consume();
            submit(query(), null, false);
        } else if (open) {
            // A blank Enter goes on to onAction and a dialog's default button.
            endSearch(true);
        }
    }

    private void onEscape(KeyEvent event) {
        if (open || isRoundPending()) {
            // On a closed popup this drops the round the user has not seen yet,
            // without touching the text.
            endSearch(true);
            event.consume();
            return;
        }
        String text = field.getText();
        if (config.clearable() && field.isEditable() && !field.textProperty().isBound()
                && text != null && !text.isEmpty()) {
            field.clear();
            event.consume();
        }
    }

    // ==================== Open and close ====================

    // Down on a closed popup, a press in the field and showSuggestions().
    private void openPopup() {
        if (composing || !field.isFocused() || !field.isEditable()) {
            return;
        }
        String query = query();
        if (!query.isEmpty() && config.suggestionFactory() != null && receiver == null
                && !query.equals(poolQuery)) {
            // No answer for this text yet and none on the way: ask now, not after the delay.
            request();
            if (disposed || open) {
                return;
            }
        }
        refreshRows();
        showOrHide();
    }

    private void showOrHide() {
        if (content.isEmpty() || !field.isFocused() || !field.isEditable()) {
            hideOnly();
            return;
        }
        open = true;
        popup.show(field);
    }

    // The rows ran out: the round goes on, and its answer may open the popup again.
    private void hideOnly() {
        endPreview(true);
        if (open) {
            open = false;
            popup.hide();
        }
    }

    private void endSearch(boolean restorePreview) {
        endPreview(restorePreview);
        advance(true);
        content.setRows(List.of(), List.of());
        content.setStatus(null);
        if (open) {
            open = false;
            popup.hide();
        }
    }

    private void onPopupHidden() {
        if (!disposed && open) {
            // Closed from outside: a click elsewhere or the window hiding.
            open = false;
            endSearch(true);
        }
    }

    // ==================== Rows ====================

    private void refreshRows() {
        List<Row<T>> rows = SearchRows.rows(typedText(), config.history(), config.historyFilterFactory(),
                pool, config.historyRowLimit(), config.suggestionFactory() != null, content::displayText);
        content.setRows(rows, pool);
        content.setStatus(error.get() == null ? null : Translations.text("RXSearchField.suggestionsFailed"));
    }

    // Rows rebuilt while the popup is open: the highlight follows its row, or goes
    // and the typed text returns.
    private void recompute() {
        if (composing) {
            return;
        }
        Row<T> highlighted = content.highlightedRow();
        refreshRows();
        followHighlight(highlighted);
        showOrHide();
    }

    private boolean followHighlight(Row<T> highlighted) {
        if (highlighted == null) {
            return false;
        }
        int index = content.indexOfSameRow(highlighted);
        if (index < 0) {
            endPreview(true);
            return false;
        }
        content.highlight(index);
        if (previewing) {
            String text = content.rowText(content.rows().get(index));
            if (!Objects.equals(field.getText(), text)) {
                write(text);
            }
        }
        return true;
    }

    private void onHistoryChanged() {
        if (!disposed && open) {
            recompute();
        }
    }

    private void observeHistory() {
        ObservableList<String> history = config.history();
        if (history == observedHistory) {
            return;
        }
        if (observedHistory != null) {
            observedHistory.removeListener(weakHistoryListener);
        }
        observedHistory = history;
        if (history != null) {
            history.addListener(weakHistoryListener);
        }
    }

    // ==================== Preview ====================

    // The highlighted row's text goes into the field; no highlight puts the typed
    // text back.
    private void preview() {
        Row<T> row = content.highlightedRow();
        if (row == null) {
            endPreview(true);
            return;
        }
        if (!previewing) {
            previewing = true;
            originalText = field.getText();
        }
        write(content.rowText(row));
    }

    private void endPreview(boolean restore) {
        content.clearHighlight();
        boolean wasPreviewing = previewing;
        String original = originalText;
        previewing = false;
        originalText = null;
        if (restore && wasPreviewing) {
            write(original);
        }
    }

    private void write(String text) {
        writing = true;
        try {
            if (!Objects.equals(field.getText(), text)) {
                field.setText(text);
            }
            field.positionCaret(text == null ? 0 : text.length());
        } finally {
            writing = false;
        }
    }

    // ==================== History removal ====================

    private void removeHighlightedHistory() {
        if (content.highlightedRow() instanceof HistoryRow<T> history) {
            removeHistory(history.text());
        }
    }

    // Shift+Delete and the remove button: a highlighted row's highlight stays where
    // the row was, and the field previews the row that took its place.
    private void removeHistory(String text) {
        ObservableList<String> history = config.history();
        if (history == null) {
            return;
        }
        int index = content.highlightedIndex();
        boolean highlighted = content.highlightedRow() instanceof HistoryRow<T> row && row.text().equals(text);
        // The history listener rebuilds the rows.
        history.remove(text);
        if (disposed || !open || !highlighted) {
            return;
        }
        if (content.highlightNear(index) >= 0) {
            preview();
        }
    }

    // ==================== Submit ====================

    private void submitRow(Row<T> row) {
        if (!field.isEditable()) {
            return;
        }
        if (row instanceof HistoryRow<T> history) {
            submit(history.text().strip(), null, true);
        } else if (row instanceof SuggestionRow<T> suggestion) {
            submit(content.rowText(row).strip(), suggestion.item(), true);
        }
    }

    private void submit(String query, T item, boolean writeQuery) {
        endSearch(false);
        if (writeQuery) {
            write(query);
        }
        ObservableList<String> history = config.history();
        if (history != null) {
            List<String> recorded = SearchRows.record(history, query, config.historyCapacity());
            if (recorded != null) {
                history.setAll(recorded);
            }
        }
        // Last: the handler may change anything, the field's skin included.
        field.fireEvent(new RXSearchEvent<>(field, field, query, item));
    }

    // ==================== Generations and requests ====================

    // While a row is previewed, the field shows the row's text; rows and requests go
    // by what the user typed.
    private String typedText() {
        return previewing ? originalText : field.getText();
    }

    private String query() {
        String text = typedText();
        return text == null ? "" : text.strip();
    }

    private boolean isRoundPending() {
        return timerGeneration == generation || receiver != null;
    }

    private void advance(boolean clearPool) {
        generation++;
        stopTimer();
        if (receiver != null) {
            receiver.set(null);
            receiver = null;
        }
        CompletionStage<List<T>> stage = pendingStage;
        pendingStage = null;
        if (stage != null) {
            cancel(stage);
        }
        if (clearPool) {
            pool = List.of();
            poolQuery = null;
        }
        loading.set(false);
        error.set(null);
    }

    private void schedule() {
        Duration delay = config.requestDelay();
        if (delay == null || delay.isUnknown() || delay.isIndefinite() || !Double.isFinite(delay.toMillis())) {
            delay = defaultRequestDelay;
        }
        if (delay.toMillis() <= 0.0) {
            request();
            return;
        }
        timerGeneration = generation;
        timer.setDuration(delay);
        timer.playFromStart();
    }

    private void stopTimer() {
        timerGeneration = -1;
        timer.stop();
    }

    private void onTimerFinished() {
        if (disposed || timerGeneration != generation) {
            return;
        }
        timerGeneration = -1;
        request();
    }

    private void request() {
        stopTimer();
        if (disposed || composing || !field.isEditable()) {
            return;
        }
        Function<String, CompletionStage<List<T>>> factory = config.suggestionFactory();
        String query = query();
        if (factory == null || query.isEmpty()) {
            return;
        }
        int requestGeneration = generation;
        // The stage holds only this reference, cleared when the round ends, so a
        // stage that never completes does not keep the field alive.
        AtomicReference<SearchSupport<T>> target = new AtomicReference<>(this);
        receiver = target;
        loading.set(true);
        if (target.get() == null) {
            return;
        }
        CompletionStage<List<T>> stage;
        try {
            stage = factory.apply(query);
        } catch (RuntimeException failure) {
            finish(requestGeneration, query, null, failure);
            return;
        }
        if (target.get() == null) {
            // The factory itself started another round.
            if (stage != null) {
                cancel(stage);
            }
            return;
        }
        if (stage == null) {
            finish(requestGeneration, query, List.of(), null);
            return;
        }
        pendingStage = stage;
        stage.whenComplete((result, failure) -> deliver(target, requestGeneration, query, result, failure));
    }

    private static <T> void deliver(AtomicReference<SearchSupport<T>> target, int requestGeneration, String query,
            List<T> result, Throwable failure) {
        if (target.get() == null) {
            return;
        }
        if (Platform.isFxApplicationThread()) {
            SearchSupport<T> support = target.get();
            if (support != null) {
                support.finish(requestGeneration, query, result, failure);
            }
        } else {
            // The only deferral of the field: back to the FX thread from the thread
            // that completed the stage.
            Platform.runLater(() -> {
                SearchSupport<T> support = target.get();
                if (support != null) {
                    support.finish(requestGeneration, query, result, failure);
                }
            });
        }
    }

    private void finish(int requestGeneration, String query, List<T> result, Throwable failure) {
        if (disposed || requestGeneration != generation) {
            return;
        }
        if (receiver != null) {
            receiver.set(null);
            receiver = null;
        }
        pendingStage = null;
        Row<T> highlighted = content.highlightedRow();
        pool = failure == null ? withoutNulls(result) : List.of();
        poolQuery = query;
        loading.set(false);
        error.set(failure == null ? null : unwrap(failure));
        if (disposed || requestGeneration != generation) {
            // A loading or error listener started another round.
            return;
        }
        refreshRows();
        if (!followHighlight(highlighted) || highlighted instanceof HistoryRow) {
            content.scrollToTop();
        }
        showOrHide();
    }

    private static <T> List<T> withoutNulls(List<T> result) {
        if (result == null) {
            return List.of();
        }
        List<T> items = new ArrayList<>(result.size());
        for (T item : result) {
            if (item != null) {
                items.add(item);
            }
        }
        return items;
    }

    private static Throwable unwrap(Throwable failure) {
        Throwable cause = failure;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    private static void cancel(CompletionStage<?> stage) {
        try {
            stage.toCompletableFuture().cancel(true);
        } catch (UnsupportedOperationException notCancellable) {
            // The answer is still dropped when it arrives.
        }
    }
}
