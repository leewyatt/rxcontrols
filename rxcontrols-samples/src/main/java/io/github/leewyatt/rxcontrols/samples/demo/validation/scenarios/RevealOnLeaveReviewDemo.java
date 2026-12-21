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
 * Delays messages in a product review form until the user leaves a field or submits the review.
 *
 * <p>By default, a one-second pause in typing can reveal a problem. Someone composing a
 * review may pause often, so showing the 40-character minimum after each pause would
 * interrupt them. {@code revealDelay(Duration.INDEFINITE)} lets them pause as long as
 * they like. Leaving the field or clicking Post review reveals its messages in the
 * label below.</p>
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
        // The character count is an ordinary UI binding, independent of validation. It lets
        // the user track their progress before leaving the field reveals a length error.
        Label count = new Label();
        count.textProperty().bind(Bindings.createStringBinding(
                () -> text.getText().strip().length() + " / " + MIN_LENGTH + " characters at least", text.textProperty()));

        validator = new RXValidator();
        // The rating is a Double and stays null until the user chooses a rating. Objects::isNull
        // detects that missing choice. A validator can check any control with an observable value.
        RXValueCheck<Double> ratingCheck = validator.check(rating.valueProperty())
                .errorIf(Objects::isNull, "Choose a rating");
        RXValueCheck<String> titleCheck = validator.check(title.textProperty())
                .errorIf(String::isBlank, "Give the review a title")
                .errorIf(value -> value.length() > 60, "Keep the title under 60 characters");
        RXValueCheck<String> textCheck = validator.check(text.textProperty())
                .errorIf(value -> value.strip().length() < MIN_LENGTH,
                        "Write at least " + MIN_LENGTH + " characters about what you liked or did not");

        // revealDelay applies to every field managed by this feedback instance. The default
        // reveals problems after one second of inactivity. Duration.ZERO reveals them on edit;
        // Duration.INDEFINITE waits for focus to leave the field or for validate() to be called.
        // show(check, field, label) sends messages to the label below the field.
        feedback = new RXValidationFeedback()
                .revealDelay(Duration.INDEFINITE)
                .show(ratingCheck, rating, ratingMessage)
                .show(titleCheck, title, titleMessage)
                .show(textCheck, text, textMessage);

        Label result = new Label();
        Button post = new Button("Post review");
        post.setOnAction(event -> {
            // validate() reveals every check, including fields the user has never left, and returns whether the form passes.
            if (validator.validate()) {
                result.setText("Review posted (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first field with an error.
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

        // When the window opens, the rating gets focus as the first focusable control. Clicking
        // elsewhere therefore reveals "Choose a rating" if the user has left it empty.
        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 560.0));
        stage.setTitle("Validation - Messages when leaving a field");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator to release their field and input listeners.
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
