package io.github.leewyatt.rxcontrols;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link RXFileItem}: what an item for a local file and one for a
 * file on the server start with.
 */
public class RXFileItemTest {

    @TempDir
    Path directory;

    @Test
    public void localFileStartsReady() throws IOException {
        File file = Files.write(directory.resolve("report.xlsx"), new byte[1234]).toFile();
        RXFileItem item = new RXFileItem(file);
        assertSame(file, item.getFile());
        assertEquals("report.xlsx", item.getName());
        assertEquals(1234L, item.getSize());
        assertEquals(RXFileItem.State.READY, item.getState());
        assertEquals(0.0, item.getProgress());
        assertNull(item.getResult());
        assertNull(item.getError());
        assertNull(item.getErrorMessage());
        assertNull(item.getUserData());
    }

    @Test
    public void emptyFileHasSizeZeroAndMissingFileAnUnknownSize() throws IOException {
        File empty = Files.createFile(directory.resolve("empty.txt")).toFile();
        assertEquals(0L, new RXFileItem(empty).getSize());
        assertEquals(-1L, new RXFileItem(directory.resolve("missing.txt").toFile()).getSize());
        assertThrows(NullPointerException.class, () -> new RXFileItem(null));
    }

    @Test
    public void uploadedItemHasSucceededAndNoLocalFile() {
        RXFileItem item = RXFileItem.uploaded("contract.pdf", 2_000L, 42);
        assertNull(item.getFile());
        assertEquals("contract.pdf", item.getName());
        assertEquals(2_000L, item.getSize());
        assertEquals(RXFileItem.State.SUCCEEDED, item.getState());
        assertEquals(1.0, item.getProgress());
        assertEquals(42, item.getResult());
        assertEquals(-1L, RXFileItem.uploaded("contract.pdf", -5L, null).getSize());
        assertThrows(NullPointerException.class, () -> RXFileItem.uploaded(null, 0L, null));
    }
}
