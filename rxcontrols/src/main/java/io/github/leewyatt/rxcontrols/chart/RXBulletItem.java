package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;

import java.util.List;

/**
 * An item of an {@link RXBulletChart}: a value and its target.
 */
public class RXBulletItem extends RXChartItem {

    /**
     * Creates an item without a name, a value and a target.
     */
    public RXBulletItem() {
    }

    /**
     * Creates an item.
     *
     * @param name   the name
     * @param value  the value
     * @param target the value to reach
     */
    public RXBulletItem(String name, double value, double target) {
        super(name, value);
        setTarget(target);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        observables.add(target);
        return observables;
    }

    // ==================== Target ====================

    private final DoubleProperty target = new SimpleDoubleProperty(this, "target", Double.NaN);

    /**
     * The value to reach. {@code NaN}, the initial value, stands for no target.
     *
     * @return the target property
     */
    public final DoubleProperty targetProperty() {
        return target;
    }

    /**
     * Returns the value to reach.
     *
     * @return the value to reach, or {@code NaN}
     */
    public final double getTarget() {
        return target.get();
    }

    /**
     * Sets the value to reach.
     *
     * @param value the value to reach, or {@code NaN}
     */
    public final void setTarget(double value) {
        target.set(value);
    }
}
