package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * 只用标记（红框）：登录表单，字段空着被离开时变红。
 *
 * <p>没有提示卡，也没有图标：登录框哪里不对一眼就能看出来，不需要文字解释。
 * 登录按钮在两个字段都填好之前一直是禁用的，靠的是把按钮绑定到校验器的状态上。</p>
 *
 * <p>这是代码最少的一个 Demo，适合第一个看：一个校验器、两个检查项、一个反馈、一行绑定。</p>
 */
public class MarksOnlyLoginDemo extends Application {

    // 校验器和反馈存成字段，窗口关闭时在 stop() 里释放。
    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField user = new TextField();
        user.setPromptText("User name or email");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");

        // 第 1 步：建校验器，为每个要检查的值建一个检查项，加上规则。
        // check(值) 返回 RXValueCheck，规则拿到的参数就是这个值（这里是输入框的文字）。
        // errorIf(条件, "文字")：条件为 true（值有问题）时报一条错误。
        // String::isBlank 是 text -> text.isBlank() 的简写：空着或只有空格时报错。
        validator = new RXValidator();
        RXValueCheck<String> userCheck = validator.check(user.textProperty())
                .errorIf(String::isBlank, "Enter your user name or email");
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .errorIf(String::isEmpty, "Enter your password");

        // 第 2 步：用反馈把检查项挂到字段上。
        // hintCardVisible(false)：不显示提示卡；iconVisible(false)：不显示字段图标。
        // 两样都关掉后，字段只剩标记：出错时红框。错误消息仍然存在，只是不写到界面上。
        // 字段什么时候变红：用户在字段里停止输入一秒，或者焦点离开这个字段之后（称为"揭示"）。
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconVisible(false)
                .show(userCheck, user)
                .show(passwordCheck, password);

        Label result = new Label();
        Button signIn = new Button("Sign in");
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        // 第 3 步：按钮绑定校验器的状态。statusProperty() 汇总所有检查项，
        // 全部通过时是 VALID。它不管字段有没有揭示，一直反映当前的输入：
        // 所以窗口一打开按钮就是禁用的，而字段并不会变红。
        // 按钮只有在状态为 VALID 时可用，所以这里不需要再调用 validate()。
        signIn.disableProperty().bind(validator.statusProperty().isNotEqualTo(RXValidationStatus.VALID));
        signIn.setOnAction(event -> result.setText("Signed in as " + user.getText().strip() + " (nothing was sent)"));

        Label hint = new Label("Click into a field, then into the other one: the empty field you left turns red. "
                + "Sign in is enabled once both fields are filled in.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, user, password, signIn, result);
        page.setPadding(new Insets(24.0));

        // 页面放在 RXOverlayPane 里：TextField、PasswordField 这类 JavaFX 原生控件的红框样式来自本库的样式表，
        // 只有放在本库的容器里才会生效。
        stage.setScene(new Scene(new RXOverlayPane(page), 360.0, 300.0));
        stage.setTitle("Validation - Marks only");
        stage.show();
    }

    @Override
    public void stop() {
        // 表单不用了就释放：反馈撤掉红框并停止监听字段，校验器停止监听输入。
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
