package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;
import javafx.scene.paint.Color;

import java.util.Collections;
import java.util.List;

/**
 * Shows in an {@link RXCartesianChart} how a number grows and shrinks step by step. The values
 * are the changes; each bar starts where the one before it ended. The categories in
 * {@link #getTotalIndices() totalIndices} show the total reached so far instead, as a bar from
 * zero.
 *
 * <pre>{@code
 * RXWaterfallSeries profit = new RXWaterfallSeries("Profit", 820, -310, 140, -95, null);
 * profit.getTotalIndices().add(4);
 * RXCartesianChart chart = new RXCartesianChart(profit);
 * chart.getCategories().setAll("Sales", "Costs", "Services", "Taxes", "Profit");
 * }</pre>
 *
 * <p>The totals have the color of the series. A missing value leaves a gap and does not change
 * the total.</p>
 */
public class RXWaterfallSeries extends RXCartesianSeries {

    private final ObservableSet<Integer> totalIndices = FXCollections.observableSet();

    /**
     * Creates an empty series without a name.
     */
    public RXWaterfallSeries() {
        this(null);
    }

    /**
     * Creates a series.
     *
     * @param name   the name
     * @param values the changes; {@code null} stands for a missing one
     */
    public RXWaterfallSeries(String name, Number... values) {
        super(name, values);
    }

    @Override
    List<Observable> observables() {
        List<Observable> observables = super.observables();
        Collections.addAll(observables, totalIndices, increaseColor, decreaseColor, connectorsVisible, totalText);
        return observables;
    }

    // ==================== Total indices ====================

    /**
     * Returns the indices of the categories that show the total. Such a category needs no value,
     * {@code null} is enough. If it has one, the total becomes that value and the changes after
     * it go on from there, for example for an opening balance.
     *
     * @return the live set
     */
    public final ObservableSet<Integer> getTotalIndices() {
        return totalIndices;
    }

    // ==================== Increase color ====================

    private final ObjectProperty<Color> increaseColor = new SimpleObjectProperty<>(this, "increaseColor");

    /**
     * The color of the bars that go up. {@code null}, the default, takes the theme color
     * {@code -rx-chart-increase-color}.
     *
     * @return the increase-color property
     */
    public final ObjectProperty<Color> increaseColorProperty() {
        return increaseColor;
    }

    /**
     * Returns the color of the bars that go up.
     *
     * @return the color of the bars that go up, or {@code null}
     */
    public final Color getIncreaseColor() {
        return increaseColor.get();
    }

    /**
     * Sets the color of the bars that go up.
     *
     * @param value the color of the bars that go up, or {@code null}
     */
    public final void setIncreaseColor(Color value) {
        increaseColor.set(value);
    }

    // ==================== Decrease color ====================

    private final ObjectProperty<Color> decreaseColor = new SimpleObjectProperty<>(this, "decreaseColor");

    /**
     * The color of the bars that go down. {@code null}, the default, takes the theme color
     * {@code -rx-chart-decrease-color}.
     *
     * @return the decrease-color property
     */
    public final ObjectProperty<Color> decreaseColorProperty() {
        return decreaseColor;
    }

    /**
     * Returns the color of the bars that go down.
     *
     * @return the color of the bars that go down, or {@code null}
     */
    public final Color getDecreaseColor() {
        return decreaseColor.get();
    }

    /**
     * Sets the color of the bars that go down.
     *
     * @param value the color of the bars that go down, or {@code null}
     */
    public final void setDecreaseColor(Color value) {
        decreaseColor.set(value);
    }

    // ==================== Connectors visible ====================

    private final BooleanProperty connectorsVisible = new SimpleBooleanProperty(this, "connectorsVisible", true);

    /**
     * Whether a line leads from the end of each bar to the next one. The initial value is
     * {@code true}.
     *
     * @return the connectors-visible property
     */
    public final BooleanProperty connectorsVisibleProperty() {
        return connectorsVisible;
    }

    /**
     * Returns whether a line leads from the end of each bar to the next one.
     *
     * @return {@code true} if a line leads from the end of each bar to the next one
     */
    public final boolean isConnectorsVisible() {
        return connectorsVisible.get();
    }

    /**
     * Sets whether a line leads from the end of each bar to the next one.
     *
     * @param value whether a line leads from the end of each bar to the next one
     */
    public final void setConnectorsVisible(boolean value) {
        connectorsVisible.set(value);
    }

    // ==================== Total text ====================

    private final StringProperty totalText =
            new SimpleStringProperty(this, "totalText", Translations.text("RXWaterfallSeries.total"));

    /**
     * The name of the total reached so far, which the tooltip shows below a change. The initial
     * value comes from the translations; {@code null} and an empty text leave the place of the
     * name empty.
     *
     * @return the total-text property
     */
    public final StringProperty totalTextProperty() {
        return totalText;
    }

    /**
     * Returns the name of the total reached so far.
     *
     * @return the name of the total reached so far, or {@code null}
     */
    public final String getTotalText() {
        return totalText.get();
    }

    /**
     * Sets the name of the total reached so far.
     *
     * @param value the name of the total reached so far, or {@code null}
     */
    public final void setTotalText(String value) {
        totalText.set(value);
    }
}
