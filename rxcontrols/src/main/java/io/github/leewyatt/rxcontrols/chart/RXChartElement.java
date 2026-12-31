package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * Something a chart draws: an {@link RXChartItem} with one value, an {@link RXChartSeries} with a
 * row of values, or an {@link RXChartLink} between two {@linkplain RXChartNode nodes}.
 */
public abstract class RXChartElement {

    RXChartElement(String name) {
        setName(name);
    }

    /**
     * Returns everything a chart has to watch.
     */
    List<Observable> observables() {
        return new ArrayList<>(List.of(name, color, visible));
    }

    // ==================== Name ====================

    private final StringProperty name = new SimpleStringProperty(this, "name");

    /**
     * The name shown in the legend, the tooltip and, where the chart has them, the labels.
     * {@code null} is shown as an empty text.
     *
     * @return the name property
     */
    public final StringProperty nameProperty() {
        return name;
    }

    /**
     * Returns the name.
     *
     * @return the name, or {@code null}
     */
    public final String getName() {
        return name.get();
    }

    /**
     * Sets the name.
     *
     * @param value the name, or {@code null}
     */
    public final void setName(String value) {
        name.set(value);
    }

    // ==================== Color ====================

    private final ObjectProperty<Color> color = new SimpleObjectProperty<>(this, "color");

    /**
     * The color. {@code null}, the default, takes the theme color of the position in the
     * data, {@code -rx-chart-color-1} to {@code -rx-chart-color-8}; it stays the same when
     * other elements are switched off.
     *
     * @return the color property
     */
    public final ObjectProperty<Color> colorProperty() {
        return color;
    }

    /**
     * Returns the color.
     *
     * @return the color, or {@code null}
     */
    public final Color getColor() {
        return color.get();
    }

    /**
     * Sets the color.
     *
     * @param value the color, or {@code null}
     */
    public final void setColor(Color value) {
        color.set(value);
    }

    // ==================== Visible ====================

    private final BooleanProperty visible = new SimpleBooleanProperty(this, "visible", true);

    /**
     * Whether the chart draws the element. A click on its legend entry switches it. Ranges,
     * stacks and shares are worked out from the visible elements only. The initial value is
     * {@code true}.
     *
     * @return the visible property
     */
    public final BooleanProperty visibleProperty() {
        return visible;
    }

    /**
     * Returns whether the chart draws the element.
     *
     * @return {@code true} if the chart draws the element
     */
    public final boolean isVisible() {
        return visible.get();
    }

    /**
     * Sets whether the chart draws the element.
     *
     * @param value whether the chart draws the element
     */
    public final void setVisible(boolean value) {
        visible.set(value);
    }
}
