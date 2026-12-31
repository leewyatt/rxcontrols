package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.FunnelPlot;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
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
 * Shows how much is left from stage to stage of a process, for example from the visitors of a
 * shop to those who buy. Each stage starts as wide as its value and narrows to the width of the
 * next one; a stage with a larger one behind it stays as wide as it is.
 *
 * <pre>{@code
 * RXFunnelChart chart = new RXFunnelChart(
 *         new RXChartItem("Visits", 12000),
 *         new RXChartItem("Carts", 4800),
 *         new RXChartItem("Orders", 2160));
 * }</pre>
 *
 * <p>The stages stand in the order of the items, whatever their values. Between two stages is
 * the conversion rate, the part of the earlier one that reached the later one; a hidden stage
 * does not count. A stage whose value is 0, negative or {@code NaN} keeps its place but has no
 * width. The stages have names, so the legend is off at first: {@link #setLegendVisible(boolean)}
 * shows it.</p>
 */
public class RXFunnelChart extends RXChart<RXChartItem> {

    private static final String DEFAULT_STYLE_CLASS = "rx-funnel-chart";
    private static final double DEFAULT_STAGE_GAP = 4.0;
    private static final double DEFAULT_STAGE_RADIUS = 6.0;

    /**
     * Creates an empty chart.
     */
    public RXFunnelChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param items the items
     */
    public RXFunnelChart(RXChartItem... items) {
        this(FXCollections.observableArrayList(items));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the items
     */
    public RXFunnelChart(ObservableList<RXChartItem> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setLegendVisible(false);
        setData(data);
        setPlot(new FunnelPlot(this, context()));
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
     * The direction the stages follow each other in. {@link Orientation#VERTICAL}, the initial
     * value, is from top to bottom; {@link Orientation#HORIZONTAL} is from left to right.
     * {@code null} is drawn like the initial value.
     *
     * @return the orientation property
     */
    public final ObjectProperty<Orientation> orientationProperty() {
        return orientation;
    }

    /**
     * Returns the direction the stages follow each other in.
     *
     * @return the direction the stages follow each other in
     */
    public final Orientation getOrientation() {
        return orientation.get();
    }

    /**
     * Sets the direction the stages follow each other in.
     *
     * @param value the direction the stages follow each other in
     */
    public final void setOrientation(Orientation value) {
        orientation.set(value);
    }

    // ==================== Stage gap ====================

    private final DoubleProperty stageGap = new SimpleStyleableDoubleProperty(
            StyleableProperties.STAGE_GAP, this, "stageGap", DEFAULT_STAGE_GAP) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The distance between two stages in pixels. The initial value is 4.
     *
     * @return the stage-gap property
     */
    public final DoubleProperty stageGapProperty() {
        return stageGap;
    }

    /**
     * Returns the distance between two stages.
     *
     * @return the distance between two stages in pixels
     */
    public final double getStageGap() {
        return stageGap.get();
    }

    /**
     * Sets the distance between two stages.
     *
     * @param value the distance between two stages in pixels
     */
    public final void setStageGap(double value) {
        stageGap.set(value);
    }

    // ==================== Stage radius ====================

    private final DoubleProperty stageRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.STAGE_RADIUS, this, "stageRadius", DEFAULT_STAGE_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners of the stages in pixels. The initial value is 6.
     *
     * @return the stage-radius property
     */
    public final DoubleProperty stageRadiusProperty() {
        return stageRadius;
    }

    /**
     * Returns the radius of the corners of the stages.
     *
     * @return the radius of the corners of the stages in pixels
     */
    public final double getStageRadius() {
        return stageRadius.get();
    }

    /**
     * Sets the radius of the corners of the stages.
     *
     * @param value the radius of the corners of the stages in pixels
     */
    public final void setStageRadius(double value) {
        stageRadius.set(value);
    }

    // ==================== Smooth ====================

    private final BooleanProperty smooth = new SimpleStyleableBooleanProperty(
            StyleableProperties.SMOOTH, this, "smooth", false) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the sides of the stages are curves instead of straight lines. The initial value is
     * {@code false}.
     *
     * @return the smooth property
     */
    public final BooleanProperty smoothProperty() {
        return smooth;
    }

    /**
     * Returns whether the sides of the stages are curves.
     *
     * @return {@code true} if the sides of the stages are curves
     */
    public final boolean isSmooth() {
        return smooth.get();
    }

    /**
     * Sets whether the sides of the stages are curves.
     *
     * @param value whether the sides of the stages are curves
     */
    public final void setSmooth(boolean value) {
        smooth.set(value);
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
     * Whether the name and the value of each stage are beside it, where there is room for them.
     * The initial value is {@code true}.
     *
     * @return the labels-visible property
     */
    public final BooleanProperty labelsVisibleProperty() {
        return labelsVisible;
    }

    /**
     * Returns whether the name and the value of each stage are beside it.
     *
     * @return {@code true} if the name and the value of each stage are beside it
     */
    public final boolean isLabelsVisible() {
        return labelsVisible.get();
    }

    /**
     * Sets whether the name and the value of each stage are beside it.
     *
     * @param value whether the name and the value of each stage are beside it
     */
    public final void setLabelsVisible(boolean value) {
        labelsVisible.set(value);
    }

    // ==================== Conversions visible ====================

    private final BooleanProperty conversionsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.CONVERSIONS_VISIBLE, this, "conversionsVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the conversion rate is between each two stages, where there is room for it. The
     * initial value is {@code true}.
     *
     * @return the conversions-visible property
     */
    public final BooleanProperty conversionsVisibleProperty() {
        return conversionsVisible;
    }

    /**
     * Returns whether the conversion rate is between each two stages.
     *
     * @return {@code true} if the conversion rate is between each two stages
     */
    public final boolean isConversionsVisible() {
        return conversionsVisible.get();
    }

    /**
     * Sets whether the conversion rate is between each two stages.
     *
     * @param value whether the conversion rate is between each two stages
     */
    public final void setConversionsVisible(boolean value) {
        conversionsVisible.set(value);
    }

    // ==================== Of-previous text ====================

    private final StringProperty ofPreviousText =
            new SimpleStringProperty(this, "ofPreviousText", Translations.text("RXFunnelChart.ofPrevious")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * What the tooltip calls the part of the stage before that reached a stage. The initial value
     * comes from the translations; {@code null} and an empty text leave the place of the name empty.
     *
     * @return the of-previous-text property
     */
    public final StringProperty ofPreviousTextProperty() {
        return ofPreviousText;
    }

    /**
     * Returns the name of the part of the stage before.
     *
     * @return the name of the part of the stage before, or {@code null}
     */
    public final String getOfPreviousText() {
        return ofPreviousText.get();
    }

    /**
     * Sets the name of the part of the stage before.
     *
     * @param value the name of the part of the stage before, or {@code null}
     */
    public final void setOfPreviousText(String value) {
        ofPreviousText.set(value);
    }

    // ==================== Of-first text ====================

    private final StringProperty ofFirstText =
            new SimpleStringProperty(this, "ofFirstText", Translations.text("RXFunnelChart.ofFirst")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * What the tooltip calls the part of the first visible stage that reached a stage. The initial
     * value comes from the translations; {@code null} and an empty text leave the place of the name
     * empty.
     *
     * @return the of-first-text property
     */
    public final StringProperty ofFirstTextProperty() {
        return ofFirstText;
    }

    /**
     * Returns the name of the part of the first stage.
     *
     * @return the name of the part of the first stage, or {@code null}
     */
    public final String getOfFirstText() {
        return ofFirstText.get();
    }

    /**
     * Sets the name of the part of the first stage.
     *
     * @param value the name of the part of the first stage, or {@code null}
     */
    public final void setOfFirstText(String value) {
        ofFirstText.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXFunnelChart, Orientation> ORIENTATION = new PropertyMetaData<>(
                "-fx-orientation", StyleConverter.getEnumConverter(Orientation.class), Orientation.VERTICAL,
                RXFunnelChart::orientationProperty);

        private static final CssMetaData<RXFunnelChart, Number> STAGE_GAP = new PropertyMetaData<>(
                "-rx-stage-gap", StyleConverter.getSizeConverter(), DEFAULT_STAGE_GAP, RXFunnelChart::stageGapProperty);

        private static final CssMetaData<RXFunnelChart, Number> STAGE_RADIUS = new PropertyMetaData<>(
                "-rx-stage-radius", StyleConverter.getSizeConverter(), DEFAULT_STAGE_RADIUS,
                RXFunnelChart::stageRadiusProperty);

        private static final CssMetaData<RXFunnelChart, Boolean> SMOOTH = new PropertyMetaData<>(
                "-rx-smooth", StyleConverter.getBooleanConverter(), false, RXFunnelChart::smoothProperty);

        private static final CssMetaData<RXFunnelChart, Boolean> LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXFunnelChart::labelsVisibleProperty);

        private static final CssMetaData<RXFunnelChart, Boolean> CONVERSIONS_VISIBLE = new PropertyMetaData<>(
                "-rx-conversions-visible", StyleConverter.getBooleanConverter(), true,
                RXFunnelChart::conversionsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, ORIENTATION, STAGE_GAP, STAGE_RADIUS, SMOOTH, LABELS_VISIBLE,
                    CONVERSIONS_VISIBLE);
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
