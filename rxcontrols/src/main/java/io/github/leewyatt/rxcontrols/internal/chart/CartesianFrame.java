package io.github.leewyatt.rxcontrols.internal.chart;

/**
 * Where the categories and values of a Cartesian chart are on the screen at the moment.
 * Drawing code works with a position along the categories and one along the values, and
 * turns them into x and y last, so it does not care about the orientation.
 */
final class CartesianFrame {

    private static final double TOLERANCE = 0.5;

    /** How far a value label may stick out before the first or behind the last category. */
    private static final double LABEL_OVERHANG = 8.0;

    boolean horizontal;
    double left;
    double top;
    double width;
    double height;

    /** The room for value labels beyond the highest and below the lowest value. */
    double highRoom;
    double lowRoom;

    /** The part of the categories that the entrance has uncovered. */
    double uncovered;

    /** How many categories the picture is still moved towards the end. */
    double slide;

    /** The number of categories, a fraction while it changes. */
    double span;

    /** The room before the first category and behind the last, in categories: half a one with bars. */
    double pad;

    double categoryLength() {
        return horizontal ? height : width;
    }

    double categoryStart() {
        return horizontal ? top : left;
    }

    /** The distance between two categories. */
    double step() {
        double steps = span - 1.0 + 2.0 * pad;
        return steps > 0.0 ? categoryLength() / steps : categoryLength();
    }

    /** The position of a category. */
    double category(double index) {
        if (span - 1.0 + 2.0 * pad <= 0.0) {
            return categoryStart() + categoryLength() / 2.0;
        }
        return categoryStart() + (index + slide + pad) * step();
    }

    /** The index of the category at a position, between two of them a fraction. */
    double index(double position) {
        return (position - categoryStart()) / step() - slide - (span - 1.0 + 2.0 * pad <= 0.0 ? 0.5 : pad);
    }

    /** The position of a value on an axis from lower to upper. */
    double value(double value, double lower, double upper) {
        double share = upper > lower ? (value - lower) / (upper - lower) : 0.0;
        return horizontal ? left + width * share : top + height * (1.0 - share);
    }

    /** Whether a position along the categories is in the area of the chart. */
    boolean covers(double category) {
        return category >= categoryStart() - TOLERANCE && category <= categoryStart() + categoryLength() + TOLERANCE;
    }

    /** Whether a point is in the area of the chart. */
    boolean covers(double category, double value) {
        double start = horizontal ? left : top;
        double end = start + (horizontal ? width : height);
        return covers(category) && value >= start - TOLERANCE && value <= end + TOLERANCE;
    }

    /** Whether a box is in the area of the chart or in the room for value labels. */
    boolean holds(double x, double y, double boxWidth, double boxHeight) {
        return x >= left - (horizontal ? lowRoom : LABEL_OVERHANG) - TOLERANCE
                && x + boxWidth <= left + width + (horizontal ? highRoom : LABEL_OVERHANG) + TOLERANCE
                && y >= top - (horizontal ? LABEL_OVERHANG : highRoom) - TOLERANCE
                && y + boxHeight <= top + height + (horizontal ? LABEL_OVERHANG : lowRoom) + TOLERANCE;
    }

    double x(double category, double value) {
        return horizontal ? value : category;
    }

    double y(double category, double value) {
        return horizontal ? category : value;
    }
}
