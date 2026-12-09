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
 * A field that is checked only under a condition ({@code when}): a
 * cancellation form asks for a reason, and only the reason "Other" requires a
 * few words of explanation. While another reason is chosen, the explanation is
 * hidden and its check does not apply. The messages appear in a hint card to
 * the right of the focused field, with no icons.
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

        BooleanBinding other = reason.valueProperty().isEqualTo(OTHER);

        validator = new RXValidator();
        RXValueCheck<String> reasonCheck = validator.check(reason.valueProperty())
                .rule(Objects::nonNull, "Choose a reason");
        RXValueCheck<String> detailsCheck = validator.check(details.textProperty())
                .when(other)
                .rule(text -> text.strip().length() >= 10, "Tell us in a few words (10 characters or more)");

        feedback = new RXValidationFeedback()
                .iconVisible(false)
                .hintCardPlacement(RXPlacement.RIGHT_START)
                .show(reasonCheck, reason)
                .show(detailsCheck, details);

        VBox detailsRow = new VBox(4.0, new Label("What made you leave?"), details);
        detailsRow.visibleProperty().bind(other);
        detailsRow.managedProperty().bind(other);

        Label result = new Label();
        Button cancel = new Button("Cancel my subscription");
        cancel.setDefaultButton(true);
        cancel.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("Subscription cancelled (nothing was sent)");
            } else {
                result.setText("");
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
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
