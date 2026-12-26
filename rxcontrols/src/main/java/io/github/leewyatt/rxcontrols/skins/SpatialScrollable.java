package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollable;
import javafx.geometry.Orientation;

/** Lets the smooth-scrolling engine move a {@link SpatialViewport} on both axes. */
final class SpatialScrollable implements SmoothScrollable {

    /** One step of the wheel, of the arrow keys and of the scroll-bar buttons. */
    static final double UNIT_INCREMENT = 40;

    private final SpatialViewport<?> viewport;

    SpatialScrollable(SpatialViewport<?> viewport) {
        this.viewport = viewport;
    }

    @Override
    public double getOffsetX() {
        return viewport.offset(Orientation.HORIZONTAL);
    }

    @Override
    public double getOffsetY() {
        return viewport.offset(Orientation.VERTICAL);
    }

    @Override
    public void setOffsetX(double value, boolean smoothFrame) {
        viewport.setOffset(Orientation.HORIZONTAL, value);
    }

    @Override
    public void setOffsetY(double value, boolean smoothFrame) {
        viewport.setOffset(Orientation.VERTICAL, value);
    }

    @Override
    public double getMaxOffsetX() {
        return viewport.maxOffset(Orientation.HORIZONTAL);
    }

    @Override
    public double getMaxOffsetY() {
        return viewport.maxOffset(Orientation.VERTICAL);
    }

    @Override
    public double getViewportHeight() {
        return viewport.getViewHeight();
    }

    @Override
    public double getHorizontalUnitIncrement() {
        return UNIT_INCREMENT;
    }

    @Override
    public double getVerticalUnitIncrement() {
        return UNIT_INCREMENT;
    }

    @Override
    public boolean isHorizontalWritable() {
        return getMaxOffsetX() > 0;
    }

    @Override
    public boolean isVerticalWritable() {
        return getMaxOffsetY() > 0;
    }
}
