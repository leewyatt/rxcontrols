package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * 需要服务器检查的用户名：演示异步规则（{@code asyncRule}）的完整用法。
 *
 * <p>"异步"指答案不是马上就有，要等一会儿，比如去服务器查用户名有没有被占用。
 * 这个 Demo 演示：</p>
 * <ul>
 *   <li>用户停止输入一小会儿后才发请求，不会每按一个键发一次；</li>
 *   <li>等待期间用户又改了名字，旧名字的答复会被丢掉，只认最新的名字；</li>
 *   <li>服务器太久不答复就算"检查失败"，用户可以重试；</li>
 *   <li>等待时字段显示 "Checking..."，输入框右侧转圈；</li>
 *   <li>提交按钮用 {@code validate(onDone)} 等服务器答复后再决定；检查失败后再按一次，
 *       会为同一个名字重新问一次服务器。</li>
 * </ul>
 */
public class UsernameLookupDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        RXTextField username = new RXTextField();
        RXCircularProgressIndicator busy = new RXCircularProgressIndicator(-1);
        busy.getStyleClass().add("busy-indicator");
        RXSizing.lockToPrefSize(busy);
        username.setTrailing(busy);
        RXTextField displayName = new RXTextField();
        CheckBox slow = new CheckBox("Slow network: the server takes 3 seconds");

        validator = new RXValidator();
        // 前两条是普通的同步规则。异步规则只在同步规则都通过后才运行：
        // 名字空着或太短时，不会去问服务器。
        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .errorIf(String::isBlank, "Enter a user name")
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                // asyncRule(发请求, 读答复)：
                // - 第一个参数拿到当前的名字，发出请求，返回一个稍后才完成的 CompletableFuture；
                // - 第二个参数把服务器的答复（这里是 Boolean：名字是否可用）变成消息，
                //   通过时返回 null。它在 JavaFX 线程上运行，可以放心读写界面。
                // 等待答复期间，检查项的状态是 PENDING。
                .asyncRule(text -> ValidationDemoSupport.isFree(text.strip(), slow.isSelected()),
                        free -> free ? null : RXValidationMessage.error("This name is taken"))
                // asyncDelay：名字保持不变 400 毫秒后才发请求，用户连续打字时不会每个键都发一次。
                // 不设置时默认 300 毫秒。名字一变，还没答复的旧请求会被取消，它的答复也会被丢掉。
                .asyncDelay(Duration.millis(400.0))
                // asyncTimeout：超过 2 秒没答复就放弃，状态变成 FAILED（检查失败）。
                // FAILED 表示"没能检查"，不是"名字不对"，但它同样会阻止提交。
                .asyncTimeout(Duration.seconds(2.0))
                // describeFailure：检查失败时显示的消息，告诉用户为什么表单过不去。
                // 不设置的话，失败的检查不显示任何消息，用户会不知道发生了什么。
                .describeFailure(error -> RXValidationMessage.error(
                        "The name could not be checked. Press Create account to try again."));
        RXValueCheck<String> displayNameCheck = validator.check(displayName.textProperty())
                .errorIf(String::isBlank, "Enter the name others see");
        // statusProperty() 是检查项的当前状态，可以像普通属性一样绑定：
        // 等待服务器（PENDING）时，输入框右侧的转圈可见。
        busy.visibleProperty().bind(Bindings.createBooleanBinding(
                () -> usernameCheck.getStatus() == RXValidationStatus.PENDING, usernameCheck.statusProperty()));

        // pendingText：检查项等待异步规则时显示的文字（提示卡、图标的 tooltip、Label 里都用它）。
        // 本库没有内置文字，不设置的话等待时不写字，只有转圈的图标。
        feedback = new RXValidationFeedback()
                .pendingText("Checking...")
                .show(usernameCheck, username)
                .show(displayNameCheck, displayName);

        Label result = new Label();
        result.getStyleClass().add("result");
        Button create = new Button("Create account");
        create.setDefaultButton(true);
        create.setOnAction(event -> {
            result.setText("Checking the form...");
            // validate(onDone)：和 validate() 一样揭示所有检查项，但会等服务器的答复，
            // 结果一确定就交给回调，只交一次：已经有检查项不通过时立即给出结果，不再等其他答复。结果有四种：
            // - PASSED：全部通过；
            // - REJECTED：有规则不接受当前输入（比如名字已被占用）；
            // - FAILED：有规则没能检查（比如超时）；
            // - SUPERSEDED：这次提交作废了，比如等待期间用户又改了输入。
            // 没有异步规则的表单，回调在 validate 返回前就会被调用。
            validator.validate(outcome -> {
                if (outcome == RXValidationOutcome.PASSED) {
                    result.setText("Welcome, " + username.getText().strip() + "! (Nothing was sent.)");
                } else {
                    result.setText("");
                    // 作废是因为用户在等待时又打了字，焦点留在用户正在输入的地方，不去移动它。
                    if (outcome != RXValidationOutcome.SUPERSEDED) {
                        feedback.focusFirstBlocking(validator);
                    }
                }
            });
        });
        // validatingProperty()：validate(onDone) 正在等答复时为 true。
        // 等待期间禁用按钮，防止用户连点。
        create.disableProperty().bind(validator.validatingProperty());

        Label taken = new Label("Taken names: " + String.join(", ",
                ValidationDemoSupport.TAKEN_NAMES.stream().sorted().toList()));
        taken.getStyleClass().add("hint");
        taken.setWrapText(true);

        VBox page = new VBox(ValidationDemoSupport.header("Slow network and retry",
                "The server answers within a second; the form gives up after two. Keep typing and only the "
                        + "last name is checked. Turn on the slow network to see a check fail, then turn it off "
                        + "and press Create account again."),
                ValidationDemoSupport.row("User name", username),
                ValidationDemoSupport.row("Display name", displayName),
                slow, create, result, taken);

        primaryStage.setScene(ValidationDemoSupport.scene(page, 420.0, 480.0));
        primaryStage.setTitle("RXValidator - Slow Network and Retry");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器：它们都在监听字段和输入。
        feedback.dispose();
        validator.dispose();
    }
}
