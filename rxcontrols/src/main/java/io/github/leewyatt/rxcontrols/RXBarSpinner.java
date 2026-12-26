package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXBarSpinnerSkin;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.WritableValue;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableIntegerProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Indeterminate loading indicator that animates a row of vertical bars whose
 * heights rise and fall in a staggered phase, evoking an audio equalizer. Use
 * cases: inline "loading" indicators next to media controls, decorative
 * activity badges, "now playing" markers. The bars carry no data —
 * unlike {@link RXAudioSpectrum} it does not consume real spectrum data, and
 * unlike {@link RXCircularProgressIndicator} it has no determinate progress.
 *
 * <p>Four animation variants are exposed via {@link #animationModeProperty() animationMode}:
 * <ul>
 *   <li>{@link AnimationMode#WAVE} (default) — every bar is always oscillating on a
 *       smooth sine curve; per-bar phase offset of {@code i / barCount}
 *       produces one continuous travelling wave across the row</li>
 *   <li>{@link AnimationMode#BOUNCE} — each bar bounces up and back during half of
 *       its local cycle and rests at the minimum height for the other half;
 *       with the same phase offset only a subset of bars is bouncing at any
 *       instant, reading as a sequence of pings rather than a flowing wave</li>
 *   <li>{@link AnimationMode#PULSE} — all bars share the same phase and oscillate
 *       on the smooth sine curve in lock-step; the row breathes up and down
 *       as a single block, like a heartbeat</li>
 *   <li>{@link AnimationMode#RANDOM} — each bar runs at its own frequency and
 *       phase offset (deterministic, not actually random), so the row reads as
 *       uncorrelated jitter — a "fake spectrum analyser" effect</li>
 * </ul>
 *
 * <p>By default bars do not collapse fully: {@link #minBarHeightRatioProperty()
 * minBarHeightRatio} floors them at a fraction of {@link #barHeightProperty()
 * barHeight} so the row stays visually present at the trough of the cycle.
 * The default skin renders each bar as a {@code .bar} region; the first and
 * last bars expose {@code :first} and {@code :last} pseudo-classes for CSS
 * theming.
 *
 * <p>Setting {@link #cycleDurationProperty() cycleDuration} to {@code null}
 * or any value {@code <= 0} stops the animation — the bars snap to their
 * resting pose (every bar at the minimum height) so the static frame stays
 * predictable. The animation also auto-pauses whenever the host window or
 * any ancestor is hidden, so an off-screen indicator does not burn CPU.
 *
 * <p>This control does not extend
 * {@link javafx.scene.control.ProgressIndicator}, so it has no determinate
 * mode and is not bindable to {@code Task#progressProperty()}. Assistive
 * technology reports it as a progress indicator in the indeterminate state.
 */
public class RXBarSpinner extends Control {

    /**
     * Animation variant for {@link RXBarSpinner}.
     */
    public enum AnimationMode {
        /**
         * Smooth sine wave across the row. Every bar is always oscillating
         * along the curve, so adjacent bars rise and fall in phase continuity
         * and the row reads as one flowing wave.
         */
        WAVE,
        /**
         * Half-cycle bounce with a rest period. Each bar climbs to peak height
         * and falls back during the first half of its local cycle, then sits
         * at the minimum height for the second half. Combined with the per-bar
         * phase offset only a subset of bars is bouncing at any instant — the
         * row reads as a sequence of discrete pings.
         */
        BOUNCE,
        /**
         * Synchronized "heartbeat" — every bar shares the same phase and
         * oscillates in lock-step, so the row rises and falls as a single
         * block. There is no travelling wave; the row breathes.
         */
        PULSE,
        /**
         * Per-bar independent oscillation. Each bar runs at its own
         * (deterministic, not actually stochastic) frequency and phase offset,
         * so the heights look uncorrelated — a "fake spectrum analyser" feel.
         * The pattern repeats over a long period determined by the bundled
         * frequency table.
         */
        RANDOM
    }

    private static final String DEFAULT_STYLE_CLASS = "rx-bar-spinner";

    // ==================== Public Defaults ====================

    /**
     * Default {@link AnimationMode}.
     */
    public static final AnimationMode DEFAULT_ANIMATION_MODE = AnimationMode.WAVE;

    /**
     * Default number of bars.
     */
    private static final int DEFAULT_BAR_COUNT = 5;

    /**
     * Default bar width, in pixels.
     */
    private static final double DEFAULT_BAR_WIDTH = 4.0;

    /**
     * Default peak bar height, in pixels.
     */
    private static final double DEFAULT_BAR_HEIGHT = 24.0;

    /**
     * Default horizontal gap between adjacent bars, in pixels.
     */
    private static final double DEFAULT_BAR_GAP = 4.0;

    /**
     * Default cycle duration for one full staggered pass over all bars.
     */
    private static final Duration DEFAULT_CYCLE_DURATION = Duration.millis(1000.0);

    /**
     * Default minimum-bar-height ratio. Bars never shrink below
     * {@code barHeight * DEFAULT_MIN_BAR_HEIGHT_RATIO} so the row stays
     * visually present at the trough of the cycle.
     */
    private static final double DEFAULT_MIN_BAR_HEIGHT_RATIO = 0.2;

    // ==================== Constructors ====================

    /**
     * Creates an indicator with the {@linkplain #DEFAULT_ANIMATION_MODE default animation mode}.
     */
    public RXBarSpinner() {
        this(DEFAULT_ANIMATION_MODE);
    }

    /**
     * Creates an indicator with the given animation mode.
     *
     * @param animationMode the initial animation mode; {@code null} falls back
     *                      to {@link #DEFAULT_ANIMATION_MODE}
     */
    public RXBarSpinner(AnimationMode animationMode) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // Display-only control: initialize focusTraversable to false with a null
        // StyleOrigin so CSS can still override it, mirroring ProgressIndicator.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        setAccessibleRole(AccessibleRole.PROGRESS_INDICATOR);
        setAnimationMode(animationMode == null ? DEFAULT_ANIMATION_MODE : animationMode);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXBarSpinnerSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The indicator takes no input, so it is not focus traversable.</p>
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Animation Mode ====================

    private final ObjectProperty<AnimationMode> animationMode = new StyleableObjectProperty<>(DEFAULT_ANIMATION_MODE) {
        @Override
        public Object getBean() {
            return RXBarSpinner.this;
        }

        @Override
        public String getName() {
            return "animationMode";
        }

        @Override
        public CssMetaData<RXBarSpinner, AnimationMode> getCssMetaData() {
            return StyleableProperties.ANIMATION_MODE;
        }
    };

    /**
     * Animation variant. A {@code null} value is not rejected; it resolves to
     * the default {@link #DEFAULT_ANIMATION_MODE} at the use site.
     *
     * @return the animation-mode property
     */
    public final ObjectProperty<AnimationMode> animationModeProperty() {
        return animationMode;
    }

    /**
     * Returns the current animation mode.
     *
     * @return the animation mode
     */
    public final AnimationMode getAnimationMode() {
        return animationMode.get();
    }

    /**
     * Sets the animation mode.
     *
     * @param value the animation mode, or {@code null} to fall back to the default
     */
    public final void setAnimationMode(AnimationMode value) {
        animationMode.set(value);
    }

    // ==================== Bar Count ====================

    private final IntegerProperty barCount = new StyleableIntegerProperty(DEFAULT_BAR_COUNT) {
        @Override
        public Object getBean() {
            return RXBarSpinner.this;
        }

        @Override
        public String getName() {
            return "barCount";
        }

        @Override
        public CssMetaData<RXBarSpinner, Number> getCssMetaData() {
            return StyleableProperties.BAR_COUNT;
        }
    };

    /**
     * Number of bars in the row. Values less than or equal to {@code 0}
     * render no bar regions. Positive values render that many bar regions;
     * very large values may incur corresponding layout and rendering cost.
     *
     * @return the bar-count property
     */
    public final IntegerProperty barCountProperty() {
        return barCount;
    }

    /**
     * Returns the bar count.
     *
     * @return the bar count
     */
    public final int getBarCount() {
        return barCount.get();
    }

    /**
     * Sets the number of bars in the row. Values less than or equal to
     * {@code 0} render no bar regions.
     *
     * @param value the bar count
     */
    public final void setBarCount(int value) {
        barCount.set(value);
    }

    // ==================== Bar Width ====================

    private final DoubleProperty barWidth = new StyleableDoubleProperty(DEFAULT_BAR_WIDTH) {
        @Override
        public Object getBean() {
            return RXBarSpinner.this;
        }

        @Override
        public String getName() {
            return "barWidth";
        }

        @Override
        public CssMetaData<RXBarSpinner, Number> getCssMetaData() {
            return StyleableProperties.BAR_WIDTH;
        }
    };

    /**
     * Width of each bar, in pixels. Negative values and {@code NaN} are
     * treated as {@code 0} at render time (the bar collapses to invisible).
     *
     * @return the bar-width property
     */
    public final DoubleProperty barWidthProperty() {
        return barWidth;
    }

    /**
     * Returns the bar width.
     *
     * @return the bar width
     */
    public final double getBarWidth() {
        return barWidth.get();
    }

    /**
     * Sets the bar width.
     *
     * @param value the bar width
     */
    public final void setBarWidth(double value) {
        barWidth.set(value);
    }

    // ==================== Bar Height ====================

    private final DoubleProperty barHeight = new StyleableDoubleProperty(DEFAULT_BAR_HEIGHT) {
        @Override
        public Object getBean() {
            return RXBarSpinner.this;
        }

        @Override
        public String getName() {
            return "barHeight";
        }

        @Override
        public CssMetaData<RXBarSpinner, Number> getCssMetaData() {
            return StyleableProperties.BAR_HEIGHT;
        }
    };

    /**
     * Peak height of each bar, in pixels. Drives the control's
     * {@code prefHeight}. Negative values and {@code NaN} are treated as
     * {@code 0} at render time.
     *
     * @return the bar-height property
     */
    public final DoubleProperty barHeightProperty() {
        return barHeight;
    }

    /**
     * Returns the bar height.
     *
     * @return the bar height
     */
    public final double getBarHeight() {
        return barHeight.get();
    }

    /**
     * Sets the bar height.
     *
     * @param value the bar height
     */
    public final void setBarHeight(double value) {
        barHeight.set(value);
    }

    // ==================== Bar Gap ====================

    private final DoubleProperty barGap = new StyleableDoubleProperty(DEFAULT_BAR_GAP) {
        @Override
        public Object getBean() {
            return RXBarSpinner.this;
        }

        @Override
        public String getName() {
            return "barGap";
        }

        @Override
        public CssMetaData<RXBarSpinner, Number> getCssMetaData() {
            return StyleableProperties.BAR_GAP;
        }
    };

    /**
     * Horizontal gap between adjacent bars, in pixels. Negative values and
     * {@code NaN} are treated as {@code 0} at render time.
     *
     * @return the bar-gap property
     */
    public final DoubleProperty barGapProperty() {
        return barGap;
    }

    /**
     * Returns the bar gap.
     *
     * @return the bar gap
     */
    public final double getBarGap() {
        return barGap.get();
    }

    /**
     * Sets the bar gap.
     *
     * @param value the bar gap
     */
    public final void setBarGap(double value) {
        barGap.set(value);
    }

    // ==================== Cycle Duration ====================

    private final ObjectProperty<Duration> cycleDuration =
            new StyleableObjectProperty<>(DEFAULT_CYCLE_DURATION) {
                @Override
                public Object getBean() {
                    return RXBarSpinner.this;
                }

                @Override
                public String getName() {
                    return "cycleDuration";
                }

                @Override
                public CssMetaData<RXBarSpinner, Duration> getCssMetaData() {
                    return StyleableProperties.CYCLE_DURATION;
                }
            };

    /**
     * Duration of one full staggered pass over all bars. A value of
     * {@code null} or any {@code Duration} less than or equal to
     * {@link Duration#ZERO} suppresses the animation — the bars collapse to
     * their resting pose (every bar at the minimum height).
     *
     * @return the cycle-duration property
     */
    public final ObjectProperty<Duration> cycleDurationProperty() {
        return cycleDuration;
    }

    /**
     * Returns the cycle duration.
     *
     * @return the cycle duration
     */
    public final Duration getCycleDuration() {
        return cycleDuration.get();
    }

    /**
     * Sets the cycle duration.
     *
     * @param value the cycle duration
     */
    public final void setCycleDuration(Duration value) {
        cycleDuration.set(value);
    }

    // ==================== Min Bar Height Ratio ====================

    private final DoubleProperty minBarHeightRatio =
            new StyleableDoubleProperty(DEFAULT_MIN_BAR_HEIGHT_RATIO) {
                @Override
                public Object getBean() {
                    return RXBarSpinner.this;
                }

                @Override
                public String getName() {
                    return "minBarHeightRatio";
                }

                @Override
                public CssMetaData<RXBarSpinner, Number> getCssMetaData() {
                    return StyleableProperties.MIN_BAR_HEIGHT_RATIO;
                }
            };

    /**
     * Lower-bound bar height, expressed as a fraction of
     * {@link #barHeightProperty() barHeight}. {@code 0} lets each bar
     * collapse fully at the trough of its phase; {@code 1} flattens the
     * animation (every bar always at peak height). Values outside
     * {@code [0, 1]} are clamped at render time.
     *
     * @return the min-bar-height-ratio property
     */
    public final DoubleProperty minBarHeightRatioProperty() {
        return minBarHeightRatio;
    }

    /**
     * Returns the min bar height ratio.
     *
     * @return the min bar height ratio
     */
    public final double getMinBarHeightRatio() {
        return minBarHeightRatio.get();
    }

    /**
     * Sets the min bar height ratio.
     *
     * @param value the min bar height ratio
     */
    public final void setMinBarHeightRatio(double value) {
        minBarHeightRatio.set(value);
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     *
     * <p>{@code INDETERMINATE} is always {@code true}: the control shows that work
     * is in progress, never how much of it is done.</p>
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.INDETERMINATE) {
            return Boolean.TRUE;
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    // ==================== CSS Metadata ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXBarSpinner, AnimationMode> ANIMATION_MODE =
                new CssMetaData<>("-rx-animation-mode",
                        new EnumConverter<>(AnimationMode.class),
                        DEFAULT_ANIMATION_MODE) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.animationMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<AnimationMode> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<AnimationMode>) n.animationModeProperty();
                    }
                };

        private static final CssMetaData<RXBarSpinner, Number> BAR_COUNT =
                new CssMetaData<>("-rx-bar-count",
                        SizeConverter.getInstance(),
                        DEFAULT_BAR_COUNT) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.barCount.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<Number>) n.barCountProperty();
                    }
                };

        private static final CssMetaData<RXBarSpinner, Number> BAR_WIDTH =
                new CssMetaData<>("-rx-bar-width",
                        SizeConverter.getInstance(),
                        DEFAULT_BAR_WIDTH) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.barWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<Number>) n.barWidthProperty();
                    }
                };

        private static final CssMetaData<RXBarSpinner, Number> BAR_HEIGHT =
                new CssMetaData<>("-rx-bar-height",
                        SizeConverter.getInstance(),
                        DEFAULT_BAR_HEIGHT) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.barHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<Number>) n.barHeightProperty();
                    }
                };

        private static final CssMetaData<RXBarSpinner, Number> BAR_GAP =
                new CssMetaData<>("-fx-bar-gap",
                        SizeConverter.getInstance(),
                        DEFAULT_BAR_GAP) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.barGap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<Number>) n.barGapProperty();
                    }
                };

        private static final CssMetaData<RXBarSpinner, Duration> CYCLE_DURATION =
                new CssMetaData<>("-rx-cycle-duration",
                        DurationConverter.getInstance(),
                        DEFAULT_CYCLE_DURATION) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.cycleDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<Duration>) n.cycleDurationProperty();
                    }
                };

        private static final CssMetaData<RXBarSpinner, Number> MIN_BAR_HEIGHT_RATIO =
                new CssMetaData<>("-rx-min-bar-height-ratio",
                        SizeConverter.getInstance(),
                        DEFAULT_MIN_BAR_HEIGHT_RATIO) {
                    @Override
                    public boolean isSettable(RXBarSpinner n) {
                        return !n.minBarHeightRatio.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBarSpinner n) {
                        return (StyleableProperty<Number>) n.minBarHeightRatioProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables,
                    ANIMATION_MODE,
                    BAR_COUNT,
                    BAR_WIDTH,
                    BAR_HEIGHT,
                    BAR_GAP,
                    CYCLE_DURATION,
                    MIN_BAR_HEIGHT_RATIO);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata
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
