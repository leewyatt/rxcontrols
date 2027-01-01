package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.internal.number.CompositionFilter;
import io.github.leewyatt.rxcontrols.internal.number.DecimalFieldChangeFilter;
import io.github.leewyatt.rxcontrols.internal.number.DecimalFieldConverter;
import io.github.leewyatt.rxcontrols.internal.number.Decimals;
import io.github.leewyatt.rxcontrols.internal.number.FormattedNumber;
import io.github.leewyatt.rxcontrols.internal.number.NumberTextFormatter;
import javafx.event.EventHandler;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.InputMethodEvent;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The text field of a number spinner. It shows the number it is told to and hands a typed
 * one to its owner when the text is committed; it keeps no number of its own. Text that is
 * no number is replaced by the number shown before.
 */
final class NumberEditor extends TextField {

    private static final String DEFAULT_STYLE_CLASS = "editor";

    private final Node owner;
    private final Supplier<NumberFormat> numberFormat;
    private final DecimalFieldConverter parser;
    private final DecimalFieldChangeFilter filter;
    private final TextFormatter<Number> formatter;
    // The text last written from a number.
    private String shownText = "";
    // Set while the text is written from the number, which the edit filter and the owner
    // have no part in.
    private boolean showing;

    /**
     * Creates an editor.
     *
     * @param owner        the control this is a part of
     * @param numberFormat supplies the format to show and read numbers in
     * @param onCommit     takes a typed number when the text is committed
     */
    NumberEditor(Node owner, Supplier<NumberFormat> numberFormat, Consumer<BigDecimal> onCommit) {
        this.owner = owner;
        this.numberFormat = numberFormat;
        parser = new DecimalFieldConverter(numberFormat);
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        filter = new DecimalFieldChangeFilter(numberFormat);
        formatter = new NumberTextFormatter<>(new StringConverter<>() {
            @Override
            public String toString(Number number) {
                shownText = FormattedNumber.of(number, numberFormat.get()).text();
                return shownText;
            }

            @Override
            public Number fromString(String text) {
                BigDecimal typed = read(text);
                if (typed == null) {
                    // The formatter answers with the text of the number it has.
                    throw new NumberFormatException("Nothing to commit: " + text);
                }
                return typed;
            }
        }, change -> showing ? change : filter.apply(change));
        setTextFormatter(formatter);
        formatter.valueProperty().addListener(observable -> {
            if (!showing) {
                onCommit.accept((BigDecimal) formatter.getValue());
            }
        });
    }

    /**
     * Returns whether a text can be a part of a typed number.
     */
    boolean accepts(String text) {
        return !text.isEmpty() && filter.isAcceptable(text);
    }

    /**
     * Creates a filter that keeps text of an input method out of this field if it is no
     * part of a number.
     */
    EventHandler<InputMethodEvent> createCompositionFilter() {
        return new CompositionFilter(this, filter);
    }

    /**
     * Shows a number and drops what was typed.
     *
     * @param number the number, or {@code null} for none
     */
    void show(Number number) {
        showing = true;
        try {
            if (formatter.getValue() == number) {
                // Setting the same number again leaves the text alone.
                cancelEdit();
            } else {
                formatter.setValue(number);
            }
            if (isUndoable() || isRedoable()) {
                // Undo would put pieces of what was typed into the new text. JavaFX forgets
                // them when the text is set.
                setText(getText());
            }
        } finally {
            showing = false;
        }
    }

    /**
     * Returns the number the text was last written from.
     *
     * @return the number, or {@code null} for none
     */
    Number shownNumber() {
        return formatter.getValue();
    }

    /**
     * Returns the typed number that has not been committed yet.
     *
     * @return the number, or {@code null} if the text is unchanged, empty or no number
     */
    BigDecimal draft() {
        try {
            return read(getText());
        } catch (NumberFormatException | ArithmeticException e) {
            // A format may refuse to round.
            return null;
        }
    }

    /**
     * Returns whether the text differs from that of the number shown.
     */
    boolean isChanged() {
        return !getText().equals(shownText);
    }

    // Unchanged text is no input: it may have fewer decimals than the number. A typed number
    // is rounded to the decimals that will be shown, so that people get what they see.
    private BigDecimal read(String text) {
        BigDecimal typed = isChanged() ? parser.fromString(text) : null;
        return typed == null ? null
                : Decimals.plain(parser.fromString(FormattedNumber.of(typed, numberFormat.get()).text()));
    }

    /** {@inheritDoc} */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        // The control is what the application names, but this field has the focus. Its text
        // has to stay the number, so a name that is no label is read as help.
        return switch (attribute) {
            case LABELED_BY -> owner.queryAccessibleAttribute(attribute, parameters);
            case HELP -> owner.getAccessibleHelp() == null ? owner.getAccessibleText() : owner.getAccessibleHelp();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }
}
