package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.utils.RXMath;

import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.DoublePropertyBase;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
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
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * An enhanced {@link javafx.scene.layout.FlowPane} that lays managed children out in runs
 * which wrap at the pane's boundary, and — unlike {@code FlowPane} — aligns the whole
 * content block <em>once</em> ({@link #alignmentProperty() alignment}) and then aligns each
 * run inside that block by a separate per-run alignment. A
 * {@linkplain Orientation#HORIZONTAL horizontal} flow (the default) wraps rows at the
 * width; a {@linkplain Orientation#VERTICAL vertical} flow wraps columns at the height.
 *
 * <p>This decoupling lets a short last run stay at the block's leading edge instead of
 * being centered on its own as in FlowPane. Setting
 * {@code alignment = Pos.TOP_CENTER} with {@code rowHalignment = HPos.LEFT}, a horizontal
 * 7-card / 3-column flow renders
 * <pre>
 *   [1][2][3]
 *   [4][5][6]
 *   [7]          &lt;- stays LEFT inside a centered content block, not self-centered
 * </pre>
 * FlowPane centers each run independently against the inside size, so the lone last run
 * drifts to the middle; RXFlowPane centers the bounding block of all runs once and lays
 * each run out at the block's leading edge. A vertical flow mirrors this with
 * {@code columnValignment}.
 *
 * <h2>Alignment model</h2>
 *
 * <p>Alignment is split into three orthogonal layers. {@code alignment} ({@link Pos})
 * positions the whole block within the pane on both axes. The other two layers are
 * direction-specific — only the pair matching the current orientation has any effect:</p>
 *
 * <table border="1">
 * <caption>Per-direction alignment</caption>
 * <tr><td></td><th scope="col">run within the block (main axis)</th>
 *     <th scope="col">item within its run (cross axis)</th></tr>
 * <tr><th scope="row">horizontal</th>
 *     <td>{@link #rowHalignmentProperty() rowHalignment} (HPos)</td>
 *     <td>{@link #rowValignmentProperty() rowValignment} (VPos)</td></tr>
 * <tr><th scope="row">vertical</th>
 *     <td>{@link #columnValignmentProperty() columnValignment} (VPos)</td>
 *     <td>{@link #columnHalignmentProperty() columnHalignment} (HPos)</td></tr>
 * </table>
 *
 * <p>The <em>run-within-block</em> layer (rowHalignment / columnValignment) is the one
 * FlowPane lacks: it and folds the main axis into its {@code alignment} as a per-run offset.
 * The <em>item-within-run</em> layer (rowValignment / columnHalignment) matches FlowPane's
 * properties of the same name.</p>
 *
 * <h2>Relationship to {@code FlowPane.alignment}</h2>
 *
 * <p>{@code alignment} shares its name with
 * {@link javafx.scene.layout.FlowPane#alignmentProperty()} but differs on the
 * <em>main-axis</em> component: FlowPane applies it per run;
 * RXFlowPane applies it to the whole block once. The cross-axis component is identical
 * (whole block in both). FlowPane's run alignment is reproducible as an opt-in special
 * case: for a horizontal flow, {@code alignment = X} together with
 * {@code rowHalignment = X.getHpos()} aligns every run as
 * {@code FlowPane.alignment = X} does — the block offset and the run-in-block offset compose to
 * the per-run offset (the block extent cancels) — and choosing {@code rowHalignment = LEFT}
 * instead keeps a short last run at the block's leading edge. A vertical flow reproduces FlowPane the same way through
 * {@code columnValignment}.</p>
 *
 * <p>The equivalence covers the alignment rules, not every coordinate. Children are never
 * stretched to fill their run (see below), and a right- or bottom-aligned block ends at or
 * inside the trailing content edge even when that edge is off the device pixel grid, where
 * FlowPane can overhang it by a fraction of a pixel.</p>
 *
 * <p>The default {@code alignment} is {@link Pos#TOP_LEFT}, matching {@code FlowPane} and
 * the wider JavaFX layout convention: at its defaults an RXFlowPane aligns runs and items
 * like a {@code FlowPane} (a short last run looks the same until the block leaves the
 * leading edge). To see the difference, center the block on the flow's main axis —
 * {@code alignment = TOP_CENTER} for a horizontal flow, {@code alignment = CENTER_LEFT} for
 * a vertical one — while keeping the run-within-block alignment at the leading edge
 * ({@code rowHalignment = LEFT} / {@code columnValignment = TOP}, the defaults).</p>
 *
 * <h2>Other behavior</h2>
 *
 * <ul>
 * <li>Each child is laid out at its own preferred size, clamped to its minimum and maximum
 *     (no uniform tiles; this is an enhanced FlowPane, not a grid). Unlike
 *     {@code FlowPane}, a child is never stretched to fill its run: FlowPane grows a child
 *     whose maximum allows it (a {@code StackPane} or {@code VBox} card, say) to the run's
 *     height in a horizontal flow and to its width in a vertical one, whereas here the
 *     child keeps its preferred size and {@code rowValignment} / {@code columnHalignment}
 *     position it within the run. A {@code BASELINE} run may cap a child without a text
 *     baseline; see {@link #rowValignmentProperty()}.</li>
 * <li>{@link #getContentBias()} follows the orientation: height-for-width when horizontal,
 *     width-for-height when vertical. Max width/height stay unbounded so the block has room
 *     to align.</li>
 * <li>{@link #rowValignmentProperty() rowValignment} may be {@link VPos#BASELINE} — a
 *     horizontal flow has a real per-item text baseline. A vertical flow has none, so its
 *     item alignment is {@code columnHalignment} (an {@link HPos}); a {@code BASELINE}
 *     value of any vertical positioning input degenerates to {@link VPos#TOP}.</li>
 * <li>{@link #prefWrapLengthProperty() prefWrapLength} is the preferred wrap length along
 *     the main axis (width when horizontal, height when vertical), used for preferred-size
 *     computation only; the live wrap tracks the pane's actual main-axis size.</li>
 * <li>Only managed children take part in layout.</li>
 * </ul>
 *
 * <p>Direct changes to {@link #getChildren()} show new children in place and remove
 * old ones immediately. Use {@link #addAnimated(Node)} or {@link #addAllAnimated(Collection)}
 * to fade new children in. Children that stay can still glide to their new positions.</p>
 */
public class RXFlowPane extends Pane {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-flow-pane";
    private static final String MARGIN_CONSTRAINT = "rx-flow-pane-margin";
    private static final Orientation DEFAULT_ORIENTATION = Orientation.HORIZONTAL;
    private static final double DEFAULT_HGAP = 0.0;
    private static final double DEFAULT_VGAP = 0.0;
    private static final Pos DEFAULT_ALIGNMENT = Pos.TOP_LEFT;
    private static final HPos DEFAULT_ROW_HALIGNMENT = HPos.LEFT;
    private static final VPos DEFAULT_ROW_VALIGNMENT = VPos.CENTER;
    private static final VPos DEFAULT_COLUMN_VALIGNMENT = VPos.TOP;
    private static final HPos DEFAULT_COLUMN_HALIGNMENT = HPos.LEFT;
    private static final double DEFAULT_PREF_WRAP_LENGTH = 400.0;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);
    private static final Interpolator DEFAULT_ANIMATION_INTERPOLATOR = Interpolator.EASE_BOTH;

    // ==================== Constraints ====================

    /**
     * Sets the margin around a child. Setting {@code null} removes the
     * constraint.
     *
     * @param child the child node
     * @param value the margin, or {@code null} to remove
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static void setMargin(Node child, Insets value) {
        setConstraint(child, MARGIN_CONSTRAINT, value);
    }

    /**
     * Returns the margin around a child, or {@code null} if none is set.
     *
     * @param child the child node
     * @return the margin, or {@code null}
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static Insets getMargin(Node child) {
        return (Insets) getConstraint(child, MARGIN_CONSTRAINT);
    }

    /**
     * Removes all RXFlowPane constraints from a child.
     *
     * @param child the child node
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static void clearConstraints(Node child) {
        setMargin(child, null);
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
    // Who the previous pass laid out: only those children glide.
    private final PassMembership membership = new PassMembership();
    private final ChildEntrances entrances = new ChildEntrances(this, this::animationsActive);
    // A leaving child drifts up by the entrance offset while it fades.
    private final ChildExits exits = new ChildExits(this, animator, this::animationsActive,
            this::getAnimationDuration, this::interpolatorOrDefault,
            () -> -PaneRelayoutAnimator.enterOffset(snapSpaceY(vgapOrDefault())));

    // A child the change keeps in the list (setAll keeping it) never left: its glide goes
    // on untouched.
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
     * Creates an empty RXFlowPane.
     */
    public RXFlowPane() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        getChildren().addListener(childrenListener);
        // Region only re-lays out the parent on a snapToPixel change, and the runs are
        // cached per wrap length, so without this they would keep the old snapped sizes.
        snapToPixelProperty().addListener((obs, oldValue, newValue) -> requestLayout());
        // Neither is Region re-laid out when the render scale changes; the cached runs and
        // Region's cached preferred size would keep the old scale.
        new RenderScaleWatch(this, this::requestLayout);
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            membership.sceneChanged(newScene);
            if (newScene == null) {
                animator.stopAll();
                resizeGate.reset();
            }
        });
    }

    /**
     * Creates an RXFlowPane with the given children.
     *
     * @param children the initial children
     */
    public RXFlowPane(Node... children) {
        this();
        getChildren().addAll(children);
    }

    /**
     * Creates an RXFlowPane with the given gaps.
     *
     * @param hgap the horizontal gap between items in a run
     * @param vgap the vertical gap between runs
     */
    public RXFlowPane(double hgap, double vgap) {
        this();
        setHgap(hgap);
        setVgap(vgap);
    }

    /**
     * Creates an RXFlowPane with the given gaps and children.
     *
     * @param hgap     the horizontal gap between items in a run
     * @param vgap     the vertical gap between runs
     * @param children the initial children
     */
    public RXFlowPane(double hgap, double vgap, Node... children) {
        this(hgap, vgap);
        getChildren().addAll(children);
    }

    /**
     * Creates an RXFlowPane with the given orientation.
     *
     * @param orientation the flow orientation
     */
    public RXFlowPane(Orientation orientation) {
        this();
        setOrientation(orientation);
    }

    /**
     * Creates an RXFlowPane with the given orientation and children.
     *
     * @param orientation the flow orientation
     * @param children    the initial children
     */
    public RXFlowPane(Orientation orientation, Node... children) {
        this(orientation);
        getChildren().addAll(children);
    }

    /**
     * Creates an RXFlowPane with the given orientation and gaps.
     *
     * @param orientation the flow orientation
     * @param hgap        the horizontal gap
     * @param vgap        the vertical gap
     */
    public RXFlowPane(Orientation orientation, double hgap, double vgap) {
        this(orientation);
        setHgap(hgap);
        setVgap(vgap);
    }

    /**
     * Creates an RXFlowPane with the given orientation, gaps and children.
     *
     * @param orientation the flow orientation
     * @param hgap        the horizontal gap
     * @param vgap        the vertical gap
     * @param children    the initial children
     */
    public RXFlowPane(Orientation orientation, double hgap, double vgap, Node... children) {
        this(orientation, hgap, vgap);
        getChildren().addAll(children);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Orientation ====================

    private final ObjectProperty<Orientation> orientation =
            new StyleableObjectProperty<>(DEFAULT_ORIENTATION) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, Orientation> getCssMetaData() {
                    return StyleableProperties.ORIENTATION;
                }

                @Override
                public Object getBean() {
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "orientation";
                }
            };

    /**
     * Flow orientation. {@link Orientation#HORIZONTAL} (the default) flows items into
     * rows that wrap at the pane's width; {@link Orientation#VERTICAL} flows them into
     * columns that wrap at the pane's height. Changing it flips
     * {@link #getContentBias()} and rebuilds the runs. A {@code null} value is not
     * rejected; it resolves to the default ({@link Orientation#HORIZONTAL}) at the use
     * site.
     *
     * @return the orientation property
     */
    public final ObjectProperty<Orientation> orientationProperty() {
        return orientation;
    }

    /**
     * Returns the orientation.
     *
     * @return the orientation
     */
    public final Orientation getOrientation() {
        return orientation.get();
    }

    /**
     * Sets the orientation.
     *
     * @param value the orientation
     */
    public final void setOrientation(Orientation value) {
        orientation.set(value);
    }

    private Orientation orientationOrDefault() {
        Orientation value = getOrientation();
        return value != null ? value : DEFAULT_ORIENTATION;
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
            return RXFlowPane.this;
        }

        @Override
        public String getName() {
            return "hgap";
        }
    };

    /**
     * Horizontal gap between adjacent items within a run. Negative values are
     * accepted (items overlap); non-finite values resolve to {@code 0} at the
     * use site.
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

    private double hgapOrDefault() {
        double value = getHgap();
        return Double.isFinite(value) ? value : DEFAULT_HGAP;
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
            return RXFlowPane.this;
        }

        @Override
        public String getName() {
            return "vgap";
        }
    };

    /**
     * Vertical gap between adjacent runs. Negative values are accepted (runs
     * overlap); non-finite values resolve to {@code 0} at the use site.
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

    private double vgapOrDefault() {
        double value = getVgap();
        return Double.isFinite(value) ? value : DEFAULT_VGAP;
    }

    // ==================== Alignment ====================

    private final ObjectProperty<Pos> alignment =
            new StyleableObjectProperty<>(DEFAULT_ALIGNMENT) {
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
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "alignment";
                }
            };

    /**
     * Alignment of the whole content block (the bounding box of all runs) within
     * the pane's inside area, applied once on both axes. The default is
     * {@link Pos#TOP_LEFT}, matching {@link javafx.scene.layout.FlowPane}: at the
     * defaults the block is pinned to the top-left and a short last run looks as in FlowPane.
     * Centering the block on the flow's main axis is what makes the difference visible —
     * each run then stays at the block's leading edge (see
     * {@link #rowHalignmentProperty()} / {@link #columnValignmentProperty()}). The
     * content block has no baseline, so a vertical {@link VPos#BASELINE} component is
     * treated as {@link VPos#TOP} (e.g. {@code BASELINE_LEFT} behaves like
     * {@code TOP_LEFT}); per-item baseline alignment within a run is
     * {@link #rowValignmentProperty()}. A {@code null} value is not rejected; it
     * resolves to the default ({@link Pos#TOP_LEFT}) at the use site.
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
     * @param value the alignment
     */
    public final void setAlignment(Pos value) {
        alignment.set(value);
    }

    private Pos alignmentOrDefault() {
        Pos value = getAlignment();
        return value != null ? value : DEFAULT_ALIGNMENT;
    }

    // ==================== Row halignment ====================

    private final ObjectProperty<HPos> rowHalignment =
            new StyleableObjectProperty<>(DEFAULT_ROW_HALIGNMENT) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, HPos> getCssMetaData() {
                    return StyleableProperties.ROW_HALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "rowHalignment";
                }
            };

    /**
     * Horizontal alignment of each run <em>within the content block</em>,
     * relative to the content-block width (not the pane's inside width). With
     * {@link HPos#LEFT} (the default) a short last row stays at the block's left
     * edge instead of being centered by itself. Ignored for a vertical flow. A
     * {@code null} value is not rejected; it resolves to the default
     * ({@link HPos#LEFT}) at the use site.
     *
     * @return the row-halignment property
     */
    public final ObjectProperty<HPos> rowHalignmentProperty() {
        return rowHalignment;
    }

    /**
     * Returns the row halignment.
     *
     * @return the row halignment
     */
    public final HPos getRowHalignment() {
        return rowHalignment.get();
    }

    /**
     * Sets the row halignment.
     *
     * @param value the row halignment
     */
    public final void setRowHalignment(HPos value) {
        rowHalignment.set(value);
    }

    private HPos rowHalignmentOrDefault() {
        HPos value = getRowHalignment();
        return value != null ? value : DEFAULT_ROW_HALIGNMENT;
    }

    // ==================== Row valignment ====================

    private final ObjectProperty<VPos> rowValignment =
            new StyleableObjectProperty<>(DEFAULT_ROW_VALIGNMENT) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, VPos> getCssMetaData() {
                    return StyleableProperties.ROW_VALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "rowValignment";
                }
            };

    /**
     * Vertical alignment of each child within its run's height. {@link VPos#CENTER}
     * (the default, matching {@code FlowPane}) centers each item in its run.
     * {@link VPos#BASELINE} aligns items by their text baseline. A child without a
     * real baseline (its {@code getBaselineOffset()} reports
     * {@link Node#BASELINE_OFFSET_SAME_AS_HEIGHT}, e.g. a plain container) is placed
     * with its bottom edge on the shared baseline, and its bottom margin is not
     * reserved in a baseline run; unlike {@code FlowPane} such a child is not
     * stretched to fill the run height (it is capped at the run's above-baseline
     * extent). Ignored for a vertical flow. A {@code null} value is not rejected; it
     * resolves to the default ({@link VPos#CENTER}) at the use site.
     *
     * @return the row-valignment property
     */
    public final ObjectProperty<VPos> rowValignmentProperty() {
        return rowValignment;
    }

    /**
     * Returns the row valignment.
     *
     * @return the row valignment
     */
    public final VPos getRowValignment() {
        return rowValignment.get();
    }

    /**
     * Sets the row valignment.
     *
     * @param value the row valignment
     */
    public final void setRowValignment(VPos value) {
        rowValignment.set(value);
    }

    private VPos rowValignmentOrDefault() {
        VPos value = getRowValignment();
        return value != null ? value : DEFAULT_ROW_VALIGNMENT;
    }

    // ==================== Column valignment ====================

    private final ObjectProperty<VPos> columnValignment =
            new StyleableObjectProperty<>(DEFAULT_COLUMN_VALIGNMENT) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, VPos> getCssMetaData() {
                    return StyleableProperties.COLUMN_VALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "columnValignment";
                }
            };

    /**
     * Vertical alignment of each column <em>within the content block</em> in a vertical
     * flow, relative to the content-block height. With {@link VPos#TOP} (the default) a
     * short last column stays at the block's top edge instead of being centered by
     * itself — the vertical-flow mirror of {@link #rowHalignmentProperty()}. Ignored for
     * a horizontal flow. The content block has no baseline, so {@link VPos#BASELINE} is
     * treated as {@link VPos#TOP}. A {@code null} value is not rejected; it resolves to
     * the default ({@link VPos#TOP}) at the use site.
     *
     * @return the column-valignment property
     */
    public final ObjectProperty<VPos> columnValignmentProperty() {
        return columnValignment;
    }

    /**
     * Returns the column valignment.
     *
     * @return the column valignment
     */
    public final VPos getColumnValignment() {
        return columnValignment.get();
    }

    /**
     * Sets the column valignment.
     *
     * @param value the column valignment
     */
    public final void setColumnValignment(VPos value) {
        columnValignment.set(value);
    }

    private VPos columnValignmentOrDefault() {
        VPos value = getColumnValignment();
        return value != null ? value : DEFAULT_COLUMN_VALIGNMENT;
    }

    // ==================== Column halignment ====================

    private final ObjectProperty<HPos> columnHalignment =
            new StyleableObjectProperty<>(DEFAULT_COLUMN_HALIGNMENT) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, HPos> getCssMetaData() {
                    return StyleableProperties.COLUMN_HALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "columnHalignment";
                }
            };

    /**
     * Horizontal alignment of each child within its column's width in a vertical flow.
     * {@link HPos#LEFT} (the default) lines the items up along the left of each column —
     * the vertical-flow mirror of {@link #rowValignmentProperty()}. Ignored for a
     * horizontal flow. A {@code null} value is not rejected; it resolves to the default
     * ({@link HPos#LEFT}) at the use site.
     *
     * @return the column-halignment property
     */
    public final ObjectProperty<HPos> columnHalignmentProperty() {
        return columnHalignment;
    }

    /**
     * Returns the column halignment.
     *
     * @return the column halignment
     */
    public final HPos getColumnHalignment() {
        return columnHalignment.get();
    }

    /**
     * Sets the column halignment.
     *
     * @param value the column halignment
     */
    public final void setColumnHalignment(HPos value) {
        columnHalignment.set(value);
    }

    private HPos columnHalignmentOrDefault() {
        HPos value = getColumnHalignment();
        return value != null ? value : DEFAULT_COLUMN_HALIGNMENT;
    }

    // ==================== Preferred wrap length ====================

    private final DoubleProperty prefWrapLength = new DoublePropertyBase(DEFAULT_PREF_WRAP_LENGTH) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public Object getBean() {
            return RXFlowPane.this;
        }

        @Override
        public String getName() {
            return "prefWrapLength";
        }
    };

    /**
     * Preferred wrap length along the flow's main axis — the width for a horizontal flow,
     * the height for a vertical one — used when computing the pane's preferred size only.
     * Like {@link javafx.scene.layout.FlowPane#prefWrapLengthProperty()}, it does
     * <em>not</em> control the actual wrapping at layout time; the real wrap boundary is
     * the main-axis size the parent gives this pane. It exists so an unconstrained pane
     * reports a sane preferred main-axis size instead of one giant run. A non-finite
     * value resolves to the default when the preferred size is computed.
     *
     * @return the preferred-wrap-length property
     */
    public final DoubleProperty prefWrapLengthProperty() {
        return prefWrapLength;
    }

    /**
     * Returns the preferred wrap length.
     *
     * @return the preferred wrap length
     */
    public final double getPrefWrapLength() {
        return prefWrapLength.get();
    }

    /**
     * Sets the preferred wrap length.
     *
     * @param value the preferred wrap length
     */
    public final void setPrefWrapLength(double value) {
        prefWrapLength.set(value);
    }

    private double prefWrapLengthOrDefault() {
        double value = getPrefWrapLength();
        return Double.isFinite(value) ? value : DEFAULT_PREF_WRAP_LENGTH;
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
            return RXFlowPane.this;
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
     * out as the others reflow. On by default. Turning it off mid-flight snaps every
     * child to its final position. A parent resize that keeps every item in its run
     * applies immediately along the wrapping axis or across it, so dragging a window edge
     * never leaves children trailing; a glide already in flight keeps its clock while its
     * target follows the resize. An explicit pref size, even one bound to the parent's
     * size, counts as imposed by the parent; an extent that follows the pane's own
     * computed preferred size still glides.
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
     * child had before are kept: a glide ends at the earlier translate, an entrance starts
     * offset from it, and a fade returns to the earlier opacity. Writing these from
     * elsewhere while the child animates, by one assignment or a running animation, is not
     * supported; keep independent effects on a node inside the child. A child with
     * {@code translateX} or {@code translateY} bound snaps instead, whether moving or
     * entering, and one with {@code opacity} bound enters without fading; either
     * binding, or a bound {@code managed}, makes animated removals immediate.
     * Binding these while the child is animating is not supported. Neither is turning
     * animation off from a listener on the children list during a fade-out. Defer it with
     * {@code Platform.runLater}.</p>
     *
     * <p>Changing the children, the animation settings or the pane's scene from a
     * listener on a child's layout position, size, translate or opacity is not supported;
     * defer such changes with {@code Platform.runLater}.</p>
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether relayout animation is enabled.
     *
     * @return whether relayout animation is enabled
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether relayout animation is enabled.
     *
     * @param value whether relayout animation is enabled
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
                    return RXFlowPane.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * Duration of a single relayout glide. A {@code null}, non-positive, unknown or
     * indefinite value is accepted and disables animation, like {@code animated=false}.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the relayout-animation duration.
     *
     * @return the animation duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the relayout-animation duration.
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
     * Interpolator for the relayout glide. {@code null} falls back to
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
     * @return whether the child was a child of this pane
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

    // ==================== Axis abstraction ====================

    private enum Axis {
        X,
        Y
    }

    // The flow runs along a "main" axis (items fill a run) and wraps onto a "cross" axis
    // (runs stack). A horizontal flow maps main -> X and cross -> Y; a vertical flow swaps
    // them. Every axis-generic helper reads orientationOrDefault() so both directions
    // share one implementation.
    private Axis mainAxis() {
        return orientationOrDefault() == Orientation.HORIZONTAL ? Axis.X : Axis.Y;
    }

    private Axis crossAxis() {
        return orientationOrDefault() == Orientation.HORIZONTAL ? Axis.Y : Axis.X;
    }

    private double mainGapOrDefault() {
        return orientationOrDefault() == Orientation.HORIZONTAL ? hgapOrDefault() : vgapOrDefault();
    }

    private double crossGapOrDefault() {
        return orientationOrDefault() == Orientation.HORIZONTAL ? vgapOrDefault() : hgapOrDefault();
    }

    // ==================== Run machine ====================

    private List<Run> runs;
    private double lastMaxRunLength = -1;
    private boolean computingRuns;
    // Cached like the runs: the pane's own inputs only change through requestLayout, a
    // resize does not, so a drag computes it once instead of rebuilding the runs for
    // prefWrapLength on every pass.
    private double cachedOwnPrefExtent = Double.NaN;

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestLayout() {
        if (!computingRuns) {
            runs = null;
            cachedOwnPrefExtent = Double.NaN;
        }
        super.requestLayout();
    }

    private List<Run> getRuns(double maxRunLength) {
        if (runs == null || maxRunLength != lastMaxRunLength) {
            computingRuns = true;
            try {
                double mainGap = snapSpace(mainAxis(), mainGapOrDefault());
                VPos rowValignment = rowValignmentOrDefault();
                List<Run> built = new ArrayList<>();
                double runLength = 0;
                Run run = new Run();
                for (Node child : getManagedChildren()) {
                    LayoutRect nodeRect = new LayoutRect();
                    nodeRect.node = child;
                    nodeRect.main = prefAreaMain(child);
                    nodeRect.cross = prefAreaCross(child);
                    if (runLength > 0 && overflowsRun(runLength + nodeRect.main, maxRunLength)) {
                        // wrap to next run unless it is the only node in the run
                        normalizeRun(run, mainGap, rowValignment);
                        built.add(run);
                        runLength = 0;
                        run = new Run();
                    }
                    runLength += nodeRect.main + mainGap;
                    run.rects.add(nodeRect);
                }
                normalizeRun(run, mainGap, rowValignment);
                built.add(run);
                // Publish the runs and their key together, only after a clean
                // build, so a child measurement that throws leaves no half-built
                // cache (and no stale key) to be reused on the next pass.
                runs = built;
                lastMaxRunLength = maxRunLength;
            } finally {
                computingRuns = false;
            }
        }
        return runs;
    }

    private void normalizeRun(Run run, double mainGap, VPos rowValignment) {
        int count = run.rects.size();
        double main = count > 1 ? (count - 1) * mainGap : 0;
        double plainCross = 0;
        for (LayoutRect lrect : run.rects) {
            main += lrect.main;
            plainCross = Math.max(plainCross, lrect.cross);
        }
        run.main = main;
        // Baseline alignment exists only for a horizontal flow: its cross axis is vertical
        // and rowValignment can be BASELINE. A vertical flow stacks items along a
        // horizontal cross axis with no shared text baseline, so it always takes the
        // plain (max cross) path.
        if (orientationOrDefault() != Orientation.HORIZONTAL || rowValignment != VPos.BASELINE) {
            run.cross = plainCross;
            run.baselineOffset = 0;
            return;
        }
        // Baseline runs size to maxAbove + maxBelow, exactly Region.getMaxAreaHeight's
        // BASELINE path (and FlowPane): this can exceed the tallest child's pref-area
        // cross size when a shallow-baseline child has a deep below-baseline part. No
        // plainCross floor on purpose — a SAME_AS_HEIGHT child's trailing margin stays
        // below the implied baseline (as in FlowPane), and a floor would only wedge
        // empty space below it without un-compressing it. run.baselineOffset is the
        // shared baseline from the run's leading edge, later fed to layoutInArea.
        Axis cross = crossAxis();
        double maxAbove = 0;
        double maxBelow = 0;
        for (LayoutRect lrect : run.rects) {
            Node child = lrect.node;
            Insets margin = getMargin(child);
            double leading = marginLeading(cross, margin);
            double trailing = marginTrailing(cross, margin);
            double childCross = lrect.cross - leading - trailing;
            double baseline = child.getBaselineOffset();
            if (baseline == Node.BASELINE_OFFSET_SAME_AS_HEIGHT) {
                maxAbove = Math.max(maxAbove, childCross + leading);
            } else {
                maxAbove = Math.max(maxAbove, baseline + leading);
                maxBelow = Math.max(maxBelow, childCross - baseline + trailing);
            }
        }
        run.cross = maxAbove + maxBelow;
        run.baselineOffset = maxAbove;
    }

    private double computeContentMain(List<Run> lines) {
        double main = 0;
        for (Run run : lines) {
            main = Math.max(main, run.main);
        }
        return main;
    }

    private double computeContentCross(List<Run> lines) {
        // getRuns always returns at least one run, so (size - 1) is never negative.
        double crossGap = snapSpace(crossAxis(), crossGapOrDefault());
        double cross = (lines.size() - 1) * crossGap;
        for (Run run : lines) {
            cross += run.cross;
        }
        return cross;
    }

    // Resolve the main/cross run extents onto the X/Y axes for the width/height-oriented
    // size and block-alignment consumers.
    private double computeContentWidth(List<Run> lines) {
        return mainAxis() == Axis.X ? computeContentMain(lines) : computeContentCross(lines);
    }

    private double computeContentHeight(List<Run> lines) {
        return mainAxis() == Axis.Y ? computeContentMain(lines) : computeContentCross(lines);
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public Orientation getContentBias() {
        return orientationOrDefault();
    }

    // Largest single child along the main (wrap) axis — the pane's minimum size on that
    // axis, so no child is ever clipped however narrow the wrap dimension gets.
    private double maxChildMain() {
        double max = 0;
        for (Node child : getManagedChildren()) {
            max = Math.max(max, prefAreaMain(child));
        }
        return max;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinWidth(double height) {
        if (orientationOrDefault() == Orientation.HORIZONTAL) {
            // width is the wrap (main) axis: the narrowest the pane gets is its widest child.
            return snappedLeftInset() + maxChildMain() + snappedRightInset();
        }
        // vertical: width is the cross axis -> min width equals pref width at this height.
        return computePrefWidth(height);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width) {
        if (orientationOrDefault() == Orientation.VERTICAL) {
            // height is the wrap (main) axis: the shortest the pane gets is its tallest child.
            return snappedTopInset() + maxChildMain() + snappedBottomInset();
        }
        // horizontal: height is the cross axis -> min height equals pref height at this width.
        return computePrefHeight(width);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height) {
        if (orientationOrDefault() == Orientation.HORIZONTAL) {
            // width is the wrap (main) axis, floored by prefWrapLength.
            double wrapLength = prefWrapLengthOrDefault();
            List<Run> lines = getRuns(wrapLength);
            double width = Math.max(computeContentWidth(lines), wrapLength);
            return snappedLeftInset() + snapSizeX(width) + snappedRightInset();
        }
        // vertical: width is the cross axis, sized to the content wrapped at the given height.
        double wrap = height == -1
                ? prefWrapLengthOrDefault()
                : height - snappedTopInset() - snappedBottomInset();
        List<Run> lines = getRuns(wrap);
        return snappedLeftInset() + snapSizeX(computeContentWidth(lines)) + snappedRightInset();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width) {
        if (orientationOrDefault() == Orientation.VERTICAL) {
            // height is the wrap (main) axis, floored by prefWrapLength.
            double wrapLength = prefWrapLengthOrDefault();
            List<Run> lines = getRuns(wrapLength);
            double height = Math.max(computeContentHeight(lines), wrapLength);
            return snappedTopInset() + snapSizeY(height) + snappedBottomInset();
        }
        // horizontal: height is the cross axis, sized to the content wrapped at the given width.
        double wrap = width == -1
                ? prefWrapLengthOrDefault()
                : width - snappedLeftInset() - snappedRightInset();
        List<Run> lines = getRuns(wrap);
        return snappedTopInset() + snapSizeY(computeContentHeight(lines)) + snappedBottomInset();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren() {
        // Begun before the runs are taken, so a child added from here on counts as added
        // while the pass runs.
        membership.beginPass();
        double top = snappedTopInset();
        double left = snappedLeftInset();
        // Inside extents are kept unsnapped here so the run-cache key
        // (maxRunLength == inside main extent) matches computePref*'s wrap length,
        // mirroring FlowPane; the block/line offsets are snapped on output below.
        double insideWidth = getWidth() - left - snappedRightInset();
        double insideHeight = getHeight() - top - snappedBottomInset();

        boolean horizontal = orientationOrDefault() == Orientation.HORIZONTAL;
        List<Run> lines = getRuns(horizontal ? insideWidth : insideHeight);
        double blockWidth = computeContentWidth(lines);
        double blockHeight = computeContentHeight(lines);

        // The whole content block is aligned once on both axes (alignment), regardless of
        // orientation; only managed children take part.
        Pos align = alignmentOrDefault();
        // A trailing block measures from the inside extent floored to the pixel grid: the
        // extent need not sit on the grid, and a rounded offset would push the block past
        // it. Other alignments keep the unfloored extent.
        double alignWidth = align.getHpos() == HPos.RIGHT ? PixelGrid.floorX(this, insideWidth) : insideWidth;
        double alignHeight = align.getVpos() == VPos.BOTTOM ? PixelGrid.floorY(this, insideHeight) : insideHeight;
        double blockX = snapPositionX(left + blockHOffset(alignWidth, blockWidth, align.getHpos()));
        double blockY = snapPositionY(top + blockVOffset(alignHeight, blockHeight, align.getVpos()));

        double hgap = snapSpaceX(hgapOrDefault());
        double vgap = snapSpaceY(vgapOrDefault());

        int sceneChangesAtStart = membership.sceneChanges();
        Scene scene = getScene();
        boolean animate = isAnimated() && membership.continuesIn(scene) && isAnimationDurationPositive();
        // With animation off and nothing in flight the animator pass would be a
        // no-op; a null list tells layoutItem to skip the move bookkeeping.
        List<PaneRelayoutAnimator.Move> moves =
                animate || animator.hasActiveState() ? new ArrayList<>() : null;
        // Recorded on every animated-pane pass, the first layout included, so the
        // next pass always has a baseline to compare against.
        boolean resizeOnly = false;
        if (isAnimated()) {
            resizeOnly = resizeGate.isResizeOnly(horizontal ? getWidth() : getHeight(),
                    ownPrefExtent(horizontal), horizontal ? getHeight() : getWidth(),
                    ownCrossPrefExtent(horizontal, blockWidth, blockHeight),
                    layoutStructure(horizontal, lines));
        } else {
            resizeGate.reset();
        }

        // When the block and its runs are both centered on the main axis, the block extent
        // cancels: each run is centered on the inside extent with a single rounding, as
        // FlowPane does; rounding the block origin first would shift a short run by a
        // pixel. Every other combination rounds the block origin first, because its runs
        // share a block edge that one combined rounding can split at fractional scales.
        if (horizontal) {
            // Runs stack down the cross (Y) axis. Each run is aligned along the main (X)
            // axis inside the block by rowHalignment; each item sits within the run's
            // cross extent (height) by rowValignment.
            HPos rowH = rowHalignmentOrDefault();
            VPos rowV = rowValignmentOrDefault();
            boolean centerRuns = align.getHpos() == HPos.CENTER && rowH == HPos.CENTER;
            double y = blockY;
            for (Run run : lines) {
                double lineX = centerRuns
                        ? snapPositionX(left + blockHOffset(alignWidth, run.main, HPos.CENTER))
                        : snapPositionX(blockX + blockHOffset(blockWidth, run.main, rowH));
                double baselineOffset = rowV == VPos.BASELINE ? run.baselineOffset : -1.0;
                double x = lineX;
                for (LayoutRect lrect : run.rects) {
                    layoutItem(lrect.node, x, y, lrect.main, run.cross, baselineOffset,
                            HPos.LEFT, rowV, moves, resizeOnly);
                    x += lrect.main + hgap;
                }
                y += run.cross + vgap;
            }
        } else {
            // Columns stack across the cross (X) axis. Each column is aligned along the
            // main (Y) axis inside the block by columnValignment; each item sits within
            // the column's cross extent (width) by columnHalignment. Columns have no
            // shared baseline, so -1 is passed for the baseline offset.
            VPos colV = columnValignmentOrDefault();
            HPos colH = columnHalignmentOrDefault();
            boolean centerRuns = align.getVpos() == VPos.CENTER && colV == VPos.CENTER;
            double x = blockX;
            for (Run run : lines) {
                double lineY = centerRuns
                        ? snapPositionY(top + blockVOffset(alignHeight, run.main, VPos.CENTER))
                        : snapPositionY(blockY + blockVOffset(blockHeight, run.main, colV));
                double y = lineY;
                for (LayoutRect lrect : run.rects) {
                    layoutItem(lrect.node, x, y, run.cross, lrect.main, -1.0,
                            colH, VPos.TOP, moves, resizeOnly);
                    y += lrect.main + vgap;
                }
                x += run.cross + hgap;
            }
        }

        if (moves != null && membership.sceneChanges() == sceneChangesAtStart) {
            // Laying a child out can reach a listener that moves another child away or
            // turns animation off while this pass runs: only children still laid out here
            // move, and only while the pane still animates.
            moves.removeIf(move -> move.node().getParent() != this || !move.node().isManaged());
            animator.runRelayout(moves, animate && animationsActive(), getAnimationDuration(),
                    interpolatorOrDefault());
        }
        // Laying a child out, or starting a glide (which writes translate), can reach a
        // listener that takes the pane out of its scene while this pass runs. The scene
        // listener stops only what it can see then: stop what this pass started after
        // it, and let nothing from the pass count as laid out there.
        if (membership.sceneChanges() != sceneChangesAtStart) {
            animator.stopAll();
            membership.forget();
            return;
        }
        membership.endPass(scene);
    }

    // The preferred wrapping-axis extent the pane computes from its own inputs. An
    // explicit pref size is left out: one bound to the parent's size follows a resize
    // and must not count as the pane changing itself. Without one, prefWidth(-1) or
    // prefHeight(-1) is the computed value and comes from the layout cache.
    private double ownPrefExtent(boolean horizontal) {
        if (horizontal && getPrefWidth() == USE_COMPUTED_SIZE) {
            return prefWidth(-1.0);
        }
        if (!horizontal && getPrefHeight() == USE_COMPUTED_SIZE) {
            return prefHeight(-1.0);
        }
        if (Double.isNaN(cachedOwnPrefExtent)) {
            cachedOwnPrefExtent = horizontal ? computePrefWidth(-1.0) : computePrefHeight(-1.0);
        }
        return cachedOwnPrefExtent;
    }

    // The preferred cross-axis extent at the current wrap, as computePrefHeight(width) /
    // computePrefWidth(height) report it: the block plus the insets on that axis. Padding
    // added in a parent that sizes the pane to its pref changes it, so that growth still
    // animates; an explicit pref size is left out like on the wrapping axis.
    private double ownCrossPrefExtent(boolean horizontal, double blockWidth, double blockHeight) {
        return horizontal
                ? snappedTopInset() + snapSizeY(blockHeight) + snappedBottomInset()
                : snappedLeftInset() + snapSizeX(blockWidth) + snappedRightInset();
    }

    // Orientation plus the children of each run in order: item sizes, gaps and
    // alignment offsets are left out, so a pure resize leaves it equal while a resize
    // that moves an item to another run does not.
    private static List<Object> layoutStructure(boolean horizontal, List<Run> lines) {
        List<Object> structure = new ArrayList<>();
        structure.add(horizontal);
        for (Run run : lines) {
            structure.add(run.rects.size());
            for (LayoutRect rect : run.rects) {
                structure.add(rect.node);
            }
        }
        return structure;
    }

    // Lays the node out (no fill, matching the static path) and records its FLIP delta
    // from the old on-screen position for the relayout animator; a null moves list
    // skips the bookkeeping, and a resize-only pass only keeps in-flight moves running.
    // A child the previous pass did not lay out has no position on screen to glide
    // from. Only an explicit entrance moves it into its slot.
    private void layoutItem(Node node, double x, double y, double width, double height,
                            double baselineOffset, HPos hpos, VPos vpos,
                            List<PaneRelayoutAnimator.Move> moves, boolean resizeOnly) {
        // The runs were taken when the pass began; a listener reached from laying an
        // earlier child out may have moved this one away or unmanaged it since.
        if (node.getParent() != this || !node.isManaged()) {
            return;
        }
        // Recorded before any early return: every pass in a scene, the first and the
        // resize-only ones included, sets who the next pass may glide.
        membership.laidOut(node);
        if (moves == null) {
            layoutInArea(node, x, y, width, height, baselineOffset, getMargin(node),
                    false, false, hpos, vpos);
            return;
        }
        // A child removed and put back since the last pass has had its translate given
        // back; where it showed when removed is where its glide goes on from.
        PassMembership.Shown shownWhenRemoved = membership.shownWhenRemoved(node);
        double oldVisualX = shownWhenRemoved != null
                ? shownWhenRemoved.x() : node.getLayoutX() + node.getTranslateX();
        double oldVisualY = shownWhenRemoved != null
                ? shownWhenRemoved.y() : node.getLayoutY() + node.getTranslateY();
        layoutInArea(node, x, y, width, height, baselineOffset, getMargin(node),
                false, false, hpos, vpos);
        if (resizeOnly) {
            animator.keepInFlight(moves, node);
            return;
        }
        // A new child may still have a layout position from a different parent.
        if (shownWhenRemoved == null && !membership.wasLaidOut(node)) {
            if (membership.isEntering(node)) {
                animator.addEnterMove(moves, node, 0.0, PaneRelayoutAnimator.enterOffset(snapSpaceY(vgapOrDefault())), true);
            }
            return;
        }
        if (shownWhenRemoved != null && shownWhenRemoved.fading()) {
            // Removed mid-fade and put back: the removal gave the opacity back, so the fade
            // goes on from where it showed.
            animator.addResumedMove(moves, node, oldVisualX, oldVisualY, shownWhenRemoved.opacity());
        } else {
            animator.addRelayoutMove(moves, node, oldVisualX, oldVisualY);
        }
    }

    // ==================== Layout helpers ====================

    private double prefAreaMain(Node child) {
        return prefAreaSize(child, mainAxis());
    }

    private double prefAreaCross(Node child) {
        return prefAreaSize(child, crossAxis());
    }

    /**
     * Preferred size of the child plus its margins along {@code axis}. When {@code axis}
     * is the child's <em>dependent</em> dimension — its content bias runs along the other
     * axis — the size is measured at the child's own preferred size along the bias
     * (driving) axis: height-for-width for a horizontally-biased child, width-for-height
     * for a vertically-biased one. This generalizes FlowPane's height-for-width to both
     * axes (FlowPane skips width-for-height); in a flow each item takes its preferred main
     * size, so the driving size is the child's own preference, not an allocated extent.
     */
    private double prefAreaSize(Node child, Axis axis) {
        Insets margin = getMargin(child);
        double alt = -1;
        Orientation bias = child.getContentBias();
        if (child.isResizable() && bias != null) {
            Axis biasAxis = bias == Orientation.HORIZONTAL ? Axis.X : Axis.Y;
            if (axis != biasAxis) {
                alt = snapSize(biasAxis, RXMath.clamp(childPref(child, biasAxis, -1),
                        childMin(child, biasAxis, -1), childMax(child, biasAxis, -1)));
            }
        }
        double size = RXMath.clamp(childPref(child, axis, alt), childMin(child, axis, alt),
                childMax(child, axis, alt));
        return marginLeading(axis, margin) + snapSize(axis, size) + marginTrailing(axis, margin);
    }

    private static double childMin(Node child, Axis axis, double alt) {
        return axis == Axis.X ? child.minWidth(alt) : child.minHeight(alt);
    }

    private static double childPref(Node child, Axis axis, double alt) {
        return axis == Axis.X ? child.prefWidth(alt) : child.prefHeight(alt);
    }

    private static double childMax(Node child, Axis axis, double alt) {
        return axis == Axis.X ? child.maxWidth(alt) : child.maxHeight(alt);
    }

    private double snapSize(Axis axis, double value) {
        return axis == Axis.X ? snapSizeX(value) : snapSizeY(value);
    }

    private double snapSpace(Axis axis, double value) {
        return axis == Axis.X ? snapSpaceX(value) : snapSpaceY(value);
    }

    // Snapped sizes at a fractional render scale do not sum exactly (multiples of 0.8 at
    // 1.25), so a run that exactly fits must not wrap on the rounding noise.
    private boolean overflowsRun(double runLength, double maxRunLength) {
        return mainAxis() == Axis.X
                ? PixelGrid.exceedsX(this, runLength, maxRunLength)
                : PixelGrid.exceedsY(this, runLength, maxRunLength);
    }

    private double marginLeading(Axis axis, Insets margin) {
        if (margin == null) {
            return 0.0;
        }
        return snapSpace(axis, axis == Axis.X ? margin.getLeft() : margin.getTop());
    }

    private double marginTrailing(Axis axis, Insets margin) {
        if (margin == null) {
            return 0.0;
        }
        return snapSpace(axis, axis == Axis.X ? margin.getRight() : margin.getBottom());
    }

    private static double blockHOffset(double area, double content, HPos hpos) {
        switch (hpos) {
            case LEFT:
                return 0.0;
            case CENTER:
                return (area - content) / 2.0;
            case RIGHT:
                return area - content;
            default:
                throw new AssertionError("Unhandled HPos: " + hpos);
        }
    }

    private static double blockVOffset(double area, double content, VPos vpos) {
        switch (vpos) {
            case BASELINE:
            case TOP:
                return 0.0;
            case CENTER:
                return (area - content) / 2.0;
            case BOTTOM:
                return area - content;
            default:
                throw new AssertionError("Unhandled VPos: " + vpos);
        }
    }

    // ==================== CSS ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXFlowPane, Orientation> ORIENTATION =
                new CssMetaData<>("-fx-orientation",
                        new EnumConverter<>(Orientation.class), DEFAULT_ORIENTATION) {
                    @Override
                    public Orientation getInitialValue(RXFlowPane node) {
                        return node.getOrientation();
                    }

                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.orientation.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Orientation> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<Orientation>) node.orientationProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, Number> HGAP =
                new CssMetaData<>("-fx-hgap", SizeConverter.getInstance(), DEFAULT_HGAP) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.hgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<Number>) node.hgapProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, Number> VGAP =
                new CssMetaData<>("-fx-vgap", SizeConverter.getInstance(), DEFAULT_VGAP) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.vgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<Number>) node.vgapProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, Pos> ALIGNMENT =
                new CssMetaData<>("-rx-alignment",
                        new EnumConverter<>(Pos.class), DEFAULT_ALIGNMENT) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.alignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Pos> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<Pos>) node.alignmentProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, HPos> ROW_HALIGNMENT =
                new CssMetaData<>("-rx-row-halignment",
                        new EnumConverter<>(HPos.class), DEFAULT_ROW_HALIGNMENT) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.rowHalignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<HPos> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<HPos>) node.rowHalignmentProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, VPos> ROW_VALIGNMENT =
                new CssMetaData<>("-fx-row-valignment",
                        new EnumConverter<>(VPos.class), DEFAULT_ROW_VALIGNMENT) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.rowValignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<VPos> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<VPos>) node.rowValignmentProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, VPos> COLUMN_VALIGNMENT =
                new CssMetaData<>("-rx-column-valignment",
                        new EnumConverter<>(VPos.class), DEFAULT_COLUMN_VALIGNMENT) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.columnValignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<VPos> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<VPos>) node.columnValignmentProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, HPos> COLUMN_HALIGNMENT =
                new CssMetaData<>("-fx-column-halignment",
                        new EnumConverter<>(HPos.class), DEFAULT_COLUMN_HALIGNMENT) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.columnHalignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<HPos> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<HPos>) node.columnHalignmentProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXFlowPane, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXFlowPane node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXFlowPane node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Pane.getClassCssMetaData());
            Collections.addAll(styleables, ORIENTATION, HGAP, VGAP, ALIGNMENT,
                    ROW_HALIGNMENT, ROW_VALIGNMENT, COLUMN_VALIGNMENT, COLUMN_HALIGNMENT,
                    ANIMATED, ANIMATION_DURATION);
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
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }

    // ==================== Run model ====================

    private static final class LayoutRect {
        private Node node;
        private double main;
        private double cross;
    }

    private static final class Run {
        private final List<LayoutRect> rects = new ArrayList<>();
        private double main;
        private double cross;
        private double baselineOffset;
    }
}
