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
 * 一条规则报告多条消息：附件列表里每个有问题的文件都单独报一条。
 *
 * <p>表单只收 PDF 和 PNG，单个文件最多 10 MB，全部加起来最多 20 MB。
 * 一开始放了三个模拟附件（不读真实文件，只有名字和大小），一共有四个问题：
 * TIFF 格式不对、TIFF 太大、ZIP 格式不对、总量超过 20 MB。</p>
 *
 * <p>{@code errorIf} 和 {@code rule} 每次只能给出一条消息；这里用 {@code reportingRule}，
 * 规则在循环里每发现一个问题就 {@code report.error(...)} 一次，四条消息一起显示。
 * 移除 TIFF 后只剩 ZIP 的格式错误，再移除 ZIP 后消息全部消失：
 * 每次附件变化，规则都重新运行，旧消息不会留下。</p>
 */
public class ReportingRuleAttachmentsDemo extends Application {

    private static final int MAX_FILE_MEGABYTES = 10;
    private static final int MAX_TOTAL_MEGABYTES = 20;

    // 模拟的附件：名字和大小。ListView 默认用 toString() 显示每一项。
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
        // 附件放在 ListProperty 里：check(ListProperty) 得到 RXValueCheck，
        // 规则会收到整个列表。列表里增删文件，规则都会重新运行。
        ListProperty<Attachment> attachments = new SimpleListProperty<>(
                FXCollections.observableArrayList(SAMPLE_FILES));
        ListView<Attachment> fileList = new ListView<>(attachments);
        fileList.setPrefHeight(132.0);
        Label filesMessage = new Label();

        validator = new RXValidator();
        // 第一条：一个文件都没有时报错。它不通过时后面的规则不运行。
        // 第二条用 reportingRule((值, report) -> {...})：规则收到附件列表和一个 report，
        // 每发现一个问题就调用一次 report.error(...)，报几次就有几条消息。
        // 注意：只有交给 report 的消息才算数。写成 (files, report) -> helper(files) 时，
        // helper 返回的消息会被丢掉；辅助方法返回一条消息时，用 rule。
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

        // 消息写进列表下方的 Label，一条消息一行，四条就是四行。
        // 主题没有给 ListView 画红框，错误只体现在 Label 的红色文字上。
        feedback = new RXValidationFeedback().show(filesCheck, fileList, filesMessage);
        // 附件不是打字输入的，没有"停止输入"的时刻。这里一开始就揭示，
        // 每次移除文件都能马上看到消息的变化。
        filesCheck.setRevealed(true);

        Button remove = new Button("Remove selected");
        remove.disableProperty().bind(fileList.getSelectionModel().selectedItemProperty().isNull());
        remove.setOnAction(event -> attachments.remove(fileList.getSelectionModel().getSelectedItem()));
        // 重新放回三个附件，方便再试一次。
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
        // 释放反馈（清空 Label）和校验器。
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
