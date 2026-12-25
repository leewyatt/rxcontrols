package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXFileUploadView.Run;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Limits;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Result;
import io.github.leewyatt.rxcontrols.internal.upload.FolderExpansion;
import io.github.leewyatt.rxcontrols.internal.upload.RejectionTexts;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Puts added files into the list of an {@link RXFileUploadView}, one addition after the
 * other. An addition is checked at once, unless it contains folders to look into: that
 * happens in the background, and the additions that come in the meantime wait for it.
 */
final class FileAdditions {

    private final RXFileUploadView upload;
    private final FileUploadQueue queue;

    // The additions that are not in the list yet. The first one is being checked, or
    // has been and is on its way into the list: it stays here until its files are queued.
    private final Deque<Addition> pending = new ArrayDeque<>();

    /** The files that were added in one go. */
    private static final class Addition {

        private final List<File> files;
        private FolderExpansion expansion;
        private boolean uploadRequested;
        private boolean abandoned;

        private Addition(List<File> files) {
            this.files = files;
        }
    }

    /**
     * Creates the additions of a control.
     *
     * @param upload the control
     * @param queue  the queue that uploads the files
     */
    FileAdditions(RXFileUploadView upload, FileUploadQueue queue) {
        this.upload = upload;
        this.queue = queue;
    }

    /**
     * Returns whether additions are still being checked or waiting for it.
     *
     * @return {@code true} if there are any
     */
    boolean isPending() {
        return !pending.isEmpty();
    }

    /**
     * Adds files.
     *
     * @param files the files
     * @return {@code true} if at least one of them was added, or if that is decided later
     */
    boolean receive(List<File> files) {
        if (files.isEmpty()) {
            return false;
        }
        Addition addition = new Addition(files);
        if (isPending()) {
            pending.add(addition);
            return true;
        }
        Limits limits = upload.limits();
        if (expandsFolders(addition, limits)) {
            pending.add(addition);
            upload.setChecking(true);
            return true;
        }
        // Who already waits for the uploads waits for these files too, also when a new file
        // cancels the one it replaces and for a moment nothing is uploading.
        List<CompletableFuture<Void>> outcomes = queue.setWaitingAside();
        try {
            return addToList(addition, limits, check(addition, limits));
        } finally {
            queue.waitAgain(outcomes);
        }
    }

    /**
     * Has the files of the pending additions uploaded even without automatic uploads.
     */
    void requestUpload() {
        for (Addition addition : pending) {
            addition.uploadRequested = true;
        }
    }

    /**
     * Drops the pending additions. The control still says that it is checking;
     * {@link #updateChecking()} changes that.
     *
     * @return {@code true} if there were any
     */
    boolean abandon() {
        if (!isPending()) {
            return false;
        }
        List<Addition> abandoned = List.copyOf(pending);
        pending.clear();
        for (Addition addition : abandoned) {
            addition.abandoned = true;
            if (addition.expansion != null) {
                addition.expansion.cancel();
            }
        }
        return true;
    }

    /** Tells the control whether additions are pending. */
    void updateChecking() {
        upload.setChecking(isPending());
    }

    // ==================== Checking ====================

    private boolean expandsFolders(Addition addition, Limits limits) {
        if (!FileIntake.hasFoldersToExpand(addition.files, limits, upload.getItems().size())) {
            return false;
        }
        addition.expansion = new FolderExpansion(addition.files, limits, result -> expanded(addition, limits, result));
        addition.expansion.start();
        return true;
    }

    // The outcome of an abandoned check can still arrive: cancelling comes too late for
    // one that is done.
    private void expanded(Addition addition, Limits limits, Result result) {
        if (addition.abandoned) {
            return;
        }
        Result current = FileIntake.fitIntoList(result, limits, localFiles(), upload.getItems().size());
        Run.runReporting(() -> addToList(addition, limits, current));
        continueAfter(addition);
    }

    // Each addition stays pending until its files are queued, so that nothing that waits
    // for the additions sees them in the list but not uploading. An exception of an event
    // handler must not keep the other additions waiting for ever.
    private void continueAfter(Addition addition) {
        Addition done = addition;
        while (!done.abandoned) {
            pending.remove();
            if (!isPending()) {
                updateChecking();
                queue.advance();
                return;
            }
            Addition next = pending.element();
            Limits limits = upload.limits();
            if (expandsFolders(next, limits)) {
                return;
            }
            Run.runReporting(() -> addToList(next, limits, check(next, limits)));
            done = next;
        }
    }

    private Result check(Addition addition, Limits limits) {
        return FileIntake.check(addition.files, limits, localFiles(), upload.getItems().size());
    }

    private List<File> localFiles() {
        List<File> files = new ArrayList<>();
        for (RXFileItem item : upload.getItems()) {
            if (item.getFile() != null) {
                files.add(item.getFile());
            }
        }
        return files;
    }

    // ==================== Adding ====================

    // Returns whether at least one file was added.
    private boolean addToList(Addition addition, Limits limits, Result result) {
        // First, because it runs code of the application: if that fails, nothing is half done.
        String message = RejectionTexts.summary(result, limits, upload.getRejectionTextFactory());
        List<RXFileItem> accepted = new ArrayList<>();
        for (FileIntake.Accepted file : result.accepted()) {
            accepted.add(new RXFileItem(file.file(), file.size()));
        }
        if (!accepted.isEmpty()) {
            if (limits.single()) {
                queue.cancelUploads();
                upload.getItems().setAll(accepted);
            } else {
                upload.getItems().addAll(accepted);
            }
        }
        upload.fireEvent(new RXFileUploadEvent(upload, accepted, result.rejected(), message));
        boolean uploads = upload.isAutoUpload() || addition.uploadRequested;
        if (uploads && !addition.abandoned && upload.getUploadHandler() != null) {
            // Only the ones the handlers of the event have left as they were.
            queue.enqueue(accepted.stream().filter(item -> item.getState() == RXFileItem.State.READY).toList());
        }
        return !accepted.isEmpty();
    }
}
