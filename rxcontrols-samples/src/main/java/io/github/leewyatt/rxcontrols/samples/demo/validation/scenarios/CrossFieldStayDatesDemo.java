package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * 一个检查项同时看两个值：酒店的入住和离店日期。
 *
 * <p>入住日期有自己的检查项；整段住宿是另一个检查项，它同时读两个日期
 * （{@code check(a, b)}，规则自己去读值），结果显示在离店日期字段上。
 * 住得太久给一条警告。消息写在字段下方的 Label 里。</p>
 *
 * <p>和 {@code HintCardChangePasswordDemo} 里的 {@code dependsOn} 对比：
 * {@code check(值).dependsOn(另一个值)} 适合"主要检查一个值，只是顺带读另一个值"，
 * 规则仍然拿到主值做参数；{@code check(a, b)} 适合"检查的是几个值之间的关系"，
 * 规则不接收参数，自己读需要的值。</p>
 */
public class CrossFieldStayDatesDemo extends Application {

    private static final int MONTHLY_NIGHTS = 14;

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        DatePicker checkIn = new DatePicker();
        checkIn.setMaxWidth(Double.MAX_VALUE);
        DatePicker checkOut = new DatePicker();
        checkOut.setMaxWidth(Double.MAX_VALUE);
        Label checkInMessage = new Label();
        Label checkOutMessage = new Label();

        validator = new RXValidator();
        // 入住日期自己的检查：必须选，不能早于今天。
        // 第一条不通过时第二条不会运行，所以第二条里 date 一定不是 null。
        RXValueCheck<LocalDate> checkInCheck = validator.check(checkIn.valueProperty())
                .rule(Objects::nonNull, "Choose a check-in date")
                .rule(date -> !date.isBefore(LocalDate.now()), "Check-in cannot be in the past");
        // 整段住宿的检查：check(入住, 离店) 同时监听两个日期，改了任何一个，这三条规则都重新运行。
        // 它返回 RXCheck，规则是 () -> 消息或 null 的形式，自己读需要的值，通过时返回 null。
        // - 第一条：没选离店日期时报错。它不通过时后面的规则不运行，所以后两条里离店日期一定不是 null；
        // - 后两条还要判断 checkIn.getValue() != null：入住日期为空是入住检查项的事，
        //   它在自己的字段上报错，这个检查项不重复报；
        // - 第三条返回警告：住 14 晚以上提醒按月计费，但不阻止预订。
        RXCheck stayCheck = validator.check(checkIn.valueProperty(), checkOut.valueProperty())
                .rule(() -> checkOut.getValue() == null
                        ? RXValidationMessage.error("Choose a check-out date") : null)
                .rule(() -> checkIn.getValue() != null && !checkOut.getValue().isAfter(checkIn.getValue())
                        ? RXValidationMessage.error("Check-out must be after check-in") : null)
                .rule(() -> checkIn.getValue() != null && nights(checkIn, checkOut) > MONTHLY_NIGHTS
                        ? RXValidationMessage.warning("Stays over " + MONTHLY_NIGHTS + " nights are billed monthly")
                        : null);

        // 一个检查项可以挂在任意一个字段上。住宿检查项挂在离店日期上：
        // 它的消息写进离店日期下方的 Label，提交失败时焦点也会移到离店日期。
        feedback = new RXValidationFeedback()
                .show(checkInCheck, checkIn, checkInMessage)
                .show(stayCheck, checkOut, checkOutMessage);

        Label result = new Label();
        Button book = new Button("Book");
        book.setDefaultButton(true);
        book.setOnAction(event -> {
            // validate()：揭示所有检查项，返回是否通过（只有警告时也是 true）。
            if (validator.validate()) {
                result.setText("Booked " + nights(checkIn, checkOut) + " nights (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段：按检查项添加的顺序，先看入住，再看住宿。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Pick a check-out on or before the check-in, or a stay of more than "
                + MONTHLY_NIGHTS + " nights for a warning. Changing either date updates the check-out message.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint,
                new VBox(4.0, new Label("Check-in"), checkIn, checkInMessage),
                new VBox(4.0, new Label("Check-out"), checkOut, checkOutMessage),
                book, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 380.0, 380.0));
        stage.setTitle("Validation - A check over two fields");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器：它们都在监听字段和输入。
        feedback.dispose();
        validator.dispose();
    }

    private static long nights(DatePicker checkIn, DatePicker checkOut) {
        return ChronoUnit.DAYS.between(checkIn.getValue(), checkOut.getValue());
    }

    public static void main(String[] args) {
        launch(args);
    }
}
