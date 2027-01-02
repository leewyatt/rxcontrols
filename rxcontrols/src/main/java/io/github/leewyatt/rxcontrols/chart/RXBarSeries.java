package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.List;

/**
 * Bars of an {@link RXCartesianChart} that start at zero. A missing value has no bar.
 */
public class RXBarSeries extends RXCartesianSeries {

    /**
     * Creates an empty series without a name.
     */
    public RXBarSeries() {
        this(null);
    }

    /**
     * Creates a series.
     *
     * @param name   the name
     * @param values the values; {@code null} stands for a missing one
     */
    public RXBarSeries(String name, Number... values) {
        super(name, values);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        observables.add(stackGroup);
        return observables;
    }

    // ==================== Stack group ====================

    private final StringProperty stackGroup = new SimpleStringProperty(this, "stackGroup");

    /**
     * The stack the series belongs to. Bar series with the same group and the same axis are piled
     * up in the order of the data, positive values up and negative ones down from zero.
     * {@code null}, the default, is no stack: the bars stand side by side.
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
