package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileItem.State;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.feedback.RingIndicator;
import javafx.css.PseudoClass;
import javafx.scene.Scene;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests for folders in {@link RXFileUploadView}: which of their files are added and in which
 * order, how the limits apply, that additions take turns, and what {@code cancelAll()}
 * and {@code uploadAll()} do while files are still being checked.
 *
 * <p>All files are made by the tests in their own temporary directory. The outcome of a
 * check reaches the control on the FX thread, so whatever a test does in one go on that
 * thread happens before it.</p>
 */
public class RXFileUploadViewFolderTest {

    private static final PseudoClass CHECKING = PseudoClass.getPseudoClass("checking");

    @TempDir
    Path directory;

    private Locale locale;

    /** What the control under test has reported, one entry for each event. */
    private final List<RXFileUploadEvent> events = new ArrayList<>();
    private final List<Boolean> checkingChanges = new ArrayList<>();
    private final List<String> handled = new ArrayList<>();
    private final List<CompletableFuture<Object>> attempts = new ArrayList<>();

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @BeforeEach
    public void useEnglish() {
        locale = Locale.getDefault();
        Locale.setDefault(Locale.ENGLISH);
    }

    @AfterEach
    public void restoreLocale() {
        Locale.setDefault(locale);
    }

    // ==================== Which files ====================

    @Test
    public void theFilesOfAFolderComeInTheOrderOfTheirNames() throws Exception {
        File album = folder("album", "b.txt", "A.txt", "c/z.txt", "c/Y.txt", "D.txt", "c/a/1.txt");
        RXFileUploadView upload = checked(control -> { }, album);
        assertEquals("A.txt b.txt 1.txt Y.txt z.txt D.txt", names(upload));
        assertEquals(1, events.size());
        assertEquals(6, events.get(0).getAccepted().size());
        assertNull(events.get(0).getMessage());
    }

    @Test
    public void hiddenEntriesAndOtherTypesArePassedOver() throws Exception {
        File album = folder("album", "a.txt", "b.png", ".c.txt", ".cache/d.txt", "e/.f/g.txt", "e/h.TXT");
        assumeTrue(new File(album, ".cache").isHidden(), "a leading dot does not hide files here");
        RXFileUploadView upload = checked(control -> control.getAcceptedExtensions().add("txt"), album);
        assertEquals("a.txt h.TXT", names(upload));
        assertEquals(List.of(), events.get(0).getRejected());
    }

    @Test
    public void linksInAFolderAreNotFollowed() throws Exception {
        File album = folder("album", "a.txt", "sub/b.txt");
        link(album.toPath().resolve("c.txt"), album.toPath().resolve("a.txt"));
        link(album.toPath().resolve("sub/up"), album.toPath());
        RXFileUploadView upload = checked(control -> { }, album);
        assertEquals("a.txt b.txt", names(upload));
        assertEquals(List.of(), events.get(0).getRejected());
    }

    @Test
    public void aFolderTheUserChoseMayBeHiddenOrALink() throws Exception {
        File hidden = folder(".album", "a.txt");
        Path target = folder("target", "b.txt").toPath();
        File link = link(directory.resolve("link"), target).toFile();
        RXFileUploadView upload = checked(control -> { }, hidden, link);
        assertEquals("a.txt b.txt", names(upload));
    }

    @Test
    public void whatCannotBeTakenFromAFolderIsReported() throws Exception {
        File album = folder("album", "a.txt", "large.txt", "locked.txt", "sub/b.txt");
        File large = Files.write(album.toPath().resolve("large.txt"), new byte[100]).toFile();
        File locked = new File(album, "locked.txt");
        File sub = new File(album, "sub");
        assumeTrue(locked.setReadable(false) && sub.setReadable(false));
        try {
            assumeFalse(locked.canRead(), "the user may read every file");
            RXFileUploadView upload = checked(control -> control.setMaxFileSize(50L), album);
            assertEquals("a.txt", names(upload));
            assertEquals(List.of(new Rejection(large, Reason.SIZE), new Rejection(locked, Reason.UNREADABLE),
                    new Rejection(sub, Reason.UNREADABLE)), events.get(0).getRejected());
        } finally {
            assertTrue(locked.setReadable(true));
            assertTrue(sub.setReadable(true));
        }
    }

    @Test
    public void foldersAreRefusedByDefaultAndInSingleMode() throws Exception {
        File album = folder("album", "a.txt");
        runFx(() -> {
            RXFileUploadView upload = observed(new RXFileUploadView());
            assertFalse(upload.isFolderDropEnabled());
            upload.addFiles(List.of(album));
            upload.setFolderDropEnabled(true);
            upload.setMaxFiles(1);
            upload.addFiles(List.of(album));
            assertEquals(List.of(Reason.DIRECTORY, Reason.DIRECTORY),
                    events.stream().map(event -> event.getRejected().get(0).reason()).toList());
            assertEquals(List.of(), checkingChanges);
        });
    }

    // ==================== Limits ====================

    @Test
    public void aFullListEndsTheSearch() throws Exception {
        File album = folder("album", "a.txt", "b.txt", "c.txt", "d/e.txt");
        File single = file("f.txt");
        RXFileUploadView upload = checked(control -> control.setMaxFiles(2), album, single);
        assertEquals("a.txt b.txt", names(upload));
        assertEquals(List.of(new Rejection(album, Reason.COUNT), new Rejection(single, Reason.COUNT)),
                events.get(0).getRejected());
        assertEquals("At most 2 files", events.get(0).getMessage());
    }

    @Test
    public void aFolderThatJustFitsIsNotReported() throws Exception {
        File album = folder("album", "a.txt", "b.txt", "c.png");
        RXFileUploadView upload = checked(control -> {
            control.setMaxFiles(2);
            control.getAcceptedExtensions().add("txt");
        }, album);
        assertEquals("a.txt b.txt", names(upload));
        assertEquals(List.of(), events.get(0).getRejected());
    }

    @Test
    public void duplicatesTakeNoRoom() throws Exception {
        File album = folder("album", "a.txt", "b.txt");
        File first = new File(album, "a.txt");
        RXFileUploadView upload = checked(control -> control.setMaxFiles(2), first, album);
        assertEquals("a.txt b.txt", names(upload));
        assertEquals(List.of(new Rejection(first, Reason.DUPLICATE)), events.get(0).getRejected());
    }

    @Test
    public void nothingIsSearchedWhileTheListIsFull() throws Exception {
        File album = folder("album", "a.txt");
        runFx(() -> {
            RXFileUploadView upload = control();
            upload.setMaxFiles(2);
            upload.getItems().addAll(item("1"), item("2"));
            upload.addFiles(List.of(album));
            assertEquals(List.of(new Rejection(album, Reason.COUNT)), events.get(0).getRejected());
            assertEquals("At most 2 files", events.get(0).getMessage());
            assertEquals(List.of(), checkingChanges);
        });
    }

    @Test
    public void theListIsLookedAtAgainWhenTheCheckIsDone() throws Exception {
        File album = folder("album", "a.txt", "b.txt", "c.txt");
        File first = new File(album, "a.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setMaxFiles(3);
            control.addFiles(List.of(album));
            control.getItems().addAll(new RXFileItem(first), item("1"));
            return control;
        });
        awaitChecked(upload);
        assertEquals("a.txt 1 b.txt", names(upload));
        assertEquals(List.of(new Rejection(first, Reason.DUPLICATE), new Rejection(album, Reason.COUNT)),
                events.get(0).getRejected());
        assertEquals("At most 3 files", events.get(0).getMessage());
    }

    @Test
    public void roomThatGetsFreeDuringTheCheckIsUsed() throws Exception {
        File album = folder("album", "a.txt", "b.txt");
        File single = file("c.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setMaxFiles(3);
            control.getItems().add(item("1"));
            control.addFiles(List.of(album, single));
            control.getItems().clear();
            return control;
        });
        awaitChecked(upload);
        assertEquals("a.txt b.txt c.txt", names(upload));
        assertEquals(List.of(), events.get(0).getRejected());
    }

    @Test
    public void aFolderThatDoesNotFitIsReportedOnce() throws Exception {
        File album = folder("album", "a.txt", "b.txt", "c.txt", "d/e.txt", "d/f.txt");
        RXFileUploadView upload = checked(control -> {
            control.setMaxFiles(4);
            control.getItems().addAll(item("1"), item("2"));
        }, album);
        assertEquals("1 2 a.txt b.txt", names(upload));
        assertEquals(List.of(new Rejection(album, Reason.COUNT)), events.get(0).getRejected());
        assertEquals("At most 4 files", events.get(0).getMessage());
    }

    @Test
    public void aFileThatLeavesTheListDuringTheCheckIsNoDuplicate() throws Exception {
        File album = folder("album", "a.txt", "b.txt", "c.txt");
        File first = new File(album, "a.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setMaxFiles(3);
            control.getItems().add(new RXFileItem(first));
            control.addFiles(List.of(album, first));
            control.getItems().clear();
            return control;
        });
        awaitChecked(upload);
        assertEquals("a.txt b.txt c.txt", names(upload));
        assertEquals(List.of(new Rejection(first, Reason.DUPLICATE)), events.get(0).getRejected());
    }

    @Test
    public void newLimitsApplyToTheNextAddition() throws Exception {
        File album = folder("album", "a.txt", "b.txt");
        File next = file("c.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setUploadHandler(this::handle);
            control.addFiles(List.of(album));
            control.addFiles(List.of(next));
            control.setMaxFiles(1);
            return control;
        });
        awaitChecked(upload);
        assertEquals(2, events.get(0).getAccepted().size());
        assertEquals("c.txt", names(upload), "in single mode a new file replaces the others");
        assertEquals(List.of("a.txt", "b.txt", "c.txt"), handled);
    }

    // ==================== Events and turns ====================

    @Test
    public void filesAndFoldersAreOneAddition() throws Exception {
        File album = folder("album", "b.txt");
        File first = file("a.txt");
        File last = file("c.txt");
        RXFileUploadView upload = checked(control -> { }, first, album, last);
        assertEquals("a.txt b.txt c.txt", names(upload));
        assertEquals(1, events.size());
        assertEquals(List.of(true, false), checkingChanges);
    }

    @Test
    public void aFolderWithoutFilesIsAnswered() throws Exception {
        File album = folder("album", "a.png", "empty/b.png");
        checked(control -> control.getAcceptedExtensions().add("txt"), album);
        assertEquals(1, events.size());
        assertEquals(List.of(), events.get(0).getAccepted());
        assertEquals(List.of(), events.get(0).getRejected());
        assertEquals("No files to add were found", events.get(0).getMessage());
    }

    @Test
    public void additionsTakeTurns() throws Exception {
        File album = folder("album", "a.txt");
        File other = folder("other", "c.txt");
        File single = file("b.txt");
        List<String> log = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setOnFilesChecked(event -> log.add(event.getAccepted().get(0).getName() + control.isChecking()));
            control.addFiles(List.of(album));
            assertTrue(control.isChecking());
            assertTrue(control.getPseudoClassStates().contains(CHECKING));
            control.addFiles(List.of(single));
            control.addFiles(List.of(other));
            assertEquals(List.of(), control.getItems(), "the file waits for the folder");
            return control;
        });
        awaitChecked(upload);
        assertEquals("a.txt b.txt c.txt", names(upload));
        assertEquals(List.of("a.txttrue", "b.txttrue", "c.txttrue"), log);
        assertEquals(List.of(true, false), checkingChanges);
        runFx(() -> assertFalse(upload.getPseudoClassStates().contains(CHECKING)));
    }

    @Test
    public void theNextAdditionFollowsAFailedCheckAndAFailingHandler() throws Exception {
        File broken = new File(folder("album", "a.txt").getPath()) {
            @Override
            public Path toPath() {
                throw new IllegalStateException("no path");
            }
        };
        File other = folder("other", "b.txt");
        File single = file("c.txt");
        List<Throwable> uncaught = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> uncaught.add(error));
            RXFileUploadView control = control();
            control.setOnFilesChecked(event -> {
                throw new IllegalArgumentException("a handler with a bug");
            });
            control.addFiles(List.of(broken));
            control.addFiles(List.of(other));
            control.addFiles(List.of(single));
            return control;
        });
        try {
            awaitChecked(upload);
        } finally {
            runFx(() -> Thread.currentThread().setUncaughtExceptionHandler(null));
        }
        assertEquals("b.txt c.txt", names(upload));
        assertEquals(List.of(new Rejection(broken, Reason.UNREADABLE)), events.get(0).getRejected());
        assertEquals(3, uncaught.size());
        assertEquals(List.of(true, false), checkingChanges);
    }

    // ==================== Cancel All ====================

    @Test
    public void cancelAllGivesUpTheCheckAndWhatWaitsForIt() throws Exception {
        File album = folder("album", "a.txt");
        File single = file("b.txt");
        File later = folder("later", "c.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setUploadHandler(this::handle);
            control.addFiles(List.of(album));
            control.addFiles(List.of(single));
            // By now the check is done, but its outcome cannot have arrived.
            Thread.sleep(200L);
            control.cancelAll();
            assertFalse(control.isChecking());
            return control;
        });
        PulseTestSupport.waitPulses(200L);
        runFx(() -> {
            assertEquals(List.of(), upload.getItems());
            assertEquals(List.of(), events);
            assertEquals(List.of(true, false), checkingChanges);
            upload.addFiles(List.of(later));
        });
        awaitChecked(upload);
        assertEquals("c.txt", names(upload));
        assertEquals(List.of("c.txt"), handled);
    }

    @Test
    public void cancelAllEndsASearchThatIsGoingOn() throws Exception {
        CountDownLatch searching = new CountDownLatch(1);
        CountDownLatch cancelled = new CountDownLatch(1);
        List<String> asked = Collections.synchronizedList(new ArrayList<>());
        File slow = new File(file("b.txt").getPath()) {
            @Override
            public boolean isDirectory() {
                searching.countDown();
                try {
                    cancelled.await(10L, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    asked.add("interrupted");
                }
                return false;
            }
        };
        File next = new File(file("c.txt").getPath()) {
            @Override
            public boolean isDirectory() {
                asked.add(getName());
                return false;
            }
        };
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            // The folder comes first: it alone makes this a check in the background.
            control.addFiles(List.of(folder("album", "a.txt"), slow, next));
            return control;
        });
        assertTrue(searching.await(10L, TimeUnit.SECONDS));
        runFx(() -> {
            upload.cancelAll();
            assertFalse(upload.isChecking());
            cancelled.countDown();
        });
        PulseTestSupport.waitPulses(200L);
        assertEquals("", names(upload));
        assertEquals(List.of(), events);
        assertFalse(asked.contains("c.txt"), "the search went on");
    }

    @Test
    public void cancelAllInTheEventKeepsTheFilesFromUploading() throws Exception {
        File album = folder("album", "a.txt");
        File single = file("b.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setUploadHandler(this::handle);
            control.setOnFilesChecked(event -> control.cancelAll());
            control.addFiles(List.of(album));
            control.addFiles(List.of(single));
            return control;
        });
        awaitChecked(upload);
        assertEquals("a.txt", names(upload));
        assertEquals(List.of(), handled);
        assertEquals(1, events.size());
        assertEquals(List.of(true, false), checkingChanges);
    }

    @Test
    public void anAdditionMadeWhileEverythingIsCancelledIsChecked() throws Exception {
        File album = folder("album", "a.txt");
        File other = folder("other", "b.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.setUploadHandler(this::handle);
            control.getItems().add(new RXFileItem(file("c.txt")));
            control.upload(control.getItems().get(0));
            control.getItems().get(0).stateProperty().addListener((obs, old, state) ->
                    control.addFiles(List.of(other)));
            control.addFiles(List.of(album));
            control.cancelAll();
            assertTrue(control.isChecking());
            return control;
        });
        awaitChecked(upload);
        assertEquals("c.txt b.txt", names(upload));
        assertEquals(List.of(true, false), checkingChanges);
    }

    // ==================== Upload All ====================

    @Test
    public void uploadAllUploadsWhatWasAddedBefore() throws Exception {
        File album = folder("album", "a.txt");
        File other = folder("other", "b.txt");
        List<CompletionStage<Void>> stages = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = manual();
            control.addFiles(List.of(album));
            control.addFiles(List.of(other));
            stages.add(control.uploadAll());
            return control;
        });
        awaitChecked(upload);
        runFx(() -> {
            assertEquals(List.of("a.txt", "b.txt"), handled);
            CompletableFuture<Void> outcome = stages.get(0).toCompletableFuture();
            attempts.get(0).complete("1");
            assertFalse(outcome.isDone());
            attempts.get(1).complete("2");
            assertTrue(outcome.isDone());
            assertFalse(outcome.isCompletedExceptionally());
        });
    }

    @Test
    public void uploadAllDoesNotUploadWhatIsAddedLater() throws Exception {
        File album = folder("album", "a.txt");
        File other = folder("other", "b.txt");
        List<CompletionStage<Void>> stages = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = manual();
            control.addFiles(List.of(album));
            stages.add(control.uploadAll());
            control.addFiles(List.of(other));
            return control;
        });
        awaitChecked(upload);
        runFx(() -> {
            assertEquals(List.of("a.txt"), handled);
            assertEquals(State.READY, upload.getItems().get(1).getState());
            assertFalse(stages.get(0).toCompletableFuture().isDone());
            attempts.get(0).complete("1");
            assertNotUploaded(stages.get(0));

            CompletableFuture<Void> second = upload.uploadAll().toCompletableFuture();
            assertEquals(List.of("a.txt", "b.txt"), handled);
            attempts.get(1).complete("2");
            assertTrue(second.isDone());
            assertFalse(second.isCompletedExceptionally());
        });
    }

    @Test
    public void uploadAllFailsWhenTheCheckIsGivenUp() throws Exception {
        File album = folder("album", "a.txt");
        runFx(() -> {
            RXFileUploadView upload = manual();
            upload.addFiles(List.of(album));
            CompletionStage<Void> stage = upload.uploadAll();
            assertFalse(stage.toCompletableFuture().isDone(), "the list is empty, but the check goes on");
            upload.cancelAll();
            assertNotUploaded(stage);
            CompletableFuture<Void> next = upload.uploadAll().toCompletableFuture();
            assertTrue(next.isDone());
            assertFalse(next.isCompletedExceptionally(), "an empty list");
        });
        PulseTestSupport.waitPulses(100L);
        runFx(() -> {
            assertEquals(List.of(), events);
            assertEquals(List.of(), handled);
        });
    }

    @Test
    public void theFilesOfUploadAllAreQueuedAfterTheEvent() throws Exception {
        File album = folder("album", "a.txt", "b.txt");
        List<CompletionStage<Void>> stages = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = manual();
            control.setOnFilesChecked(event -> {
                assertEquals(List.of(), handled);
                assertFalse(stages.get(0).toCompletableFuture().isDone());
                control.getItems().remove(0);
            });
            control.addFiles(List.of(album));
            stages.add(control.uploadAll());
            return control;
        });
        awaitChecked(upload);
        runFx(() -> {
            assertEquals(List.of("b.txt"), handled);
            attempts.get(0).complete("1");
            assertFalse(stages.get(0).toCompletableFuture().isCompletedExceptionally());
            assertTrue(stages.get(0).toCompletableFuture().isDone());
        });
    }

    @Test
    public void withAutomaticUploadsUploadAllCoversLaterFilesToo() throws Exception {
        File album = folder("album", "a.txt");
        File other = folder("other", "b.txt");
        List<CompletionStage<Void>> stages = new ArrayList<>();
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            // Each file is uploaded at once: the stage must still wait for the other folder.
            control.setUploadHandler(run -> {
                handled.add(run.getItem().getName());
                return CompletableFuture.completedFuture("id");
            });
            control.addFiles(List.of(album));
            stages.add(control.uploadAll());
            control.addFiles(List.of(other));
            return control;
        });
        awaitChecked(upload);
        runFx(() -> {
            assertEquals(List.of("a.txt", "b.txt"), handled);
            assertTrue(stages.get(0).toCompletableFuture().isDone());
            assertFalse(stages.get(0).toCompletableFuture().isCompletedExceptionally());
        });
    }

    // ==================== Skin ====================

    @Test
    public void aDroppedFolderIsTakenOver() throws Exception {
        File album = folder("album", "a.txt");
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            control.getAcceptedExtensions().add("txt");
            new Scene(control, 300.0, 420.0);
            control.applyCss();
            FileDrag drag = FileDrag.copying(List.of(album));
            assertTrue(drag.over(control));
            assertFalse(control.getPseudoClassStates().contains(PseudoClass.getPseudoClass("drag-reject")),
                    "it may be a folder");
            assertTrue(drag.drop());
            control.applyCss();
            RingIndicator ring = (RingIndicator) control.lookup(".prompt > .indicator");
            assertNotNull(ring.getPaint());
            assertNull(control.lookup(".prompt > .icon"));
            return control;
        });
        awaitChecked(upload);
        runFx(() -> {
            assertNull(upload.lookup(".prompt > .indicator"));
            assertNotNull(upload.lookup(".prompt > .icon"));
        });
    }

    // ==================== Helpers ====================

    /** A control that takes folders and is watched by the test. */
    private RXFileUploadView control() {
        RXFileUploadView upload = observed(new RXFileUploadView());
        upload.setFolderDropEnabled(true);
        return upload;
    }

    private RXFileUploadView manual() {
        RXFileUploadView upload = control();
        upload.setAutoUpload(false);
        upload.setUploadHandler(this::handle);
        return upload;
    }

    private RXFileUploadView observed(RXFileUploadView upload) {
        upload.addEventFilter(RXFileUploadEvent.FILES_CHECKED, events::add);
        upload.checkingProperty().addListener((obs, old, value) -> checkingChanges.add(value));
        return upload;
    }

    private CompletionStage<?> handle(RXFileUploadView.Run run) {
        handled.add(run.getItem().getName());
        attempts.add(new CompletableFuture<>());
        return attempts.get(attempts.size() - 1);
    }

    /** Adds files to a new control and waits until they have been checked. */
    private RXFileUploadView checked(Consumer<RXFileUploadView> setup, File... files) throws InterruptedException {
        RXFileUploadView upload = onFx(() -> {
            RXFileUploadView control = control();
            setup.accept(control);
            control.addFiles(List.of(files));
            return control;
        });
        awaitChecked(upload);
        return upload;
    }

    private static void awaitChecked(RXFileUploadView upload) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (onFx(upload::isChecking)) {
            assertTrue(System.nanoTime() < deadline, "still checking");
            Thread.sleep(5L);
        }
    }

    private static String names(RXFileUploadView upload) throws InterruptedException {
        return onFx(() -> String.join(" ", upload.getItems().stream().map(RXFileItem::getName).toList()));
    }

    private static void assertNotUploaded(CompletionStage<Void> stage) {
        CompletableFuture<Void> outcome = stage.toCompletableFuture();
        assertTrue(outcome.isDone());
        ExecutionException error = assertThrows(ExecutionException.class, outcome::get);
        assertInstanceOf(IllegalStateException.class, error.getCause());
    }

    // The file is only a name here; no test opens it.
    private static RXFileItem item(String name) {
        return new RXFileItem(new File(name), 10L);
    }

    private File file(String name) throws IOException {
        return Files.write(directory.resolve(name), new byte[10]).toFile();
    }

    /** Makes a folder with these files, given by their paths in it. */
    private File folder(String name, String... files) throws IOException {
        Path folder = Files.createDirectory(directory.resolve(name));
        for (String file : files) {
            Path path = folder.resolve(file);
            Files.createDirectories(path.getParent());
            Files.write(path, new byte[10]);
        }
        return folder.toFile();
    }

    private static Path link(Path link, Path target) {
        try {
            return Files.createSymbolicLink(link, target);
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, "links cannot be created here");
            return link;
        }
    }
}
