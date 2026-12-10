package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.application.Platform;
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
import java.util.regex.Pattern;

/**
 * 保存时服务器拒绝某个值：个人资料表单本身的规则都通过了，
 * 但假服务器在保存时发现这个邮箱已被另一个账号使用，拒绝保存。
 *
 * <p>这种错误只有服务器知道，前端的规则查不出来。{@code reject(...)} 把服务器的拒绝挂到邮箱的检查项上，
 * 显示起来和其他错误一模一样（红框、提示卡、图标），直到用户修改邮箱为止。</p>
 *
 * <p>显示方式用的是默认配置（提示卡 + 图标），没有做任何设置。</p>
 */
public class ServerRejectProfileDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Set<String> REGISTERED = Set.of("ann@company.com", "ben@company.com");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXTextField displayName = new RXTextField("Ann");
        RXTextField email = new RXTextField("ann@company.com");

        validator = new RXValidator();
        RXValueCheck<String> displayNameCheck = validator.check(displayName.textProperty())
                .errorIf(String::isBlank, "Enter the name others see");
        // 前端能查的只有格式；邮箱有没有被别人用，要保存时服务器才知道。
        // 这个检查项的变量要留着，服务器拒绝时要通过它调用 reject。
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter an email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");

        // 默认的反馈：消息显示在跟随焦点的提示卡和字段图标的 tooltip 里。
        feedback = new RXValidationFeedback()
                .show(displayNameCheck, displayName)
                .show(emailCheck, email);

        Label result = new Label();
        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            // 先用前端的规则检查。不通过就不发给服务器，焦点移到第一个有错误的字段。
            // validate() 同时揭示了所有检查项，后面 reject 的错误才会显示出来。
            if (!validator.validate()) {
                feedback.focusFirstBlocking(validator);
                return;
            }
            save.setDisable(true);
            result.setText("Saving...");
            // 记下发给服务器的邮箱：服务器的答复只针对这个值。
            String sent = email.getText().strip();
            // saveProfile 在后台线程完成。thenAcceptAsync(..., Platform::runLater) 让后续代码
            // 回到 JavaFX 线程上运行：修改界面和调用 reject 都必须在 JavaFX 线程上进行。
            saveProfile(sent).thenAcceptAsync(accepted -> {
                save.setDisable(false);
                if (accepted) {
                    result.setText("Saved (nothing was sent)");
                } else if (sent.equals(email.getText().strip())) {
                    // 等答复的这段时间里，输入框仍可编辑，用户可能已经改了邮箱。
                    // 检查项分不清服务器说的是哪个值，这时 reject 会把错误挂到服务器根本没看过的新邮箱上，
                    // 所以只在邮箱还是发出去的那个值时才 reject。
                    result.setText("");
                    // reject(消息)：记下一个来自规则之外的结论。错误会让检查项变成 INVALID，
                    // 和规则报的错误一样显示。它一直有效，直到这个检查项的输入（邮箱）变了：
                    // 用户一改邮箱，这条错误就自动消失，规则照常重新检查。
                    emailCheck.reject(RXValidationMessage.error("Another account uses this address"));
                    // 现在邮箱有错误了，把焦点移过去，提示卡随之出现在邮箱下方。
                    feedback.focusFirstBlocking(validator);
                } else {
                    // 邮箱在保存期间被改过：服务器拒绝的是旧邮箱，新邮箱还没发出去，提示用户重新保存。
                    result.setText("Not saved: the email changed while saving. Press Save again.");
                }
            }, Platform::runLater);
        });

        Label hint = new Label("Press Save: the fields pass, but the server says another account uses "
                + "ann@company.com (or ben@company.com). Change the address and the error goes away.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint,
                new VBox(4.0, new Label("Display name"), displayName),
                new VBox(4.0, new Label("Email"), email),
                save, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 400.0, 340.0));
        stage.setTitle("Validation - Server refuses on save");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器：它们都在监听字段和输入。
        feedback.dispose();
        validator.dispose();
    }

    // 假服务器：0.8 秒后在后台线程答复，邮箱已被注册时返回 false（拒绝保存）。
    private static CompletableFuture<Boolean> saveProfile(String email) {
        return CompletableFuture.supplyAsync(() -> !REGISTERED.contains(email.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(800, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
