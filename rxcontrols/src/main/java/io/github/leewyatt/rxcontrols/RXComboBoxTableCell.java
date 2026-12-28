package io.github.leewyatt.rxcontrols;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.Objects;

/**
 * A table cell that shows its value as text and edits it by a choice from a list. The
 * text of the cell and of the choices is the one the table's default cell shows, through
 * the column's {@link RXTableColumn#converterProperty() converter}.
 *
 * <pre>{@code
 * table.setEditable(true);
 * status.setCellFactory(RXComboBoxTableCell.forTableColumn(Status.values()));
 * }</pre>
 *
 * <p>The list opens when the edit starts. Choosing an item, by a click or with
 * {@code Enter} or {@code Space}, commits it, and {@code Escape} cancels. A list that
 * closes without a choice, as it does when the window loses the focus, leaves the combo
 * box in the cell and the edit going on: {@code Enter} commits the item it shows, and so
 * does what commits any edit of the table, a press elsewhere in the table or the focus
 * moving to another control. An item that is the cell's value changes nothing, and the
 * edit is cancelled.
 *
 * @param <S> the row item type
 * @param <T> the cell value type
 */
public class RXComboBoxTableCell<S, T> extends RXTableCell<S, T> {

    private final ObservableList<T> items;
    private final EventHandler<KeyEvent> listKeyFilter = event -> onEditorKeyPressed(event, true);
    private final EventHandler<MouseEvent> listReleaseFilter = this::onListMouseReleased;

    // Created with the first edit.
    private ComboBox<T> comboBox;
    // The column's converter the combo box was created with.
    private StringConverter<T> comboBoxConverter;
    // The list of the popup, which carries the filters.
    private Node popupContent;

    /**
     * Creates a cell with an empty list of choices; add them to {@link #getItems()}.
     */
    public RXComboBoxTableCell() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a cell that offers the given choices.
     *
     * @param items the choices; the cell shows later changes of the list
     * @throws NullPointerException if {@code items} is {@code null}
     */
    public RXComboBoxTableCell(ObservableList<T> items) {
        this.items = Objects.requireNonNull(items, "items");
        getStyleClass().add("rx-combo-box-table-cell");
        setEditable(true);
    }

    /**
     * Returns a cell factory whose cells offer the given choices.
     *
     * @param items the choices
     * @param <S>   the row item type
     * @param <T>   the cell value type
     * @return the cell factory
     */
    @SafeVarargs
    public static <S, T> Callback<RXTableColumn<S, T>, RXTableCell<S, T>> forTableColumn(T... items) {
        return forTableColumn(FXCollections.observableArrayList(items));
    }

    /**
     * Returns a cell factory whose cells offer the choices of the given list, which they
     * share.
     *
     * @param items the choices
     * @param <S>   the row item type
     * @param <T>   the cell value type
     * @return the cell factory
     * @throws NullPointerException if {@code items} is {@code null}
     */
    public static <S, T> Callback<RXTableColumn<S, T>, RXTableCell<S, T>> forTableColumn(ObservableList<T> items) {
        Objects.requireNonNull(items, "items");
        return column -> new RXComboBoxTableCell<>(items);
    }

    /**
     * Returns the choices this cell offers.
     *
     * @return the list of choices
     */
    public final ObservableList<T> getItems() {
        return items;
    }

    /** {@inheritDoc} */
    @Override
    protected void updateItem(T item, boolean empty) {
        super.updateItem(item, empty);
        if (comboBox != null && comboBox.isShowing()) {
            comboBox.hide();
        }
        setGraphic(null);
        setText(empty ? null : textOf(item));
    }

    /**
     * {@inheritDoc}
     *
     * <p>Shows the combo box on the cell's value, gives it the focus and opens its list.
     */
    @Override
    public void startEdit() {
        super.startEdit();
        if (!isEditing()) {
            return;
        }
        StringConverter<T> converter = converter();
        if (comboBox == null || converter != comboBoxConverter) {
            // The list of a combo box keeps the texts it has shown: another converter
            // takes a new combo box.
            comboBox = createComboBox(converter);
            comboBoxConverter = converter;
        }
        comboBox.setValue(getItem());
        setText(null);
        setGraphic(comboBox);
        comboBox.requestFocus();
        Scene scene = getScene();
        if (scene != null && scene.getWindow() != null && scene.getWindow().isShowing()) {
            // The popup is placed from the combo box as laid out, by the skin that CSS
            // creates.
            applyCss();
            layout();
            comboBox.show();
        }
    }

    /**
     * Commits the item the combo box shows when it is another than the cell's value, and
     * cancels the edit otherwise.
     */
    @Override
    public void commitValue() {
        if (!isEditing()) {
            return;
        }
        T value = comboBox.getValue();
        if (Objects.equals(value, getItem())) {
            cancelEdit();
        } else {
            commitEdit(value);
        }
    }

    private ComboBox<T> createComboBox(StringConverter<T> converter) {
        ComboBox<T> box = new ComboBox<>(items);
        if (converter != null) {
            box.setConverter(converter);
        }
        // As large as the cell: its end is where the arrow belongs, and the list opens
        // along the edges of the combo box.
        box.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        box.addEventFilter(KeyEvent.KEY_PRESSED, event -> onEditorKeyPressed(event, false));
        box.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onComboBoxClicked);
        box.showingProperty().addListener(observable -> {
            if (box.isShowing()) {
                watchList();
            }
        });
        return box;
    }

    // The list closes on a choice and on Escape alike, and the arrow keys have changed
    // the combo box's value by then: the choice is taken from the list's own events.
    private void watchList() {
        Node content = comboBox.getSkin() instanceof ComboBoxListViewSkin<?> skin ? skin.getPopupContent() : null;
        if (content == popupContent) {
            return;
        }
        if (popupContent != null) {
            popupContent.removeEventFilter(KeyEvent.KEY_PRESSED, listKeyFilter);
            popupContent.removeEventFilter(MouseEvent.MOUSE_RELEASED, listReleaseFilter);
        }
        popupContent = content;
        if (content != null) {
            content.addEventFilter(KeyEvent.KEY_PRESSED, listKeyFilter);
            content.addEventFilter(MouseEvent.MOUSE_RELEASED, listReleaseFilter);
        }
    }

    // A release on the list's scroll bar scrolls, and chooses nothing. A tap selects its
    // item only when the list's cell handles the release, after this filter, so the
    // choice is the cell of the release; a finger that has moved chooses nothing.
    private void onListMouseReleased(MouseEvent event) {
        Node node = event.getTarget() instanceof Node target ? target : null;
        ListCell<?> choice = null;
        while (node != null && node != popupContent) {
            if (node instanceof ScrollBar) {
                return;
            }
            if (node instanceof ListCell<?> cell && !cell.isEmpty()) {
                choice = cell;
            }
            node = node.getParent();
        }
        if (choice != null && event.isStillSincePress()) {
            comboBox.getSelectionModel().select(choice.getIndex());
        }
        commitValue();
    }

    // The second press of a double-click is on the combo box that the first has put in
    // the cell, and a press on a combo box closes its open list.
    private void onComboBoxClicked(MouseEvent event) {
        if (isEditing() && event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2
                && !comboBox.isShowing()) {
            comboBox.show();
        }
    }

    // Consumed, so the key that ends the edit does not go on to the table, where Enter
    // would start the next one. Space chooses in the list; the closed combo box has no
    // use for it.
    private void onEditorKeyPressed(KeyEvent event, boolean inList) {
        if (!isEditing() || event.isShiftDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        if (event.getCode() == KeyCode.ENTER || (inList && event.getCode() == KeyCode.SPACE)) {
            commitValue();
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE) {
            cancelEdit();
            event.consume();
        }
    }

    private StringConverter<T> converter() {
        RXTableColumn<S, T> column = getTableColumn();
        return column == null ? null : column.getConverter();
    }

    private String textOf(T item) {
        if (item == null) {
            return null;
        }
        StringConverter<T> converter = converter();
        return converter != null ? converter.toString(item) : item.toString();
    }
}
