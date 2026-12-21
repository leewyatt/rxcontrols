package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXTour;

import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;

/**
 * The layer of an {@code RXOverlayPane} that carries a running
 * {@link RXTour}, above the dialogs and below the bursts. The tour is an
 * unmanaged child that the layer stretches over its whole area, so the tour
 * is a layout root: its card moving on every frame never asks the layer for a
 * new layout. The empty parts of the layer let the mouse through, and what
 * reaches past its edges is cut off.
 *
 * <p>The layer is driven by {@link RXTour} (start attaches, the end of the
 * exit detaches), not by the skin.</p>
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
     * Adds the tour to this layer, stretched over it. A tour still in a layer
     * is taken out of there first.
     *
     * @param tour the tour to show
     */
    public void attach(RXTour tour) {
        detach(tour);
        tour.setManaged(false);
        getChildren().add(tour);
        tour.resizeRelocate(0.0, 0.0, getWidth(), getHeight());
    }

    /**
     * Takes the tour out of the layer it is in. Does nothing if it is in none.
     *
     * @param tour the tour to detach
     */
    public static void detach(RXTour tour) {
        if (tour.getParent() instanceof TourLayer layer) {
            layer.getChildren().remove(tour);
        }
    }

    /**
     * Returns the tour in this layer other than the given one, if any.
     *
     * @param tour the tour to leave out
     * @return another tour in the layer, or {@code null}
     */
    public RXTour otherTour(RXTour tour) {
        for (Node child : getChildren()) {
            if (child instanceof RXTour other && other != tour) {
                return other;
            }
        }
        return null;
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
