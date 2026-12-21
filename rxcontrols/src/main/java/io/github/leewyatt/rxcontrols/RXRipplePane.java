package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.CoercedStyleableProperty;
import io.github.leewyatt.rxcontrols.internal.CornerRadiiCoercion;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleDecoration;
import javafx.beans.DefaultProperty;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.InsetsConverter;
import javafx.css.converter.PaintConverter;
import javafx.css.converter.SizeConverter;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Single-content container that renders a bounded ripple overlay on mouse
 * press.
 *
 * <p>The pane owns a single {@linkplain #contentProperty() content} node and
 * an internal unmanaged ripple layer covering the full pane bounds, so the
 * ripple reaches the painted background edge even when padding is set. The
 * ripple is clipped to a geometry snapshot of the pane's {@code shape} if a
 * plain filled shape (no stroke, no transforms, not part of a scene graph) is
 * set, otherwise to the geometry (corner radii and insets) of the background
 * fills. Mouse presses start at the pointer location
 * unless {@link #rippleCenteredProperty() rippleCentered} is true; release and
 * exit fade the active ripple out. Existing fading ripples may coexist with a
 * new press, with an internal cap to prevent buildup.</p>
 *
 * <p>The single managed {@linkplain #contentProperty() content} node is laid
 * out within the pane's padded area: a resizable node is sized to fill that
 * area (clamped to its own maximum size), and any node that does not fill the
 * area is then positioned by {@link #alignmentProperty() alignment}, which
 * defaults to {@link #DEFAULT_ALIGNMENT centered}. Unmanaged content remains
 * attached but is ignored by measurement and layout, matching JavaFX pane
 * semantics.</p>
 *
 * <p>The pane listens for bubbling mouse events on itself; if the content
 * consumes {@code MOUSE_PRESSED}, no ripple starts. A ripple's radius is fixed
 * at press time, so resizing the pane while a ripple is live does not expand
 * that ripple. Replacing the {@code shape} instance refreshes the ripple clip;
 * mutating the geometry of an installed shape instance only updates the pane
 * itself.</p>
 *
 * <p>Beyond the press ripple, a low-opacity state overlay tints the pane
 * while the pointer is inside — a light hover tint that deepens while pressed —
 * using {@link #rippleFillProperty() rippleFill}
 * and gated by {@link #stateOverlayEnabledProperty() stateOverlayEnabled}.
 * {@link #rippleInsetsProperty() rippleInsets} insets (or, when negative,
 * bleeds) the ripple region, and {@link #rippleCornerRadiusProperty()
 * rippleCornerRadius} overrides the mirrored clip corners with explicit
 * radii.</p>
 */
@DefaultProperty("content")
public class RXRipplePane extends Region {

    // ==================== Constants ====================

    /**
     * Default ripple fill.
     */
    public static final Paint DEFAULT_RIPPLE_FILL = Color.BLACK;

    /**
     * Default peak ripple opacity.
     */
    public static final double DEFAULT_RIPPLE_OPACITY = 0.18;

    /**
     * Default ripple enabled state.
     */
    public static final boolean DEFAULT_RIPPLE_ENABLED = true;

    /**
     * Default state-overlay enabled state.
     */
    public static final boolean DEFAULT_STATE_OVERLAY_ENABLED = true;

    /**
     * Default pointer-origin mode.
     */
    public static final boolean DEFAULT_RIPPLE_CENTERED = false;

    /**
     * Default content alignment: content that does not fill the pane is centered.
     */
    public static final Pos DEFAULT_ALIGNMENT = Pos.CENTER;

    private static final String DEFAULT_STYLE_CLASS = "rx-ripple-pane";

    // ==================== Internal State ====================

    private final RippleDecoration ripple;

    private Node currentContent;

    // ==================== Constructors ====================

    /**
     * Creates an empty ripple pane.
     */
    public RXRipplePane() {
        this(null);
    }

    /**
     * Creates a ripple pane with the given content.
     *
     * @param content the content node, or {@code null}
     */
    public RXRipplePane(Node content) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);

        ripple = new RippleDecoration(this, rippleEnabledProperty(),
                stateOverlayEnabledProperty(), rippleFillProperty(),
                this::getRippleOpacity, rippleInsetsProperty(),
                rippleCornerRadiusProperty());

        getChildren().add(ripple.getLayer());

        // Pointer-press trigger; the decoration owns hover, overlay, the
        // disabled / scene-detach / ripple-enabled lifecycle and clip refresh.
        addEventHandler(MouseEvent.MOUSE_PRESSED, this::handleMousePressed);
        addEventHandler(MouseEvent.MOUSE_RELEASED, event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                ripple.release();
            }
        });
        addEventHandler(MouseEvent.MOUSE_EXITED, event -> {
            if (event.isPrimaryButtonDown()) {
                ripple.release();
            }
        });

        setContent(content);
    }

    /**
     * Returns the user-agent stylesheet used by RXControls.
     *
     * @return the user-agent stylesheet URL
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Programmatic Playback ====================

    /**
     * Plays one centered ripple (press and immediate release). No effect when
     * ripples are disabled or the host is disabled.
     */
    public final void playRipple() {
        // The pane holds its decoration directly (no skin), so no event
        // channel is needed; the behavior contract matches RXButton.
        if (isRippleEnabled() && !isDisabled()) {
            ripple.press(0.0, 0.0, true);
            ripple.release();
        }
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content =
            new SimpleObjectProperty<>(this, "content") {
                @Override
                protected void invalidated() {
                    updateContent();
                }
            };

    /**
     * Content displayed below the ripple layer. May be {@code null}.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the displayed content node.
     *
     * @return the content node, or {@code null}
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the displayed content node.
     *
     * @param value the content node, or {@code null}
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Ripple Fill ====================

    private final ObjectProperty<Paint> rippleFill =
            new StyleableObjectProperty<>(DEFAULT_RIPPLE_FILL) {
                @Override
                public CssMetaData<? extends Styleable, Paint> getCssMetaData() {
                    return StyleableProperties.RIPPLE_FILL;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "rippleFill";
                }
            };

    /**
     * Fill used for newly created ripple circles. Initial value is
     * {@link #DEFAULT_RIPPLE_FILL}; setting {@code null} renders no fill
     * (transparent) per the JavaFX {@code Shape.setFill} convention.
     *
     * @return the ripple fill property
     */
    public final ObjectProperty<Paint> rippleFillProperty() {
        return rippleFill;
    }

    /**
     * Returns the ripple fill.
     *
     * @return the ripple fill, or {@code null}
     */
    public final Paint getRippleFill() {
        return rippleFill.get();
    }

    /**
     * Sets the ripple fill.
     *
     * @param value the ripple fill, or {@code null} for no fill
     */
    public final void setRippleFill(Paint value) {
        rippleFill.set(value);
    }

    // ==================== Ripple Opacity ====================

    private final DoubleProperty rippleOpacity =
            new StyleableDoubleProperty(DEFAULT_RIPPLE_OPACITY) {
                @Override
                public CssMetaData<? extends Styleable, Number> getCssMetaData() {
                    return StyleableProperties.RIPPLE_OPACITY;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "rippleOpacity";
                }
            };

    /**
     * Peak opacity for newly created ripple circles. Values outside
     * {@code [0, 1]} are stored as-is and clamped at render time.
     *
     * @return the ripple opacity property
     */
    public final DoubleProperty rippleOpacityProperty() {
        return rippleOpacity;
    }

    /**
     * Returns the ripple opacity.
     *
     * @return the ripple opacity
     */
    public final double getRippleOpacity() {
        return rippleOpacity.get();
    }

    /**
     * Sets the ripple opacity.
     *
     * @param value the ripple opacity
     */
    public final void setRippleOpacity(double value) {
        rippleOpacity.set(value);
    }

    // ==================== Ripple Enabled ====================

    private final BooleanProperty rippleEnabled =
            new StyleableBooleanProperty(DEFAULT_RIPPLE_ENABLED) {
                @Override
                public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
                    return StyleableProperties.RIPPLE_ENABLED;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "rippleEnabled";
                }
            };

    /**
     * Whether mouse interaction creates ripples. Turning this off immediately
     * clears existing ripple nodes and running ripple animations.
     *
     * @return the ripple-enabled property
     */
    public final BooleanProperty rippleEnabledProperty() {
        return rippleEnabled;
    }

    /**
     * Returns whether ripple interaction is enabled.
     *
     * @return whether ripple interaction is enabled
     */
    public final boolean isRippleEnabled() {
        return rippleEnabled.get();
    }

    /**
     * Sets whether ripple interaction is enabled.
     *
     * @param value {@code true} to enable ripple interaction
     */
    public final void setRippleEnabled(boolean value) {
        rippleEnabled.set(value);
    }

    // ==================== State Overlay Enabled ====================

    private final BooleanProperty stateOverlayEnabled =
            new StyleableBooleanProperty(DEFAULT_STATE_OVERLAY_ENABLED) {
                @Override
                public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
                    return StyleableProperties.STATE_OVERLAY_ENABLED;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "stateOverlayEnabled";
                }
            };

    /**
     * Whether the low-opacity state overlay may show while the pointer is
     * inside: a light hover tint that deepens while pressed. The press ripple
     * is unaffected (it stays gated only by
     * {@link #rippleEnabledProperty() rippleEnabled}). Initial value is
     * {@link #DEFAULT_STATE_OVERLAY_ENABLED}.
     *
     * @return the state-overlay-enabled property
     */
    public final BooleanProperty stateOverlayEnabledProperty() {
        return stateOverlayEnabled;
    }

    /**
     * Returns whether the state overlay may show.
     *
     * @return whether the state overlay may show
     */
    public final boolean isStateOverlayEnabled() {
        return stateOverlayEnabled.get();
    }

    /**
     * Sets whether the state overlay may show.
     *
     * @param value {@code true} to allow the state overlay
     */
    public final void setStateOverlayEnabled(boolean value) {
        stateOverlayEnabled.set(value);
    }

    // ==================== Ripple Centered ====================

    private final BooleanProperty rippleCentered =
            new StyleableBooleanProperty(DEFAULT_RIPPLE_CENTERED) {
                @Override
                public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
                    return StyleableProperties.RIPPLE_CENTERED;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "rippleCentered";
                }
            };

    /**
     * Whether pointer-triggered ripples start from the pane center instead of
     * the mouse press location.
     *
     * @return the ripple-centered property
     */
    public final BooleanProperty rippleCenteredProperty() {
        return rippleCentered;
    }

    /**
     * Returns whether pointer-triggered ripples start from the center.
     *
     * @return whether pointer-triggered ripples start from the center
     */
    public final boolean isRippleCentered() {
        return rippleCentered.get();
    }

    /**
     * Sets whether pointer-triggered ripples start from the center.
     *
     * @param value {@code true} to start pointer-triggered ripples from center
     */
    public final void setRippleCentered(boolean value) {
        rippleCentered.set(value);
    }

    // ==================== Ripple Insets ====================

    private final ObjectProperty<Insets> rippleInsets =
            new StyleableObjectProperty<>(null) {
                @Override
                public CssMetaData<? extends Styleable, Insets> getCssMetaData() {
                    return StyleableProperties.RIPPLE_INSETS;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "rippleInsets";
                }
            };

    /**
     * Insets of the ripple effect area measured from the pane bounds, mirroring
     * the {@code -fx-background-insets} convention: zero covers the full bounds,
     * positive values shrink the ripple region inward, negative values let it
     * bleed outside as a pure visual effect that never affects the pane's size.
     * The default {@code null} follows the inner edge of the pane's real border
     * automatically. Only the ripple clip is inset; the layer keeps full bounds,
     * so press location and radius are unaffected and the state overlay shares
     * the same inset region. A clip that follows a plain filled {@code shape}
     * ignores these insets.
     *
     * @return the ripple insets property
     */
    public final ObjectProperty<Insets> rippleInsetsProperty() {
        return rippleInsets;
    }

    /**
     * Returns the ripple insets.
     *
     * @return the ripple insets, or {@code null} for automatic border following
     */
    public final Insets getRippleInsets() {
        return rippleInsets.get();
    }

    /**
     * Sets the ripple insets.
     *
     * @param value the ripple insets, or {@code null} for automatic border
     *              following
     */
    public final void setRippleInsets(Insets value) {
        rippleInsets.set(value);
    }

    // ==================== Ripple Corner Radius ====================

    private final ObjectProperty<CornerRadii> rippleCornerRadius =
            new SimpleObjectProperty<>(this, "rippleCornerRadius", null);

    /**
     * CSS facade for {@link #rippleCornerRadius}: the engine can only deliver
     * multi-value custom properties through the special-cased
     * {@code InsetsConverter} (RT-37727), so the CSS type is {@link Insets}
     * and gets coerced into {@link CornerRadii} here. CSS order follows the
     * {@code border-radius} convention: top-left, top-right, bottom-right,
     * bottom-left; any negative component means automatic mirroring.
     */
    private final CoercedStyleableProperty<Insets, CornerRadii> rippleCornerRadiusCss =
            new CoercedStyleableProperty<>(rippleCornerRadius, StyleableProperties.RIPPLE_CORNER_RADIUS,
                    CornerRadiiCoercion::fromInsets, CornerRadiiCoercion::toInsets);

    /**
     * Explicit corner radii for the ripple clip. When set, the ripple and hover
     * overlay are clipped to a single rounded rectangle with these radii (and
     * the {@link #rippleInsetsProperty() rippleInsets} box), ignoring the pane
     * background layers entirely — the escape hatch for stateful multi-layer
     * backgrounds such as focus rings. The default {@code null} mirrors the
     * pane's painted background geometry; while {@link #rippleInsetsProperty()
     * rippleInsets} is also {@code null}, each absolute radius is reduced by the
     * border inset on its side (explicit insets keep the background radii). Set
     * explicit radii when the border is rounded differently from the background
     * or has several strokes. From CSS,
     * {@code -rx-ripple-corner-radius} accepts 1 to 4 sizes in
     * {@code border-radius} order (top-left, top-right, bottom-right,
     * bottom-left); a negative value selects automatic mirroring. Ignored when
     * the pane uses a plain filled {@code shape} (no stroke, no transforms, not
     * part of a scene graph); the clip then follows that shape.
     *
     * @return the ripple corner radius property
     */
    public final ObjectProperty<CornerRadii> rippleCornerRadiusProperty() {
        return rippleCornerRadius;
    }

    /**
     * Returns the ripple corner radius.
     *
     * @return the ripple corner radius, or {@code null} for automatic mirroring
     */
    public final CornerRadii getRippleCornerRadius() {
        return rippleCornerRadius.get();
    }

    /**
     * Sets the ripple corner radius.
     *
     * @param value the ripple corner radius, or {@code null} for automatic
     *              mirroring
     */
    public final void setRippleCornerRadius(CornerRadii value) {
        rippleCornerRadius.set(value);
    }

    // ==================== Alignment ====================

    private final ObjectProperty<Pos> alignment =
            new StyleableObjectProperty<>(DEFAULT_ALIGNMENT) {
                @Override
                public void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, Pos> getCssMetaData() {
                    return StyleableProperties.ALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXRipplePane.this;
                }

                @Override
                public String getName() {
                    return "alignment";
                }
            };

    /**
     * Alignment of the {@linkplain #contentProperty() content} within the pane's
     * padded area. A resizable node fills the area (clamped to its maximum size),
     * so content that fully fills it is unaffected; content that does not fill it
     * is positioned per this value. Initial value is {@link #DEFAULT_ALIGNMENT};
     * {@code null} is treated as {@link #DEFAULT_ALIGNMENT} at layout time.
     *
     * @return the alignment property
     */
    public final ObjectProperty<Pos> alignmentProperty() {
        return alignment;
    }

    /**
     * Returns the content alignment.
     *
     * @return the content alignment, or {@code null}
     */
    public final Pos getAlignment() {
        return alignment.get();
    }

    /**
     * Sets the content alignment.
     *
     * @param value the alignment, or {@code null} to use {@link #DEFAULT_ALIGNMENT}
     */
    public final void setAlignment(Pos value) {
        alignment.set(value);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    public Orientation getContentBias() {
        Node node = managedContent();
        return node == null ? null : node.getContentBias();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        double top = snappedTopInset();
        double bottom = snappedBottomInset();
        double contentHeight = height == -1.0 ? -1.0 : Math.max(0.0, height - top - bottom);
        Node node = managedContent();
        return snappedLeftInset() + (node == null ? 0.0 : childMinWidth(node, contentHeight)) + snappedRightInset();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        double left = snappedLeftInset();
        double right = snappedRightInset();
        double contentWidth = width == -1.0 ? -1.0 : Math.max(0.0, width - left - right);
        Node node = managedContent();
        return snappedTopInset() + (node == null ? 0.0 : childMinHeight(node, contentWidth)) + snappedBottomInset();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        double top = snappedTopInset();
        double bottom = snappedBottomInset();
        double contentHeight = height == -1.0 ? -1.0 : Math.max(0.0, height - top - bottom);
        Node node = managedContent();
        return snappedLeftInset() + (node == null ? 0.0 : childPrefWidth(node, contentHeight)) + snappedRightInset();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        double left = snappedLeftInset();
        double right = snappedRightInset();
        double contentWidth = width == -1.0 ? -1.0 : Math.max(0.0, width - left - right);
        Node node = managedContent();
        return snappedTopInset() + (node == null ? 0.0 : childPrefHeight(node, contentWidth)) + snappedBottomInset();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height) {
        return Double.MAX_VALUE;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width) {
        return Double.MAX_VALUE;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        double width = getWidth();
        double height = getHeight();
        double left = snappedLeftInset();
        double right = snappedRightInset();
        double top = snappedTopInset();
        double bottom = snappedBottomInset();
        boolean valid = width > 0.0 && height > 0.0
                && Double.isFinite(width) && Double.isFinite(height);

        Node node = managedContent();
        if (node != null) {
            double contentW = valid ? Math.max(0.0, width - left - right) : 0.0;
            double contentH = valid ? Math.max(0.0, height - top - bottom) : 0.0;
            Pos align = getAlignment();
            if (align == null) {
                align = DEFAULT_ALIGNMENT;
            }
            double baselineOffset = align.getVpos() == VPos.BASELINE ? node.getBaselineOffset() : 0.0;
            layoutInArea(node, left, top, contentW, contentH, baselineOffset,
                    align.getHpos(), align.getVpos());
        }
        // The decoration reads its insets/corner-radius and collapses and
        // clears itself on an invalid size.
        ripple.layout(width, height);
    }

    // ==================== Event Handling ====================

    private void handleMousePressed(MouseEvent event) {
        if (!isRippleEnabled() || isDisabled() || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        Point2D local = sceneToLocal(event.getSceneX(), event.getSceneY());
        ripple.press(local.getX(), local.getY(), isRippleCentered());
    }

    // ==================== Helpers ====================

    private void updateContent() {
        Node next = getContent();
        if (currentContent == next) {
            return;
        }
        ripple.clear();
        currentContent = next;
        if (next == null) {
            getChildren().setAll(ripple.getLayer());
        } else {
            getChildren().setAll(next, ripple.getLayer());
        }
        requestLayout();
    }

    private Node managedContent() {
        Node node = getContent();
        return node == null || !node.isManaged() ? null : node;
    }

    private double childMinWidth(Node node, double height) {
        double alt = -1.0;
        if (height != -1.0 && node.isResizable()
                && node.getContentBias() == Orientation.VERTICAL) {
            alt = snapSizeY(boundedSize(node.minHeight(-1.0), height, node.maxHeight(-1.0)));
        }
        return snapSizeX(node.minWidth(alt));
    }

    private double childMinHeight(Node node, double width) {
        double alt = -1.0;
        if (node.isResizable() && node.getContentBias() == Orientation.HORIZONTAL) {
            alt = snapSizeX(width == -1.0
                    ? node.maxWidth(-1.0)
                    : boundedSize(node.minWidth(-1.0), width, node.maxWidth(-1.0)));
        }
        return snapSizeY(node.minHeight(alt));
    }

    private double childPrefWidth(Node node, double height) {
        double alt = -1.0;
        if (height != -1.0 && node.isResizable()
                && node.getContentBias() == Orientation.VERTICAL) {
            alt = snapSizeY(boundedSize(node.minHeight(-1.0), height, node.maxHeight(-1.0)));
        }
        return snapSizeX(boundedSize(node.minWidth(alt), node.prefWidth(alt), node.maxWidth(alt)));
    }

    private double childPrefHeight(Node node, double width) {
        double alt = -1.0;
        if (node.isResizable() && node.getContentBias() == Orientation.HORIZONTAL) {
            alt = snapSizeX(boundedSize(node.minWidth(-1.0),
                    width == -1.0 ? node.prefWidth(-1.0) : width,
                    node.maxWidth(-1.0)));
        }
        return snapSizeY(boundedSize(node.minHeight(alt), node.prefHeight(alt), node.maxHeight(alt)));
    }

    private static double boundedSize(double min, double pref, double max) {
        double lowerBounded = pref >= min ? pref : min;
        double effectiveMax = min >= max ? min : max;
        return lowerBounded <= effectiveMax ? lowerBounded : effectiveMax;
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXRipplePane, Paint> RIPPLE_FILL =
                new CssMetaData<>("-rx-ripple-fill",
                        PaintConverter.getInstance(), DEFAULT_RIPPLE_FILL) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.rippleFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Paint>) pane.rippleFillProperty();
                    }
                };

        private static final CssMetaData<RXRipplePane, Number> RIPPLE_OPACITY =
                new CssMetaData<>("-rx-ripple-opacity",
                        SizeConverter.getInstance(), DEFAULT_RIPPLE_OPACITY) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.rippleOpacity.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Number>) pane.rippleOpacityProperty();
                    }
                };

        private static final CssMetaData<RXRipplePane, Boolean> RIPPLE_ENABLED =
                new CssMetaData<>("-rx-ripple-enabled",
                        BooleanConverter.getInstance(), DEFAULT_RIPPLE_ENABLED) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.rippleEnabled.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Boolean>) pane.rippleEnabledProperty();
                    }
                };

        private static final CssMetaData<RXRipplePane, Boolean> STATE_OVERLAY_ENABLED =
                new CssMetaData<>("-rx-state-overlay-enabled",
                        BooleanConverter.getInstance(), DEFAULT_STATE_OVERLAY_ENABLED) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.stateOverlayEnabled.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Boolean>) pane.stateOverlayEnabledProperty();
                    }
                };

        private static final CssMetaData<RXRipplePane, Boolean> RIPPLE_CENTERED =
                new CssMetaData<>("-rx-ripple-centered",
                        BooleanConverter.getInstance(), DEFAULT_RIPPLE_CENTERED) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.rippleCentered.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Boolean>) pane.rippleCenteredProperty();
                    }
                };

        private static final CssMetaData<RXRipplePane, Insets> RIPPLE_INSETS =
                new CssMetaData<>("-rx-ripple-insets",
                        InsetsConverter.getInstance(), null) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.rippleInsets.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Insets> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Insets>) pane.rippleInsetsProperty();
                    }
                };

        private static final CssMetaData<RXRipplePane, Insets> RIPPLE_CORNER_RADIUS =
                new CssMetaData<>("-rx-ripple-corner-radius",
                        InsetsConverter.getInstance(), null) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.rippleCornerRadius.isBound();
                    }

                    @Override
                    public StyleableProperty<Insets> getStyleableProperty(RXRipplePane pane) {
                        return pane.rippleCornerRadiusCss;
                    }
                };

        private static final CssMetaData<RXRipplePane, Pos> ALIGNMENT =
                new CssMetaData<>("-fx-alignment",
                        new EnumConverter<>(Pos.class), DEFAULT_ALIGNMENT) {
                    @Override
                    public boolean isSettable(RXRipplePane pane) {
                        return !pane.alignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Pos> getStyleableProperty(RXRipplePane pane) {
                        return (StyleableProperty<Pos>) pane.alignmentProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Region.getClassCssMetaData());
            styleables.add(RIPPLE_FILL);
            styleables.add(RIPPLE_OPACITY);
            styleables.add(RIPPLE_ENABLED);
            styleables.add(STATE_OVERLAY_ENABLED);
            styleables.add(RIPPLE_CENTERED);
            styleables.add(RIPPLE_INSETS);
            styleables.add(RIPPLE_CORNER_RADIUS);
            styleables.add(ALIGNMENT);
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
     * @return the CSS metadata list
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }
}
