package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXRating;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Objects;

/**
 * 只在用户离开字段时才显示消息：商品评价表单，评价内容要写够一定长度。
 *
 * <p>默认情况下，用户在字段里停止输入一秒，有问题就会提示。但写评价时常常会停下来想一想，
 * 每停一次就跳出 "至少写 40 个字" 会很烦人。{@code revealDelay(Duration.INDEFINITE)}
 * 关掉了"停顿后提示"，字段只在焦点离开它、或点 Post review 时才说哪里不对。
 * 消息写在字段下方的 Label 里。</p>
 */
public class RevealOnLeaveReviewDemo extends Application {

    private static final int MIN_LENGTH = 40;

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXRating rating = new RXRating();
        TextField title = new TextField();
        TextArea text = new TextArea();
        text.setPrefRowCount(5);
        text.setWrapText(true);
        Label ratingMessage = new Label();
        Label titleMessage = new Label();
        Label textMessage = new Label();
        // 字数统计只是普通的界面绑定，和校验无关。它让用户边写边知道还差多少，
        // 所以即使错误要等离开字段才显示，用户也不会摸不着头脑。
        Label count = new Label();
        count.textProperty().bind(Bindings.createStringBinding(
                () -> text.getText().strip().length() + " / " + MIN_LENGTH + " characters at least", text.textProperty()));

        validator = new RXValidator();
        // 星级评分的值是 Double，还没评分时是 null，Objects::isNull 表示"还没评分就报错"。
        // 校验器能检查任何有值属性的控件，不限于输入框。
        RXValueCheck<Double> ratingCheck = validator.check(rating.valueProperty())
                .errorIf(Objects::isNull, "Choose a rating");
        RXValueCheck<String> titleCheck = validator.check(title.textProperty())
                .errorIf(String::isBlank, "Give the review a title")
                .errorIf(value -> value.length() > 60, "Keep the title under 60 characters");
        RXValueCheck<String> textCheck = validator.check(text.textProperty())
                .errorIf(value -> value.strip().length() < MIN_LENGTH,
                        "Write at least " + MIN_LENGTH + " characters about what you liked or did not");

        // revealDelay：用户在字段里停止输入多久后，有问题就提示。默认是 1 秒；
        // Duration.ZERO 表示一改就提示；Duration.INDEFINITE 表示停顿多久都不提示，
        // 只在焦点离开字段或调用 validate() 时提示。这个设置对这个反馈管的所有字段都有效。
        // show(检查项, 字段, Label)：消息写进字段下方的 Label。
        feedback = new RXValidationFeedback()
                .revealDelay(Duration.INDEFINITE)
                .show(ratingCheck, rating, ratingMessage)
                .show(titleCheck, title, titleMessage)
                .show(textCheck, text, textMessage);

        Label result = new Label();
        Button post = new Button("Post review");
        post.setOnAction(event -> {
            // validate()：揭示所有检查项（不管用户有没有离开过字段），返回是否通过。
            if (validator.validate()) {
                result.setText("Review posted (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Type a few words in the review and pause: nothing is said while you are still "
                + "writing. Press Tab to leave the field, and the message appears under it.");
        hint.setWrapText(true);

        VBox page = new VBox(10.0, hint,
                new VBox(4.0, new Label("Rating"), rating, ratingMessage),
                new VBox(4.0, new Label("Title"), title, titleMessage),
                new VBox(4.0, new Label("Review"), text, count, textMessage),
                post, result);
        page.setPadding(new Insets(24.0));

        // 窗口打开时，第一个能获得焦点的控件（这里是星级评分）会自动获得焦点。
        // 所以用户第一次点别处时，焦点离开了星级评分，它就会提示 "Choose a rating"。
        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 560.0));
        stage.setTitle("Validation - Messages when leaving a field");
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
