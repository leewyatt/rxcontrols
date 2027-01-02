package io.github.leewyatt.rxcontrols.internal.number;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * Conversions between {@link Number} and {@link BigDecimal}.
 */
public final class Decimals {

    private Decimals() {
    }

    /**
     * Returns the exact decimal a number stands for. A floating-point number is read by
     * its shortest decimal text, so {@code 0.1} is one tenth and not its binary
     * neighbor.
     *
     * @param number the number, or {@code null}
     * @return the decimal, or {@code null} for {@code null}, NaN and the infinities
     */
    public static BigDecimal toDecimal(Number number) {
        if (number == null) {
            return null;
        }
        if (number instanceof BigDecimal decimal) {
            return decimal;
        }
        if (number instanceof BigInteger integer) {
            return new BigDecimal(integer);
        }
        if (isWhole(number)) {
            return BigDecimal.valueOf(number.longValue());
        }
        double value = number.doubleValue();
        if (!Double.isFinite(value)) {
            return null;
        }
        return plain(number instanceof Float ? new BigDecimal(number.toString()) : BigDecimal.valueOf(value));
    }

    /**
     * Drops the trailing zeros of the fraction, keeping whole numbers free of an
     * exponent: {@code 1.50} becomes {@code 1.5} and {@code 10} stays {@code 10}.
     *
     * @param decimal the decimal
     * @return the same value without trailing zeros in its fraction
     */
    public static BigDecimal plain(BigDecimal decimal) {
        BigDecimal stripped = decimal.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }

    /**
     * Returns whether a number is of one of the whole-number types that fit a
     * {@code long}.
     *
     * @param number the number
     * @return {@code true} for a whole-number type
     */
    static boolean isWhole(Number number) {
        return number instanceof Integer || number instanceof Long
                || number instanceof Short || number instanceof Byte;
    }
}
