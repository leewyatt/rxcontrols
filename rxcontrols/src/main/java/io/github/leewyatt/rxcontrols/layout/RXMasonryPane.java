package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.internal.MasonryColumns;
import io.github.leewyatt.rxcontrols.internal.MasonryColumns.Resolution;
import io.github.leewyatt.rxcontrols.internal.MasonryLayoutEngine;
import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.utils.RXMath;

import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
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
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Responsive masonry (waterfall) layout pane. Children keep their own height and
 * are arranged into equal-width columns; each child is placed into the currently
 * shortest column, producing a staggered layout.
 *
 * <p>The number of columns is responsive. By default it is derived from
 * {@link #columnWidthProperty() columnWidth} and the available width, gaining a
 * column per {@code columnWidth + hgap} of extra width (the per-column step is
 * floored at a fraction of {@code columnWidth}, so a strongly negative
 * {@code hgap} overlaps columns without exploding the count).
 * A fixed count can be forced with {@link #columnCountProperty() columnCount}, and
 * {@link #maxColumnsProperty() maxColumns} caps the resolved count. When
 * {@link #fillWidthProperty() fillWidth} is {@code true} (the default) the columns
 * stretch to consume the whole width; otherwise they keep {@code columnWidth} and
 * the content block is positioned by {@link #alignmentProperty() alignment}.</p>
 *
 * <p>This pane reports its height through {@link #computePrefHeight(double)} with a
 * {@link Orientation#HORIZONTAL} content bias, so a width-fitting parent such as a
 * {@code ScrollPane} with {@code fitToWidth=true} sizes it correctly. Children are
 * never reordered, so scene-graph, focus and accessibility order are preserved.</p>
 *
 * <p>Direct changes to {@link #getChildren()} show new children in place and remove
 * old ones immediately. Use {@link #addAnimated(Node)} or {@link #addAllAnimated(Collection)}
 * to fade new children in. Children that stay can still glide to their new positions.</p>
 */
public class RXMasonryPane extends Pane {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-masonry-pane";
    private static final String MARGIN_CONSTRAINT = "rx-masonry-margin";
    private static final String COLUMN_SPAN_CONSTRAINT = "rx-masonry-column-span";

    /**
     * Default target column width used to derive the responsive column count.
     */
    private static final double DEFAULT_COLUMN_WIDTH = 260.0;

    /**
     * Default horizontal gap between columns.
     */
    private static final double DEFAULT_HGAP = 8.0;

    /**
     * Default vertical gap between stacked children in a column.
     */
    private static final double DEFAULT_VGAP = 8.0;

    /**
     * Default forced column count. {@code 0} means the count is computed
     * automatically from {@link #columnWidthProperty() columnWidth}.
     */
    private static final int DEFAULT_COLUMN_COUNT = 0;

    /**
     * Default number of columns reported by {@link #computePrefWidth(double)} when
     * the pane is laid out without a width constraint.
     */
    private static final int DEFAULT_PREF_COLUMNS = 3;

    /**
     * Default maximum column count. {@code 0} means unbounded.
     */
    private static final int DEFAULT_MAX_COLUMNS = 0;

    /**
     * Default fill-width behavior.
     */
    private static final boolean DEFAULT_FILL_WIDTH = true;

    /**
     * Default content alignment.
     */
    private static final Pos DEFAULT_ALIGNMENT = Pos.TOP_LEFT;

    /**
     * Default breakpoint profile used to resolve the active breakpoint.
     */
    private static final RXBreakpointProfile DEFAULT_BREAKPOINT_PROFILE = RXBreakpointProfile.GRID_24_XXXL;

    /**
     * Sentinel breakpoint column count that restores
     * {@link #columnWidthProperty() columnWidth} auto-calculation. Passing this
     * to {@link #setBreakpointColumns(RXBreakpoint, Integer)} or a typed setter sets
     * an explicit auto override that breaks the mobile-first cascade and resumes
     * auto column counting from that breakpoint up, in contrast to {@code null}
     * which simply clears the override so the breakpoint inherits.
     */
    public static final int AUTO_COLUMNS = 0;

    /**
     * Default column span constraint for a child.
     */
    private static final int DEFAULT_COLUMN_SPAN = 1;

    /**
     * Default layout-animation enabled state.
     */
    private static final boolean DEFAULT_ANIMATED = true;

    /**
     * Default layout-animation duration.
     */
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);

    /**
     * Default layout-animation interpolator.
     */
    private static final Interpolator DEFAULT_ANIMATION_INTERPOLATOR = Interpolator.EASE_BOTH;


    // ==================== Constraints ====================

    /**
     * Sets the margin around a child. Setting {@code null} removes the
     * constraint.
     *
     * @param child the child node
     * @param value the margin, or {@code null}
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static void setMargin(Node child, Insets value) {
        setConstraint(child, MARGIN_CONSTRAINT, value);
    }

    /**
     * Returns the margin around a child.
     *
     * @param child the child node
     * @return the margin, or {@code null} if none is set
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static Insets getMargin(Node child) {
        return (Insets) getConstraint(child, MARGIN_CONSTRAINT);
    }

    /**
     * Sets the number of columns a child spans. Setting {@code null} removes the
     * constraint and restores the default span of {@code 1}.
     * The effective span is clamped to the current column count during layout.
     *
     * @param child the child node
     * @param value the column span, or {@code null}
     * @throws NullPointerException     if {@code child} is {@code null}
     * @throws IllegalArgumentException if {@code value} is less than one
     */
    public static void setColumnSpan(Node child, Integer value) {
        if (value != null && value < 1) {
            throw new IllegalArgumentException("columnSpan must be at least 1");
        }
        setConstraint(child, COLUMN_SPAN_CONSTRAINT, value);
    }

    /**
     * Returns the number of columns a child spans.
     *
     * @param child the child node
     * @return the column span, or {@code null} if none is set
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static Integer getColumnSpan(Node child) {
        return (Integer) getConstraint(child, COLUMN_SPAN_CONSTRAINT);
    }

    /**
     * Removes all RXMasonryPane constraints from a child.
     *
     * @param child the child node
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static void clearConstraints(Node child) {
        setMargin(child, null);
        setColumnSpan(child, null);
    }

    private static void setConstraint(Node child, Object key, Object value) {
        Objects.requireNonNull(child, "child cannot be null");
        if (value == null) {
            child.getProperties().remove(key);
        } else {
            child.getProperties().put(key, value);
        }
        Parent parent = child.getParent();
        if (parent != null) {
            parent.requestLayout();
        }
    }

    private static Object getConstraint(Node child, Object key) {
        Objects.requireNonNull(child, "child cannot be null");
        if (!child.hasProperties()) {
            return null;
        }
        return child.getProperties().get(key);
    }

    // ==================== Animation state ====================

    private final PaneRelayoutAnimator animator = new PaneRelayoutAnimator();
    private final ResizeGate resizeGate = new ResizeGate();
    // Who the previous pass laid out, who joined since, and how removed children stood:
    // only children the previous pass laid out glide, and only new ones enter.
    private final PassMembership membership = new PassMembership();
    private final ChildEntrances entrances = new ChildEntrances(this, this::animationsActive);
    // A leaving child drifts up by the entrance offset while it fades.
    private final ChildExits exits = new ChildExits(this, animator, this::animationsActive,
            this::getAnimationDuration, this::interpolatorOrDefault, () -> -enterTranslateY());

    // A child the change keeps in the list (setAll keeping it) never left: whatever it is
    // doing (a glide, an entrance, an exit) goes on untouched.
    private final ListChangeListener<Node> childrenListener = change -> {
        ChildrenChange children = ChildrenChange.of(change);
        if (!children.removed().isEmpty()) {
            // The recorded structure would otherwise keep removed children alive.
            resizeGate.reset();
        }
        // Forgotten in one batch: clearing many gliding children reworks the glide of
        // the rest once.
        animator.inBatch(() -> {
            for (Node removed : children.removed()) {
                membership.removed(removed, animator.isFading(removed));
                exits.removed(removed);
                animator.forget(removed);
            }
        });
        for (Node added : children.added()) {
            membership.added(added, entrances.requested(added) && animationsActive());
        }
    };

    // ==================== Constructors ====================

    /**
     * Creates an empty masonry pane.
     */
    public RXMasonryPane() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        getChildren().addListener(childrenListener);
        // Resolve the active breakpoint outside the layout pass (width/insets feed
        // the content width), mirroring RXRow rather than mutating CSS
        // pseudo-class state inside layoutChildren.
        widthProperty().addListener((obs, oldWidth, newWidth) -> updateActiveBreakpoint());
        insetsProperty().addListener((obs, oldInsets, newInsets) -> updateActiveBreakpoint());
        // Region only re-lays out the parent on a snapToPixel change, and the pane keeps its
        // size, so without this the filled column edges would stay on the old grid.
        snapToPixelProperty().addListener((obs, oldValue, newValue) -> requestLayout());
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            membership.sceneChanged(newScene);
            if (newScene == null) {
                animator.stopAll();
                resizeGate.reset();
            }
        });
    }

    /**
     * Creates a masonry pane with the given children.
     *
     * @param children the initial children
     */
    public RXMasonryPane(Node... children) {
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

    // ==================== Column Width ====================

    private final DoubleProperty columnWidth = new StyleableDoubleProperty(DEFAULT_COLUMN_WIDTH) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.COLUMN_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "columnWidth";
        }
    };

    /**
     * Target column width that drives the responsive column count. A non-positive
     * or non-finite value is accepted but resolved to the default at layout time.
     *
     * <p>Column width is authoritative: a child wider than its resolved track
     * (for example a {@code minWidth} larger than the column) overflows into the
     * next column. Choose a {@code columnWidth} that accommodates the widest
     * child, or give that child a {@code columnSpan}.</p>
     *
     * @return the column width property
     */
    public final DoubleProperty columnWidthProperty() {
        return columnWidth;
    }

    /**
     * Returns the column width.
     *
     * @return the column width
     */
    public final double getColumnWidth() {
        return columnWidth.get();
    }

    /**
     * Sets the column width.
     *
     * @param value the column width
     */
    public final void setColumnWidth(double value) {
        columnWidth.set(value);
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
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "hgap";
        }
    };

    /**
     * Horizontal gap between columns. May be negative to overlap columns; a
     * non-finite value resolves to the default when measured or laid out.
     *
     * @return the hgap property
     */
    public final DoubleProperty hgapProperty() {
        return hgap;
    }

    /**
     * Returns the horizontal gap.
     *
     * @return the horizontal gap
     */
    public final double getHgap() {
        return hgap.get();
    }

    /**
     * Sets the horizontal gap.
     *
     * @param value the horizontal gap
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
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "vgap";
        }
    };

    /**
     * Vertical gap between stacked children in a column. May be negative to
     * overlap items; a non-finite value resolves to the default when measured or
     * laid out.
     *
     * @return the vgap property
     */
    public final DoubleProperty vgapProperty() {
        return vgap;
    }

    /**
     * Returns the vertical gap.
     *
     * @return the vertical gap
     */
    public final double getVgap() {
        return vgap.get();
    }

    /**
     * Sets the vertical gap.
     *
     * @param value the vertical gap
     */
    public final void setVgap(double value) {
        vgap.set(value);
    }

    // ==================== Column Count ====================

    private final IntegerProperty columnCount = new StyleableIntegerProperty(DEFAULT_COLUMN_COUNT) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.COLUMN_COUNT;
        }

        @Override
        public Object getBean() {
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "columnCount";
        }
    };

    /**
     * Forces a fixed number of columns. {@code 0} (the default) computes the count
     * automatically from {@link #columnWidthProperty() columnWidth}; a positive
     * value pins the count, still subject to {@link #maxColumnsProperty()}. A
     * forced count drives the layout and the preferred width, but not the minimum
     * width — like {@code TilePane}, the minimum stays one column wide (a usable
     * floor, not a layout promise).
     *
     * @return the column count property
     */
    public final IntegerProperty columnCountProperty() {
        return columnCount;
    }

    /**
     * Returns the forced column count.
     *
     * @return the forced column count, or {@code 0} for automatic
     */
    public final int getColumnCount() {
        return columnCount.get();
    }

    /**
     * Sets the forced column count.
     *
     * @param value the forced column count, or {@code 0} for automatic
     */
    public final void setColumnCount(int value) {
        columnCount.set(value);
    }

    // ==================== Pref Columns ====================

    private final IntegerProperty prefColumns = new StyleableIntegerProperty(DEFAULT_PREF_COLUMNS) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.PREF_COLUMNS;
        }

        @Override
        public Object getBean() {
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "prefColumns";
        }
    };

    /**
     * Number of columns used by {@link #computePrefWidth(double)} when the pane is
     * measured without a width constraint. Does not affect the actual column count
     * used during layout, and is ignored while a positive
     * {@link #columnCountProperty() columnCount} is forced (the forced count then
     * drives the preferred width too).
     *
     * @return the pref columns property
     */
    public final IntegerProperty prefColumnsProperty() {
        return prefColumns;
    }

    /**
     * Returns the preferred column count.
     *
     * @return the preferred column count
     */
    public final int getPrefColumns() {
        return prefColumns.get();
    }

    /**
     * Sets the preferred column count.
     *
     * @param value the preferred column count
     */
    public final void setPrefColumns(int value) {
        prefColumns.set(value);
    }

    // ==================== Max Columns ====================

    private final IntegerProperty maxColumns = new StyleableIntegerProperty(DEFAULT_MAX_COLUMNS) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MAX_COLUMNS;
        }

        @Override
        public Object getBean() {
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "maxColumns";
        }
    };

    /**
     * Upper bound on the resolved column count. {@code 0} (the default) means
     * unbounded, subject only to an internal safety ceiling that guards against a
     * pathological {@code columnWidth} or {@code columnCount}.
     *
     * @return the max columns property
     */
    public final IntegerProperty maxColumnsProperty() {
        return maxColumns;
    }

    /**
     * Returns the maximum column count.
     *
     * @return the maximum column count, or {@code 0} for unbounded
     */
    public final int getMaxColumns() {
        return maxColumns.get();
    }

    /**
     * Sets the maximum column count.
     *
     * @param value the maximum column count, or {@code 0} for unbounded
     */
    public final void setMaxColumns(int value) {
        maxColumns.set(value);
    }

    // ==================== Fill Width ====================

    private final BooleanProperty fillWidth = new StyleableBooleanProperty(DEFAULT_FILL_WIDTH) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.FILL_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "fillWidth";
        }
    };

    /**
     * Whether columns stretch to fill the available width. When {@code true} (the
     * default) the column width is {@code (contentWidth - gaps) / columns}, snapped down
     * to the device pixel grid when {@link #snapToPixelProperty() snapToPixel} is set; the
     * leftover of under one device pixel per column widens the gaps so the columns still
     * meet both content edges. When {@code false} columns keep
     * {@link #columnWidthProperty() columnWidth} and the content block is positioned by
     * {@link #alignmentProperty() alignment}.
     *
     * @return the fill width property
     */
    public final BooleanProperty fillWidthProperty() {
        return fillWidth;
    }

    /**
     * Returns whether columns fill the available width.
     *
     * @return whether columns fill the available width
     */
    public final boolean isFillWidth() {
        return fillWidth.get();
    }

    /**
     * Sets whether columns fill the available width.
     *
     * @param value whether columns fill the available width
     */
    public final void setFillWidth(boolean value) {
        fillWidth.set(value);
    }

    // ==================== Alignment ====================

    private final ObjectProperty<Pos> alignment = new StyleableObjectProperty<>(DEFAULT_ALIGNMENT) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Pos> getCssMetaData() {
            return StyleableProperties.ALIGNMENT;
        }

        @Override
        public Object getBean() {
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "alignment";
        }
    };

    /**
     * Alignment of the content block within the pane. The horizontal component also
     * aligns a child within its column whenever the child cannot fill the track —
     * when {@link #fillWidthProperty() fillWidth} is {@code false}, or when the
     * child's own max width caps it below the track width; the vertical component
     * only takes effect when the pane is taller than its content. A {@code null}
     * value is not rejected; it resolves to the default at the use site.
     *
     * @return the alignment property
     */
    public final ObjectProperty<Pos> alignmentProperty() {
        return alignment;
    }

    /**
     * Returns the alignment.
     *
     * @return the alignment
     */
    public final Pos getAlignment() {
        return alignment.get();
    }

    /**
     * Sets the alignment.
     *
     * @param value the alignment, or {@code null} to fall back to the default
     */
    public final void setAlignment(Pos value) {
        alignment.set(value);
    }

    private Pos alignmentOrDefault() {
        Pos value = getAlignment();
        return value == null ? DEFAULT_ALIGNMENT : value;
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
            return RXMasonryPane.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether existing children glide on relayout and explicit additions and removals
     * animate. {@link #addAnimated(Node)} and {@link #addAllAnimated(Collection)} let
     * new children fade in and rise a few pixels. {@link #removeAnimated(Node)},
     * {@link #removeAllAnimated(Collection)} and {@link #clearAnimated()} fade children
     * out as the others reflow. On by default. Turning this off during an animation
     * snaps every child to its final state. A width change imposed by
     * the parent that keeps the column count and every child's column applies immediately,
     * so dragging a window edge sideways never leaves children trailing; a glide already
     * in flight keeps its clock while its target follows the resize. An explicit
     * {@code prefWidth}, even one bound to the parent's width, counts as imposed by the
     * parent; a width that follows the pane's own computed preferred width (say, after a
     * gap change in an {@code HBox}) still glides. Other changes, such as a child growing,
     * still glide, unless they land in the same layout pass as such a resize.
     *
     * <p>Only children placed on the previous layout glide. Ordinary additions and
     * newly managed children appear in place. After a layout without a child, adding
     * it again counts as a new addition. Entrances require animation to be enabled
     * when requested, when the children list reports the addition and at layout.
     * Enabling animation through a binding triggered by the addition takes effect
     * for subsequent requests. The first layout in a scene and layouts outside a
     * scene always place children directly.
     * A child removed and put back before the next layout keeps its previous motion
     * or pending entrance, just like a child retained by {@code setAll}.</p>
     *
     * <p>While a child animates, the pane drives its {@code translateX} /
     * {@code translateY}, and its {@code opacity} while it fades in or out. Values the
     * child had before the animation are kept: a glide ends at the earlier translate, an
     * entrance starts offset from it, and a fade returns to the earlier opacity. Writing
     * these from elsewhere while the child animates, by one assignment or a running
     * animation, is not supported; keep independent effects on a node inside the child.
     * A child whose {@code translateX} or {@code translateY} is bound snaps into place,
     * whether moving or entering; one whose {@code opacity} is bound moves and enters without
     * fading; and either binding, or a bound {@code managed}, makes animated removals immediate.
     * Binding these properties while the child is animating is not supported. Neither is
     * turning animation off from a listener on the children list while children are fading
     * out; defer that with {@code Platform.runLater}.</p>
     *
     * <p>Changing the children, the animation settings or the pane's scene from a
     * listener on a child's layout position, size, translate, opacity or {@code managed}
     * is not supported; defer such changes with {@code Platform.runLater}. A listener on
     * {@link #actualColumnCountProperty() actualColumnCount} may change them.</p>
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether layout animation is enabled.
     *
     * @return whether layout animation is enabled
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether layout animation is enabled.
     *
     * @param value whether layout animation is enabled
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
                        // Disabling animation mid-flight must snap, matching animated=false.
                        animator.stopAll();
                    }
                }

                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXMasonryPane.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * Duration of a single relayout / insertion / removal animation. A {@code null},
     * non-positive, unknown, or indefinite value is not rejected; it disables
     * animation just like {@code animated=false} or {@link Duration#ZERO}.
     *
     * @return the animation duration property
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
     * @param value the animation duration; {@code null} or any non-positive value disables animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Animation Interpolator ====================

    private final ObjectProperty<Interpolator> animationInterpolator =
            new SimpleObjectProperty<>(this, "animationInterpolator", DEFAULT_ANIMATION_INTERPOLATOR);

    /**
     * Interpolator used for layout animations. Accepts {@code null}, which the
     * animator treats as {@link Interpolator#EASE_BOTH}. Not styleable:
     * there is no stable public CSS converter for an arbitrary {@link Interpolator}.
     *
     * @return the animation interpolator property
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
     * @param value the animation interpolator, or {@code null} for the default
     */
    public final void setAnimationInterpolator(Interpolator value) {
        animationInterpolator.set(value);
    }

    // ==================== Animated addition ====================

    /**
     * Appends a child and requests an entrance on its first layout.
     * If {@link #animatedProperty() animated} is {@code false}, the child is added
     * without an entrance animation.
     * Ordinary additions to {@link #getChildren()} appear in place. The usual child
     * list constraints apply.
     *
     * @param child the child to append
     * @return whether the list changed
     * @throws NullPointerException if the child is null
     * @throws IllegalArgumentException if the child violates scene graph constraints
     */
    public boolean addAnimated(Node child) {
        addAnimated(getChildren().size(), child);
        return true;
    }

    /**
     * Inserts a child at the given index with the same entrance as {@link #addAnimated(Node)}.
     * If {@link #animatedProperty() animated} is {@code false}, the child is added
     * without an entrance animation.
     *
     * @param index the insertion index, from zero through the list size
     * @param child the child to insert
     * @throws IndexOutOfBoundsException if the index is outside that range
     * @throws NullPointerException if the child is null
     * @throws IllegalArgumentException if the child violates scene graph constraints
     */
    public void addAnimated(int index, Node child) {
        entrances.add(index, child);
    }

    /**
     * Appends the children in argument order, requesting an entrance for each new child.
     * If {@link #animatedProperty() animated} is {@code false}, new children are added
     * without an entrance animation.
     *
     * @param children the children to append
     * @return whether the list changed
     * @throws NullPointerException if the array or any child is null
     * @throws IllegalArgumentException if the children violate scene graph constraints
     */
    public boolean addAllAnimated(Node... children) {
        return addAllAnimated(Arrays.asList(children));
    }

    /**
     * Appends the children in iteration order in one list operation, with the same
     * entrance as {@link #addAnimated(Node)} for each new child.
     * If {@link #animatedProperty() animated} is {@code false}, new children are added
     * without an entrance animation.
     *
     * @param children the children to append
     * @return whether the list changed
     * @throws NullPointerException if the collection or any child is null
     * @throws IllegalArgumentException if the children violate scene graph constraints
     */
    public boolean addAllAnimated(Collection<? extends Node> children) {
        return entrances.addAll(children);
    }

    // ==================== Animated removal ====================

    /**
     * Removes a child with a fade-out. The child leaves the layout immediately so the
     * others can reflow while it drifts up and fades. It leaves the children list
     * when the fade ends.
     *
     * <p>If {@link #animatedProperty() animated} is {@code false}, the child is removed
     * immediately. Removal is also immediate if the pane is outside a scene or the
     * child's {@code managed}, {@code translateX}, {@code translateY} or {@code opacity}
     * is bound. Removing the child directly from the children list is always immediate.</p>
     *
     * @param child the child to remove
     * @return {@code true} if the child was a member of this pane
     */
    public boolean removeAnimated(Node child) {
        return exits.removeAnimated(child);
    }

    /**
     * Requests removal of the specified children as in {@link #removeAllAnimated(Collection)}.
     * If {@link #animatedProperty() animated} is {@code false}, the selected children
     * are removed immediately.
     *
     * @param children the children to remove
     * @return whether any target was a child, including one already fading out
     * @throws NullPointerException if the array is null
     */
    public boolean removeAllAnimated(Node... children) {
        return removeAllAnimated(Arrays.asList(children));
    }

    /**
     * Removes the selected children together, using the fade-out of {@link #removeAnimated(Node)}.
     * Ignores null elements, duplicates and non-children. An exit already in progress
     * continues without restarting. The selection is captured before any removal.
     * If {@link #animatedProperty() animated} is {@code false}, the selected children
     * are removed immediately.
     *
     * @param children the children to remove
     * @return whether any target was a child, including one already fading out
     * @throws NullPointerException if the collection is null
     */
    public boolean removeAllAnimated(Collection<? extends Node> children) {
        return exits.removeAllAnimated(children);
    }

    /**
     * Removes every child with a fade-out as in {@link #removeAnimated(Node)}.
     * If {@link #animatedProperty() animated} is {@code false} or the pane is outside
     * a scene, all children are removed immediately.
     */
    public void clearAnimated() {
        exits.clearAnimated();
    }

    private boolean animationsActive() {
        return isAnimated() && getScene() != null && isAnimationDurationPositive();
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

    private double columnWidthOrDefault() {
        double value = getColumnWidth();
        return Double.isFinite(value) && value > 0.0 ? value : DEFAULT_COLUMN_WIDTH;
    }

    private double sanitizedHgap() {
        double g = getHgap();
        return Double.isFinite(g) ? g : DEFAULT_HGAP;
    }

    private double sanitizedVgap() {
        double g = getVgap();
        return Double.isFinite(g) ? g : DEFAULT_VGAP;
    }

    private double enterTranslateY() {
        return PaneRelayoutAnimator.enterOffset(sanitizedVgap());
    }

    // ==================== Breakpoint Profile ====================

    private final BreakpointSupport breakpointSupport = new BreakpointSupport(this);
    private final Map<RXBreakpoint, Integer> breakpointColumns = new EnumMap<>(RXBreakpoint.class);

    private final ObjectProperty<RXBreakpointProfile> breakpointProfile =
            new SimpleObjectProperty<>(this, "breakpointProfile", DEFAULT_BREAKPOINT_PROFILE) {
                @Override
                protected void invalidated() {
                    updateActiveBreakpoint();
                    requestLayout();
                }
            };

    /**
     * Breakpoint profile used to resolve the active breakpoint from the pane's
     * content width. Only the profile's breakpoint set and {@code resolve} are used;
     * its grid column count is ignored. A {@code null} value is not rejected; it
     * resolves to the default at the use site.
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
     * @param value the breakpoint profile, or {@code null} to fall back to the default
     */
    public final void setBreakpointProfile(RXBreakpointProfile value) {
        breakpointProfile.set(value);
    }

    private RXBreakpointProfile breakpointProfileOrDefault() {
        RXBreakpointProfile value = getBreakpointProfile();
        return value == null ? DEFAULT_BREAKPOINT_PROFILE : value;
    }

    // ==================== Active Breakpoint ====================

    private final ReadOnlyObjectWrapper<RXBreakpoint> activeBreakpoint =
            new ReadOnlyObjectWrapper<>(this, "activeBreakpoint");

    /**
     * Breakpoint resolved from the pane's current content width, or {@code null}
     * before the pane is given a width. Updated when the width, insets or profile
     * change. Drives the {@code :<name>} pseudo-class and can be observed for
     * breakpoint-dependent behavior.
     *
     * @return the active breakpoint property
     */
    public final ReadOnlyObjectProperty<RXBreakpoint> activeBreakpointProperty() {
        return activeBreakpoint.getReadOnlyProperty();
    }

    /**
     * Returns the active breakpoint.
     *
     * @return the active breakpoint, or {@code null} before the pane is given a width
     */
    public final RXBreakpoint getActiveBreakpoint() {
        return activeBreakpoint.get();
    }

    private void updateActiveBreakpoint() {
        double contentWidth = Math.max(0.0, getWidth() - snappedLeftInset() - snappedRightInset());
        RXBreakpoint breakpoint = breakpointSupport.update(breakpointProfileOrDefault(), contentWidth);
        if (!Objects.equals(activeBreakpoint.get(), breakpoint)) {
            activeBreakpoint.set(breakpoint);
        }
    }

    // ==================== Breakpoint Columns ====================

    /**
     * Sets the column count for a named breakpoint, overriding the
     * {@link #columnWidthProperty() columnWidth} auto-calculation. Overrides are
     * mobile-first: a value set at one breakpoint stays in effect for wider
     * breakpoints until another override replaces it. Passing
     * {@link #AUTO_COLUMNS} sets an explicit auto override that breaks the
     * cascade and restores columnWidth auto-calculation from that breakpoint up,
     * until a wider breakpoint sets a positive count again. Setting {@code null}
     * clears the override entirely so the breakpoint inherits.
     *
     * @param breakpoint the breakpoint tier (e.g. {@link RXBreakpoint#MD})
     * @param columns    a positive column count, {@link #AUTO_COLUMNS} for
     *                   explicit auto, or {@code null} to clear
     * @throws NullPointerException     if {@code breakpoint} is {@code null}
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setBreakpointColumns(RXBreakpoint breakpoint, Integer columns) {
        Objects.requireNonNull(breakpoint, "breakpoint cannot be null");
        if (columns != null && columns < 0) {
            throw new IllegalArgumentException("columns cannot be negative");
        }
        if (columns == null) {
            breakpointColumns.remove(breakpoint);
        } else {
            breakpointColumns.put(breakpoint, columns);
        }
        requestLayout();
    }

    /**
     * Returns the column count override for a breakpoint tier.
     *
     * @param breakpoint the breakpoint tier
     * @return the column count, or {@code null} if none is set
     * @throws NullPointerException if {@code breakpoint} is {@code null}
     */
    public final Integer getBreakpointColumns(RXBreakpoint breakpoint) {
        Objects.requireNonNull(breakpoint, "breakpoint cannot be null");
        return breakpointColumns.get(breakpoint);
    }

    /**
     * Sets the column count for the {@code xs} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setXs(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XS, columns);
    }

    /**
     * Returns the {@code xs} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXs() {
        return getBreakpointColumns(RXBreakpoint.XS);
    }

    /**
     * Sets the column count for the {@code sm} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setSm(Integer columns) {
        setBreakpointColumns(RXBreakpoint.SM, columns);
    }

    /**
     * Returns the {@code sm} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getSm() {
        return getBreakpointColumns(RXBreakpoint.SM);
    }

    /**
     * Sets the column count for the {@code md} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setMd(Integer columns) {
        setBreakpointColumns(RXBreakpoint.MD, columns);
    }

    /**
     * Returns the {@code md} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getMd() {
        return getBreakpointColumns(RXBreakpoint.MD);
    }

    /**
     * Sets the column count for the {@code lg} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setLg(Integer columns) {
        setBreakpointColumns(RXBreakpoint.LG, columns);
    }

    /**
     * Returns the {@code lg} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getLg() {
        return getBreakpointColumns(RXBreakpoint.LG);
    }

    /**
     * Sets the column count for the {@code xl} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setXl(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XL, columns);
    }

    /**
     * Returns the {@code xl} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXl() {
        return getBreakpointColumns(RXBreakpoint.XL);
    }

    /**
     * Sets the column count for the {@code xxl} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setXxl(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XXL, columns);
    }

    /**
     * Returns the {@code xxl} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXxl() {
        return getBreakpointColumns(RXBreakpoint.XXL);
    }

    /**
     * Sets the column count for the {@code xxxl} breakpoint.
     *
     * @param columns a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                auto, or {@code null} to clear the override
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setXxxl(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XXXL, columns);
    }

    /**
     * Returns the {@code xxxl} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXxxl() {
        return getBreakpointColumns(RXBreakpoint.XXXL);
    }

    // ==================== Actual Column Count ====================

    private final ReadOnlyIntegerWrapper actualColumnCount =
            new ReadOnlyIntegerWrapper(this, "actualColumnCount", 0);

    /**
     * Number of columns resolved during the most recent layout pass. This is a
     * read-only output, updated whenever the pane lays out its children.
     *
     * @return the actual column count property
     */
    public final ReadOnlyIntegerProperty actualColumnCountProperty() {
        return actualColumnCount.getReadOnlyProperty();
    }

    /**
     * Returns the column count resolved during the most recent layout pass.
     *
     * @return the actual column count, or {@code 0} before the first layout
     */
    public final int getActualColumnCount() {
        return actualColumnCount.get();
    }

    // ==================== Layout Cache ====================

    private double cachedWidth = -1.0;
    private double cachedSnapScale = -1.0;
    private LayoutMetrics cachedMetrics;

    // areaWidths holds each child's laid-out area width, the width its height was
    // measured at, so measure and layout never disagree on a child's slot.
    private record LayoutMetrics(Resolution resolution, List<Node> managed,
                                 double[] areaWidths, double[] blockHeights,
                                 MasonryLayoutEngine.Result result) {

        int columns() {
            return resolution.columns();
        }
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestLayout() {
        cachedWidth = -1.0;
        cachedMetrics = null;
        super.requestLayout();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        // Deliberately one column wide even under a forced columnCount: the minimum
        // is a usable-width floor (TilePane reports one tile the same way), not a
        // layout promise — squeezing below the forced track total only overflows
        // when fillWidth is disabled, and honoring the forced count here would
        // instead impose a surprise minimum on containers that clamp to minWidth.
        // Ceiled as the preferred width is: left a hair above its grid line, the minimum
        // of a pane preferring one column would exceed that preferred width.
        return PixelGrid.ceilX(this, snappedLeftInset() + snapSizeX(columnWidthOrDefault()) + snappedRightInset());
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        // A forced column count wins over prefColumns, mirroring the layout-time
        // priority, so the pane never reports a pref width its own layout would
        // then split into a different number of columns.
        int forced = getColumnCount();
        int columns = forced >= 1 ? forced : Math.max(1, getPrefColumns());
        int max = getMaxColumns();
        if (max > 0 && columns > max) {
            columns = max;
        }
        columns = Math.min(columns, MasonryColumns.MAX_RESOLVED_COLUMNS);
        double content = columns * snapSizeX(columnWidthOrDefault()) + (columns - 1) * snapSpaceX(sanitizedHgap());
        // Columns and gaps are on the grid already; snapping their sum as a size again can
        // add a device pixel at a fractional render scale.
        return PixelGrid.ceilX(this, snappedLeftInset() + content + snappedRightInset());
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        double contentWidth;
        if (width == -1) {
            contentWidth = computePrefWidth(-1) - snappedLeftInset() - snappedRightInset();
        } else {
            contentWidth = Math.max(0.0, width - snappedLeftInset() - snappedRightInset());
        }
        LayoutMetrics metrics = computeMetrics(contentWidth);
        // The content height adds up snapped blocks and gaps, as the width above does.
        return PixelGrid.ceilY(this, snappedTopInset() + metrics.result().contentHeight() + snappedBottomInset());
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        // Sampled before anything below can reach a listener: publishing the column count
        // notifies its listeners, and one of them may take the pane out of its scene.
        int sceneChangesAtStart = membership.sceneChanges();
        Scene scene = getScene();
        membership.beginPass();
        double left = snappedLeftInset();
        double top = snappedTopInset();
        double right = snappedRightInset();
        double bottom = snappedBottomInset();
        double contentWidth = Math.max(0.0, getWidth() - left - right);
        double contentHeight = Math.max(0.0, getHeight() - top - bottom);

        LayoutMetrics metrics = computeMetrics(contentWidth);
        if (actualColumnCount.get() != metrics.columns()) {
            actualColumnCount.set(metrics.columns());
        }

        Pos align = alignmentOrDefault();
        HPos hpos = align.getHpos();
        VPos vpos = align.getVpos();
        Resolution resolution = metrics.resolution();
        boolean fill = resolution.fillWidth();
        // Filled tracks already span the content width, so the alignment has no slack to
        // place; the few sub-pixel leftovers of the floored width stay at the trailing edge.
        // A right-aligned block measures from the floored content edge: the width need not
        // sit on the pixel grid, and a rounded offset would push the last column past it.
        double alignWidth = hpos == HPos.RIGHT ? PixelGrid.floor(contentWidth, snapScaleX()) : contentWidth;
        double xOffset = fill ? 0.0 : computeXOffset(alignWidth, resolution.usedWidth(), hpos);
        double yOffset = computeYOffset(contentHeight, metrics.result().contentHeight(), vpos);
        boolean animate = isAnimated() && membership.continuesIn(scene) && isAnimationDurationPositive();
        // With animation off and nothing in flight the animator pass would be a
        // no-op; skip the move bookkeeping entirely on this hot path.
        boolean collectMoves = animate || animator.hasActiveState();
        double enterOffset = enterTranslateY();
        List<Node> managed = metrics.managed();
        int[] startColumns = metrics.result().startColumns();
        double[] tops = metrics.result().tops();
        List<PaneRelayoutAnimator.Move> moves = collectMoves ? new ArrayList<>() : null;
        // Recorded on every animated-pane pass, the first layout included, so the
        // next pass always has a baseline to compare against.
        boolean resizeOnly = false;
        if (isAnimated()) {
            resizeOnly = resizeGate.isResizeOnly(getWidth(), ownPrefWidth(),
                    layoutStructure(metrics.columns(), managed, startColumns));
        } else {
            resizeGate.reset();
        }
        for (int i = 0, size = managed.size(); i < size; i++) {
            Node child = managed.get(i);
            // The children were taken before the column count was published; a listener on
            // it may have moved this one away or unmanaged it since.
            if (child.getParent() != this || !child.isManaged()) {
                continue;
            }
            Insets margin = getMargin(child);
            double areaWidth = metrics.areaWidths()[i];
            double areaHeight = metrics.blockHeights()[i];
            double x = left + columnX(resolution, xOffset, startColumns[i]);
            double y = top + yOffset + tops[i];

            // FLIP: record the current on-screen position before relocating, so the
            // animator can invert the move and tween translate back to its resting value.
            // A child removed and put back since the last pass has had its translate given
            // back; where it showed when removed is where its glide goes on from.
            double oldVisualX = 0.0;
            double oldVisualY = 0.0;
            PassMembership.Shown shownWhenRemoved = null;
            if (collectMoves) {
                shownWhenRemoved = membership.shownWhenRemoved(child);
                oldVisualX = shownWhenRemoved != null
                        ? shownWhenRemoved.x() : child.getLayoutX() + child.getTranslateX();
                oldVisualY = shownWhenRemoved != null
                        ? shownWhenRemoved.y() : child.getLayoutY() + child.getTranslateY();
            }
            // Recorded before any skip: every pass in a scene, the first and the
            // resize-only ones included, sets who the next pass may glide.
            membership.laidOut(child);
            layoutInSlot(child, x, y, areaWidth, areaHeight, margin, fill, hpos);
            if (!collectMoves) {
                continue;
            }
            if (resizeOnly) {
                animator.keepInFlight(moves, child);
                continue;
            }
            // A new child may still have a layout position from a different parent.
            if (shownWhenRemoved == null && !membership.wasLaidOut(child)) {
                if (membership.isEntering(child)) {
                    animator.addEnterMove(moves, child, 0.0, enterOffset, true);
                }
                continue;
            }
            if (shownWhenRemoved != null && shownWhenRemoved.fading()) {
                // Removed mid-fade and put back: the removal gave the opacity back, so the
                // fade goes on from where it showed.
                animator.addResumedMove(moves, child, oldVisualX, oldVisualY, shownWhenRemoved.opacity());
            } else {
                animator.addRelayoutMove(moves, child, oldVisualX, oldVisualY);
            }
        }
        if (collectMoves && membership.sceneChanges() == sceneChangesAtStart) {
            // Laying a child out can reach a listener that moves another child away or
            // turns animation off while this pass runs: only children still laid out here
            // move, and only while the pane still animates.
            moves.removeIf(move -> move.node().getParent() != this || !move.node().isManaged());
            animator.runRelayout(moves, animate && animationsActive(), getAnimationDuration(),
                    interpolatorOrDefault());
        }
        // Publishing the column count, laying a child out, or starting a glide (which writes
        // translate) can reach a listener that takes the pane out of its scene while this
        // pass runs. The scene listener stops only what it can see then: stop what this
        // pass started after it, and let nothing from the pass count as laid out there.
        if (membership.sceneChanges() != sceneChangesAtStart) {
            animator.stopAll();
            membership.forget();
            return;
        }
        membership.endPass(scene);
    }

    // The preferred width the pane computes from its own inputs. An explicit prefWidth
    // is left out: one bound to the parent's width follows a resize and must not
    // count as the pane changing itself. Without one, prefWidth(-1) is the computed
    // value and comes from the layout cache.
    private double ownPrefWidth() {
        return getPrefWidth() == USE_COMPUTED_SIZE ? prefWidth(-1.0) : computePrefWidth(-1.0);
    }

    // Column count plus each child's start column: widths, gaps and heights are left
    // out, so a pure resize leaves it equal while a column change or a card moving to
    // another column does not.
    private List<Object> layoutStructure(int columns, List<Node> managed, int[] startColumns) {
        List<Object> structure = new ArrayList<>(2 * managed.size() + 1);
        structure.add(columns);
        for (int i = 0; i < managed.size(); i++) {
            Node child = managed.get(i);
            // The children were taken before the column count was published; a listener
            // may have removed one since, and the gate keeps what it records.
            if (child.getParent() != this || !child.isManaged()) {
                continue;
            }
            structure.add(child);
            structure.add(startColumns[i]);
        }
        return structure;
    }

    private LayoutMetrics computeMetrics(double contentWidth) {
        if (cachedMetrics != null && contentWidth == cachedWidth && snapScaleX() == cachedSnapScale) {
            return cachedMetrics;
        }

        double snapScale = snapScaleX();
        Resolution resolution = resolveColumns(contentWidth, snapScale);
        int columns = resolution.columns();

        List<Node> managed = getManagedChildren();
        int count = managed.size();
        int[] spans = new int[count];
        double[] areaWidths = new double[count];
        double[] blockHeights = new double[count];
        for (int i = 0; i < count; i++) {
            spans[i] = clampColumnSpan(childColumnSpan(managed.get(i)), columns);
        }
        // The column choice ignores a child's own height, so each child is measured once
        // its columns are known, at the width it is laid out at.
        MasonryLayoutEngine.Result result = MasonryLayoutEngine.place(columns,
                snapSpaceY(sanitizedVgap()), spans, (index, startColumn, span) -> {
                    Node child = managed.get(index);
                    areaWidths[index] = areaWidth(resolution, startColumn, span);
                    blockHeights[index] = computeChildBlockHeight(child, areaWidths[index], getMargin(child),
                            resolution.fillWidth());
                    return blockHeights[index];
                });

        LayoutMetrics metrics = new LayoutMetrics(resolution, managed, areaWidths, blockHeights, result);
        cachedWidth = contentWidth;
        cachedSnapScale = snapScale;
        cachedMetrics = metrics;
        return metrics;
    }

    // A node-based pane has no scrollbar, so the breakpoint-driving width and the
    // track-driving width are the same content width.
    private Resolution resolveColumns(double contentWidth, double snapScale) {
        return MasonryColumns.resolve(contentWidth, contentWidth, getColumnCount(),
                snapSizeX(columnWidthOrDefault()), snapSpaceX(sanitizedHgap()),
                getMaxColumns(), isFillWidth(), breakpointProfileOrDefault(),
                breakpointColumns, snapScale);
    }

    // Filled columns take their snapped edges from the resolution, so a spanning child
    // runs from its first column's left edge to its last column's right edge and none
    // passes the content width. Fixed-width columns keep the continuous geometry; a
    // child's position and width are snapped when it is laid out in its slot.
    private static double columnX(Resolution resolution, double xOffset, int column) {
        if (resolution.fillWidth()) {
            return resolution.columnX(0.0, column);
        }
        return xOffset + column * (resolution.trackWidth() + resolution.hgap());
    }

    private static double areaWidth(Resolution resolution, int startColumn, int span) {
        if (resolution.fillWidth()) {
            return resolution.spanWidth(0.0, startColumn, span);
        }
        return span * resolution.trackWidth() + (span - 1) * resolution.hgap();
    }

    // The render scale column edges snap to: the window's, 1 before the pane is in a
    // window, or 0 when it does not snap to pixels.
    private double snapScaleX() {
        if (!isSnapToPixel()) {
            return 0.0;
        }
        Scene scene = getScene();
        Window window = scene == null ? null : scene.getWindow();
        double scale = window == null ? 1.0 : window.getRenderScaleX();
        return Double.isFinite(scale) && scale > 0.0 ? scale : 1.0;
    }

    private int childColumnSpan(Node child) {
        Integer span = getColumnSpan(child);
        return span == null ? DEFAULT_COLUMN_SPAN : span;
    }

    private int clampColumnSpan(int span, int columns) {
        if (span < 1) {
            return 1;
        }
        if (span > columns) {
            return columns;
        }
        return span;
    }

    private double computeChildBlockHeight(Node child, double areaWidth, Insets margin, boolean fillWidth) {
        double marginTop = topSpace(margin);
        double marginBottom = bottomSpace(margin);
        double slotWidth = areaWidth - leftSpace(margin) - rightSpace(margin);
        double childHeight;
        if (child.isResizable()) {
            // Only a horizontal content bias makes height depend on width; for a
            // vertical or null bias, measure at -1 so the result matches what the
            // child is given in its slot (height is the independent axis). A biased
            // child is measured at exactly the width it is given there: one that wraps
            // its content decides its rows by a strict comparison, and a width a
            // rounding error apart can cost it a row its block would not hold.
            double heightHint = child.getContentBias() == Orientation.HORIZONTAL
                    ? fittedWidth(child, slotWidth, -1.0, fillWidth)
                    : -1.0;
            childHeight = RXMath.clamp(child.prefHeight(heightHint), child.minHeight(heightHint),
                    child.maxHeight(heightHint));
        } else {
            childHeight = child.getLayoutBounds().getHeight();
        }
        if (!Double.isFinite(childHeight) || childHeight < 0.0) {
            childHeight = 0.0;
        }
        // Negative margins are valid in JavaFX, so the block (margins + height) can
        // go negative; clamp it so the engine never receives a negative extent.
        return Math.max(0.0, marginTop + snapSizeY(childHeight) + marginBottom);
    }

    // Sizes and places a child in its slot as layoutInArea does without fillHeight and top
    // aligned, except for how the size is snapped. A slot is on the pixel grid already,
    // and at fractional scales JavaFX 17 ceils such a width a whole device pixel wider:
    // the child would run past its slot. Resizing it back afterwards would change its
    // width twice on every pass, and a child that follows its width at once, as a wrapping
    // label does, would ask for another layout from inside each pass, so the pane would
    // lay out on every pulse. The width is ceiled with the grid's tolerance instead and
    // set once; only a minimum width above the slot takes a child past it. The height is
    // snapped on the vertical grid, as the child's block is: JavaFX 17 snaps it with the
    // horizontal scale, which leaves a child off its block where the two scales differ.
    private void layoutInSlot(Node child, double areaX, double areaY, double areaWidth, double areaHeight,
                              Insets margin, boolean fillWidth, HPos hpos) {
        if (child.isResizable()) {
            double slotWidth = areaWidth - leftSpace(margin) - rightSpace(margin);
            double slotHeight = areaHeight - topSpace(margin) - bottomSpace(margin);
            Orientation bias = child.getContentBias();
            double width;
            double height;
            if (bias == Orientation.VERTICAL) {
                height = boundedHeight(child, slotHeight, -1.0);
                width = fittedWidth(child, slotWidth, height, fillWidth);
            } else {
                width = fittedWidth(child, slotWidth, -1.0, fillWidth);
                // Asked at the width it is given, as its block height was.
                height = boundedHeight(child, slotHeight, bias == Orientation.HORIZONTAL ? width : -1.0);
            }
            child.resize(width, snapSizeY(height));
        }
        positionInArea(child, areaX, areaY, areaWidth, areaHeight, -1.0, margin, hpos, VPos.TOP, isSnapToPixel());
    }

    // The width of a child in its slot: the slot, or in fixed-width columns no more than
    // the child's preferred width, within the child's own bounds, on the pixel grid.
    // Ceiling then clamping equals clamping then ceiling, but each side ceils its own way:
    // the slot adds up grid values and is ceiled with the grid's tolerance, while a size of
    // the child's own takes at least a device pixel. That size is ceiled with the tolerance
    // too: a container's is often a sum of snapped sizes itself, and ceiled as Region does
    // it would come out a device pixel wider than the parts it adds up.
    private double fittedWidth(Node child, double slotWidth, double heightHint, boolean fillWidth) {
        double wanted = PixelGrid.ceilX(this, slotWidth);
        if (!fillWidth) {
            wanted = Math.min(wanted, PixelGrid.ceilSizeX(this, child.prefWidth(heightHint)));
        }
        return RXMath.clamp(wanted, PixelGrid.ceilSizeX(this, child.minWidth(heightHint)),
                PixelGrid.ceilSizeX(this, child.maxWidth(heightHint)));
    }

    private static double boundedHeight(Node child, double slotHeight, double widthHint) {
        return RXMath.clamp(Math.min(slotHeight, child.prefHeight(widthHint)), child.minHeight(widthHint),
                child.maxHeight(widthHint));
    }

    private double computeXOffset(double width, double contentWidth, HPos hpos) {
        switch (hpos) {
            case CENTER:
                return Math.max(0.0, (width - contentWidth) / 2.0);
            case RIGHT:
                return Math.max(0.0, width - contentWidth);
            case LEFT:
                return 0.0;
            default:
                throw new AssertionError("Unhandled HPos: " + hpos);
        }
    }

    private double computeYOffset(double height, double contentHeight, VPos vpos) {
        switch (vpos) {
            case BASELINE:
            case TOP:
                return 0.0;
            case CENTER:
                return Math.max(0.0, (height - contentHeight) / 2.0);
            case BOTTOM:
                return Math.max(0.0, height - contentHeight);
            default:
                throw new AssertionError("Unhandled VPos: " + vpos);
        }
    }

    private double leftSpace(Insets margin) {
        return margin == null ? 0.0 : snapSpaceX(margin.getLeft());
    }

    private double rightSpace(Insets margin) {
        return margin == null ? 0.0 : snapSpaceX(margin.getRight());
    }

    private double topSpace(Insets margin) {
        return margin == null ? 0.0 : snapSpaceY(margin.getTop());
    }

    private double bottomSpace(Insets margin) {
        return margin == null ? 0.0 : snapSpaceY(margin.getBottom());
    }

    // ==================== CSS ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXMasonryPane, Number> COLUMN_WIDTH =
                new CssMetaData<>("-rx-column-width",
                        SizeConverter.getInstance(), DEFAULT_COLUMN_WIDTH) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.columnWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Number>) node.columnWidthProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Number> HGAP =
                new CssMetaData<>("-fx-hgap",
                        SizeConverter.getInstance(), DEFAULT_HGAP) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.hgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Number>) node.hgapProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Number> VGAP =
                new CssMetaData<>("-fx-vgap",
                        SizeConverter.getInstance(), DEFAULT_VGAP) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.vgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Number>) node.vgapProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Number> COLUMN_COUNT =
                new CssMetaData<>("-rx-column-count",
                        SizeConverter.getInstance(), DEFAULT_COLUMN_COUNT) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.columnCount.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Number>) node.columnCountProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Number> PREF_COLUMNS =
                new CssMetaData<>("-fx-pref-columns",
                        SizeConverter.getInstance(), DEFAULT_PREF_COLUMNS) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.prefColumns.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Number>) node.prefColumnsProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Number> MAX_COLUMNS =
                new CssMetaData<>("-rx-max-columns",
                        SizeConverter.getInstance(), DEFAULT_MAX_COLUMNS) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.maxColumns.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Number>) node.maxColumnsProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Boolean> FILL_WIDTH =
                new CssMetaData<>("-rx-fill-width",
                        BooleanConverter.getInstance(), DEFAULT_FILL_WIDTH) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.fillWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Boolean>) node.fillWidthProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Pos> ALIGNMENT =
                new CssMetaData<>("-fx-alignment",
                        new EnumConverter<>(Pos.class), DEFAULT_ALIGNMENT) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.alignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Pos> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Pos>) node.alignmentProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated",
                        BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXMasonryPane, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration",
                        DurationConverter.getInstance(), DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXMasonryPane node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXMasonryPane node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Pane.getClassCssMetaData());
            styleables.add(COLUMN_WIDTH);
            styleables.add(HGAP);
            styleables.add(VGAP);
            styleables.add(COLUMN_COUNT);
            styleables.add(PREF_COLUMNS);
            styleables.add(MAX_COLUMNS);
            styleables.add(FILL_WIDTH);
            styleables.add(ALIGNMENT);
            styleables.add(ANIMATED);
            styleables.add(ANIMATION_DURATION);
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

    /**
     * Returns the CSS metadata associated with this instance.
     *
     * @return the CSS metadata
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }
}
