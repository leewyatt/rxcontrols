package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.SparklinePlot;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows the course of a row of numbers in the size of a line of text: next to a figure, on a
 * card or in the cells of a table. It has no axes, names or legend.
 *
 * <pre>{@code
 * RXSparkline sparkline = new RXSparkline(12, 18, 15, 22, 19, 27);
 * sparkline.setType(RXSparkline.Type.AREA);
 * }</pre>
 *
 * <p>Changes in the list of the {@link #dataProperty() data} are drawn with the next layout, in
 * one transition; when values leave at the start and others are added at the end, the picture
 * moves sideways. Another list shows at once, since it is about something else. A table cell
 * can therefore show the list of each row it is used for:</p>
 *
 * <pre>{@code
 * trend.setCellFactory(column -> new RXTableCell<>() {
 *     private final RXSparkline sparkline = new RXSparkline();
 *
 *     @Override
 *     protected void updateItem(ObservableList<Number> values, boolean empty) {
 *         super.updateItem(values, empty);
 *         sparkline.setData(values);
 *         setGraphic(empty ? null : sparkline);
 *     }
 * });
 * }</pre>
 *
 * <p>Rows can only be compared if they have the same range: turn
 * {@link #autoRangingProperty() autoRanging} off and set the bounds.</p>
 *
 * <p>The color is the looked-up color {@code -rx-chart-color-1}, which a stylesheet can set on
 * {@code .rx-sparkline}, unless the {@link #colorProperty() color} is set.</p>
 */
public class RXSparkline extends Region {

    /**
     * How the values are drawn.
     */
    public enum Type {

        /** As a line. */
        LINE,

        /** As a line with the area below it filled. */
        AREA,

        /** As bars that start at zero. */
        BAR
    }

    private static final String DEFAULT_STYLE_CLASS = "rx-sparkline";
    private static final double PREF_WIDTH = 100.0;
    private static final double PREF_HEIGHT = 24.0;
    private static final double DEFAULT_UPPER_BOUND = 100.0;
    private static final Color FALLBACK_COLOR = Color.web("#346cdf");
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(700.0);

    private final InvalidationListener dataListener = observable -> refresh();
    private final InvalidationListener weakDataListener = new WeakInvalidationListener(dataListener);
    private final SparklinePlot plot = new SparklinePlot(this, new Host());

    /**
     * Creates an empty sparkline.
     */
    public RXSparkline() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a sparkline.
     *
     * @param values the values; {@code null} stands for a missing one
     */
    public RXSparkline(Number... values) {
        this(FXCollections.observableArrayList(values));
    }

    /**
     * Creates a sparkline that shows the given list.
     *
     * @param data the values
     */
    public RXSparkline(ObservableList<Number> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        getChildren().add(plot);
        setData(data);
        RXTreeShowingProperty.of(this).addListener(observable -> showingChanged());
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * Plays the entrance again. While the sparkline is not showing, it waits until it does. It
     * does nothing while the sparkline is not {@link #animatedProperty() animated}.
     */
    public final void playEntrance() {
        plot.playEntrance();
    }

    private void refresh() {
        plot.refresh();
    }

    private void showingChanged() {
        if (RXTreeShowingProperty.of(this).get()) {
            refresh();
        }
    }

    // ==================== Data ====================

    private final ObjectProperty<ObservableList<Number>> data = new SimpleObjectProperty<>(this, "data") {

        private ObservableList<Number> old;

        @Override
        protected void invalidated() {
            if (old != null) {
                old.removeListener(weakDataListener);
            }
            old = get();
            if (old != null) {
                old.addListener(weakDataListener);
            }
            refresh();
        }
    };

    /**
     * The values. {@code null} and {@code NaN} in the list stand for a missing value, which
     * leaves a gap. {@code null} instead of a list is shown like an empty one.
     *
     * @return the data property
     */
    public final ObjectProperty<ObservableList<Number>> dataProperty() {
        return data;
    }

    /**
     * Returns the values.
     *
     * @return the values, or {@code null}
     */
    public final ObservableList<Number> getData() {
        return data.get();
    }

    /**
     * Sets the values.
     *
     * @param value the values, or {@code null}
     */
    public final void setData(ObservableList<Number> value) {
        data.set(value);
    }

    // ==================== Type ====================

    private final ObjectProperty<Type> type = new SimpleStyleableObjectProperty<>(
            StyleableProperties.TYPE, this, "type", Type.LINE) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * How the values are drawn. The initial value is {@link Type#LINE}; {@code null} is drawn like it.
     *
     * @return the type property
     */
    public final ObjectProperty<Type> typeProperty() {
        return type;
    }

    /**
     * Returns how the values are drawn.
     *
     * @return how the values are drawn
     */
    public final Type getType() {
        return type.get();
    }

    /**
     * Sets how the values are drawn.
     *
     * @param value how the values are drawn
     */
    public final void setType(Type value) {
        type.set(value);
    }

    // ==================== Smooth ====================

    private final BooleanProperty smooth = new SimpleStyleableBooleanProperty(
            StyleableProperties.SMOOTH, this, "smooth", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the line is a curve through the values instead of straight pieces. The initial value
     * is {@code true}.
     *
     * @return the smooth property
     */
    public final BooleanProperty smoothProperty() {
        return smooth;
    }

    /**
     * Returns whether the line is a curve.
     *
     * @return {@code true} if the line is a curve
     */
    public final boolean isSmooth() {
        return smooth.get();
    }

    /**
     * Sets whether the line is a curve.
     *
     * @param value whether the line is a curve
     */
    public final void setSmooth(boolean value) {
        smooth.set(value);
    }

    // ==================== Color ====================

    private final ObjectProperty<Color> color = new SimpleObjectProperty<>(
            this, "color") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The color. {@code null}, the default, takes the theme color {@code -rx-chart-color-1}.
     *
     * @return the color property
     */
    public final ObjectProperty<Color> colorProperty() {
        return color;
    }

    /**
     * Returns the color.
     *
     * @return the color, or {@code null}
     */
    public final Color getColor() {
        return color.get();
    }

    /**
     * Sets the color.
     *
     * @param value the color, or {@code null}
     */
    public final void setColor(Color value) {
        color.set(value);
    }

    // ==================== Last point visible ====================

    private final BooleanProperty lastPointVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.LAST_POINT_VISIBLE, this, "lastPointVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the last value stands out: with a dot on a line, in the full color among paler bars.
     * The initial value is {@code true}.
     *
     * @return the last-point-visible property
     */
    public final BooleanProperty lastPointVisibleProperty() {
        return lastPointVisible;
    }

    /**
     * Returns whether the last value stands out.
     *
     * @return {@code true} if the last value stands out
     */
    public final boolean isLastPointVisible() {
        return lastPointVisible.get();
    }

    /**
     * Sets whether the last value stands out.
     *
     * @param value whether the last value stands out
     */
    public final void setLastPointVisible(boolean value) {
        lastPointVisible.set(value);
    }

    // ==================== Extreme points visible ====================

    private final BooleanProperty extremePointsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.EXTREME_POINTS_VISIBLE, this, "extremePointsVisible", false) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the highest and the lowest value stand out like the
     * {@linkplain #lastPointVisibleProperty() last one}. The initial value is {@code false}.
     *
     * @return the extreme-points-visible property
     */
    public final BooleanProperty extremePointsVisibleProperty() {
        return extremePointsVisible;
    }

    /**
     * Returns whether the highest and the lowest value stand out.
     *
     * @return {@code true} if the highest and the lowest value stand out
     */
    public final boolean isExtremePointsVisible() {
        return extremePointsVisible.get();
    }

    /**
     * Sets whether the highest and the lowest value stand out.
     *
     * @param value whether the highest and the lowest value stand out
     */
    public final void setExtremePointsVisible(boolean value) {
        extremePointsVisible.set(value);
    }

    // ==================== Auto ranging ====================

    private final BooleanProperty autoRanging = new SimpleBooleanProperty(
            this, "autoRanging", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the height follows the values: from the lowest to the highest one, for bars from
     * zero. Otherwise it goes from the {@link #lowerBoundProperty() lower} to the
     * {@link #upperBoundProperty() upper bound}, unless the lower one is not less than the upper one.
     * The initial value is {@code true}.
     *
     * @return the auto-ranging property
     */
    public final BooleanProperty autoRangingProperty() {
        return autoRanging;
    }

    /**
     * Returns whether the height follows the values.
     *
     * @return {@code true} if the height follows the values
     */
    public final boolean isAutoRanging() {
        return autoRanging.get();
    }

    /**
     * Sets whether the height follows the values.
     *
     * @param value whether the height follows the values
     */
    public final void setAutoRanging(boolean value) {
        autoRanging.set(value);
    }

    // ==================== Lower bound ====================

    private final DoubleProperty lowerBound = new SimpleDoubleProperty(
            this, "lowerBound") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value at the bottom, unless the range is {@link #autoRangingProperty() auto-ranging}. Lower
     * values are drawn at the bottom, too. The initial value is 0.
     *
     * @return the lower-bound property
     */
    public final DoubleProperty lowerBoundProperty() {
        return lowerBound;
    }

    /**
     * Returns the value at the bottom.
     *
     * @return the value at the bottom
     */
    public final double getLowerBound() {
        return lowerBound.get();
    }

    /**
     * Sets the value at the bottom.
     *
     * @param value the value at the bottom
     */
    public final void setLowerBound(double value) {
        lowerBound.set(value);
    }

    // ==================== Upper bound ====================

    private final DoubleProperty upperBound = new SimpleDoubleProperty(
            this, "upperBound", DEFAULT_UPPER_BOUND) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The value at the top, unless the range is {@link #autoRangingProperty() auto-ranging}. Higher
     * values are drawn at the top, too. The initial value is 100.
     *
     * @return the upper-bound property
     */
    public final DoubleProperty upperBoundProperty() {
        return upperBound;
    }

    /**
     * Returns the value at the top.
     *
     * @return the value at the top
     */
    public final double getUpperBound() {
        return upperBound.get();
    }

    /**
     * Sets the value at the top.
     *
     * @param value the value at the top
     */
    public final void setUpperBound(double value) {
        upperBound.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new SimpleStyleableBooleanProperty(
            StyleableProperties.ANIMATED, this, "animated", true);

    /**
     * Whether the sparkline plays an entrance when it shows first and moves from one state of its
     * data to the next. The initial value is {@code true}.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the sparkline plays an entrance and moves to new values.
     *
     * @return {@code true} if the sparkline plays an entrance and moves to new values
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the sparkline plays an entrance and moves to new values.
     *
     * @param value whether the sparkline plays an entrance and moves to new values
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation duration ====================

    private final ObjectProperty<Duration> animationDuration = new SimpleStyleableObjectProperty<>(
            StyleableProperties.ANIMATION_DURATION, this, "animationDuration", DEFAULT_ANIMATION_DURATION);

    /**
     * The length of the entrance and of every other transition, while the sparkline is
     * {@link #animatedProperty() animated}. The initial value is 700 ms; {@code null}, zero and
     * a negative value turn the transitions off.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the length of the transitions.
     *
     * @return the length of the transitions, or {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the length of the transitions.
     *
     * @param value the length of the transitions, or {@code null}
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Hovered index ====================

    private final ReadOnlyIntegerWrapper hoveredIndex = new ReadOnlyIntegerWrapper(this, "hoveredIndex", -1);

    /**
     * The index of the value under the pointer, which stands out in place of the last one, or
     * -1. There is no room for a tooltip: show the value next to the sparkline, for example in
     * place of the current figure. The index follows a change of the data with the next layout,
     * so until then it may lie beyond the end of a list that became shorter.
     *
     * @return the read-only hovered-index property
     */
    public final ReadOnlyIntegerProperty hoveredIndexProperty() {
        return hoveredIndex.getReadOnlyProperty();
    }

    /**
     * Returns the index of the value under the pointer.
     *
     * @return the index of the value under the pointer, or -1
     */
    public final int getHoveredIndex() {
        return hoveredIndex.get();
    }

    // ==================== Color of the theme ====================

    // The plot needs it as a value: CSS cannot make a looked-up color translucent.
    private final ObjectProperty<Paint> themeColor = new SimpleStyleableObjectProperty<>(
            StyleableProperties.THEME_COLOR) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    private final class Host implements SparklinePlot.Host {

        @Override
        public boolean isShowing() {
            return RXTreeShowingProperty.of(RXSparkline.this).get();
        }

        @Override
        public boolean canAnimate() {
            Duration duration = getAnimationDuration();
            return isAnimated() && isShowing() && duration != null && duration.greaterThan(Duration.ZERO)
                    && !duration.isIndefinite();
        }

        @Override
        public Duration animationDuration() {
            return getAnimationDuration();
        }

        @Override
        public Color color() {
            if (getColor() != null) {
                return getColor();
            }
            return themeColor.get() instanceof Color own ? own : FALLBACK_COLOR;
        }

        @Override
        public void setHoveredIndex(int index) {
            hoveredIndex.set(index);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        return snappedLeftInset() + snapSizeX(PREF_WIDTH) + snappedRightInset();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        return snappedTopInset() + snapSizeY(PREF_HEIGHT) + snappedBottomInset();
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        double left = snappedLeftInset();
        double top = snappedTopInset();
        plot.resizeRelocate(left, top, Math.max(0.0, getWidth() - left - snappedRightInset()),
                Math.max(0.0, getHeight() - top - snappedBottomInset()));
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXSparkline, Paint> THEME_COLOR = new PropertyMetaData<>(
                "-rx-chart-color-1", StyleConverter.getPaintConverter(), FALLBACK_COLOR, node -> node.themeColor);

        private static final CssMetaData<RXSparkline, Type> TYPE = new PropertyMetaData<>(
                "-rx-type", StyleConverter.getEnumConverter(Type.class), Type.LINE, RXSparkline::typeProperty);

        private static final CssMetaData<RXSparkline, Boolean> SMOOTH = new PropertyMetaData<>(
                "-rx-smooth", StyleConverter.getBooleanConverter(), true, RXSparkline::smoothProperty);

        private static final CssMetaData<RXSparkline, Boolean> LAST_POINT_VISIBLE = new PropertyMetaData<>(
                "-rx-last-point-visible", StyleConverter.getBooleanConverter(), true,
                RXSparkline::lastPointVisibleProperty);

        private static final CssMetaData<RXSparkline, Boolean> EXTREME_POINTS_VISIBLE = new PropertyMetaData<>(
                "-rx-extreme-points-visible", StyleConverter.getBooleanConverter(), false,
                RXSparkline::extremePointsVisibleProperty);

        private static final CssMetaData<RXSparkline, Boolean> ANIMATED = new PropertyMetaData<>(
                "-fx-animated", StyleConverter.getBooleanConverter(), true, RXSparkline::animatedProperty);

        private static final CssMetaData<RXSparkline, Duration> ANIMATION_DURATION = new PropertyMetaData<>(
                "-rx-animation-duration", StyleConverter.getDurationConverter(), DEFAULT_ANIMATION_DURATION,
                RXSparkline::animationDurationProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Region.getClassCssMetaData());
            Collections.addAll(styleables, THEME_COLOR, TYPE, SMOOTH, LAST_POINT_VISIBLE, EXTREME_POINTS_VISIBLE,
                    ANIMATED, ANIMATION_DURATION);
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
