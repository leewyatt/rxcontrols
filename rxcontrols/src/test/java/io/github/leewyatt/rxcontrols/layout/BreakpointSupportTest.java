package io.github.leewyatt.rxcontrols.layout;

import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests for {@link BreakpointSupport}, the shared breakpoint resolution and
 * {@code :<name>} pseudo-class swapper.
 */
public class BreakpointSupportTest {

    /**
     * Verifies the pseudo-class is the bare breakpoint name (no prefix).
     */
    @Test
    public void pseudoClassUsesBreakpointName() {
        RXBreakpoint breakpoint = RXBreakpoint.MD;
        assertSame(PseudoClass.getPseudoClass("md"),
                BreakpointSupport.pseudoClassFor(breakpoint));
    }

    /**
     * Verifies the first update activates the resolved breakpoint's pseudo-class.
     */
    @Test
    public void firstUpdateActivatesPseudoClass() {
        Region owner = new Region();
        BreakpointSupport support = new BreakpointSupport(owner);

        RXBreakpoint resolved = support.update(RXBreakpointProfile.GRID_24_XL, 100.0);

        assertEquals(RXBreakpoint.XS, resolved);
        assertEquals(Set.of("xs"), pseudoClassNames(owner));
    }

    /**
     * Verifies an unchanged breakpoint keeps its single pseudo-class.
     */
    @Test
    public void unchangedBreakpointKeepsPseudoClass() {
        Region owner = new Region();
        BreakpointSupport support = new BreakpointSupport(owner);

        support.update(RXBreakpointProfile.GRID_24_XL, 100.0);
        support.update(RXBreakpointProfile.GRID_24_XL, 200.0);

        assertEquals(Set.of("xs"), pseudoClassNames(owner));
    }

    /**
     * Verifies a changed breakpoint clears the old pseudo-class and sets the new.
     */
    @Test
    public void changedBreakpointSwapsPseudoClass() {
        Region owner = new Region();
        BreakpointSupport support = new BreakpointSupport(owner);

        support.update(RXBreakpointProfile.GRID_24_XL, 100.0);
        RXBreakpoint resolved = support.update(RXBreakpointProfile.GRID_24_XL, 1000.0);

        assertEquals(RXBreakpoint.MD, resolved);
        assertEquals(Set.of("md"), pseudoClassNames(owner));
    }

    private static Set<String> pseudoClassNames(Node node) {
        return node.getPseudoClassStates().stream()
                .map(PseudoClass::getPseudoClassName)
                .collect(Collectors.toSet());
    }
}
