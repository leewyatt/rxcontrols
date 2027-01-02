package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.TreemapPlot;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows the shares of a whole as tiles whose areas are in proportion to the values. It fits
 * more items than a ring, and small differences are easier to see.
 *
 * <pre>{@code
 * RXTreemapChart chart = new RXTreemapChart(
 *         new RXChartItem("East", 50),
 *         new RXChartItem("South", 30),
 *         new RXChartItem("North", 20));
 * chart.setValueTextFactory(value -> value.intValue() + "%");
 * }</pre>
 *
 * <p>The largest tile is at the top left, whatever the order of the items; the order decides
 * the theme colors. An item whose value is 0, negative or {@code NaN} has no tile. The tiles
 * have names, so the legend is off at first: {@link #setLegendVisible(boolean)} shows it.</p>
 */
public class RXTreemapChart extends RXChart<RXChartItem> {

    private static final String DEFAULT_STYLE_CLASS = "rx-treemap-chart";
    private static final double DEFAULT_TILE_GAP = 5.0;
    private static final double DEFAULT_TILE_RADIUS = 8.0;

    /**
     * Creates an empty chart.
     */
    public RXTreemapChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param items the items
     */
    public RXTreemapChart(RXChartItem... items) {
        this(FXCollections.observableArrayList(items));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the items
     */
    public RXTreemapChart(ObservableList<RXChartItem> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setLegendVisible(false);
        setData(data);
        setPlot(new TreemapPlot(this, context()));
    }

    // ==================== Tile gap ====================

    private final DoubleProperty tileGap = new SimpleStyleableDoubleProperty(
            StyleableProperties.TILE_GAP, this, "tileGap", DEFAULT_TILE_GAP) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The distance between two tiles in pixels. The initial value is 5.
     *
     * @return the tile-gap property
     */
    public final DoubleProperty tileGapProperty() {
        return tileGap;
    }

    /**
     * Returns the distance between two tiles.
     *
     * @return the distance between two tiles in pixels
     */
    public final double getTileGap() {
        return tileGap.get();
    }

    /**
     * Sets the distance between two tiles.
     *
     * @param value the distance between two tiles in pixels
     */
    public final void setTileGap(double value) {
        tileGap.set(value);
    }

    // ==================== Tile radius ====================

    private final DoubleProperty tileRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.TILE_RADIUS, this, "tileRadius", DEFAULT_TILE_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners of the tiles in pixels. The initial value is 8.
     *
     * @return the tile-radius property
     */
    public final DoubleProperty tileRadiusProperty() {
        return tileRadius;
    }

    /**
     * Returns the radius of the corners of the tiles.
     *
     * @return the radius of the corners of the tiles in pixels
     */
    public final double getTileRadius() {
        return tileRadius.get();
    }

    /**
     * Sets the radius of the corners of the tiles.
     *
     * @param value the radius of the corners of the tiles in pixels
     */
    public final void setTileRadius(double value) {
        tileRadius.set(value);
    }

    // ==================== Labels visible ====================

    private final BooleanProperty labelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.LABELS_VISIBLE, this, "labelsVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether each tile shows its name and value, where it has room for them. The initial value
     * is {@code true}.
     *
     * @return the labels-visible property
     */
    public final BooleanProperty labelsVisibleProperty() {
        return labelsVisible;
    }

    /**
     * Returns whether each tile shows its name and value.
     *
     * @return {@code true} if each tile shows its name and value
     */
    public final boolean isLabelsVisible() {
        return labelsVisible.get();
    }

    /**
     * Sets whether each tile shows its name and value.
     *
     * @param value whether each tile shows its name and value
     */
    public final void setLabelsVisible(boolean value) {
        labelsVisible.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXTreemapChart, Number> TILE_GAP = new PropertyMetaData<>(
                "-rx-tile-gap", StyleConverter.getSizeConverter(), DEFAULT_TILE_GAP, RXTreemapChart::tileGapProperty);

        private static final CssMetaData<RXTreemapChart, Number> TILE_RADIUS = new PropertyMetaData<>(
                "-rx-tile-radius", StyleConverter.getSizeConverter(), DEFAULT_TILE_RADIUS,
                RXTreemapChart::tileRadiusProperty);

        private static final CssMetaData<RXTreemapChart, Boolean> LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXTreemapChart::labelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, TILE_GAP, TILE_RADIUS, LABELS_VISIBLE);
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
