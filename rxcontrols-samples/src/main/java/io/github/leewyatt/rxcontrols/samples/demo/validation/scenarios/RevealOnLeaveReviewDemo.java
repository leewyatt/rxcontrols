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
 * Messages only after the user leaves a field: a product review whose text
 * needs some length, where an error after every pause in typing would nag.
 * {@code revealDelay(Duration.INDEFINITE)} turns the pause off, so a field
 * says what is wrong when the focus leaves it or the review is posted.
 * Messages are written in labels under the fields.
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
        Label count = new Label();
        count.textProperty().bind(Bindings.createStringBinding(
                () -> text.getText().strip().length() + " / " + MIN_LENGTH + " characters at least", text.textProperty()));

        validator = new RXValidator();
        RXValueCheck<Double> ratingCheck = validator.check(rating.valueProperty())
                .rule(Objects::nonNull, "Choose a rating");
        RXValueCheck<String> titleCheck = validator.check(title.textProperty())
                .rule(value -> !value.isBlank(), "Give the review a title")
                .rule(value -> value.length() <= 60, "Keep the title under 60 characters");
        RXValueCheck<String> textCheck = validator.check(text.textProperty())
                .rule(value -> value.strip().length() >= MIN_LENGTH,
                        "Write at least " + MIN_LENGTH + " characters about what you liked or did not");

        feedback = new RXValidationFeedback()
                .revealDelay(Duration.INDEFINITE)
                .show(ratingCheck, rating, ratingMessage)
                .show(titleCheck, title, titleMessage)
                .show(textCheck, text, textMessage);

        Label result = new Label();
        Button post = new Button("Post review");
        post.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Review posted (nothing was sent)");
            } else {
                result.setText("");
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

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 560.0));
        stage.setTitle("Validation - Messages when leaving a field");
        stage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
