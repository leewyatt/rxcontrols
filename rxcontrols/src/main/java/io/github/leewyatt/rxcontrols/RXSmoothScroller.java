package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.smooth.ScrollPaneSmoothScrollable;
import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollEngine;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Skin;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Transform;
import javafx.util.Duration;

/**
 * Controls wheel scrolling and programmatic navigation in one {@link ScrollPane}.
 * Keep the handle returned by {@link RXSmoothScrollSupport#install(ScrollPane)}.
 *
 * <pre>{@code
 * RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
 * next.setOnAction(e -> scroller.scrollBy(100));
 * chapter.setOnAction(e -> scroller.scrollTo(heading, RXScrollAlignment.START));
 * }</pre>
 *
 * <p>Call the scrolling methods on the JavaFX Application Thread after layout.
 * They use the current geometry once, in logical pixels, and clamp each target
 * to the scrollable range. A detached pane, missing content or a disposed
 * handle ignores requests. Disabled axes, bound scroll values, empty viewports
 * and non-finite arguments are skipped independently per axis. For accurate
 * positioning with the JavaFX 17 default skin, keep the scroll minima at zero.
 *
 * <p>Commands use the configured duration and interpolator regardless of wheel
 * mode or multiplier. Disabling animation or enabling reduced motion makes
 * new requests immediate. A mouse press stops both axes. Fresh wheel input
 * takes over the axes it scrolls from their current positions. An indirect
 * inertia event that conflicts with a running command is consumed.
 *
 * <p>External changes to either {@code hvalue} or {@code vvalue} stop both
 * axes. The scroll pane skin may adjust these values when the content changes
 * size. If you expand a section, wait for layout to settle before scrolling to it.
 */
public final class RXSmoothScroller implements AutoCloseable {

    // ==================== State ====================

    private final ScrollPane scrollPane;
    private final ScrollPaneSmoothScrollable adapter;
    private final SmoothScrollEngine engine;

    private final EventHandler<ScrollEvent> scrollHandler = this::onScroll;
    // A filter, so a press that the content consumes still stops the scroll.
    private final EventHandler<MouseEvent> pressFilter = this::onPressed;
    private final ChangeListener<Node> contentListener = (obs, oldContent, newContent) -> {
        detachContent(oldContent);
        attachContent(newContent);
        reattachEventNode();
    };
    private final ChangeListener<Parent> contentParentListener = (obs, oldParent, newParent) -> reattachEventNode();
    private final ChangeListener<Skin<?>> skinListener = (obs, oldSkin, newSkin) -> reattachEventNode();
    private final ChangeListener<Scene> sceneListener;
    private final ChangeListener<Number> scrollValueListener =
            (obs, oldValue, newValue) -> onExternalScrollValueChanged();

    private Node observedContent;
    private Node eventNode;
    private boolean disposed;

    // ==================== Constructors ====================

    RXSmoothScroller(ScrollPane scrollPane, RXSmoothScrollOptions options) {
        this.scrollPane = scrollPane;
        adapter = new ScrollPaneSmoothScrollable(scrollPane);
        engine = new SmoothScrollEngine(adapter);
        sceneListener = (obs, oldScene, newScene) -> {
            if (newScene == null) {
                engine.stop();
            }
        };

        setEnabled(options.isEnabled());
        setAxis(options.getAxis());
        setDuration(options.getDuration());
        setInterpolator(options.getInterpolator());
        setWheelMultiplier(options.getWheelMultiplier());
        setMode(options.getMode());
        setBoundaryPolicy(options.getBoundaryPolicy());
        setShiftWheelHorizontal(options.isShiftWheelHorizontal());
        setReducedMotion(options.isReducedMotion());

        scrollPane.contentProperty().addListener(contentListener);
        scrollPane.skinProperty().addListener(skinListener);
        scrollPane.sceneProperty().addListener(sceneListener);
        scrollPane.hvalueProperty().addListener(scrollValueListener);
        scrollPane.vvalueProperty().addListener(scrollValueListener);
        scrollPane.addEventFilter(MouseEvent.MOUSE_PRESSED, pressFilter);
        attachContent(scrollPane.getContent());
        reattachEventNode();
    }

    // ==================== Enabled ====================

    private final BooleanProperty enabled = new SimpleBooleanProperty(this, "enabled", true) {
        @Override
        protected void invalidated() {
            if (!get()) {
                engine.stop();
            }
        }
    };

    /**
     * Whether wheel input and scroll commands should be animated. When disabled,
     * both apply immediately and the wheel boundary policy still applies.
     *
     * @return the enabled property
     */
    public BooleanProperty enabledProperty() {
        return enabled;
    }

    /**
     * Returns whether smooth animation is enabled.
     *
     * @return {@code true} when enabled
     */
    public boolean isEnabled() {
        return enabled.get();
    }

    /**
     * Sets whether smooth animation is enabled.
     *
     * @param value {@code true} to animate wheel input and scroll commands
     */
    public void setEnabled(boolean value) {
        enabled.set(value);
    }

    // ==================== Axis ====================

    private final ObjectProperty<RXScrollAxis> axis =
            new SimpleObjectProperty<>(this, "axis", RXScrollAxis.BOTH) {
                @Override
                protected void invalidated() {
                    engine.stop();
                    engine.snapToCurrentOffsets();
                }
            };

    /**
     * Axes that this scroller may drive. A {@code null} value is treated as
     * {@link RXScrollAxis#BOTH}.
     *
     * @return the axis property
     */
    public ObjectProperty<RXScrollAxis> axisProperty() {
        return axis;
    }

    /**
     * Returns the enabled axes.
     *
     * @return the enabled axes, possibly {@code null}
     */
    public RXScrollAxis getAxis() {
        return axis.get();
    }

    /**
     * Sets the enabled axes.
     *
     * @param value the axes, or {@code null} for the default
     */
    public void setAxis(RXScrollAxis value) {
        axis.set(value);
    }

    // ==================== Duration ====================

    private final ObjectProperty<Duration> duration =
            new SimpleObjectProperty<>(this, "duration", RXSmoothScrollOptions.DEFAULT_DURATION);

    /**
     * Duration of scroll commands and target-mode wheel animations. A
     * {@code null}, non-positive, unknown or indefinite duration disables animation.
     *
     * @return the duration property
     */
    public ObjectProperty<Duration> durationProperty() {
        return duration;
    }

    /**
     * Returns the duration.
     *
     * @return the duration, possibly {@code null}
     */
    public Duration getDuration() {
        return duration.get();
    }

    /**
     * Sets the duration.
     *
     * @param value the duration, or {@code null} for immediate application
     */
    public void setDuration(Duration value) {
        duration.set(value);
    }

    // ==================== Interpolator ====================

    private final ObjectProperty<Interpolator> interpolator =
            new SimpleObjectProperty<>(this, "interpolator", RXSmoothScrollOptions.DEFAULT_INTERPOLATOR);

    /**
     * Interpolator for scroll commands and target-mode wheel animations. A {@code null} value uses
     * the default interpolator.
     *
     * @return the interpolator property
     */
    public ObjectProperty<Interpolator> interpolatorProperty() {
        return interpolator;
    }

    /**
     * Returns the interpolator.
     *
     * @return the interpolator, possibly {@code null}
     */
    public Interpolator getInterpolator() {
        return interpolator.get();
    }

    /**
     * Sets the interpolator.
     *
     * @param value the interpolator, or {@code null} for the default
     */
    public void setInterpolator(Interpolator value) {
        interpolator.set(value);
    }

    // ==================== Wheel Multiplier ====================

    private final DoubleProperty wheelMultiplier =
            new SimpleDoubleProperty(this, "wheelMultiplier", RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER);

    /**
     * Multiplier applied to pixel-normalized wheel deltas. At {@code 1} a wheel step
     * moves the content by the event's pixel delta, in either {@link RXSmoothScrollMode}
     * (with the exceptions described for {@link RXSmoothScrollMode#MOMENTUM});
     * {@code 2} scrolls twice as far.
     *
     * @return the wheel multiplier property
     */
    public DoubleProperty wheelMultiplierProperty() {
        return wheelMultiplier;
    }

    /**
     * Returns the wheel multiplier.
     *
     * @return the wheel multiplier
     */
    public double getWheelMultiplier() {
        return wheelMultiplier.get();
    }

    /**
     * Sets the wheel multiplier.
     *
     * @param value the wheel multiplier
     */
    public void setWheelMultiplier(double value) {
        wheelMultiplier.set(value);
    }

    // ==================== Mode ====================

    private final ObjectProperty<RXSmoothScrollMode> mode =
            new SimpleObjectProperty<>(this, "mode", RXSmoothScrollOptions.DEFAULT_MODE) {
                @Override
                protected void invalidated() {
                    engine.setMode(get());
                }
            };

    /**
     * Smooth animation mode used while smooth scrolling is enabled. A
     * {@code null} value is treated as {@link RXSmoothScrollOptions#DEFAULT_MODE}.
     *
     * @return the smooth scroll mode property
     */
    public ObjectProperty<RXSmoothScrollMode> modeProperty() {
        return mode;
    }

    /**
     * Returns the smooth scroll mode.
     *
     * @return the mode, possibly {@code null}
     */
    public RXSmoothScrollMode getMode() {
        return mode.get();
    }

    /**
     * Sets the smooth scroll mode.
     *
     * @param value the mode, or {@code null} for the default
     */
    public void setMode(RXSmoothScrollMode value) {
        mode.set(value);
    }

    // ==================== Boundary Policy ====================

    private final ObjectProperty<RXScrollBoundaryPolicy> boundaryPolicy =
            new SimpleObjectProperty<>(this, "boundaryPolicy", RXScrollBoundaryPolicy.CHAIN);

    /**
     * Boundary policy used when wheel input reaches the scroll limits. A
     * {@code null} value is treated as {@link RXScrollBoundaryPolicy#CHAIN}.
     *
     * @return the boundary policy property
     */
    public ObjectProperty<RXScrollBoundaryPolicy> boundaryPolicyProperty() {
        return boundaryPolicy;
    }

    /**
     * Returns the boundary policy.
     *
     * @return the boundary policy, possibly {@code null}
     */
    public RXScrollBoundaryPolicy getBoundaryPolicy() {
        return boundaryPolicy.get();
    }

    /**
     * Sets the boundary policy.
     *
     * @param value the boundary policy, or {@code null} for the default
     */
    public void setBoundaryPolicy(RXScrollBoundaryPolicy value) {
        boundaryPolicy.set(value);
    }

    // ==================== Shift Wheel Horizontal ====================

    private final BooleanProperty shiftWheelHorizontal =
            new SimpleBooleanProperty(this, "shiftWheelHorizontal", true);

    /**
     * Whether Shift+wheel maps vertical wheel input to horizontal scrolling when
     * horizontal scrolling is writable.
     *
     * @return the Shift+wheel horizontal property
     */
    public BooleanProperty shiftWheelHorizontalProperty() {
        return shiftWheelHorizontal;
    }

    /**
     * Returns whether Shift+wheel horizontal mapping is enabled.
     *
     * @return {@code true} when enabled
     */
    public boolean isShiftWheelHorizontal() {
        return shiftWheelHorizontal.get();
    }

    /**
     * Sets whether Shift+wheel horizontal mapping is enabled.
     *
     * @param value {@code true} to enable mapping
     */
    public void setShiftWheelHorizontal(boolean value) {
        shiftWheelHorizontal.set(value);
    }

    // ==================== Reduced Motion ====================

    private final BooleanProperty reducedMotion = new SimpleBooleanProperty(this, "reducedMotion", false) {
        @Override
        protected void invalidated() {
            if (get()) {
                engine.stop();
            }
        }
    };

    /**
     * Whether reduced-motion mode is active. When active, commands and supported
     * wheel input apply immediately and the wheel boundary policy still applies.
     *
     * @return the reduced-motion property
     */
    public BooleanProperty reducedMotionProperty() {
        return reducedMotion;
    }

    /**
     * Returns whether reduced-motion mode is active.
     *
     * @return {@code true} when reduced-motion mode is active
     */
    public boolean isReducedMotion() {
        return reducedMotion.get();
    }

    /**
     * Sets whether reduced-motion mode is active.
     *
     * @param value {@code true} to apply input and commands immediately
     */
    public void setReducedMotion(boolean value) {
        reducedMotion.set(value);
    }

    // ==================== Programmatic scrolling ====================

    /**
     * Scrolls vertically by a pixel delta. Repeated requests accumulate at the
     * pending command target until interrupted. During wheel motion, the delta
     * is measured from the current position.
     *
     * @param deltaY signed distance, positive down
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollBy(double deltaY) {
        scroll(Orientation.VERTICAL, deltaY, true);
    }

    /**
     * Adds pixel deltas to each running command's target or to the current
     * position on that axis. A zero delta leaves that axis alone.
     *
     * @param deltaX signed distance, positive toward the end of the content
     * @param deltaY signed distance, positive down
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollBy(double deltaX, double deltaY) {
        scroll(Orientation.HORIZONTAL, deltaX, true);
        scrollBy(deltaY);
    }

    /**
     * Replaces the vertical target, leaving horizontal scrolling alone.
     *
     * @param y pixel offset from the top of the content
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollTo(double y) {
        scroll(Orientation.VERTICAL, y, false);
    }

    /**
     * Replaces the targets on both axes with absolute pixel offsets.
     *
     * @param x offset from the content's leading edge, the right edge for RTL content
     * @param y offset from the top of the content
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollTo(double x, double y) {
        scroll(Orientation.HORIZONTAL, x, false);
        scrollTo(y);
    }

    /**
     * Scrolls to the top without changing the horizontal position.
     *
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollToTop() {
        scrollTo(0.0);
    }

    /**
     * Scrolls vertically to the current bottom. Later additions to the content
     * do not trigger another request.
     *
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollToBottom() {
        if (readyForCommand()) {
            scrollTo(adapter.getMaxOffsetY());
        }
    }

    /**
     * Brings a node into view with the least movement on each axis.
     * Equivalent to {@link #scrollTo(Node, RXScrollAlignment)} with
     * {@link RXScrollAlignment#NEAREST}.
     *
     * @param target the content or a descendant, ignored if {@code null}
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollTo(Node target) {
        scrollTo(target, RXScrollAlignment.NEAREST);
    }

    /**
     * Aligns the node's layout bounds on each enabled axis without moving focus.
     * The target must be the content or a descendant connected by ordinary 2D
     * parent transforms. Requests crossing a nested scroll pane or subscene are
     * ignored. The nested pane itself can be a target.
     *
     * <p>The bounds are measured once. Clipping, visibility and later changes
     * to the node's position are outside this operation.
     *
     * @param target the node to reveal, ignored if {@code null} or outside the content
     * @param alignment placement within the viewport, defaulting to
     *                  {@link RXScrollAlignment#NEAREST} when {@code null}
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void scrollTo(Node target, RXScrollAlignment alignment) {
        if (!readyForCommand() || target == null) {
            return;
        }
        Node content = scrollPane.getContent();
        // Transform once: converting a bounding box through scene coordinates
        // can enlarge it when an ancestor of the pane is rotated.
        Affine path = new Affine();
        for (Node node = target; node != content; node = node.getParent()) {
            Transform transform = node.getLocalToParentTransform();
            if (node.getParent() == null || node.getParent() instanceof ScrollPane || !transform.isType2D()) {
                return;
            }
            path.prepend(transform);
        }
        Bounds bounds = path.transform(target.getLayoutBounds());
        Bounds area = content.getLayoutBounds();
        RXScrollAlignment resolved = alignment == null ? RXScrollAlignment.NEAREST : alignment;
        double x = alignedOffset(bounds.getMinX() - area.getMinX(), bounds.getWidth(),
                adapter.getViewportWidth(), adapter.getOffsetX(), resolved);
        double y = alignedOffset(bounds.getMinY() - area.getMinY(), bounds.getHeight(),
                adapter.getViewportHeight(), adapter.getOffsetY(), resolved);
        scrollTo(x, y);
    }

    private static double alignedOffset(double start, double size, double viewport, double current,
                                        RXScrollAlignment alignment) {
        double end = start + size - viewport;
        return switch (alignment) {
            case START -> start;
            case CENTER -> (start + end) / 2.0;
            case END -> end;
            // For oversized nodes the two limits reverse. Keep an already covered viewport still.
            case NEAREST -> RXMath.clamp(current, Math.min(start, end), Math.max(start, end));
        };
    }

    private boolean readyForCommand() {
        RXSmoothScrollSupport.checkFxThread();
        return !disposed && scrollPane.getScene() != null && scrollPane.getContent() != null;
    }

    private void scroll(Orientation axis, double pixels, boolean relative) {
        if (!readyForCommand()) {
            return;
        }
        boolean horizontal = axis == Orientation.HORIZONTAL;
        double viewport = horizontal ? adapter.getViewportWidth() : adapter.getViewportHeight();
        if (viewport <= 0.0 || !Double.isFinite(viewport)
                || (horizontal && getAxis() == RXScrollAxis.VERTICAL)
                || (!horizontal && getAxis() == RXScrollAxis.HORIZONTAL)) {
            return;
        }
        Duration time = isEnabled() && !isReducedMotion() ? getDuration() : Duration.ZERO;
        engine.scroll(axis, pixels, relative, time, getInterpolator());
    }

    // ==================== Lifecycle ====================

    /**
     * Stops active animations without uninstalling the scroller.
     */
    public void stop() {
        engine.stop();
    }

    /**
     * Disposes this scroller. The method is idempotent.
     *
     * @throws IllegalStateException if called off the JavaFX Application Thread
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        RXSmoothScrollSupport.checkFxThread();
        disposed = true;
        detachEventNode();
        detachContent(observedContent);
        scrollPane.contentProperty().removeListener(contentListener);
        scrollPane.skinProperty().removeListener(skinListener);
        scrollPane.sceneProperty().removeListener(sceneListener);
        scrollPane.hvalueProperty().removeListener(scrollValueListener);
        scrollPane.vvalueProperty().removeListener(scrollValueListener);
        scrollPane.removeEventFilter(MouseEvent.MOUSE_PRESSED, pressFilter);
        engine.dispose();
        if (scrollPane.getProperties().get(RXSmoothScrollSupport.SCROLLER_KEY) == this) {
            scrollPane.getProperties().remove(RXSmoothScrollSupport.SCROLLER_KEY);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void close() {
        dispose();
    }

    /**
     * Returns whether this scroller has been disposed.
     *
     * @return {@code true} after disposal
     */
    public boolean isDisposed() {
        return disposed;
    }

    // ==================== Internals ====================

    private void onScroll(ScrollEvent event) {
        if (disposed || event.isConsumed() || event.isDirect()) {
            return;
        }
        boolean consume = engine.handleScroll(event, getAxis(), getDuration(), getInterpolator(),
                getWheelMultiplier(), getMode(), getBoundaryPolicy(), isShiftWheelHorizontal(), isReducedMotion(),
                isEnabled(), false);
        if (consume) {
            event.consume();
        }
    }

    private void onPressed(MouseEvent event) {
        if (!disposed) {
            engine.holdStill();
        }
    }

    private void onExternalScrollValueChanged() {
        if (disposed || adapter.isWritingScrollValue() || !engine.isRunning()) {
            return;
        }
        engine.stop();
        engine.snapToCurrentOffsets();
    }

    private void attachContent(Node content) {
        observedContent = content;
        if (content != null) {
            content.parentProperty().addListener(contentParentListener);
        }
    }

    private void detachContent(Node content) {
        if (content != null) {
            content.parentProperty().removeListener(contentParentListener);
        }
        if (observedContent == content) {
            observedContent = null;
        }
    }

    private void reattachEventNode() {
        if (disposed) {
            return;
        }
        engine.cancelCommands();
        Node next = adapter.eventNode();
        if (eventNode == next) {
            return;
        }
        detachEventNode();
        eventNode = next;
        if (eventNode != null) {
            eventNode.addEventHandler(ScrollEvent.SCROLL, scrollHandler);
        }
    }

    private void detachEventNode() {
        if (eventNode != null) {
            eventNode.removeEventHandler(ScrollEvent.SCROLL, scrollHandler);
            eventNode = null;
        }
    }
}
