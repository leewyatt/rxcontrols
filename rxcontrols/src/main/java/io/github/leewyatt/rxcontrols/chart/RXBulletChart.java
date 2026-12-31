package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.BulletPlot;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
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
 * Compares values with a target each, such as the sales of some channels with their plans:
 * a bar per item, and a mark across it at the target.
 *
 * <pre>{@code
 * RXBulletChart chart = new RXBulletChart(
 *         new RXBulletItem("Direct", 92, 88),
 *         new RXBulletItem("Online", 82, 76),
 *         new RXBulletItem("Retail", 68, 83));
 * chart.setMaxValue(100);
 * chart.setValueTextFactory(value -> value.intValue() + "%");
 * }</pre>
 *
 * <p>All bars start at 0 and have the first chart color, unless an item has its own.</p>
 */
public class RXBulletChart extends RXChart<RXBulletItem> {

    private static final String DEFAULT_STYLE_CLASS = "rx-bullet-chart";
    private static final double DEFAULT_BAR_THICKNESS = 12.0;
    private static final double DEFAULT_BAR_RADIUS = 4.0;

    /**
     * Creates an empty chart.
     */
    public RXBulletChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param items the items
     */
    public RXBulletChart(RXBulletItem... items) {
        this(FXCollections.observableArrayList(items));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the items
     */
    public RXBulletChart(ObservableList<RXBulletItem> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setData(data);
        setPlot(new BulletPlot(this, context()));
    }

    // ==================== Max value ====================

    private final DoubleProperty maxValue = new SimpleDoubleProperty(this, "maxValue") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value of a full bar. A higher value fills the bar, too, and a higher target has no
     * mark. 0 or lower, the initial value, chooses a round value above the highest value and
     * target.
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

    // ==================== Bar thickness ====================

    private final DoubleProperty barThickness = new SimpleStyleableDoubleProperty(
            StyleableProperties.BAR_THICKNESS, this, "barThickness", DEFAULT_BAR_THICKNESS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The thickness of the bars in pixels. Bars that do not fit into the chart get thinner. The
     * initial value is 12.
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

    // ==================== Bar radius ====================

    private final DoubleProperty barRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.BAR_RADIUS, this, "barRadius", DEFAULT_BAR_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners of the bars in pixels. The initial value is 4.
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

    // ==================== Value labels visible ====================

    private final BooleanProperty valueLabelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.VALUE_LABELS_VISIBLE, this, "valueLabelsVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the value stands at the end of each bar. The initial value is {@code true}.
     *
     * @return the value-labels-visible property
     */
    public final BooleanProperty valueLabelsVisibleProperty() {
        return valueLabelsVisible;
    }

    /**
     * Returns whether the value stands at the end of each bar.
     *
     * @return {@code true} if the value stands at the end of each bar
     */
    public final boolean isValueLabelsVisible() {
        return valueLabelsVisible.get();
    }

    /**
     * Sets whether the value stands at the end of each bar.
     *
     * @param value whether the value stands at the end of each bar
     */
    public final void setValueLabelsVisible(boolean value) {
        valueLabelsVisible.set(value);
    }

    // ==================== Actual text ====================

    private final StringProperty actualText =
            new SimpleStringProperty(this, "actualText", Translations.text("RXBulletChart.actual")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The name of the bars in the legend and in the tooltip. The initial value comes from the
     * translations; {@code null} and an empty text leave the place of the name empty.
     *
     * @return the actual-text property
     */
    public final StringProperty actualTextProperty() {
        return actualText;
    }

    /**
     * Returns the name of the bars.
     *
     * @return the name of the bars, or {@code null}
     */
    public final String getActualText() {
        return actualText.get();
    }

    /**
     * Sets the name of the bars.
     *
     * @param value the name of the bars, or {@code null}
     */
    public final void setActualText(String value) {
        actualText.set(value);
    }

    // ==================== Target text ====================

    private final StringProperty targetText =
            new SimpleStringProperty(this, "targetText", Translations.text("RXBulletChart.target")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The name of the target marks in the legend and in the tooltip. The initial value comes from
     * the translations; {@code null} and an empty text leave the place of the name empty.
     *
     * @return the target-text property
     */
    public final StringProperty targetTextProperty() {
        return targetText;
    }

    /**
     * Returns the name of the target marks.
     *
     * @return the name of the target marks, or {@code null}
     */
    public final String getTargetText() {
        return targetText.get();
    }

    /**
     * Sets the name of the target marks.
     *
     * @param value the name of the target marks, or {@code null}
     */
    public final void setTargetText(String value) {
        targetText.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXBulletChart, Number> BAR_THICKNESS = new PropertyMetaData<>(
                "-rx-bar-thickness", StyleConverter.getSizeConverter(), DEFAULT_BAR_THICKNESS,
                RXBulletChart::barThicknessProperty);

        private static final CssMetaData<RXBulletChart, Number> BAR_RADIUS = new PropertyMetaData<>(
                "-rx-bar-radius", StyleConverter.getSizeConverter(), DEFAULT_BAR_RADIUS,
                RXBulletChart::barRadiusProperty);

        private static final CssMetaData<RXBulletChart, Boolean> VALUE_LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-value-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXBulletChart::valueLabelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, BAR_THICKNESS, BAR_RADIUS, VALUE_LABELS_VISIBLE);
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
