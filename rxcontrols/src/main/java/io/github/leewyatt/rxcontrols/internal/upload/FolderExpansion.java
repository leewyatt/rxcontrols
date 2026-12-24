package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Check;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Limits;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Result;
import javafx.concurrent.Service;
import javafx.concurrent.Task;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Checks one addition that contains folders, on a background thread: the files of a
 * folder take its place, with the files of its subfolders, each folder in the order of
 * the names.
 *
 * <p>Hidden files, hidden subfolders, symbolic links and files of a type that is not
 * accepted are passed over without a word: the user chose the folder, not each file in
 * it. A folder the user chose is looked into even if it is hidden or a link.</p>
 */
public final class FolderExpansion extends Service<Result> {

    private static final Comparator<Path> BY_NAME = Comparator.comparing(
            path -> path.getFileName().toString(),
            String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));

    private final List<File> files;
    private final Limits limits;
    private final List<File> existing;
    private final int count;
    private final Consumer<Result> resultHandler;

    /**
     * Creates the check; {@link #start()} starts it.
     *
     * @param files         the files and folders to add
     * @param limits        the limits
     * @param existing      the local files in the list now
     * @param count         the number of files in the list now, with or without a local file
     * @param resultHandler receives the outcome, for {@link FileIntake#recheck}, on the
     *                      JavaFX application thread, also when the check fails; may still
     *                      be called after a cancellation that comes when the check is
     *                      already done
     */
    public FolderExpansion(List<File> files, Limits limits, Collection<File> existing, int count,
                           Consumer<Result> resultHandler) {
        this.files = List.copyOf(files);
        this.limits = limits;
        this.existing = List.copyOf(existing);
        this.count = count;
        this.resultHandler = resultHandler;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Task<Result> createTask() {
        return new Task<>() {
            @Override
            protected Result call() {
                Check check = new Check(limits, existing, count, true);
                for (File file : files) {
                    if (isCancelled()) {
                        break;
                    }
                    if (!file.isDirectory()) {
                        check.add(file);
                    } else if (!addFolder(file.toPath(), check)) {
                        check.cutShort(file);
                    }
                }
                return check.result();
            }

            // Both return false once the list is full and something has been left out.

            private boolean addFolder(Path folder, Check check) {
                if (check.isFull()) {
                    return false;
                }
                List<Path> entries;
                try (Stream<Path> stream = Files.list(folder)) {
                    entries = stream.sorted(BY_NAME).toList();
                } catch (IOException | UncheckedIOException e) {
                    check.reject(folder.toFile(), Reason.UNREADABLE);
                    return true;
                }
                for (Path entry : entries) {
                    if (isCancelled()) {
                        return true;
                    }
                    if (!addEntry(entry, check)) {
                        return false;
                    }
                }
                return true;
            }

            private boolean addEntry(Path entry, Check check) {
                File file = entry.toFile();
                BasicFileAttributes attributes;
                try {
                    if (Files.isHidden(entry)) {
                        return true;
                    }
                    attributes = Files.readAttributes(entry, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                } catch (IOException e) {
                    check.reject(file, Reason.UNREADABLE);
                    return true;
                }
                if (attributes.isDirectory()) {
                    return addFolder(entry, check);
                }
                if (!attributes.isRegularFile() || !limits.acceptsName(file.getName())) {
                    return true;
                }
                Reason reason = FileIntake.contentRefusal(file, attributes.size(), limits);
                if (reason != null) {
                    check.reject(file, reason);
                    return true;
                }
                return check.take(file, attributes.size());
            }
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void succeeded() {
        resultHandler.accept(getValue());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void failed() {
        List<Rejection> rejected = files.stream().map(file -> new Rejection(file, Reason.UNREADABLE)).toList();
        resultHandler.accept(new Result(List.of(), rejected, false));
    }
}
