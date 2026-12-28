package io.github.leewyatt.rxcontrols.layout;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the built-in {@link RXBreakpointProfile} presets, focused on the
 * {@code xxxl} boundary added to the default {@link RXBreakpointProfile#GRID_24_XXXL}
 * profile.
 */
public class RXBreakpointProfileTest {

    @Test
    public void grid24XxxlResolvesXxlAndXxxlBoundary() {
        assertEquals(RXBreakpoint.XXL, RXBreakpointProfile.GRID_24_XXXL.resolve(1600.0));
        assertEquals(RXBreakpoint.XXL, RXBreakpointProfile.GRID_24_XXXL.resolve(1919.0));
        assertEquals(RXBreakpoint.XXXL, RXBreakpointProfile.GRID_24_XXXL.resolve(1920.0));
        assertEquals(RXBreakpoint.XXXL, RXBreakpointProfile.GRID_24_XXXL.resolve(3840.0));
    }

    @Test
    public void grid24XxxlHasSevenBreakpointsEndingInXxxl() {
        assertEquals(24, RXBreakpointProfile.GRID_24_XXXL.getColumnCount());
        assertEquals(7, RXBreakpointProfile.GRID_24_XXXL.getBreakpoints().size());
        assertEquals(RXBreakpoint.XXXL,
                RXBreakpointProfile.GRID_24_XXXL.getBreakpoints().get(6));
    }

    @Test
    public void grid24XlHasNoXxxl() {
        assertEquals(5, RXBreakpointProfile.GRID_24_XL.getBreakpoints().size());
        assertEquals(RXBreakpoint.XL, RXBreakpointProfile.GRID_24_XL.resolve(3840.0));
    }
}
