package io.github.leewyatt.rxcontrols.internal.number;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests which way digits roll and how far.
 */
class DigitRollTest {

    @Test
    void digitsFollowTheNumberWithoutItsSign() {
        assertEquals(1, DigitRoll.direction(1, 2, 0));
        assertEquals(-1, DigitRoll.direction(-5, -2, 0));
        assertEquals(1, DigitRoll.direction(0, -1, 0));
        assertEquals(0, DigitRoll.direction(-5, 5, 0));
        assertEquals(1, DigitRoll.direction(null, 5, 0));
        assertEquals(-1, DigitRoll.direction(5.0, Double.NaN, 0));
    }

    @Test
    void aWrappingNumberTakesTheShorterWay() {
        assertEquals(-1, DigitRoll.direction(0, 59, 60));
        assertEquals(1, DigitRoll.direction(59, 0, 60));
        assertEquals(1, DigitRoll.direction(0, 30, 60));
        assertEquals(1, DigitRoll.direction(0, 59, 1), "1 is no number to wrap at");
        assertEquals(-1, step(0, 59, 60, 1), "the tens go from 0 to 5 in one step");
        assertEquals(1, step(59, 0, 60, 1));
        assertEquals(1, step(23, 0, 24, 1), "from 2 to 0");
        assertEquals(-3, step(23, 0, 24, 0) - 10, "the hours skip 4 to 9");
    }

    @Test
    void onlyTheFirstPlaceSkipsDigits() {
        assertEquals(6, DigitRoll.length(1, 60));
        assertEquals(10, DigitRoll.length(0, 60));
        assertEquals(10, DigitRoll.length(-1, 60));
        assertEquals(10, DigitRoll.length(2, 60));
        assertEquals(10, DigitRoll.length(1, 100));
        assertEquals(10, DigitRoll.length(1, 0));
    }

    @Test
    void everyDigitRollsTheSameWay() {
        assertEquals(1, DigitRoll.steps(9, 0, 1, 10));
        assertEquals(-9, DigitRoll.steps(0, 1, -1, 10));
        assertEquals(0, DigitRoll.steps(4, 4, 1, 10));
    }

    private static int step(int from, int to, int wrapAt, int place) {
        int scale = place == 0 ? 1 : 10;
        return DigitRoll.steps(from / scale % 10, to / scale % 10,
                DigitRoll.direction(from, to, wrapAt), DigitRoll.length(place, wrapAt));
    }
}
