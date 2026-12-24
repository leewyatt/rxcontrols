package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Decides which files a file upload control takes: the check of an addition,
 * and what can be told about files that are still being dragged.
 */
public final class FileIntake {

    private static final int SINGLE = 1;

    private FileIntake() {
    }

    /**
     * The limits an addition is checked against.
     *
     * @param maxFiles    the most files the list may hold; 0 or negative for no limit
     * @param maxFileSize the largest size in bytes; 0 or negative for no limit
     * @param suffixes    the accepted endings of a file name, in lower case with
     *                    the leading dot; empty for any name
     * @param folders     whether the files of a folder are taken in its place
     */
    public record Limits(int maxFiles, long maxFileSize, List<String> suffixes, boolean folders) {

        /**
         * Creates the limits from the values of the control.
         *
         * @param maxFiles    the most files the list may hold
         * @param maxFileSize the largest size in bytes
         * @param extensions  the accepted extensions as the application wrote
         *                    them: {@code "csv"}, {@code ".csv"} or {@code "*.csv"}
         * @param folders     whether folders may be dropped; has no effect in
         *                    single-file mode
         * @return the limits
         */
        public static Limits of(int maxFiles, long maxFileSize, Collection<String> extensions, boolean folders) {
            List<String> suffixes = new ArrayList<>();
            for (String extension : extensions) {
                String suffix = suffixOf(extension);
                if (!suffixes.contains(suffix)) {
                    suffixes.add(suffix);
                }
            }
            return new Limits(maxFiles, maxFileSize, List.copyOf(suffixes), folders && maxFiles != SINGLE);
        }

        /**
         * Returns whether the list holds one file, which a new one replaces.
         *
         * @return {@code true} in single-file mode
         */
        public boolean single() {
            return maxFiles == SINGLE;
        }

        /**
         * Returns whether a list of this many files takes no more. Never the
         * case in single-file mode, where a new file replaces the old one.
         *
         * @param count the number of files in the list
         * @return {@code true} if the list is full
         */
        public boolean full(int count) {
            return maxFiles > SINGLE && count >= maxFiles;
        }

        /**
         * Returns whether a file name has an accepted extension.
         *
         * @param name the file name
         * @return {@code true} if it is accepted
         */
        public boolean acceptsName(String name) {
            if (suffixes.isEmpty()) {
                return true;
            }
            String lowerCase = name.toLowerCase(Locale.ROOT);
            return suffixes.stream().anyMatch(lowerCase::endsWith);
        }

        /**
         * Returns the accepted extensions as the patterns of a file dialog,
         * each in lower and in upper case: some platforms compare the case.
         *
         * @return the patterns, empty when any name is accepted
         */
        public List<String> dialogPatterns() {
            List<String> patterns = new ArrayList<>();
            for (String suffix : suffixes) {
                patterns.add("*" + suffix);
                String upperCase = suffix.toUpperCase(Locale.ROOT);
                if (!upperCase.equals(suffix)) {
                    patterns.add("*" + upperCase);
                }
            }
            return patterns;
        }

        private static String suffixOf(String extension) {
            String suffix = extension.trim().toLowerCase(Locale.ROOT);
            if (suffix.startsWith("*")) {
                suffix = suffix.substring(1);
            }
            return suffix.startsWith(".") ? suffix : "." + suffix;
        }
    }

    /**
     * A file that passed the check.
     *
     * @param file the file
     * @param size its size in bytes
     */
    public record Accepted(File file, long size) {
    }

    /**
     * The outcome of the check, each list in the order of the files.
     *
     * @param accepted the files to add
     * @param rejected the files not to add
     * @param cutShort whether a folder was left out in whole or in part because the list
     *                 is full; the folder then stands among the rejected files for all that
     *                 is left in it
     */
    public record Result(List<Accepted> accepted, List<Rejection> rejected, boolean cutShort) {
    }

    /**
     * Applies the rules that depend on the other files, one file after the other.
     */
    static final class Check {

        private final Limits limits;
        private final int count;
        private final boolean provisional;
        private final Set<Path> listed = new HashSet<>();
        private final Set<Path> added = new HashSet<>();
        private final List<Accepted> accepted = new ArrayList<>();
        private final List<Rejection> rejected = new ArrayList<>();
        private boolean cutShort;

        /**
         * Creates a check.
         *
         * @param provisional whether {@link FileIntake#recheck} follows. A file that is in
         *                    the list then passes without taking room: by the time of the
         *                    second check it may have left the list
         */
        Check(Limits limits, Collection<File> existing, int count, boolean provisional) {
            this.limits = limits;
            this.count = count;
            this.provisional = provisional;
            if (!limits.single()) {
                for (File file : existing) {
                    listed.add(pathKey(file));
                }
            }
        }

        boolean isFull() {
            return limits.full(count + added.size());
        }

        /** Takes a file the user or the application chose, or records why not. */
        void add(File file) {
            if (limits.folders() && file.isDirectory()) {
                cutShort(file);
                return;
            }
            long size = file.length();
            Reason reason = refusal(file, size, limits);
            if (reason != null) {
                reject(file, reason);
            } else if (!take(file, size)) {
                reject(file, Reason.COUNT);
            }
        }

        /**
         * Takes a file that is fine by itself, unless it is a duplicate, which is
         * recorded. Returns {@code false} if there is no room for it.
         */
        boolean take(File file, long size) {
            Path key = pathKey(file);
            boolean inList = listed.contains(key);
            if (inList && provisional) {
                accepted.add(new Accepted(file, size));
                return true;
            }
            if (inList || added.contains(key)) {
                reject(file, Reason.DUPLICATE);
                return true;
            }
            if (isFull()) {
                return false;
            }
            added.add(key);
            accepted.add(new Accepted(file, size));
            return true;
        }

        void reject(File file, Reason reason) {
            rejected.add(new Rejection(file, reason));
        }

        /** Records that a folder, or the rest of it, was left out because the list is full. */
        void cutShort(File folder) {
            reject(folder, Reason.COUNT);
            cutShort = true;
        }

        Result result() {
            return new Result(accepted, rejected, cutShort);
        }
    }

    /**
     * Returns why files being dragged are certain to be refused as a whole.
     * Looks only at their names and number, not at the disk: where folders are
     * taken, any name can be the one of a folder.
     *
     * @param files  the files being dragged, not empty
     * @param limits the limits
     * @param count  the number of files in the list
     * @return the reason, or {@code null} when some of them may be added
     */
    public static Reason certainRefusal(List<File> files, Limits limits, int count) {
        if (limits.full(count) || (limits.single() && files.size() > SINGLE)) {
            return Reason.COUNT;
        }
        for (File file : files) {
            if (limits.folders() || limits.acceptsName(file.getName())) {
                return null;
            }
        }
        return Reason.TYPE;
    }

    /**
     * Returns whether the check of an addition has to look into folders, which may
     * take long; see {@link FolderExpansion}. There is no need to while the list is
     * full.
     *
     * @param files  the files to add
     * @param limits the limits
     * @param count  the number of files in the list
     * @return {@code true} if there are folders to look into
     */
    public static boolean hasFoldersToExpand(List<File> files, Limits limits, int count) {
        return limits.folders() && !limits.full(count) && files.stream().anyMatch(File::isDirectory);
    }

    /**
     * Checks an addition without looking into folders. A folder is refused as such, or,
     * where folders are taken, because the list is full.
     *
     * @param files    the files to add, not empty
     * @param limits   the limits
     * @param existing the local files already in the list
     * @param count    the number of files in the list, with or without a local file
     * @return the outcome
     */
    public static Result check(List<File> files, Limits limits, Collection<File> existing, int count) {
        Check check = new Check(limits, existing, count, false);
        boolean tooMany = limits.single() && files.size() > SINGLE;
        for (File file : files) {
            if (tooMany) {
                check.reject(file, Reason.COUNT);
            } else {
                check.add(file);
            }
        }
        return check.result();
    }

    /**
     * Brings the outcome of a provisional check up to date with a list that may have
     * changed since. Does not look at the disk again.
     *
     * @param result   the outcome of the provisional check
     * @param limits   the limits it was checked against
     * @param existing the local files in the list now
     * @param count    the number of files in the list now, with or without a local file
     * @return the outcome for the list as it is now
     */
    public static Result recheck(Result result, Limits limits, Collection<File> existing, int count) {
        Check check = new Check(limits, existing, count, false);
        check.rejected.addAll(result.rejected());
        check.cutShort = result.cutShort();
        for (Accepted file : result.accepted()) {
            if (!check.take(file.file(), file.size())) {
                check.reject(file.file(), Reason.COUNT);
            }
        }
        return check.result();
    }

    // The first reason that applies to the file itself, whatever else is in the list.
    private static Reason refusal(File file, long size, Limits limits) {
        if (file.isDirectory()) {
            return Reason.DIRECTORY;
        }
        if (!limits.acceptsName(file.getName())) {
            return Reason.TYPE;
        }
        return file.isFile() ? contentRefusal(file, size, limits) : Reason.UNREADABLE;
    }

    /** The first reason that applies to a file that exists and has an accepted name. */
    static Reason contentRefusal(File file, long size, Limits limits) {
        if (!file.canRead()) {
            return Reason.UNREADABLE;
        }
        return limits.maxFileSize() > 0 && size > limits.maxFileSize() ? Reason.SIZE : null;
    }

    private static Path pathKey(File file) {
        return file.toPath().toAbsolutePath().normalize();
    }
}
