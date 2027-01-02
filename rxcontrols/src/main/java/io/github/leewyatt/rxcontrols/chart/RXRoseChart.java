package io.github.leewyatt.rxcontrols.chart;

import javafx.beans.value.WritableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.StyleableProperty;

/**
 * Compares amounts as the petals of a rose: all have the same angle, and the area of a petal
 * shows its value. It suits a few items of similar size, above all those that come round again,
 * such as the months of a year or the points of the compass. For shares of a whole, use a
 * {@link RXDonutChart}.
 *
 * <pre>{@code
 * RXRoseChart chart = new RXRoseChart(
 *         new RXChartItem("Spring", 420),
 *         new RXChartItem("Summer", 610),
 *         new RXChartItem("Autumn", 380),
 *         new RXChartItem("Winter", 240));
 * }</pre>
 *
 * <p>An item whose value is 0, negative or {@code NaN} has no petal but keeps its place, so that
 * the others stay where they are. An item that is not visible gives its place away.</p>
 *
 * <p>The {@link #holeRatioProperty() hole ratio} is initially 0.15. The total shows once the hole
 * has room for it.</p>
 */
public class RXRoseChart extends RXDonutChart {

    private static final String DEFAULT_STYLE_CLASS = "rx-rose-chart";
    private static final double DEFAULT_HOLE_RATIO = 0.15;

    /**
     * Creates an empty chart.
     */
    public RXRoseChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param items the items
     */
    public RXRoseChart(RXChartItem... items) {
        this(FXCollections.observableArrayList(items));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the items
     */
    @SuppressWarnings("unchecked")
    public RXRoseChart(ObservableList<RXChartItem> data) {
        super(data, true);
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // Another default, not a value of the application: style sheets may still replace it.
        ((StyleableProperty<Number>) (WritableValue<Number>) holeRatioProperty())
                .applyStyle(null, DEFAULT_HOLE_RATIO);
    }
}
