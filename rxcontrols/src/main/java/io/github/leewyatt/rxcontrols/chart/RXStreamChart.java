package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.StreamPlot;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows how the parts of a whole come and go over time, as bands that flow around a line
 * through the middle, such as the plays of each music genre by month. The height of a band is
 * the value of its series.
 *
 * <pre>{@code
 * RXStreamChart chart = new RXStreamChart(
 *         new RXChartSeries("Pop", 32, 38, 45, 41, 36, 30),
 *         new RXChartSeries("Rock", 24, 22, 19, 23, 28, 31),
 *         new RXChartSeries("Jazz", 8, 9, 12, 16, 14, 11));
 * chart.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun");
 * }</pre>
 *
 * <p>The bands lie on top of each other in the order of the data. A missing, negative or
 * non-finite value counts as 0. The chart shows proportions and trends; where exact values
 * matter more, an {@link RXCartesianChart} is easier to read.</p>
 *
 * <p>If the first categories are removed and others are added at the end, the bands move on
 * sideways.</p>
 */
public class RXStreamChart extends RXChart<RXChartSeries> {

    private static final String DEFAULT_STYLE_CLASS = "rx-stream-chart";

    private final ObservableList<String> categories = FXCollections.observableArrayList();

    /**
     * Creates an empty chart.
     */
    public RXStreamChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param series the series
     */
    public RXStreamChart(RXChartSeries... series) {
        this(FXCollections.observableArrayList(series));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the series
     */
    public RXStreamChart(ObservableList<RXChartSeries> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        categories.addListener((InvalidationListener) observable -> refresh());
        setData(data);
        setPlot(new StreamPlot(this, context()));
    }

    // ==================== Categories ====================

    /**
     * Returns the names of the categories, such as months, from left to right. Without any, the
     * chart has as many unnamed ones as the longest series has values.
     *
     * @return the live list
     */
    public final ObservableList<String> getCategories() {
        return categories;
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
     * Whether the names of the categories show below the bands. The initial value is
     * {@code true}.
     *
     * @return the category-labels-visible property
     */
    public final BooleanProperty categoryLabelsVisibleProperty() {
        return categoryLabelsVisible;
    }

    /**
     * Returns whether the names of the categories show.
     *
     * @return {@code true} if the names of the categories show
     */
    public final boolean isCategoryLabelsVisible() {
        return categoryLabelsVisible.get();
    }

    /**
     * Sets whether the names of the categories show.
     *
     * @param value whether the names of the categories show
     */
    public final void setCategoryLabelsVisible(boolean value) {
        categoryLabelsVisible.set(value);
    }

    // ==================== Labels visible ====================

    private final BooleanProperty labelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.LABELS_VISIBLE, this, "labelsVisible", false) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether each band has the name of its series where it is highest. A band without room for
     * the name has none. The initial value is {@code false}.
     *
     * @return the labels-visible property
     */
    public final BooleanProperty labelsVisibleProperty() {
        return labelsVisible;
    }

    /**
     * Returns whether the bands have names.
     *
     * @return {@code true} if the bands have names
     */
    public final boolean isLabelsVisible() {
        return labelsVisible.get();
    }

    /**
     * Sets whether the bands have names.
     *
     * @param value whether the bands have names
     */
    public final void setLabelsVisible(boolean value) {
        labelsVisible.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXStreamChart, Boolean> CATEGORY_LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-category-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXStreamChart::categoryLabelsVisibleProperty);

        private static final CssMetaData<RXStreamChart, Boolean> LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-labels-visible", StyleConverter.getBooleanConverter(), false,
                RXStreamChart::labelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, CATEGORY_LABELS_VISIBLE, LABELS_VISIBLE);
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
