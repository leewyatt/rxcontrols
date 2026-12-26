package io.github.leewyatt.rxcontrols.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for {@link RXFormat#fileSize(long)}: the unit steps, the rounding at
 * their borders and the stripped trailing zero.
 */
public class RXFormatTest {

    @Test
    public void bytesHaveNoFraction() {
        assertEquals("0 B", RXFormat.fileSize(0));
        assertEquals("1 B", RXFormat.fileSize(1));
        assertEquals("512 B", RXFormat.fileSize(512));
        assertEquals("999 B", RXFormat.fileSize(999));
    }

    @Test
    public void stepsAreThousands() {
        assertEquals("1 kB", RXFormat.fileSize(1_000));
        assertEquals("1 kB", RXFormat.fileSize(1_024));
        assertEquals("1 MB", RXFormat.fileSize(1_000_000));
        assertEquals("1 GB", RXFormat.fileSize(1_000_000_000L));
        assertEquals("1 TB", RXFormat.fileSize(1_000_000_000_000L));
        assertEquals("1 PB", RXFormat.fileSize(1_000_000_000_000_000L));
        assertEquals("9.2 EB", RXFormat.fileSize(Long.MAX_VALUE));
    }

    @Test
    public void oneFractionalDigitWithoutATrailingZero() {
        assertEquals("1.2 kB", RXFormat.fileSize(1_234));
        assertEquals("1.3 kB", RXFormat.fileSize(1_250));
        assertEquals("3 MB", RXFormat.fileSize(3_000_000));
        assertEquals("100 kB", RXFormat.fileSize(100_000));
        assertEquals("5.2 MB", RXFormat.fileSize(5L * 1024 * 1024));
    }

    @Test
    public void aSizeThatRoundsUpToThousandUsesTheNextUnit() {
        assertEquals("999.9 kB", RXFormat.fileSize(999_949));
        assertEquals("1 MB", RXFormat.fileSize(999_950));
        assertEquals("1 GB", RXFormat.fileSize(999_999_999L));
    }
}
