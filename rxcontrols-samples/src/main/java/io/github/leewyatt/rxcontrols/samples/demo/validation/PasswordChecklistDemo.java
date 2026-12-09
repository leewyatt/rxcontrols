package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 修改密码表单：密码要求显示成一张实时打勾的清单。
 *
 * <p>这个 Demo 重点演示三件事：</p>
 * <ul>
 *   <li>{@code reportAll()}：密码检查一次报告所有没满足的要求，而不是只报第一条；</li>
 *   <li>消息代码（code）：每条消息带一个固定的代码，清单按代码找到对应的那一行打勾，
 *       不用去比较显示文字；</li>
 *   <li>{@code messages} 和"揭示"的区别：检查项的 {@code messagesProperty()} 总是包含当前输入的
 *       全部消息，不管有没有揭示，所以清单每按一个键就更新；而字段的红框要等用户停止输入
 *       或离开字段才出现，这一点和其他字段一样。</li>
 * </ul>
 *
 * <p>显示方式：密码字段不用提示卡也不用图标（清单已经说明了要求），只保留红框；
 * 确认密码的消息写进字段下方的 Label。</p>
 */
public class PasswordChecklistDemo extends Application {

    private static final PseudoClass MET = PseudoClass.getPseudoClass("met");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        RXPasswordField password = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();
        Label confirmMessage = new Label();

        // 每条要求一个代码（键）和一段显示文字（值）。LinkedHashMap 保持清单的顺序。
        Map<String, String> requirements = new LinkedHashMap<>();
        requirements.put("length", "At least 10 characters");
        requirements.put("upper", "An uppercase letter");
        requirements.put("lower", "A lowercase letter");
        requirements.put("digit", "A digit");
        requirements.put("symbol", "A symbol, such as ! or #");

        validator = new RXValidator();
        // reportAll()：所有规则都运行，每条不满足的要求各报一条错误。
        // 不加它的话，规则在第一个错误处就停下，清单只能知道第一条没满足的要求。
        // 这里的规则用 rule(值 -> 消息或 null)，自己返回消息：满足时返回 null，
        // 不满足时返回 missing(...) 造出的错误，错误上带着这条要求的代码（code）。
        // errorIf 只能报一段固定的文字，带不了代码，所以清单这种场景用 rule。
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .rule(text -> text.length() >= 10 ? null : missing(requirements, "length"))
                .rule(text -> text.chars().anyMatch(Character::isUpperCase) ? null : missing(requirements, "upper"))
                .rule(text -> text.chars().anyMatch(Character::isLowerCase) ? null : missing(requirements, "lower"))
                .rule(text -> text.chars().anyMatch(Character::isDigit) ? null : missing(requirements, "digit"))
                .rule(text -> text.chars().anyMatch(c -> !Character.isLetterOrDigit(c))
                        ? null : missing(requirements, "symbol"));
        // 跨字段检查：密码或确认密码任何一个变了，都重新比较。条件自己读两个值，不一致时报错。
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .errorIf(() -> !confirm.getText().equals(password.getText()), "The passwords do not match");

        VBox checklist = new VBox();
        checklist.getStyleClass().add("checklist");
        Map<String, HBox> items = new LinkedHashMap<>();
        requirements.forEach((code, text) -> {
            Region icon = new Region();
            icon.getStyleClass().add("icon");
            RXSizing.lockToPrefSize(icon);
            HBox item = new HBox(icon, new Label(text));
            item.getStyleClass().add("requirement");
            items.put(code, item);
            checklist.getChildren().add(item);
        });

        // 清单是引导，不是报错，所以它不等揭示：直接监听 messagesProperty()。
        // messages 总是当前输入的全部消息；另有一个 visibleMessagesProperty()，
        // 只在检查项揭示后才有内容，提示卡、图标和 Label 显示的都是它。
        // 每次消息变化就重新打勾；最后一行先按当前的消息打一次勾。
        passwordCheck.messagesProperty().addListener((obs, old, messages) -> tick(items, messages));
        tick(items, passwordCheck.getMessages());

        // 清单已经说明了密码要什么，所以不要提示卡（hintCardVisible(false)），
        // 也不要图标（iconVisible(false)）；字段照样会在出错时显示红框。
        // show(检查项, 字段, Label)：这个字段的消息写进指定的 Label，而不是提示卡。
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconVisible(false)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm, confirmMessage);

        Label result = new Label();
        result.getStyleClass().add("result");
        Button save = new Button("Change password");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            // validate()：揭示所有检查项，返回整张表单现在是否通过。
            if (validator.validate()) {
                result.setText("Password changed. (Nothing was sent.)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段。
                feedback.focusFirstBlocking(validator);
            }
        });

        VBox page = new VBox(ValidationDemoSupport.header("Password checklist",
                "Type a password and watch the list: each requirement is ticked off as soon as it is met."),
                ValidationDemoSupport.row("New password", password),
                checklist,
                new VBox(4.0, ValidationDemoSupport.row("Confirm password", confirm), confirmMessage),
                save, result);

        primaryStage.setScene(ValidationDemoSupport.scene(page, 400.0, 470.0));
        primaryStage.setTitle("RXValidator - Password Checklist");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // 表单不用了就释放反馈和校验器，它们都在监听字段和输入。
        feedback.dispose();
        validator.dispose();
    }

    // 消息里出现了某个代码，说明这条要求还没满足；没出现的就打勾。
    private static void tick(Map<String, HBox> items, List<RXValidationMessage> messages) {
        Set<String> unmet = messages.stream().map(RXValidationMessage::code).collect(Collectors.toSet());
        items.forEach((code, item) -> item.pseudoClassStateChanged(MET, !unmet.contains(code)));
    }

    // 造一条带代码的错误：withCode 给消息加上一个固定的代码，
    // 显示文字以后换语言也不影响按代码判断。
    private static RXValidationMessage missing(Map<String, String> requirements, String code) {
        return RXValidationMessage.error(requirements.get(code)).withCode(code);
    }
}
