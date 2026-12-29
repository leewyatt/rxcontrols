package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

import java.util.List;

/**
 * Paints derived from the color of a data element, which a stylesheet cannot compute.
 */
final class ChartColors {

    private static final Color LIGHT_INK = Color.WHITE;
    private static final Color DARK_INK = Color.web("#121a30");

    private ChartColors() {
    }

    /**
     * Returns a gradient along the value axis.
     *
     * @param high       the color at the end of higher values
     * @param low        the color at the other end
     * @param horizontal whether the values run from left to right
     * @return the paint
     */
    static LinearGradient gradient(Color high, Color low, boolean horizontal) {
        return horizontal
                ? new LinearGradient(1.0, 0.0, 0.0, 0.0, true, CycleMethod.NO_CYCLE, stops(high, low))
                : new LinearGradient(0.0, 0.0, 0.0, 1.0, true, CycleMethod.NO_CYCLE, stops(high, low));
    }

    private static List<Stop> stops(Color high, Color low) {
        return List.of(new Stop(0.0, high), new Stop(1.0, low));
    }

    /** Returns the color with a part of its opacity. */
    static Color fade(Color color, double opacity) {
        return color.deriveColor(0.0, 1.0, 1.0, opacity);
    }

    /**
     * Returns the inline style that gives a label a text color. A color set by code would not
     * last: where an application redefines {@code -fx-base}, the theme's rule for labels
     * takes precedence over it.
     */
    static String textFillStyle(Color color) {
        return String.format("-fx-text-fill: #%02x%02x%02x;", Math.round(color.getRed() * 255.0),
                Math.round(color.getGreen() * 255.0), Math.round(color.getBlue() * 255.0));
    }

    /**
     * Returns the text color that reads better on a fill.
     */
    static Color ink(Color fill) {
        double luminance = 0.2126 * linear(fill.getRed()) + 0.7152 * linear(fill.getGreen())
                + 0.0722 * linear(fill.getBlue());
        // Where white and the dark ink have the same contrast; a little higher, since white reads
        // better on a saturated fill than the formula says.
        return luminance > 0.3 ? DARK_INK : LIGHT_INK;
    }

    private static double linear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}
