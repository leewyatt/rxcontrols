package io.github.leewyatt.rxcontrols.layout;

/**
 * Responsive breakpoint tiers, ordered from narrowest to widest.
 *
 * <p>The enum constant order is the width order:
 * {@code XS < SM < MD < LG < XL < XXL < XXXL}. A {@link RXBreakpointProfile}
 * binds the subset of tiers it uses to pixel thresholds; the same tier can
 * start at different widths in different profiles, so the threshold lives on
 * the profile, not on the tier. A naming convention with other tier labels maps
 * onto these tiers by its pixel thresholds; only the label changes.</p>
 *
 * <p>The lowercase constant name doubles as the CSS pseudo-class applied to a
 * responsive pane while that tier is active (for example {@link #MD} maps to
 * {@code :md}). The fixed tier names never collide with JavaFX built-in
 * pseudo-classes such as {@code hover} or {@code focused}.</p>
 */
public enum RXBreakpoint {

    /**
     * Extra small tier.
     */
    XS("xs"),
    /**
     * Small tier.
     */
    SM("sm"),
    /**
     * Medium tier.
     */
    MD("md"),
    /**
     * Large tier.
     */
    LG("lg"),
    /**
     * Extra large tier.
     */
    XL("xl"),
    /**
     * Double extra large tier.
     */
    XXL("xxl"),
    /**
     * Triple extra large tier.
     */
    XXXL("xxxl");

    private final String cssName;

    RXBreakpoint(String cssName) {
        this.cssName = cssName;
    }

    /**
     * Returns the lowercase CSS pseudo-class name for this tier (for example
     * {@code "md"} for {@link #MD}).
     *
     * @return the CSS pseudo-class name
     */
    public String cssName() {
        return cssName;
    }
}
