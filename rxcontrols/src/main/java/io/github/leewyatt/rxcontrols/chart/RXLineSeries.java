package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.Collections;
import java.util.List;

/**
 * A line of an {@link RXCartesianChart}, with or without a filled area. A missing value
 * breaks the line; in a stack it counts as 0.
 */
public class RXLineSeries extends RXCartesianSeries {

    /**
     * Creates an empty series without a name.
     */
    public RXLineSeries() {
        this(null);
    }

    /**
     * Creates a series.
     *
     * @param name   the name
     * @param values the values; {@code null} stands for a missing one
     */
    public RXLineSeries(String name, Number... values) {
        super(name, values);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        Collections.addAll(observables, smooth, areaVisible, symbolsVisible, dashed, stackGroup);
        return observables;
    }

    // ==================== Smooth ====================

    private final BooleanProperty smooth = new SimpleBooleanProperty(this, "smooth", true);

    /**
     * Whether the line is a curve through the points. The curve never leaves the range between
     * two neighboring values. The initial value is {@code true}.
     *
     * @return the smooth property
     */
    public final BooleanProperty smoothProperty() {
        return smooth;
    }

    /**
     * Returns whether the line is a curve.
     *
     * @return {@code true} if the line is a curve
     */
    public final boolean isSmooth() {
        return smooth.get();
    }

    /**
     * Sets whether the line is a curve.
     *
     * @param value whether the line is a curve
     */
    public final void setSmooth(boolean value) {
        smooth.set(value);
    }

    // ==================== Area visible ====================

    private final BooleanProperty areaVisible = new SimpleBooleanProperty(this, "areaVisible");

    /**
     * Whether the area between the line and zero, or the series below in a stack, is filled. In a
     * stack, a click on the area is a click on the series; other areas may lie over each other, so
     * there only the line is. The initial value is {@code false}.
     *
     * @return the area-visible property
     */
    public final BooleanProperty areaVisibleProperty() {
        return areaVisible;
    }

    /**
     * Returns whether the area below the line is filled.
     *
     * @return {@code true} if the area below the line is filled
     */
    public final boolean isAreaVisible() {
        return areaVisible.get();
    }

    /**
     * Sets whether the area below the line is filled.
     *
     * @param value whether the area below the line is filled
     */
    public final void setAreaVisible(boolean value) {
        areaVisible.set(value);
    }

    // ==================== Symbols visible ====================

    private final BooleanProperty symbolsVisible = new SimpleBooleanProperty(this, "symbolsVisible");

    /**
     * Whether every point has a dot. The points of the category under the pointer have one in any
     * case. The initial value is {@code false}.
     *
     * @return the symbols-visible property
     */
    public final BooleanProperty symbolsVisibleProperty() {
        return symbolsVisible;
    }

    /**
     * Returns whether every point has a dot.
     *
     * @return {@code true} if every point has a dot
     */
    public final boolean isSymbolsVisible() {
        return symbolsVisible.get();
    }

    /**
     * Sets whether every point has a dot.
     *
     * @param value whether every point has a dot
     */
    public final void setSymbolsVisible(boolean value) {
        symbolsVisible.set(value);
    }

    // ==================== Dashed ====================

    private final BooleanProperty dashed = new SimpleBooleanProperty(this, "dashed");

    /**
     * Whether the line is dashed, for example for a previous period or a forecast. The initial
     * value is {@code false}.
     *
     * @return the dashed property
     */
    public final BooleanProperty dashedProperty() {
        return dashed;
    }

    /**
     * Returns whether the line is dashed.
     *
     * @return {@code true} if the line is dashed
     */
    public final boolean isDashed() {
        return dashed.get();
    }

    /**
     * Sets whether the line is dashed.
     *
     * @param value whether the line is dashed
     */
    public final void setDashed(boolean value) {
        dashed.set(value);
    }

    // ==================== Stack group ====================

    private final StringProperty stackGroup = new SimpleStringProperty(this, "stackGroup");

    /**
     * The stack the series belongs to. Line series with the same group and the same axis are
     * piled up in the order of the data. {@code null}, the default, is no stack.
     *
     * @return the stack-group property
     */
    public final StringProperty stackGroupProperty() {
        return stackGroup;
    }

    /**
     * Returns the stack the series belongs to.
     *
     * @return the stack the series belongs to, or {@code null}
     */
    public final String getStackGroup() {
        return stackGroup.get();
    }

    /**
     * Sets the stack the series belongs to.
     *
     * @param value the stack the series belongs to, or {@code null}
     */
    public final void setStackGroup(String value) {
        stackGroup.set(value);
    }
}
