package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.property.ListProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;

/**
 * Reports multiple messages from one rule so each problem in an attachment list is visible.
 *
 * <p>The form accepts PDF and PNG files up to 10 MB each, with a combined limit of 20 MB.
 * The three sample attachments contain only names and sizes. They illustrate four problems:
 * the TIFF has an unsupported format and is too large, the ZIP has an unsupported format,
 * and the total exceeds 20 MB.</p>
 *
 * <p>{@code errorIf} and {@code rule} each produce at most one message per evaluation.
 * A {@code reportingRule} can call {@code report.error(...)} for every problem it finds.
 * Remove the TIFF and only the ZIP format error remains. Remove the ZIP and the messages
 * clear. Each change reruns the rule and replaces its previous messages.</p>
 */
public class ReportingRuleAttachmentsDemo extends Application {

    private static final int MAX_FILE_MEGABYTES = 10;
    private static final int MAX_TOTAL_MEGABYTES = 20;

    // A sample attachment consists of a name and a size. ListView uses toString() to display each item by default.
    private record Attachment(String name, int megabytes) {

        @Override
        public String toString() {
            return name + "  (" + megabytes + " MB)";
        }
    }

    private static final List<Attachment> SAMPLE_FILES = List.of(
            new Attachment("invoice.pdf", 4),
            new Attachment("site-photo.tiff", 14),
            new Attachment("receipts.zip", 3));

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        // check(ListProperty) returns an RXValueCheck whose rules receive the entire attachment
        // list. Adding or removing a file reruns the rules.
        ListProperty<Attachment> attachments = new SimpleListProperty<>(
                FXCollections.observableArrayList(SAMPLE_FILES));
        ListView<Attachment> fileList = new ListView<>(attachments);
        fileList.setPrefHeight(132.0);
        Label filesMessage = new Label();

        validator = new RXValidator();
        // The first rule rejects an empty list and skips the remaining rules if it fails.
        // The reporting rule receives the attachments and a report. Call report.error(...) once
        // per problem. Only messages submitted to the report are collected. In a reporting rule
        // written as (files, report) -> helper(files), the helper's return value is discarded.
        // Use rule when the helper returns a message.
        RXValueCheck<ObservableList<Attachment>> filesCheck = validator.check(attachments)
                .errorIf(List::isEmpty, "Attach at least one file")
                .reportingRule((files, report) -> {
                    int total = 0;
                    for (Attachment file : files) {
                        total += file.megabytes();
                        if (!file.name().endsWith(".pdf") && !file.name().endsWith(".png")) {
                            report.error(file.name() + " is not a PDF or PNG file");
                        }
                        if (file.megabytes() > MAX_FILE_MEGABYTES) {
                            report.error(file.name() + " is larger than " + MAX_FILE_MEGABYTES + " MB");
                        }
                    }
                    if (total > MAX_TOTAL_MEGABYTES) {
                        report.error("The files add up to " + total + " MB; the limit is "
                                + MAX_TOTAL_MEGABYTES + " MB");
                    }
                });

        // The label below the list displays one message per line. The theme gives ListView no
        // error border, so the red text in the label indicates the errors.
        feedback = new RXValidationFeedback().show(filesCheck, fileList, filesMessage);
        // Reveal the check at startup so users see the messages change as they remove files.
        // Editing the attachment list does not involve a typing pause.
        filesCheck.setRevealed(true);

        Button remove = new Button("Remove selected");
        remove.disableProperty().bind(fileList.getSelectionModel().selectedItemProperty().isNull());
        remove.setOnAction(event -> attachments.remove(fileList.getSelectionModel().getSelectedItem()));
        // Restore the three sample attachments to try the example again.
        Button restore = new Button("Restore the files");
        restore.setOnAction(event -> attachments.setAll(SAMPLE_FILES));

        Label result = new Label();
        Button upload = new Button("Upload");
        upload.setDefaultButton(true);
        upload.setOnAction(event -> {
            if (validator.validate()) {
                int count = attachments.size();
                result.setText("Uploaded " + count + (count == 1 ? " file" : " files") + " (nothing was sent)");
            } else {
                result.setText("");
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Only PDF and PNG files of at most 10 MB, 20 MB in all. Remove site-photo.tiff, "
                + "then receipts.zip, and watch the messages under the list.");
        hint.setWrapText(true);

        VBox page = new VBox(10.0, hint,
                new VBox(4.0, new Label("Attachments"), fileList, filesMessage),
                new HBox(8.0, remove, restore),
                upload, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 440.0, 480.0));
        stage.setTitle("Validation - One rule, several messages");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback to clear the label, then dispose of the validator.
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
