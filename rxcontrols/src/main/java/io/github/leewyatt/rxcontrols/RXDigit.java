package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXDigitSkin;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.value.WritableValue;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.css.converter.PaintConverter;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A single seven-segment numeric glyph. Renders one digit (0–9) as seven
 * beveled segments filled with {@link #litFillProperty() litFill}. Unlit segments
 * are hidden unless {@link #unlitFillProperty() unlitFill} is set, which gives the
 * classic LED/LCD readout look. The control is purely decorative — the displayed value
 * is driven by application code (for example a clock that calls
 * {@link #setDigit(int)} every second).
 *
 * <p>Compose several instances in an {@code HBox} for multi-digit displays;
 * separators such as a colon or decimal point are the caller's responsibility.
 *
 * <p><b>Sizing.</b> The glyph has an intrinsic {@code 1 : 2} (width : height)
 * aspect ratio with a default preferred size of {@code 50 x 100}. By default the
 * constructor locks {@code min = max = pref} via {@link Region#USE_PREF_SIZE},
 * so the control is neither compressed nor stretched by its parent and follows
 * {@link #setPrefSize(double, double) setPrefSize}. The skin always draws the
 * glyph contain-fit and centered within the content box, so it never distorts —
 * even if the caller opts out of the lock (for example {@code setMinSize(0, 0)}
 * to allow compression or {@code setMaxSize(MAX_VALUE, MAX_VALUE)} to allow
 * stretching).
 */
public class RXDigit extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-digit";

    /**
     * Default displayed digit.
     */
    private static final int DEFAULT_DIGIT = 0;

    /**
     * Default fill for lit segments.
     */
    private static final Paint DEFAULT_LIT_FILL = Color.BLACK;

    // ==================== Constructors ====================

    /**
     * Creates a digit showing {@code 0}.
     */
    public RXDigit() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // Display-only control: initialize focusTraversable to false with a null
        // StyleOrigin so CSS can still override it, mirroring ProgressIndicator.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        // Fixed visual unit: lock min/max to the effective preferred size so the
        // glyph keeps its size (and follows setPrefSize) instead of being
        // compressed or stretched by the parent. USE_PREF_SIZE follows pref at
        // the property layer, avoiding the computeMin* size-cache pitfall. The
        // skin's computeMin*/computeMax* only take over if a caller resets
        // min/max to USE_COMPUTED_SIZE.
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
    }

    /**
     * Creates a digit showing the given value.
     *
     * @param digit the digit to display; values outside {@code [0, 9]} are
     *              clamped when rendered
     */
    public RXDigit(int digit) {
        this();
        setDigit(digit);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXDigitSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The digit takes no input, so it is not focus traversable.</p>
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Digit ====================

    private final IntegerProperty digit = new SimpleIntegerProperty(this, "digit", DEFAULT_DIGIT);

    /**
     * The displayed digit. The value is stored verbatim; values outside
     * {@code [0, 9]} are clamped to the nearest valid digit only when the skin
     * renders, so {@code getDigit()} returns exactly what was set.
     *
     * @return the digit property
     */
    public final IntegerProperty digitProperty() {
        return digit;
    }

    /**
     * Returns the digit.
     *
     * @return the digit
     */
    public final int getDigit() {
        return digit.get();
    }

    /**
     * Sets the digit.
     *
     * @param value the digit
     */
    public final void setDigit(int value) {
        digit.set(value);
    }

    // ==================== Lit Fill ====================

    private final ObjectProperty<Paint> litFill =
            new SimpleStyleableObjectProperty<>(StyleableProperties.LIT_FILL, this, "litFill", DEFAULT_LIT_FILL);

    /**
     * Fill applied to lit segments. Initial value is black;
     * setting {@code null} renders the lit segments with no fill (transparent)
     * per the JavaFX {@code Shape.setFill} convention.
     *
     * @return the lit-fill property
     */
    public final ObjectProperty<Paint> litFillProperty() {
        return litFill;
    }

    /**
     * Returns the lit fill.
     *
     * @return the lit fill
     */
    public final Paint getLitFill() {
        return litFill.get();
    }

    /**
     * Sets the lit fill.
     *
     * @param value the lit fill
     */
    public final void setLitFill(Paint value) {
        litFill.set(value);
    }

    // ==================== Unlit Fill ====================

    private final ObjectProperty<Paint> unlitFill =
            new SimpleStyleableObjectProperty<>(StyleableProperties.UNLIT_FILL, this, "unlitFill");

    /**
     * Fill applied to unlit segments. Defaults to {@code null}, so unlit segments are
     * not drawn (the JavaFX {@code Shape.setFill} convention). Unlit fill does not
     * follow {@link #litFillProperty() litFill}; for the LED/LCD look set the two as
     * a pair, the unlit one a weak tone of the lit one (for example the lit color
     * with low alpha).
     *
     * @return the unlit-fill property
     */
    public final ObjectProperty<Paint> unlitFillProperty() {
        return unlitFill;
    }

    /**
     * Returns the unlit fill.
     *
     * @return the unlit fill
     */
    public final Paint getUnlitFill() {
        return unlitFill.get();
    }

    /**
     * Sets the unlit fill.
     *
     * @param value the unlit fill
     */
    public final void setUnlitFill(Paint value) {
        unlitFill.set(value);
    }

    // ==================== CSS Metadata ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXDigit, Paint> LIT_FILL =
                new CssMetaData<>("-rx-lit-fill", PaintConverter.getInstance(), DEFAULT_LIT_FILL) {
                    @Override
                    public boolean isSettable(RXDigit n) {
                        return !n.litFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXDigit n) {
                        return (StyleableProperty<Paint>) n.litFillProperty();
                    }
                };

        private static final CssMetaData<RXDigit, Paint> UNLIT_FILL =
                new CssMetaData<>("-rx-unlit-fill", PaintConverter.getInstance()) {
                    @Override
                    public boolean isSettable(RXDigit n) {
                        return !n.unlitFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXDigit n) {
                        return (StyleableProperty<Paint>) n.unlitFillProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, LIT_FILL, UNLIT_FILL);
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
