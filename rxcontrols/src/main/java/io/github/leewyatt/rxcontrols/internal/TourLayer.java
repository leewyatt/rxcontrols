package io.github.leewyatt.rxcontrols.internal;

import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;

/**
 * The layer of an {@code RXOverlayPane} that carries a running guided tour,
 * above the dialogs and below the bursts. The tour is an unmanaged child that
 * the layer stretches over its whole area, so the tour is a layout root: its
 * card moving on every frame never asks the layer for a new layout. The empty
 * parts of the layer let the mouse through, and what reaches past its edges
 * is cut off.
 */
public final class TourLayer extends Region {

    /**
     * Creates an empty layer.
     */
    public TourLayer() {
        // Region turns pickOnBounds on; the empty parts of the layer must let
        // the mouse through to the content below.
        setPickOnBounds(false);
        // A pane inside the window has to cut off a card that reaches past it,
        // or the card shows over the content beside the pane.
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren() {
        double width = getWidth();
        double height = getHeight();
        for (Node child : getChildren()) {
            child.resizeRelocate(0.0, 0.0, width, height);
        }
    }
}
