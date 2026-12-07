package io.github.leewyatt.rxcontrols.internal;

import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;

/**
 * A layer of an {@code RXOverlayPane} that carries the hint cards of
 * validation feedback. A pane has two: one right above its content, for the
 * fields in the content, and one above its dialogs, for the fields in a
 * dialog. Each card is an unmanaged child that places and sizes itself, so the
 * layer has no layout of its own. Nothing in the layer takes the mouse, so a
 * card never stands between the user and a field it covers. What reaches past
 * the layer's edges is cut off.
 */
public final class ValidationHintLayer extends Pane {

    /**
     * Creates an empty layer.
     */
    public ValidationHintLayer() {
        getStyleClass().add("validation-hint-layer");
        setPickOnBounds(false);
        setMouseTransparent(true);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
    }
}
