package io.github.leewyatt.rxcontrols.internal.chart;

import java.text.NumberFormat;

/**
 * Texts of numbers without a format of the application.
 */
public final class ChartTexts {

    private static final int DECIMALS = 2;
    private static final double ROUNDING_NOISE = 1e-9;

    private ChartTexts() {
    }

    /**
     * Formats a number for the default locale, with at most two decimals, or as many as a
     * number close to zero needs for two digits.
     *
     * @param value the number
     * @return the text
     */
    public static String number(double value) {
        double size = Math.abs(value);
        int needed = size > 0.0 && size < 1.0 ? 1 - (int) Math.floor(Math.log10(size)) : 0;
        return format(value, Math.max(DECIMALS, needed));
    }

    /**
     * Formats the value of a tick, with the decimals that tell it from its neighbors.
     *
     * @param value the value
     * @param unit  the distance between two ticks
     * @return the text
     */
    static String tick(double value, double unit) {
        return format(value, Math.max(0, 1 - (int) Math.floor(Math.log10(unit))));
    }

    private static String format(double value, int decimals) {
        NumberFormat format = NumberFormat.getInstance();
        format.setMaximumFractionDigits(decimals);
        return format.format(value);
    }

    /**
     * Returns the number to show while a text counts up or down: with the decimals of the
     * last one, so that they do not come and go.
     *
     * @param shown  the number of the moment
     * @param target the number at the end
     * @return the number
     */
    public static double counting(double shown, double target) {
        double factor = 1.0;
        for (int i = 0; i <= DECIMALS; i++) {
            if (Math.abs(target * factor - Math.rint(target * factor)) < ROUNDING_NOISE) {
                return Math.rint(shown * factor) / factor;
            }
            factor *= 10.0;
        }
        return shown;
    }
}
