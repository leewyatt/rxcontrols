package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.skins.RXSkinDisposer;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.scene.Scene;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.Callback;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The behavior of a filter field: a popup list of the field's history that opens
 * only on request, the keys, picking a history entry, and recording the text.
 * Typing never opens the popup and closes an open one. The configuration is read
 * from the field when it is needed; the owner reports a replaced history list. Use
 * on the JavaFX Application Thread.
 */
public final class FilterFieldSupport {

    // ==================== Fields ====================

    private static final String POPUP_STYLE_CLASS = "rx-filter-field-popup";
    private static final double POPUP_GAP = 4.0;

    private final RXFilterField field;
    private final FilterHistoryListView historyListView = new FilterHistoryListView();
    private final PopupSupport popup = new PopupSupport(historyListView);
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
     * @param field the field
     */
    public FilterFieldSupport(RXFilterField field) {
        this.field = Objects.requireNonNull(field, "field");

        historyListView.setOnPick(this::pickEntry);
        historyListView.setOnRemove(this::removeHistory);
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
        refreshEntries();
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
     * Returns the list of the popup, for the owner's accessibility answers.
     *
     * @return the list of the popup
     */
    public FilterHistoryListView historyListView() {
        return historyListView;
    }

    // ==================== Configuration changes ====================

    /**
     * Sets the cell factory of the popup's list.
     *
     * @param value the factory, or {@code null} for the built-in rows
     */
    public void setCellFactory(Callback<RXListView<String>, RXListCell<String>> value) {
        if (!disposed) {
            historyListView.setApplicationCellFactory(value);
        }
    }

    /**
     * Sets how many rows the popup shows before it scrolls.
     *
     * @param value the visible row count
     */
    public void setVisibleRowCount(int value) {
        if (!disposed) {
            historyListView.setVisibleRowCount(value);
        }
    }

    /**
     * Reports that the history list was replaced.
     */
    public void historyReplaced() {
        if (!disposed) {
            observeHistory();
            refreshEntries();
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
        historyListView.dispose();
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
        if (field.isRecordOnFocusLost() && scene != null && scene.getFocusOwner() != field) {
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
                    historyListView.moveDown();
                    event.consume();
                } else if (openPopup()) {
                    // A popup that cannot open leaves the key to the field.
                    event.consume();
                }
            }
            case UP -> {
                if (open) {
                    historyListView.moveUp();
                    event.consume();
                }
            }
            case PAGE_DOWN, PAGE_UP -> {
                if (open) {
                    historyListView.page(event.getCode() == KeyCode.PAGE_DOWN ? 1 : -1);
                    event.consume();
                }
            }
            case ENTER -> onEnter(event);
            case ESCAPE -> onEscape(event);
            case DELETE -> {
                String entry = open && event.isShiftDown() ? historyListView.highlightedEntry() : null;
                if (entry != null) {
                    removeHistory(entry);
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
        String entry = open ? historyListView.highlightedEntry() : null;
        if (entry != null) {
            event.consume();
            pickEntry(entry);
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
        if (field.isClearable() && !field.textProperty().isBound() && text != null && !text.isEmpty()) {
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
        List<String> entries = shownEntries();
        if (entries.isEmpty()) {
            return false;
        }
        historyListView.setEntries(entries);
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

    // ==================== Entries ====================

    // Every entry that is neither null nor blank, whatever the field's text is.
    private List<String> shownEntries() {
        List<String> entries = new ArrayList<>();
        ObservableList<String> history = field.getHistory();
        if (history != null) {
            for (String entry : history) {
                if (entry != null && !entry.isBlank()) {
                    entries.add(entry);
                }
            }
        }
        return entries;
    }

    // Entries read again while the popup is open: the highlight follows its entry.
    private void refreshEntries() {
        List<String> entries = shownEntries();
        historyAvailable.set(!entries.isEmpty());
        if (disposed || !open) {
            return;
        }
        if (entries.isEmpty()) {
            close();
            return;
        }
        String highlighted = historyListView.highlightedEntry();
        historyListView.setEntries(entries);
        if (highlighted != null) {
            historyListView.highlight(entries.indexOf(highlighted));
        }
    }

    private void onHistoryChanged() {
        if (!disposed) {
            refreshEntries();
        }
    }

    private void observeHistory() {
        ObservableList<String> history = field.getHistory();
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
    private void pickEntry(String entry) {
        close();
        if (!field.isEditable() || field.textProperty().isBound()) {
            return;
        }
        String text = entry.strip();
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
        ObservableList<String> history = field.getHistory();
        if (history == null) {
            return;
        }
        int index = historyListView.highlightedIndex();
        boolean highlighted = text.equals(historyListView.highlightedEntry());
        // The history listener reads the entries again.
        history.remove(text);
        if (!disposed && open && highlighted) {
            historyListView.highlightNear(index);
        }
    }

    private void record(String text) {
        ObservableList<String> history = field.getHistory();
        if (history == null || !field.isEditable()) {
            return;
        }
        List<String> recorded = SearchRows.record(history, text, field.getHistoryCapacity());
        if (recorded != null) {
            history.setAll(recorded);
        }
    }
}
