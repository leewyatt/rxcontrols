package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.event.RXAnimationEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.skins.RXGaugeSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.WritableValue;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.SimpleStyleableIntegerProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * Shows a single value on an arc, such as the progress towards a goal or a load, with the
 * value as text in the middle.
 *
 * <p>The gauge extends {@link Control} so applications can replace the default
 * {@link RXGaugeSkin} with a custom skin, for example one that draws a needle.</p>
 *
 * <pre>{@code
 * RXGauge gauge = new RXGauge(76);
 * gauge.setCaption("Goal reached");
 * gauge.setValueTextFactory(value -> value.intValue() + "%");
 * }</pre>
 */
public class RXGauge extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-gauge";
    private static final double DEFAULT_MAX = 100.0;
    private static final double DEFAULT_SWEEP_ANGLE = 230.0;
    private static final double DEFAULT_BAR_THICKNESS = 18.0;
    private static final int DEFAULT_SEGMENT_COUNT = 60;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(700.0);

    /**
     * Creates a gauge at 0.
     */
    public RXGauge() {
        this(0.0);
    }

    /**
     * Creates a gauge.
     *
     * @param value the value
     */
    public RXGauge(double value) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // A null origin lets a stylesheet still make it a tab stop.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        setAccessibleRole(AccessibleRole.PROGRESS_INDICATOR);
        setValue(value);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXGaugeSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * Returns {@code false}: the gauge only displays.
     *
     * @return {@code false}
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Programmatic Playback ====================

    /**
     * Fills the arc from its start again, for example when the page with the gauge comes back.
     * While the gauge is not showing, it waits until the gauge does. It does nothing while the
     * gauge is not {@link #animatedProperty() animated}.
     */
    public final void playEntrance() {
        fireEvent(new RXAnimationEvent(RXAnimationEvent.PLAY_ANIMATION));
    }

    // ==================== Value ====================

    private final DoubleProperty value = new SimpleDoubleProperty(this, "value") {
        @Override
        protected void invalidated() {
            notifyAccessibleAttributeChanged(AccessibleAttribute.VALUE);
        }
    };

    /**
     * The value to show. It may lie outside the range: the arc is then empty or full, and the
     * text shows the value as it is. {@code NaN} shows an empty arc and no text. The initial
     * value is 0.
     *
     * @return the value property
     */
    public final DoubleProperty valueProperty() {
        return value;
    }

    /**
     * Returns the value to show.
     *
     * @return the value to show
     */
    public final double getValue() {
        return value.get();
    }

    /**
     * Sets the value to show.
     *
     * @param value the value to show
     */
    public final void setValue(double value) {
        this.value.set(value);
    }

    // ==================== Min ====================

    private final DoubleProperty min = new SimpleDoubleProperty(this, "min");

    /**
     * The value at the start of the arc. The initial value is 0.
     *
     * @return the min property
     */
    public final DoubleProperty minProperty() {
        return min;
    }

    /**
     * Returns the value at the start of the arc.
     *
     * @return the value at the start of the arc
     */
    public final double getMin() {
        return min.get();
    }

    /**
     * Sets the value at the start of the arc.
     *
     * @param value the value at the start of the arc
     */
    public final void setMin(double value) {
        min.set(value);
    }

    // ==================== Max ====================

    private final DoubleProperty max = new SimpleDoubleProperty(this, "max", DEFAULT_MAX);

    /**
     * The value at the end of the arc. The arc stays empty unless it is greater than the
     * {@link #minProperty() minimum}. The initial value is 100.
     *
     * @return the max property
     */
    public final DoubleProperty maxProperty() {
        return max;
    }

    /**
     * Returns the value at the end of the arc.
     *
     * @return the value at the end of the arc
     */
    public final double getMax() {
        return max.get();
    }

    /**
     * Sets the value at the end of the arc.
     *
     * @param value the value at the end of the arc
     */
    public final void setMax(double value) {
        max.set(value);
    }

    // ==================== Caption ====================

    private final StringProperty caption = new SimpleStringProperty(this, "caption");

    /**
     * The text below the value, such as "Goal reached". {@code null}, the initial value, and an
     * empty text show none.
     *
     * @return the caption property
     */
    public final StringProperty captionProperty() {
        return caption;
    }

    /**
     * Returns the text below the value.
     *
     * @return the text below the value, or {@code null}
     */
    public final String getCaption() {
        return caption.get();
    }

    /**
     * Sets the text below the value.
     *
     * @param value the text below the value, or {@code null}
     */
    public final void setCaption(String value) {
        caption.set(value);
    }

    // ==================== Value text factory ====================

    private final ObjectProperty<Function<Number, String>> valueTextFactory =
            new SimpleObjectProperty<>(this, "valueTextFactory");

    /**
     * Turns a value into the text in the middle and at the ends of the arc. {@code null}, the
     * initial value, formats the number for the default locale with at most two decimals, more
     * for a number close to zero.
     *
     * @return the value-text-factory property
     */
    public final ObjectProperty<Function<Number, String>> valueTextFactoryProperty() {
        return valueTextFactory;
    }

    /**
     * Returns what gives the text of a value.
     *
     * @return what gives the text of a value, or {@code null}
     */
    public final Function<Number, String> getValueTextFactory() {
        return valueTextFactory.get();
    }

    /**
     * Sets what gives the text of a value.
     *
     * @param value what gives the text of a value, or {@code null}
     */
    public final void setValueTextFactory(Function<Number, String> value) {
        valueTextFactory.set(value);
    }

    // ==================== Sweep angle ====================

    private final DoubleProperty sweepAngle = new SimpleStyleableDoubleProperty(
            StyleableProperties.SWEEP_ANGLE, this, "sweepAngle", DEFAULT_SWEEP_ANGLE);

    /**
     * The angle of the full arc in degrees, clamped to 60 to 360. The arc opens downwards; a full
     * circle starts at its top. The initial value is 230.
     *
     * @return the sweep-angle property
     */
    public final DoubleProperty sweepAngleProperty() {
        return sweepAngle;
    }

    /**
     * Returns the angle of the full arc.
     *
     * @return the angle of the full arc in degrees
     */
    public final double getSweepAngle() {
        return sweepAngle.get();
    }

    /**
     * Sets the angle of the full arc.
     *
     * @param value the angle of the full arc in degrees
     */
    public final void setSweepAngle(double value) {
        sweepAngle.set(value);
    }

    // ==================== Bar thickness ====================

    private final DoubleProperty barThickness = new SimpleStyleableDoubleProperty(
            StyleableProperties.BAR_THICKNESS, this, "barThickness", DEFAULT_BAR_THICKNESS);

    /**
     * The thickness of the arc in pixels, at most its radius. The initial value is 18.
     *
     * @return the bar-thickness property
     */
    public final DoubleProperty barThicknessProperty() {
        return barThickness;
    }

    /**
     * Returns the thickness of the arc.
     *
     * @return the thickness of the arc in pixels
     */
    public final double getBarThickness() {
        return barThickness.get();
    }

    /**
     * Sets the thickness of the arc.
     *
     * @param value the thickness of the arc in pixels
     */
    public final void setBarThickness(double value) {
        barThickness.set(value);
    }

    // ==================== Segment count ====================

    private final IntegerProperty segmentCount = new SimpleStyleableIntegerProperty(
            StyleableProperties.SEGMENT_COUNT, this, "segmentCount", DEFAULT_SEGMENT_COUNT);

    /**
     * The number of segments the arc is divided into. 0 or lower draws one continuous bar with
     * round ends. The initial value is 60.
     *
     * @return the segment-count property
     */
    public final IntegerProperty segmentCountProperty() {
        return segmentCount;
    }

    /**
     * Returns the number of segments of the arc.
     *
     * @return the number of segments of the arc
     */
    public final int getSegmentCount() {
        return segmentCount.get();
    }

    /**
     * Sets the number of segments of the arc.
     *
     * @param value the number of segments of the arc
     */
    public final void setSegmentCount(int value) {
        segmentCount.set(value);
    }

    // ==================== Low color ====================

    private final ObjectProperty<Color> lowColor = new SimpleStyleableObjectProperty<>(
            StyleableProperties.LOW_COLOR, this, "lowColor", null);

    /**
     * The color at the start of the arc. The theme sets it unless the application does;
     * {@code null} is drawn like the {@link #highColorProperty() high color}.
     *
     * @return the low-color property
     */
    public final ObjectProperty<Color> lowColorProperty() {
        return lowColor;
    }

    /**
     * Returns the color at the start of the arc.
     *
     * @return the color at the start of the arc, or {@code null}
     */
    public final Color getLowColor() {
        return lowColor.get();
    }

    /**
     * Sets the color at the start of the arc.
     *
     * @param value the color at the start of the arc, or {@code null}
     */
    public final void setLowColor(Color value) {
        lowColor.set(value);
    }

    // ==================== High color ====================

    private final ObjectProperty<Color> highColor = new SimpleStyleableObjectProperty<>(
            StyleableProperties.HIGH_COLOR, this, "highColor", null);

    /**
     * The color at the end of the arc. The theme sets it unless the application does;
     * {@code null} is drawn in blue.
     *
     * @return the high-color property
     */
    public final ObjectProperty<Color> highColorProperty() {
        return highColor;
    }

    /**
     * Returns the color at the end of the arc.
     *
     * @return the color at the end of the arc, or {@code null}
     */
    public final Color getHighColor() {
        return highColor.get();
    }

    /**
     * Sets the color at the end of the arc.
     *
     * @param value the color at the end of the arc, or {@code null}
     */
    public final void setHighColor(Color value) {
        highColor.set(value);
    }

    // ==================== Bound labels visible ====================

    private final BooleanProperty boundLabelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.BOUND_LABELS_VISIBLE, this, "boundLabelsVisible", true);

    /**
     * Whether the lowest and the highest value stand at the ends of the arc. The initial value is
     * {@code true}.
     *
     * @return the bound-labels-visible property
     */
    public final BooleanProperty boundLabelsVisibleProperty() {
        return boundLabelsVisible;
    }

    /**
     * Returns whether the lowest and the highest value stand at the ends of the arc.
     *
     * @return {@code true} if the lowest and the highest value stand at the ends of the arc
     */
    public final boolean isBoundLabelsVisible() {
        return boundLabelsVisible.get();
    }

    /**
     * Sets whether the lowest and the highest value stand at the ends of the arc.
     *
     * @param value whether the lowest and the highest value stand at the ends of the arc
     */
    public final void setBoundLabelsVisible(boolean value) {
        boundLabelsVisible.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new SimpleStyleableBooleanProperty(
            StyleableProperties.ANIMATED, this, "animated", true);

    /**
     * Whether the arc moves to a new value, and fills up when the gauge first appears. The
     * initial value is {@code true}. Turn it off while {@link #valueProperty() value} is bound to
     * something that moves by itself, such as the progress of a task: every change starts a new
     * transition, and the arc would lag behind.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the arc moves to a new value.
     *
     * @return {@code true} if the arc moves to a new value
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the arc moves to a new value.
     *
     * @param value whether the arc moves to a new value
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation duration ====================

    private final ObjectProperty<Duration> animationDuration = new SimpleStyleableObjectProperty<>(
            StyleableProperties.ANIMATION_DURATION, this, "animationDuration", DEFAULT_ANIMATION_DURATION);

    /**
     * How long the arc takes to reach a new value. {@code null}, zero and an unusable duration
     * jump. The initial value is 700 ms.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns how long the arc takes to reach a new value.
     *
     * @return how long the arc takes to reach a new value, or {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets how long the arc takes to reach a new value.
     *
     * @param value how long the arc takes to reach a new value, or {@code null}
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Accessibility ====================

    /** {@inheritDoc} */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        switch (attribute) {
            case VALUE:
                return getValue();
            case MIN_VALUE:
                return getMin();
            case MAX_VALUE:
                return getMax();
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXGauge, Number> SWEEP_ANGLE = new PropertyMetaData<>(
                "-rx-sweep-angle", StyleConverter.getSizeConverter(), DEFAULT_SWEEP_ANGLE, RXGauge::sweepAngleProperty);

        private static final CssMetaData<RXGauge, Number> BAR_THICKNESS = new PropertyMetaData<>(
                "-rx-bar-thickness", StyleConverter.getSizeConverter(), DEFAULT_BAR_THICKNESS,
                RXGauge::barThicknessProperty);

        private static final CssMetaData<RXGauge, Number> SEGMENT_COUNT = new PropertyMetaData<>(
                "-rx-segment-count", StyleConverter.getSizeConverter(), DEFAULT_SEGMENT_COUNT,
                RXGauge::segmentCountProperty);

        private static final CssMetaData<RXGauge, Color> LOW_COLOR = new PropertyMetaData<>(
                "-rx-low-color", StyleConverter.getColorConverter(), null, RXGauge::lowColorProperty);

        private static final CssMetaData<RXGauge, Color> HIGH_COLOR = new PropertyMetaData<>(
                "-rx-high-color", StyleConverter.getColorConverter(), null, RXGauge::highColorProperty);

        private static final CssMetaData<RXGauge, Boolean> BOUND_LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-bound-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXGauge::boundLabelsVisibleProperty);

        private static final CssMetaData<RXGauge, Boolean> ANIMATED = new PropertyMetaData<>(
                "-fx-animated", StyleConverter.getBooleanConverter(), true, RXGauge::animatedProperty);

        private static final CssMetaData<RXGauge, Duration> ANIMATION_DURATION = new PropertyMetaData<>(
                "-rx-animation-duration", StyleConverter.getDurationConverter(), DEFAULT_ANIMATION_DURATION,
                RXGauge::animationDurationProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, SWEEP_ANGLE, BAR_THICKNESS, SEGMENT_COUNT, LOW_COLOR, HIGH_COLOR,
                    BOUND_LABELS_VISIBLE, ANIMATED, ANIMATION_DURATION);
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
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
