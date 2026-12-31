package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.RadarPlot;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableIntegerProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Compares a few series over the same categories as outlines around a center, such as the
 * strengths of two products.
 *
 * <pre>{@code
 * RXRadarChart chart = new RXRadarChart(
 *         new RXChartSeries("Plan A", 96, 70, 85, 63, 94, 72),
 *         new RXChartSeries("Plan B", 55, 92, 57, 82, 49, 91));
 * chart.getCategories().setAll("Speed", "Ease", "Stability", "Growth", "Support", "Care");
 * }</pre>
 *
 * <p>All categories share one scale that starts at 0 in the center: a negative or missing
 * value is drawn there. An outline needs at least three categories.</p>
 */
public class RXRadarChart extends RXChart<RXChartSeries> {

    /**
     * The shape of the grid.
     */
    public enum GridShape {

        /** Straight lines from category to category. */
        POLYGON,

        /** Circles. */
        CIRCLE
    }

    private static final String DEFAULT_STYLE_CLASS = "rx-radar-chart";
    private static final int DEFAULT_RING_COUNT = 5;

    private final ObservableList<String> categories = FXCollections.observableArrayList();

    /**
     * Creates an empty chart.
     */
    public RXRadarChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param series the series
     */
    public RXRadarChart(RXChartSeries... series) {
        this(FXCollections.observableArrayList(series));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the series
     */
    public RXRadarChart(ObservableList<RXChartSeries> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        categories.addListener((InvalidationListener) observable -> refresh());
        setData(data);
        setPlot(new RadarPlot(this, context()));
    }

    // ==================== Categories ====================

    /**
     * Returns the names of the categories, clockwise from the top. Without any, the chart has as
     * many unnamed ones as the longest series has values.
     *
     * @return the live list
     */
    public final ObservableList<String> getCategories() {
        return categories;
    }

    // ==================== Max value ====================

    private final DoubleProperty maxValue = new SimpleDoubleProperty(this, "maxValue") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value at the rim. A higher value is drawn at the rim, too. 0 or lower, the initial
     * value, chooses a round value above the highest one.
     *
     * @return the max-value property
     */
    public final DoubleProperty maxValueProperty() {
        return maxValue;
    }

    /**
     * Returns the value at the rim.
     *
     * @return the value at the rim
     */
    public final double getMaxValue() {
        return maxValue.get();
    }

    /**
     * Sets the value at the rim.
     *
     * @param value the value at the rim
     */
    public final void setMaxValue(double value) {
        maxValue.set(value);
    }

    // ==================== Grid shape ====================

    private final ObjectProperty<GridShape> gridShape = new SimpleStyleableObjectProperty<>(
            StyleableProperties.GRID_SHAPE, this, "gridShape", GridShape.POLYGON) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The shape of the grid. The initial value is {@link GridShape#POLYGON}, which {@code null}
     * is drawn like, too.
     *
     * @return the grid-shape property
     */
    public final ObjectProperty<GridShape> gridShapeProperty() {
        return gridShape;
    }

    /**
     * Returns the shape of the grid.
     *
     * @return the shape of the grid
     */
    public final GridShape getGridShape() {
        return gridShape.get();
    }

    /**
     * Sets the shape of the grid.
     *
     * @param value the shape of the grid
     */
    public final void setGridShape(GridShape value) {
        gridShape.set(value);
    }

    // ==================== Ring count ====================

    private final IntegerProperty ringCount = new SimpleStyleableIntegerProperty(
            StyleableProperties.RING_COUNT, this, "ringCount", DEFAULT_RING_COUNT) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The number of rings of the grid, at least 1. The initial value is 5.
     *
     * @return the ring-count property
     */
    public final IntegerProperty ringCountProperty() {
        return ringCount;
    }

    /**
     * Returns the number of rings of the grid.
     *
     * @return the number of rings of the grid
     */
    public final int getRingCount() {
        return ringCount.get();
    }

    /**
     * Sets the number of rings of the grid.
     *
     * @param value the number of rings of the grid
     */
    public final void setRingCount(int value) {
        ringCount.set(value);
    }

    // ==================== Area visible ====================

    private final BooleanProperty areaVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.AREA_VISIBLE, this, "areaVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the outlines are filled. The initial value is {@code true}.
     *
     * @return the area-visible property
     */
    public final BooleanProperty areaVisibleProperty() {
        return areaVisible;
    }

    /**
     * Returns whether the outlines are filled.
     *
     * @return {@code true} if the outlines are filled
     */
    public final boolean isAreaVisible() {
        return areaVisible.get();
    }

    /**
     * Sets whether the outlines are filled.
     *
     * @param value whether the outlines are filled
     */
    public final void setAreaVisible(boolean value) {
        areaVisible.set(value);
    }

    // ==================== Symbols visible ====================

    private final BooleanProperty symbolsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.SYMBOLS_VISIBLE, this, "symbolsVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether each value has a dot. The initial value is {@code true}.
     *
     * @return the symbols-visible property
     */
    public final BooleanProperty symbolsVisibleProperty() {
        return symbolsVisible;
    }

    /**
     * Returns whether each value has a dot.
     *
     * @return {@code true} if each value has a dot
     */
    public final boolean isSymbolsVisible() {
        return symbolsVisible.get();
    }

    /**
     * Sets whether each value has a dot.
     *
     * @param value whether each value has a dot
     */
    public final void setSymbolsVisible(boolean value) {
        symbolsVisible.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXRadarChart, GridShape> GRID_SHAPE = new PropertyMetaData<>(
                "-rx-grid-shape", StyleConverter.getEnumConverter(GridShape.class), GridShape.POLYGON,
                RXRadarChart::gridShapeProperty);

        private static final CssMetaData<RXRadarChart, Number> RING_COUNT = new PropertyMetaData<>(
                "-rx-ring-count", StyleConverter.getSizeConverter(), DEFAULT_RING_COUNT,
                RXRadarChart::ringCountProperty);

        private static final CssMetaData<RXRadarChart, Boolean> AREA_VISIBLE = new PropertyMetaData<>(
                "-rx-area-visible", StyleConverter.getBooleanConverter(), true, RXRadarChart::areaVisibleProperty);

        private static final CssMetaData<RXRadarChart, Boolean> SYMBOLS_VISIBLE = new PropertyMetaData<>(
                "-rx-symbols-visible", StyleConverter.getBooleanConverter(), true,
                RXRadarChart::symbolsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, GRID_SHAPE, RING_COUNT, AREA_VISIBLE, SYMBOLS_VISIBLE);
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
