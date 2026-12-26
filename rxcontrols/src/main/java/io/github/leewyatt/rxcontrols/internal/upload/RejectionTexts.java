package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.RXFileUploadView.RejectionContext;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Limits;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Result;
import io.github.leewyatt.rxcontrols.utils.RXFormat;

import java.io.File;
import java.util.List;
import java.util.function.Function;

/**
 * The texts that tell why files are not added: those of the application, or else
 * translated ones.
 */
public final class RejectionTexts {

    private RejectionTexts() {
    }

    /**
     * Returns the text for files that are being dragged and are certain to be refused.
     *
     * @param files   the files being dragged
     * @param reason  the reason that applies to all of them
     * @param limits  the limits the files were checked against
     * @param factory makes the text for the application, or {@code null}
     * @return the text, empty if the application wants none
     */
    public static String refusal(List<File> files, Reason reason, Limits limits,
                                 Function<RejectionContext, String> factory) {
        if (factory != null) {
            List<Rejection> rejected = files.stream().map(file -> new Rejection(file, reason)).toList();
            String text = factory.apply(new RejectionContext(rejected, true));
            if (text != null) {
                return text;
            }
        }
        return reason(reason, limits);
    }

    private static String reason(Reason reason, Limits limits) {
        return switch (reason) {
            case TYPE -> Translations.format("RXFileUploadView.reasonType", extensions(limits.suffixes()));
            case SIZE -> Translations.format("RXFileUploadView.reasonSize", RXFormat.fileSize(limits.maxFileSize()));
            case COUNT -> Translations.format("RXFileUploadView.reasonCount", limits.maxFiles());
            case DUPLICATE -> Translations.text("RXFileUploadView.reasonDuplicate");
            case DIRECTORY -> Translations.text("RXFileUploadView.reasonDirectory");
            case UNREADABLE -> Translations.text("RXFileUploadView.reasonUnreadable");
        };
    }

    /**
     * Returns the summary of an addition: the number of the files that were not
     * added, and the reason when it is the same for all of them.
     *
     * @param result  the outcome of the check
     * @param limits  the limits the files were checked against
     * @param factory makes the text for the application, or {@code null}
     * @return the summary, empty if the application wants none, or {@code null} when
     *         every file was added
     */
    public static String summary(Result result, Limits limits, Function<RejectionContext, String> factory) {
        List<Rejection> rejected = result.rejected();
        if (rejected.isEmpty() && !result.accepted().isEmpty()) {
            return null;
        }
        if (factory != null) {
            String text = factory.apply(new RejectionContext(rejected, false));
            if (text != null) {
                return text;
            }
        }
        if (rejected.isEmpty()) {
            // Only folders can come without a single file.
            return Translations.text("RXFileUploadView.nothingAdded");
        }
        if (!result.cutShort().isEmpty()) {
            // Nobody has counted the files that are left in the folder.
            return reason(Reason.COUNT, limits);
        }
        Reason first = rejected.get(0).reason();
        if (rejected.stream().allMatch(rejection -> rejection.reason() == first)) {
            return Translations.format("RXFileUploadView.rejectedBecause", rejected.size(), reason(first, limits));
        }
        return Translations.format("RXFileUploadView.rejected", rejected.size());
    }

    private static String extensions(List<String> suffixes) {
        String text = suffixes.get(0);
        for (String suffix : suffixes.subList(1, suffixes.size())) {
            text = Translations.format("RXFileUploadView.extensionList", text, suffix);
        }
        return text;
    }
}
