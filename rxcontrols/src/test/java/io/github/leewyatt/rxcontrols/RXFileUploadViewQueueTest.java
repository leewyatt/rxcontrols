package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileItem.State;
import io.github.leewyatt.rxcontrols.RXFileUploadView.Run;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.internal.FileUploadViewAccess;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the upload queue of {@link RXFileUploadView}, without a skin: how an
 * attempt ends, reports that arrive late or from other threads, the slots and
 * their order, automatic uploads, cancelling, {@code uploadAll()}, changes of
 * the list and the summary of the control. The handlers transfer nothing; they
 * return futures the tests complete.
 */
public class RXFileUploadViewQueueTest {

    private static final double EPSILON = 1.0e-9;
    private static final PseudoClass UPLOADING = PseudoClass.getPseudoClass("uploading");

    @TempDir
    Path directory;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== How an attempt ends ====================

    @Test
    public void defaults() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            assertNull(upload.getUploadHandler());
            assertTrue(upload.isAutoUpload());
            assertEquals(3, upload.getMaxConcurrentUploads());
            assertFalse(upload.isUploading());
            assertEquals(0.0, upload.getProgress());
            assertEquals(0, upload.getFailedCount());
        });
    }

    @Test
    public void aCompletedStageMarksTheItemAsUploaded() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            List<String> log = new ArrayList<>();
            f.item(0).stateProperty().addListener((obs, old, state) ->
                    log.add(state + " " + f.item(0).getProgress() + " " + f.item(0).getResult()));
            f.upload.upload(f.item(0));
            f.attempts.get(0).future.complete("id-1");
            assertEquals(List.of("QUEUED 0.0 null", "UPLOADING -1.0 null", "SUCCEEDED 1.0 id-1"), log);
            assertNull(f.item(0).getError());
            assertFalse(f.attempts.get(0).run.isCurrent());
        });
    }

    @Test
    public void aFailedStageKeepsItsErrorUntilTheNextAttempt() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            RXFileItem item = f.item(0);
            IOException error = new IOException("refused");
            List<Object> seen = new ArrayList<>();
            item.stateProperty().addListener((obs, old, state) -> seen.add(item.getError()));
            f.upload.upload(item);
            f.attempts.get(0).future.completeExceptionally(error);
            assertEquals(State.FAILED, item.getState());
            assertSame(error, item.getError());
            assertNull(item.getErrorMessage());
            assertSame(error, seen.get(2), "the error is there when the state changes");
            assertEquals(1, f.upload.getFailedCount());

            f.upload.upload(item);
            assertEquals(State.UPLOADING, item.getState());
            assertNull(item.getError());
            assertEquals(0, f.upload.getFailedCount());
            f.attempts.get(1).run.fail("Too large for the server");
            assertEquals("Too large for the server", item.getErrorMessage());
            assertNull(item.getError());
            f.upload.upload(item);
            assertNull(item.getErrorMessage());
        });
    }

    @Test
    public void theErrorOfADerivedStageIsUnwrapped() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            CompletableFuture<String> source = new CompletableFuture<>();
            f.upload.setUploadHandler(run -> source.thenApply(String::length));
            f.upload.upload(f.item(0));
            IOException error = new IOException("refused");
            source.completeExceptionally(error);
            assertSame(error, f.item(0).getError());
        });
    }

    @Test
    public void aStageThatEndsAsCancelledCancelsWithoutTheCancelHandler() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            AtomicInteger cancelCalls = new AtomicInteger();
            f.uploadAllItems();
            f.attempts.get(0).run.setCancelHandler(cancelCalls::incrementAndGet);
            f.attempts.get(0).future.cancel(true);
            assertEquals(State.CANCELLED, f.item(0).getState());
            assertNull(f.item(0).getError());

            CompletableFuture<Object> source = new CompletableFuture<>();
            f.upload.setUploadHandler(run -> {
                run.setCancelHandler(cancelCalls::incrementAndGet);
                return source.thenApply(value -> value);
            });
            f.upload.upload(f.item(0));
            source.completeExceptionally(new CancellationException());
            assertEquals(State.CANCELLED, f.item(0).getState(), "wrapped by the derived stage");
            assertEquals(0, cancelCalls.get());
        });
    }

    @Test
    public void aHandlerThatThrowsOrReturnsNullFails() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            IllegalArgumentException error = new IllegalArgumentException("bad");
            f.upload.setUploadHandler(run -> {
                throw error;
            });
            f.upload.upload(f.item(0));
            assertEquals(State.FAILED, f.item(0).getState());
            assertSame(error, f.item(0).getError());
            f.upload.setUploadHandler(run -> null);
            f.upload.upload(f.item(1));
            assertEquals(State.FAILED, f.item(1).getState());
            assertInstanceOf(IllegalStateException.class, f.item(1).getError());
            assertFalse(f.upload.isUploading());
        });
    }

    @Test
    public void aHandlerCanThrowAnUndeclaredCheckedException() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            f.upload.setMaxConcurrentUploads(1);
            IOException error = new IOException("cannot open");
            f.upload.setUploadHandler(run -> {
                throw RXFileUploadViewQueueTest.<RuntimeException>unchecked(error);
            });
            f.uploadAllItems();
            assertEquals(List.of(State.FAILED, State.FAILED), f.states());
            assertSame(error, f.item(0).getError());
            assertFalse(f.upload.isUploading());
        });
    }

    @Test
    public void onlyTheFirstOutcomeCounts() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            f.upload.upload(f.item(0));
            f.attempts.get(0).run.fail("first");
            f.attempts.get(0).run.fail("second");
            f.attempts.get(0).future.complete("done");
            assertEquals(State.FAILED, f.item(0).getState());
            assertEquals("first", f.item(0).getErrorMessage());
            assertNull(f.item(0).getResult());
        });
    }

    @Test
    public void failingInsideTheHandlerCancelsTheReturnedStage() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            CompletableFuture<Object> returned = new CompletableFuture<>();
            f.upload.setUploadHandler(run -> {
                run.fail("Not signed in");
                return returned;
            });
            f.upload.upload(f.item(0));
            assertEquals(State.FAILED, f.item(0).getState());
            assertEquals("Not signed in", f.item(0).getErrorMessage());
            assertTrue(returned.isCancelled());

            f.upload.setUploadHandler(run -> {
                run.fail("Still not signed in");
                return null;
            });
            f.upload.upload(f.item(0));
            assertEquals("Still not signed in", f.item(0).getErrorMessage());
            assertNull(f.item(0).getError());
        });
    }

    @Test
    public void aFinishedAttemptLetsGoOfTheControl() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            f.uploadAllItems();
            Run succeeded = f.attempts.get(0).run;
            Run cancelled = f.attempts.get(1).run;
            assertNotNull(field(succeeded, "queue"));
            f.attempts.get(0).future.complete(null);
            f.upload.cancel(f.item(1));
            for (Run run : List.of(succeeded, cancelled)) {
                assertNull(field(run, "queue"));
                assertNull(field(run, "stage"));
                assertNull(field(run, "cancelHandler"));
            }
        });
    }

    // ==================== Late reports ====================

    @Test
    public void reportsOfARemovedItemDoNotReachItAfterItIsAddedAgain() throws Exception {
        Fixture f = onFx(() -> new Fixture(1));
        runFx(() -> {
            RXFileItem item = f.item(0);
            f.upload.upload(item);
            f.attempts.get(0).run.updateProgress(0.4);
            f.upload.getItems().remove(item);
            assertEquals(State.CANCELLED, item.getState());
            f.upload.getItems().add(item);
            assertEquals(State.CANCELLED, item.getState(), "adding it again resumes nothing");
            f.upload.upload(item);
        });
        AtomicInteger changes = countChanges(f.item(0));
        onBackground(() -> {
            f.attempts.get(0).run.updateProgress(0.6);
            f.attempts.get(0).future.complete("late");
            f.attempts.get(0).run.fail("late");
        });
        runFx(() -> {
            assertEquals(0, changes.get());
            assertEquals(State.UPLOADING, f.item(0).getState());
            assertEquals(-1.0, f.item(0).getProgress());
            f.attempts.get(1).future.complete("second");
            assertEquals("second", f.item(0).getResult());
        });
    }

    @Test
    public void aLateFailureOfTheFirstAttemptDoesNotFailTheRetry() throws Exception {
        Fixture f = onFx(() -> new Fixture(1));
        runFx(() -> {
            f.upload.upload(f.item(0));
            f.attempts.get(0).run.fail("first");
            f.upload.upload(f.item(0));
        });
        AtomicInteger changes = countChanges(f.item(0));
        onBackground(() -> {
            f.attempts.get(0).run.fail("again");
            f.attempts.get(0).future.completeExceptionally(new IOException("again"));
        });
        runFx(() -> {
            assertEquals(0, changes.get());
            assertEquals(State.UPLOADING, f.item(0).getState());
        });
    }

    @Test
    public void anOutcomeFromAnotherThreadIsAppliedOnTheFxThread() throws Exception {
        Fixture f = onFx(() -> new Fixture(1));
        AtomicReference<Boolean> onFxThread = new AtomicReference<>();
        runFx(() -> {
            f.upload.upload(f.item(0));
            f.item(0).stateProperty().addListener((obs, old, state) ->
                    onFxThread.set(Platform.isFxApplicationThread()));
        });
        onBackground(() -> f.attempts.get(0).future.complete("id"));
        runFx(() -> {
            assertEquals(State.SUCCEEDED, f.item(0).getState());
            assertEquals(true, onFxThread.get());
        });
    }

    // ==================== Progress of an item ====================

    @Test
    public void reportedProgressIsClampedAndUnknownValuesAreIndeterminate() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            RXFileItem item = f.item(0);
            f.upload.upload(item);
            Run run = f.attempts.get(0).run;
            assertEquals(-1.0, item.getProgress());
            run.updateProgress(0.25);
            assertEquals(0.25, item.getProgress());
            run.updateProgress(-3.0);
            assertEquals(-1.0, item.getProgress());
            run.updateProgress(1.5);
            assertEquals(1.0, item.getProgress());
            run.updateProgress(Double.NaN);
            assertEquals(-1.0, item.getProgress());
        });
    }

    @Test
    public void anUnsuccessfulUploadKeepsTheLastReportedProgress() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            f.uploadAllItems();
            f.attempts.get(0).run.updateProgress(0.7);
            f.attempts.get(0).run.fail(null);
            assertEquals(0.7, f.item(0).getProgress());
            f.attempts.get(1).run.fail(null);
            assertEquals(0.0, f.item(1).getProgress(), "nothing was reported");
            f.attempts.get(2).run.updateProgress(0.4);
            f.upload.cancel(f.item(2));
            assertEquals(0.4, f.item(2).getProgress());
            f.upload.setMaxConcurrentUploads(1);
            f.upload.upload(f.item(1));
            f.upload.upload(f.item(0));
            assertEquals(State.QUEUED, f.item(0).getState());
            assertEquals(0.0, f.item(0).getProgress(), "a queued item starts over");
        });
    }

    @Test
    public void manyReportsFromAnotherThreadAreAppliedOnce() throws Exception {
        Fixture f = onFx(() -> new Fixture(1));
        List<Number> values = new ArrayList<>();
        runFx(() -> {
            f.upload.upload(f.item(0));
            f.item(0).progressProperty().addListener((obs, old, value) -> values.add(value));
            // The JavaFX application thread is busy in here until all reports are made.
            onBackground(() -> {
                for (int i = 1; i <= 1_000; i++) {
                    f.attempts.get(0).run.updateProgress(i / 2_000.0);
                }
            });
            assertTrue(values.isEmpty());
        });
        runFx(() -> assertEquals(List.of(0.5), values));
    }

    // ==================== Slots ====================

    @Test
    public void filesStartInTheOrderOfTheListUpToTheLimit() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(5);
            f.upload.setMaxConcurrentUploads(2);
            f.uploadAllItems();
            assertEquals(List.of(f.item(0), f.item(1)), f.started());
            assertEquals(State.QUEUED, f.item(2).getState());

            f.upload.getItems().sort(Comparator.comparing(RXFileItem::getName).reversed());
            assertEquals(2, f.attempts.size(), "sorting starts and cancels nothing");
            assertTrue(f.attempts.get(0).run.isCurrent());
            f.attempts.get(0).future.complete(null);
            assertEquals("file-4", f.started().get(2).getName(), "the first waiting one in the new order");
        });
    }

    @Test
    public void setAllKeepsTheUploadsOfItemsThatMoveButSwappingDoesNot() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            f.uploadAllItems();
            List<RXFileItem> reversed = new ArrayList<>(f.upload.getItems());
            Collections.reverse(reversed);
            f.upload.getItems().setAll(reversed);
            assertEquals(3L, f.count(State.UPLOADING));

            Collections.swap(f.upload.getItems(), 0, 1);
            assertEquals(1L, f.count(State.CANCELLED), "one of the two was out of the list for a moment");
            assertEquals(2L, f.count(State.UPLOADING));
        });
    }

    @Test
    public void anAttemptGivesItsSlotBackOnce() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(6);
            f.upload.setMaxConcurrentUploads(2);
            f.uploadAllItems();
            Attempt first = f.attempts.get(0);
            f.upload.cancel(first.run.getItem());
            first.run.fail("late");
            first.future.complete("late");
            assertEquals(2, f.count(State.UPLOADING));
            assertEquals(3, f.attempts.size());
        });
    }

    @Test
    public void raisingTheLimitStartsMoreAndLoweringItCancelsNone() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(6);
            f.uploadAllItems();
            assertEquals(3, f.count(State.UPLOADING));
            f.upload.setMaxConcurrentUploads(5);
            assertEquals(5, f.count(State.UPLOADING));
            f.upload.setMaxConcurrentUploads(0);
            assertEquals(5, f.count(State.UPLOADING));
            for (int i = 0; i < 4; i++) {
                f.attempts.get(i).future.complete(null);
            }
            assertEquals(1, f.count(State.UPLOADING), "a limit below 1 acts as 1");
            assertEquals(1, f.count(State.QUEUED));
            f.attempts.get(4).future.complete(null);
            assertEquals(6, f.attempts.size());
        });
    }

    @Test
    public void aWaitingFileReturnsToReadyWhenTheHandlerIsGone() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            f.upload.setMaxConcurrentUploads(1);
            f.uploadAllItems();
            f.upload.setUploadHandler(null);
            assertEquals(State.UPLOADING, f.item(0).getState());
            assertEquals(State.QUEUED, f.item(1).getState());
            f.attempts.get(0).future.complete(null);
            assertEquals(List.of(State.SUCCEEDED, State.READY, State.READY), f.states());
            assertFalse(f.upload.isUploading());
        });
    }

    @Test
    public void filesThatFinishAtOnceDoNotDeepenTheCallStack() throws Exception {
        runFx(() -> {
            int each = 1_000;
            Fixture f = new Fixture(2 * each);
            f.upload.setMaxConcurrentUploads(1);
            AtomicInteger calls = new AtomicInteger();
            Set<Long> depths = new HashSet<>();
            f.upload.setUploadHandler(run -> {
                depths.add(StackWalker.getInstance().walk(Stream::count));
                return calls.getAndIncrement() < each
                        ? CompletableFuture.completedFuture("ok")
                        : CompletableFuture.failedFuture(new IOException("not signed in"));
            });
            List<Boolean> uploading = new ArrayList<>();
            f.upload.uploadingProperty().addListener((obs, old, value) -> uploading.add(value));
            CompletableFuture<Void> outcome = f.upload.uploadAll().toCompletableFuture();
            assertEquals(2 * each, calls.get(), "one call for each item");
            assertEquals(1, depths.size(), "every call is made from the same depth");
            assertEquals(each, f.count(State.SUCCEEDED));
            assertEquals(each, f.count(State.FAILED));
            assertEquals(List.of(true, false), uploading);
            assertTrue(outcome.isCompletedExceptionally());
        });
    }

    @Test
    public void uploadIgnoresWhatItCannotStart() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            RXFileItem stranger = item("stranger", 1L);
            f.upload.upload(stranger);
            assertEquals(State.READY, stranger.getState());
            RXFileItem saved = RXFileItem.uploaded("saved", 1L, null);
            f.upload.getItems().add(saved);
            f.upload.upload(saved);
            assertEquals(State.SUCCEEDED, saved.getState());
            f.upload.upload(f.item(0));
            f.upload.upload(f.item(0));
            assertEquals(1, f.attempts.size());
            f.attempts.get(0).future.complete(null);
            f.upload.upload(f.item(0));
            assertEquals(1, f.attempts.size(), "an uploaded file is not uploaded again");
            f.upload.setUploadHandler(null);
            RXFileItem ready = item("ready", 1L);
            f.upload.getItems().add(ready);
            f.upload.upload(ready);
            assertEquals(State.READY, ready.getState());
        });
    }

    // ==================== Listeners during the start ====================

    @Test
    public void anItemCancelledOrRemovedByItsStateListenerNeverReachesTheHandler() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            RXFileItem cancelled = f.item(0);
            RXFileItem removed = f.item(1);
            cancelled.stateProperty().addListener((obs, old, state) -> {
                if (state == State.UPLOADING) {
                    f.upload.cancel(cancelled);
                }
            });
            removed.stateProperty().addListener((obs, old, state) -> {
                if (state == State.UPLOADING) {
                    f.upload.getItems().remove(removed);
                }
            });
            f.uploadAllItems();
            assertTrue(f.attempts.isEmpty());
            assertEquals(State.CANCELLED, cancelled.getState());
            assertEquals(State.CANCELLED, removed.getState());
            assertFalse(f.upload.isUploading());
        });
    }

    @Test
    public void nothingStartsWhileSeveralItemsAreBeingQueuedOrCancelled() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(4);
            f.upload.setMaxConcurrentUploads(1);
            List<Long> queuedAtStart = new ArrayList<>();
            f.upload.setUploadHandler(run -> {
                queuedAtStart.add(f.count(State.QUEUED));
                return f.handle(run);
            });
            f.item(0).stateProperty().addListener((obs, old, state) -> {
                if (state == State.QUEUED) {
                    f.upload.setMaxConcurrentUploads(2);
                }
            });
            f.item(2).stateProperty().addListener((obs, old, state) -> {
                if (state == State.CANCELLED) {
                    f.upload.setMaxConcurrentUploads(3);
                }
            });
            f.uploadAllItems();
            assertEquals(List.of(3L, 2L), queuedAtStart, "all four were queued before the first one started");
            f.upload.cancelAll();
            assertEquals(2, f.attempts.size(), "the last waiting file did not take the new slot");
            assertEquals(4, f.count(State.CANCELLED));
        });
    }

    // ==================== Automatic upload ====================

    @Test
    public void filesAreQueuedAfterTheEventAndUploadedTogether() throws Exception {
        List<File> files = files("a.txt", "b.txt", "c.txt", "d.txt");
        runFx(() -> {
            Fixture f = new Fixture(0);
            List<String> log = new ArrayList<>();
            f.upload.setOnFilesChecked(event -> {
                log.add("event " + f.attempts.size());
                for (RXFileItem item : event.getAccepted()) {
                    item.stateProperty().addListener((obs, old, state) ->
                            log.add(item.getName() + " " + state));
                }
            });
            f.upload.setMaxConcurrentUploads(1);
            f.upload.setUploadHandler(run -> CompletableFuture.completedFuture(null));
            List<Boolean> uploading = new ArrayList<>();
            f.upload.uploadingProperty().addListener((obs, old, value) -> uploading.add(value));
            f.upload.addFiles(files.subList(0, 2));
            assertEquals(List.of("event 0", "a.txt QUEUED", "b.txt QUEUED", "a.txt UPLOADING",
                    "a.txt SUCCEEDED", "b.txt UPLOADING", "b.txt SUCCEEDED"), log);
            assertEquals(List.of(true, false), uploading, "not false between two files");

            log.clear();
            f.upload.setUploadHandler(run -> CompletableFuture.failedFuture(new IOException()));
            f.upload.addFiles(files.subList(2, 3));
            assertEquals(List.of("event 0", "c.txt QUEUED", "c.txt UPLOADING", "c.txt FAILED"), log);
        });
    }

    @Test
    public void aFileRemovedInTheEventIsNotUploaded() throws Exception {
        List<File> files = files("a.txt", "b.txt");
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.setOnFilesChecked(event -> f.upload.getItems().remove(event.getAccepted().get(0)));
            f.upload.addFiles(files);
            assertEquals(List.of("b.txt"), f.started().stream().map(RXFileItem::getName)
                    .collect(Collectors.toList()));
        });
    }

    @Test
    public void nothingElseStartsByItself() throws Exception {
        List<File> files = files("a.txt", "b.txt", "c.txt");
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.setAutoUpload(false);
            f.upload.addFiles(files.subList(0, 1));
            f.upload.setAutoUpload(true);
            assertTrue(f.attempts.isEmpty(), "turning autoUpload on");

            f.upload.setUploadHandler(null);
            f.upload.addFiles(files.subList(1, 2));
            f.upload.setUploadHandler(f::handle);
            assertTrue(f.attempts.isEmpty(), "setting a handler");

            f.upload.getItems().add(item("written", 1L));
            assertTrue(f.attempts.isEmpty(), "writing into the list");

            f.upload.addFiles(files.subList(2, 3));
            assertEquals(1, f.attempts.size(), "only the files of the addition itself");
            assertEquals("c.txt", f.started().get(0).getName());
        });
    }

    @Test
    public void aReplacementInSingleModeCancelsTheOldUploadFirst() throws Exception {
        List<File> files = files("a.txt", "b.txt");
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.setMaxFiles(1);
            f.upload.addFiles(files.subList(0, 1));
            RXFileItem first = f.upload.getItems().get(0);
            List<String> log = new ArrayList<>();
            f.attempts.get(0).run.setCancelHandler(() -> log.add("cancelled in list "
                    + f.upload.getItems().contains(first)));
            f.upload.addEventHandler(RXFileUploadEvent.ANY, event -> log.add(event.getEventType().getName()));
            f.upload.addFiles(files.subList(1, 2));
            assertEquals(List.of("cancelled in list true", "RX_FILE_UPLOAD_FILES_CHECKED"), log);
            assertEquals(State.CANCELLED, first.getState());
            assertTrue(f.attempts.get(0).future.isCancelled());
            assertEquals(List.of(files.get(1)), f.upload.getItems().stream().map(RXFileItem::getFile)
                    .collect(Collectors.toList()));
            assertEquals(State.UPLOADING, f.upload.getItems().get(0).getState());
        });
    }

    // ==================== Cancelling ====================

    @Test
    public void cancelRunsTheHandlerLastAndThenStartsTheNext() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            f.upload.setMaxConcurrentUploads(1);
            f.uploadAllItems();
            Attempt first = f.attempts.get(0);
            List<Object> seen = new ArrayList<>();
            first.run.setCancelHandler(() -> {
                seen.add(first.run.getItem().getState());
                seen.add(first.run.isCurrent());
                seen.add(f.attempts.size());
            });
            f.upload.cancel(first.run.getItem());
            assertEquals(List.of(State.CANCELLED, false, 1), seen);
            assertTrue(first.future.isCancelled());
            assertEquals(2, f.attempts.size());
            f.upload.cancel(f.item(2));
            assertEquals(State.CANCELLED, f.item(2).getState(), "a waiting file");
            assertEquals(2, f.attempts.size());
            f.attempts.get(1).future.complete(null);
            f.upload.cancel(f.item(1));
            assertEquals(State.SUCCEEDED, f.item(1).getState());
        });
    }

    @Test
    public void cancelAllReachesEveryItemEvenIfAHandlerThrows() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            f.upload.setMaxConcurrentUploads(2);
            f.uploadAllItems();
            List<String> log = new ArrayList<>();
            IllegalStateException failure = new IllegalStateException("cancel");
            f.attempts.get(0).run.setCancelHandler(() -> {
                log.add("first " + f.states());
                throw failure;
            });
            f.attempts.get(1).run.setCancelHandler(() -> log.add("second"));
            List<Throwable> uncaught = uncaughtIn(f.upload::cancelAll);
            assertEquals(List.of("first [CANCELLED, CANCELLED, CANCELLED]", "second"), log);
            assertEquals(List.of(failure), uncaught);
            assertEquals(2, f.attempts.size(), "the waiting file did not take a free slot");
            assertTrue(f.attempts.get(0).future.isCancelled());
            assertFalse(f.upload.isUploading());
        });
    }

    @Test
    public void aCancelHandlerCanThrowAnUndeclaredCheckedException() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            f.uploadAllItems();
            IOException error = new IOException("cannot close");
            AtomicInteger second = new AtomicInteger();
            f.attempts.get(0).run.setCancelHandler(() -> {
                throw RXFileUploadViewQueueTest.<RuntimeException>unchecked(error);
            });
            f.attempts.get(1).run.setCancelHandler(second::incrementAndGet);
            assertEquals(List.of(error), uncaughtIn(f.upload::cancelAll));
            assertEquals(1, second.get());
            assertTrue(f.attempts.get(0).future.isCancelled());
        });
    }

    @Test
    public void aStageThatIsNoFutureIsLeftAlone() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            CompletableFuture<Object> source = new CompletableFuture<>();
            f.upload.setUploadHandler(run -> stageWithoutFuture(source));
            f.upload.upload(f.item(0));
            f.upload.cancel(f.item(0));
            assertEquals(State.CANCELLED, f.item(0).getState());
            assertFalse(source.isDone());
        });
    }

    @Test
    public void aCancelHandlerSetAfterTheCancellationIsCalledOnce() throws Exception {
        Fixture f = onFx(() -> new Fixture(2));
        runFx(() -> {
            f.uploadAllItems();
            f.upload.cancel(f.item(0));
            f.attempts.get(1).future.complete(null);
        });
        List<Boolean> calls = new ArrayList<>();
        AtomicInteger afterTheEnd = new AtomicInteger();
        onBackground(() -> {
            f.attempts.get(0).run.setCancelHandler(() -> calls.add(Platform.isFxApplicationThread()));
            f.attempts.get(1).run.setCancelHandler(afterTheEnd::incrementAndGet);
        });
        runFx(() -> {
            assertEquals(List.of(true), calls);
            assertEquals(0, afterTheEnd.get(), "the attempt had ended by itself");
        });
    }

    // ==================== uploadAll ====================

    @Test
    public void uploadAllCompletesOnceEverythingIsUploaded() throws Exception {
        Fixture f = onFx(() -> new Fixture(4));
        List<String> log = new ArrayList<>();
        runFx(() -> {
            f.upload.getItems().add(RXFileItem.uploaded("saved", 1L, null));
            f.upload.upload(f.item(0));
            f.attempts.get(0).run.fail(null);
            f.upload.upload(f.item(1));
            f.upload.cancel(f.item(1));
            f.upload.upload(f.item(2));
            CompletionStage<Void> stage = f.upload.uploadAll();
            stage.whenComplete((value, error) -> log.add(error + " " + Platform.isFxApplicationThread()
                    + " " + f.upload.isUploading()));
            assertEquals(6, f.attempts.size() + f.count(State.QUEUED), "the failed and the cancelled one too");
        });
        onBackground(() -> {
            for (Attempt attempt : List.copyOf(f.attempts)) {
                attempt.future.complete(null);
            }
        });
        runFx(() -> {
            assertTrue(log.isEmpty(), "one is left");
            f.attempts.get(f.attempts.size() - 1).future.complete(null);
            assertEquals(List.of("null true false"), log);
        });
    }

    @Test
    public void uploadAllWaitsForWhatWasUploadingBefore() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            f.upload.upload(f.item(0));
            CompletableFuture<Void> outcome = f.upload.uploadAll().toCompletableFuture();
            assertFalse(outcome.isDone());
            f.attempts.get(0).future.complete(null);
            assertTrue(outcome.isDone());
            assertFalse(outcome.isCompletedExceptionally());
        });
    }

    @Test
    public void uploadAllLooksAtTheListOfTheMomentItCompletes() throws Exception {
        List<File> files = files("late.txt");
        runFx(() -> {
            Fixture removed = new Fixture(2);
            CompletableFuture<Void> withoutTheFailed = removed.upload.uploadAll().toCompletableFuture();
            removed.attempts.get(0).run.fail(null);
            removed.upload.getItems().remove(removed.item(0));
            removed.attempts.get(1).future.complete(null);
            assertFalse(withoutTheFailed.isCompletedExceptionally());
            assertTrue(withoutTheFailed.isDone());

            Fixture added = new Fixture(1);
            added.upload.setAutoUpload(false);
            CompletableFuture<Void> withAReadyFile = added.upload.uploadAll().toCompletableFuture();
            added.upload.addFiles(files);
            added.attempts.get(0).future.complete(null);
            assertTrue(withAReadyFile.isCompletedExceptionally());

            Fixture automatic = new Fixture(1);
            CompletableFuture<Void> withAll = automatic.upload.uploadAll().toCompletableFuture();
            automatic.upload.addFiles(files);
            automatic.attempts.get(0).future.complete(null);
            assertFalse(withAll.isDone(), "the added file is uploading");
            automatic.attempts.get(1).future.complete(null);
            assertFalse(withAll.isCompletedExceptionally());
            assertTrue(withAll.isDone());
        });
    }

    @Test
    public void changingTheOrderWhileAFileIsBeingFinishedDoesNotEndTheWait() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            RXFileItem last = f.item(0);
            // Moves a finished file to the end; its progress is written before its state.
            last.progressProperty().addListener((obs, old, value) -> {
                if (value.doubleValue() == 1.0) {
                    f.upload.getItems().sort(Comparator.comparing(item -> item == last));
                }
            });
            List<Boolean> uploading = new ArrayList<>();
            CompletableFuture<Void> outcome = f.upload.uploadAll().toCompletableFuture();
            f.upload.uploadingProperty().addListener((obs, old, value) ->
                    uploading.add(last.getState() == State.SUCCEEDED));
            f.attempts.get(1).future.complete(null);
            f.attempts.get(0).future.complete(null);
            assertTrue(outcome.isDone());
            assertFalse(outcome.isCompletedExceptionally());
            assertEquals(List.of(true), uploading, "changes once, after the state");
        });
    }

    @Test
    public void uploadAllFailsWithTheNumberOfMissingFiles() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            CompletionStage<Void> stage = f.upload.uploadAll();
            List<Throwable> errors = new ArrayList<>();
            stage.whenComplete((value, error) -> errors.add(error));
            f.attempts.get(0).run.fail(null);
            f.upload.cancel(f.item(1));
            f.attempts.get(2).future.complete(null);
            assertEquals(1, errors.size());
            assertInstanceOf(CompletionException.class, errors.get(0));
            assertInstanceOf(IllegalStateException.class, errors.get(0).getCause());
            assertEquals("2 of 3 file(s) are not uploaded", errors.get(0).getCause().getMessage());
        });
    }

    @Test
    public void uploadAllWithoutAHandlerOrWithoutFiles() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            f.upload.setUploadHandler(null);
            CompletionException error = assertThrows(CompletionException.class,
                    () -> f.upload.uploadAll().toCompletableFuture().join());
            assertInstanceOf(IllegalStateException.class, error.getCause());
            assertEquals(State.READY, f.item(0).getState());

            f.upload.getItems().setAll(RXFileItem.uploaded("saved", 1L, null));
            assertFalse(f.upload.uploadAll().toCompletableFuture().isCompletedExceptionally(), "nothing to upload");
            f.upload.getItems().clear();
            CompletableFuture<Void> empty = f.upload.uploadAll().toCompletableFuture();
            assertTrue(empty.isDone());
            assertFalse(empty.isCompletedExceptionally());
        });
    }

    @Test
    public void theReturnedStageCannotEndTheUploads() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            CompletionStage<Void> stage = f.upload.uploadAll();
            AtomicInteger completions = new AtomicInteger();
            stage.thenRun(completions::incrementAndGet);
            stage.toCompletableFuture().cancel(true);
            assertEquals(State.UPLOADING, f.item(0).getState());
            f.attempts.get(0).future.complete(null);
            assertEquals(1, completions.get());
        });
    }

    @Test
    public void uploadAllWaitsForTheFileThatReplacesAnother() throws Exception {
        List<File> files = files("a.txt", "b.txt", "c.txt");
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.setMaxFiles(1);
            f.upload.addFiles(files.subList(0, 1));
            CompletableFuture<Void> outcome = f.upload.uploadAll().toCompletableFuture();
            f.upload.addFiles(files.subList(1, 2));
            assertFalse(outcome.isDone(), "the new file is still uploading");
            f.attempts.get(1).future.complete("id");
            assertTrue(outcome.isDone());
            assertFalse(outcome.isCompletedExceptionally());

            f.upload.addFiles(files.subList(0, 1));
            CompletableFuture<Void> second = f.upload.uploadAll().toCompletableFuture();
            f.upload.setAutoUpload(false);
            f.upload.addFiles(files.subList(2, 3));
            assertTrue(second.isCompletedExceptionally(), "the new file is not uploaded by itself");
        });
    }

    @Test
    public void uploadAllWaitsForFilesWhoseEventIsStillBeingHandled() throws Exception {
        List<File> files = files("a.txt", "b.txt");
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.addFiles(files.subList(0, 1));
            CompletableFuture<Void> outcome = f.upload.uploadAll().toCompletableFuture();
            f.upload.setOnFilesChecked(event -> f.attempts.get(0).future.complete("id"));
            f.upload.addFiles(files.subList(1, 2));
            assertFalse(outcome.isDone(), "the second file is still uploading");
            f.attempts.get(1).future.complete("id");
            assertTrue(outcome.isDone());
            assertFalse(outcome.isCompletedExceptionally());
        });
    }

    @Test
    public void uploadAllInTheEventDoesNotWaitForTheEvent() throws Exception {
        List<File> files = files("a.txt");
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            upload.setMaxFiles(1);
            upload.setAutoUpload(false);
            upload.setUploadHandler(run -> CompletableFuture.completedFuture("id"));
            List<Boolean> done = new ArrayList<>();
            upload.setOnFilesChecked(event -> done.add(upload.uploadAll().toCompletableFuture().isDone()));
            upload.addFiles(files);
            assertEquals(List.of(true), done);
        });
    }

    @Test
    public void uploadAllCompletesAfterTheListIsEmptied() throws Exception {
        CompletableFuture<Void> outcome = onFx(() -> {
            Fixture f = new Fixture(1);
            CompletableFuture<Void> waiting = f.upload.uploadAll().toCompletableFuture();
            f.upload.getItems().clear();
            return waiting;
        });
        runFx(() -> {
            assertTrue(outcome.isDone());
            assertFalse(outcome.isCompletedExceptionally());
        });
    }

    @Test
    public void whoWaitsForUploadAllMayChangeTheList() throws Exception {
        List<File> files = files("late.txt");
        Fixture f = onFx(() -> {
            Fixture fixture = new Fixture(2);
            fixture.upload.uploadAll().thenRun(() -> fixture.upload.getItems().clear());
            fixture.attempts.get(0).future.complete("id");
            // The last file that is uploading leaves, so everything in the list is uploaded.
            fixture.upload.getItems().remove(1);
            return fixture;
        });
        runFx(() -> {
            assertEquals(List.of(), f.upload.getItems());
            f.upload.addFiles(files);
            assertEquals(3, f.attempts.size(), "the control still follows the list");
        });
    }

    // ==================== Changes of the list ====================

    @Test
    public void aNewOrderCancelsNothingButRemovingAndAddingDoes() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(3);
            f.uploadAllItems();
            f.upload.getItems().setAll(f.item(2), f.item(0), f.item(1));
            f.upload.getItems().sort(Comparator.comparing(RXFileItem::getName));
            assertEquals(3, f.count(State.UPLOADING));
            assertEquals(3, f.attempts.stream().filter(attempt -> attempt.run.isCurrent()).count());

            RXFileItem moved = f.upload.getItems().remove(0);
            f.upload.getItems().add(2, moved);
            assertEquals(State.CANCELLED, moved.getState());
            assertEquals(2, f.count(State.UPLOADING));
        });
    }

    @Test
    public void itemsThatLeaveTheListAreCancelled() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(4);
            f.upload.setMaxConcurrentUploads(2);
            f.uploadAllItems();
            List<RXFileItem> all = List.copyOf(f.upload.getItems());
            AtomicInteger cancelCalls = new AtomicInteger();
            f.attempts.forEach(attempt -> attempt.run.setCancelHandler(cancelCalls::incrementAndGet));
            f.upload.getItems().clear();
            assertEquals(2, cancelCalls.get());
            assertEquals(2, f.attempts.size());
            assertTrue(all.stream().allMatch(item -> item.getState() == State.CANCELLED));
            assertFalse(f.upload.isUploading());
        });
    }

    @Test
    public void removingTellsEqualItemsApart() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.getItems().addAll(new EqualItem(), new EqualItem());
            f.uploadAllItems();
            RXFileItem first = f.item(0);
            RXFileItem second = f.item(1);
            FileUploadViewAccess.remove(f.upload, second);
            assertEquals(1, f.upload.getItems().size());
            assertSame(first, f.item(0));
            assertEquals(State.UPLOADING, first.getState());
            assertEquals(State.CANCELLED, second.getState());
        });
    }

    // ==================== Summary ====================

    @Test
    public void overallProgressIsWeightedBySize() throws Exception {
        runFx(() -> {
            RXFileUploadView upload = new RXFileUploadView();
            List<Run> runs = new ArrayList<>();
            List<CompletableFuture<Object>> futures = new ArrayList<>();
            upload.setUploadHandler(run -> {
                runs.add(run);
                futures.add(new CompletableFuture<>());
                return futures.get(futures.size() - 1);
            });
            RXFileItem small = item("small", 100L);
            RXFileItem large = item("large", 300L);
            upload.getItems().addAll(RXFileItem.uploaded("saved", 10_000L, null), small, large);
            assertEquals(0.0, upload.getProgress());
            upload.uploadAll();
            assertEquals(-1.0, upload.getProgress());
            runs.get(0).updateProgress(0.0);
            assertEquals(0.0, upload.getProgress(), "a reported 0 is a progress");
            runs.get(1).updateProgress(0.5);
            assertEquals(0.375, upload.getProgress(), EPSILON);
            futures.get(0).complete(null);
            assertEquals(0.625, upload.getProgress(), EPSILON);
            runs.get(1).fail(null);
            assertEquals(0.25, upload.getProgress(), EPSILON);
            upload.getItems().remove(large);
            assertEquals(1.0, upload.getProgress());
            upload.getItems().remove(small);
            assertEquals(0.0, upload.getProgress(), "no local file left");
        });
    }

    @Test
    public void filesWithoutAKnownSizeCountAsOneByte() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(0);
            f.upload.getItems().addAll(item("empty", 0L), item("unknown", -1L), item("two", 2L));
            f.uploadAllItems();
            f.attempts.get(0).future.complete(null);
            assertEquals(0.25, f.upload.getProgress(), EPSILON);
            f.attempts.get(1).run.updateProgress(0.5);
            assertEquals(0.375, f.upload.getProgress(), EPSILON);
        });
    }

    @Test
    public void anIndeterminateFileCountsAsNothingNextToAnUploadedOne() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(2);
            f.uploadAllItems();
            f.attempts.get(0).future.complete(null);
            f.attempts.get(1).run.updateProgress(-1.0);
            assertEquals(0.5, f.upload.getProgress(), EPSILON);
        });
    }

    @Test
    public void theUploadingPseudoClassFollowsTheProperty() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            assertFalse(f.upload.getPseudoClassStates().contains(UPLOADING));
            f.upload.upload(f.item(0));
            assertTrue(f.upload.getPseudoClassStates().contains(UPLOADING));
            f.attempts.get(0).future.complete(null);
            assertFalse(f.upload.getPseudoClassStates().contains(UPLOADING));
        });
    }

    @Test
    public void retryingFromAFailedCountListenerKeepsTheSummaryRight() throws Exception {
        runFx(() -> {
            Fixture f = new Fixture(1);
            f.upload.failedCountProperty().addListener((obs, old, count) -> {
                if (count.intValue() == 1 && f.attempts.size() == 1) {
                    f.upload.upload(f.item(0));
                }
            });
            f.upload.upload(f.item(0));
            f.attempts.get(0).run.fail(null);
            assertEquals(State.UPLOADING, f.item(0).getState());
            assertTrue(f.upload.isUploading());
            assertEquals(0, f.upload.getFailedCount());
            assertEquals(-1.0, f.upload.getProgress());
        });
    }

    @Test
    public void commandsMustRunOnTheFxThread() throws Exception {
        Fixture f = onFx(() -> new Fixture(1));
        assertThrows(IllegalStateException.class, () -> f.upload.upload(f.item(0)));
        assertThrows(IllegalStateException.class, f.upload::uploadAll);
        assertThrows(IllegalStateException.class, () -> f.upload.cancel(f.item(0)));
        assertThrows(IllegalStateException.class, f.upload::cancelAll);
    }

    // ==================== Helpers ====================

    /** One call of the upload handler and the future it returned. */
    private static final class Attempt {
        private final Run run;
        private final CompletableFuture<Object> future = new CompletableFuture<>();

        private Attempt(Run run) {
            this.run = run;
        }
    }

    /** An item of an application that compares its items by something else than identity. */
    private static final class EqualItem extends RXFileItem {
        private EqualItem() {
            super(new File("equal"), 10L);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof EqualItem;
        }

        @Override
        public int hashCode() {
            return 1;
        }
    }

    /** A control with items of 10 bytes and a handler that returns futures. */
    private static final class Fixture {
        private final RXFileUploadView upload = new RXFileUploadView();
        private final List<Attempt> attempts = new ArrayList<>();

        private Fixture(int count) {
            upload.setUploadHandler(this::handle);
            List<RXFileItem> items = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                items.add(RXFileUploadViewQueueTest.item("file-" + i, 10L));
            }
            upload.getItems().addAll(items);
        }

        private CompletionStage<?> handle(Run run) {
            Attempt attempt = new Attempt(run);
            attempts.add(attempt);
            return attempt.future;
        }

        private RXFileItem item(int index) {
            return upload.getItems().get(index);
        }

        private void uploadAllItems() {
            upload.uploadAll();
        }

        private List<RXFileItem> started() {
            return attempts.stream().map(attempt -> attempt.run.getItem()).collect(Collectors.toList());
        }

        private List<State> states() {
            return upload.getItems().stream().map(RXFileItem::getState).collect(Collectors.toList());
        }

        private long count(State state) {
            return states().stream().filter(value -> value == state).count();
        }
    }

    // The file is only a name here; no test opens it.
    private static RXFileItem item(String name, long size) {
        return new RXFileItem(new File(name), size);
    }

    private List<File> files(String... names) throws IOException {
        List<File> files = new ArrayList<>();
        for (String name : names) {
            files.add(Files.write(directory.resolve(name), new byte[10]).toFile());
        }
        return files;
    }

    // Lets a lambda throw a checked exception it cannot declare, as code in other JVM languages does.
    @SuppressWarnings("unchecked")
    private static <E extends Throwable> E unchecked(Throwable error) throws E {
        throw (E) error;
    }

    private static List<Throwable> uncaughtIn(Runnable action) {
        List<Throwable> uncaught = new ArrayList<>();
        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler before = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, e) -> uncaught.add(e));
        try {
            action.run();
        } finally {
            thread.setUncaughtExceptionHandler(before);
        }
        return uncaught;
    }

    private static Object field(Run run, String name) {
        try {
            Field field = Run.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(run);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static CompletionStage<?> stageWithoutFuture(CompletionStage<?> source) {
        return (CompletionStage<?>) Proxy.newProxyInstance(RXFileUploadViewQueueTest.class.getClassLoader(),
                new Class<?>[] {CompletionStage.class}, (proxy, method, arguments) -> {
                    if ("toCompletableFuture".equals(method.getName())) {
                        throw new UnsupportedOperationException();
                    }
                    return method.invoke(source, arguments);
                });
    }

    private static AtomicInteger countChanges(RXFileItem item) throws InterruptedException {
        AtomicInteger changes = new AtomicInteger();
        runFx(() -> {
            item.stateProperty().addListener((obs, old, value) -> changes.incrementAndGet());
            item.progressProperty().addListener((obs, old, value) -> changes.incrementAndGet());
            item.resultProperty().addListener((obs, old, value) -> changes.incrementAndGet());
            item.errorProperty().addListener((obs, old, value) -> changes.incrementAndGet());
            item.errorMessageProperty().addListener((obs, old, value) -> changes.incrementAndGet());
        });
        return changes;
    }

    private static void onBackground(Runnable task) {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread thread = new Thread(task, "background");
        thread.setUncaughtExceptionHandler((t, e) -> failure.set(e));
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
