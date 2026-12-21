package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXDialog;

import javafx.scene.Node;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;

/**
 * The layer of an {@code RXOverlayPane} that carries its open dialogs. Each
 * dialog fills the layer, so its skin can paint a backdrop over the whole pane
 * and a centered card. Its optional validation layer follows it immediately,
 * so the backdrop of a later dialog covers both. The skins give the backdrop
 * to the top-most modal dialog and focus to the top-most dialog.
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
     * Returns the hint layer immediately above a dialog, creating it on first use.
     *
     * @param dialog a dialog attached to this layer
     * @return the layer for its validation icons and hint cards
     */
    public ValidationHintLayer ensureValidationHintLayer(RXDialog<?> dialog) {
        int index = getChildren().indexOf(dialog) + 1;
        ValidationHintLayer hints = hintLayerAt(index);
        if (hints == null) {
            hints = new ValidationHintLayer();
            // Feedback can be placed before the next StackPane layout pass.
            hints.resize(getWidth(), getHeight());
            getChildren().add(index, hints);
        }
        return hints;
    }

    private ValidationHintLayer hintLayerAt(int index) {
        return index < getChildren().size() && getChildren().get(index) instanceof ValidationHintLayer hints
                ? hints : null;
    }

    /**
     * Moves a dialog and its existing hint layer together.
     *
     * @param dialog a dialog attached to this layer
     * @param front whether to move to the front or the back
     * @return true if the dialog has a hint layer, even if the pair is already in place
     */
    public boolean moveWithHints(RXDialog<?> dialog, boolean front) {
        int index = getChildren().indexOf(dialog);
        ValidationHintLayer hints = hintLayerAt(index + 1);
        if (hints == null) {
            return false;
        }
        int end = index + 2;
        if (front ? end == getChildren().size() : index == 0) {
            return true;
        }
        // A single permutation keeps both nodes in the scene and preserves the focused field.
        List<Node> order = new ArrayList<>(getChildren());
        order.subList(index, end).clear();
        order.addAll(front ? order.size() : 0, List.of(dialog, hints));
        getChildren().setAll(order);
        return true;
    }

    /**
     * Takes the dialog out of the layer it is in. Does nothing if it is in
     * none.
     *
     * @param dialog the dialog to detach
     */
    public static void detach(RXDialog<?> dialog) {
        if (dialog.getParent() instanceof DialogLayer layer) {
            int index = layer.getChildren().indexOf(dialog);
            int end = layer.hintLayerAt(index + 1) == null ? index + 1 : index + 2;
            layer.getChildren().remove(index, end);
        }
    }
}
