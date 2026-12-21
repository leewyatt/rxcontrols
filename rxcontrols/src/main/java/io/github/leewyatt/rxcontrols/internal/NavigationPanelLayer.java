package io.github.leewyatt.rxcontrols.internal;

import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;

/**
 * The layer of an {@code RXOverlayPane} that carries the open panels of
 * navigation menus, above the content and below the snackbars, dialogs and
 * bursts. Each panel is an unmanaged child that places and sizes itself, so
 * the layer has no layout of its own. What reaches past the layer's edges is
 * cut off.
 */
public final class NavigationPanelLayer extends Pane {

    /**
     * Creates an empty layer.
     */
    public NavigationPanelLayer() {
        // Region turns pickOnBounds on; the empty parts of the layer must let
        // the mouse through to the content below.
        setPickOnBounds(false);
        // A pane that fills the window has the window cut off a panel wider
        // than the pane; a pane inside the window must do it itself, or the
        // panel shows over the content beside it.
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
    }
}
