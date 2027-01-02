package io.github.leewyatt.rxcontrols.internal.number;

import javafx.scene.control.TextFormatter;
import javafx.util.StringConverter;

import java.util.function.UnaryOperator;

/**
 * The formatter of a text field that lets an Escape go on when there is nothing to restore.
 * JavaFX uses up every Escape in a field with a formatter; an overlay tells by this type that
 * it need not close before the field gets the key.
 *
 * @param <T> the type of the number
 */
public final class NumberTextFormatter<T> extends TextFormatter<T> {

    /**
     * Creates a formatter without a number.
     *
     * @param converter converts between the number and its text
     * @param filter    the filter of edits
     */
    public NumberTextFormatter(StringConverter<T> converter, UnaryOperator<Change> filter) {
        super(converter, null, filter);
    }
}
