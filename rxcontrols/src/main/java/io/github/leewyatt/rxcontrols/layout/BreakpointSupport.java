package io.github.leewyatt.rxcontrols.layout;

import javafx.css.PseudoClass;
import javafx.scene.Node;

/**
 * Shared breakpoint resolution and {@code :<name>} pseudo-class management for
 * responsive RX layout panes such as {@link RXRow} and
 * {@link RXMasonryPane}.
 *
 * <p>Centralizes the swap logic so each pane does not reimplement it: the
 * helper resolves the tier and flips the pseudo-classes on its owning pane.</p>
 *
 * <p>The pseudo-class is the tier's lowercase name (e.g. {@code :md}); the fixed
 * {@link RXBreakpoint} names never collide with JavaFX built-in pseudo-classes.</p>
 */
final class BreakpointSupport {

    private final Node owner;

    private PseudoClass activePseudoClass;

    /**
     * Creates the helper for a pane.
     *
     * @param owner the pane carrying the breakpoint pseudo-classes
     */
    BreakpointSupport(Node owner) {
        this.owner = owner;
    }

    /**
     * Returns the pseudo-class for a breakpoint, e.g. {@code md} for {@link RXBreakpoint#MD}.
     *
     * @param breakpoint the breakpoint
     * @return the pseudo-class
     */
    static PseudoClass pseudoClassFor(RXBreakpoint breakpoint) {
        return PseudoClass.getPseudoClass(breakpoint.cssName());
    }

    /**
     * Resolves the active breakpoint for {@code width} and swaps the pseudo-class
     * on the owning pane when it changes.
     *
     * @param profile the breakpoint profile
     * @param width   the width to resolve against
     * @return the resolved breakpoint
     */
    RXBreakpoint update(RXBreakpointProfile profile, double width) {
        RXBreakpoint breakpoint = profile.resolve(width);
        PseudoClass next = pseudoClassFor(breakpoint);
        if (next != activePseudoClass) {
            if (activePseudoClass != null) {
                owner.pseudoClassStateChanged(activePseudoClass, false);
            }
            owner.pseudoClassStateChanged(next, true);
            activePseudoClass = next;
        }
        return breakpoint;
    }
}
