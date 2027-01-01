package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.NumberSpinnerAccess;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.number.Decimals;
import io.github.leewyatt.rxcontrols.internal.number.FormattedNumber;
import io.github.leewyatt.rxcontrols.internal.number.Stepping;
import io.github.leewyatt.rxcontrols.skins.RXNumberSpinnerSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A number with a button to raise it and one to lower it. The digits roll to the new
 * number, as in {@link RXNumberFlow}. A click on the number edits it as text.
 *
 * <pre>{@code
 * RXNumberSpinner guests = new RXNumberSpinner(1, 10, 2);
 * guests.setNumberFormat(NumberFormat.getIntegerInstance());
 * guests.valueProperty().addListener((observable, before, now) ->
 *         updatePrice(now.intValue()));
 *
 * RXNumberSpinner weight = new RXNumberSpinner(0, 20, 1.5);
 * weight.setStep(0.25);
 * weight.setNumberFormat(new DecimalFormat("0.00 kg"));
 * }</pre>
 *
 * <p><b>Value.</b> Any type of number can be set; the control itself writes a
 * {@link BigDecimal}, so that ten steps of 0.1 add up to exactly 1. Read the value with
 * {@link Number#intValue()} or {@link Number#doubleValue()}. The property can be bound in
 * both directions to an {@code IntegerProperty}, a {@code DoubleProperty} or another
 * numeric property that takes any number. The two stay equal only while both can hold the
 * number: with an {@code IntegerProperty}, use whole steps and a format without decimals,
 * and set it to numbers within the limits only.</p>
 *
 * <p><b>Steps.</b> A step is added to the current value and stops at {@link #minProperty()
 * min} and {@link #maxProperty() max}. With a step of 5 and a maximum of 14, a value of 11
 * goes up to 14, and down from there to 9: a value that has reached a limit does not
 * return to the numbers it came from.</p>
 *
 * <p><b>Holding a button</b> repeats the step, faster the longer it is held, until the
 * button is released, the pointer leaves it or the value has reached the limit. Every
 * step changes the value, so do expensive work with a delay.</p>
 *
 * <p><b>Editing.</b> What is typed becomes the value on Enter, when the focus moves on,
 * with the next step or by {@link #commitValue()}, as one change. Escape restores the
 * value, as does text that is empty or no number. A number out of range is set to the
 * nearer limit. If the value changes while someone is typing, the field shows the new
 * value.</p>
 *
 * <p><b>Keyboard.</b> Up and Down take one step; with Shift, and with Page Up and Page
 * Down, ten steps. Home and End move the caret, or go to the limits when the control is
 * not {@link #editableProperty() editable}.</p>
 *
 * <p><b>CSS.</b> The style class is {@code rx-number-spinner}. Inside are
 * {@code .rx-number-flow}, the text field {@code .editor}, and
 * {@code .increment-button} and {@code .decrement-button}, each with an {@code .icon}.
 * There is a pseudo-class for every {@link ButtonLayout}, such as
 * {@code :split-horizontal}.</p>
 */
public class RXNumberSpinner extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-number-spinner";
    private static final ButtonLayout DEFAULT_BUTTON_LAYOUT = ButtonLayout.SPLIT_HORIZONTAL;
    private static final Duration DEFAULT_INITIAL_DELAY = Duration.millis(400.0);
    private static final Duration DEFAULT_REPEAT_DELAY = Duration.millis(120.0);
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(400.0);

    private static final PseudoClass SPLIT_HORIZONTAL = PseudoClass.getPseudoClass("split-horizontal");
    private static final PseudoClass SPLIT_VERTICAL = PseudoClass.getPseudoClass("split-vertical");
    private static final PseudoClass END_HORIZONTAL = PseudoClass.getPseudoClass("end-horizontal");
    private static final PseudoClass END_VERTICAL = PseudoClass.getPseudoClass("end-vertical");
    private static final PseudoClass START_HORIZONTAL = PseudoClass.getPseudoClass("start-horizontal");
    private static final PseudoClass START_VERTICAL = PseudoClass.getPseudoClass("start-vertical");

    /**
     * Where the buttons are. Start is on the left, and on the right in a right-to-left
     * scene. Side by side, the button that lowers the number comes first; one above the
     * other, the button that raises it is on top.
     */
    public enum ButtonLayout {
        /**
         * One button before the number and one after it.
         */
        SPLIT_HORIZONTAL,
        /**
         * One button above the number and one below it.
         */
        SPLIT_VERTICAL,
        /**
         * Both buttons side by side after the number.
         */
        END_HORIZONTAL,
        /**
         * Both buttons after the number, one above the other, for the least room.
         */
        END_VERTICAL,
        /**
         * Both buttons side by side before the number.
         */
        START_HORIZONTAL,
        /**
         * Both buttons before the number, one above the other.
         */
        START_VERTICAL
    }

    static {
        NumberSpinnerAccess.setCommitActionWriter((spinner, action) -> spinner.commitAction = action);
    }

    // ==================== Constructors ====================

    /**
     * Creates a spinner that shows 0 and has no limits.
     */
    public RXNumberSpinner() {
        this(null, null, 0);
    }

    /**
     * Creates a spinner.
     *
     * @param min   the smallest number, or {@code null} for no limit
     * @param max   the largest number, or {@code null} for no limit
     * @param value the number to show first
     */
    @SuppressWarnings("unchecked")
    public RXNumberSpinner(Number min, Number max, Number value) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.SPINNER);
        // The text field inside takes the focus. A null origin keeps the default below any
        // stylesheet, as in Label.
        ((StyleableProperty<Boolean>) focusTraversableProperty()).applyStyle(null, Boolean.FALSE);
        updateButtonLayoutPseudoClass();
        setMin(min);
        setMax(max);
        setValue(value);
    }

    // ==================== Value ====================

    private final ObjectProperty<Number> value = new SimpleObjectProperty<>(this, "value") {
        @Override
        protected void invalidated() {
            clampValue();
            notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
            notifyAccessibleAttributeChanged(AccessibleAttribute.VALUE);
        }
    };

    /**
     * The number. One outside the limits is set to the nearer limit, except by a binding.
     * {@code null} shows nothing, and the next step starts from 0; the user cannot clear
     * the number. The default is 0.
     *
     * @return the value property
     */
    public final ObjectProperty<Number> valueProperty() {
        return value;
    }

    /**
     * Returns the number.
     *
     * @return the number, or {@code null} for none
     */
    public final Number getValue() {
        return value.get();
    }

    /**
     * Sets the number. Does nothing while the value is bound, as in {@code Slider}.
     *
     * @param value the number, or {@code null} for none
     */
    public final void setValue(Number value) {
        if (!this.value.isBound()) {
            this.value.set(value);
        }
    }

    private void clampValue() {
        if (value.isBound()) {
            return;
        }
        BigDecimal decimal = Decimals.toDecimal(getValue());
        if (decimal != null) {
            BigDecimal clamped = Stepping.clamp(decimal, getMin(), getMax());
            if (!Stepping.same(clamped, decimal)) {
                value.set(clamped);
            }
        }
    }

    // ==================== Min ====================

    private final ObjectProperty<Number> min = new SimpleObjectProperty<>(this, "min") {
        @Override
        protected void invalidated() {
            if (Stepping.compare(getMin(), getMax()) > 0 && !max.isBound()) {
                setMax(getMin());
            }
            clampValue();
            notifyAccessibleAttributeChanged(AccessibleAttribute.MIN_VALUE);
        }
    };

    /**
     * The smallest number, or {@code null} for no limit, which is the default. A minimum
     * above the maximum raises the maximum, unless that is bound.
     *
     * @return the min property
     */
    public final ObjectProperty<Number> minProperty() {
        return min;
    }

    /**
     * Returns the smallest number.
     *
     * @return the limit, or {@code null} for none
     */
    public final Number getMin() {
        return min.get();
    }

    /**
     * Sets the smallest number.
     *
     * @param value the limit, or {@code null} for none
     */
    public final void setMin(Number value) {
        min.set(value);
    }

    // ==================== Max ====================

    private final ObjectProperty<Number> max = new SimpleObjectProperty<>(this, "max") {
        @Override
        protected void invalidated() {
            if (Stepping.compare(getMin(), getMax()) > 0 && !min.isBound()) {
                setMin(getMax());
            }
            clampValue();
            notifyAccessibleAttributeChanged(AccessibleAttribute.MAX_VALUE);
        }
    };

    /**
     * The largest number, or {@code null} for no limit, which is the default. A maximum
     * below the minimum lowers the minimum, unless that is bound.
     *
     * @return the max property
     */
    public final ObjectProperty<Number> maxProperty() {
        return max;
    }

    /**
     * Returns the largest number.
     *
     * @return the limit, or {@code null} for none
     */
    public final Number getMax() {
        return max.get();
    }

    /**
     * Sets the largest number.
     *
     * @param value the limit, or {@code null} for none
     */
    public final void setMax(Number value) {
        max.set(value);
    }

    // ==================== Step ====================

    private final ObjectProperty<Number> step = new SimpleObjectProperty<>(this, "step", 1);

    /**
     * How much one step changes the number, such as 5 or 0.25. {@code null} and numbers
     * that are not positive count as 1, the default. A typed number need not be a multiple
     * of it.
     *
     * @return the step property
     */
    public final ObjectProperty<Number> stepProperty() {
        return step;
    }

    /**
     * Returns how much one step changes the number.
     *
     * @return the size of a step
     */
    public final Number getStep() {
        return step.get();
    }

    /**
     * Sets how much one step changes the number.
     *
     * @param value the size of a step
     */
    public final void setStep(Number value) {
        step.set(value);
    }

    /**
     * Raises the number by one step.
     */
    public final void increment() {
        increment(1);
    }

    /**
     * Raises the number by several steps, or up to the maximum if that is nearer. Counts
     * from the value, not from what is being typed.
     *
     * @param steps the number of steps
     */
    public final void increment(int steps) {
        Number stepped = Stepping.step(getValue(), steps, getStep(), getMin(), getMax());
        // At a limit there is nothing to report.
        if (!Stepping.same(stepped, getValue())) {
            setValue(stepped);
        }
    }

    /**
     * Lowers the number by one step.
     */
    public final void decrement() {
        decrement(1);
    }

    /**
     * Lowers the number by several steps, or down to the minimum if that is nearer. Counts
     * from the value, not from what is being typed.
     *
     * @param steps the number of steps
     */
    public final void decrement(int steps) {
        increment(-steps);
    }

    // ==================== Number Format ====================

    private final ObjectProperty<NumberFormat> numberFormat =
            new SimpleObjectProperty<>(this, "numberFormat", NumberFormat.getInstance());

    /**
     * The format of the number, also for editing it. Put a unit or a currency into the
     * format. Set the fraction digits to match the {@link #stepProperty() step}: the
     * default, the number format of the default locale, shows three. A typed number is
     * rounded to them; one that is set is not. For whole numbers, use
     * {@link NumberFormat#getIntegerInstance()}, which reads no decimals: typing some
     * restores the value. An exponent can be shown but not typed. {@code null} writes all
     * decimals, with a point and no grouping.
     *
     * <p>A format does not report changes made to it. Set up a format first and then set
     * it here; to change it later, set another one. To shorten its prefix or suffix, create
     * the format anew: a copy of a {@link java.text.DecimalFormat} that has written a
     * negative amount can fail with a shorter one.</p>
     *
     * @return the number format property
     */
    public final ObjectProperty<NumberFormat> numberFormatProperty() {
        return numberFormat;
    }

    /**
     * Returns the format of the number.
     *
     * @return the format, or {@code null} for plain decimals
     */
    public final NumberFormat getNumberFormat() {
        return numberFormat.get();
    }

    /**
     * Sets the format of the number.
     *
     * @param value the format, or {@code null} for plain decimals
     */
    public final void setNumberFormat(NumberFormat value) {
        numberFormat.set(value);
    }

    // ==================== Editable ====================

    private final BooleanProperty editable = new SimpleBooleanProperty(this, "editable", true);

    /**
     * Whether the number can be typed. The buttons and the keyboard steps work either way.
     * Turning it off drops text that is being typed. The default is {@code true}.
     *
     * @return the editable property
     */
    public final BooleanProperty editableProperty() {
        return editable;
    }

    /**
     * Returns whether the number can be typed.
     *
     * @return {@code true} if it can be typed
     */
    public final boolean isEditable() {
        return editable.get();
    }

    /**
     * Sets whether the number can be typed.
     *
     * @param value {@code true} to allow typing
     */
    public final void setEditable(boolean value) {
        editable.set(value);
    }

    // ==================== Commit ====================

    // What the skin installs: it has the text field.
    private Runnable commitAction;

    /**
     * Makes what is being typed the value, as Enter does. Call it before reading the value
     * while the focus may still be in the field, for example when a shortcut saves a form.
     */
    public final void commitValue() {
        if (commitAction != null) {
            commitAction.run();
        }
    }

    // ==================== Button Layout ====================

    private final ObjectProperty<ButtonLayout> buttonLayout =
            new StyleableObjectProperty<>(DEFAULT_BUTTON_LAYOUT) {
                @Override
                protected void invalidated() {
                    updateButtonLayoutPseudoClass();
                    requestLayout();
                }

                @Override
                public CssMetaData<RXNumberSpinner, ButtonLayout> getCssMetaData() {
                    return StyleableProperties.BUTTON_LAYOUT;
                }

                @Override
                public Object getBean() {
                    return RXNumberSpinner.this;
                }

                @Override
                public String getName() {
                    return "buttonLayout";
                }
            };

    /**
     * Where the buttons are. {@code null} counts as {@link ButtonLayout#SPLIT_HORIZONTAL},
     * the default. Styleable via {@code -rx-button-layout}, for example
     * {@code end-vertical}.
     *
     * @return the button layout property
     */
    public final ObjectProperty<ButtonLayout> buttonLayoutProperty() {
        return buttonLayout;
    }

    /**
     * Returns where the buttons are.
     *
     * @return the button layout
     */
    public final ButtonLayout getButtonLayout() {
        return buttonLayout.get();
    }

    /**
     * Sets where the buttons are.
     *
     * @param value the button layout
     */
    public final void setButtonLayout(ButtonLayout value) {
        buttonLayout.set(value);
    }

    private void updateButtonLayoutPseudoClass() {
        ButtonLayout layout = getButtonLayout() == null ? DEFAULT_BUTTON_LAYOUT : getButtonLayout();
        pseudoClassStateChanged(SPLIT_HORIZONTAL, layout == ButtonLayout.SPLIT_HORIZONTAL);
        pseudoClassStateChanged(SPLIT_VERTICAL, layout == ButtonLayout.SPLIT_VERTICAL);
        pseudoClassStateChanged(END_HORIZONTAL, layout == ButtonLayout.END_HORIZONTAL);
        pseudoClassStateChanged(END_VERTICAL, layout == ButtonLayout.END_VERTICAL);
        pseudoClassStateChanged(START_HORIZONTAL, layout == ButtonLayout.START_HORIZONTAL);
        pseudoClassStateChanged(START_VERTICAL, layout == ButtonLayout.START_VERTICAL);
    }

    // ==================== Initial Delay ====================

    private final ObjectProperty<Duration> initialDelay =
            new StyleableObjectProperty<>(DEFAULT_INITIAL_DELAY) {
                @Override
                public CssMetaData<RXNumberSpinner, Duration> getCssMetaData() {
                    return StyleableProperties.INITIAL_DELAY;
                }

                @Override
                public Object getBean() {
                    return RXNumberSpinner.this;
                }

                @Override
                public String getName() {
                    return "initialDelay";
                }
            };

    /**
     * How long a button is held before the step repeats. The default is 400 ms. Choose a
     * longer time for people who need longer to release a button. {@code null} and
     * durations that are not finite never repeat. Styleable via {@code -fx-initial-delay}.
     *
     * @return the initial delay property
     */
    public final ObjectProperty<Duration> initialDelayProperty() {
        return initialDelay;
    }

    /**
     * Returns how long a button is held before the step repeats.
     *
     * @return the delay
     */
    public final Duration getInitialDelay() {
        return initialDelay.get();
    }

    /**
     * Sets how long a button is held before the step repeats.
     *
     * @param value the delay
     */
    public final void setInitialDelay(Duration value) {
        initialDelay.set(value);
    }

    // ==================== Repeat Delay ====================

    private final ObjectProperty<Duration> repeatDelay =
            new StyleableObjectProperty<>(DEFAULT_REPEAT_DELAY) {
                @Override
                public CssMetaData<RXNumberSpinner, Duration> getCssMetaData() {
                    return StyleableProperties.REPEAT_DELAY;
                }

                @Override
                public Object getBean() {
                    return RXNumberSpinner.this;
                }

                @Override
                public String getName() {
                    return "repeatDelay";
                }
            };

    /**
     * The time between the first repeated steps while a button is held. It shrinks to a
     * third of this over the next one and a half seconds. The default is 120 ms.
     * {@code null} and durations that are not positive and finite turn repeating off.
     * Styleable via {@code -fx-repeat-delay}.
     *
     * @return the repeat delay property
     */
    public final ObjectProperty<Duration> repeatDelayProperty() {
        return repeatDelay;
    }

    /**
     * Returns the time between the first repeated steps.
     *
     * @return the delay
     */
    public final Duration getRepeatDelay() {
        return repeatDelay.get();
    }

    /**
     * Sets the time between the first repeated steps.
     *
     * @param value the delay
     */
    public final void setRepeatDelay(Duration value) {
        repeatDelay.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<RXNumberSpinner, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXNumberSpinner.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether the digits roll when the number changes. Turning it off shows the newest
     * number at once. The default is {@code true}. Styleable via {@code -fx-animated}.
     *
     * <p>In a cell that shows one record after another, turn it off while the number of
     * the next record is set, or the digits roll from one record to the other.</p>
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the digits roll when the number changes.
     *
     * @return {@code true} if changes are animated
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the digits roll when the number changes.
     *
     * @param value {@code true} to animate changes
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<RXNumberSpinner, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXNumberSpinner.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long it takes until the digits have come to rest after a change. A longer time
     * makes the digits lag further behind while a button is held. {@code null} and
     * durations that are not positive and finite show the number at once. The default is
     * 400 ms. Styleable via {@code -rx-animation-duration}.
     *
     * @return the animation duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns how long an animation takes.
     *
     * @return the duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets how long an animation takes.
     *
     * @param value the duration
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Accessibility ====================

    /** {@inheritDoc} */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case TEXT -> {
                String accessibleText = getAccessibleText();
                String text = FormattedNumber.of(getValue(), getNumberFormat()).text();
                yield accessibleText == null || accessibleText.isEmpty() ? text : accessibleText + " " + text;
            }
            case VALUE -> doubleOrNull(getValue());
            case MIN_VALUE -> doubleOrNull(getMin());
            case MAX_VALUE -> doubleOrNull(getMax());
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    private static Double doubleOrNull(Number number) {
        return number == null ? null : number.doubleValue();
    }

    /** {@inheritDoc} */
    @Override
    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        switch (action) {
            case INCREMENT -> increment();
            case DECREMENT -> decrement();
            default -> super.executeAccessibleAction(action, parameters);
        }
    }

    // ==================== Skin ====================

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXNumberSpinnerSkin(this);
    }

    /**
     * Returns {@code false}: the text field inside takes the focus.
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== CSS ====================

    /** {@inheritDoc} */
    @Override
    protected List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }

    /**
     * Returns the CSS metadata of this class and its superclasses.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    private static final class StyleableProperties {

        private static final CssMetaData<RXNumberSpinner, ButtonLayout> BUTTON_LAYOUT =
                new CssMetaData<>("-rx-button-layout", new EnumConverter<>(ButtonLayout.class),
                        DEFAULT_BUTTON_LAYOUT) {
                    @Override
                    public boolean isSettable(RXNumberSpinner node) {
                        return !node.buttonLayout.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<ButtonLayout> getStyleableProperty(RXNumberSpinner node) {
                        return (StyleableProperty<ButtonLayout>) node.buttonLayoutProperty();
                    }
                };

        private static final CssMetaData<RXNumberSpinner, Duration> INITIAL_DELAY =
                new CssMetaData<>("-fx-initial-delay", DurationConverter.getInstance(),
                        DEFAULT_INITIAL_DELAY) {
                    @Override
                    public boolean isSettable(RXNumberSpinner node) {
                        return !node.initialDelay.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXNumberSpinner node) {
                        return (StyleableProperty<Duration>) node.initialDelayProperty();
                    }
                };

        private static final CssMetaData<RXNumberSpinner, Duration> REPEAT_DELAY =
                new CssMetaData<>("-fx-repeat-delay", DurationConverter.getInstance(),
                        DEFAULT_REPEAT_DELAY) {
                    @Override
                    public boolean isSettable(RXNumberSpinner node) {
                        return !node.repeatDelay.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXNumberSpinner node) {
                        return (StyleableProperty<Duration>) node.repeatDelayProperty();
                    }
                };

        private static final CssMetaData<RXNumberSpinner, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(),
                        DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXNumberSpinner node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXNumberSpinner node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXNumberSpinner, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXNumberSpinner node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXNumberSpinner node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, BUTTON_LAYOUT, INITIAL_DELAY, REPEAT_DELAY,
                    ANIMATED, ANIMATION_DURATION);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }
}
