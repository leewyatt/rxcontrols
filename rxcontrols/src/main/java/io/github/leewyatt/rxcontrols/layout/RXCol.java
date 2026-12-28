package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.utils.RXMath;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableIntegerProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.SizeConverter;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Column wrapper used by {@link RXRow}.
 *
 * <p>Despite the {@code Col} name, this is a grid <em>cell</em> laid out
 * horizontally within its {@code RXRow}, following the web {@code Row}/{@code Col}
 * grid convention. It is not a vertical stacking
 * box; for that, use {@link RXBox} in vertical orientation. As a
 * {@link StackPane} it lays its own children on top of each other and occupies a
 * {@link #spanProperty() span} of the row's columns. The row's
 * {@link RXRow#hgapProperty() hgap} lies between columns, never inside one, so a
 * column's bounds, background and mouse area cover only its own slot.</p>
 *
 * <p>The base {@link #spanProperty() span} and {@link #offsetProperty() offset}
 * are used until a responsive {@link RXColSpec} for the active row breakpoint
 * overrides them. Responsive specs are mobile-first: a spec stays active for
 * larger breakpoints until another spec overrides the same field. Use
 * {@link RXColSpec#of(int, int)} with {@code offset=0} when a larger
 * breakpoint should clear an inherited offset.</p>
 *
 * <p>{@link #orderProperty() order} changes visual layout order only; it does
 * not change the parent row's child list order or the default focus traversal
 * order.</p>
 *
 * <p>{@link #hiddenProperty() hidden} is managed by {@link RXRow} on
 * this wrapper. Do not bind this column's {@code visible} or {@code managed}
 * properties for responsive visibility; put business visibility on content
 * inside the column or on an outer wrapper instead.</p>
 *
 * <p>When the parent row is {@link RXRow#animatedProperty() animated}, the row
 * temporarily drives this column's {@code translateX} / {@code translateY}, and its
 * {@code opacity} while it fades in or out. A static translate or opacity set on the
 * column is kept: each animation ends at the value the column had before it. A channel
 * already bound when an animation starts makes the column skip that part of it (see
 * {@link RXRow#animatedProperty()}); binding one while the column animates, or writing
 * it from an animation of your own, is not supported. Put independent effects on the
 * content inside the column instead. While a hidden column fades out,
 * the row also makes it mouse transparent and restores the previous
 * {@code mouseTransparent} value afterwards; a {@code mouseTransparent} bound to
 * {@code false} makes the column hide immediately instead of fading.</p>
 */
public class RXCol extends StackPane {

    private static final String DEFAULT_STYLE_CLASS = "rx-col";

    /**
     * Default base span. Rows with fewer columns clamp this value to the row's
     * current column count during measurement and layout.
     */
    public static final int DEFAULT_SPAN = RXBreakpointProfile.GRID_24_XXXL.getColumnCount();

    /**
     * Default left offset.
     */
    private static final int DEFAULT_OFFSET = 0;

    /**
     * Default visual order.
     */
    public static final int DEFAULT_ORDER = 0;

    /**
     * Default hidden state.
     */
    private static final boolean DEFAULT_HIDDEN = false;

    // ==================== Constructors ====================

    /**
     * Creates an empty responsive column.
     */
    public RXCol() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
    }

    /**
     * Creates a responsive column containing the given children.
     *
     * @param children the initial children
     */
    public RXCol(Node... children) {
        this();
        getChildren().addAll(children);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Span ====================

    private final IntegerProperty span = new StyleableIntegerProperty(DEFAULT_SPAN) {
        @Override
        protected void invalidated() {
            requestRowLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.SPAN;
        }

        @Override
        public Object getBean() {
            return RXCol.this;
        }

        @Override
        public String getName() {
            return "span";
        }
    };

    /**
     * Number of columns occupied by this column before responsive overrides.
     * A value of {@code 0} hides the column like {@link #hiddenProperty() hidden}:
     * it takes no slot and is not shown; a negative value is treated as {@code 0}, and
     * a span wider than the columns left after the offset is clamped to them.
     * Breakpoint specs are mobile-first and override this base value only for the
     * fields they define.
     *
     * @return the span property
     */
    public final IntegerProperty spanProperty() {
        return span;
    }

    /**
     * Returns the base span.
     *
     * @return the base span
     */
    public final int getSpan() {
        return span.get();
    }

    /**
     * Sets the base span.
     *
     * @param value the base span
     */
    public final void setSpan(int value) {
        span.set(value);
    }

    // ==================== Offset ====================

    private final IntegerProperty offset = new StyleableIntegerProperty(DEFAULT_OFFSET) {
        @Override
        protected void invalidated() {
            requestRowLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.OFFSET;
        }

        @Override
        public Object getBean() {
            return RXCol.this;
        }

        @Override
        public String getName() {
            return "offset";
        }
    };

    /**
     * Number of empty columns inserted before this column before responsive
     * overrides. A negative value is treated as {@code 0}, and a value above the
     * row's column count is clamped to it.
     *
     * @return the offset property
     */
    public final IntegerProperty offsetProperty() {
        return offset;
    }

    /**
     * Returns the base offset.
     *
     * @return the base offset
     */
    public final int getOffset() {
        return offset.get();
    }

    /**
     * Sets the base offset.
     *
     * @param value the base offset
     */
    public final void setOffset(int value) {
        offset.set(value);
    }

    // ==================== Order ====================

    private final IntegerProperty order = new SimpleIntegerProperty(this, "order", DEFAULT_ORDER) {
        @Override
        protected void invalidated() {
            requestRowLayout();
        }
    };

    /**
     * Visual layout order before responsive overrides. Lower values are laid
     * out first. This does not change child list order, so focus traversal may
     * remain different from visual order.
     *
     * @return the order property
     */
    public final IntegerProperty orderProperty() {
        return order;
    }

    /**
     * Returns the base visual order.
     *
     * @return the base order
     */
    public final int getOrder() {
        return order.get();
    }

    /**
     * Sets the base visual order.
     *
     * @param value the base order
     */
    public final void setOrder(int value) {
        order.set(value);
    }

    // ==================== Hidden ====================

    private final BooleanProperty hidden =
            new SimpleBooleanProperty(this, "hidden", DEFAULT_HIDDEN) {
                @Override
                protected void invalidated() {
                    requestRowLayout();
                }
            };

    /**
     * Responsive hidden state before breakpoint overrides. This property is
     * distinct from {@link #visibleProperty()} and {@link #managedProperty()}.
     * The parent {@link RXRow} applies the effective value to this
     * wrapper while preserving the state it changes.
     *
     * @return the hidden property
     */
    public final BooleanProperty hiddenProperty() {
        return hidden;
    }

    /**
     * Returns the base hidden state.
     *
     * @return whether this column is hidden
     */
    public final boolean isHidden() {
        return hidden.get();
    }

    /**
     * Sets the base hidden state.
     *
     * @param value whether this column is hidden
     */
    public final void setHidden(boolean value) {
        hidden.set(value);
    }

    // ==================== XS ====================

    private final ObjectProperty<RXColSpec> xs = createSpecProperty("xs");

    /**
     * Responsive spec for the {@code xs} breakpoint.
     *
     * @return the xs spec property
     */
    public final ObjectProperty<RXColSpec> xsProperty() {
        return xs;
    }

    /**
     * Returns the {@code xs} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getXs() {
        return xs.get();
    }

    /**
     * Sets the {@code xs} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setXs(RXColSpec value) {
        xs.set(value);
    }

    // ==================== SM ====================

    private final ObjectProperty<RXColSpec> sm = createSpecProperty("sm");

    /**
     * Responsive spec for the {@code sm} breakpoint.
     *
     * @return the sm spec property
     */
    public final ObjectProperty<RXColSpec> smProperty() {
        return sm;
    }

    /**
     * Returns the {@code sm} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getSm() {
        return sm.get();
    }

    /**
     * Sets the {@code sm} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setSm(RXColSpec value) {
        sm.set(value);
    }

    // ==================== MD ====================

    private final ObjectProperty<RXColSpec> md = createSpecProperty("md");

    /**
     * Responsive spec for the {@code md} breakpoint.
     *
     * @return the md spec property
     */
    public final ObjectProperty<RXColSpec> mdProperty() {
        return md;
    }

    /**
     * Returns the {@code md} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getMd() {
        return md.get();
    }

    /**
     * Sets the {@code md} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setMd(RXColSpec value) {
        md.set(value);
    }

    // ==================== LG ====================

    private final ObjectProperty<RXColSpec> lg = createSpecProperty("lg");

    /**
     * Responsive spec for the {@code lg} breakpoint.
     *
     * @return the lg spec property
     */
    public final ObjectProperty<RXColSpec> lgProperty() {
        return lg;
    }

    /**
     * Returns the {@code lg} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getLg() {
        return lg.get();
    }

    /**
     * Sets the {@code lg} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setLg(RXColSpec value) {
        lg.set(value);
    }

    // ==================== XL ====================

    private final ObjectProperty<RXColSpec> xl = createSpecProperty("xl");

    /**
     * Responsive spec for the {@code xl} breakpoint.
     *
     * @return the xl spec property
     */
    public final ObjectProperty<RXColSpec> xlProperty() {
        return xl;
    }

    /**
     * Returns the {@code xl} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getXl() {
        return xl.get();
    }

    /**
     * Sets the {@code xl} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setXl(RXColSpec value) {
        xl.set(value);
    }

    // ==================== XXL ====================

    private final ObjectProperty<RXColSpec> xxl = createSpecProperty("xxl");

    /**
     * Responsive spec for the {@code xxl} breakpoint. It is used when the
     * active row profile uses the {@link RXBreakpoint#XXL} tier.
     *
     * @return the xxl spec property
     */
    public final ObjectProperty<RXColSpec> xxlProperty() {
        return xxl;
    }

    /**
     * Returns the {@code xxl} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getXxl() {
        return xxl.get();
    }

    /**
     * Sets the {@code xxl} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setXxl(RXColSpec value) {
        xxl.set(value);
    }

    // ==================== XXXL ====================

    private final ObjectProperty<RXColSpec> xxxl = createSpecProperty("xxxl");

    /**
     * Responsive spec for the {@code xxxl} breakpoint. It is used when the
     * active row profile uses the {@link RXBreakpoint#XXXL} tier, such as the
     * default {@link RXBreakpointProfile#GRID_24_XXXL} profile.
     *
     * @return the xxxl spec property
     */
    public final ObjectProperty<RXColSpec> xxxlProperty() {
        return xxxl;
    }

    /**
     * Returns the {@code xxxl} breakpoint spec.
     *
     * @return the spec, or {@code null} to inherit
     */
    public final RXColSpec getXxxl() {
        return xxxl.get();
    }

    /**
     * Sets the {@code xxxl} breakpoint spec.
     *
     * @param value the spec, or {@code null} to inherit
     */
    public final void setXxxl(RXColSpec value) {
        xxxl.set(value);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        List<Node> managed = getManagedChildren();
        Pos align = getAlignment();
        HPos alignHpos = align.getHpos();
        VPos alignVpos = align.getVpos();
        Insets insets = getInsets();
        double left = insets.getLeft();
        double right = insets.getRight();
        double top = insets.getTop();
        double bottom = insets.getBottom();
        double contentWidth = Math.max(0.0, getWidth() - left - right);
        double contentHeight = Math.max(0.0, getHeight() - top - bottom);
        double baselineOffset = alignVpos == VPos.BASELINE
                ? areaBaselineOffset(managed, contentWidth, contentHeight) : 0.0;

        for (Node child : managed) {
            Pos childAlignment = StackPane.getAlignment(child);
            HPos hpos = childAlignment == null ? alignHpos : childAlignment.getHpos();
            VPos vpos = childAlignment == null ? alignVpos : childAlignment.getVpos();
            layoutInArea(child, left, top, contentWidth, contentHeight,
                    baselineOffset, StackPane.getMargin(child), true, true, hpos, vpos);
        }
    }

    // StackPane finds the shared baseline with package-private Region helpers; this is the
    // same arithmetic, so a baseline-aligned child is placed below the content top.
    private double areaBaselineOffset(List<Node> managed, double contentWidth, double contentHeight) {
        double minComplement = 0.0;
        for (Node child : managed) {
            double baseline = child.getBaselineOffset();
            if (baseline != BASELINE_OFFSET_SAME_AS_HEIGHT) {
                double height = child.isResizable()
                        ? child.minHeight(-1.0) : child.getLayoutBounds().getHeight();
                minComplement = Math.max(minComplement, height - baseline);
            }
        }
        double offset = 0.0;
        for (Node child : managed) {
            Insets margin = marginOrEmpty(child);
            double marginTop = snapSpaceY(margin.getTop());
            double baseline = child.getBaselineOffset();
            if (baseline == BASELINE_OFFSET_SAME_AS_HEIGHT) {
                double width = child.getContentBias() == Orientation.HORIZONTAL
                        ? Math.max(0.0, contentWidth - margin.getLeft() - margin.getRight()) : -1.0;
                double fill = contentHeight - minComplement - marginTop - snapSpaceY(margin.getBottom());
                double min = child.minHeight(width);
                double height = Math.min(Math.max(fill, min), Math.max(min, child.maxHeight(width)));
                offset = Math.max(offset, marginTop + height);
            } else {
                offset = Math.max(offset, marginTop + baseline);
            }
        }
        return offset;
    }

    // The height children aligned on a shared baseline take: the most any of them reaches
    // above the baseline plus the most any reaches below it, as StackPane measures.
    private double baselineAreaHeight(double contentWidth, boolean minimum) {
        double above = 0.0;
        double below = 0.0;
        for (Node child : getManagedChildren()) {
            Insets margin = marginOrEmpty(child);
            double childWidth = contentWidth == -1.0 ? -1.0
                    : Math.max(0.0, contentWidth - margin.getLeft() - margin.getRight());
            double childHeight = minimum ? snapSizeY(child.minHeight(childWidth))
                    : boundedPrefHeight(child, childWidth);
            double marginTop = snapSpaceY(margin.getTop());
            double baseline = child.getBaselineOffset();
            if (baseline == BASELINE_OFFSET_SAME_AS_HEIGHT) {
                above = Math.max(above, marginTop + childHeight);
            } else {
                above = Math.max(above, marginTop + baseline);
                below = Math.max(below, childHeight - baseline + snapSpaceY(margin.getBottom()));
            }
        }
        return above + below;
    }

    private boolean isBaselineAligned() {
        Pos align = getAlignment();
        return align != null && align.getVpos() == VPos.BASELINE;
    }

    // The measurements subtract the insets (and each child's margin) before asking a
    // child for its size, so a column is measured at the width it lays its content out
    // at; StackPane.computeMinHeight passes the full width through.
    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        Insets insets = getInsets();
        double contentHeight = height == -1.0 ? -1.0
                : Math.max(0.0, height - insets.getTop() - insets.getBottom());
        double maxWidth = 0.0;
        for (Node child : getManagedChildren()) {
            Insets margin = marginOrEmpty(child);
            double childHeight = contentHeight == -1.0 ? -1.0
                    : Math.max(0.0, contentHeight - margin.getTop() - margin.getBottom());
            double childWidth = snapSizeX(child.minWidth(childHeight));
            maxWidth = Math.max(maxWidth, snapSpaceX(margin.getLeft())
                    + childWidth + snapSpaceX(margin.getRight()));
        }
        return insets.getLeft() + snapSizeX(maxWidth) + insets.getRight();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        Insets insets = getInsets();
        double contentWidth = width == -1.0 ? -1.0
                : Math.max(0.0, width - insets.getLeft() - insets.getRight());
        if (isBaselineAligned()) {
            return insets.getTop() + snapSizeY(baselineAreaHeight(contentWidth, true)) + insets.getBottom();
        }
        double maxHeight = 0.0;
        for (Node child : getManagedChildren()) {
            Insets margin = marginOrEmpty(child);
            double childWidth = contentWidth == -1.0 ? -1.0
                    : Math.max(0.0, contentWidth - margin.getLeft() - margin.getRight());
            double childHeight = snapSizeY(child.minHeight(childWidth));
            maxHeight = Math.max(maxHeight, snapSpaceY(margin.getTop())
                    + childHeight + snapSpaceY(margin.getBottom()));
        }
        return insets.getTop() + snapSizeY(maxHeight) + insets.getBottom();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        Insets insets = getInsets();
        double contentHeight = height == -1.0 ? -1.0
                : Math.max(0.0, height - insets.getTop() - insets.getBottom());
        double maxWidth = 0.0;
        for (Node child : getManagedChildren()) {
            Insets margin = marginOrEmpty(child);
            double childHeight = contentHeight == -1.0 ? -1.0
                    : Math.max(0.0, contentHeight - margin.getTop() - margin.getBottom());
            double childWidth = boundedPrefWidth(child, childHeight);
            maxWidth = Math.max(maxWidth, snapSpaceX(margin.getLeft())
                    + childWidth + snapSpaceX(margin.getRight()));
        }
        return insets.getLeft() + snapSizeX(maxWidth) + insets.getRight();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        Insets insets = getInsets();
        double contentWidth = width == -1.0 ? -1.0
                : Math.max(0.0, width - insets.getLeft() - insets.getRight());
        if (isBaselineAligned()) {
            return insets.getTop() + snapSizeY(baselineAreaHeight(contentWidth, false)) + insets.getBottom();
        }
        double maxHeight = 0.0;
        for (Node child : getManagedChildren()) {
            Insets margin = marginOrEmpty(child);
            double childWidth = contentWidth == -1.0 ? -1.0
                    : Math.max(0.0, contentWidth - margin.getLeft() - margin.getRight());
            double childHeight = boundedPrefHeight(child, childWidth);
            maxHeight = Math.max(maxHeight, snapSpaceY(margin.getTop())
                    + childHeight + snapSpaceY(margin.getBottom()));
        }
        return insets.getTop() + snapSizeY(maxHeight) + insets.getBottom();
    }

    RXColSpec getSpec(RXBreakpoint breakpoint) {
        return switch (breakpoint) {
            case XS -> getXs();
            case SM -> getSm();
            case MD -> getMd();
            case LG -> getLg();
            case XL -> getXl();
            case XXL -> getXxl();
            case XXXL -> getXxxl();
        };
    }

    private ObjectProperty<RXColSpec> createSpecProperty(String name) {
        return new SimpleObjectProperty<>(this, name) {
            @Override
            protected void invalidated() {
                requestRowLayout();
            }
        };
    }

    private void requestRowLayout() {
        requestLayout();
        Parent parent = getParent();
        if (parent != null) {
            parent.requestLayout();
        }
    }

    private double boundedPrefWidth(Node child, double height) {
        double prefWidth = child.prefWidth(height);
        if (!child.isResizable()) {
            return snapSizeX(prefWidth);
        }
        return snapSizeX(RXMath.clamp(prefWidth, child.minWidth(height), child.maxWidth(height)));
    }

    private double boundedPrefHeight(Node child, double width) {
        double prefHeight = child.prefHeight(width);
        if (!child.isResizable()) {
            return snapSizeY(prefHeight);
        }
        return snapSizeY(RXMath.clamp(prefHeight, child.minHeight(width), child.maxHeight(width)));
    }

    private static Insets marginOrEmpty(Node child) {
        Insets margin = StackPane.getMargin(child);
        return margin == null ? Insets.EMPTY : margin;
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {
        private static final CssMetaData<RXCol, Number> SPAN =
                new CssMetaData<>("-rx-span", SizeConverter.getInstance(), DEFAULT_SPAN) {
                    @Override
                    public boolean isSettable(RXCol col) {
                        return !col.span.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXCol col) {
                        return (StyleableProperty<Number>) col.spanProperty();
                    }
                };

        private static final CssMetaData<RXCol, Number> OFFSET =
                new CssMetaData<>("-rx-offset", SizeConverter.getInstance(), DEFAULT_OFFSET) {
                    @Override
                    public boolean isSettable(RXCol col) {
                        return !col.offset.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXCol col) {
                        return (StyleableProperty<Number>) col.offsetProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(StackPane.getClassCssMetaData());
            styleables.add(SPAN);
            styleables.add(OFFSET);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata list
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
