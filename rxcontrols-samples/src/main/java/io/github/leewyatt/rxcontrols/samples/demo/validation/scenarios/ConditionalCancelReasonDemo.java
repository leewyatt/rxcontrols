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
 * Uses {@code when} to require an explanation only when the user selects "Other" as the
 * reason for cancelling a subscription. Choosing a different reason hides the explanation
 * field and makes its check inapplicable.
 *
 * <p>A hint card to the right of the focused field shows its messages. Icons are disabled.</p>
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

        // This observable condition follows the selection and is true when the reason is "Other".
        BooleanBinding other = reason.valueProperty().isEqualTo(OTHER);

        validator = new RXValidator();
        // An empty selection has a null value, so Objects::isNull reports a missing reason.
        RXValueCheck<String> reasonCheck = validator.check(reason.valueProperty())
                .errorIf(Objects::isNull, "Choose a reason");
        // when(other) enables the check only while the condition is true. Otherwise the check is
        // NOT_APPLICABLE, produces no messages, and allows submission. Changing the condition
        // also reruns the check, so selecting "Other" immediately enables the rule.
        RXValueCheck<String> detailsCheck = validator.check(details.textProperty())
                .when(other)
                .errorIf(text -> text.strip().length() < 10, "Tell us in a few words (10 characters or more)");

        // iconVisible(false) leaves feedback to the hint card. RIGHT_START aligns the card with the
        // top of the field on its right. The default, BOTTOM_START, places it below the field.
        // If the right side is too narrow, the card tries the left, then the space below.
        // The scene leaves room beside the field to show the preferred placement.
        feedback = new RXValidationFeedback()
                .iconVisible(false)
                .hintCardPlacement(RXPlacement.RIGHT_START)
                .show(reasonCheck, reason)
                .show(detailsCheck, details);

        // The same condition controls the field's visibility here and its validation through when(other) above.
        VBox detailsRow = new VBox(4.0, new Label("What made you leave?"), details);
        detailsRow.visibleProperty().bind(other);
        detailsRow.managedProperty().bind(other);

        Label result = new Label();
        Button cancel = new Button("Cancel my subscription");
        cancel.setDefaultButton(true);
        cancel.setOnAction(event -> {
            // validate() reveals all checks and reports whether they pass. Inapplicable checks allow submission.
            if (validator.validate()) {
                result.setText("Subscription cancelled (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first field with an error to display its hint card on the right.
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
        // Dispose of the feedback and validator to release their field and input listeners.
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
