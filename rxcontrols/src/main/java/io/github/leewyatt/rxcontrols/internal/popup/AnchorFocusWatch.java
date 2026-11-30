package io.github.leewyatt.rxcontrols.internal.popup;

import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.Scene;

/**
 * Watches the focus of an anchor's window while a popup is open, and reports
 * when a shortcut or the application moves it to a node outside the anchor.
 *
 * <p>A popup window cannot take the focus: every key typed in the anchor's
 * window is offered to the popup first. A popup left open after the focus has
 * moved on would keep taking the keys meant for the node that now has it, so
 * its owner closes it as if the user had pressed outside.
 *
 * <p>Moving into the anchor is not leaving (a popup opened on a press sees its
 * button take the focus after). A change from or to no focus owner is JavaFX
 * settling the focus itself (initial focus, a focused node removed or
 * disabled), not the user leaving. The watch goes on until {@link #stop()},
 * which the owner calls when the popup has closed.
 */
public final class AnchorFocusWatch {

    private final Runnable onLeft;
    private final ChangeListener<Node> focusListener = (obs, oldOwner, newOwner) -> onFocusMoved(oldOwner, newOwner);

    private Scene scene;
    private Node anchor;

    /**
     * Creates a watch that runs {@code onLeft} when the focus leaves the anchor.
     *
     * @param onLeft what to do when the focus has left, typically closing the popup
     */
    public AnchorFocusWatch(Runnable onLeft) {
        this.onLeft = onLeft;
    }

    /**
     * Starts watching the window the anchor is in, replacing an earlier watch. A
     * {@code null} anchor, or one without a scene, only stops the earlier watch.
     *
     * @param anchor the node the popup is open on
     */
    public void watch(Node anchor) {
        stop();
        Scene anchorScene = anchor == null ? null : anchor.getScene();
        if (anchorScene == null) {
            return;
        }
        this.anchor = anchor;
        scene = anchorScene;
        scene.focusOwnerProperty().addListener(focusListener);
    }

    /**
     * Stops watching. Idempotent.
     */
    public void stop() {
        if (scene != null) {
            scene.focusOwnerProperty().removeListener(focusListener);
            scene = null;
        }
        anchor = null;
    }

    private void onFocusMoved(Node oldOwner, Node newOwner) {
        if (anchor == null || oldOwner == null || newOwner == null) {
            return;
        }
        for (Node node = newOwner; node != null; node = node.getParent()) {
            if (node == anchor) {
                return;
            }
        }
        onLeft.run();
    }
}
