package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.HeatmapPlot;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.SimpleStyleableIntegerProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows a table of values as colored cells, such as the activity of each weekday over some
 * weeks. Each series is a row, each category a column.
 *
 * <pre>{@code
 * RXHeatmapChart chart = new RXHeatmapChart(
 *         new RXChartSeries("Mon", 4, 3, 0, 5),
 *         new RXChartSeries("Tue", 1, 2, 4, 2));
 * chart.getCategories().setAll("Week 1", "Week 2", "Week 3", "Week 4");
 * }</pre>
 *
 * <p>A missing value has no cell. The colors belong to the values, so the color of a series
 * is not used, and the legend shows the color scale.</p>
 */
public class RXHeatmapChart extends RXChart<RXChartSeries> {

    private static final String DEFAULT_STYLE_CLASS = "rx-heatmap-chart";
    private static final double DEFAULT_UPPER_BOUND = 100.0;
    private static final int DEFAULT_LEVEL_COUNT = 6;
    private static final double DEFAULT_CELL_GAP = 4.0;
    private static final double DEFAULT_CELL_RADIUS = 4.0;

    private final ObservableList<String> categories = FXCollections.observableArrayList();

    /**
     * Creates an empty chart.
     */
    public RXHeatmapChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param rows the rows
     */
    public RXHeatmapChart(RXChartSeries... rows) {
        this(FXCollections.observableArrayList(rows));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the rows
     */
    public RXHeatmapChart(ObservableList<RXChartSeries> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        categories.addListener((InvalidationListener) observable -> refresh());
        setData(data);
        HeatmapPlot plot = new HeatmapPlot(this, context());
        setPlot(plot);
        setLegend(plot.getScaleLegend());
    }

    // ==================== Categories ====================

    /**
     * Returns the names of the columns. Without any, the chart has as many unnamed ones as the
     * longest row has values.
     *
     * @return the live list
     */
    public final ObservableList<String> getCategories() {
        return categories;
    }

    // ==================== Auto ranging ====================

    private final BooleanProperty autoRanging = new SimpleBooleanProperty(this, "autoRanging", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the color scale follows the values: from 0, or the lowest value if that is
     * negative, to the highest one. Otherwise it goes from the
     * {@link #lowerBoundProperty() lower} to the {@link #upperBoundProperty() upper bound}. The
     * initial value is {@code true}.
     *
     * @return the auto-ranging property
     */
    public final BooleanProperty autoRangingProperty() {
        return autoRanging;
    }

    /**
     * Returns whether the color scale follows the values.
     *
     * @return {@code true} if the color scale follows the values
     */
    public final boolean isAutoRanging() {
        return autoRanging.get();
    }

    /**
     * Sets whether the color scale follows the values.
     *
     * @param value whether the color scale follows the values
     */
    public final void setAutoRanging(boolean value) {
        autoRanging.set(value);
    }

    // ==================== Lower bound ====================

    private final DoubleProperty lowerBound = new SimpleDoubleProperty(this, "lowerBound") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value of the lowest level, unless the scale is
     * {@link #autoRangingProperty() auto-ranging}. The initial value is 0.
     *
     * @return the lower-bound property
     */
    public final DoubleProperty lowerBoundProperty() {
        return lowerBound;
    }

    /**
     * Returns the value of the lowest level.
     *
     * @return the value of the lowest level
     */
    public final double getLowerBound() {
        return lowerBound.get();
    }

    /**
     * Sets the value of the lowest level.
     *
     * @param value the value of the lowest level
     */
    public final void setLowerBound(double value) {
        lowerBound.set(value);
    }

    // ==================== Upper bound ====================

    private final DoubleProperty upperBound = new SimpleDoubleProperty(this, "upperBound", DEFAULT_UPPER_BOUND) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value of the highest level, unless the scale is
     * {@link #autoRangingProperty() auto-ranging}. The initial value is 100.
     *
     * @return the upper-bound property
     */
    public final DoubleProperty upperBoundProperty() {
        return upperBound;
    }

    /**
     * Returns the value of the highest level.
     *
     * @return the value of the highest level
     */
    public final double getUpperBound() {
        return upperBound.get();
    }

    /**
     * Sets the value of the highest level.
     *
     * @param value the value of the highest level
     */
    public final void setUpperBound(double value) {
        upperBound.set(value);
    }

    // ==================== Level count ====================

    private final IntegerProperty levelCount = new SimpleStyleableIntegerProperty(
            StyleableProperties.LEVEL_COUNT, this, "levelCount", DEFAULT_LEVEL_COUNT) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The number of colors, at least 2. The first one is for values at the lower end, the others
     * share the range evenly. The initial value is 6.
     *
     * @return the level-count property
     */
    public final IntegerProperty levelCountProperty() {
        return levelCount;
    }

    /**
     * Returns the number of colors.
     *
     * @return the number of colors
     */
    public final int getLevelCount() {
        return levelCount.get();
    }

    /**
     * Sets the number of colors.
     *
     * @param value the number of colors
     */
    public final void setLevelCount(int value) {
        levelCount.set(value);
    }

    // ==================== High color ====================

    private final ObjectProperty<Color> highColor = new SimpleStyleableObjectProperty<>(
            StyleableProperties.HIGH_COLOR, this, "highColor", null) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The color of the highest level; the levels below it blend into the track color.
     * {@code null} uses the first chart color. The theme sets it unless the application does.
     *
     * @return the high-color property
     */
    public final ObjectProperty<Color> highColorProperty() {
        return highColor;
    }

    /**
     * Returns the color of the highest level.
     *
     * @return the color of the highest level, or {@code null}
     */
    public final Color getHighColor() {
        return highColor.get();
    }

    /**
     * Sets the color of the highest level.
     *
     * @param value the color of the highest level, or {@code null}
     */
    public final void setHighColor(Color value) {
        highColor.set(value);
    }

    // ==================== Cell gap ====================

    private final DoubleProperty cellGap = new SimpleStyleableDoubleProperty(
            StyleableProperties.CELL_GAP, this, "cellGap", DEFAULT_CELL_GAP) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The distance between two cells in pixels. Small cells get smaller gaps. The initial value
     * is 4.
     *
     * @return the cell-gap property
     */
    public final DoubleProperty cellGapProperty() {
        return cellGap;
    }

    /**
     * Returns the distance between two cells.
     *
     * @return the distance between two cells in pixels
     */
    public final double getCellGap() {
        return cellGap.get();
    }

    /**
     * Sets the distance between two cells.
     *
     * @param value the distance between two cells in pixels
     */
    public final void setCellGap(double value) {
        cellGap.set(value);
    }

    // ==================== Cell radius ====================

    private final DoubleProperty cellRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.CELL_RADIUS, this, "cellRadius", DEFAULT_CELL_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners of the cells in pixels. The initial value is 4.
     *
     * @return the cell-radius property
     */
    public final DoubleProperty cellRadiusProperty() {
        return cellRadius;
    }

    /**
     * Returns the radius of the corners of the cells.
     *
     * @return the radius of the corners of the cells in pixels
     */
    public final double getCellRadius() {
        return cellRadius.get();
    }

    /**
     * Sets the radius of the corners of the cells.
     *
     * @param value the radius of the corners of the cells in pixels
     */
    public final void setCellRadius(double value) {
        cellRadius.set(value);
    }

    // ==================== Value labels visible ====================

    private final BooleanProperty valueLabelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.VALUE_LABELS_VISIBLE, this, "valueLabelsVisible", false) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether each cell shows its value, where it has room for it. The initial value is
     * {@code false}.
     *
     * @return the value-labels-visible property
     */
    public final BooleanProperty valueLabelsVisibleProperty() {
        return valueLabelsVisible;
    }

    /**
     * Returns whether each cell shows its value.
     *
     * @return {@code true} if each cell shows its value
     */
    public final boolean isValueLabelsVisible() {
        return valueLabelsVisible.get();
    }

    /**
     * Sets whether each cell shows its value.
     *
     * @param value whether each cell shows its value
     */
    public final void setValueLabelsVisible(boolean value) {
        valueLabelsVisible.set(value);
    }

    // ==================== Less text ====================

    private final StringProperty lessText =
            new SimpleStringProperty(this, "lessText", Translations.text("RXHeatmapChart.less")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The text at the lower end of the color scale in the legend. The initial value comes from
     * the translations. {@code null} and an empty text show none.
     *
     * @return the less-text property
     */
    public final StringProperty lessTextProperty() {
        return lessText;
    }

    /**
     * Returns the text at the lower end of the color scale.
     *
     * @return the text at the lower end of the color scale, or {@code null}
     */
    public final String getLessText() {
        return lessText.get();
    }

    /**
     * Sets the text at the lower end of the color scale.
     *
     * @param value the text at the lower end of the color scale, or {@code null}
     */
    public final void setLessText(String value) {
        lessText.set(value);
    }

    // ==================== More text ====================

    private final StringProperty moreText =
            new SimpleStringProperty(this, "moreText", Translations.text("RXHeatmapChart.more")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The text at the upper end of the color scale in the legend. The initial value comes from
     * the translations. {@code null} and an empty text show none.
     *
     * @return the more-text property
     */
    public final StringProperty moreTextProperty() {
        return moreText;
    }

    /**
     * Returns the text at the upper end of the color scale.
     *
     * @return the text at the upper end of the color scale, or {@code null}
     */
    public final String getMoreText() {
        return moreText.get();
    }

    /**
     * Sets the text at the upper end of the color scale.
     *
     * @param value the text at the upper end of the color scale, or {@code null}
     */
    public final void setMoreText(String value) {
        moreText.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXHeatmapChart, Number> LEVEL_COUNT = new PropertyMetaData<>(
                "-rx-level-count", StyleConverter.getSizeConverter(), DEFAULT_LEVEL_COUNT,
                RXHeatmapChart::levelCountProperty);

        private static final CssMetaData<RXHeatmapChart, Color> HIGH_COLOR = new PropertyMetaData<>(
                "-rx-high-color", StyleConverter.getColorConverter(), null, RXHeatmapChart::highColorProperty);

        private static final CssMetaData<RXHeatmapChart, Number> CELL_GAP = new PropertyMetaData<>(
                "-rx-cell-gap", StyleConverter.getSizeConverter(), DEFAULT_CELL_GAP, RXHeatmapChart::cellGapProperty);

        private static final CssMetaData<RXHeatmapChart, Number> CELL_RADIUS = new PropertyMetaData<>(
                "-rx-cell-radius", StyleConverter.getSizeConverter(), DEFAULT_CELL_RADIUS,
                RXHeatmapChart::cellRadiusProperty);

        private static final CssMetaData<RXHeatmapChart, Boolean> VALUE_LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-value-labels-visible", StyleConverter.getBooleanConverter(), false,
                RXHeatmapChart::valueLabelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, LEVEL_COUNT, HIGH_COLOR, CELL_GAP, CELL_RADIUS, VALUE_LABELS_VISIBLE);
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
