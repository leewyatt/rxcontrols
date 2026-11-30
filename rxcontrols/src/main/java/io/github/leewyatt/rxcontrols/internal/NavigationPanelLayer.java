package io.github.leewyatt.rxcontrols.internal;

import javafx.scene.layout.Pane;

/**
 * The layer of an {@code RXOverlayPane} that carries the open panels of
 * navigation menus, above the content and below the snackbars, dialogs and
 * bursts. Each panel is an unmanaged child that places and sizes itself, so
 * the layer has no layout of its own.
 */
public final class NavigationPanelLayer extends Pane {

    /**
     * Creates an empty layer.
     */
    public NavigationPanelLayer() {
        // Region turns pickOnBounds on; the empty parts of the layer must let
        // the mouse through to the content below.
        setPickOnBounds(false);
    }
}
