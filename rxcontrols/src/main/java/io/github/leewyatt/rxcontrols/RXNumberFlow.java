package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.number.FormattedNumber;
import io.github.leewyatt.rxcontrols.skins.RXNumberFlowSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.FontCssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.PaintConverter;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.Font;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows a number and rolls its digits to the new ones when the number changes. Digits
 * that stay the same do not move, new places and symbols fade in, and the control grows
 * and shrinks smoothly with the text, so its neighbors glide along.
 *
 * <pre>{@code
 * RXNumberFlow visitors = new RXNumberFlow(1024);
 * visitors.setValue(1025);
 *
 * // Follows a model; any numeric property will do
 * RXNumberFlow price = new RXNumberFlow();
 * price.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
 * price.valueProperty().bind(product.priceProperty());
 * }</pre>
 *
 * <p><b>Direction.</b> The digits roll up when the number without its sign grows and
 * down when it shrinks. A loss that goes from -5% to -2% therefore counts down from 5 to
 * 2, although the value rises.</p>
 *
 * <p><b>Clocks.</b> For one part of a time, set {@link #wrapAtProperty() wrapAt}: with
 * 60, the change from 00 to 59 is one step down.</p>
 *
 * <p><b>Updates during an animation.</b> The digits turn to the newest number from where
 * they are; nothing is queued. {@link #getValue()} and {@link #getText()} always tell the
 * newest number, never one that is only passed on the way. While the control is not
 * showing on a window, changes apply at once.</p>
 *
 * <p>All digits are equally wide, also in a font with narrower ones, so a changing number
 * keeps its place. The control does not get narrower than its number, as a part of one
 * reads as another number: leave the column of a table wide enough. The number is one text
 * for assistive technology.</p>
 *
 * <p><b>CSS.</b> The style class is {@code rx-number-flow}. {@code -fx-font},
 * {@code -fx-text-fill} and {@code -fx-alignment} work as for a label.</p>
 */
public class RXNumberFlow extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-number-flow";
    private static final Pos DEFAULT_ALIGNMENT = Pos.CENTER_LEFT;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(900.0);

    // ==================== Constructors ====================

    /**
     * Creates a control that shows nothing until it gets a value.
     */
    public RXNumberFlow() {
        this(null);
    }

    /**
     * Creates a control that shows a number.
     *
     * @param value the number, or {@code null} for none
     */
    @SuppressWarnings("unchecked")
    public RXNumberFlow(Number value) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.TEXT);
        // A null origin keeps the default below any stylesheet, as in Label.
        ((StyleableProperty<Boolean>) focusTraversableProperty()).applyStyle(null, Boolean.FALSE);
        setValue(value);
    }

    // ==================== Value ====================

    private final ObjectProperty<Number> value = new SimpleObjectProperty<>(this, "value") {
        @Override
        protected void invalidated() {
            updateText();
        }
    };

    /**
     * The number to show, of any type. {@code null} shows nothing. Use a
     * {@link java.math.BigDecimal} when more digits matter than a {@code double} holds.
     *
     * @return the value property
     */
    public final ObjectProperty<Number> valueProperty() {
        return value;
    }

    /**
     * Returns the number to show.
     *
     * @return the number, or {@code null} for none
     */
    public final Number getValue() {
        return value.get();
    }

    /**
     * Sets the number to show.
     *
     * @param value the number, or {@code null} for none
     */
    public final void setValue(Number value) {
        this.value.set(value);
    }

    // ==================== Number Format ====================

    private final ObjectProperty<NumberFormat> numberFormat =
            new SimpleObjectProperty<>(this, "numberFormat", NumberFormat.getInstance()) {
                @Override
                protected void invalidated() {
                    updateText();
                }
            };

    /**
     * The format of the number, such as a currency, percent or compact format or a
     * {@link java.text.DecimalFormat} with a pattern. The default is the number format of
     * the default locale. {@code null} writes all decimals, with a point and no grouping.
     * A format class of your own has to override {@code formatToCharacterIterator} and mark
     * the integer and fraction digits; otherwise the text fades over as a whole.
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

    // ==================== Text ====================

    private final ReadOnlyStringWrapper text = new ReadOnlyStringWrapper(this, "text", "");

    /**
     * The value as text, in the {@link #numberFormatProperty() number format}. It changes
     * together with the value and does not follow the animation.
     *
     * @return the read-only text property
     */
    public final ReadOnlyStringProperty textProperty() {
        return text.getReadOnlyProperty();
    }

    /**
     * Returns the value as text.
     *
     * @return the text, empty without a value
     */
    public final String getText() {
        return text.get();
    }

    private void updateText() {
        String before = text.get();
        text.set(FormattedNumber.of(getValue(), getNumberFormat()).text());
        if (!before.equals(text.get())) {
            notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
        }
    }

    // ==================== Wrap At ====================

    private final IntegerProperty wrapAt = new SimpleIntegerProperty(this, "wrapAt");

    /**
     * The number that is followed by zero again, such as 60 for minutes and seconds or 24
     * for hours. The digits then roll the shorter way round, so 00 to 59 is one step down
     * and 59 to 00 one step up, and the first place skips the digits it never shows. The
     * default 0, like any value below 2, means the number does not wrap.
     *
     * <p>This does not change the value: keep it below this number yourself.</p>
     *
     * @return the wrap-at property
     */
    public final IntegerProperty wrapAtProperty() {
        return wrapAt;
    }

    /**
     * Returns the number that is followed by zero again.
     *
     * @return the number, or 0 when the number does not wrap
     */
    public final int getWrapAt() {
        return wrapAt.get();
    }

    /**
     * Sets the number that is followed by zero again.
     *
     * @param value the number, or 0 when the number does not wrap
     */
    public final void setWrapAt(int value) {
        wrapAt.set(value);
    }

    // ==================== Font ====================

    private final ObjectProperty<Font> font =
            new StyleableObjectProperty<>(Font.getDefault()) {
                @Override
                public CssMetaData<RXNumberFlow, Font> getCssMetaData() {
                    return StyleableProperties.FONT;
                }

                @Override
                public Object getBean() {
                    return RXNumberFlow.this;
                }

                @Override
                public String getName() {
                    return "font";
                }
            };

    /**
     * The font of the number. {@code null} shows it in the default font. Styleable via
     * {@code -fx-font}.
     *
     * @return the font property
     */
    public final ObjectProperty<Font> fontProperty() {
        return font;
    }

    /**
     * Returns the font of the number.
     *
     * @return the font
     */
    public final Font getFont() {
        return font.get();
    }

    /**
     * Sets the font of the number.
     *
     * @param value the font
     */
    public final void setFont(Font value) {
        font.set(value);
    }

    // ==================== Text Fill ====================

    private final ObjectProperty<Paint> textFill = new StyleableObjectProperty<>(Color.BLACK) {
        @Override
        public CssMetaData<RXNumberFlow, Paint> getCssMetaData() {
            return StyleableProperties.TEXT_FILL;
        }

        @Override
        public Object getBean() {
            return RXNumberFlow.this;
        }

        @Override
        public String getName() {
            return "textFill";
        }
    };

    /**
     * The color of the number. A gradient colors every digit on its own. {@code null} draws
     * nothing. Styleable via {@code -fx-text-fill}.
     *
     * @return the text fill property
     */
    public final ObjectProperty<Paint> textFillProperty() {
        return textFill;
    }

    /**
     * Returns the color of the number.
     *
     * @return the color
     */
    public final Paint getTextFill() {
        return textFill.get();
    }

    /**
     * Sets the color of the number.
     *
     * @param value the color
     */
    public final void setTextFill(Paint value) {
        textFill.set(value);
    }

    // ==================== Alignment ====================

    private final ObjectProperty<Pos> alignment = new StyleableObjectProperty<>(DEFAULT_ALIGNMENT) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<RXNumberFlow, Pos> getCssMetaData() {
            return StyleableProperties.ALIGNMENT;
        }

        @Override
        public Object getBean() {
            return RXNumberFlow.this;
        }

        @Override
        public String getName() {
            return "alignment";
        }
    };

    /**
     * Where the number is placed when the control is larger than it. {@code null} counts
     * as {@link Pos#CENTER_LEFT}, the default. Styleable via {@code -fx-alignment}.
     *
     * @return the alignment property
     */
    public final ObjectProperty<Pos> alignmentProperty() {
        return alignment;
    }

    /**
     * Returns where the number is placed.
     *
     * @return the alignment
     */
    public final Pos getAlignment() {
        return alignment.get();
    }

    /**
     * Sets where the number is placed.
     *
     * @param value the alignment
     */
    public final void setAlignment(Pos value) {
        alignment.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<RXNumberFlow, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXNumberFlow.this;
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
                public CssMetaData<RXNumberFlow, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXNumberFlow.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long it takes until everything has come to rest after a change. The movement
     * slows down early: nine tenths of the way take four tenths of this time. {@code null}
     * and durations that are not positive and finite show the number at once. The default
     * is 900 ms. A number that changes several times a second is easier to read with a
     * shorter one. Styleable via {@code -rx-animation-duration}.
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
        if (attribute == AccessibleAttribute.TEXT) {
            String accessibleText = getAccessibleText();
            return accessibleText == null || accessibleText.isEmpty() ? getText() : accessibleText;
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    // ==================== Skin ====================

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXNumberFlowSkin(this);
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

        private static final FontCssMetaData<RXNumberFlow> FONT =
                new FontCssMetaData<>("-fx-font", Font.getDefault()) {
                    @Override
                    public boolean isSettable(RXNumberFlow node) {
                        return !node.font.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Font> getStyleableProperty(RXNumberFlow node) {
                        return (StyleableProperty<Font>) node.fontProperty();
                    }
                };

        private static final CssMetaData<RXNumberFlow, Paint> TEXT_FILL =
                new CssMetaData<>("-fx-text-fill", PaintConverter.getInstance(), Color.BLACK) {
                    @Override
                    public boolean isSettable(RXNumberFlow node) {
                        return !node.textFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXNumberFlow node) {
                        return (StyleableProperty<Paint>) node.textFillProperty();
                    }
                };

        private static final CssMetaData<RXNumberFlow, Pos> ALIGNMENT =
                new CssMetaData<>("-fx-alignment", new EnumConverter<>(Pos.class), DEFAULT_ALIGNMENT) {
                    @Override
                    public boolean isSettable(RXNumberFlow node) {
                        return !node.alignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Pos> getStyleableProperty(RXNumberFlow node) {
                        return (StyleableProperty<Pos>) node.alignmentProperty();
                    }
                };

        private static final CssMetaData<RXNumberFlow, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXNumberFlow node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXNumberFlow node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXNumberFlow, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXNumberFlow node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXNumberFlow node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, FONT, TEXT_FILL, ALIGNMENT, ANIMATED, ANIMATION_DURATION);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }
}
