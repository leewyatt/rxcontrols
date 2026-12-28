package io.github.leewyatt.rxcontrols.animation.fill;

import javafx.scene.Node;
import javafx.scene.shape.Rectangle;

/**
 * Fill sweep from the left edge to the right edge.
 */
public final class FillAnimLeftToRight implements FillAnimation {

    /**
     * Creates a left-to-right fill sweep.
     */
    public FillAnimLeftToRight() {
    }

    /** {@inheritDoc} */
    @Override
    public Node createClip() {
        return new Rectangle();
    }

    /** {@inheritDoc} */
    @Override
    public void update(Node clip, double progress, double width, double height) {
        Rectangle rect = (Rectangle) clip;
        rect.setX(0.0);
        rect.setY(0.0);
        rect.setWidth(progress * width);
        rect.setHeight(height);
    }
}
