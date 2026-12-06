package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollable;
import javafx.scene.Node;

/**
 * Smooth-scroll adapter for the Rx virtual viewport shell. The vertical axis is the
 * shell's own offset; the horizontal axis goes through the shell's horizontal hooks,
 * which do nothing unless a subclass scrolls sideways.
 */
final class VirtualViewportSmoothScrollable implements SmoothScrollable {

    private final VirtualViewportBase<?, ?> viewport;

    VirtualViewportSmoothScrollable(VirtualViewportBase<?, ?> viewport) {
        this.viewport = viewport;
    }

    /** {@inheritDoc} */
    @Override
    public Node eventNode() {
        return viewport;
    }

    /** {@inheritDoc} */
    @Override
    public double getOffsetX() {
        return viewport.horizontalScrollOffset();
    }

    /** {@inheritDoc} */
    @Override
    public double getOffsetY() {
        return viewport.verticalScrollOffset();
    }

    /** {@inheritDoc} */
    @Override
    public void setOffsetX(double value, boolean smoothFrame) {
        viewport.setHorizontalScrollOffset(value);
    }

    /** {@inheritDoc} */
    @Override
    public void setOffsetY(double value, boolean smoothFrame) {
        viewport.setVerticalScrollOffset(value);
    }

    /** {@inheritDoc} */
    @Override
    public double getMaxOffsetX() {
        return Math.max(0.0, viewport.maxHorizontalScrollOffset());
    }

    /** {@inheritDoc} */
    @Override
    public double getMaxOffsetY() {
        return viewport.maxVerticalScrollOffset();
    }

    /** {@inheritDoc} */
    @Override
    public double getViewportWidth() {
        return viewport.getWidth();
    }

    /** {@inheritDoc} */
    @Override
    public double getViewportHeight() {
        return viewport.getHeight();
    }

    /** {@inheritDoc} */
    @Override
    public double getHorizontalUnitIncrement() {
        return viewport.horizontalUnitIncrement();
    }

    /** {@inheritDoc} */
    @Override
    public double getVerticalUnitIncrement() {
        return viewport.verticalUnitIncrement();
    }

    /** {@inheritDoc} */
    @Override
    public boolean isHorizontalWritable() {
        return viewport.maxHorizontalScrollOffset() > 0.0;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isVerticalWritable() {
        return viewport.maxVerticalScrollOffset() > 0.0;
    }
}
