package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Limits;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Result;
import io.github.leewyatt.rxcontrols.utils.RXFormat;

import java.util.List;

/**
 * The translated texts that tell why files were not added.
 */
public final class RejectionTexts {

    private RejectionTexts() {
    }

    /**
     * Returns the text of one reason.
     *
     * @param reason the reason
     * @param limits the limits the files were checked against
     * @return the text
     */
    public static String reason(Reason reason, Limits limits) {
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
     * @param result the outcome of the check
     * @param limits the limits the files were checked against
     * @return the summary, or {@code null} when every file was added
     */
    public static String summary(Result result, Limits limits) {
        List<Rejection> rejected = result.rejected();
        if (rejected.isEmpty()) {
            // Only folders can come without a single file.
            return result.accepted().isEmpty() ? Translations.text("RXFileUploadView.nothingAdded") : null;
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
