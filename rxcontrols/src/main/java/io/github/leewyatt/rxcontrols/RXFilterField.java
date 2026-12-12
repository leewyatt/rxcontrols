package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.FilterFieldAccess;
import io.github.leewyatt.rxcontrols.skins.RXFilterFieldSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.scene.control.Skin;
import javafx.util.Callback;

/**
 * Text field for filtering what a page already shows, with a history of earlier
 * filter texts. The application listens to {@link #textProperty() text} and
 * filters its table or list on every change; typing never opens a popup, so the
 * results stay in view. The history opens only when the user asks for it, with
 * Down or a click on the search icon, as a popup under the field.
 *
 * <pre>{@code
 * RXFilterField filter = new RXFilterField();
 * filter.setPromptText("Filter books");
 * FilteredList<Book> shown = new FilteredList<>(books);
 * filter.textProperty().addListener((obs, oldText, text) ->
 *         shown.setPredicate(book -> book.matches(text)));
 * table.setItems(shown);
 * }</pre>
 *
 * <p>Use this field when the results are on the page and must stay visible while
 * the user types, or when Enter should behave as in a plain text field. Use
 * {@link RXSearchField} for a popup of suggestions under the field, or when the
 * user picks an application object from them.
 *
 * <h2>History</h2>
 * The text is recorded at the front of {@link #historyProperty() history} when
 * the user presses Enter, picks a history row, or moves focus to another node of
 * the same scene. Switching to another window records nothing, and neither does a
 * read-only field. Recording when focus moves on is there for users who type and
 * go straight to the results without pressing Enter; it also records a word typed
 * halfway, and {@link #recordOnFocusLostProperty() recordOnFocusLost} switches it
 * off. An older entry equal to the text apart from case, character
 * width and surrounding white space is removed, and the list is trimmed to
 * {@link #historyCapacityProperty() historyCapacity}. To keep the history between
 * runs, give the field a list saved in the user's preferences:
 * <pre>{@code
 * Preferences node = Preferences.userNodeForPackage(MyApp.class);
 * filter.setHistory(RXPreferences.observableList(node, "book-filter-history"));
 * }</pre>
 *
 * <h2>Keyboard and mouse</h2>
 * The history popup opens for a focused, editable field whose
 * {@link #textProperty() text} is not bound, outside input method composition,
 * when the history holds at least one entry that is not blank.
 * <ul>
 *   <li>Down opens the popup with every history entry and no highlight. When the
 *       popup cannot open, Down is left to the field and the application.</li>
 *   <li>A click on the search icon opens the popup, and closes an open one. The
 *       icon shows a small arrow while there is history to open.</li>
 *   <li>While the popup is open, Up and Down move the highlight, and Page Up and
 *       Page Down move it by a page. The text does not change until a row is
 *       picked.</li>
 *   <li>Enter on a highlighted row, or a click on a row, writes the entry into the
 *       field and closes the popup. This Enter is consumed. Enter without a
 *       highlight is not consumed: it records the text and goes on to the
 *       inherited {@code onAction} handler and the default button of a dialog.</li>
 *   <li>Typing closes an open popup. So does Tab, which moves focus on as usual.</li>
 *   <li>Escape closes an open popup. On a closed popup it clears the text of a
 *       {@link #clearableProperty() clearable} field; when there is nothing to
 *       clear it is left alone and reaches, for example, the cancel button of a
 *       dialog.</li>
 *   <li>Shift+Delete on a highlighted row, or the button at the end of a row,
 *       removes that entry from the history.</li>
 *   <li>While an input method is composing text, the arrow keys, Enter and Escape
 *       go to the input method.</li>
 *   <li>Keys pressed with Control, Alt or Meta are left to the field and the
 *       window.</li>
 * </ul>
 *
 * @see RXSearchField
 */
public class RXFilterField extends RXTextField {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-filter-field";

    private static final PseudoClass POPUP_SHOWING_PSEUDO_CLASS = PseudoClass.getPseudoClass("popup-showing");

    /** Default {@link #historyCapacityProperty() history capacity}. */
    public static final int DEFAULT_HISTORY_CAPACITY = 30;

    /** Default {@link #visibleRowCountProperty() visible row count}. */
    public static final int DEFAULT_VISIBLE_ROW_COUNT = 8;

    static {
        FilterFieldAccess.install(RXFilterField::setPopupShowing);
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty filter field; the initial text is {@code ""}, matching
     * {@code TextField()}.
     */
    public RXFilterField() {
        this("");
    }

    /**
     * Creates a filter field with initial text.
     *
     * @param text the initial text, or {@code null}
     */
    public RXFilterField(String text) {
        super(text);
        getStyleClass().add(DEFAULT_STYLE_CLASS);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXFilterFieldSkin(this);
    }

    // ==================== History ====================

    private final ObjectProperty<ObservableList<String>> history =
            new SimpleObjectProperty<>(this, "history", FXCollections.observableArrayList());

    /**
     * The earlier filter texts, most recent first. Recording a text removes an
     * entry equal to it apart from case, character width and surrounding white
     * space, inserts the text at the front, and trims the list to
     * {@link #historyCapacityProperty() historyCapacity}, all in one change of the
     * list. {@code null} and blank entries are skipped when shown and left as they
     * are.
     *
     * <p>Each field starts with an empty list of its own. Pass a modifiable list:
     * recording into an unmodifiable one throws. Several fields can share one list;
     * give them the same capacity. Changes the application makes to the list show
     * in an open popup at once. The field does not save the list itself; the class
     * description shows how to keep it between runs. {@code null} shows and records
     * no history.
     *
     * @return the history property
     */
    public final ObjectProperty<ObservableList<String>> historyProperty() {
        return history;
    }

    /**
     * Returns the history.
     *
     * @return the history, or {@code null}
     */
    public final ObservableList<String> getHistory() {
        return history.get();
    }

    /**
     * Sets the history.
     *
     * @param value the history, or {@code null} for none
     */
    public final void setHistory(ObservableList<String> value) {
        history.set(value);
    }

    // ==================== History Cell Factory ====================

    private final ObjectProperty<Callback<RXListView<String>, RXListCell<String>>> historyCellFactory =
            new SimpleObjectProperty<>(this, "historyCellFactory");

    /**
     * Creates the cells that show the earlier filter texts. {@code null} (the default) shows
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

    // ==================== History Capacity ====================

    private final IntegerProperty historyCapacity =
            new SimpleIntegerProperty(this, "historyCapacity", DEFAULT_HISTORY_CAPACITY);

    /**
     * How many history entries are kept. Recording a text trims the list to this
     * size; lowering it takes effect the next time a text is recorded and does not
     * trim the list at once. {@code 0} shows the entries already there but records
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

    // ==================== Record On Focus Lost ====================

    private final BooleanProperty recordOnFocusLost = new SimpleBooleanProperty(this, "recordOnFocusLost", true);

    /**
     * Whether the text is recorded in the history when focus moves from the field
     * to another node of the same scene. When {@code false}, only Enter and a picked
     * history row record. Switching to another window never records.
     *
     * @return the record-on-focus-lost property
     */
    public final BooleanProperty recordOnFocusLostProperty() {
        return recordOnFocusLost;
    }

    /**
     * Returns whether the text is recorded when focus moves on.
     *
     * @return whether focus moving to another node records the text
     */
    public final boolean isRecordOnFocusLost() {
        return recordOnFocusLost.get();
    }

    /**
     * Sets whether the text is recorded when focus moves on.
     *
     * @param value whether focus moving to another node records the text
     */
    public final void setRecordOnFocusLost(boolean value) {
        recordOnFocusLost.set(value);
    }

    // ==================== Visible Row Count ====================

    private final IntegerProperty visibleRowCount =
            new SimpleIntegerProperty(this, "visibleRowCount", DEFAULT_VISIBLE_ROW_COUNT);

    /**
     * Number of rows the history popup shows before it scrolls. Values below
     * {@code 1} count as {@code 1}.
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
     * Whether the built-in search icon is shown at the start of the field. The icon
     * is also the mouse's way to the history: with it hidden, the history opens
     * only with Down or {@link #showHistory()}.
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

    // ==================== Popup Showing ====================

    private final ReadOnlyBooleanWrapper popupShowing =
            new ReadOnlyBooleanWrapper(this, "popupShowing", false) {
                @Override
                protected void invalidated() {
                    pseudoClassStateChanged(POPUP_SHOWING_PSEUDO_CLASS, get());
                }
            };

    /**
     * Whether the history popup is showing. Drives the {@code :popup-showing}
     * pseudo-class.
     *
     * @return the read-only popup-showing property
     */
    public final ReadOnlyBooleanProperty popupShowingProperty() {
        return popupShowing.getReadOnlyProperty();
    }

    /**
     * Returns whether the history popup is showing.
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
     * Opens the history popup as Down does on a closed popup, with every history
     * entry and no highlight. The popup opens only for a focused, editable field
     * whose text is not bound, with history to show, outside input method
     * composition. Works with {@link RXFilterFieldSkin} or a subclass of it; does
     * nothing with no skin or another skin.
     */
    public final void showHistory() {
        if (getSkin() instanceof RXFilterFieldSkin skin) {
            skin.showHistory();
        }
    }

    /**
     * Closes the history popup as Escape on an open popup does. Never changes the
     * text. Works with {@link RXFilterFieldSkin} or a subclass of it; does nothing
     * with no skin or another skin.
     */
    public final void hideHistory() {
        if (getSkin() instanceof RXFilterFieldSkin skin) {
            skin.hideHistory();
        }
    }
}
