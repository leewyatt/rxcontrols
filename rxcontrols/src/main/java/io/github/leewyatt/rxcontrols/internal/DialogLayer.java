package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXDialog;

import javafx.scene.layout.StackPane;

/**
 * The layer of an {@code RXOverlayPane} that carries its open dialogs. Each
 * dialog fills the layer, so its skin can paint a backdrop over the whole pane
 * and a centered card; later children stack above earlier ones. The dialogs'
 * own skins give the backdrop to the top-most modal dialog and focus to the
 * top-most dialog.
 *
 * <p>The layer is driven by {@link RXDialog} (show attaches, hide-completed
 * detaches), not by the skin, which keeps scene-graph mounting out of the
 * skin.</p>
 */
public final class DialogLayer extends StackPane {

    /**
     * Creates an empty layer.
     */
    public DialogLayer() {
        // Region turns pickOnBounds on; the empty parts of the layer must let
        // the mouse through to the content below.
        setPickOnBounds(false);
    }

    /**
     * Puts the dialog on top of this layer's stack.
     *
     * @param dialog the dialog to show
     */
    public void attach(RXDialog<?> dialog) {
        // A previous show may have left the dialog in a layer (a re-show while
        // its close is still running, possibly in another pane): take it out of
        // there first, so that it is never added twice.
        detach(dialog);
        getChildren().add(dialog);
    }

    /**
     * Takes the dialog out of the layer it is in. Does nothing if it is in
     * none.
     *
     * @param dialog the dialog to detach
     */
    public static void detach(RXDialog<?> dialog) {
        if (dialog.getParent() instanceof DialogLayer layer) {
            layer.getChildren().remove(dialog);
        }
    }
}
