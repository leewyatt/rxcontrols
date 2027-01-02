package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.CartesianPlot;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.geometry.Orientation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Draws lines, areas, bars, ranges and waterfalls over common categories, also mixed in one
 * chart, side by side or stacked, and with a second value axis.
 *
 * <pre>{@code
 * RXBarSeries visits = new RXBarSeries("Visits", 43, 59, 48, 76);
 * RXLineSeries rate = new RXLineSeries("Conversion", 11, 23, 19, 27);
 * rate.setSecondaryAxis(true);
 *
 * RXCartesianChart chart = new RXCartesianChart(visits, rate);
 * chart.getCategories().setAll("Jan", "Feb", "Mar", "Apr");
 * }</pre>
 *
 * <p>The values of a series belong to the categories in their order. If the first categories
 * are removed and new ones added at the end, as with live data, the chart moves on sideways
 * instead of changing every value.</p>
 *
 * <p>The secondary axis shows while a visible series uses it. Both axes range on their own;
 * the secondary one takes over the number of intervals, so its ticks are on the grid. If only
 * the secondary axis has a set range, the value axis takes over its intervals instead. If both
 * have one, choose tick units with the same number of intervals.</p>
 */
public class RXCartesianChart extends RXChart<RXCartesianSeries> {

    private static final String DEFAULT_STYLE_CLASS = "rx-cartesian-chart";
    private static final double DEFAULT_MAX_BAR_WIDTH = 24.0;
    private static final double DEFAULT_BAR_GAP = 4.0;
    private static final double DEFAULT_BAR_RADIUS = 4.0;

    private final ObservableList<String> categories = FXCollections.observableArrayList();
    private final RXValueAxis valueAxis = new RXValueAxis();
    private final RXValueAxis secondaryAxis = new RXValueAxis();

    /**
     * Creates an empty chart.
     */
    public RXCartesianChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param series the series
     */
    public RXCartesianChart(RXCartesianSeries... series) {
        this(FXCollections.observableArrayList(series));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the series
     */
    public RXCartesianChart(ObservableList<RXCartesianSeries> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        InvalidationListener listener = observable -> refresh();
        categories.addListener(listener);
        valueAxis.observables().forEach(observable -> observable.addListener(listener));
        secondaryAxis.observables().forEach(observable -> observable.addListener(listener));
        setData(data);
        setPlot(new CartesianPlot(this, context()));
    }

    // ==================== Axes ====================

    /**
     * Returns the names of the categories. Without any, the chart has as many unnamed ones as
     * the longest series has values.
     *
     * @return the live list
     */
    public final ObservableList<String> getCategories() {
        return categories;
    }

    /**
     * Returns the settings of the value axis.
     *
     * @return the axis
     */
    public final RXValueAxis getValueAxis() {
        return valueAxis;
    }

    /**
     * Returns the settings of the second value axis, on the opposite side. It is used by the
     * series with {@link RXCartesianSeries#secondaryAxisProperty() secondaryAxis}.
     *
     * @return the axis
     */
    public final RXValueAxis getSecondaryAxis() {
        return secondaryAxis;
    }

    // ==================== Orientation ====================

    private final ObjectProperty<Orientation> orientation = new SimpleStyleableObjectProperty<>(
            StyleableProperties.ORIENTATION, this, "orientation", Orientation.VERTICAL) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The direction of the values. {@link Orientation#VERTICAL}, the initial value, draws upright
     * bars above the categories; {@link Orientation#HORIZONTAL} draws lying bars with the
     * categories from top to bottom. {@code null} is drawn like the initial value.
     *
     * @return the orientation property
     */
    public final ObjectProperty<Orientation> orientationProperty() {
        return orientation;
    }

    /**
     * Returns the direction of the values.
     *
     * @return the direction of the values
     */
    public final Orientation getOrientation() {
        return orientation.get();
    }

    /**
     * Sets the direction of the values.
     *
     * @param value the direction of the values
     */
    public final void setOrientation(Orientation value) {
        orientation.set(value);
    }

    // ==================== Max bar width ====================

    private final DoubleProperty maxBarWidth = new SimpleStyleableDoubleProperty(
            StyleableProperties.MAX_BAR_WIDTH, this, "maxBarWidth", DEFAULT_MAX_BAR_WIDTH) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The largest width of a bar in pixels. Bars are thinner where a category has less room. The
     * initial value is 24.
     *
     * @return the max-bar-width property
     */
    public final DoubleProperty maxBarWidthProperty() {
        return maxBarWidth;
    }

    /**
     * Returns the largest width of a bar.
     *
     * @return the largest width of a bar in pixels
     */
    public final double getMaxBarWidth() {
        return maxBarWidth.get();
    }

    /**
     * Sets the largest width of a bar.
     *
     * @param value the largest width of a bar in pixels
     */
    public final void setMaxBarWidth(double value) {
        maxBarWidth.set(value);
    }

    // ==================== Bar gap ====================

    private final DoubleProperty barGap = new SimpleStyleableDoubleProperty(
            StyleableProperties.BAR_GAP, this, "barGap", DEFAULT_BAR_GAP) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The distance between the bars of a category in pixels. It shrinks with the bars. The
     * initial value is 4.
     *
     * @return the bar-gap property
     */
    public final DoubleProperty barGapProperty() {
        return barGap;
    }

    /**
     * Returns the distance between the bars of a category.
     *
     * @return the distance between the bars of a category in pixels
     */
    public final double getBarGap() {
        return barGap.get();
    }

    /**
     * Sets the distance between the bars of a category.
     *
     * @param value the distance between the bars of a category in pixels
     */
    public final void setBarGap(double value) {
        barGap.set(value);
    }

    // ==================== Bar radius ====================

    private final DoubleProperty barRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.BAR_RADIUS, this, "barRadius", DEFAULT_BAR_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners at the free end of a bar in pixels, at most half its width. The
     * initial value is 4.
     *
     * @return the bar-radius property
     */
    public final DoubleProperty barRadiusProperty() {
        return barRadius;
    }

    /**
     * Returns the radius of the corners of the bars.
     *
     * @return the radius of the corners of the bars in pixels
     */
    public final double getBarRadius() {
        return barRadius.get();
    }

    /**
     * Sets the radius of the corners of the bars.
     *
     * @param value the radius of the corners of the bars in pixels
     */
    public final void setBarRadius(double value) {
        barRadius.set(value);
    }

    // ==================== Grid lines visible ====================

    private final BooleanProperty gridLinesVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.GRID_LINES_VISIBLE, this, "gridLinesVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether a line runs across the chart at every tick. If the two axes have a set range with
     * different ticks, the lines are at those of the value axis. The initial value is {@code true}.
     *
     * @return the grid-lines-visible property
     */
    public final BooleanProperty gridLinesVisibleProperty() {
        return gridLinesVisible;
    }

    /**
     * Returns whether a line runs across the chart at every tick.
     *
     * @return {@code true} if a line runs across the chart at every tick
     */
    public final boolean isGridLinesVisible() {
        return gridLinesVisible.get();
    }

    /**
     * Sets whether a line runs across the chart at every tick.
     *
     * @param value whether a line runs across the chart at every tick
     */
    public final void setGridLinesVisible(boolean value) {
        gridLinesVisible.set(value);
    }

    // ==================== Category labels visible ====================

    private final BooleanProperty categoryLabelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.CATEGORY_LABELS_VISIBLE, this, "categoryLabelsVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the categories are named along their axis. Where not all names fit, every second,
     * third or further one is left out. The initial value is {@code true}.
     *
     * @return the category-labels-visible property
     */
    public final BooleanProperty categoryLabelsVisibleProperty() {
        return categoryLabelsVisible;
    }

    /**
     * Returns whether the categories are named along their axis.
     *
     * @return {@code true} if the categories are named along their axis
     */
    public final boolean isCategoryLabelsVisible() {
        return categoryLabelsVisible.get();
    }

    /**
     * Sets whether the categories are named along their axis.
     *
     * @param value whether the categories are named along their axis
     */
    public final void setCategoryLabelsVisible(boolean value) {
        categoryLabelsVisible.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXCartesianChart, Orientation> ORIENTATION = new PropertyMetaData<>(
                "-fx-orientation", StyleConverter.getEnumConverter(Orientation.class), Orientation.VERTICAL,
                RXCartesianChart::orientationProperty);

        private static final CssMetaData<RXCartesianChart, Number> MAX_BAR_WIDTH = new PropertyMetaData<>(
                "-rx-max-bar-width", StyleConverter.getSizeConverter(), DEFAULT_MAX_BAR_WIDTH,
                RXCartesianChart::maxBarWidthProperty);

        private static final CssMetaData<RXCartesianChart, Number> BAR_GAP = new PropertyMetaData<>(
                "-fx-bar-gap", StyleConverter.getSizeConverter(), DEFAULT_BAR_GAP, RXCartesianChart::barGapProperty);

        private static final CssMetaData<RXCartesianChart, Number> BAR_RADIUS = new PropertyMetaData<>(
                "-rx-bar-radius", StyleConverter.getSizeConverter(), DEFAULT_BAR_RADIUS,
                RXCartesianChart::barRadiusProperty);

        private static final CssMetaData<RXCartesianChart, Boolean> GRID_LINES_VISIBLE = new PropertyMetaData<>(
                "-rx-grid-lines-visible", StyleConverter.getBooleanConverter(), true,
                RXCartesianChart::gridLinesVisibleProperty);

        private static final CssMetaData<RXCartesianChart, Boolean> CATEGORY_LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-category-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXCartesianChart::categoryLabelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, ORIENTATION, MAX_BAR_WIDTH, BAR_GAP, BAR_RADIUS, GRID_LINES_VISIBLE,
                    CATEGORY_LABELS_VISIBLE);
            return List.copyOf(styleables);
        }
    }

    /**
     * Returns the CSS metadata of this class, including that of its superclass.
     *
     * @return the metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /** {@inheritDoc} */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }
}
