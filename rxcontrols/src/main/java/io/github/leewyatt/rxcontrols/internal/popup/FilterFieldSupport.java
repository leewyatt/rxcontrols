package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.Callback;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * The behavior of a filter field: a popup of the field's history that opens only
 * on request, the keys, picking a history entry, and recording the text. Typing
 * never opens the popup and closes an open one. Depends only on a
 * {@link TextField}; the configuration is read through {@link Config}, and the
 * owner reports a replaced history list. Use on the JavaFX Application Thread.
 */
public final class FilterFieldSupport {

    /**
     * The configuration the support reads when it needs it.
     */
    public interface Config {

        /**
         * Returns the history.
         *
         * @return the list, most recent first, or {@code null} for none
         */
        ObservableList<String> history();

        /**
         * Returns how many history entries are kept.
         *
         * @return the capacity
         */
        int historyCapacity();

        /**
         * Returns whether focus moving to another node of the scene records the text.
         *
         * @return whether to record when focus moves on
         */
        boolean recordOnFocusLost();

        /**
         * Returns whether Escape on a closed popup may clear the field.
         *
         * @return whether the field is clearable
         */
        boolean clearable();
    }

    // ==================== Fields ====================

    private static final String POPUP_STYLE_CLASS = "rx-filter-field-popup";
    private static final double POPUP_GAP = 4.0;

    private final TextField field;
    private final Config config;
    private final SearchPopupContent<String> content;
    private final PopupSupport popup;
    private final RXSkinDisposer disposer = new RXSkinDisposer();

    private final ReadOnlyBooleanWrapper historyAvailable = new ReadOnlyBooleanWrapper(this, "historyAvailable");

    // Whether the support has the popup open; a hide while this is true came from
    // outside (a click elsewhere, the window hiding).
    private boolean open;
    // Whether an input method is composing text in the field.
    private boolean composing;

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
     * @param field  the field
     * @param config reads the configuration
     */
    public FilterFieldSupport(TextField field, Config config) {
        this.field = Objects.requireNonNull(field, "field");
        this.config = Objects.requireNonNull(config, "config");

        content = new SearchPopupContent<>(field);
        content.setOnSubmit(this::pickRow);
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
        disposer.registerListener(field.focusedProperty(), (obs, wasFocused, focused) -> onFocusChanged(focused));
        disposer.registerListener(field.editableProperty(), (obs, wasEditable, editable) -> onEditableChanged(editable));
        disposer.registerEventFilter(field, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventFilter(field, InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, this::onInputMethod);
        observeHistory();
        refreshRows();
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
     * Returns whether the history holds an entry the popup can show: one that is
     * neither {@code null} nor blank.
     *
     * @return the read-only history-available property
     */
    public ReadOnlyBooleanProperty historyAvailableProperty() {
        return historyAvailable.getReadOnlyProperty();
    }

    /**
     * Returns the content of the popup, for the owner's accessibility answers.
     *
     * @return the content of the popup
     */
    public SearchPopupContent<String> popupContent() {
        return content;
    }

    // ==================== Configuration changes ====================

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
     * Reports that the history list was replaced.
     */
    public void historyReplaced() {
        if (!disposed) {
            observeHistory();
            refreshRows();
        }
    }

    // ==================== Programmatic show / hide ====================

    /**
     * Opens the popup as Down does on a closed popup, without highlighting a row.
     */
    public void showHistory() {
        if (!disposed && !open) {
            openPopup();
        }
    }

    /**
     * Closes the popup. The text stays as it is.
     */
    public void hideHistory() {
        if (!disposed) {
            close();
        }
    }

    // ==================== Dispose ====================

    /**
     * Removes the listeners and releases the popup.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        open = false;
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
        // Typing closes the popup. A picked entry is written after the popup closed.
        if (!disposed) {
            close();
        }
    }

    private void onFocusChanged(boolean focused) {
        if (disposed || focused) {
            return;
        }
        composing = false;
        close();
        // When focus moves to another node, the scene's focus owner is already that
        // node. When the window loses focus the owner is still the field, and a
        // field that left its scene has none.
        Scene scene = field.getScene();
        if (config.recordOnFocusLost() && scene != null && scene.getFocusOwner() != field) {
            record(field.getText());
        }
    }

    private void onEditableChanged(boolean editable) {
        if (!disposed && !editable) {
            composing = false;
            close();
        }
    }

    // Runs before the field puts the composed or committed text in.
    private void onInputMethod(InputMethodEvent event) {
        if (disposed || event.getTarget() != field || !field.isEditable()) {
            return;
        }
        boolean composed = false;
        for (InputMethodTextRun run : event.getComposed()) {
            if (!run.getText().isEmpty()) {
                composed = true;
                break;
            }
        }
        composing = composed;
        if (composing) {
            close();
        }
    }

    private void onKeyPressed(KeyEvent event) {
        // A key with Control, Alt or Meta is left alone, as a text field leaves it, so
        // accelerators still reach the window. A read-only field keeps every key.
        if (disposed || event.getTarget() != field || composing || !field.isEditable()
                || event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        switch (event.getCode()) {
            case DOWN -> {
                if (open) {
                    content.moveDown();
                    event.consume();
                } else if (openPopup()) {
                    // A popup that cannot open leaves the key to the field.
                    event.consume();
                }
            }
            case UP -> {
                if (open) {
                    content.moveUp();
                    event.consume();
                }
            }
            case PAGE_DOWN, PAGE_UP -> {
                if (open) {
                    content.page(event.getCode() == KeyCode.PAGE_DOWN ? 1 : -1);
                    event.consume();
                }
            }
            case ENTER -> onEnter(event);
            case ESCAPE -> onEscape(event);
            case DELETE -> {
                if (open && event.isShiftDown() && content.highlightedRow() instanceof HistoryRow<String> row) {
                    removeHistory(row.text());
                    event.consume();
                }
            }
            case TAB -> {
                // Not consumed: focus moves on as usual.
                close();
            }
            default -> {
            }
        }
    }

    private void onEnter(KeyEvent event) {
        Row<String> row = open ? content.highlightedRow() : null;
        if (row != null) {
            event.consume();
            pickRow(row);
            return;
        }
        // Not consumed: the key goes on to onAction and a dialog's default button.
        close();
        record(field.getText());
    }

    private void onEscape(KeyEvent event) {
        if (open) {
            close();
            event.consume();
            return;
        }
        String text = field.getText();
        if (config.clearable() && !field.textProperty().isBound() && text != null && !text.isEmpty()) {
            field.clear();
            event.consume();
        }
    }

    // ==================== Open and close ====================

    // Down on a closed popup, the history button and showHistory().
    private boolean openPopup() {
        if (composing || !field.isFocused() || !field.isEditable() || field.textProperty().isBound()) {
            return false;
        }
        List<Row<String>> rows = historyRows();
        if (rows.isEmpty()) {
            return false;
        }
        content.setRows(rows, List.of());
        open = true;
        popup.show(field);
        // A show that failed, or a showing listener, has closed it again by now.
        return open;
    }

    private void close() {
        if (open) {
            open = false;
            popup.hide();
        }
    }

    private void onPopupHidden() {
        // Closed from outside: a click elsewhere, the window hiding, a failed show.
        open = false;
    }

    // ==================== Rows ====================

    // Every entry that is neither null nor blank, whatever the field's text is.
    private List<Row<String>> historyRows() {
        return SearchRows.rows(null, config.history(), null, null, 0, false, Function.identity());
    }

    // Rows rebuilt while the popup is open: the highlight follows its entry.
    private void refreshRows() {
        List<Row<String>> rows = historyRows();
        historyAvailable.set(!rows.isEmpty());
        if (disposed || !open) {
            return;
        }
        if (rows.isEmpty()) {
            close();
            return;
        }
        Row<String> highlighted = content.highlightedRow();
        content.setRows(rows, List.of());
        int index = content.indexOfSameRow(highlighted);
        if (index >= 0) {
            content.highlight(index);
        }
    }

    private void onHistoryChanged() {
        if (!disposed) {
            refreshRows();
        }
    }

    private void observeHistory() {
        ObservableList<String> history = config.history();
        if (history != observedHistory) {
            if (observedHistory != null) {
                observedHistory.removeListener(weakHistoryListener);
            }
            observedHistory = history;
            if (history != null) {
                history.addListener(weakHistoryListener);
            }
        }
    }

    // ==================== Pick, remove, record ====================

    // Enter on the highlighted row and a click on a row: the field's text changes
    // once, to the entry.
    private void pickRow(Row<String> row) {
        if (!(row instanceof HistoryRow<String> history)) {
            return;
        }
        close();
        if (!field.isEditable() || field.textProperty().isBound()) {
            return;
        }
        String text = history.text().strip();
        if (!Objects.equals(field.getText(), text)) {
            field.setText(text);
        }
        field.positionCaret(text.length());
        // A text listener of the application may have replaced the skin.
        if (!disposed) {
            record(text);
        }
    }

    // Shift+Delete and the remove button: a highlighted row's highlight stays where
    // the row was.
    private void removeHistory(String text) {
        ObservableList<String> history = config.history();
        if (history == null) {
            return;
        }
        int index = content.highlightedIndex();
        boolean highlighted = content.highlightedRow() instanceof HistoryRow<String> row && row.text().equals(text);
        // The history listener rebuilds the rows.
        history.remove(text);
        if (!disposed && open && highlighted) {
            content.highlightNear(index);
        }
    }

    private void record(String text) {
        ObservableList<String> history = config.history();
        if (history == null || !field.isEditable()) {
            return;
        }
        List<String> recorded = SearchRows.record(history, text, config.historyCapacity());
        if (recorded != null) {
            history.setAll(recorded);
        }
    }
}
