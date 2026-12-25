package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Accepted;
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
import java.util.Comparator;
import java.util.List;
import java.util.Set;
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
 *
 * <p>The list can change while this runs, so its files play no part here. The outcome has
 * up to {@code maxFiles} different files; {@link FileIntake#fitIntoList} takes the ones
 * there is room for.</p>
 */
public final class FolderExpansion extends Service<Result> {

    private static final Comparator<Path> BY_NAME = Comparator.comparing(
            path -> path.getFileName().toString(),
            String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));

    private final List<File> files;
    private final Limits limits;
    private final Consumer<Result> resultHandler;

    /**
     * Creates the check; {@link #start()} starts it.
     *
     * @param files         the files and folders to add
     * @param limits        the limits
     * @param resultHandler receives the outcome on the JavaFX application thread, also when
     *                      the check fails; may still be called after a cancellation that
     *                      comes when the check is already done
     */
    public FolderExpansion(List<File> files, Limits limits, Consumer<Result> resultHandler) {
        this.files = List.copyOf(files);
        this.limits = limits;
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
                Check check = new Check(limits, List.of(), 0);
                for (File file : files) {
                    if (isCancelled()) {
                        break;
                    }
                    if (!file.isDirectory()) {
                        check.add(file);
                    } else if (!addFolder(file.toPath(), file, check)) {
                        check.cutShort(file);
                    }
                }
                return check.result();
            }

            // Both return false once there is enough and something has been left out.

            private boolean addFolder(Path folder, File chosen, Check check) {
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
                    if (!addEntry(entry, chosen, check)) {
                        return false;
                    }
                }
                return true;
            }

            private boolean addEntry(Path entry, File chosen, Check check) {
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
                    return addFolder(entry, chosen, check);
                }
                if (!attributes.isRegularFile() || !limits.acceptsName(file.getName())) {
                    return true;
                }
                Reason reason = FileIntake.contentRefusal(file, attributes.size(), limits);
                if (reason != null) {
                    check.reject(file, reason);
                    return true;
                }
                return check.take(new Accepted(file, attributes.size(), chosen));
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
        resultHandler.accept(new Result(List.of(), rejected, Set.of()));
    }
}
