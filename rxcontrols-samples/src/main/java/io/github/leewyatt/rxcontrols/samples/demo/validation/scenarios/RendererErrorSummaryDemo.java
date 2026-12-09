package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 渲染函数（renderer）：办借书证的申请表，把所有问题汇总在表单顶部，
 * 每条问题是一个链接，点一下焦点就跳到对应的字段。
 *
 * <p>前面几种显示方式（提示卡、图标、Label）都由反馈自己写文字。如果想要完全不同的界面，
 * 就用 {@code show(检查项, 字段, 渲染函数)}：反馈不再写任何文字，只是每当这个字段要显示的消息
 * 变了，就把消息列表交给渲染函数，由应用自己决定怎么画。字段的红框照样会有。</p>
 */
public class RendererErrorSummaryDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern PHONE_DIGITS = Pattern.compile("\\d{7,15}");

    // 每个字段当前要显示的消息。渲染函数一次只给一个字段的消息，
    // 汇总要列出所有字段，所以应用自己存一份，再从这里重新画出整个汇总。
    private final Map<Node, List<RXValidationMessage>> problems = new LinkedHashMap<>();
    private final VBox summaryLinks = new VBox(2.0);
    private final VBox summary = new VBox(6.0);

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField name = new TextField();
        DatePicker birthDate = new DatePicker();
        birthDate.setMaxWidth(Double.MAX_VALUE);
        TextField email = new TextField();
        TextField phone = new TextField();
        phone.setPromptText("Optional");
        CheckBox rules = new CheckBox("I have read the library rules");

        // 先按表单的顺序把字段放进 Map（LinkedHashMap 记住放入的顺序），
        // 这样不管哪个字段先报告，汇总里的顺序都和表单一致。
        for (Node field : List.of(name, birthDate, email, phone, rules)) {
            problems.put(field, List.of());
        }

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter your full name");
        // 第一条不通过（没选日期）时第二条不会运行，所以第二条里 date 一定不是 null。
        RXValueCheck<LocalDate> birthDateCheck = validator.check(birthDate.valueProperty())
                .errorIf(Objects::isNull, "Enter your date of birth")
                .errorIf(date -> date.isAfter(LocalDate.now().minusYears(5)), "Children under 5 get their card at the desk");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter your email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an email address such as ann@example.com");
        // 选填字段：空着算通过，填了才检查格式。
        RXValueCheck<String> phoneCheck = validator.check(phone.textProperty())
                .errorIf(text -> !text.isBlank() && !PHONE_DIGITS.matcher(text.replaceAll("[\\s()+-]", "")).matches(),
                        "Enter a phone number of 7 to 15 digits, or leave it empty");
        RXValueCheck<Boolean> rulesCheck = validator.check(rules.selectedProperty())
                .errorIf(selected -> !selected, "Confirm that you have read the library rules");

        // show(检查项, 字段, 渲染函数)：第三个参数接收这个字段"要显示的消息"列表。
        // 检查项揭示之前列表是空的；揭示后有问题就有消息；问题改好了又变成空列表。
        // 所以汇总不会在用户还没碰表单时就冒出来，改好一个字段，它的那一行也会自动消失。
        feedback = new RXValidationFeedback()
                .show(nameCheck, name, messages -> showProblems(name, messages))
                .show(birthDateCheck, birthDate, messages -> showProblems(birthDate, messages))
                .show(emailCheck, email, messages -> showProblems(email, messages))
                .show(phoneCheck, phone, messages -> showProblems(phone, messages))
                .show(rulesCheck, rules, messages -> showProblems(rules, messages));

        Label summaryTitle = new Label("There is a problem");
        summaryTitle.setStyle("-fx-font-weight: bold;");
        summary.getChildren().addAll(summaryTitle, summaryLinks);
        summary.setPadding(new Insets(10.0));
        summary.setStyle("-fx-border-color: -rx-danger; -fx-border-width: 0 0 0 4;");
        summary.setVisible(false);
        summary.setManaged(false);

        Label result = new Label();
        Button apply = new Button("Apply for a card");
        apply.setDefaultButton(true);
        apply.setOnAction(event -> {
            // validate()：揭示所有检查项，每个字段的渲染函数都会收到当前的消息，汇总一次列全。
            if (validator.validate()) {
                result.setText("Application sent (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Apply for a card with empty fields: the summary at the top lists every "
                + "problem. Click a line to go to its field; a line goes away when its field is fixed.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, summary,
                new VBox(4.0, new Label("Full name"), name),
                new VBox(4.0, new Label("Date of birth"), birthDate),
                new VBox(4.0, new Label("Email"), email),
                new VBox(4.0, new Label("Phone"), phone),
                rules, apply, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 640.0));
        stage.setTitle("Validation - Error summary from a renderer");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈（它会最后一次以空列表调用每个渲染函数）和校验器。
        feedback.dispose();
        validator.dispose();
    }

    // 渲染函数：记下这个字段的消息，再按表单顺序重新画出整个汇总。
    // 每条消息一个链接，点击时把焦点交给它所属的字段。没有任何消息时整个汇总隐藏。
    private void showProblems(Node field, List<RXValidationMessage> messages) {
        problems.put(field, messages);
        summaryLinks.getChildren().clear();
        problems.forEach((node, list) -> {
            for (RXValidationMessage message : list) {
                Hyperlink link = new Hyperlink(message.text());
                link.setOnAction(event -> node.requestFocus());
                summaryLinks.getChildren().add(link);
            }
        });
        boolean any = !summaryLinks.getChildren().isEmpty();
        summary.setVisible(any);
        summary.setManaged(any);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
