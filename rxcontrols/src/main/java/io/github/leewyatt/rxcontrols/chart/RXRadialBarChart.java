package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.RadialBarPlot;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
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
 * Compares values with a common maximum, such as utilization rates, as concentric bars bent
 * into rings. The first item is the outermost bar.
 *
 * <pre>{@code
 * RXRadialBarChart chart = new RXRadialBarChart(
 *         new RXChartItem("CPU", 86),
 *         new RXChartItem("Memory", 72),
 *         new RXChartItem("Storage", 61));
 * chart.setValueTextFactory(value -> value.intValue() + "%");
 * }</pre>
 *
 * <p>The labels name the bars, so the legend is off at first:
 * {@link #setLegendVisible(boolean)} shows it.</p>
 */
public class RXRadialBarChart extends RXChart<RXChartItem> {

    private static final String DEFAULT_STYLE_CLASS = "rx-radial-bar-chart";
    private static final double DEFAULT_MAX_VALUE = 100.0;
    private static final double DEFAULT_SWEEP_ANGLE = 270.0;
    private static final double DEFAULT_BAR_THICKNESS = 20.0;
    private static final double DEFAULT_BAR_GAP = 10.0;

    /**
     * Creates an empty chart.
     */
    public RXRadialBarChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param items the items
     */
    public RXRadialBarChart(RXChartItem... items) {
        this(FXCollections.observableArrayList(items));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the items
     */
    public RXRadialBarChart(ObservableList<RXChartItem> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setLegendVisible(false);
        setData(data);
        setPlot(new RadialBarPlot(this, context()));
    }

    // ==================== Max value ====================

    private final DoubleProperty maxValue = new SimpleDoubleProperty(this, "maxValue", DEFAULT_MAX_VALUE) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value of a full bar. A higher value fills the bar, too. The initial value is 100; 0 or
     * lower chooses a round value above the highest one.
     *
     * @return the max-value property
     */
    public final DoubleProperty maxValueProperty() {
        return maxValue;
    }

    /**
     * Returns the value of a full bar.
     *
     * @return the value of a full bar
     */
    public final double getMaxValue() {
        return maxValue.get();
    }

    /**
     * Sets the value of a full bar.
     *
     * @param value the value of a full bar
     */
    public final void setMaxValue(double value) {
        maxValue.set(value);
    }

    // ==================== Sweep angle ====================

    private final DoubleProperty sweepAngle = new SimpleStyleableDoubleProperty(
            StyleableProperties.SWEEP_ANGLE, this, "sweepAngle", DEFAULT_SWEEP_ANGLE) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The angle of a full bar in degrees, clamped to 90 to 360. The bars start at twelve o'clock
     * and run clockwise. Up to 270, the initial value, the quarter in front of their start has
     * room for the labels.
     *
     * @return the sweep-angle property
     */
    public final DoubleProperty sweepAngleProperty() {
        return sweepAngle;
    }

    /**
     * Returns the angle of a full bar.
     *
     * @return the angle of a full bar in degrees
     */
    public final double getSweepAngle() {
        return sweepAngle.get();
    }

    /**
     * Sets the angle of a full bar.
     *
     * @param value the angle of a full bar in degrees
     */
    public final void setSweepAngle(double value) {
        sweepAngle.set(value);
    }

    // ==================== Bar thickness ====================

    private final DoubleProperty barThickness = new SimpleStyleableDoubleProperty(
            StyleableProperties.BAR_THICKNESS, this, "barThickness", DEFAULT_BAR_THICKNESS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The thickness of the bars in pixels. Bars that do not fit into the chart get thinner,
     * together with their gaps. The initial value is 20.
     *
     * @return the bar-thickness property
     */
    public final DoubleProperty barThicknessProperty() {
        return barThickness;
    }

    /**
     * Returns the thickness of the bars.
     *
     * @return the thickness of the bars in pixels
     */
    public final double getBarThickness() {
        return barThickness.get();
    }

    /**
     * Sets the thickness of the bars.
     *
     * @param value the thickness of the bars in pixels
     */
    public final void setBarThickness(double value) {
        barThickness.set(value);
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
     * The distance between two bars in pixels. The initial value is 10.
     *
     * @return the bar-gap property
     */
    public final DoubleProperty barGapProperty() {
        return barGap;
    }

    /**
     * Returns the distance between two bars.
     *
     * @return the distance between two bars in pixels
     */
    public final double getBarGap() {
        return barGap.get();
    }

    /**
     * Sets the distance between two bars.
     *
     * @param value the distance between two bars in pixels
     */
    public final void setBarGap(double value) {
        barGap.set(value);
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
     * Whether the name and the value stand in front of the start of each bar, if the
     * {@link #sweepAngleProperty() sweep angle} leaves the room and the bars are not too close
     * together for a line of text. The initial value is {@code true}.
     *
     * @return the labels-visible property
     */
    public final BooleanProperty labelsVisibleProperty() {
        return labelsVisible;
    }

    /**
     * Returns whether the name and the value stand in front of each bar.
     *
     * @return {@code true} if the name and the value stand in front of each bar
     */
    public final boolean isLabelsVisible() {
        return labelsVisible.get();
    }

    /**
     * Sets whether the name and the value stand in front of each bar.
     *
     * @param value whether the name and the value stand in front of each bar
     */
    public final void setLabelsVisible(boolean value) {
        labelsVisible.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXRadialBarChart, Number> SWEEP_ANGLE = new PropertyMetaData<>(
                "-rx-sweep-angle", StyleConverter.getSizeConverter(), DEFAULT_SWEEP_ANGLE,
                RXRadialBarChart::sweepAngleProperty);

        private static final CssMetaData<RXRadialBarChart, Number> BAR_THICKNESS = new PropertyMetaData<>(
                "-rx-bar-thickness", StyleConverter.getSizeConverter(), DEFAULT_BAR_THICKNESS,
                RXRadialBarChart::barThicknessProperty);

        private static final CssMetaData<RXRadialBarChart, Number> BAR_GAP = new PropertyMetaData<>(
                "-fx-bar-gap", StyleConverter.getSizeConverter(), DEFAULT_BAR_GAP, RXRadialBarChart::barGapProperty);

        private static final CssMetaData<RXRadialBarChart, Boolean> LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXRadialBarChart::labelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, SWEEP_ANGLE, BAR_THICKNESS, BAR_GAP, LABELS_VISIBLE);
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
