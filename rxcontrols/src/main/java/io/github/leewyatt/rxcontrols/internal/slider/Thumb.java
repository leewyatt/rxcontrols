package io.github.leewyatt.rxcontrols.internal.slider;

import io.github.leewyatt.rxcontrols.internal.ripple.RippleBehavior;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleLayer;
import io.github.leewyatt.rxcontrols.internal.ripple.StateOverlay;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Paint;

import java.util.function.BiPredicate;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * A focusable range slider thumb that exposes its own value and actions.
 * The skin places the {@link StateOverlay} halo below both thumbs and lays out
 * the bounded {@link RippleLayer} inside this thumb.
 */
public final class Thumb extends StackPane {

    private final DoubleSupplier value;
    private final BiPredicate<AccessibleAction, Object[]> actions;
    private final StateOverlay stateOverlay = new StateOverlay();
    private final RippleLayer rippleLayer = new RippleLayer();
    private final RippleBehavior inkBehavior;

    /**
     * Creates a thumb for one end of the range.
     *
     * @param value   supplies the thumb's value for the accessibility query
     * @param fill    supplies the ink fill
     * @param opacity supplies the ink peak opacity
     * @param side    the side pseudo-class ({@code lower} / {@code upper})
     * @param actions runs an accessibility action on this thumb; returns
     *                {@code false} for an action it does not handle
     */
    public Thumb(DoubleSupplier value, Supplier<Paint> fill, DoubleSupplier opacity, PseudoClass side,
                 BiPredicate<AccessibleAction, Object[]> actions) {
        this.value = value;
        this.actions = actions;
        getStyleClass().add("thumb");
        setAccessibleRole(AccessibleRole.THUMB);
        setFocusTraversable(true);
        pseudoClassStateChanged(side, true);

        stateOverlay.setClipMode(StateOverlay.ClipMode.CIRCLE, null);
        getChildren().add(rippleLayer);
        inkBehavior = new RippleBehavior(rippleLayer, fill, opacity);
    }

    // ==================== Accessibility ====================

    /** {@inheritDoc} */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.VALUE) {
            return value.getAsDouble();
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    /** {@inheritDoc} */
    @Override
    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        if (!actions.test(action, parameters)) {
            super.executeAccessibleAction(action, parameters);
        }
    }

    // ==================== Feedback ====================

    /**
     * Returns the unbounded halo overlay (placed below the thumb by the skin).
     *
     * @return the halo
     */
    public StateOverlay getStateOverlay() {
        return stateOverlay;
    }

    /**
     * Returns the bounded press ink layer (a child of the thumb).
     *
     * @return the ink layer
     */
    public RippleLayer getRippleLayer() {
        return rippleLayer;
    }

    /**
     * Sets the halo fill.
     *
     * @param fill the halo fill, or {@code null}
     */
    public void setFill(Paint fill) {
        stateOverlay.setFill(fill);
    }

    /**
     * Drives the halo toward the highest-priority active tier.
     *
     * @param hover   whether the pointer is over the thumb
     * @param focus   whether the thumb is focused
     * @param pressed whether the thumb is pressed
     * @param dragged whether the thumb's value is changing
     */
    public void setState(boolean hover, boolean focus, boolean pressed, boolean dragged) {
        stateOverlay.setState(hover, focus, pressed, dragged);
    }

    /**
     * Starts a centered press ink at the thumb center.
     *
     * @param centerX the thumb-local center x
     * @param centerY the thumb-local center y
     */
    public void pressInk(double centerX, double centerY) {
        inkBehavior.press(centerX, centerY, true);
    }

    /**
     * Releases the press ink.
     */
    public void releaseInk() {
        inkBehavior.release();
    }

    /**
     * Clears all live ink.
     */
    public void clearInk() {
        inkBehavior.clear();
    }

    /**
     * Releases the halo, clears the ink, and drops the ink clip.
     */
    public void dispose() {
        stateOverlay.reset();
        inkBehavior.clear();
        rippleLayer.clearClip();
    }
}
