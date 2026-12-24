package io.github.leewyatt.rxcontrols.internal.upload;

import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Reason;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent.Rejection;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.upload.FileIntake.Limits;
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
            case TYPE -> Translations.format("RXFileUpload.reasonType", extensions(limits.suffixes()));
            case SIZE -> Translations.format("RXFileUpload.reasonSize", RXFormat.fileSize(limits.maxFileSize()));
            case COUNT -> Translations.format("RXFileUpload.reasonCount", limits.maxFiles());
            case DUPLICATE -> Translations.text("RXFileUpload.reasonDuplicate");
            case DIRECTORY -> Translations.text("RXFileUpload.reasonDirectory");
            case UNREADABLE -> Translations.text("RXFileUpload.reasonUnreadable");
        };
    }

    /**
     * Returns the summary of the files that were not added: their number, and
     * the reason when it is the same for all of them.
     *
     * @param rejected the files that were not added
     * @param limits   the limits they were checked against
     * @return the summary, or {@code null} when there are none
     */
    public static String summary(List<Rejection> rejected, Limits limits) {
        if (rejected.isEmpty()) {
            return null;
        }
        Reason first = rejected.get(0).reason();
        if (rejected.stream().allMatch(rejection -> rejection.reason() == first)) {
            return Translations.format("RXFileUpload.rejectedBecause", rejected.size(), reason(first, limits));
        }
        return Translations.format("RXFileUpload.rejected", rejected.size());
    }

    private static String extensions(List<String> suffixes) {
        String text = suffixes.get(0);
        for (String suffix : suffixes.subList(1, suffixes.size())) {
            text = Translations.format("RXFileUpload.extensionList", text, suffix);
        }
        return text;
    }
}
