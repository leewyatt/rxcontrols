package io.github.leewyatt.rxcontrols;

import javafx.css.PseudoClass;
import javafx.scene.control.Control;
import javafx.scene.control.SkinBase;
import javafx.scene.shape.Rectangle;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A minimal skin of another class for skin-switch tests. Like any replacement
 * skin, it is constructed, and sets up the control, before the old skin is
 * disposed: it adds one marker node with {@code add}, installs its own clip and
 * turns the given pseudo-classes on. Once the old skin is disposed, the control
 * should hold the marker alone and keep this skin's clip and pseudo-classes.
 *
 * @param <C> the control type
 */
public final class ReplacementSkin<C extends Control> extends SkinBase<C> {

    private final Rectangle marker = new Rectangle(4.0, 4.0);
    private final Rectangle clip = new Rectangle();
    private final List<PseudoClass> pseudoClasses;

    private ReplacementSkin(C control, PseudoClass... pseudoClasses) {
        super(control);
        this.pseudoClasses = List.of(pseudoClasses);
        getChildren().add(marker);
        control.setClip(clip);
        for (PseudoClass pseudoClass : pseudoClasses) {
            control.pseudoClassStateChanged(pseudoClass, true);
        }
    }

    /**
     * Replaces the control's skin with a new replacement skin.
     *
     * @param control       the control whose skin is replaced
     * @param pseudoClasses pseudo-classes the replacement skin turns on
     * @param <C>           the control type
     * @return the installed replacement skin
     */
    public static <C extends Control> ReplacementSkin<C> install(C control, PseudoClass... pseudoClasses) {
        ReplacementSkin<C> skin = new ReplacementSkin<>(control, pseudoClasses);
        control.setSkin(skin);
        assertSame(skin, control.getSkin(), "the replacement skin is installed");
        return skin;
    }

    /**
     * Asserts that the disposed skin removed its own nodes and left this skin's
     * marker, clip and pseudo-classes in place.
     */
    public void assertOldSkinCleanedUp() {
        C control = getSkinnable();
        assertEquals(List.of(marker), control.getChildrenUnmodifiable(),
                "only the replacement skin's node is left in the control");
        assertSame(clip, control.getClip(), "the replacement skin's clip is kept");
        for (PseudoClass pseudoClass : pseudoClasses) {
            assertTrue(control.getPseudoClassStates().contains(pseudoClass),
                    "the replacement skin's :" + pseudoClass.getPseudoClassName() + " is kept");
        }
    }
}
