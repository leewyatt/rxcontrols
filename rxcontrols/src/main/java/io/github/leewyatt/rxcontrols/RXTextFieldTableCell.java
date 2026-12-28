package io.github.leewyatt.rxcontrols;

import javafx.css.PseudoClass;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.Callback;
import javafx.util.StringConverter;

/**
 * A table cell that shows its value as text and edits it in a text field. The text is
 * the one the table's default cell shows, through the column's
 * {@link RXTableColumn#converterProperty() converter}, and the edited text becomes a
 * value through the converter's {@code fromString}. Without a converter only strings are
 * edited: a cell with another value does not start editing. Give a column of another type
 * a converter also where its values may be {@code null}: the text typed into an empty cell
 * would be stored as it is.
 *
 * <pre>{@code
 * table.setEditable(true);
 * name.setCellFactory(RXTextFieldTableCell.forTableColumn());
 * quantity.setConverter(new IntegerStringConverter());
 * quantity.setCellFactory(RXTextFieldTableCell.forTableColumn());
 * }</pre>
 *
 * <p>{@code Enter} commits the edit and {@code Escape} cancels it. When the converter
 * rejects the text by throwing, {@code Enter} keeps the editor open and the cell has the
 * pseudo-class {@code invalid} until the text changes; an edit that ends because the
 * focus left the text field is cancelled instead.
 *
 * @param <S> the row item type
 * @param <T> the cell value type
 */
public class RXTextFieldTableCell<S, T> extends RXTableCell<S, T> {

    private static final PseudoClass INVALID_PSEUDO_CLASS = PseudoClass.getPseudoClass("invalid");

    // Created with the first edit.
    private TextField textField;

    /**
     * Creates the cell.
     */
    public RXTextFieldTableCell() {
        getStyleClass().add("rx-text-field-table-cell");
        setEditable(true);
    }

    /**
     * Returns a cell factory that creates text field cells.
     *
     * @param <S> the row item type
     * @param <T> the cell value type
     * @return the cell factory
     */
    public static <S, T> Callback<RXTableColumn<S, T>, RXTableCell<S, T>> forTableColumn() {
        return column -> new RXTextFieldTableCell<>();
    }

    /** {@inheritDoc} */
    @Override
    protected void updateItem(T item, boolean empty) {
        super.updateItem(item, empty);
        pseudoClassStateChanged(INVALID_PSEUDO_CLASS, false);
        setGraphic(null);
        setText(empty ? null : textOf(item));
    }

    /**
     * {@inheritDoc}
     *
     * <p>Shows the text field with the value's text selected and gives it the focus.
     */
    @Override
    public void startEdit() {
        T item = getItem();
        if (converter() == null && item != null && !(item instanceof String)) {
            return;
        }
        super.startEdit();
        if (!isEditing()) {
            return;
        }
        if (textField == null) {
            textField = createTextField();
        }
        String text = textOf(item);
        textField.setText(text == null ? "" : text);
        // The text stays where the cell shows it, as in a right-aligned column of numbers.
        textField.setAlignment(getAlignment());
        setText(null);
        setGraphic(textField);
        textField.selectAll();
        textField.requestFocus();
    }

    /**
     * Commits the text in the text field, or cancels the edit when the converter rejects
     * the text.
     */
    @Override
    public void commitValue() {
        if (isEditing()) {
            commitText(false);
        }
    }

    private TextField createTextField() {
        TextField field = new TextField();
        // A filter, so the two keys end the edit before the text field handles them and
        // go no further.
        field.addEventFilter(KeyEvent.KEY_PRESSED, this::onEditorKeyPressed);
        field.textProperty().addListener(observable -> pseudoClassStateChanged(INVALID_PSEUDO_CLASS, false));
        return field;
    }

    private void onEditorKeyPressed(KeyEvent event) {
        if (event.isShiftDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        if (event.getCode() == KeyCode.ENTER) {
            commitText(true);
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE) {
            cancelEdit();
            event.consume();
        }
    }

    // A text the converter rejects keeps the editor open when the user can still correct
    // it; otherwise the edit is cancelled.
    private void commitText(boolean keepRejected) {
        T value;
        try {
            value = valueOf(textField.getText());
        } catch (RuntimeException rejected) {
            if (keepRejected) {
                pseudoClassStateChanged(INVALID_PSEUDO_CLASS, true);
            } else {
                cancelEdit();
            }
            return;
        }
        commitEdit(value);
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

    @SuppressWarnings("unchecked")
    private T valueOf(String text) {
        StringConverter<T> converter = converter();
        return converter != null ? converter.fromString(text) : (T) text;
    }
}
