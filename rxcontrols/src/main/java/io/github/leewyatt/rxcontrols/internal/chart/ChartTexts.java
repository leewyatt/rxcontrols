package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.utils.RXFormat;

import javafx.geometry.NodeOrientation;
import javafx.scene.Node;

import java.text.NumberFormat;

/**
 * Texts of numbers without a format of the application.
 */
public final class ChartTexts {

    private static final int DECIMALS = 2;
    private static final double ROUNDING_NOISE = 1e-9;
    private static final double TICK_NOISE = 1e-6;
    private static final int MORE_DECIMALS = 3;
    private static final String SIGNS = "+-\u2212";
    private static final char LEFT_TO_RIGHT_MARK = '\u200E';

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
     * Formats the value of a tick, with the decimals that tell it from its neighbors, or more
     * if the first tick or the distance has a few more.
     *
     * @param value the value
     * @param lower the value of the first tick
     * @param unit  the distance between two ticks
     * @return the text
     */
    static String tick(double value, double lower, double unit) {
        int least = Math.max(0, 1 - (int) Math.floor(Math.log10(unit)));
        return format(value, Math.max(decimals(lower, least), decimals(unit, least)));
    }

    /** The number of decimals that write a number exactly, or the least if that takes many more. */
    private static int decimals(double number, int least) {
        for (int decimals = least; decimals <= least + MORE_DECIMALS; decimals++) {
            double shifted = number * Math.pow(10.0, decimals);
            if (Math.abs(shifted - Math.rint(shifted)) < TICK_NOISE) {
                return decimals;
            }
        }
        return least;
    }

    private static String format(double value, int decimals) {
        NumberFormat format = NumberFormat.getInstance();
        format.setMaximumFractionDigits(decimals);
        return format.format(value);
    }

    /**
     * Keeps the sign of a number in front of it. A {@code Text} in a right-to-left scene, other than
     * a {@code Label}, moves the sign behind the number.
     *
     * @param content the text, may be {@code null}
     * @param parent  the parent of the {@code Text}
     * @return the text to set
     */
    static String signInFront(String content, Node parent) {
        boolean signed = content != null && !content.isEmpty() && SIGNS.indexOf(content.charAt(0)) >= 0;
        return signed && parent.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT
                ? LEFT_TO_RIGHT_MARK + content : content;
    }

    /**
     * Adds the share of the whole to the text of a value, unless the text already is that share.
     *
     * @param value the text of the value
     * @param share the share, from 0 to 1, or not finite if there is no whole
     * @return the text of both
     */
    static String withShare(String value, double share) {
        if (!Double.isFinite(share)) {
            return value;
        }
        String percent = RXFormat.percent(share, 1);
        return percent.equals(value) ? percent : value + "  (" + percent + ")";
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
                // Adding 0 turns the negative zero, which would be written "-0", into 0.
                return Math.rint(shown * factor) / factor + 0.0;
            }
            factor *= 10.0;
        }
        return shown;
    }
}
