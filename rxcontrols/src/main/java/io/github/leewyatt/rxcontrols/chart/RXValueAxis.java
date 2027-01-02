package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.StringConverter;

import java.util.List;

/**
 * The settings of a value axis of an {@link RXCartesianChart}. The names are those of the
 * JavaFX {@link javafx.scene.chart.NumberAxis}, but this is not a node: the chart draws the
 * axis, so that it can move together with the data.
 */
public final class RXValueAxis {

    RXValueAxis() {
    }

    /**
     * Returns everything the chart has to watch.
     */
    List<Observable> observables() {
        return List.of(label, autoRanging, forceZeroInRange, lowerBound, upperBound, tickUnit, tickLabelsVisible,
                tickLabelFormatter);
    }

    // ==================== Label ====================

    private final StringProperty label = new SimpleStringProperty(this, "label");

    /**
     * The text above the axis, such as the unit. {@code null}, the default, and an empty text
     * show nothing.
     *
     * @return the label property
     */
    public final StringProperty labelProperty() {
        return label;
    }

    /**
     * Returns the text above the axis.
     *
     * @return the text above the axis, or {@code null}
     */
    public final String getLabel() {
        return label.get();
    }

    /**
     * Sets the text above the axis.
     *
     * @param value the text above the axis, or {@code null}
     */
    public final void setLabel(String value) {
        label.set(value);
    }

    // ==================== Auto ranging ====================

    private final BooleanProperty autoRanging = new SimpleBooleanProperty(this, "autoRanging", true);

    /**
     * Whether the range follows the visible series, with round tick labels. Otherwise it is the
     * one from {@link #lowerBoundProperty() lowerBound} to
     * {@link #upperBoundProperty() upperBound}. The initial value is {@code true}.
     *
     * @return the auto-ranging property
     */
    public final BooleanProperty autoRangingProperty() {
        return autoRanging;
    }

    /**
     * Returns whether the range follows the visible series.
     *
     * @return {@code true} if the range follows the visible series
     */
    public final boolean isAutoRanging() {
        return autoRanging.get();
    }

    /**
     * Sets whether the range follows the visible series.
     *
     * @param value whether the range follows the visible series
     */
    public final void setAutoRanging(boolean value) {
        autoRanging.set(value);
    }

    // ==================== Force zero in range ====================

    private final BooleanProperty forceZeroInRange = new SimpleBooleanProperty(this, "forceZeroInRange", true);

    /**
     * Whether the automatic range always includes zero. The initial value is {@code true}. Bars
     * are only comparable with it; without it they start at the end of the axis.
     *
     * @return the force-zero-in-range property
     */
    public final BooleanProperty forceZeroInRangeProperty() {
        return forceZeroInRange;
    }

    /**
     * Returns whether the automatic range always includes zero.
     *
     * @return {@code true} if the automatic range always includes zero
     */
    public final boolean isForceZeroInRange() {
        return forceZeroInRange.get();
    }

    /**
     * Sets whether the automatic range always includes zero.
     *
     * @param value whether the automatic range always includes zero
     */
    public final void setForceZeroInRange(boolean value) {
        forceZeroInRange.set(value);
    }

    // ==================== Lower bound ====================

    private final DoubleProperty lowerBound = new SimpleDoubleProperty(this, "lowerBound");

    /**
     * The lowest value of the axis while it is not {@link #autoRangingProperty() autoRanging}.
     * The initial value is 0.
     *
     * @return the lower-bound property
     */
    public final DoubleProperty lowerBoundProperty() {
        return lowerBound;
    }

    /**
     * Returns the lowest value.
     *
     * @return the lowest value
     */
    public final double getLowerBound() {
        return lowerBound.get();
    }

    /**
     * Sets the lowest value.
     *
     * @param value the lowest value
     */
    public final void setLowerBound(double value) {
        lowerBound.set(value);
    }

    // ==================== Upper bound ====================

    private final DoubleProperty upperBound = new SimpleDoubleProperty(this, "upperBound", 100.0);

    /**
     * The highest value of the axis while it is not {@link #autoRangingProperty() autoRanging}.
     * The initial value is 100. Where it is not higher than the lower bound, the range follows
     * the series.
     *
     * @return the upper-bound property
     */
    public final DoubleProperty upperBoundProperty() {
        return upperBound;
    }

    /**
     * Returns the highest value.
     *
     * @return the highest value
     */
    public final double getUpperBound() {
        return upperBound.get();
    }

    /**
     * Sets the highest value.
     *
     * @param value the highest value
     */
    public final void setUpperBound(double value) {
        upperBound.set(value);
    }

    // ==================== Tick unit ====================

    private final DoubleProperty tickUnit = new SimpleDoubleProperty(this, "tickUnit");

    /**
     * The distance between two tick labels while the axis is not
     * {@link #autoRangingProperty() autoRanging}. With 0, the default, the axis chooses a round
     * one.
     *
     * @return the tick-unit property
     */
    public final DoubleProperty tickUnitProperty() {
        return tickUnit;
    }

    /**
     * Returns the distance between two tick labels.
     *
     * @return the distance between two tick labels
     */
    public final double getTickUnit() {
        return tickUnit.get();
    }

    /**
     * Sets the distance between two tick labels.
     *
     * @param value the distance between two tick labels
     */
    public final void setTickUnit(double value) {
        tickUnit.set(value);
    }

    // ==================== Tick labels visible ====================

    private final BooleanProperty tickLabelsVisible = new SimpleBooleanProperty(this, "tickLabelsVisible", true);

    /**
     * Whether the axis has tick labels. The initial value is {@code true}.
     *
     * @return the tick-labels-visible property
     */
    public final BooleanProperty tickLabelsVisibleProperty() {
        return tickLabelsVisible;
    }

    /**
     * Returns whether the axis has tick labels.
     *
     * @return {@code true} if the axis has tick labels
     */
    public final boolean isTickLabelsVisible() {
        return tickLabelsVisible.get();
    }

    /**
     * Sets whether the axis has tick labels.
     *
     * @param value whether the axis has tick labels
     */
    public final void setTickLabelsVisible(boolean value) {
        tickLabelsVisible.set(value);
    }

    // ==================== Tick label formatter ====================

    private final ObjectProperty<StringConverter<Number>> tickLabelFormatter =
            new SimpleObjectProperty<>(this, "tickLabelFormatter");

    /**
     * Gives the texts of the tick labels. Only {@code toString} is used; {@code fromString} is
     * never called. With {@code null}, the default, they are numbers in the format of the default
     * locale.
     *
     * @return the tick-label-formatter property
     */
    public final ObjectProperty<StringConverter<Number>> tickLabelFormatterProperty() {
        return tickLabelFormatter;
    }

    /**
     * Returns what gives the texts of the tick labels.
     *
     * @return what gives the texts of the tick labels, or {@code null}
     */
    public final StringConverter<Number> getTickLabelFormatter() {
        return tickLabelFormatter.get();
    }

    /**
     * Sets what gives the texts of the tick labels.
     *
     * @param value what gives the texts of the tick labels, or {@code null}
     */
    public final void setTickLabelFormatter(StringConverter<Number> value) {
        tickLabelFormatter.set(value);
    }
}
