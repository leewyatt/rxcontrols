package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXSearchField.HistoryRow;
import io.github.leewyatt.rxcontrols.RXSearchField.Row;
import io.github.leewyatt.rxcontrols.RXSearchField.SuggestionRow;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.popup.SearchListView;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * The cell of an {@link RXSearchField} popup. The popup's list holds recent searches
 * and suggestions, and reuses its cells for both, so one cell shows a recent search
 * at one moment and a suggestion at the next. This cell draws both: a recent search
 * as a history icon, its text and a remove button, and a suggestion as its
 * {@link RXSearchField#converterProperty() converter} text.
 *
 * <p>To change one kind of row and keep the other, subclass this cell, override
 * the hook of that kind, and install the subclass through
 * {@link RXSearchField#cellFactoryProperty() cellFactory}:
 * <pre>{@code
 * search.setCellFactory(view -> new RXSearchFieldCell<Book>() {
 *     private final BookRow content = new BookRow();   // created once
 *
 *     @Override
 *     protected void updateSuggestion(Book book) {
 *         content.show(suggestionText(book), book.author());
 *         setText(null);
 *         setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
 *         setGraphic(content);
 *     }
 * });
 * }</pre>
 * A hook is written as {@code updateItem} is for any cell: it sets the cell's text
 * and graphic, and keeps its nodes in fields instead of creating them in the hook,
 * which runs each time the cell shows another row. When the cell turns from one
 * kind of row to the other, the content display is back at its default,
 * {@link ContentDisplay#LEFT}, before the hook runs. From one row to the next of
 * the same kind it stays as the hook left it: as in any cell, a hook that sets
 * the content display for some rows sets it for the others too. The built-in rows
 * set theirs, {@code LEFT} in {@link #updateSuggestion(Object)} and
 * {@code GRAPHIC_ONLY} in {@link #showHistoryContent(Node)}, so a hook can hand
 * any row on to them. An empty cell is cleared without a hook.
 *
 * <p>A recent search keeps its history icon and its remove button when
 * {@link #updateHistory(String)} hands the node for the part between them to
 * {@link #showHistoryContent(Node)}. A hook that sets the text and the graphic
 * itself draws the whole row; {@link #removeHistory()} is there for a remove button
 * of its own.
 *
 * <p>Whatever the hooks draw, the cell carries the pseudo-class {@code :history} or
 * {@code :suggestion}, and a screen reader reads a recent search as one and a
 * suggestion by its converter text.
 *
 * <p>CSS: style class {@code rx-search-field-cell} beside {@code rx-list-cell}.
 * The built-in history row is {@code .history-container} with
 * {@code .history-icon}, {@code .content-slot} (holding the built-in
 * {@code .history-label}, or the node given to {@link #showHistoryContent(Node)})
 * and {@code .remove-button > .icon}.
 *
 * @param <T> the suggestion type
 * @see RXSearchField#cellFactoryProperty()
 */
public class RXSearchFieldCell<T> extends RXListCell<Row<T>> {

    // ==================== Constants ====================

    private static final PseudoClass HISTORY_PSEUDO_CLASS = PseudoClass.getPseudoClass("history");
    private static final PseudoClass SUGGESTION_PSEUDO_CLASS = PseudoClass.getPseudoClass("suggestion");

    // ==================== Fields ====================

    // The built-in history row; every node is created once, as the cell is reused.
    private final Region historyIcon = new Region();
    private final Label historyLabel = new Label();
    private final StackPane contentSlot = new StackPane();
    private final Region removeIcon = new Region();
    private final StackPane removeButton = new StackPane(removeIcon);
    private final HBox historyContainer = new HBox(historyIcon, contentSlot, removeButton);

    // The kind of row shown by the last update.
    private boolean historyShown;
    private boolean suggestionShown;

    // ==================== Constructor ====================

    /**
     * Creates an empty cell.
     */
    public RXSearchFieldCell() {
        getStyleClass().add("rx-search-field-cell");

        historyIcon.getStyleClass().add("history-icon");
        RXSizing.lockToPrefSize(historyIcon);
        historyIcon.setMouseTransparent(true);
        historyLabel.getStyleClass().add("history-label");
        contentSlot.getStyleClass().add("content-slot");
        contentSlot.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(contentSlot, Priority.ALWAYS);
        removeIcon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(removeIcon);
        removeIcon.setMouseTransparent(true);
        removeButton.getStyleClass().add("remove-button");
        removeButton.setAccessibleRole(AccessibleRole.BUTTON);
        historyContainer.getStyleClass().add("history-container");
        historyContainer.setAlignment(Pos.CENTER_LEFT);

        // The row is removed on click, not on press: a press that changed the list
        // would rebind this cell to the next row, and the click would submit it.
        removeButton.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
        removeButton.addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
        removeButton.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onRemoveClicked);
    }

    // ==================== Item ====================

    /**
     * Shows a row: sets the {@code :history} and {@code :suggestion} pseudo-classes,
     * sets the content display back to {@link ContentDisplay#LEFT} when the kind of
     * row changes, and hands a recent search to {@link #updateHistory(String)} and a
     * suggestion to {@link #updateSuggestion(Object)}. An empty cell gets no text
     * and no graphic.
     * Override one of the two hooks to change one kind of row.
     *
     * @param row   the row, or {@code null}
     * @param empty whether the cell shows no row
     */
    @Override
    protected void updateItem(Row<T> row, boolean empty) {
        super.updateItem(row, empty);
        boolean shown = !empty && row != null;
        boolean showsHistory = shown && row instanceof HistoryRow;
        boolean showsSuggestion = shown && row instanceof SuggestionRow;
        if (showsHistory != historyShown || showsSuggestion != suggestionShown) {
            historyShown = showsHistory;
            suggestionShown = showsSuggestion;
            pseudoClassStateChanged(HISTORY_PSEUDO_CLASS, showsHistory);
            pseudoClassStateChanged(SUGGESTION_PSEUDO_CLASS, showsSuggestion);
            // The cell shows either kind of row in turn: a hook starts from the default.
            // Only on a change of kind: the list updates its cells on every layout, and
            // a content display that is set back and chosen again makes the skin take
            // the graphic out and put it back.
            setContentDisplay(ContentDisplay.LEFT);
        }
        if (!shown) {
            setText(null);
            setGraphic(null);
            return;
        }
        if (row instanceof HistoryRow<T> history) {
            removeButton.setAccessibleText(Translations.format("RXSearchField.removeHistory", history.text()));
            updateHistory(history.text());
        } else if (row instanceof SuggestionRow<T> suggestion) {
            updateSuggestion(suggestion.item());
        }
    }

    /**
     * Shows a recent search. The built-in row is a history icon, the text and a
     * remove button. An override either keeps the icon and the button and hands its
     * own node for the part between them to {@link #showHistoryContent(Node)}, or
     * draws the whole row by setting the text and the graphic.
     *
     * @param text the recent search
     */
    protected void updateHistory(String text) {
        historyLabel.setText(text);
        showHistoryContent(historyLabel);
    }

    /**
     * Shows a suggestion. The built-in row is the suggestion's converter text, with
     * no graphic and the content display at {@link ContentDisplay#LEFT}. An override
     * sets the text and the graphic.
     *
     * @param item the suggestion
     */
    protected void updateSuggestion(T item) {
        // Set here too: the suggestion before may have been drawn graphic-only.
        setContentDisplay(ContentDisplay.LEFT);
        setGraphic(null);
        setText(suggestionText(item));
    }

    // ==================== For the hooks ====================

    /**
     * Shows the built-in history row with the given node between the history icon
     * and the remove button: sets the row as the cell's graphic, clears the text
     * and switches the content display to {@link ContentDisplay#GRAPHIC_ONLY}. The
     * node takes the width the icon and the button leave, up to its maximum width,
     * and starts at the left. Call it from {@link #updateHistory(String)} with a
     * node kept in a field.
     *
     * @param content the node, or {@code null} for the icon and the button alone
     */
    protected final void showHistoryContent(Node content) {
        if (content == null) {
            contentSlot.getChildren().clear();
        } else if (contentSlot.getChildren().size() != 1 || contentSlot.getChildren().get(0) != content) {
            contentSlot.getChildren().setAll(content);
        }
        setText(null);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        setGraphic(historyContainer);
    }

    /**
     * Returns the text of a suggestion: its
     * {@link RXSearchField#converterProperty() converter} text, the text the
     * built-in row shows and the field previews. Outside a search field's popup it
     * is the suggestion's {@code toString()}.
     *
     * @param item the suggestion
     * @return the text, never {@code null}
     */
    protected final String suggestionText(T item) {
        if (getListView() instanceof SearchListView<T> view) {
            return view.suggestionText(item);
        }
        return item == null ? "" : item.toString();
    }

    /**
     * Removes the recent search this cell shows from the field's
     * {@link RXSearchField#historyProperty() history}, as the built-in remove
     * button does: nothing is submitted, and the popup stays open while a row is
     * left. When the row is highlighted, the highlight stays at its position and
     * the field previews the row that moves up into it, or the last row when the
     * removed one was the last. Does nothing while the cell shows no recent search,
     * or outside a search field's popup. For a remove button of the application's
     * own; call it from the button's click or action handler.
     */
    protected final void removeHistory() {
        if (!isEmpty() && getItem() instanceof HistoryRow<T> history
                && getListView() instanceof SearchListView<T> view) {
            view.removeHistory(history.text());
        }
    }

    private void onRemoveClicked(MouseEvent event) {
        event.consume();
        if (event.getButton() == MouseButton.PRIMARY) {
            removeHistory();
        }
    }

    // ==================== Accessibility ====================

    /**
     * Reads a recent search as one, and a suggestion by its converter text, whatever
     * the cell draws; other attributes as the superclass answers them.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.TEXT && !isEmpty()) {
            Row<T> row = getItem();
            if (row instanceof HistoryRow<T> history) {
                return Translations.format("RXSearchField.recentSearch", history.text());
            }
            if (row instanceof SuggestionRow<T> suggestion) {
                return suggestionText(suggestion.item());
            }
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }
}
