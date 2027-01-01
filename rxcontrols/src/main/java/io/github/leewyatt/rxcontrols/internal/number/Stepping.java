package io.github.leewyatt.rxcontrols.internal.number;

import java.math.BigDecimal;

/**
 * Decimal arithmetic for a number that is changed in steps within a range. A {@code null}
 * limit is no limit.
 */
public final class Stepping {

    private Stepping() {
    }

    /**
     * Adds steps to a number and stops at the limits.
     *
     * @param from  the number to start from; {@code null} counts as 0
     * @param steps how many steps to add, negative to subtract
     * @param step  the size of a step; {@code null} and numbers that are not positive
     *              count as 1
     * @param min   the lower limit
     * @param max   the upper limit
     * @return the new number, without trailing zeros in its fraction
     */
    public static BigDecimal step(Number from, int steps, Number step, Number min, Number max) {
        BigDecimal start = Decimals.toDecimal(from);
        BigDecimal size = Decimals.toDecimal(step);
        if (size == null || size.signum() <= 0) {
            size = BigDecimal.ONE;
        }
        BigDecimal sum = size.multiply(BigDecimal.valueOf(steps));
        return Decimals.plain(clamp(start == null ? sum : start.add(sum), min, max));
    }

    /**
     * Returns the number itself if it is within the limits, or else the nearer limit. If
     * the minimum is above the maximum, the result is the minimum.
     *
     * @param number the number
     * @param min    the lower limit
     * @param max    the upper limit
     * @return the number or a limit
     */
    public static BigDecimal clamp(BigDecimal number, Number min, Number max) {
        BigDecimal lowered = compare(number, max) > 0 ? Decimals.toDecimal(max) : number;
        return compare(lowered, min) < 0 ? Decimals.toDecimal(min) : lowered;
    }

    /**
     * Compares two numbers by their value, whatever their types are.
     *
     * @param a a number
     * @param b another number
     * @return a negative number, 0 or a positive number, as for
     * {@link Comparable#compareTo}; 0 when either of them is not a finite number
     */
    public static int compare(Number a, Number b) {
        BigDecimal first = Decimals.toDecimal(a);
        BigDecimal second = Decimals.toDecimal(b);
        return first == null || second == null ? 0 : first.compareTo(second);
    }

    /**
     * Returns whether two numbers have the same value, whatever their types are.
     *
     * @param a a number, or {@code null}
     * @param b another number, or {@code null}
     * @return {@code true} if they are equal or neither is a finite number
     */
    public static boolean same(Number a, Number b) {
        BigDecimal first = Decimals.toDecimal(a);
        BigDecimal second = Decimals.toDecimal(b);
        return first == null || second == null ? first == second : first.compareTo(second) == 0;
    }
}
