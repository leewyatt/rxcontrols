package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTemporalViewBase;
import javafx.scene.input.KeyEvent;

/**
 * Shared base of the date / time view skins, which pickers host in their popups. A
 * view handles its own keys while it is focused; a picker routes keys to the same
 * entry point from its fields, since its popup never takes focus.
 *
 * @param <C> the view type
 */
abstract class TemporalViewSkinBase<C extends RXTemporalViewBase<?>> extends RXSkinBase<C> {

    /**
     * Creates the skin.
     *
     * @param control the view
     */
    TemporalViewSkinBase(C control) {
        super(control);
    }

    /**
     * Handles a key pressed on (or routed to) the view.
     *
     * @param event the key event
     * @return {@code true} if the key was handled and should be consumed
     */
    abstract boolean handleKey(KeyEvent event);

    /**
     * Returns whether a keyboard cursor is currently shown, i.e. whether further
     * arrow / Home / End / Enter keys belong to the view rather than to a text field.
     *
     * @return {@code true} if the keyboard cursor is shown
     */
    abstract boolean isKeyboardCursorVisible();

    /**
     * Hides the keyboard cursor; the next navigation key re-seeds it.
     */
    abstract void clearKeyboardCursor();
}
