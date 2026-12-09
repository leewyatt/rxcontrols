package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.regex.Pattern;

/**
 * 用 {@code RXValidator} 校验的注册表单，适合作为第一个阅读的例子。
 *
 * <p>它把最常用的写法都用了一遍：必填、格式、跨两个字段的规则（确认密码）、
 * 只对未成年人生效的字段（{@code when}）、不阻止提交的警告，以及必须勾选的复选框。</p>
 *
 * <p>用 {@code RXValidator} 做校验分三步：</p>
 * <ol>
 *   <li><b>写规则</b>：{@code RXValidator} 是一组检查（通常一张表单一个）。
 *       {@code validator.check(某个值)} 为这个值建一个检查项，再用 {@code .rule(...)} 往上加规则。
 *       值一变，规则就自动重新运行，检查项的状态随时反映当前的输入。</li>
 *   <li><b>显示出来</b>：检查项本身不认识界面。{@code RXValidationFeedback} 负责把检查项"挂"到
 *       字段上：给字段加红框或黄框，在提示卡和字段图标里显示消息。</li>
 *   <li><b>提交</b>：点按钮时调用 {@code validator.validate()}，它显示所有字段的消息，
 *       并返回整张表单现在是否通过。</li>
 * </ol>
 *
 * <p>用户看到的效果：表单刚打开时什么都不提示；在一个字段里停止输入一秒，或离开这个字段，
 * 它的错误才出现；点 Create account 时所有字段的错误一起出现，焦点移到第一个有错误的字段。
 * 提示卡跟着焦点走，每个有问题的字段右上角还有一个图标，鼠标停在上面会显示原因。</p>
 */
public class SignUpDemo extends Application {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final int ADULT_AGE = 18;

    // 校验器和反馈都存成字段，窗口关闭时在 stop() 里释放。
    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        RXTextField username = new RXTextField();
        RXTextField email = new RXTextField();
        RXPasswordField password = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();
        TextField age = new TextField();
        TextField guardian = new TextField();
        CheckBox terms = new CheckBox("I accept the terms of use");

        // ==================== 第 1 步：写规则 ====================

        // 一张表单一个校验器，表单里所有的检查项都加在它上面。
        validator = new RXValidator();

        // check(值) 为一个值建检查项，返回 RXValueCheck<String>，规则拿到的参数就是这个值。
        // rule(条件, "文字")：条件返回 true 表示通过；返回 false 时报一条错误，文字就是错误消息。
        // 规则按添加的顺序执行，遇到第一个错误就停下，所以用户一次只看到一条错误：
        // 空着时只提示 "Enter a user name"，不会同时提示长度和字符不对。
        // 输入框没有文字时，textProperty() 的值是 ""，不是 null，所以可以直接调用 text.isBlank()。
        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .rule(text -> !text.isBlank(), "Enter a user name")
                .rule(text -> text.length() >= 3 && text.length() <= 16, "Use 3 to 16 characters")
                .rule(text -> NAME.matcher(text).matches(), "Use letters, digits and underscores only");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .rule(text -> !text.isBlank(), "Enter an email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com");

        // reportAll()：不在第一个错误处停下，把每条不满足的要求都列出来。
        // 后面几条规则都以 text.isEmpty() || 开头：密码还空着时它们算通过，
        // 这样空密码只提示 "Enter a password"，而不是一次列出四条。
        // 最后一条用的是 rule 的另一种写法：拿到值，自己返回消息，通过时返回 null。
        // RXValidationMessage.warning(...) 是警告：照样显示（黄色），但不阻止表单提交；
        // RXValidationMessage.error(...) 才是错误。
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .rule(text -> !text.isEmpty(), "Enter a password")
                .rule(text -> text.isEmpty() || text.length() >= 8, "Use at least 8 characters")
                .rule(text -> text.isEmpty() || text.chars().anyMatch(Character::isDigit), "Add a digit")
                .rule(text -> text.isEmpty() || text.chars().anyMatch(c -> !Character.isLetterOrDigit(c))
                        ? null : RXValidationMessage.warning("A symbol makes the password stronger"));

        // 跨字段的检查：check(a, b) 可以传任意多个输入，其中任何一个变了，规则都会重新运行。
        // 它返回的是 RXCheck（不是 RXValueCheck），规则不接收参数，自己去读需要的值；
        // 通过时返回 null，不通过时返回一条消息。
        // 这里改密码或改确认密码，都会重新比较两者是否一致。
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .rule(() -> confirm.getText().equals(password.getText())
                        ? null : RXValidationMessage.error("The passwords do not match"));

        RXValueCheck<String> ageCheck = validator.check(age.textProperty())
                .rule(text -> !text.isBlank(), "Enter your age")
                .rule(text -> parseAge(text) != null, "Enter a whole number from 1 to 120");

        // 有条件的检查：minor 是一个随年龄变化的布尔值，"未满 18 岁"时为 true。
        BooleanBinding minor = Bindings.createBooleanBinding(() -> {
            Integer years = parseAge(age.getText());
            return years != null && years < ADULT_AGE;
        }, age.textProperty());
        // when(条件)：条件为 true 时这项检查才生效。
        // 条件为 false 时它的状态是 NOT_APPLICABLE（不适用）：不显示任何消息，也算通过，
        // 所以成年人不填监护人也能提交。
        RXValueCheck<String> guardianCheck = validator.check(guardian.textProperty())
                .when(minor)
                .rule(text -> !text.isBlank(), "Under 18, a parent or guardian signs up with you");

        // 复选框也能检查：值是 Boolean，Boolean::booleanValue 表示"勾选了才通过"。
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .rule(Boolean::booleanValue, "Accept the terms to continue");

        // ==================== 第 2 步：显示出来 ====================

        // show(检查项, 字段) 把检查项挂到字段上。挂上之后：
        // - 字段有错误时加红框，只有警告时加黄框；
        // - 消息显示在跟随焦点的提示卡里，也显示在字段右上角图标的 tooltip 里；
        // - 用户在字段里停止输入一秒，或焦点离开字段时，这个字段的消息才开始显示（称为"揭示"）；
        // - 提交失败时，focusFirstBlocking 会把焦点移到第一个有错误的字段。
        // 默认的显示方式（提示卡 + 图标）不需要任何额外设置。
        feedback = new RXValidationFeedback()
                .show(usernameCheck, username)
                .show(emailCheck, email)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm)
                .show(ageCheck, age)
                .show(guardianCheck, guardian)
                .show(termsCheck, terms);

        // 监护人这一行只在未成年时出现。这只是界面上的显隐，
        // 校验上是否需要它，已经由上面的 when(minor) 决定了。
        VBox guardianRow = ValidationDemoSupport.row("Parent or guardian", guardian);
        guardianRow.visibleProperty().bind(minor);
        guardianRow.managedProperty().bind(minor);

        // ==================== 第 3 步：提交 ====================

        Label result = new Label();
        result.getStyleClass().add("result");
        Button create = new Button("Create account");
        create.setDefaultButton(true);
        create.setOnAction(event -> {
            // validate()：揭示所有检查项（用户还没碰过的字段也显示错误），
            // 然后返回整张表单现在是否通过。只有错误会让它返回 false，警告不会。
            // 这张表单只有同步规则，答案立刻就有，用这个版本就够了。
            if (validator.validate()) {
                result.setText("Welcome, " + username.getText() + "! (Nothing was sent.)");
            } else {
                result.setText("");
                // 把焦点移到第一个有错误的字段（按检查项添加的顺序），用户可以直接改。
                feedback.focusFirstBlocking(validator);
            }
        });

        VBox fields = new VBox(14.0,
                ValidationDemoSupport.row("User name", username),
                ValidationDemoSupport.row("Email", email),
                ValidationDemoSupport.row("Password", password),
                ValidationDemoSupport.row("Confirm password", confirm),
                ValidationDemoSupport.row("Age", age),
                guardianRow,
                terms);
        // 图标在字段的右上角，会超出字段一点。ScrollPane 会裁掉超出可视区域的部分，
        // 所以右边和上下留出一点空间给图标。
        fields.setPadding(new Insets(8.0, 12.0, 8.0, 0.0));
        ScrollPane scroll = new ScrollPane(fields);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox page = new VBox(ValidationDemoSupport.header("Sign-up form",
                "Stop typing in a field or leave it to see what it needs, or press Create account to check them all. "
                        + "An age under 18 asks for a guardian; a password without a symbol only gets a warning."),
                scroll, create, result);

        // scene(...) 把页面放进 RXOverlayPane，提示卡和图标需要它。
        primaryStage.setScene(ValidationDemoSupport.scene(page, 440.0, 640.0));
        primaryStage.setTitle("RXValidator - Sign-up Form");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // 检查项用强引用监听它们的输入，反馈也监听着字段。
        // 表单不用了就释放：先释放反馈（它会撤掉红框、图标和文字），再释放校验器。
        feedback.dispose();
        validator.dispose();
    }

    private static Integer parseAge(String text) {
        try {
            int years = Integer.parseInt(text.strip());
            return years >= 1 && years <= 120 ? years : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
