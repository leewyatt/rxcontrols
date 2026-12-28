package io.github.leewyatt.rxcontrols.internal;

import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;

/**
 * A layer of an {@code RXOverlayPane} that carries the hint cards and the
 * field icons of validation feedback. A dialog's layer sits directly above
 * it in the dialog stack. The pane also has separate layers for its content
 * and the remaining overlays. Each card and icon is an unmanaged child that
 * places and sizes itself, so the layer has no layout of its own. Only the icons take the
 * mouse, for their tooltips: a card never stands between the user and a field
 * it covers, and the layer itself lets every other press through. What
 * reaches past the layer's edges is cut off.
 */
public final class ValidationHintLayer extends Pane {

    /**
     * Creates an empty layer.
     */
    public ValidationHintLayer() {
        getStyleClass().add("validation-hint-layer");
        setPickOnBounds(false);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
    }
}
