package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * A series of an {@link RXCartesianChart}. Its kind decides how it is drawn:
 * {@link RXLineSeries}, {@link RXBarSeries}, {@link RXRangeSeries} or {@link RXWaterfallSeries}.
 * One chart can hold all of them.
 */
public abstract class RXCartesianSeries extends RXChartSeries {

    RXCartesianSeries(String name, Number... values) {
        super(name, values);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        Collections.addAll(observables, secondaryAxis, valueLabelsVisible, valueTextFactory);
        return observables;
    }

    // ==================== Secondary axis ====================

    private final BooleanProperty secondaryAxis = new SimpleBooleanProperty(this, "secondaryAxis");

    /**
     * Whether the values are read off the
     * {@link RXCartesianChart#getSecondaryAxis() secondary axis} instead of the
     * {@link RXCartesianChart#getValueAxis() value axis}. The initial value is {@code false}.
     *
     * @return the secondary-axis property
     */
    public final BooleanProperty secondaryAxisProperty() {
        return secondaryAxis;
    }

    /**
     * Returns whether the values are read off the secondary axis.
     *
     * @return {@code true} if the values are read off the secondary axis
     */
    public final boolean isSecondaryAxis() {
        return secondaryAxis.get();
    }

    /**
     * Sets whether the values are read off the secondary axis.
     *
     * @param value whether the values are read off the secondary axis
     */
    public final void setSecondaryAxis(boolean value) {
        secondaryAxis.set(value);
    }

    // ==================== Value labels visible ====================

    private final BooleanProperty valueLabelsVisible = new SimpleBooleanProperty(this, "valueLabelsVisible");

    /**
     * Whether every value stands next to its mark, or inside it in a stack. A label without
     * enough room is left out. The initial value is {@code false}.
     *
     * @return the value-labels-visible property
     */
    public final BooleanProperty valueLabelsVisibleProperty() {
        return valueLabelsVisible;
    }

    /**
     * Returns whether every value stands next to its mark.
     *
     * @return {@code true} if every value stands next to its mark
     */
    public final boolean isValueLabelsVisible() {
        return valueLabelsVisible.get();
    }

    /**
     * Sets whether every value stands next to its mark.
     *
     * @param value whether every value stands next to its mark
     */
    public final void setValueLabelsVisible(boolean value) {
        valueLabelsVisible.set(value);
    }

    // ==================== Value text factory ====================

    private final ObjectProperty<Function<Number, String>> valueTextFactory =
            new SimpleObjectProperty<>(this, "valueTextFactory");

    /**
     * Gives the text of a value in the tooltip and the value labels; it must not return
     * {@code null}. With {@code null}, the default, it is the one of the
     * {@linkplain RXChart#valueTextFactoryProperty() chart}, or else the
     * {@linkplain RXValueAxis#tickLabelFormatterProperty() tick label} of the axis.
     *
     * @return the value-text-factory property
     */
    public final ObjectProperty<Function<Number, String>> valueTextFactoryProperty() {
        return valueTextFactory;
    }

    /**
     * Returns what gives the text of a value.
     *
     * @return what gives the text of a value, or {@code null}
     */
    public final Function<Number, String> getValueTextFactory() {
        return valueTextFactory.get();
    }

    /**
     * Sets what gives the text of a value.
     *
     * @param value what gives the text of a value, or {@code null}
     */
    public final void setValueTextFactory(Function<Number, String> value) {
        valueTextFactory.set(value);
    }
}
