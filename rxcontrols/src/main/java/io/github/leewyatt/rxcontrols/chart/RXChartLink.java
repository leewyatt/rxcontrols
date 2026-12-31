package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.paint.Color;

import java.util.Collections;
import java.util.List;

/**
 * A link of an {@link RXLinkChart}: an amount that goes from one node to another, such as the
 * passengers from one city to another. The nodes are given by their names; the same name is always
 * the same node. The chart follows changes of its properties, so the value can be bound.
 *
 * <p>The {@link #nameProperty() name} is optional and replaces the names of the two nodes in the
 * tooltip. Without a {@link #colorProperty() color} the link runs from the color of one node to
 * that of the other.</p>
 */
public class RXChartLink extends RXChartElement {

    /**
     * Creates a link without nodes and with the value 0.
     */
    public RXChartLink() {
        this(null, null, 0.0, null);
    }

    /**
     * Creates a link in the colors of its nodes.
     *
     * @param source the name of the node it starts at
     * @param target the name of the node it ends at
     * @param value  the value
     */
    public RXChartLink(String source, String target, double value) {
        this(source, target, value, null);
    }

    /**
     * Creates a link.
     *
     * @param source the name of the node it starts at
     * @param target the name of the node it ends at
     * @param value  the value
     * @param color  the color, or {@code null} for the colors of its nodes
     */
    public RXChartLink(String source, String target, double value, Color color) {
        super(null);
        setSource(source);
        setTarget(target);
        setValue(value);
        setColor(color);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        Collections.addAll(observables, source, target, value);
        return observables;
    }

    // ==================== Source ====================

    private final StringProperty source = new SimpleStringProperty(this, "source");

    /**
     * The name of the node the link starts at. A link without one is not drawn.
     *
     * @return the source property
     */
    public final StringProperty sourceProperty() {
        return source;
    }

    /**
     * Returns the name of the node the link starts at.
     *
     * @return the name of the node the link starts at, or {@code null}
     */
    public final String getSource() {
        return source.get();
    }

    /**
     * Sets the name of the node the link starts at.
     *
     * @param value the name of the node the link starts at, or {@code null}
     */
    public final void setSource(String value) {
        source.set(value);
    }

    // ==================== Target ====================

    private final StringProperty target = new SimpleStringProperty(this, "target");

    /**
     * The name of the node the link ends at. A link without one is not drawn.
     *
     * @return the target property
     */
    public final StringProperty targetProperty() {
        return target;
    }

    /**
     * Returns the name of the node the link ends at.
     *
     * @return the name of the node the link ends at, or {@code null}
     */
    public final String getTarget() {
        return target.get();
    }

    /**
     * Sets the name of the node the link ends at.
     *
     * @param value the name of the node the link ends at, or {@code null}
     */
    public final void setTarget(String value) {
        target.set(value);
    }

    // ==================== Value ====================

    private final DoubleProperty value = new SimpleDoubleProperty(this, "value");

    /**
     * The value, which the width of the link shows. A link whose value is 0, negative or not
     * finite is not drawn.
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
