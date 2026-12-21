package io.github.leewyatt.rxcontrols.layout;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Defines the column count and pixel thresholds for the responsive
 * {@link RXBreakpoint} tiers used by a responsive row.
 *
 * <p>A profile maps the subset of tiers it uses to inclusive minimum widths and
 * pairs them with a column count. The {@link RXBreakpoint} tier is the fixed
 * identity; the pixel threshold is profile-relative, so different frameworks
 * reuse the same tier at different widths.</p>
 *
 * <p>Three built-in presets are provided, each named by its column count and
 * highest tier. {@link #GRID_24_XXXL} is the default because it matches this
 * library's grid API (24 columns, {@code XS..XXXL}). Each preset uses the same
 * thresholds as a common web component library, so users of that library can
 * pick a familiar grid; the presets are fixed and do not follow later changes
 * in those libraries. Any other convention can be built with
 * {@link #of(int, Map)} or {@link #builder()}.</p>
 *
 * <p>Built-in presets:</p>
 * <pre>
 *                  cols  XS   SM    MD    LG     XL     XXL    XXXL   same as
 *   GRID_24_XXXL    24   0    576   768   992    1200   1600   1920   Ant Design 6.3
 *   GRID_24_XL      24   0    768   992   1200   1920   --     --     Element UI, Element Plus
 *   GRID_12_XXL     12   0    576   768   992    1200   1400   --     Bootstrap 5
 * </pre>
 *
 * <p>A tier name does not mean the same width in every preset: {@code XL}
 * starts at 1200 in {@link #GRID_24_XXXL} but at 1920 in {@link #GRID_24_XL}.</p>
 */
public final class RXBreakpointProfile {

    /**
     * Library default: 24 columns and XS/SM/MD/LG/XL/XXL/XXXL thresholds, the
     * same as Ant Design 6.3 ({@code XXXL} = 1920). Shares the XS..XL thresholds
     * with {@link #GRID_12_XXL}.
     */
    public static final RXBreakpointProfile GRID_24_XXXL = builder()
            .columnCount(24)
            .breakpoint(RXBreakpoint.XS, 0.0)
            .breakpoint(RXBreakpoint.SM, 576.0)
            .breakpoint(RXBreakpoint.MD, 768.0)
            .breakpoint(RXBreakpoint.LG, 992.0)
            .breakpoint(RXBreakpoint.XL, 1200.0)
            .breakpoint(RXBreakpoint.XXL, 1600.0)
            .breakpoint(RXBreakpoint.XXXL, 1920.0)
            .build();

    /**
     * 24 columns and XS/SM/MD/LG/XL thresholds, the same as Element UI and
     * Element Plus. Its tiers start wider than in {@link #GRID_24_XXXL}
     * ({@code SM} = 768, {@code XL} = 1920).
     */
    public static final RXBreakpointProfile GRID_24_XL = builder()
            .columnCount(24)
            .breakpoint(RXBreakpoint.XS, 0.0)
            .breakpoint(RXBreakpoint.SM, 768.0)
            .breakpoint(RXBreakpoint.MD, 992.0)
            .breakpoint(RXBreakpoint.LG, 1200.0)
            .breakpoint(RXBreakpoint.XL, 1920.0)
            .build();

    /**
     * 12 columns and XS/SM/MD/LG/XL/XXL thresholds, the same as Bootstrap 5
     * ({@code XXL} = 1400).
     */
    public static final RXBreakpointProfile GRID_12_XXL = builder()
            .columnCount(12)
            .breakpoint(RXBreakpoint.XS, 0.0)
            .breakpoint(RXBreakpoint.SM, 576.0)
            .breakpoint(RXBreakpoint.MD, 768.0)
            .breakpoint(RXBreakpoint.LG, 992.0)
            .breakpoint(RXBreakpoint.XL, 1200.0)
            .breakpoint(RXBreakpoint.XXL, 1400.0)
            .build();

    private final int columnCount;
    private final EnumMap<RXBreakpoint, Double> minWidths;
    private final List<RXBreakpoint> breakpoints;

    private RXBreakpointProfile(int columnCount, EnumMap<RXBreakpoint, Double> minWidths) {
        this.columnCount = columnCount;
        this.minWidths = minWidths;
        List<RXBreakpoint> sorted = new ArrayList<>(minWidths.keySet());
        sorted.sort(Comparator.comparingDouble((RXBreakpoint breakpoint) -> minWidths.get(breakpoint))
                .thenComparingInt(RXBreakpoint::ordinal));
        this.breakpoints = List.copyOf(sorted);
    }

    /**
     * Creates a profile with the given column count and tier thresholds.
     *
     * @param columnCount the default number of columns
     * @param minWidths the inclusive minimum width for each tier the profile uses
     * @return the profile
     * @throws NullPointerException     if {@code minWidths} or one of its keys or
     *                                  values is {@code null}
     * @throws IllegalArgumentException if {@code columnCount <= 0}, the map is empty,
     *                                  or a width is not finite and non-negative
     */
    public static RXBreakpointProfile of(int columnCount, Map<RXBreakpoint, Double> minWidths) {
        Objects.requireNonNull(minWidths, "minWidths cannot be null");
        if (columnCount <= 0) {
            throw new IllegalArgumentException("columnCount must be greater than zero");
        }
        if (minWidths.isEmpty()) {
            throw new IllegalArgumentException("minWidths cannot be empty");
        }

        EnumMap<RXBreakpoint, Double> copy = new EnumMap<>(RXBreakpoint.class);
        for (Map.Entry<RXBreakpoint, Double> entry : minWidths.entrySet()) {
            RXBreakpoint breakpoint = Objects.requireNonNull(entry.getKey(), "breakpoint cannot be null");
            Double minWidth = Objects.requireNonNull(entry.getValue(), "minWidth cannot be null");
            if (!Double.isFinite(minWidth) || minWidth < 0.0) {
                throw new IllegalArgumentException("minWidth must be finite and non-negative");
            }
            copy.put(breakpoint, minWidth);
        }
        return new RXBreakpointProfile(columnCount, copy);
    }

    /**
     * Creates a builder for a custom profile.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns this profile's default column count.
     *
     * @return the column count
     */
    public int getColumnCount() {
        return columnCount;
    }

    /**
     * Returns the tiers this profile uses, in ascending minimum-width order.
     *
     * @return the ordered tiers
     */
    public List<RXBreakpoint> getBreakpoints() {
        return breakpoints;
    }

    /**
     * Returns the inclusive minimum width this profile assigns to a tier.
     *
     * @param breakpoint the tier
     * @return the minimum width
     * @throws NullPointerException     if {@code breakpoint} is {@code null}
     * @throws IllegalArgumentException if this profile does not use the tier
     */
    public double minWidthOf(RXBreakpoint breakpoint) {
        Objects.requireNonNull(breakpoint, "breakpoint cannot be null");
        Double minWidth = minWidths.get(breakpoint);
        if (minWidth == null) {
            throw new IllegalArgumentException("profile does not use breakpoint: " + breakpoint);
        }
        return minWidth;
    }

    /**
     * Resolves the active tier for the given row width. A NaN or negative width is
     * treated as {@code 0}.
     *
     * @param width the row width
     * @return the widest tier whose minimum width is not greater than
     *         {@code width}, or the narrowest tier when {@code width} is below every
     *         threshold
     */
    public RXBreakpoint resolve(double width) {
        double normalizedWidth = Double.isNaN(width) || width < 0.0 ? 0.0 : width;
        RXBreakpoint resolved = breakpoints.get(0);
        for (RXBreakpoint breakpoint : breakpoints) {
            if (minWidths.get(breakpoint) <= normalizedWidth) {
                resolved = breakpoint;
            } else {
                break;
            }
        }
        return resolved;
    }

    /**
     * Builder for {@link RXBreakpointProfile}.
     */
    public static final class Builder {

        private int columnCount = -1;
        private final EnumMap<RXBreakpoint, Double> minWidths = new EnumMap<>(RXBreakpoint.class);

        private Builder() {
        }

        /**
         * Sets the default column count.
         *
         * @param columnCount the column count
         * @return this builder
         * @throws IllegalArgumentException if {@code columnCount <= 0}
         */
        public Builder columnCount(int columnCount) {
            if (columnCount <= 0) {
                throw new IllegalArgumentException("columnCount must be greater than zero");
            }
            this.columnCount = columnCount;
            return this;
        }

        /**
         * Adds or replaces a tier threshold.
         *
         * @param breakpoint the tier
         * @param minWidth   the inclusive minimum width
         * @return this builder
         * @throws NullPointerException     if {@code breakpoint} is {@code null}
         * @throws IllegalArgumentException if the width is not finite and
         *                                  non-negative
         */
        public Builder breakpoint(RXBreakpoint breakpoint, double minWidth) {
            Objects.requireNonNull(breakpoint, "breakpoint cannot be null");
            if (!Double.isFinite(minWidth) || minWidth < 0.0) {
                throw new IllegalArgumentException("minWidth must be finite and non-negative");
            }
            minWidths.put(breakpoint, minWidth);
            return this;
        }

        /**
         * Builds the profile.
         *
         * @return the profile
         * @throws IllegalStateException    if the column count was not set
         * @throws IllegalArgumentException if no tier was added
         */
        public RXBreakpointProfile build() {
            if (columnCount <= 0) {
                throw new IllegalStateException("columnCount must be set before build");
            }
            return RXBreakpointProfile.of(columnCount, minWidths);
        }
    }
}
