package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 用图标显示服务器检查：用户停止输入后，假服务器去查这个用户名有没有被占用。
 *
 * <p>等待答复时字段上的图标是一个转动的圆弧；答复回来后，名字可用就显示打勾，
 * 被占用就显示错误。打勾只对这个字段打开：名字是否可用，用户不问服务器是不知道的，
 * 所以值得告诉他"可以用"；而普通字段（比如姓名）打勾反倒让人纳闷检查了什么。</p>
 *
 * <p>"异步规则"指答案要等一会儿才有的规则，比如这种要问服务器的检查。</p>
 */
public class AsyncUsernameIconsDemo extends Application {

    private static final Set<String> TAKEN = Set.of("admin", "bob", "root");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXTextField userName = new RXTextField();
        userName.setPromptText("Choose a user name");

        validator = new RXValidator();
        // 先是两条同步规则（马上有结果）。异步规则只在同步规则都通过后才运行，
        // 名字太短或含有不允许的字符时，不会去问服务器。
        RXValueCheck<String> userNameCheck = validator.check(userName.textProperty())
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                .errorIf(text -> !text.strip().matches("[a-z0-9_]*"), "Use lowercase letters, digits and underscores")
                // asyncRule(发请求, 读答复)：
                // - 发请求：拿到当前的名字，返回一个稍后才完成的 CompletableFuture（这里是 isFree）；
                // - 读答复：把答复（名字是否可用）变成消息，通过时返回 null。它在 JavaFX 线程上运行。
                // 名字保持不变 300 毫秒（默认值，可用 asyncDelay 修改）后才发请求；
                // 等待期间名字又变了，旧请求会被取消，它的答复也会被丢掉。
                // 等答复期间，检查项的状态是 PENDING。
                .asyncRule(AsyncUsernameIconsDemo::isFree,
                        free -> free ? null : RXValidationMessage.error("This name is taken"));

        // hintCardVisible(false)：不要提示卡，只用图标。
        // pendingText：等待答复时显示的文字，鼠标停在转动的图标上时，tooltip 里就是这句话。
        // validIconVisible(字段, true)：这个字段的检查全部通过时，显示一个打勾图标。默认对所有字段都是关的。
        // 图标同一时间只显示一种，优先级：错误 > 检查中（转圈）> 警告 > 通过（打勾）。
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .pendingText("Checking whether the name is free...")
                .show(userNameCheck, userName)
                .validIconVisible(userName, true);

        Label result = new Label();
        Button proceed = new Button("Continue");
        proceed.setDefaultButton(true);
        // validatingProperty()：validate(onDone) 正在等答复时为 true，这期间禁用按钮，防止连点。
        proceed.disableProperty().bind(validator.validatingProperty());
        // validate(onDone)：揭示所有检查项，等服务器的答复回来后，把结果交给回调（只交一次）。
        // PASSED 表示全部通过；其他结果（REJECTED 被拒绝、FAILED 没能检查、SUPERSEDED 作废）都不能继续。
        // 如果答复已经回来了，回调会立刻被调用，不会再问一次服务器。
        proceed.setOnAction(event -> validator.validate(outcome -> {
            if (outcome == RXValidationOutcome.PASSED) {
                result.setText(userName.getText().strip() + " is yours (nothing was sent)");
            } else {
                result.setText("");
            }
        }));

        Label hint = new Label("Type a name and pause. The server takes 1.5 seconds: a turning icon shows meanwhile, "
                + "then a check mark, or an error for admin, bob and root. Point at the icon to read it.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, new VBox(4.0, new Label("User name"), userName), proceed, result);
        page.setPadding(new Insets(24.0));

        // 图标画在 RXOverlayPane 上，页面要放在它里面。
        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 280.0));
        stage.setTitle("Validation - Server check with icons");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器。校验器释放时会取消还在等答复的请求。
        feedback.dispose();
        validator.dispose();
    }

    // 假服务器：1.5 秒后在后台线程给出答复，名字不在 TAKEN 里就可用。
    private static CompletableFuture<Boolean> isFree(String name) {
        return CompletableFuture.supplyAsync(() -> !TAKEN.contains(name.strip().toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(1500, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
