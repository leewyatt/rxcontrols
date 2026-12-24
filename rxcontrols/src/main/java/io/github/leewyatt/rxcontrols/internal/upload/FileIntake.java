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
     */
    public record Limits(int maxFiles, long maxFileSize, List<String> suffixes) {

        /**
         * Creates the limits from the values of the control.
         *
         * @param maxFiles    the most files the list may hold
         * @param maxFileSize the largest size in bytes
         * @param extensions  the accepted extensions as the application wrote
         *                    them: {@code "csv"}, {@code ".csv"} or {@code "*.csv"}
         * @return the limits
         */
        public static Limits of(int maxFiles, long maxFileSize, Collection<String> extensions) {
            List<String> suffixes = new ArrayList<>();
            for (String extension : extensions) {
                String suffix = suffixOf(extension);
                if (!suffixes.contains(suffix)) {
                    suffixes.add(suffix);
                }
            }
            return new Limits(maxFiles, maxFileSize, List.copyOf(suffixes));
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
     */
    public record Result(List<Accepted> accepted, List<Rejection> rejected) {
    }

    /**
     * Returns why files being dragged are certain to be refused as a whole.
     * Looks only at their names and number, not at the disk.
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
            if (limits.acceptsName(file.getName())) {
                return null;
            }
        }
        return Reason.TYPE;
    }

    /**
     * Checks an addition.
     *
     * @param files    the files to add, not empty
     * @param limits   the limits
     * @param existing the local files already in the list
     * @param count    the number of files in the list, with or without a local file
     * @return the outcome
     */
    public static Result check(List<File> files, Limits limits, Collection<File> existing, int count) {
        List<Accepted> accepted = new ArrayList<>();
        List<Rejection> rejected = new ArrayList<>();
        if (limits.single() && files.size() > SINGLE) {
            for (File file : files) {
                rejected.add(new Rejection(file, Reason.COUNT));
            }
            return new Result(accepted, rejected);
        }
        Set<Path> seen = new HashSet<>();
        if (!limits.single()) {
            for (File file : existing) {
                seen.add(pathKey(file));
            }
        }
        for (File file : files) {
            long size = file.length();
            Reason reason = refusal(file, size, limits);
            if (reason == null && !limits.single() && !seen.add(pathKey(file))) {
                reason = Reason.DUPLICATE;
            }
            if (reason == null && limits.full(count + accepted.size())) {
                reason = Reason.COUNT;
            }
            if (reason == null) {
                accepted.add(new Accepted(file, size));
            } else {
                rejected.add(new Rejection(file, reason));
            }
        }
        return new Result(accepted, rejected);
    }

    // The first reason that applies to the file itself, whatever else is in the list.
    private static Reason refusal(File file, long size, Limits limits) {
        if (file.isDirectory()) {
            return Reason.DIRECTORY;
        }
        if (!limits.acceptsName(file.getName())) {
            return Reason.TYPE;
        }
        if (!file.isFile() || !file.canRead()) {
            return Reason.UNREADABLE;
        }
        if (limits.maxFileSize() > 0 && size > limits.maxFileSize()) {
            return Reason.SIZE;
        }
        return null;
    }

    private static Path pathKey(File file) {
        return file.toPath().toAbsolutePath().normalize();
    }
}
