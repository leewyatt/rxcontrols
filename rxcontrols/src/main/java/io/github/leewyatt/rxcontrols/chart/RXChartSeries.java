package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.List;

/**
 * A named row of values, one for each category of the chart: the outline of an
 * {@link RXRadarChart}, a row of an {@link RXHeatmapChart} or a band of an {@link RXStreamChart}.
 * The series of an {@link RXCartesianChart} derive from it.
 */
public class RXChartSeries extends RXChartElement {

    /**
     * Creates an empty series without a name.
     */
    public RXChartSeries() {
        this(null);
    }

    /**
     * Creates a series.
     *
     * @param name   the name
     * @param values the values; {@code null} stands for a missing one
     */
    public RXChartSeries(String name, Number... values) {
        super(name);
        this.values.setAll(values);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        observables.add(values);
        return observables;
    }

    // ==================== Values ====================

    private final ObservableList<Number> values = FXCollections.observableArrayList();

    /**
     * Returns the values, in the order of the categories. {@code null} and {@code NaN} stand
     * for a missing value; values beyond the last category are ignored.
     *
     * @return the live list
     */
    public final ObservableList<Number> getValues() {
        return values;
    }
}
