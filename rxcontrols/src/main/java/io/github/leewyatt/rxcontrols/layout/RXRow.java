package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.utils.RXMath;

import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableIntegerProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Logger;

/**
 * JavaFX-native responsive row layout driven by the row's own width.
 *
 * <p><b>Despite the name, an {@code RXRow} is not a single horizontal
 * row.</b> It is a column-based responsive grid container (24 columns by the
 * default {@link RXBreakpointProfile#GRID_24_XXXL} profile, 12 by
 * {@link RXBreakpointProfile#GRID_12_XXL}) that automatically wraps its child
 * {@link RXCol} instances onto multiple visual rows whenever their
 * combined spans exceed {@link #columnCountProperty() columnCount}. The {@code Row}
 * naming follows the web grid convention, where a single row element can wrap
 * into many visual rows. Add columns
 * directly to {@link #getChildren()}; there is no separate "add a new row" step.</p>
 *
 * <p>The built-in profiles use the same breakpoints as common web component
 * libraries: {@link RXBreakpointProfile#GRID_24_XXXL} as Ant Design,
 * {@link RXBreakpointProfile#GRID_24_XL} as Element UI and Element Plus, and
 * {@link RXBreakpointProfile#GRID_12_XXL} as Bootstrap 5. Choose one with
 * {@link #breakpointProfileProperty() breakpointProfile}.</p>
 *
 * <p>Children are expected to be {@link RXCol} wrappers. Plain
 * {@link Node} children are accepted as full-width columns for convenience, but
 * only {@code RXCol} supports breakpoint-specific specs.</p>
 *
 * <p><b>{@code RXRow}/{@code RXCol} vs {@link RXBox}:</b> use {@code RXBox} for
 * a simple one-dimensional linear layout (a single horizontal or vertical run of
 * nodes, like {@code HBox}/{@code VBox}). Use {@code RXRow}/{@code RXCol} when
 * you need a breakpoint-driven 12/24-column responsive grid with span, offset,
 * order, hidden and automatic wrapping.</p>
 *
 * <p>The row's minimum width is measured with the profile's narrowest
 * breakpoint so shrink-wrapping parents can still allocate a width that lets
 * the row enter its narrow responsive layout. Wider breakpoint specs still
 * participate in preferred width calculation and in layout once the row is
 * allocated a width in those breakpoint ranges. If an intermediate breakpoint
 * assigns columns that are too narrow for their content minimum widths, that
 * content may still clip in that breakpoint range; adjust the column specs or
 * content minimum sizes to fit.</p>
 *
 * <p>With {@link #animatedProperty() animated} on (off by default), columns glide
 * to their new slots when the row's <em>structure</em> changes: a breakpoint switch
 * that moves a column to another line, start column or span; a change to
 * {@link #columnCountProperty() columnCount}, {@link #justifyProperty() justify},
 * {@link #alignProperty() align} or a column's order; or a column entering or
 * leaving the layout. Entering and re-shown columns fade in where they land, and a
 * column hidden by its spec fades out in place while the others close the gap; one
 * shown again mid fade-out glides back from where it is. Geometry-only
 * changes apply immediately: resizing within a breakpoint, hgap, vgap, padding
 * and content height never start a glide, so dragging a window does not leave
 * columns trailing behind, and a glide already in flight keeps its clock while its
 * target follows the resize. Column widths always change immediately.</p>
 *
 * <p>Minimal example:</p>
 * <pre>{@code
 * RXRow row = new RXRow();
 * row.setHgap(16);
 * row.setVgap(16);
 * for (int i = 0; i < 5; i++) {
 *     RXCol col = new RXCol();
 *     col.setXs(RXColSpec.of(24));   // narrow: 1 column per visual row
 *     col.setMd(RXColSpec.of(12));   // medium: 2 columns per visual row
 *     col.setLg(RXColSpec.of(6));    // wide:   4 columns per visual row
 *     col.getChildren().add(new Label("Card " + i));
 *     row.getChildren().add(col);
 * }
 * }</pre>
 */
public class RXRow extends Pane {

    // ==================== Constants ====================
    private static final String DEFAULT_STYLE_CLASS = "rx-row";

    /**
     * Default column count from the default {@code GRID_24_XXXL} profile.
     */
    private static final int DEFAULT_COLUMN_COUNT = RXBreakpointProfile.GRID_24_XXXL.getColumnCount();

    /**
     * Default horizontal gap between columns.
     */
    private static final double DEFAULT_HGAP = 0.0;

    /**
     * Default vertical gap between wrapped lines.
     */
    private static final double DEFAULT_VGAP = 0.0;

    private static final boolean DEFAULT_ANIMATED = false;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);
    private static final Interpolator DEFAULT_ANIMATION_INTERPOLATOR = Interpolator.EASE_BOTH;

    private static final Logger LOGGER = Logger.getLogger(RXRow.class.getName());

    private final BreakpointSupport breakpointSupport = new BreakpointSupport(this);
    private final Map<Node, SpecWarningKey> coercedSpecWarnings = new IdentityHashMap<>();
    private final Map<RXCol, ResponsiveHiddenState> responsiveHiddenStates = new IdentityHashMap<>();
    private boolean columnsExplicitlySet;
    private boolean updatingColumnsFromProfile;

    // ==================== Animation State ====================

    private final PaneRelayoutAnimator animator = new PaneRelayoutAnimator();
    // Structure of the last layout pass in a scene; null before the first such pass
    // and after the row leaves its scene, so neither of those ever animates.
    private LayoutSignature previousSignature;
    // Columns shown again while fading out on the current pass; they glide back from
    // where they are instead of fading in from nothing.
    private final Set<Node> reclaimedColumns = new HashSet<>();

    private final ListChangeListener<Node> childrenListener = change -> {
        while (change.next()) {
            if (change.wasRemoved()) {
                for (Node removed : change.getRemoved()) {
                    animator.forget(removed);
                    coercedSpecWarnings.remove(removed);
                    if (removed instanceof RXCol col) {
                        releaseResponsiveHidden(col);
                    }
                }
            }
        }
    };

    // ==================== Constructors ====================

    /**
     * Creates an empty responsive row.
     */
    public RXRow() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        widthProperty().addListener(obs -> updateActiveBreakpoint(getWidth()));
        updateActiveBreakpoint(getWidth());
        getChildren().addListener(childrenListener);
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                animator.stopAll();
                previousSignature = null;
            }
        });
    }

    /**
     * Creates a responsive row with the given children.
     *
     * @param children the initial children
     */
    public RXRow(Node... children) {
        this();
        getChildren().addAll(children);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Nested Types ====================

    /**
     * Horizontal distribution of remaining space for each responsive row line.
     *
     * <p>Column offsets are treated as occupied space, equivalent to fixed
     * flexbox margins. Justification distributes only the remaining free space
     * after spans and offsets are accounted for.</p>
     */
    public enum Justify {
        /**
         * Keep remaining space after the last column.
         */
        START,
        /**
         * Split remaining space before and after the line.
         */
        CENTER,
        /**
         * Place remaining space before the first column.
         */
        END,
        /**
         * Distribute remaining space between columns.
         */
        SPACE_BETWEEN,
        /**
         * Distribute remaining space around columns with half-size edge gaps.
         */
        SPACE_AROUND,
        /**
         * Distribute remaining space evenly between columns and both edges.
         */
        SPACE_EVENLY
    }

    /**
     * Vertical alignment of columns within a responsive row line.
     */
    public enum Align {
        /**
         * Align columns to the top of the line.
         */
        TOP,
        /**
         * Center columns vertically within the line.
         */
        CENTER,
        /**
         * Align columns to the bottom of the line.
         */
        BOTTOM,
        /**
         * Resize columns to the full line height.
         */
        STRETCH
    }

    // ==================== Column Count ====================

    private final IntegerProperty columnCount = new StyleableIntegerProperty(DEFAULT_COLUMN_COUNT) {
        @Override
        protected void invalidated() {
            int value = get();
            if (value <= 0) {
                if (!isBound()) {
                    set(DEFAULT_COLUMN_COUNT);
                }
                throw new IllegalArgumentException("columnCount must be greater than zero");
            }
            if (!updatingColumnsFromProfile) {
                columnsExplicitlySet = true;
            }
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.COLUMN_COUNT;
        }

        @Override
        public Object getBean() {
            return RXRow.this;
        }

        @Override
        public String getName() {
            return "columnCount";
        }
    };

    /**
     * Total number of layout columns in the row. Until this property is
     * explicitly set or bound, it follows {@link #breakpointProfileProperty()}
     * when the profile changes.
     *
     * @return the column-count property
     */
    public final IntegerProperty columnCountProperty() {
        return columnCount;
    }

    /**
     * Returns the column count.
     *
     * @return the column count
     */
    public final int getColumnCount() {
        return columnCount.get();
    }

    /**
     * Sets the column count.
     *
     * @param value the column count
     * @throws IllegalArgumentException if {@code value <= 0}
     */
    public final void setColumnCount(int value) {
        columnCount.set(value);
    }

    // ==================== Hgap ====================

    private final DoubleProperty hgap = new StyleableDoubleProperty(DEFAULT_HGAP) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.HGAP;
        }

        @Override
        public Object getBean() {
            return RXRow.this;
        }

        @Override
        public String getName() {
            return "hgap";
        }
    };

    /**
     * Horizontal gap between adjacent columns of a line, like {@link #vgapProperty()}
     * between lines. The outermost columns sit flush with the row's content edges and
     * a column's bounds hold no gap. The gap is snapped to the pixel grid once. A
     * negative or non-finite value is not rejected; it lays out as {@code 0}.
     *
     * @return the hgap property
     */
    public final DoubleProperty hgapProperty() {
        return hgap;
    }

    /**
     * Returns the horizontal gap between columns.
     *
     * @return the hgap
     */
    public final double getHgap() {
        return hgap.get();
    }

    /**
     * Sets the horizontal gap between columns.
     *
     * @param value the hgap
     */
    public final void setHgap(double value) {
        hgap.set(value);
    }

    // ==================== Vgap ====================

    private final DoubleProperty vgap = new StyleableDoubleProperty(DEFAULT_VGAP) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.VGAP;
        }

        @Override
        public Object getBean() {
            return RXRow.this;
        }

        @Override
        public String getName() {
            return "vgap";
        }
    };

    /**
     * Vertical gap between wrapped lines. A negative value is used as is, so the lines
     * overlap; a non-finite value lays out as {@code 0}.
     *
     * @return the vgap property
     */
    public final DoubleProperty vgapProperty() {
        return vgap;
    }

    /**
     * Returns the vertical gap between wrapped lines.
     *
     * @return the vgap
     */
    public final double getVgap() {
        return vgap.get();
    }

    /**
     * Sets the vertical gap between wrapped lines.
     *
     * @param value the vgap
     */
    public final void setVgap(double value) {
        vgap.set(value);
    }

    // ==================== Justify ====================

    private final ObjectProperty<Justify> justify =
            new StyleableObjectProperty<>(Justify.START) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, Justify> getCssMetaData() {
                    return StyleableProperties.JUSTIFY;
                }

                @Override
                public Object getBean() {
                    return RXRow.this;
                }

                @Override
                public String getName() {
                    return "justify";
                }
            };

    /**
     * Horizontal distribution of remaining space for each line. Column offsets
     * participate in the occupied line width, matching flexbox margin semantics;
     * justify does not cancel or redistribute an explicit offset. A {@code null}
     * value is not rejected; it resolves to the default at the use site.
     *
     * @return the justify property
     */
    public final ObjectProperty<Justify> justifyProperty() {
        return justify;
    }

    /**
     * Returns the row justification.
     *
     * @return the justification
     */
    public final Justify getJustify() {
        return justify.get();
    }

    /**
     * Sets the row justification.
     *
     * @param value the justification
     */
    public final void setJustify(Justify value) {
        justify.set(value);
    }

    // ==================== Align ====================

    private final ObjectProperty<Align> align =
            new StyleableObjectProperty<>(Align.TOP) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, Align> getCssMetaData() {
                    return StyleableProperties.ALIGN;
                }

                @Override
                public Object getBean() {
                    return RXRow.this;
                }

                @Override
                public String getName() {
                    return "align";
                }
            };

    /**
     * Vertical alignment of columns inside each wrapped line. A {@code null}
     * value is not rejected; it resolves to the default at the use site.
     *
     * @return the align property
     */
    public final ObjectProperty<Align> alignProperty() {
        return align;
    }

    /**
     * Returns the row alignment.
     *
     * @return the alignment
     */
    public final Align getAlign() {
        return align.get();
    }

    /**
     * Sets the row alignment.
     *
     * @param value the alignment
     */
    public final void setAlign(Align value) {
        align.set(value);
    }

    // ==================== Breakpoint Profile ====================

    private final ObjectProperty<RXBreakpointProfile> breakpointProfile =
            new SimpleObjectProperty<>(this, "breakpointProfile", RXBreakpointProfile.GRID_24_XXXL) {
                @Override
                protected void invalidated() {
                    syncColumnsWithProfile(breakpointProfileOrDefault());
                    updateActiveBreakpoint(getWidth());
                    requestLayout();
                }
            };

    /**
     * Breakpoint profile used to resolve active breakpoint and mobile-first
     * column specs. Changing the profile also updates {@link #columnCountProperty()}
     * while columnCount is still using the profile default. A {@code null} value is
     * not rejected; it resolves to the default at the use site.
     *
     * @return the breakpoint profile property
     */
    public final ObjectProperty<RXBreakpointProfile> breakpointProfileProperty() {
        return breakpointProfile;
    }

    /**
     * Returns the breakpoint profile.
     *
     * @return the breakpoint profile
     */
    public final RXBreakpointProfile getBreakpointProfile() {
        return breakpointProfile.get();
    }

    /**
     * Sets the breakpoint profile.
     *
     * @param value the breakpoint profile
     */
    public final void setBreakpointProfile(RXBreakpointProfile value) {
        breakpointProfile.set(value);
    }

    // ==================== Active Breakpoint ====================

    private final ReadOnlyObjectWrapper<RXBreakpoint> activeBreakpoint =
            new ReadOnlyObjectWrapper<>(this, "activeBreakpoint");

    /**
     * Current breakpoint resolved from the row's outer width.
     *
     * @return the read-only active breakpoint property
     */
    public final ReadOnlyObjectProperty<RXBreakpoint> activeBreakpointProperty() {
        return activeBreakpoint.getReadOnlyProperty();
    }

    /**
     * Returns the current active breakpoint.
     *
     * @return the active breakpoint
     */
    public final RXBreakpoint getActiveBreakpoint() {
        return activeBreakpoint.get();
    }

    private void setActiveBreakpoint(RXBreakpoint value) {
        activeBreakpoint.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        protected void invalidated() {
            if (!get()) {
                animator.stopAll();
            }
        }

        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXRow.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether columns glide to their new slots when the row's structure changes (see
     * the class documentation for what counts as structure). Off by default, unlike the
     * other animated panes: a responsive row usually frames a whole page, where every
     * breakpoint switch would set the page in motion. Enable it per row, or for all rows
     * with {@code .rx-row { -fx-animated: true; }}. Turning it off mid-flight snaps every
     * column to its final state. The first layout and a row outside a scene never
     * animate.
     *
     * <p>While a column animates, the row drives its {@code translateX} /
     * {@code translateY}, and its {@code opacity} while it fades in or out. Values the
     * column had before the animation are kept: a glide ends at the earlier translate, a
     * new column fades in where it lands at its own translate, and a fade returns to the
     * earlier opacity. Writing these from elsewhere while the column animates, by one
     * assignment or a running animation, is not supported: the row may overwrite them,
     * and when the animation settles it puts back the values from before, which a
     * still-running animation may then change again. Keep independent effects on the
     * content inside the column. A column whose {@code translateX} or
     * {@code translateY} is bound does not animate, and one whose {@code opacity} is
     * bound glides without fading. Binding these properties while an animation is in
     * flight is not supported.</p>
     *
     * <p>A column hidden by its spec leaves the layout at once but stays visible while
     * it fades out; for that time it is mouse transparent, and its previous
     * {@code mouseTransparent} value is restored afterwards. It is hidden immediately
     * instead when keyboard focus is inside it, when its {@code translateX},
     * {@code translateY}, {@code opacity}, {@code visible} or {@code managed} is bound,
     * or when its {@code mouseTransparent} is bound to {@code false}. Focus traversal
     * can still reach a fading column until the fade ends.</p>
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether structural layout changes animate.
     *
     * @return whether structural layout changes animate
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether structural layout changes animate.
     *
     * @param value whether structural layout changes animate
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                protected void invalidated() {
                    if (!isAnimationDurationPositive()) {
                        animator.stopAll();
                    }
                }

                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXRow.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * Duration of a structural glide or fade, 200 ms by default. A {@code null},
     * non-positive, unknown or indefinite value is accepted and disables animation,
     * like {@code animated=false}.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the animation duration.
     *
     * @return the animation duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the animation duration.
     *
     * @param value the duration; {@code null} or any non-positive value disables animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Animation Interpolator ====================

    private final ObjectProperty<Interpolator> animationInterpolator =
            new SimpleObjectProperty<>(this, "animationInterpolator", DEFAULT_ANIMATION_INTERPOLATOR);

    /**
     * Interpolator for structural glides and fades. {@code null} falls back to
     * {@link Interpolator#EASE_BOTH}. Not styleable (no stable CSS converter).
     *
     * @return the animation-interpolator property
     */
    public final ObjectProperty<Interpolator> animationInterpolatorProperty() {
        return animationInterpolator;
    }

    /**
     * Returns the animation interpolator.
     *
     * @return the animation interpolator
     */
    public final Interpolator getAnimationInterpolator() {
        return animationInterpolator.get();
    }

    /**
     * Sets the animation interpolator.
     *
     * @param value the interpolator, or {@code null} for the default
     */
    public final void setAnimationInterpolator(Interpolator value) {
        animationInterpolator.set(value);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        return computeMinimumWidth(height);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        return computePreferredWidth(height, false);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        double measuredWidth = normalizeMeasurementWidth(width);
        Measurement measurement = measure(measuredWidth, resolveBreakpoint(measuredWidth), false, null);
        return snapSpaceY(getInsets().getTop()) + snapSizeY(measurement.totalHeight())
                + snapSpaceY(getInsets().getBottom());
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        double rowWidth = getWidth();
        RXBreakpoint breakpoint = getActiveBreakpoint();
        if (breakpoint == null) {
            breakpoint = resolveBreakpoint(rowWidth);
        }
        boolean inScene = getScene() != null;
        boolean animate = isAnimated() && inScene && isAnimationDurationPositive();
        // Only a column shown in a slot on the previous pass has something to fade out.
        Map<Node, SlotKey> fadeOutSlots =
                animate && previousSignature != null ? previousSignature.slots() : null;
        Measurement measurement = measure(rowWidth, breakpoint, true, fadeOutSlots);
        LayoutSignature signature = inScene ? signatureOf(measurement) : null;
        // Only a pass whose structure differs from the previous one starts motion;
        // geometry-only passes (resize, hgap, vgap, content height) never do.
        Map<Node, SlotKey> previousSlots = animate && previousSignature != null
                && !previousSignature.equals(signature) ? previousSignature.slots() : null;
        // With nothing animating or in flight the animator pass would be a no-op, so
        // the default non-animated row skips the move bookkeeping entirely.
        List<PaneRelayoutAnimator.Move> moves =
                animate || animator.hasActiveState() ? new ArrayList<>() : null;
        double y = snapPositionY(getInsets().getTop());
        double gap = snapSpaceY(vgapOrDefault());
        Align rowAlign = alignOrDefault();

        for (int lineIndex = 0; lineIndex < measurement.lines().size(); lineIndex++) {
            Line line = measurement.lines().get(lineIndex);
            layoutLine(line, y, rowAlign, moves, previousSlots);
            y += line.height();
            if (lineIndex < measurement.lines().size() - 1) {
                y += gap;
            }
        }
        if (moves != null) {
            animator.runRelayout(moves, animate, getAnimationDuration(), interpolatorOrDefault());
        }
        reclaimedColumns.clear();
        previousSignature = signature;
    }

    private void layoutLine(Line line, double y, Align rowAlign,
                            List<PaneRelayoutAnimator.Move> moves, Map<Node, SlotKey> previousSlots) {
        VPos vpos = switch (rowAlign) {
            case TOP, STRETCH -> VPos.TOP;
            case CENTER -> VPos.CENTER;
            case BOTTOM -> VPos.BOTTOM;
        };
        boolean fillHeight = rowAlign == Align.STRETCH;

        for (LineItem item : line.items()) {
            Node child = item.child();
            double oldVisualX = child.getLayoutX() + child.getTranslateX();
            double oldVisualY = child.getLayoutY() + child.getTranslateY();
            layoutInArea(child, item.x(), y, item.width(), line.height(), 0.0, null,
                    true, fillHeight, HPos.LEFT, vpos);
            keepInsideSlot(child, item.width());
            if (moves != null) {
                addMove(moves, child, oldVisualX, oldVisualY, previousSlots);
            }
        }
    }

    // previousSlots is non-null only on a structural pass. Bound translate or opacity
    // needs no check here: the animator skips or downgrades such moves itself.
    private void addMove(List<PaneRelayoutAnimator.Move> moves, Node child,
                         double oldVisualX, double oldVisualY, Map<Node, SlotKey> previousSlots) {
        if (reclaimedColumns.contains(child)) {
            // Shown again mid fade-out: its visual position was folded into layoutX when
            // the fade began, so it glides back from there and resumes fading in from its
            // live opacity.
            moves.add(new PaneRelayoutAnimator.Move(child,
                    oldVisualX - child.getLayoutX(), oldVisualY - child.getLayoutY(), true));
            return;
        }
        boolean tracked = animator.isTracked(child);
        if (previousSlots == null) {
            // Resubmitting the live offset keeps the animator's target unchanged, so an
            // in-flight glide is not re-armed: its clock keeps running while its end
            // point follows the freshly written layout position.
            if (tracked) {
                moves.add(new PaneRelayoutAnimator.Move(child,
                        child.getTranslateX(), child.getTranslateY(), false));
            }
            return;
        }
        if (!previousSlots.containsKey(child)) {
            // An entering column has no meaningful previous position (a newly added
            // node's layoutX belongs to its old parent), so it fades in where it lands,
            // at its own translate.
            animator.addEnterMove(moves, child, 0.0, 0.0, true);
            return;
        }
        animator.addRelayoutMove(moves, child, oldVisualX, oldVisualY);
    }

    // Pixel quantities (x, width, line height, y, hgap, vgap, insets) are left out
    // on purpose: they change continuously while a window is dragged or content grows,
    // and comparing them would restart the glide on every pulse.
    private LayoutSignature signatureOf(Measurement measurement) {
        Map<Node, SlotKey> slots = new HashMap<>();
        for (int lineIndex = 0; lineIndex < measurement.lines().size(); lineIndex++) {
            for (LineItem item : measurement.lines().get(lineIndex).items()) {
                slots.put(item.child(), new SlotKey(lineIndex, item.startColumn(), item.span()));
            }
        }
        return new LayoutSignature(columnsOrDefault(), justifyOrDefault(), alignOrDefault(), slots);
    }

    // layoutInArea ceils the slot width, and the JFX 17 ceiling moves some widths that
    // already sit on the pixel grid up one device pixel; pull the column back so it
    // cannot overlap the next one. A minimum width wider than the slot still wins.
    private static void keepInsideSlot(Node child, double width) {
        if (!child.isResizable()) {
            return;
        }
        double height = child.getLayoutBounds().getHeight();
        double minWidth = child.getContentBias() == Orientation.VERTICAL
                ? child.minWidth(height)
                : child.minWidth(-1.0);
        if (child.getLayoutBounds().getWidth() > width && minWidth <= width) {
            child.resize(width, height);
        }
    }

    // Lines are split by columns alone, then each line's slots are placed on the pixel
    // grid before its height is measured, so a wrapping child is asked for its height at
    // the exact width it is laid out at.
    // fadeOutSlots (non-null only on an animated layout pass) holds the columns shown on
    // the previous pass; a column among them that becomes hidden fades out in place.
    private Measurement measure(double rowWidth, RXBreakpoint breakpoint,
                                boolean applyHiddenState, Map<Node, SlotKey> fadeOutSlots) {
        int columnsCount = columnsOrDefault();
        double contentWidth = contentWidth(rowWidth);
        List<Line> lines = new ArrayList<>();
        List<LayoutCandidate> lineCandidates = new ArrayList<>();
        List<Integer> startColumns = new ArrayList<>();
        int cursor = 0;
        List<LayoutCandidate> candidates =
                collectLayoutCandidates(breakpoint, columnsCount, applyHiddenState, fadeOutSlots);

        for (LayoutCandidate candidate : candidates) {
            EffectiveSpec spec = candidate.spec();
            int required = spec.offset() + spec.span();
            if (!lineCandidates.isEmpty() && cursor + required > columnsCount) {
                lines.add(createLine(lineCandidates, startColumns, contentWidth, columnsCount));
                lineCandidates = new ArrayList<>();
                startColumns = new ArrayList<>();
                cursor = 0;
            }
            int start = cursor + spec.offset();
            lineCandidates.add(candidate);
            startColumns.add(start);
            cursor = start + spec.span();
        }

        if (!lineCandidates.isEmpty()) {
            lines.add(createLine(lineCandidates, startColumns, contentWidth, columnsCount));
        }

        return new Measurement(lines, snapSpaceY(vgapOrDefault()));
    }

    private List<LayoutCandidate> collectLayoutCandidates(RXBreakpoint breakpoint,
                                                          int columnsCount,
                                                          boolean applyHiddenState,
                                                          Map<Node, SlotKey> fadeOutSlots) {
        List<LayoutCandidate> candidates = new ArrayList<>();
        List<Node> children = getChildren();
        for (int i = 0; i < children.size(); i++) {
            Node child = children.get(i);
            EffectiveSpec spec = resolveSpec(child, breakpoint, columnsCount, applyHiddenState);
            if (child instanceof RXCol col) {
                if (applyHiddenState) {
                    updateResponsiveHidden(col, spec.hidden(), fadeOutSlots);
                }
                if (spec.hidden()) {
                    continue;
                }
            }
            if (!isEffectivelyManaged(child)) {
                continue;
            }
            candidates.add(new LayoutCandidate(child, spec, i));
        }
        candidates.sort(Comparator
                .comparingInt((LayoutCandidate candidate) -> candidate.spec().order())
                .thenComparingInt(LayoutCandidate::index));
        return candidates;
    }

    private boolean isEffectivelyManaged(Node child) {
        if (child instanceof RXCol col) {
            ResponsiveHiddenState hiddenState = responsiveHiddenStates.get(col);
            if (hiddenState != null) {
                return hiddenState.managedBefore();
            }
        }
        return child.isManaged();
    }

    private void updateResponsiveHidden(RXCol col, boolean hidden, Map<Node, SlotKey> fadeOutSlots) {
        if (!hidden) {
            restoreResponsiveHidden(col);
            return;
        }
        ResponsiveHiddenState hiddenState = responsiveHiddenStates.get(col);
        if (hiddenState == null) {
            hiddenState = new ResponsiveHiddenState(col.isVisible(), col.isManaged());
            responsiveHiddenStates.put(col, hiddenState);
            if (fadeOutSlots != null && fadeOutSlots.containsKey(col) && canFadeOut(col)) {
                startResponsiveFadeOut(col, hiddenState);
                return;
            }
        } else if (hiddenState.fadingOut()) {
            return;
        }
        applyResponsiveHidden(col, hiddenState);
    }

    // The fade writes translate (the glide offset is folded into layoutX), opacity,
    // managed and later visible, so a binding on any of them rules it out; translate is
    // checked before anything is written. A mouseTransparent bound to false would leave
    // the fading column clickable. A column holding keyboard focus is hidden at once so
    // JavaFX moves the focus away instead of keys reaching a column that is gone.
    private static boolean canFadeOut(RXCol col) {
        if (col.translateXProperty().isBound() || col.translateYProperty().isBound()
                || col.opacityProperty().isBound()
                || col.visibleProperty().isBound() || col.managedProperty().isBound()) {
            return false;
        }
        if (col.mouseTransparentProperty().isBound() && !col.isMouseTransparent()) {
            return false;
        }
        return col.isVisible() && !containsFocusOwner(col);
    }

    private static boolean containsFocusOwner(RXCol col) {
        Scene scene = col.getScene();
        if (scene == null) {
            return false;
        }
        for (Node node = scene.getFocusOwner(); node != null; node = node.getParent()) {
            if (node == col) {
                return true;
            }
        }
        return false;
    }

    // The column leaves the layout now (siblings close the gap) but stays visible at its
    // size until the fade ends.
    private void startResponsiveFadeOut(RXCol col, ResponsiveHiddenState hiddenState) {
        col.setManaged(false);
        if (!col.mouseTransparentProperty().isBound()) {
            hiddenState.borrowMouseTransparent(col.isMouseTransparent());
            col.setMouseTransparent(true);
        }
        hiddenState.setFadingOut(true);
        animator.runExit(col, true, getAnimationDuration(), interpolatorOrDefault(), 0.0,
                () -> finishResponsiveFadeOut(col));
    }

    // Guarded by the phase so a stale completion can never hide a column that was shown
    // again or removed in the meantime.
    private void finishResponsiveFadeOut(RXCol col) {
        ResponsiveHiddenState hiddenState = responsiveHiddenStates.get(col);
        if (hiddenState == null || !hiddenState.fadingOut()) {
            return;
        }
        hiddenState.setFadingOut(false);
        restoreMouseTransparent(col, hiddenState);
        applyResponsiveHidden(col, hiddenState);
    }

    private void applyResponsiveHidden(RXCol col, ResponsiveHiddenState hiddenState) {
        if (col.visibleProperty().isBound()) {
            warnResponsiveHiddenBinding(col, "visible", hiddenState);
        } else if (col.isVisible()) {
            col.setVisible(false);
        }
        if (col.managedProperty().isBound()) {
            warnResponsiveHiddenBinding(col, "managed", hiddenState);
        } else if (col.isManaged()) {
            col.setManaged(false);
        }
        col.resizeRelocate(0.0, 0.0, 0.0, 0.0);
    }

    private void restoreResponsiveHidden(RXCol col) {
        ResponsiveHiddenState hiddenState = responsiveHiddenStates.get(col);
        if (hiddenState == null) {
            return;
        }
        // Cancel the exit before restoring, or its completion would later hide the
        // column that is being shown.
        if (hiddenState.fadingOut() && animator.reclaimExit(col)) {
            reclaimedColumns.add(col);
        }
        releaseResponsiveHidden(col);
    }

    // Restores what responsive hidden changed on the column without animating; also used
    // when the column leaves the row, so it never stays hidden in its next parent.
    private void releaseResponsiveHidden(RXCol col) {
        ResponsiveHiddenState hiddenState = responsiveHiddenStates.remove(col);
        if (hiddenState == null) {
            return;
        }
        restoreMouseTransparent(col, hiddenState);
        if (col.visibleProperty().isBound()) {
            warnResponsiveHiddenBinding(col, "visible", hiddenState);
        } else {
            col.setVisible(hiddenState.visibleBefore());
        }
        if (col.managedProperty().isBound()) {
            warnResponsiveHiddenBinding(col, "managed", hiddenState);
        } else {
            col.setManaged(hiddenState.managedBefore());
        }
    }

    private static void restoreMouseTransparent(RXCol col, ResponsiveHiddenState hiddenState) {
        if (!hiddenState.mouseTransparentBorrowed()) {
            return;
        }
        hiddenState.clearMouseTransparentBorrow();
        if (!col.mouseTransparentProperty().isBound()) {
            col.setMouseTransparent(hiddenState.mouseTransparentBefore());
        }
    }

    private void warnResponsiveHiddenBinding(RXCol col, String propertyName,
                                             ResponsiveHiddenState hiddenState) {
        if ("visible".equals(propertyName)) {
            if (hiddenState.visibleWarningLogged()) {
                return;
            }
            hiddenState.setVisibleWarningLogged(true);
        } else {
            if (hiddenState.managedWarningLogged()) {
                return;
            }
            hiddenState.setManagedWarningLogged(true);
        }
        LOGGER.warning("Responsive hidden could not update bound "
                + propertyName + "Property on " + col
                + "; layout still skips the column.");
    }

    private Line createLine(List<LayoutCandidate> lineCandidates, List<Integer> startColumns,
                            double contentWidth, int columnsCount) {
        int maxEndColumn = 0;
        for (int i = 0; i < lineCandidates.size(); i++) {
            maxEndColumn = Math.max(maxEndColumn,
                    startColumns.get(i) + lineCandidates.get(i).spec().span());
        }
        // Column boundaries are spaced over the content width plus one hgap, so the
        // trailing boundary minus the hgap lands on the content edge.
        double hgapValue = snappedHgap();
        double unit = (contentWidth + hgapValue) / columnsCount;
        JustifyMetrics justifyMetrics = justifyMetrics(justifyOrDefault(),
                Math.max(0.0, (contentWidth + hgapValue) - maxEndColumn * unit),
                lineCandidates.size());
        double contentX = snapPositionX(getInsets().getLeft());
        List<LineItem> items = new ArrayList<>(lineCandidates.size());
        double lineHeight = 0.0;
        for (int i = 0; i < lineCandidates.size(); i++) {
            LayoutCandidate candidate = lineCandidates.get(i);
            int start = startColumns.get(i);
            double itemOffset = justifyMetrics.edgeOffset() + i * justifyMetrics.itemGap();
            double lineX = contentX + justifyMetrics.lineOffset() + itemOffset;
            // Both edges come from snapped column boundaries and the hgap is on the
            // grid, so adjacent columns are exactly one hgap apart.
            double x = snapPositionX(lineX + start * unit);
            double right = snapPositionX(lineX + (start + candidate.spec().span()) * unit)
                    - hgapValue;
            double width = Math.max(0.0, right - x);
            items.add(new LineItem(candidate.child(), x, width, start, candidate.spec().span()));
            lineHeight = Math.max(lineHeight, computeChildPrefHeight(candidate.child(), width));
        }
        return new Line(List.copyOf(items), snapSizeY(lineHeight));
    }

    // Only the layout pass reports a clamped spec: measuring walks other breakpoints,
    // whose clamping differs, and would report the same mistake again on every measure.
    private EffectiveSpec resolveSpec(Node child, RXBreakpoint breakpoint, int columnsCount,
                                      boolean reportClamping) {
        int span = child instanceof RXCol col ? col.getSpan() : columnsCount;
        int offset = child instanceof RXCol col ? col.getOffset() : 0;
        int order = child instanceof RXCol col
                ? col.getOrder()
                : RXCol.DEFAULT_ORDER;
        boolean hidden = child instanceof RXCol col && col.isHidden();
        if (child instanceof RXCol col) {
            RXBreakpointProfile profile = breakpointProfileOrDefault();
            double activeMinWidth = breakpoint == null ? 0.0 : profile.minWidthOf(breakpoint);
            for (RXBreakpoint profileBreakpoint : profile.getBreakpoints()) {
                if (profile.minWidthOf(profileBreakpoint) > activeMinWidth) {
                    break;
                }
                RXColSpec spec = col.getSpec(profileBreakpoint);
                if (spec != null) {
                    if (spec.getSpan() != null) {
                        span = spec.getSpan();
                    }
                    if (spec.getOffset() != null) {
                        offset = spec.getOffset();
                    }
                    if (spec.getOrder() != null) {
                        order = spec.getOrder();
                    }
                    if (spec.getHidden() != null) {
                        hidden = spec.getHidden();
                    }
                }
            }
        }
        return coerceSpec(child, span, offset, order, hidden, columnsCount, reportClamping);
    }

    private EffectiveSpec coerceSpec(Node child, int span, int offset, int order,
                                     boolean hidden, int columnsCount, boolean reportClamping) {
        int coercedOffset = RXMath.clamp(offset, 0, columnsCount);
        int maxSpan = columnsCount - coercedOffset;
        int coercedSpan = RXMath.clamp(span, 0, maxSpan);
        if (reportClamping) {
            reportSpecCoercion(child, span, offset, coercedSpan, coercedOffset, columnsCount);
        }
        // A zero span hides the column, as span 0 does in 24-column web grids: it takes
        // no slot and paints nothing (a zero-size StackPane would still paint its
        // content at min size over the neighbours).
        return new EffectiveSpec(coercedSpan, coercedOffset, order, hidden || coercedSpan == 0);
    }

    private void reportSpecCoercion(Node child, int span, int offset, int coercedSpan,
                                    int coercedOffset, int columnsCount) {
        if (!shouldWarnSpecCoercion(span, offset, coercedSpan, coercedOffset, columnsCount)) {
            coercedSpecWarnings.remove(child);
            return;
        }
        SpecWarningKey warningKey = new SpecWarningKey(span, offset, columnsCount);
        if (!warningKey.equals(coercedSpecWarnings.put(child, warningKey))) {
            String problem = span < 0 || offset < 0
                    ? "has a negative span or offset and was clamped to 0"
                    : "exceeds row columnCount and was clamped";
            LOGGER.warning("Responsive column spec " + problem + ": span="
                    + span + ", offset=" + offset + ", columnCount=" + columnsCount);
        }
    }

    private boolean shouldWarnSpecCoercion(int span, int offset, int coercedSpan,
                                           int coercedOffset, int columnsCount) {
        if (coercedSpan == span && coercedOffset == offset) {
            return false;
        }
        return span != RXCol.DEFAULT_SPAN || offset != 0 || coercedSpan != columnsCount;
    }

    private double computeChildPrefHeight(Node child, double width) {
        double prefHeight = child.prefHeight(width);
        if (!child.isResizable()) {
            return snapSizeY(prefHeight);
        }
        return snapSizeY(RXMath.clamp(prefHeight, child.minHeight(width), child.maxHeight(width)));
    }

    private double computeChildPrefWidth(Node child, double height) {
        double prefWidth = child.prefWidth(height);
        if (!child.isResizable()) {
            return snapSizeX(prefWidth);
        }
        return snapSizeX(RXMath.clamp(prefWidth, child.minWidth(height), child.maxWidth(height)));
    }

    private double computePreferredWidth(double height, boolean min) {
        return computePreferredWidth(height, min, breakpointProfileOrDefault().getBreakpoints());
    }

    private double computeMinimumWidth(double height) {
        RXBreakpointProfile profile = breakpointProfileOrDefault();
        return computePreferredWidth(height, true,
                Collections.singletonList(profile.getBreakpoints().get(0)));
    }

    private double computePreferredWidth(double height, boolean min,
                                         List<RXBreakpoint> breakpoints) {
        int columnsCount = columnsOrDefault();
        double hgapValue = snappedHgap();
        // A column spanning s columns gets s * (width + hgap) / columns - hgap.
        double spannedWidth = 0.0;

        for (RXBreakpoint breakpoint : breakpoints) {
            List<LayoutCandidate> candidates =
                    collectLayoutCandidates(breakpoint, columnsCount, false, null);
            for (LayoutCandidate candidate : candidates) {
                Node child = candidate.child();
                EffectiveSpec spec = candidate.spec();
                double childWidth = min ? computeChildMinWidth(child, height)
                        : computeChildPrefWidth(child, height);
                spannedWidth = Math.max(spannedWidth,
                        (childWidth + hgapValue) * columnsCount / spec.span());
            }
        }
        double contentWidth = Math.max(0.0, spannedWidth - hgapValue);
        // Snapped insets match the layout's content width, so a row given exactly this
        // width still fits every column.
        return snappedLeftInset() + snapSizeX(contentWidth) + snappedRightInset();
    }

    private double computeChildMinWidth(Node child, double height) {
        return snapSizeX(child.minWidth(height));
    }

    private void updateActiveBreakpoint(double width) {
        RXBreakpoint next = breakpointSupport.update(breakpointProfileOrDefault(), width);
        if (Objects.equals(next, getActiveBreakpoint())) {
            return;
        }
        setActiveBreakpoint(next);
        requestLayout();
    }

    private RXBreakpoint resolveBreakpoint(double width) {
        return breakpointProfileOrDefault().resolve(width);
    }

    private double normalizeMeasurementWidth(double width) {
        if (width >= 0.0) {
            return width;
        }
        double currentWidth = getWidth();
        if (currentWidth > 0.0) {
            return currentWidth;
        }
        return computePrefWidth(-1.0);
    }

    // Measure and layout share this width. It runs between the snapped insets and is
    // floored to the pixel grid, so the last column ends inside the content edge even
    // when the row width is off the grid.
    private double contentWidth(double rowWidth) {
        return Math.max(0.0, PixelGrid.floorX(this, rowWidth - snappedLeftInset() - snappedRightInset()));
    }

    private int columnsOrDefault() {
        int value = getColumnCount();
        return value > 0 ? value : breakpointProfileOrDefault().getColumnCount();
    }

    private double snappedHgap() {
        double value = getHgap();
        return Double.isFinite(value) && value > 0.0 ? snapSpaceX(value) : DEFAULT_HGAP;
    }

    private double vgapOrDefault() {
        double value = getVgap();
        return Double.isFinite(value) ? value : DEFAULT_VGAP;
    }

    private Justify justifyOrDefault() {
        Justify value = getJustify();
        return value == null ? Justify.START : value;
    }

    private Align alignOrDefault() {
        Align value = getAlign();
        return value == null ? Align.TOP : value;
    }

    private boolean isAnimationDurationPositive() {
        Duration value = getAnimationDuration();
        return value != null && !value.isUnknown() && !value.isIndefinite()
                && value.greaterThan(Duration.ZERO);
    }

    private Interpolator interpolatorOrDefault() {
        Interpolator value = getAnimationInterpolator();
        return value == null ? DEFAULT_ANIMATION_INTERPOLATOR : value;
    }

    private RXBreakpointProfile breakpointProfileOrDefault() {
        RXBreakpointProfile value = getBreakpointProfile();
        return value == null ? RXBreakpointProfile.GRID_24_XXXL : value;
    }

    private void syncColumnsWithProfile(RXBreakpointProfile profile) {
        if (columnsExplicitlySet || columnCount.isBound()) {
            return;
        }
        int profileColumns = profile.getColumnCount();
        if (getColumnCount() == profileColumns) {
            return;
        }
        updatingColumnsFromProfile = true;
        try {
            columnCount.set(profileColumns);
        } finally {
            updatingColumnsFromProfile = false;
        }
    }

    private JustifyMetrics justifyMetrics(Justify rowJustify, double remaining, int itemCount) {
        if (itemCount <= 0 || remaining <= 0.0) {
            return new JustifyMetrics(0.0, 0.0, 0.0);
        }
        return switch (rowJustify) {
            case START -> new JustifyMetrics(0.0, 0.0, 0.0);
            case CENTER -> new JustifyMetrics(remaining / 2.0, 0.0, 0.0);
            case END -> new JustifyMetrics(remaining, 0.0, 0.0);
            case SPACE_BETWEEN -> itemCount == 1
                    ? new JustifyMetrics(0.0, 0.0, 0.0)
                    : new JustifyMetrics(0.0, 0.0, remaining / (itemCount - 1));
            case SPACE_AROUND -> {
                double gap = remaining / itemCount;
                yield new JustifyMetrics(0.0, gap / 2.0, gap);
            }
            case SPACE_EVENLY -> {
                double gap = remaining / (itemCount + 1);
                yield new JustifyMetrics(0.0, gap, gap);
            }
        };
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {
        private static final CssMetaData<RXRow, Number> COLUMN_COUNT =
                new CssMetaData<>("-rx-column-count", SizeConverter.getInstance(), DEFAULT_COLUMN_COUNT) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.columnCount.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Number>) row.columnCountProperty();
                    }
                };

        private static final CssMetaData<RXRow, Number> HGAP =
                new CssMetaData<>("-fx-hgap", SizeConverter.getInstance(), DEFAULT_HGAP) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.hgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Number>) row.hgapProperty();
                    }
                };

        private static final CssMetaData<RXRow, Number> VGAP =
                new CssMetaData<>("-fx-vgap", SizeConverter.getInstance(), DEFAULT_VGAP) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.vgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Number>) row.vgapProperty();
                    }
                };

        private static final CssMetaData<RXRow, Justify> JUSTIFY =
                new CssMetaData<>("-rx-justify",
                        new EnumConverter<>(Justify.class), Justify.START) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.justify.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Justify> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Justify>) row.justifyProperty();
                    }
                };

        private static final CssMetaData<RXRow, Align> ALIGN =
                new CssMetaData<>("-rx-align",
                        new EnumConverter<>(Align.class), Align.TOP) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.align.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Align> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Align>) row.alignProperty();
                    }
                };

        private static final CssMetaData<RXRow, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Boolean>) row.animatedProperty();
                    }
                };

        private static final CssMetaData<RXRow, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXRow row) {
                        return !row.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXRow row) {
                        return (StyleableProperty<Duration>) row.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Pane.getClassCssMetaData());
            styleables.add(COLUMN_COUNT);
            styleables.add(HGAP);
            styleables.add(VGAP);
            styleables.add(JUSTIFY);
            styleables.add(ALIGN);
            styleables.add(ANIMATED);
            styleables.add(ANIMATION_DURATION);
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

    /**
     * Returns the CSS metadata associated with this instance.
     *
     * @return the CSS metadata
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }

    private record EffectiveSpec(int span, int offset, int order, boolean hidden) {
    }

    private record SpecWarningKey(int span, int offset, int columnCount) {
    }

    private record LayoutCandidate(Node child, EffectiveSpec spec, int index) {
    }

    private record LineItem(Node child, double x, double width, int startColumn, int span) {
    }

    private record SlotKey(int line, int startColumn, int span) {
    }

    private record LayoutSignature(int columnCount, Justify justify, Align align,
                                   Map<Node, SlotKey> slots) {
    }

    private record Line(List<LineItem> items, double height) {
    }

    private record Measurement(List<Line> lines, double vgap) {
        private double totalHeight() {
            if (lines.isEmpty()) {
                return 0.0;
            }
            double total = 0.0;
            for (int i = 0; i < lines.size(); i++) {
                total += lines.get(i).height();
                if (i < lines.size() - 1) {
                    total += vgap;
                }
            }
            return total;
        }
    }

    private record JustifyMetrics(double lineOffset, double edgeOffset, double itemGap) {
    }

    private static final class ResponsiveHiddenState {
        private final boolean visibleBefore;
        private final boolean managedBefore;
        private boolean visibleWarningLogged;
        private boolean managedWarningLogged;
        // true while the column fades out (unmanaged but still visible); false once it
        // is fully hidden.
        private boolean fadingOut;
        private boolean mouseTransparentBorrowed;
        private boolean mouseTransparentBefore;

        private ResponsiveHiddenState(boolean visibleBefore, boolean managedBefore) {
            this.visibleBefore = visibleBefore;
            this.managedBefore = managedBefore;
        }

        private boolean visibleBefore() {
            return visibleBefore;
        }

        private boolean managedBefore() {
            return managedBefore;
        }

        private boolean visibleWarningLogged() {
            return visibleWarningLogged;
        }

        private void setVisibleWarningLogged(boolean value) {
            visibleWarningLogged = value;
        }

        private boolean managedWarningLogged() {
            return managedWarningLogged;
        }

        private void setManagedWarningLogged(boolean value) {
            managedWarningLogged = value;
        }

        private boolean fadingOut() {
            return fadingOut;
        }

        private void setFadingOut(boolean value) {
            fadingOut = value;
        }

        private boolean mouseTransparentBorrowed() {
            return mouseTransparentBorrowed;
        }

        private boolean mouseTransparentBefore() {
            return mouseTransparentBefore;
        }

        private void borrowMouseTransparent(boolean before) {
            mouseTransparentBorrowed = true;
            mouseTransparentBefore = before;
        }

        private void clearMouseTransparentBorrow() {
            mouseTransparentBorrowed = false;
        }
    }
}
