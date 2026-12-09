package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * 满足条件时才检查的字段（{@code when}）：取消订阅的表单要求选一个原因，
 * 只有选了 "Other" 时才必须写几句说明。选别的原因时，说明框隐藏，它的检查项也不生效。
 *
 * <p>消息显示在获得焦点的字段右侧的提示卡里，不显示图标。</p>
 */
public class ConditionalCancelReasonDemo extends Application {

    private static final String OTHER = "Other";

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        ComboBox<String> reason = new ComboBox<>();
        reason.getItems().addAll("Too expensive", "Missing a feature", "Switching to another service", OTHER);
        reason.setPromptText("Choose a reason");
        reason.setMaxWidth(Double.MAX_VALUE);
        TextArea details = new TextArea();
        details.setPrefRowCount(3);
        details.setWrapText(true);

        // 条件：选中的原因是 "Other" 时为 true。它是一个可观察的布尔值，随下拉框的选择自动变化。
        BooleanBinding other = reason.valueProperty().isEqualTo(OTHER);

        validator = new RXValidator();
        // 下拉框没选时值是 null，Objects::isNull 表示"没选就报错"。
        RXValueCheck<String> reasonCheck = validator.check(reason.valueProperty())
                .errorIf(Objects::isNull, "Choose a reason");
        // when(条件)：条件为 true 时这个检查项才生效。
        // 条件为 false 时它的状态是 NOT_APPLICABLE（不适用）：不报任何消息，也算通过，不会挡住提交。
        // 条件本身的变化也算输入变化：一换成 "Other"，规则马上重新运行。
        RXValueCheck<String> detailsCheck = validator.check(details.textProperty())
                .when(other)
                .errorIf(text -> text.strip().length() < 10, "Tell us in a few words (10 characters or more)");

        // iconVisible(false)：不显示图标，只用提示卡。
        // hintCardPlacement(RXPlacement.RIGHT_START)：提示卡放在字段右侧，顶边和字段对齐。
        // 默认是 BOTTOM_START（字段下方）。右侧放不下时卡片会换到左侧，两边都放不下就回到下方，
        // 所以场景宽度给卡片留了空间。
        feedback = new RXValidationFeedback()
                .iconVisible(false)
                .hintCardPlacement(RXPlacement.RIGHT_START)
                .show(reasonCheck, reason)
                .show(detailsCheck, details);

        // 说明框只在选了 "Other" 时出现。这只是界面上的显隐；
        // 校验上要不要检查它，已经由上面的 when(other) 决定了，两者用的是同一个条件。
        VBox detailsRow = new VBox(4.0, new Label("What made you leave?"), details);
        detailsRow.visibleProperty().bind(other);
        detailsRow.managedProperty().bind(other);

        Label result = new Label();
        Button cancel = new Button("Cancel my subscription");
        cancel.setDefaultButton(true);
        cancel.setOnAction(event -> {
            // validate()：揭示所有检查项，返回是否通过。不适用的检查项算通过。
            if (validator.validate()) {
                result.setText("Subscription cancelled (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段，提示卡随之出现在它右侧。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press the button without a reason, then choose Other: the explanation appears and "
                + "is required. Choose another reason and it is no longer checked.");
        hint.setWrapText(true);

        VBox form = new VBox(14.0, new VBox(4.0, new Label("Reason"), reason), detailsRow, cancel, result);
        form.setMaxWidth(280.0);
        VBox page = new VBox(16.0, hint, form);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 700.0, 360.0));
        stage.setTitle("Validation - Checked only under a condition");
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
