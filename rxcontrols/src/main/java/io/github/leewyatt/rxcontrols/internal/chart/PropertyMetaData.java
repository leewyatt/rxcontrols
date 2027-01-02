package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.beans.property.Property;
import javafx.css.CssMetaData;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;

import java.util.function.Function;

/**
 * CSS metadata of a property that a node creates with itself, so there is no lazy field
 * to look at.
 *
 * @param <S> the type of the node
 * @param <V> the type of the value
 */
public final class PropertyMetaData<S extends Styleable, V> extends CssMetaData<S, V> {

    private final Function<S, ? extends Property<V>> property;

    /**
     * Creates the metadata.
     *
     * @param name         the CSS name
     * @param converter    the converter of the value
     * @param initialValue the value without a rule
     * @param property     gives the property of a node
     */
    public PropertyMetaData(String name, StyleConverter<?, V> converter, V initialValue,
                            Function<S, ? extends Property<V>> property) {
        super(name, converter, initialValue);
        this.property = property;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isSettable(S node) {
        return !property.apply(node).isBound();
    }

    /** {@inheritDoc} */
    @Override
    @SuppressWarnings("unchecked")
    public StyleableProperty<V> getStyleableProperty(S node) {
        return (StyleableProperty<V>) property.apply(node);
    }
}
