package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.event.RXAnimationEvent;
import io.github.leewyatt.rxcontrols.internal.chart.ChartTexts;
import io.github.leewyatt.rxcontrols.internal.chart.GaugeArc;
import io.github.leewyatt.rxcontrols.internal.chart.Tween;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Function;

/**
 * Default skin for {@link RXGauge}: the arc, the value with the caption in its middle, and
 * the bounds of the range below its ends.
 */
public class RXGaugeSkin extends RXSkinBase<RXGauge> {

    private static final Interpolator EASE = Interpolator.SPLINE(0.25, 0.7, 0.25, 1.0);
    private static final Color FALLBACK_COLOR = Color.web("#346cdf");
    private static final double PREF_RADIUS = 110.0;
    private static final double MIN_RADIUS = 30.0;
    private static final double LABEL_GAP = 8.0;
    private static final double TEXT_GAP = 2.0;

    /** The part of the hole that the texts in it take at most. */
    private static final double MAX_TEXT_SHARE = 0.9;

    private final InvalidationListener skinListener = observable -> activate();
    private final ReadOnlyBooleanProperty treeShowing = controlTreeShowingProperty();
    private final GaugeArc arc = new GaugeArc();
    private final Label value = new Label();
    private final Label caption = new Label();
    private final Label minBoundLabel = new Label();
    private final Label maxBoundLabel = new Label();
    // Like a clock face, the dial is not mirrored.
    private final Pane dial = new Pane(arc, value, caption, minBoundLabel, maxBoundLabel) {
        @Override
        protected void layoutChildren() {
            layoutDial(getWidth(), getHeight());
        }
    };
    private final Clock clock = new Clock();
    private final Tween shown = new Tween(0.0);
    private double progress = 1.0;
    private boolean activated;
    private boolean appeared;

    /**
     * Creates the skin for a gauge. It adds nothing to the gauge until it is its skin.
     *
     * @param control the gauge
     */
    public RXGaugeSkin(RXGauge control) {
        super(control);
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    private void activate() {
        RXGauge gauge = getSkinnable();
        if (activated || gauge == null || gauge.getSkin() != this) {
            return;
        }
        activated = true;
        dial.getStyleClass().add("dial");
        dial.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        value.getStyleClass().add("value");
        caption.getStyleClass().add("caption");
        minBoundLabel.getStyleClass().add("bound-label");
        maxBoundLabel.getStyleClass().add("bound-label");
        getChildren().add(dial);

        disposer.registerListener(gauge.valueProperty(), this::moveToValue);
        disposer.registerListener(gauge.minProperty(), this::updateTexts);
        disposer.registerListener(gauge.maxProperty(), this::updateTexts);
        disposer.registerListener(gauge.captionProperty(), this::updateTexts);
        disposer.registerListener(gauge.valueTextFactoryProperty(), this::updateTexts);
        disposer.registerListener(gauge.boundLabelsVisibleProperty(), this::updateTexts);
        disposer.registerListener(gauge.sweepAngleProperty(), this::updateTexts);
        disposer.registerListener(gauge.barThicknessProperty(), this::updateSize);
        disposer.registerListener(gauge.segmentCountProperty(), dial::requestLayout);
        disposer.registerListener(gauge.lowColorProperty(), dial::requestLayout);
        disposer.registerListener(gauge.highColorProperty(), dial::requestLayout);
        disposer.registerListener(gauge.animatedProperty(), this::moveToValue);
        disposer.registerListener(treeShowing, this::onShowingChanged);
        disposer.registerEventHandler(gauge, RXAnimationEvent.PLAY_ANIMATION, event -> {
            if (event.getTarget() == gauge) {
                event.consume();
                appeared = false;
                moveToValue();
            }
        });
        disposer.registerDisposeTask(clock::stop);
        updateTexts();
        moveToValue();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        getChildren().remove(dial);
    }

    // ==================== Value ====================

    private void onShowingChanged() {
        if (treeShowing.get()) {
            moveToValue();
        } else {
            jump();
        }
    }

    private void moveToValue() {
        RXGauge gauge = getSkinnable();
        double target = gauge.getValue();
        boolean empty = Double.isNaN(shown.target());
        if (treeShowing.get() && !appeared) {
            // The first appearance fills the arc from its start.
            appeared = true;
            shown.aim(gauge.getMin());
            shown.commit(1.0);
            progress = 1.0;
        }
        boolean changed = shown.aim(target);
        Duration duration = gauge.getAnimationDuration();
        boolean animates = treeShowing.get() && gauge.isAnimated() && duration != null
                && duration.greaterThan(Duration.ZERO) && !duration.isIndefinite();
        if (!animates) {
            shown.commit(progress);
            jump();
        } else if (changed) {
            shown.commit(EASE.interpolate(0.0, 1.0, progress));
            if (empty) {
                shown.startFrom(gauge.getMin());
            }
            clock.play(duration);
        }
    }

    private void jump() {
        clock.stop();
        progress = 1.0;
        dial.requestLayout();
    }

    private String text(double number) {
        Function<Number, String> factory = getSkinnable().getValueTextFactory();
        return Double.isNaN(number) ? "" : factory == null ? ChartTexts.number(number) : factory.apply(number);
    }

    private void updateTexts() {
        RXGauge gauge = getSkinnable();
        caption.setText(gauge.getCaption());
        minBoundLabel.setText(text(gauge.getMin()));
        maxBoundLabel.setText(text(gauge.getMax()));
        updateSize();
    }

    private void updateSize() {
        getSkinnable().requestLayout();
        dial.requestLayout();
    }

    // ==================== Size ====================

    private double sweep() {
        return RXMath.clamp(getSkinnable().getSweepAngle(), 60.0, 360.0);
    }

    /** Half the width of the arc, for a radius of 1. */
    private static double halfWidth(double sweep) {
        return sweep >= 180.0 ? 1.0 : Math.sin(Math.toRadians(sweep / 2.0));
    }

    /** How far the arc reaches below its center, for a radius of 1; negative if it ends above. */
    private static double depth(double sweep) {
        return -Math.cos(Math.toRadians(sweep / 2.0));
    }

    private double labelHeight() {
        // A full circle has no ends to label.
        boolean labeled = getSkinnable().isBoundLabelsVisible() && sweep() < 360.0;
        return labeled ? minBoundLabel.prefHeight(-1.0) + LABEL_GAP : 0.0;
    }

    /** How far the arc reaches below its center; negative if it ends above. */
    private double reach(double radius) {
        double depth = depth(sweep());
        return depth * (depth > 0.0 ? radius : Math.max(0.0, radius - barThickness()));
    }

    private double barThickness() {
        return Math.max(0.0, getSkinnable().getBarThickness());
    }

    private boolean isCaptioned() {
        return caption.getText() != null && !caption.getText().isEmpty();
    }

    private double textHeight() {
        return value.prefHeight(-1.0) + (isCaptioned() ? caption.prefHeight(-1.0) : 0.0);
    }

    /** How far below the center of the arc the texts start; negative if they start above. */
    private double textTop(double radius) {
        double height = textHeight();
        double reach = reach(radius);
        if (reach >= height / 2.0) {
            return -height / 2.0;
        }
        // In a half circle or less, the texts stand on the line between the ends, or hang below a flat arc.
        return Math.max(reach - height, Math.min(barThickness(), radius) + TEXT_GAP - radius);
    }

    private double heightFor(double radius) {
        return radius + Math.max(reach(radius) + labelHeight(), textTop(radius) + textHeight());
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset, double bottomInset,
                                     double leftInset) {
        return leftInset + 2.0 * MIN_RADIUS * halfWidth(sweep()) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        // Below a thick bar the texts hang lower, as soon as the arc is wide enough for all of it.
        return topInset + heightFor(RXMath.clamp(barThickness(), MIN_RADIUS, PREF_RADIUS)) + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        return leftInset + 2.0 * PREF_RADIUS * halfWidth(sweep()) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
                                       double leftInset) {
        return topInset + heightFor(PREF_RADIUS) + bottomInset;
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double width, double height) {
        dial.resizeRelocate(x, y, width, height);
    }

    private void layoutDial(double width, double height) {
        RXGauge gauge = getSkinnable();
        if (gauge == null) {
            return;
        }
        double sweep = sweep();
        double depth = depth(sweep);
        double free = height - labelHeight() + Math.min(0.0, depth) * barThickness();
        double radius = Math.max(0.0, Math.min(width / 2.0 / halfWidth(sweep), free / (1.0 + depth)));
        double thickness = Math.min(barThickness(), radius);
        double cx = width / 2.0;
        double cy = Math.max(0.0, (height - heightFor(radius)) / 2.0) + radius;
        double at = shown.at(EASE.interpolate(0.0, 1.0, progress));
        double range = gauge.getMax() - gauge.getMin();
        double share = range > 0.0 ? RXMath.clamp((at - gauge.getMin()) / range, 0.0, 1.0) : 0.0;
        arc.draw(cx, cy, radius, thickness, sweep, gauge.getSegmentCount(), share > 0.0 ? share : 0.0);
        Color high = gauge.getHighColor() == null ? FALLBACK_COLOR : gauge.getHighColor();
        arc.paint(gauge.getLowColor() == null ? high : gauge.getLowColor(), high, cx, radius);

        value.setText(text(ChartTexts.counting(at, shown.target())));
        placeTexts(cx, cy + textTop(radius), Math.min(width, (radius - thickness) * 2.0 * MAX_TEXT_SHARE));
        placeBounds(cx, cy + reach(radius) + LABEL_GAP,
                (radius - thickness / 2.0) * Math.sin(Math.toRadians(sweep / 2.0)), width);
    }

    private void placeTexts(double cx, double top, double room) {
        caption.setVisible(isCaptioned());
        place(value, cx, top, room);
        place(caption, cx, top + value.prefHeight(-1.0), room);
    }

    /** Centers the labels below the ends of the arc, or moves them in where they would reach beyond the gauge. */
    private void placeBounds(double cx, double top, double offset, double width) {
        double minWidth = Math.ceil(minBoundLabel.prefWidth(-1.0));
        double maxWidth = Math.ceil(maxBoundLabel.prefWidth(-1.0));
        double minCenter = Math.max(cx - offset, minWidth / 2.0);
        double maxCenter = Math.min(cx + offset, width - maxWidth / 2.0);
        double from = minCenter + minWidth / 2.0;
        double to = maxCenter - maxWidth / 2.0;
        boolean free = from + LABEL_GAP <= to;
        for (Label text : List.of(value, caption)) {
            boolean beside = text.isVisible() && text.getLayoutY() + text.getHeight() > top;
            free &= !beside || from + LABEL_GAP <= text.getLayoutX()
                    && text.getLayoutX() + text.getWidth() + LABEL_GAP <= to;
        }
        boolean labeled = getSkinnable().isBoundLabelsVisible() && free;
        minBoundLabel.setVisible(labeled);
        maxBoundLabel.setVisible(labeled);
        place(minBoundLabel, minCenter, top, Double.MAX_VALUE);
        place(maxBoundLabel, maxCenter, top, Double.MAX_VALUE);
    }

    private static void place(Label label, double centerX, double y, double maxWidth) {
        double width = Math.max(0.0, Math.min(Math.ceil(label.prefWidth(-1.0)), maxWidth));
        label.resizeRelocate(Math.rint(centerX - width / 2.0), Math.rint(y), width, label.prefHeight(-1.0));
    }

    private final class Clock extends Transition {

        private Clock() {
            setInterpolator(Interpolator.LINEAR);
        }

        private void play(Duration duration) {
            stop();
            progress = 0.0;
            setCycleDuration(duration);
            playFromStart();
        }

        @Override
        protected void interpolate(double fraction) {
            // A transition stopped by another animation of the same frame is still called once.
            if (getStatus() == Animation.Status.RUNNING) {
                progress = fraction;
                dial.requestLayout();
            }
        }
    }
}
