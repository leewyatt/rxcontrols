package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.regex.Pattern;

/**
 * Material 风格的输入框，消息写在输入框下方（Material 设计放辅助文字的位置）：
 * 一个带浮动标签的联系表单。
 *
 * <p>Material 输入框自己没有显示错误文字的地方。反馈给它加上标记后，
 * 它的边框和浮动标签会变红；消息则用 {@code show(检查项, 字段, Label)} 写进下方的 Label。</p>
 *
 * <p>要点：校验的写法和普通输入框完全一样。校验器只看 {@code textProperty()} 这个值，
 * 不关心它属于哪种控件。</p>
 */
public class MaterialContactDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXMaterialTextField name = new RXMaterialTextField();
        name.setLabelText("Name");
        RXMaterialTextField email = new RXMaterialTextField();
        email.setLabelText("Email");
        RXMaterialTextField subject = new RXMaterialTextField();
        subject.setLabelText("Subject");
        // 每个输入框下方一个空的 Label，消息由反馈写进去。
        Label nameMessage = new Label();
        Label emailMessage = new Label();
        Label subjectMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter your name");
        // 先判必填，再判格式；遇到第一个错误就停，空着时只提示 "Enter your email address"。
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .rule(text -> !text.isBlank(), "Enter your email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");
        RXValueCheck<String> subjectCheck = validator.check(subject.textProperty())
                .rule(text -> text.strip().length() >= 5, "Say in a few words what it is about");

        // show(检查项, 字段, Label)：字段得到标记（边框和浮动标签变红），消息写进 Label。
        // 传了 Label 的字段不使用提示卡，也没有图标。
        feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameMessage)
                .show(emailCheck, email, emailMessage)
                .show(subjectCheck, subject, subjectMessage);

        Label result = new Label();
        Button send = new Button("Send");
        send.setDefaultButton(true);
        send.setOnAction(event -> {
            // validate()：揭示所有检查项，返回是否通过。
            if (validator.validate()) {
                result.setText("Message sent (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的输入框。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Send with empty fields, or type in a field and pause.");
        hint.setWrapText(true);

        VBox page = new VBox(8.0, hint,
                new VBox(2.0, name, nameMessage),
                new VBox(2.0, email, emailMessage),
                new VBox(2.0, subject, subjectMessage),
                send, result);
        page.setPadding(new Insets(24.0));

        // Label 的文字颜色由主题按标记决定，Label 要在本库的容器里才会上色，这里是 RXOverlayPane。
        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 420.0));
        stage.setTitle("Validation - Material fields");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器：它们都在监听字段和输入。
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
