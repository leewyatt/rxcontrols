package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 只在提交时才查服务器：优惠码在用户按 Apply 时才去服务器核对，输入过程中不查
 * （{@code asyncOnDemand}）。
 *
 * <p>和 {@code AsyncUsernameIconsDemo} 的区别：用户名适合边输入边查，用户能尽早知道名字能不能用；
 * 优惠码只有用户决定使用时才需要核对，每输入一个字就去查既浪费，也没有意义。</p>
 *
 * <p>Apply 用 {@code validate(onDone)} 等服务器答复，任务按钮显示等待状态并阻止重复提交；查得太久会失败，
 * 并给出用户能照着做的提示。消息写在输入框下方的 Label 里。</p>
 */
public class AsyncOnSubmitCouponDemo extends Application {

    private static final Map<String, Integer> DISCOUNTS = Map.of("SAVE10", 10, "SAVE20", 20);

    private RXValidator validator;
    private RXValidationFeedback feedback;
    // 服务器最近一次接受的优惠码的折扣，由下面"读答复"的函数顺手记下。
    private Integer discount;

    @Override
    public void start(Stage stage) {
        TextField code = new TextField();
        code.setPromptText("Coupon code");
        Label codeMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> codeCheck = validator.check(code.textProperty())
                // 下面两行 errorIf 可以替代这段 rule。默认遇到第一个错误就停止，两种写法给出的提示相同。
                // .rule(text -> {
                //             if (text == null || text.isBlank()) {
                //                 return RXValidationMessage.error("Enter a code");
                //             } else if (text.length() < 4) {
                //                 return RXValidationMessage.error("Code is too short");
                //             } else {
                //                 return null;
                //             }
                //         }
                // )

                // 同步规则：空着时直接报错，不会去问服务器。
                .errorIf(text -> text == null || text.isBlank(), "Enter a code")
                .errorIf(text -> text.length() < 4, "Code is too short")
                // asyncRule(发请求, 读答复)：lookUp 返回折扣百分比，码无效时返回 null。
                // 读答复的函数在 JavaFX 线程上运行，可以安全地把折扣存进字段，供提交成功后显示。
                // 它返回 null 表示通过，返回错误表示码不对。
                .asyncRule(AsyncOnSubmitCouponDemo::lookUp, percent -> {
                    discount = percent;
                    return percent == null ? RXValidationMessage.error("This code is not valid or has expired") : null;
                })
                // asyncOnDemand()：异步规则只在校验整个表单（validate）时才运行，输入过程中不运行。
                // 在那之前，检查项的状态是 UNVALIDATED（还没问过服务器），validate() 会去问。
                .asyncOnDemand()
                // asyncTimeout：3 秒没答复就放弃，请求被取消，状态变成 FAILED（没能检查）。
                .asyncTimeout(Duration.seconds(3.0))
                // describeFailure：没能检查时显示的消息。FAILED 不是"码不对"，而是"不知道对不对"，
                // 所以提示用户再按一次 Apply，那时会重新问一次服务器。
                .describeFailure(error -> RXValidationMessage.error(
                        "The code could not be checked. Press Apply to try again."));

        // 等待状态由 Apply 按钮显示，输入框下方只显示校验问题。
        feedback = new RXValidationFeedback().show(codeCheck, code, codeMessage);

        Label result = new Label();
        RXTaskButton apply = new RXTaskButton("Apply");
        apply.setDefaultButton(true);
        apply.setPendingText("Checking…");
        apply.setSucceededText("Applied");
        apply.setFailedText("Not applied");
        apply.setOnAction(event -> {
            result.setText("");
            // 先取得本次提交的句柄：同步规则未通过时，validate 会在返回前就报告结果。
            RXTaskButton.Run run = apply.start();
            validator.validate(outcome -> {
                switch (outcome) {
                    case PASSED -> {
                        result.setText(discount + "% off your order");
                        run.succeed();
                    }
                    // 码无效或请求超时的具体原因显示在输入框下方。
                    case REJECTED, FAILED -> run.fail();
                    // 等待时修改了优惠码，按钮回到 Apply，新码可以立即提交。
                    case SUPERSEDED -> run.cancel();
                }
            });
        });

        HBox.setHgrow(code, Priority.ALWAYS);
        HBox codeRow = new HBox(8.0, code, apply);
        codeRow.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label("Type SAVE10 or SAVE20 and press Apply: the server answers after 0.8 seconds. "
                + "Any other code is refused; SLOW takes longer than the 3-second limit.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, new VBox(4.0, new Label("Coupon"), codeRow, codeMessage), result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 400.0, 260.0));
        stage.setTitle("Validation - Server check on submit");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器。校验器释放时会取消还在等答复的请求。
        feedback.dispose();
        validator.dispose();
    }

    // 假服务器：0.8 秒后在后台线程给出折扣，不认识的码给 null；SLOW 要 5 秒，超过了 3 秒的上限。
    private static CompletableFuture<Integer> lookUp(String code) {
        String key = code.strip().toUpperCase(Locale.ROOT);
        long delay = key.equals("SLOW") ? 5000 : 800;
        return CompletableFuture.supplyAsync(() -> DISCOUNTS.get(key),
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
