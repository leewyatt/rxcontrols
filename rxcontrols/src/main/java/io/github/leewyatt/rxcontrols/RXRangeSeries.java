package io.github.leewyatt.rxcontrols;

import javafx.beans.Observable;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.paint.Color;

import java.util.Collections;
import java.util.List;

/**
 * Ranges of an {@link RXCartesianChart}, each from a low to a high value, such as the lowest
 * and the highest temperature of a day. The {@linkplain #getValues() values} are the high
 * ends. A range with a missing end is not drawn.
 */
public class RXRangeSeries extends RXCartesianSeries {

    /**
     * How a range is drawn.
     */
    public enum Shape {

        /** A bar with round ends. */
        BAR,

        /** Two dots with a line between them. */
        DUMBBELL
    }

    private final ObservableList<Number> lowValues = FXCollections.observableArrayList();

    /**
     * Creates an empty series without a name.
     */
    public RXRangeSeries() {
        this(null);
    }

    /**
     * Creates a series in the theme color of its position.
     *
     * @param name the name
     */
    public RXRangeSeries(String name) {
        super(name);
    }

    /**
     * Creates a series in the theme color of its position.
     *
     * @param name       the name
     * @param lowValues  the low ends; {@code null} stands for a missing one
     * @param highValues the high ends; {@code null} stands for a missing one
     */
    public RXRangeSeries(String name, List<? extends Number> lowValues, List<? extends Number> highValues) {
        this(name);
        this.lowValues.setAll(lowValues);
        getValues().setAll(highValues);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        Collections.addAll(observables, lowValues, lowColor, shape);
        return observables;
    }

    // ==================== Low values ====================

    /**
     * Returns the low ends of the ranges, in the order of the categories.
     *
     * @return the live list
     */
    public final ObservableList<Number> getLowValues() {
        return lowValues;
    }

    // ==================== Low color ====================

    private final ObjectProperty<Color> lowColor = new SimpleObjectProperty<>(this, "lowColor");

    /**
     * The color of the lower end, from which the range blends into its
     * {@link #colorProperty() color}. {@code null}, the default, is the same color, a little
     * lighter.
     *
     * @return the low-color property
     */
    public final ObjectProperty<Color> lowColorProperty() {
        return lowColor;
    }

    /**
     * Returns the color of the lower end.
     *
     * @return the color of the lower end, or {@code null}
     */
    public final Color getLowColor() {
        return lowColor.get();
    }

    /**
     * Sets the color of the lower end.
     *
     * @param value the color of the lower end, or {@code null}
     */
    public final void setLowColor(Color value) {
        lowColor.set(value);
    }

    // ==================== Shape ====================

    private final ObjectProperty<Shape> shape = new SimpleObjectProperty<>(this, "shape", Shape.BAR);

    /**
     * How a range is drawn. The initial value is {@link Shape#BAR}, which {@code null} stands
     * for, too.
     *
     * @return the shape property
     */
    public final ObjectProperty<Shape> shapeProperty() {
        return shape;
    }

    /**
     * Returns how a range is drawn.
     *
     * @return how a range is drawn
     */
    public final Shape getShape() {
        return shape.get();
    }

    /**
     * Sets how a range is drawn.
     *
     * @param value how a range is drawn
     */
    public final void setShape(Shape value) {
        shape.set(value);
    }
}
