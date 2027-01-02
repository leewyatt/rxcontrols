package io.github.leewyatt.rxcontrols.bbcode;

import javafx.scene.paint.Color;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the values of tags.
 */
final class TagValues {

    private static final Pattern HEX_COLOR =
            Pattern.compile("#?([0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})");
    private static final Pattern COLOR_NAME = Pattern.compile("[a-zA-Z]+");
    private static final Pattern COLOR_FUNCTION = Pattern.compile("(?i)(rgb|hsl)a?\\([0-9.,%\\s]+\\)");

    private static final Pattern FONT_SIZE = Pattern.compile("([+-]?)(\\d{1,4}(?:\\.\\d{1,4})?)\\s*(px|pt|r?em|%)?");
    // How much larger or smaller than the surrounding text the sizes 1 to 7 are.
    private static final double[] SIZE_STEPS = {0.7, 0.85, 1, 1.2, 1.5, 1.8, 2.2};
    private static final int NORMAL_STEP = 3;
    // Without a unit, everything from here on is meant as a percentage.
    private static final double LEAST_PERCENTAGE = 50;
    private static final double PIXELS_PER_POINT = 96.0 / 72;
    private static final double MIN_SCALE = 0.5;
    private static final double MAX_SCALE = 4;
    private static final double MIN_PIXELS = 6;
    private static final double MAX_PIXELS = 72;

    private static final Pattern FONT_FAMILY = Pattern.compile("[^\\p{Cntrl};{}()<>\"]{1,100}");
    private static final Pattern DIMENSIONS = Pattern.compile("(\\d{1,5})(?:\\s*[xX*,]\\s*(\\d{1,5}))?");

    private TagValues() {
    }

    /**
     * A font size.
     *
     * @param scale  a multiple of the size of the surrounding text
     * @param pixels the size in pixels, or {@code 0} to go by {@code scale}
     */
    record FontSize(double scale, double pixels) {

        static FontSize relative(double scale) {
            return new FontSize(Math.max(MIN_SCALE, Math.min(scale, MAX_SCALE)), 0);
        }

        static FontSize absolute(double pixels) {
            return new FontSize(1, Math.max(MIN_PIXELS, Math.min(pixels, MAX_PIXELS)));
        }
    }

    /** Returns the color, or {@code null} if there is none of that name. */
    static Color color(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        try {
            if (COLOR_NAME.matcher(text).matches()) {
                try {
                    return Color.web(text);
                } catch (IllegalArgumentException e) {
                    // Could still be something like "facade"
                }
            }
            if (HEX_COLOR.matcher(text).matches()) {
                return Color.web(text.startsWith("#") ? text : "#" + text);
            }
            return COLOR_FUNCTION.matcher(text).matches() ? Color.web(text) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Returns the font size, or {@code null} if the value is not one. */
    static FontSize fontSize(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim().toLowerCase(Locale.ROOT);
        switch (text) {
            case "xx-small", "tiny":
                return FontSize.relative(0.6);
            case "x-small":
                return FontSize.relative(0.75);
            case "small", "smaller":
                return FontSize.relative(0.85);
            case "medium", "normal":
                return FontSize.relative(1);
            case "large", "larger":
                return FontSize.relative(1.2);
            case "x-large":
                return FontSize.relative(1.5);
            case "xx-large", "huge":
                return FontSize.relative(2);
            default:
                break;
        }
        Matcher matcher = FONT_SIZE.matcher(text);
        if (!matcher.matches()) {
            return null;
        }
        double number = Double.parseDouble(matcher.group(2));
        String sign = matcher.group(1);
        String unit = matcher.group(3);
        if (!sign.isEmpty()) {
            return unit == null ? step(NORMAL_STEP + (sign.equals("+") ? number : -number)) : null;
        }
        if (number == 0) {
            return null;
        }
        if (unit == null) {
            if (number <= SIZE_STEPS.length) {
                return step(number);
            }
            return number < LEAST_PERCENTAGE ? FontSize.absolute(number) : FontSize.relative(number / 100);
        }
        return switch (unit) {
            case "px" -> FontSize.absolute(number);
            case "pt" -> FontSize.absolute(number * PIXELS_PER_POINT);
            case "%" -> FontSize.relative(number / 100);
            default -> FontSize.relative(number);
        };
    }

    private static FontSize step(double number) {
        int step = (int) Math.max(1, Math.min(Math.round(number), SIZE_STEPS.length));
        return FontSize.relative(SIZE_STEPS[step - 1]);
    }

    /** Returns the first of the font families, or {@code null} if the value names none. */
    static String fontFamily(String value) {
        if (value == null) {
            return null;
        }
        int comma = value.indexOf(',');
        String family = (comma < 0 ? value : value.substring(0, comma)).replace("'", "").trim();
        return !family.isEmpty() && FONT_FAMILY.matcher(family).matches() ? family : null;
    }

    /** Returns width and height in pixels, {@code 0} for what is not given, or {@code null}. */
    static double[] dimensions(String value) {
        Matcher matcher = DIMENSIONS.matcher(value.trim());
        if (!matcher.matches()) {
            return null;
        }
        String height = matcher.group(2);
        return new double[]{Double.parseDouble(matcher.group(1)), height == null ? 0 : Double.parseDouble(height)};
    }

    /** Returns a number of pixels, or {@code 0} if the value is not one. */
    static double pixels(String value) {
        if (value == null) {
            return 0;
        }
        String text = value.trim().toLowerCase(Locale.ROOT);
        double[] parsed = dimensions(text.endsWith("px") ? text.substring(0, text.length() - 2) : text);
        return parsed == null ? 0 : parsed[0];
    }

    /** Returns a whole number, or the other one if the value is not one from the range. */
    static int integer(String value, int min, int max, int otherwise) {
        if (value == null) {
            return otherwise;
        }
        try {
            int number = Integer.parseInt(value.trim());
            return number < min || number > max ? otherwise : number;
        } catch (NumberFormatException e) {
            return otherwise;
        }
    }
}
