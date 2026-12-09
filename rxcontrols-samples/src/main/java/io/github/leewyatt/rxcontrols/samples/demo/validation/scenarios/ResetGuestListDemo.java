package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 反复使用的表单：嘉宾一个接一个地加进列表。
 *
 * <p>每加一位嘉宾，就清空输入框，再调用 {@code reset()} 把消息重新隐藏起来，
 * 这样清空后的表单不会对下一位嘉宾满屏报错。</p>
 *
 * <p>另一个要点：已经在列表里的邮箱会被拒绝。邮箱的检查项除了邮箱文字，
 * 还要看嘉宾列表，所以用 {@code dependsOn} 把列表也加进它的输入。
 * 显示方式用默认配置（提示卡 + 图标）。</p>
 */
public class ResetGuestListDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        ObservableList<String> guests = FXCollections.observableArrayList();
        RXTextField name = new RXTextField();
        name.setPromptText("Name");
        RXTextField email = new RXTextField();
        email.setPromptText("Email");

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter the guest's name");
        // dependsOn 不只接受属性，任何可观察的对象都行，这里是一个 ObservableList：
        // 列表一变（加了嘉宾），邮箱的规则就重新运行。
        // 第三条规则查列表里有没有同一个邮箱（不区分大小写）。
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .dependsOn(guests)
                .rule(text -> !text.isBlank(), "Enter the guest's email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com")
                .rule(text -> guests.stream().noneMatch(guest -> guest.endsWith("<" + normalized(text) + ">")),
                        "This guest is on the list already");

        // 默认的反馈：消息显示在跟随焦点的提示卡和字段图标的 tooltip 里。
        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(emailCheck, email);

        Button add = new Button("Add");
        // 默认按钮：在任意输入框里按 Enter 就相当于点了 Add。
        add.setDefaultButton(true);
        add.setOnAction(event -> {
            // validate()：揭示所有检查项，有错误就把焦点移到第一个有错误的字段，不加嘉宾。
            if (!validator.validate()) {
                feedback.focusFirstBlocking(validator);
                return;
            }
            guests.add(name.getText().strip() + " <" + normalized(email.getText()) + ">");
            // 清空表单的固定顺序：先清空，再 reset()，最后移焦点。
            // - 先清空再 reset：焦点所在的字段被改动时，反馈会把这次改动当成用户在输入，
            //   停顿一秒后就提示 "请填写"。reset() 会取消这次等待中的提示；
            //   反过来先 reset 再清空，清空就发生在 reset 之后，又会被当成用户输入。
            // - reset()：把所有检查项的消息重新隐藏，表单回到"还没碰过"的样子。
            //   规则照常在算（两个空字段此刻都不通过），只是不显示。
            // - 最后把焦点移回姓名框：reset 时持有焦点的字段（用户按 Enter 时所在的邮箱框），
            //   焦点第一次离开它时不会提示，所以刚清空的邮箱框不会变红。
            name.clear();
            email.clear();
            validator.reset();
            name.requestFocus();
        });

        HBox.setHgrow(name, Priority.ALWAYS);
        HBox.setHgrow(email, Priority.ALWAYS);
        HBox entry = new HBox(8.0, name, email, add);
        entry.setAlignment(Pos.CENTER_LEFT);

        ListView<String> list = new ListView<>(guests);
        list.setPlaceholder(new Label("No guests yet"));
        VBox.setVgrow(list, Priority.ALWAYS);

        Label hint = new Label("Add a guest with Enter: the fields clear and stay quiet for the next one. "
                + "Adding the same address twice is refused.");
        hint.setWrapText(true);
        hint.setMinHeight(Region.USE_PREF_SIZE);

        VBox page = new VBox(12.0, hint, entry, list);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 520.0, 420.0));
        stage.setTitle("Validation - Reset after each entry");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器：它们都在监听字段、输入和嘉宾列表。
        feedback.dispose();
        validator.dispose();
    }

    // 去掉首尾空格并转成小写，比较邮箱时不区分大小写。
    private static String normalized(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
