package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPasswordField;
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

/**
 * 只用提示卡：修改密码表单，错误写在一张跟随键盘焦点的卡片里，不显示图标。
 *
 * <p>提示卡同一时间只有一张，出现在当前获得焦点的字段下方，说明这个字段哪里不对；
 * 焦点移到别的字段，卡片跟着移过去。</p>
 *
 * <p>另一个要点是 {@code dependsOn}：新密码不能和当前密码相同，确认密码必须和新密码一致。
 * 这两条规则除了自己的值，还要读另一个字段。用 {@code dependsOn} 声明后，
 * 另一个字段变了，规则也会重新运行。</p>
 */
public class HintCardChangePasswordDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXPasswordField current = new RXPasswordField();
        RXPasswordField newPassword = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();

        validator = new RXValidator();
        RXValueCheck<String> currentCheck = validator.check(current.textProperty())
                .errorIf(String::isEmpty, "Enter your current password");
        // 检查项只监听 check(...) 里给的那个值。第二条规则还读了 current 的文字，
        // 如果不写 dependsOn，用户回头修改当前密码时，这条规则不会重新运行，结果就过时了。
        // dependsOn(另一个输入)：把它也加进这个检查项要监听的输入，它一变，所有规则重新运行。
        RXValueCheck<String> newCheck = validator.check(newPassword.textProperty())
                .dependsOn(current.textProperty())
                .errorIf(text -> text.length() < 8, "Use at least 8 characters")
                .errorIf(text -> text.equals(current.getText()), "Use a password other than the current one");
        // 同理：用户先填好确认密码、再回去改新密码时，确认密码也会重新比较。
        RXValueCheck<String> confirmCheck = validator.check(confirm.textProperty())
                .dependsOn(newPassword.textProperty())
                .errorIf(text -> !text.equals(newPassword.getText()), "The passwords do not match");

        // 提示卡默认就是打开的，这里只关掉图标（iconVisible(false)），所以消息只出现在提示卡里。
        // show(检查项, 字段) 没传 Label 时，消息就交给提示卡和图标显示。
        // 提示卡需要页面外面有一个 RXOverlayPane，卡片画在它上面（见下方 setScene）。
        feedback = new RXValidationFeedback()
                .iconVisible(false)
                .show(currentCheck, current)
                .show(newCheck, newPassword)
                .show(confirmCheck, confirm);

        Label result = new Label();
        Button change = new Button("Change password");
        change.setDefaultButton(true);
        change.setOnAction(event -> {
            // validate()：揭示所有检查项，返回整张表单现在是否通过。
            if (validator.validate()) {
                result.setText("Password changed (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段，提示卡也就出现在它下方。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Type in a field and pause, or press Change password with empty fields. "
                + "The card stands under the focused field; move with Tab to read the next one.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint,
                new VBox(4.0, new Label("Current password"), current),
                new VBox(4.0, new Label("New password"), newPassword),
                new VBox(4.0, new Label("Confirm the new password"), confirm),
                change, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 440.0));
        stage.setTitle("Validation - Hint card only");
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
