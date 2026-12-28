package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileItem.State;
import io.github.leewyatt.rxcontrols.RXFileUploadView.Run;
import javafx.application.Platform;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;

/**
 * Starts the uploads of an {@link RXFileUploadView}, follows each attempt to its
 * end and writes the state of the items. Everything runs on the JavaFX
 * application thread; the {@link Run} handles hand over to it.
 *
 * <p>Listeners of the items and of the control, upload handlers and cancel
 * handlers run in the middle of these methods and may call the control again.
 * So each step first brings the queue's own state up to date and then checks
 * what is still true.</p>
 */
final class FileUploadQueue {

    private final RXFileUploadView upload;
    private final FileAdditions additions;
    // The attempts in flight. An item with an entry holds one upload slot.
    private final Map<RXFileItem, Run> active = new IdentityHashMap<>();
    private final List<CompletableFuture<Void>> waiting = new ArrayList<>();
    private List<RXFileItem> members = List.of();
    // True while the loop that fills the free slots runs; an attempt that ends
    // inside it leaves its slot to the loop instead of starting the next one.
    private boolean filling;
    // Above 0 while several items change together; nothing starts in between.
    private int holds;
    // True while the list is reporting a change; it cannot be changed again until it is done.
    private boolean listChanging;

    /**
     * Creates the queue of a control.
     *
     * @param upload the control
     */
    FileUploadQueue(RXFileUploadView upload) {
        this.upload = upload;
        additions = new FileAdditions(upload, this);
    }

    // ==================== Commands ====================

    /**
     * Adds files to the list of the control and queues them if they are to be uploaded
     * by themselves.
     *
     * @param files the files
     * @return {@code true} if at least one of them was added, or if that is decided later
     */
    boolean receive(List<File> files) {
        return additions.receive(files);
    }

    /**
     * Queues the items that are in the list, have a local file and are not
     * queued, uploading or uploaded, and starts as many as there are slots.
     *
     * @param items the items
     */
    void enqueue(List<RXFileItem> items) {
        holds++;
        try {
            for (RXFileItem item : items) {
                if (isStartable(item) && isMember(item)) {
                    item.toQueued();
                }
            }
        } finally {
            holds--;
        }
        advance();
    }

    /**
     * Queues every item that is not uploaded, and the files that are still being
     * checked once they are in the list, and waits for all of them.
     *
     * @return the stage {@link RXFileUploadView#uploadAll()} returns
     */
    CompletionStage<Void> uploadAll() {
        List<RXFileItem> startable = new ArrayList<>();
        for (RXFileItem item : members) {
            if (isStartable(item)) {
                startable.add(item);
            }
        }
        CompletableFuture<Void> outcome = new CompletableFuture<>();
        if (!startable.isEmpty() && upload.getUploadHandler() == null) {
            outcome.completeExceptionally(new IllegalStateException(
                    "There is no uploadHandler to upload " + startable.size() + " file(s) with"));
        } else {
            waiting.add(outcome);
            additions.requestUpload();
            enqueue(startable);
        }
        return outcome.minimalCompletionStage();
    }

    /**
     * Cancels an item of the list if it is queued or uploading.
     *
     * @param item the item
     */
    void cancel(RXFileItem item) {
        if (isMember(item)) {
            cancelEach(List.of(item));
        }
    }

    /**
     * Cancels every item that is queued or uploading.
     */
    void cancelUploads() {
        cancelEach(members);
    }

    /**
     * Drops the additions that are still being checked and cancels every item that is
     * queued or uploading. The stages of {@code uploadAll} that wait for those additions
     * fail, also when the list is empty: what they were to upload never came.
     */
    void cancelAll() {
        List<CompletableFuture<Void>> failed = List.of();
        holds++;
        try {
            if (additions.abandon()) {
                failed = List.copyOf(waiting);
                waiting.clear();
            }
            cancelUploads();
            additions.updateChecking();
        } finally {
            holds--;
        }
        for (CompletableFuture<Void> outcome : failed) {
            outcome.completeExceptionally(new IllegalStateException(
                    "The added files were still being checked when everything was cancelled"));
        }
        advance();
    }

    /**
     * Takes an item off the list. It is cancelled first: the listeners of the
     * upload state then run before the list changes, not while it reports the
     * change, and can change it themselves.
     *
     * @param item the item
     */
    void remove(RXFileItem item) {
        holds++;
        try {
            cancel(item);
            // By identity, unlike remove(Object).
            upload.getItems().removeIf(other -> other == item);
        } finally {
            holds--;
        }
        advance();
    }

    private void cancelEach(List<RXFileItem> items) {
        List<Run> cancelled = new ArrayList<>();
        holds++;
        try {
            // The queued items first, so that none of them takes a slot that gets free.
            for (RXFileItem item : items) {
                if (item.getState() == State.QUEUED && !active.containsKey(item)) {
                    item.toCancelled();
                }
            }
            for (RXFileItem item : items) {
                Run run = active.get(item);
                if (run != null) {
                    active.remove(item);
                    run.end(true);
                    cancelled.add(run);
                    item.toCancelled();
                }
            }
            updateSummary();
            // Last, because it runs code of the application.
            for (Run run : cancelled) {
                run.notifyCancelled();
            }
        } finally {
            holds--;
        }
        advance();
    }

    // ==================== Changes of the control ====================

    /**
     * Cancels the items that have left the list. Items are told apart by
     * identity after the change, so a new order removes none.
     */
    void itemsChanged() {
        Set<RXFileItem> current = Collections.newSetFromMap(new IdentityHashMap<>());
        current.addAll(upload.getItems());
        List<RXFileItem> left = new ArrayList<>();
        for (RXFileItem item : members) {
            if (!current.contains(item)) {
                left.add(item);
            }
        }
        members = List.copyOf(upload.getItems());
        boolean outer = listChanging;
        listChanging = true;
        try {
            cancelEach(left);
        } finally {
            listChanging = outer;
        }
    }

    /**
     * Fills the slots that are free now, updates the summary of the control
     * and completes the stages of {@code uploadAll} once nothing is being checked,
     * queued or uploading.
     */
    void advance() {
        if (holds > 0) {
            return;
        }
        fillSlots();
        updateSummary();
        completeWaiting();
    }

    // ==================== Attempts ====================

    // A loop, not a recursion: a handler may return a stage that has already
    // completed, and a long list of such files must not deepen the call stack.
    private void fillSlots() {
        if (filling) {
            return;
        }
        filling = true;
        try {
            while (active.size() < Math.max(1, upload.getMaxConcurrentUploads())) {
                RXFileItem next = firstQueued();
                if (next == null) {
                    return;
                }
                start(next);
            }
        } finally {
            filling = false;
        }
    }

    private RXFileItem firstQueued() {
        for (RXFileItem item : members) {
            if (item.getState() == State.QUEUED && !active.containsKey(item)) {
                return item;
            }
        }
        return null;
    }

    private void start(RXFileItem item) {
        Function<Run, CompletionStage<?>> handler = upload.getUploadHandler();
        if (handler == null) {
            item.toReady();
            return;
        }
        Run run = new Run(this, item);
        active.put(item, run);
        item.prepareUpload();
        if (run.isCurrent()) {
            item.toUploading();
            updateSummary();
        }
        // The listeners that just ran may have cancelled or removed the item.
        if (!run.isCurrent()) {
            return;
        }
        CompletionStage<?> stage;
        try {
            stage = handler.apply(run);
        } catch (Exception | Error e) {
            // Exception: a handler written in another JVM language can throw a checked one.
            failed(run, e, null);
            return;
        }
        if (stage == null) {
            failed(run, new IllegalStateException("The uploadHandler returned null"), null);
        } else if (run.isCurrent()) {
            run.follow(stage);
        } else {
            Run.cancelStage(stage);
        }
    }

    /**
     * Applies the progress an attempt has reported.
     *
     * @param run   the attempt
     * @param value the reported value
     */
    void progressed(Run run, double value) {
        if (run.isCurrent()) {
            run.getItem().updateProgress(value);
            updateSummary();
        }
    }

    /**
     * Ends an attempt whose stage has completed.
     *
     * @param run   the attempt
     * @param value the value the stage completed with
     * @param error the error the stage completed with, or {@code null}
     */
    void completed(Run run, Object value, Throwable error) {
        if (error != null) {
            Throwable cause = unwrap(error);
            if (cause instanceof CancellationException) {
                stoppedByApplication(run);
            } else {
                failed(run, cause, null);
            }
        } else if (release(run)) {
            run.getItem().toSucceeded(value);
            advance();
        }
    }

    /**
     * Ends an attempt that has failed.
     *
     * @param run     the attempt
     * @param error   the error, or {@code null}
     * @param message the message of the application, or {@code null}
     */
    void failed(Run run, Throwable error, String message) {
        if (release(run)) {
            run.getItem().toFailed(error, message);
            advance();
        }
    }

    // The stage ended as cancelled: the application knows, so its cancel handler is not called.
    private void stoppedByApplication(Run run) {
        if (release(run)) {
            run.getItem().toCancelled();
            advance();
        }
    }

    // Frees the slot of an attempt; false when it has ended before, which frees nothing.
    private boolean release(Run run) {
        if (!run.isCurrent()) {
            return false;
        }
        active.remove(run.getItem());
        run.end(false);
        return true;
    }

    // A stage derived from another one reports the error of that one wrapped.
    private static Throwable unwrap(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    // ==================== Summary ====================

    // Each value is computed when it is written: the listeners of the one
    // before may have started or cancelled an upload.
    private void updateSummary() {
        upload.setFailedCount(count(State.FAILED));
        upload.setProgress(overallProgress());
        upload.setUploading(isBusy());
    }

    // By state, not by slot: a finished attempt gives its slot back before the
    // result, the progress and the state of its item are written.
    private boolean isBusy() {
        return count(State.QUEUED) > 0 || count(State.UPLOADING) > 0;
    }

    private int count(State state) {
        int count = 0;
        for (RXFileItem item : members) {
            if (item.getState() == state) {
                count++;
            }
        }
        return count;
    }

    private double overallProgress() {
        double total = 0.0;
        double done = 0.0;
        boolean reported = false;
        for (RXFileItem item : members) {
            if (item.getFile() == null) {
                continue;
            }
            double weight = Math.max(1L, item.getSize());
            total += weight;
            if (item.getState() == State.SUCCEEDED) {
                done += weight;
            } else if (item.getState() == State.UPLOADING && item.getProgress() >= 0.0) {
                reported = true;
                done += weight * item.getProgress();
            }
        }
        if (done == 0.0 && !reported && isBusy()) {
            return RXFileItem.INDETERMINATE_PROGRESS;
        }
        return total == 0.0 ? 0.0 : done / total;
    }

    // ==================== Upload All ====================

    /**
     * Sets the stages that are waiting aside while files are added. They are not completed
     * until {@link #waitAgain}; the ones {@code uploadAll} returns in between are.
     *
     * @return the stages
     */
    List<CompletableFuture<Void>> setWaitingAside() {
        List<CompletableFuture<Void>> outcomes = List.copyOf(waiting);
        waiting.clear();
        return outcomes;
    }

    /**
     * Lets the stages wait on, and completes them if there is nothing to wait for.
     *
     * @param outcomes the stages {@link #setWaitingAside()} returned
     */
    void waitAgain(List<CompletableFuture<Void>> outcomes) {
        waiting.addAll(0, outcomes);
        advance();
    }

    private void completeWaiting() {
        // The code that waits for a stage runs in here and may start an upload again.
        while (!waiting.isEmpty() && !isBusy() && !additions.isPending()) {
            if (listChanging) {
                // That code may well clear the list, which only works once the list has
                // finished reporting this change.
                Platform.runLater(this::advance);
                return;
            }
            CompletableFuture<Void> outcome = waiting.remove(0);
            int missing = members.size() - count(State.SUCCEEDED);
            if (missing == 0) {
                outcome.complete(null);
            } else {
                outcome.completeExceptionally(new IllegalStateException(
                        missing + " of " + members.size() + " file(s) are not uploaded"));
            }
        }
    }

    // ==================== Helpers ====================

    private boolean isMember(RXFileItem item) {
        for (RXFileItem member : members) {
            if (member == item) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStartable(RXFileItem item) {
        State state = item.getState();
        return item.getFile() != null
                && (state == State.READY || state == State.FAILED || state == State.CANCELLED);
    }
}
