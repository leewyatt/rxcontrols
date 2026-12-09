package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.property.ListProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Rules that report any number of messages, on an attachment field that
 * accepts PDF and PNG files of at most 10 MB each and 20 MB together.
 */
class RXValidatorReportingRuleTest {

    private record Attachment(String name, int megabytes) {
    }

    private static final int MAX_FILE_MEGABYTES = 10;
    private static final int MAX_TOTAL_MEGABYTES = 20;

    private static final Attachment INVOICE = new Attachment("invoice.pdf", 4);
    private static final Attachment PHOTO = new Attachment("site-photo.tiff", 14);
    private static final Attachment RECEIPTS = new Attachment("receipts.zip", 3);

    private static final String PHOTO_TYPE = "site-photo.tiff is not a PDF or PNG file";
    private static final String PHOTO_SIZE = "site-photo.tiff is larger than 10 MB";
    private static final String RECEIPTS_TYPE = "receipts.zip is not a PDF or PNG file";
    private static final String TOTAL = "The files add up to more than 20 MB";

    // The rule of the attachment field, as an application writes it.
    private static void checkFiles(List<Attachment> files, RXCheck.Report report) {
        int total = 0;
        for (Attachment file : files) {
            total += file.megabytes();
            if (!file.name().endsWith(".pdf") && !file.name().endsWith(".png")) {
                report.error(file.name() + " is not a PDF or PNG file");
            }
            if (file.megabytes() > MAX_FILE_MEGABYTES) {
                report.error(file.name() + " is larger than 10 MB");
            }
        }
        if (total > MAX_TOTAL_MEGABYTES) {
            report.error(TOTAL);
        }
    }

    private static ListProperty<Attachment> attachments(Attachment... files) {
        return new SimpleListProperty<>(FXCollections.observableArrayList(files));
    }

    private static List<String> texts(List<RXValidationMessage> messages) {
        return messages.stream().map(RXValidationMessage::text).toList();
    }

    private static List<RXValidationMessage.Severity> severities(List<RXValidationMessage> messages) {
        return messages.stream().map(RXValidationMessage::severity).toList();
    }

    @Test
    void aRuleReportsEveryProblemOfTheFilesInOrder() {
        RXValueCheck<ObservableList<Attachment>> check = new RXValidator()
                .check(attachments(INVOICE, PHOTO, RECEIPTS))
                .reportingRule(RXValidatorReportingRuleTest::checkFiles);

        assertEquals(List.of(PHOTO_TYPE, PHOTO_SIZE, RECEIPTS_TYPE, TOTAL), texts(check.getMessages()));
        assertEquals(RXValidationStatus.INVALID, check.getStatus());
    }

    @Test
    void fixingTheFilesLeavesOnlyTheProblemsThatRemain() {
        ListProperty<Attachment> attachments = attachments(INVOICE, PHOTO, RECEIPTS);
        RXValueCheck<ObservableList<Attachment>> check = new RXValidator().check(attachments)
                .reportingRule(RXValidatorReportingRuleTest::checkFiles);
        assertEquals(4, check.getMessages().size());
        // Each notification carries the whole result of one run, and the status agrees with it.
        List<String> seen = new ArrayList<>();
        check.messagesProperty().addListener((observable, before, now) ->
                seen.add(texts(now) + " " + check.getStatus()));

        attachments.remove(PHOTO);
        assertEquals(List.of(RECEIPTS_TYPE), texts(check.getMessages()));
        attachments.remove(RECEIPTS);
        assertEquals(List.of(), check.getMessages());

        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertEquals(List.of("[" + RECEIPTS_TYPE + "] INVALID", "[] VALID"), seen);
    }

    @Test
    void aRuleOverSeveralInputsReadsThemItselfAndKeepsTheChainOfAValueCheck() {
        RXValidator group = new RXValidator();
        ObservableList<Attachment> files = FXCollections.observableArrayList(INVOICE, PHOTO);
        RXCheck overList = group.check(files).reportingRule(report -> checkFiles(files, report));
        assertEquals(List.of(PHOTO_TYPE, PHOTO_SIZE), texts(overList.getMessages()));
        files.remove(PHOTO);
        assertEquals(RXValidationStatus.VALID, overList.getStatus());

        // Compiles only while reportingRule(Consumer) returns the value check:
        // the next condition receives the value.
        StringProperty name = new SimpleStringProperty("");
        RXValueCheck<String> chained = group.check(name)
                .reportingRule(report -> report.warning("Check the spelling"))
                .errorIf(String::isEmpty, "Enter a name");
        assertEquals(List.of("Check the spelling", "Enter a name"), texts(chained.getMessages()));
    }

    @Test
    void aRuleCanBeTestedOnItsOwnWithAListAsItsReport() {
        List<RXValidationMessage> messages = new ArrayList<>();

        checkFiles(List.of(INVOICE, RECEIPTS), messages::add);

        assertEquals(List.of(RXValidationMessage.error(RECEIPTS_TYPE)), messages);
    }

    @Test
    void aReportedErrorStopsTheRulesAfterItUnlessAllAreReported() {
        RXValidator group = new RXValidator();
        StringProperty password = new SimpleStringProperty("abc");
        BiConsumer<String, RXCheck.Report> checklist = (text, report) -> {
            report.warning("Short");
            report.error("Add a digit");
            report.error("Add a symbol");
        };

        RXValueCheck<String> stopping = group.check(password)
                .reportingRule(checklist)
                .errorIf(text -> true, "Later");
        assertEquals(List.of("Short", "Add a digit", "Add a symbol"), texts(stopping.getMessages()));
        assertEquals(List.of(RXValidationMessage.Severity.WARNING, RXValidationMessage.Severity.ERROR,
                RXValidationMessage.Severity.ERROR), severities(stopping.getMessages()));

        RXValueCheck<String> all = group.check(password)
                .reportAll()
                .reportingRule(checklist)
                .errorIf(text -> true, "Later");
        assertEquals(List.of("Short", "Add a digit", "Add a symbol", "Later"), texts(all.getMessages()));

        RXValueCheck<String> warned = group.check(password)
                .reportingRule((text, report) -> report.warning("Short"))
                .errorIf(text -> true, "Later");
        assertEquals(List.of("Short", "Later"), texts(warned.getMessages()));
    }

    @Test
    void aRuleThatThrowsLosesWhatItReported() {
        StringProperty number = new SimpleStringProperty("x");
        BiConsumer<String, RXCheck.Report> parsing = (text, report) -> {
            report.error("Reported before the failure");
            Integer.parseInt(text);
        };

        RXValueCheck<String> alone = new RXValidator().check(number).reportingRule(parsing);
        assertEquals(RXValidationStatus.FAILED, alone.getStatus());
        assertInstanceOf(NumberFormatException.class, alone.getFailure());
        assertEquals(List.of(), alone.getMessages());

        // An error found by an earlier rule keeps the check invalid.
        RXValueCheck<String> afterAnError = new RXValidator().check(number)
                .reportAll()
                .errorIf(text -> text.equals("x"), "Not x")
                .reportingRule(parsing);
        assertEquals(RXValidationStatus.INVALID, afterAnError.getStatus());
        assertNull(afterAnError.getFailure());
        assertEquals(List.of("Not x"), texts(afterAnError.getMessages()));
    }

    @Test
    void theReportOfACheckTakesMessagesOnlyWhileItsRuleRuns() {
        StringProperty text = new SimpleStringProperty("");
        AtomicReference<RXCheck.Report> kept = new AtomicReference<>();
        RXValueCheck<String> check = new RXValidator().check(text)
                .reportingRule((value, report) -> kept.set(report));
        assertEquals(RXValidationStatus.VALID, check.getStatus());

        assertThrows(IllegalStateException.class, () -> kept.get().error("Late"));
        assertEquals(List.of(), check.getMessages());
        assertEquals(RXValidationStatus.VALID, check.getStatus());

        // The report of an earlier rule is closed while the next rule runs.
        check.reportingRule((value, report) -> kept.get().error("Borrowed"));
        assertEquals(RXValidationStatus.FAILED, check.getStatus());
        assertInstanceOf(IllegalStateException.class, check.getFailure());
        assertEquals(List.of(), check.getMessages());
    }

    @Test
    void aRuleAndWhatItReportsCannotBeNull() {
        RXValidator group = new RXValidator();
        StringProperty text = new SimpleStringProperty("");
        RXValueCheck<String> check = group.check(text);
        RXCheck overInputs = group.check(text);

        assertThrows(NullPointerException.class, () -> check.reportingRule((Consumer<RXCheck.Report>) null));
        assertThrows(NullPointerException.class,
                () -> check.reportingRule((BiConsumer<String, RXCheck.Report>) null));
        assertThrows(NullPointerException.class, () -> overInputs.reportingRule(null));
        assertEquals(RXValidationStatus.VALID, check.getStatus());
        assertEquals(RXValidationStatus.VALID, overInputs.getStatus());

        // Inside a rule, a null is a failure of the rule, as any exception it throws.
        RXValueCheck<String> addsNull = group.check(text).reportingRule((value, report) -> report.add(null));
        assertEquals(RXValidationStatus.FAILED, addsNull.getStatus());
        assertInstanceOf(NullPointerException.class, addsNull.getFailure());
        RXValueCheck<String> errorWithoutText = group.check(text)
                .reportingRule((value, report) -> report.error(null));
        assertEquals(RXValidationStatus.FAILED, errorWithoutText.getStatus());
        assertInstanceOf(NullPointerException.class, errorWithoutText.getFailure());
    }
}
