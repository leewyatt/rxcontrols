package io.github.leewyatt.rxcontrols.internal.number;

import java.math.BigDecimal;

/**
 * Decides which way the digits of a number roll and how far.
 */
public final class DigitRoll {

    private DigitRoll() {
    }

    /**
     * Returns the direction all digits roll in for a change of the number. The digits
     * show the number without its sign, so they roll up when that grows: from -5 to -2
     * they count down, as from 5 to 2. A number that wraps rolls the shorter way round.
     *
     * @param from   the number shown before, or {@code null}
     * @param to     the number to show, or {@code null}
     * @param wrapAt the number that is followed by zero again; below 2 for none
     * @return 1 for up, -1 for down, or 0 when the digits show the same number
     */
    public static int direction(Number from, Number to, int wrapAt) {
        BigDecimal before = magnitude(from);
        BigDecimal after = magnitude(to);
        int direction = after.compareTo(before);
        if (wrapAt > 1) {
            BigDecimal distance = after.subtract(before).abs();
            if (distance.add(distance).compareTo(BigDecimal.valueOf(wrapAt)) > 0) {
                return -direction;
            }
        }
        return direction;
    }

    /**
     * Returns how many digits follow each other at a decimal place before zero comes
     * again.
     *
     * @param place  the power of ten of the digit
     * @param wrapAt the number that is followed by zero again; below 2 for none
     * @return 10, or fewer at the first place of a number that wraps, such as 6 for the
     * tens of a number that wraps at 60
     */
    public static int length(int place, int wrapAt) {
        if (wrapAt > 1 && place >= 0) {
            String last = String.valueOf(wrapAt - 1);
            if (place == last.length() - 1) {
                return last.charAt(0) - '0' + 1;
            }
        }
        return 10;
    }

    /**
     * Returns how far a digit rolls.
     *
     * @param from      the digit shown before
     * @param to        the digit to show
     * @param direction the direction of the number; 0 takes the direct way
     * @param length    how many digits the place has, see {@link #length}
     * @return the number of digits to roll by, negative when rolling down
     */
    public static int steps(int from, int to, int direction, int length) {
        int steps = to - from;
        if (direction > 0 && steps < 0) {
            return steps + length;
        }
        return direction < 0 && steps > 0 ? steps - length : steps;
    }

    private static BigDecimal magnitude(Number number) {
        BigDecimal decimal = Decimals.toDecimal(number);
        return decimal == null ? BigDecimal.ZERO : decimal.abs();
    }
}
