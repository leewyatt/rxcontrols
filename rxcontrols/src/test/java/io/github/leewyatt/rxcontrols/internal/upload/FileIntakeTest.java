package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Accepted;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Limits;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Result;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests for {@link FileIntake}: how extensions are written, the reasons in
 * their order, what counts as the same file, how many files are taken, and
 * what is told about files that are still being dragged.
 */
public class FileIntakeTest {

    private static final Limits NO_LIMITS = Limits.of(0, 0L, List.of(), false);

    @TempDir
    Path directory;

    // ==================== Extensions ====================

    @Test
    public void extensionsAreWrittenInThreeWaysAndInAnyCase() {
        for (String extension : List.of("csv", ".csv", "*.csv", "CSV", ".Csv", " *.CSV ")) {
            Limits limits = Limits.of(0, 0L, List.of(extension), false);
            assertEquals(List.of(".csv"), limits.suffixes(), extension);
            assertTrue(limits.acceptsName("data.csv"), extension);
            assertTrue(limits.acceptsName("DATA.CSV"), extension);
            assertFalse(limits.acceptsName("data.csv.txt"), extension);
            assertFalse(limits.acceptsName("datacsv"), extension);
        }
    }

    @Test
    public void anExtensionCanHaveTwoParts() {
        Limits limits = Limits.of(0, 0L, List.of("tar.gz"), false);
        assertTrue(limits.acceptsName("backup.TAR.GZ"));
        assertFalse(limits.acceptsName("backup.gz"));
    }

    @Test
    public void noExtensionsAcceptAnyName() {
        assertTrue(NO_LIMITS.acceptsName("README"));
        assertTrue(NO_LIMITS.dialogPatterns().isEmpty());
    }

    @Test
    public void dialogPatternsHaveBothCases() {
        Limits limits = Limits.of(0, 0L, List.of("csv", "*.csv", "7z", "001"), false);
        assertEquals(List.of("*.csv", "*.CSV", "*.7z", "*.7Z", "*.001"), limits.dialogPatterns());
    }

    // ==================== Reasons ====================

    @Test
    public void aFolderIsRefusedBeforeItsNameIsLookedAt() throws IOException {
        File folder = Files.createDirectory(directory.resolve("pictures.txt")).toFile();
        assertEquals(Reason.DIRECTORY, onlyReason(check(limits(0, 1L, "csv"), folder)));
        assertEquals(Reason.DIRECTORY, onlyReason(check(limits(0, 0L, "txt"), folder)));
    }

    @Test
    public void theTypeComesBeforeReadabilityAndSize() {
        File missing = directory.resolve("missing.txt").toFile();
        assertEquals(Reason.TYPE, onlyReason(check(limits(0, 0L, "csv"), missing)));
        File large = file("large.txt", 100L);
        assertEquals(Reason.TYPE, onlyReason(check(limits(0, 10L, "csv"), large)));
    }

    @Test
    public void aMissingFileIsUnreadable() {
        assertEquals(Reason.UNREADABLE, onlyReason(check(NO_LIMITS, directory.resolve("missing.txt").toFile())));
    }

    @Test
    public void aFileWithoutReadPermissionIsUnreadableWhateverItsSize() {
        File locked = file("locked.txt", 100L);
        assumeTrue(locked.setReadable(false));
        try {
            assumeFalse(locked.canRead(), "the user may read every file");
            assertEquals(Reason.UNREADABLE, onlyReason(check(limits(0, 10L), locked)));
        } finally {
            assertTrue(locked.setReadable(true));
        }
    }

    @Test
    public void onlyAFileAboveTheLimitIsTooLarge() {
        File exact = file("exact.bin", 1_000L);
        File above = file("above.bin", 1_001L);
        Result result = check(limits(0, 1_000L), exact, above);
        assertEquals(List.of(new Accepted(exact, 1_000L, null)), result.accepted());
        assertEquals(List.of(new Rejection(above, Reason.SIZE)), result.rejected());
        assertEquals(1, check(limits(0, -1L), above).accepted().size());
    }

    @Test
    public void theSizeComesBeforeTheDuplicate() {
        File large = file("large.bin", 100L);
        Result result = FileIntake.check(List.of(large), limits(0, 10L), List.of(large), 1);
        assertEquals(Reason.SIZE, onlyReason(result));
    }

    @Test
    public void theSamePathIsADuplicateInTheListAndInTheAddition() {
        File file = file("a.txt", 1L);
        File detour = new File(new File(directory.toFile(), "."), "a.txt");
        File other = file("b.txt", 1L);

        Result listed = FileIntake.check(List.of(detour, other), NO_LIMITS, List.of(file), 1);
        assertEquals(List.of(new Rejection(detour, Reason.DUPLICATE)), listed.rejected());
        assertEquals(List.of(other), files(listed));

        Result twice = check(NO_LIMITS, file, other, detour);
        assertEquals(List.of(file, other), files(twice));
        assertEquals(List.of(new Rejection(detour, Reason.DUPLICATE)), twice.rejected());
    }

    // ==================== Number of files ====================

    @Test
    public void filesAreTakenInOrderUntilTheListIsFull() {
        File large = file("large.txt", 100L);
        File a = file("a.txt", 1L);
        File b = file("b.txt", 1L);
        File c = file("c.txt", 1L);
        Result result = FileIntake.check(List.of(large, a, a, b, c), limits(3, 10L), List.of(), 1);
        assertEquals(List.of(a, b), files(result));
        assertEquals(List.of(new Rejection(large, Reason.SIZE), new Rejection(a, Reason.DUPLICATE),
                new Rejection(c, Reason.COUNT)), result.rejected());
    }

    @Test
    public void aDuplicateInAFullListIsADuplicate() {
        File a = file("a.txt", 1L);
        Result result = FileIntake.check(List.of(a), limits(2, 0L), List.of(a), 2);
        assertEquals(Reason.DUPLICATE, onlyReason(result));
    }

    @Test
    public void severalFilesInSingleModeAreRefusedUnchecked() {
        File missing = directory.resolve("missing.txt").toFile();
        File a = file("a.txt", 1L);
        Result result = check(limits(1, 0L, "csv"), a, missing);
        assertTrue(result.accepted().isEmpty());
        assertEquals(List.of(new Rejection(a, Reason.COUNT), new Rejection(missing, Reason.COUNT)),
                result.rejected());
    }

    @Test
    public void singleModeTakesTheSameFileAgain() {
        File a = file("a.txt", 1L);
        assertEquals(List.of(a), files(FileIntake.check(List.of(a), limits(1, 0L), List.of(a), 1)));
    }

    // ==================== While dragging ====================

    @Test
    public void aFullListIsCertainToRefuse() {
        File a = new File("a.txt");
        assertEquals(Reason.COUNT, FileIntake.certainRefusal(List.of(a), limits(2, 0L), 2));
        assertNull(FileIntake.certainRefusal(List.of(a), limits(2, 0L), 1));
        assertNull(FileIntake.certainRefusal(List.of(a), limits(1, 0L), 1), "a single file is replaced");
        assertNull(FileIntake.certainRefusal(List.of(a), NO_LIMITS, 1_000));
    }

    @Test
    public void severalFilesInSingleModeAreCertainToBeRefused() {
        assertEquals(Reason.COUNT, FileIntake.certainRefusal(
                List.of(new File("a.txt"), new File("b.txt")), limits(1, 0L), 0));
    }

    @Test
    public void onlyNamesThatAllHaveAnotherTypeAreCertainToBeRefused() {
        Limits csv = limits(0, 0L, "csv");
        File text = new File("a.txt");
        assertEquals(Reason.TYPE, FileIntake.certainRefusal(List.of(text, new File("b.png")), csv, 0));
        assertNull(FileIntake.certainRefusal(List.of(text, new File("b.CSV")), csv, 0));
        assertNull(FileIntake.certainRefusal(List.of(text), NO_LIMITS, 0));
    }

    @Test
    public void anyNameCanBeAFolderWhereFoldersAreTaken() {
        List<File> files = List.of(new File("pictures"), new File("a.txt"));
        assertNull(FileIntake.certainRefusal(files, Limits.of(0, 0L, List.of("csv"), true), 0));
        assertEquals(Reason.COUNT, FileIntake.certainRefusal(files, Limits.of(2, 0L, List.of("csv"), true), 2));
        assertEquals(Reason.TYPE, FileIntake.certainRefusal(
                files.subList(0, 1), Limits.of(1, 0L, List.of("csv"), true), 0), "a single file is no folder");
    }

    // ==================== Helpers ====================

    private static Limits limits(int maxFiles, long maxFileSize, String... extensions) {
        return Limits.of(maxFiles, maxFileSize, List.of(extensions), false);
    }

    private static Result check(Limits limits, File... files) {
        return FileIntake.check(List.of(files), limits, List.of(), 0);
    }

    private static Reason onlyReason(Result result) {
        assertTrue(result.accepted().isEmpty());
        assertEquals(1, result.rejected().size());
        return result.rejected().get(0).reason();
    }

    private static List<File> files(Result result) {
        return result.accepted().stream().map(Accepted::file).collect(Collectors.toList());
    }

    // A file of the given length without content.
    private File file(String name, long size) {
        File file = directory.resolve(name).toFile();
        try (RandomAccessFile access = new RandomAccessFile(file, "rw")) {
            access.setLength(size);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return file;
    }
}
