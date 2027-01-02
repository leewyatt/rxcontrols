package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.paint.Color;

import java.util.List;

/**
 * A named value of an {@link RXDonutChart}, {@link RXRadialBarChart}, {@link RXTreemapChart}
 * or {@link RXFunnelChart}. The chart follows changes of its properties, so the value can be
 * bound.
 */
public class RXChartItem extends RXChartElement {

    /**
     * Creates an item without a name and with the value 0.
     */
    public RXChartItem() {
        this(null, 0.0, null);
    }

    /**
     * Creates an item in the theme color of its position.
     *
     * @param name  the name
     * @param value the value
     */
    public RXChartItem(String name, double value) {
        this(name, value, null);
    }

    /**
     * Creates an item.
     *
     * @param name  the name
     * @param value the value
     * @param color the color, or {@code null} for the theme color of its position
     */
    public RXChartItem(String name, double value, Color color) {
        super(name);
        setValue(value);
        setColor(color);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        observables.add(value);
        return observables;
    }

    // ==================== Value ====================

    private final DoubleProperty value = new SimpleDoubleProperty(this, "value");

    /**
     * The value. Charts that show shares of a whole or a length from zero draw nothing for a
     * negative value or {@code NaN}.
     *
     * @return the value property
     */
    public final DoubleProperty valueProperty() {
        return value;
    }

    /**
     * Returns the value.
     *
     * @return the value
     */
    public final double getValue() {
        return value.get();
    }

    /**
     * Sets the value.
     *
     * @param value the value
     */
    public final void setValue(double value) {
        this.value.set(value);
    }
}
