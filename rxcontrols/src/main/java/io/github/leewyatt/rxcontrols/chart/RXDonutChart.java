package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.DonutPlot;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows the shares of a whole as slices of a ring, with the sum or any node in the hole.
 * With a {@link #holeRatioProperty() hole ratio} of 0 it is a pie.
 *
 * <pre>{@code
 * RXDonutChart chart = new RXDonutChart(
 *         new RXChartItem("Direct", 5200),
 *         new RXChartItem("Search", 3400),
 *         new RXChartItem("Social", 2300));
 * chart.setTotalText("Visits");
 * }</pre>
 *
 * <p>An item whose value is 0, negative or {@code NaN} has no slice. Without any slice the
 * chart shows an empty ring.</p>
 *
 * @see RXRoseChart
 */
public class RXDonutChart extends RXChart<RXChartItem> {

    private static final String DEFAULT_STYLE_CLASS = "rx-donut-chart";
    private static final double DEFAULT_START_ANGLE = 90.0;
    private static final double DEFAULT_HOLE_RATIO = 0.7;
    private static final double DEFAULT_SLICE_GAP = 5.0;
    private static final double DEFAULT_SLICE_RADIUS = 2.0;

    /**
     * Creates an empty chart.
     */
    public RXDonutChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param items the items
     */
    public RXDonutChart(RXChartItem... items) {
        this(FXCollections.observableArrayList(items));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the items
     */
    public RXDonutChart(ObservableList<RXChartItem> data) {
        this(data, false);
    }

    RXDonutChart(ObservableList<RXChartItem> data, boolean rose) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setData(data);
        setPlot(new DonutPlot(this, rose, context()));
    }

    // ==================== Start angle ====================

    private final DoubleProperty startAngle = new SimpleStyleableDoubleProperty(
            StyleableProperties.START_ANGLE, this, "startAngle", DEFAULT_START_ANGLE) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The angle of the first slice in degrees, as in {@link javafx.scene.chart.PieChart}: 0 is at
     * three o'clock, and angles grow counterclockwise. The initial value is 90, twelve o'clock.
     *
     * @return the start-angle property
     */
    public final DoubleProperty startAngleProperty() {
        return startAngle;
    }

    /**
     * Returns the angle of the first slice.
     *
     * @return the angle of the first slice in degrees
     */
    public final double getStartAngle() {
        return startAngle.get();
    }

    /**
     * Sets the angle of the first slice.
     *
     * @param value the angle of the first slice in degrees
     */
    public final void setStartAngle(double value) {
        startAngle.set(value);
    }

    // ==================== Clockwise ====================

    private final BooleanProperty clockwise = new SimpleStyleableBooleanProperty(
            StyleableProperties.CLOCKWISE, this, "clockwise", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the slices follow each other clockwise. The initial value is {@code true}.
     *
     * @return the clockwise property
     */
    public final BooleanProperty clockwiseProperty() {
        return clockwise;
    }

    /**
     * Returns whether the slices follow each other clockwise.
     *
     * @return {@code true} if the slices follow each other clockwise
     */
    public final boolean isClockwise() {
        return clockwise.get();
    }

    /**
     * Sets whether the slices follow each other clockwise.
     *
     * @param value whether the slices follow each other clockwise
     */
    public final void setClockwise(boolean value) {
        clockwise.set(value);
    }

    // ==================== Hole ratio ====================

    private final DoubleProperty holeRatio = new SimpleStyleableDoubleProperty(
            StyleableProperties.HOLE_RATIO, this, "holeRatio", DEFAULT_HOLE_RATIO) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the hole as a part of the radius of the ring, clamped to 0 to 0.95. 0 draws a
     * pie. The initial value is 0.7.
     *
     * @return the hole-ratio property
     */
    public final DoubleProperty holeRatioProperty() {
        return holeRatio;
    }

    /**
     * Returns the radius of the hole as a part of the radius of the ring.
     *
     * @return the radius of the hole as a part of the radius of the ring
     */
    public final double getHoleRatio() {
        return holeRatio.get();
    }

    /**
     * Sets the radius of the hole as a part of the radius of the ring.
     *
     * @param value the radius of the hole as a part of the radius of the ring
     */
    public final void setHoleRatio(double value) {
        holeRatio.set(value);
    }

    // ==================== Slice gap ====================

    private final DoubleProperty sliceGap = new SimpleStyleableDoubleProperty(
            StyleableProperties.SLICE_GAP, this, "sliceGap", DEFAULT_SLICE_GAP) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The distance between two slices in pixels. A slice that is too thin for it gets a smaller
     * one. The initial value is 5.
     *
     * @return the slice-gap property
     */
    public final DoubleProperty sliceGapProperty() {
        return sliceGap;
    }

    /**
     * Returns the distance between two slices.
     *
     * @return the distance between two slices in pixels
     */
    public final double getSliceGap() {
        return sliceGap.get();
    }

    /**
     * Sets the distance between two slices.
     *
     * @param value the distance between two slices in pixels
     */
    public final void setSliceGap(double value) {
        sliceGap.set(value);
    }

    // ==================== Slice radius ====================

    private final DoubleProperty sliceRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.SLICE_RADIUS, this, "sliceRadius", DEFAULT_SLICE_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners of the slices in pixels. The initial value is 2.
     *
     * @return the slice-radius property
     */
    public final DoubleProperty sliceRadiusProperty() {
        return sliceRadius;
    }

    /**
     * Returns the radius of the corners of the slices.
     *
     * @return the radius of the corners of the slices in pixels
     */
    public final double getSliceRadius() {
        return sliceRadius.get();
    }

    /**
     * Sets the radius of the corners of the slices.
     *
     * @param value the radius of the corners of the slices in pixels
     */
    public final void setSliceRadius(double value) {
        sliceRadius.set(value);
    }

    // ==================== Total visible ====================

    private final BooleanProperty totalVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.TOTAL_VISIBLE, this, "totalVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the hole shows the sum of the visible items, where it has room for it and there is
     * no {@link #centerContentProperty() center content}. The initial value is {@code true}.
     *
     * @return the total-visible property
     */
    public final BooleanProperty totalVisibleProperty() {
        return totalVisible;
    }

    /**
     * Returns whether the hole shows the sum of the visible items.
     *
     * @return {@code true} if the hole shows the sum of the visible items
     */
    public final boolean isTotalVisible() {
        return totalVisible.get();
    }

    /**
     * Sets whether the hole shows the sum of the visible items.
     *
     * @param value whether the hole shows the sum of the visible items
     */
    public final void setTotalVisible(boolean value) {
        totalVisible.set(value);
    }

    // ==================== Total text ====================

    private final StringProperty totalText = new SimpleStringProperty(this, "totalText") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The text below the sum in the hole, such as "Visits". {@code null}, the default, and an
     * empty text show the sum alone.
     *
     * @return the total-text property
     */
    public final StringProperty totalTextProperty() {
        return totalText;
    }

    /**
     * Returns the text below the sum.
     *
     * @return the text below the sum, or {@code null}
     */
    public final String getTotalText() {
        return totalText.get();
    }

    /**
     * Sets the text below the sum.
     *
     * @param value the text below the sum, or {@code null}
     */
    public final void setTotalText(String value) {
        totalText.set(value);
    }

    // ==================== Center content ====================

    private final ObjectProperty<Node> centerContent = new SimpleObjectProperty<>(this, "centerContent") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The node in the hole, instead of the sum. It gets its preferred size, at most the square
     * that fits into the hole. The initial value is {@code null}.
     *
     * @return the center-content property
     */
    public final ObjectProperty<Node> centerContentProperty() {
        return centerContent;
    }

    /**
     * Returns the node in the hole.
     *
     * @return the node in the hole, or {@code null}
     */
    public final Node getCenterContent() {
        return centerContent.get();
    }

    /**
     * Sets the node in the hole.
     *
     * @param value the node in the hole, or {@code null}
     */
    public final void setCenterContent(Node value) {
        centerContent.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXDonutChart, Number> START_ANGLE = new PropertyMetaData<>(
                "-fx-start-angle", StyleConverter.getSizeConverter(), DEFAULT_START_ANGLE,
                RXDonutChart::startAngleProperty);

        private static final CssMetaData<RXDonutChart, Boolean> CLOCKWISE = new PropertyMetaData<>(
                "-fx-clockwise", StyleConverter.getBooleanConverter(), true, RXDonutChart::clockwiseProperty);

        private static final CssMetaData<RXDonutChart, Number> HOLE_RATIO = new PropertyMetaData<>(
                "-rx-hole-ratio", StyleConverter.getSizeConverter(), DEFAULT_HOLE_RATIO,
                RXDonutChart::holeRatioProperty);

        private static final CssMetaData<RXDonutChart, Number> SLICE_GAP = new PropertyMetaData<>(
                "-rx-slice-gap", StyleConverter.getSizeConverter(), DEFAULT_SLICE_GAP, RXDonutChart::sliceGapProperty);

        private static final CssMetaData<RXDonutChart, Number> SLICE_RADIUS = new PropertyMetaData<>(
                "-rx-slice-radius", StyleConverter.getSizeConverter(), DEFAULT_SLICE_RADIUS,
                RXDonutChart::sliceRadiusProperty);

        private static final CssMetaData<RXDonutChart, Boolean> TOTAL_VISIBLE = new PropertyMetaData<>(
                "-rx-total-visible", StyleConverter.getBooleanConverter(), true, RXDonutChart::totalVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, START_ANGLE, CLOCKWISE, HOLE_RATIO, SLICE_GAP, SLICE_RADIUS, TOTAL_VISIBLE);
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
