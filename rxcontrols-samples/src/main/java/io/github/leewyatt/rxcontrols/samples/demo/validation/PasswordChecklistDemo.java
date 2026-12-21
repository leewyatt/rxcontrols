package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shows password requirements as a checklist that updates while the user types.
 *
 * <ul>
 *   <li>{@code reportAll()} reports every unmet requirement in one pass.</li>
 *   <li>Each message has a stable code that identifies its checklist row even if the
 *       displayed text changes.</li>
 *   <li>{@code messagesProperty()} contains all messages for the current input, even
 *       before they are revealed. The checklist updates on each keystroke. The field's
 *       error border appears after the user pauses or leaves the field.</li>
 * </ul>
 *
 * <p>The checklist explains the password requirements, so the password field uses
 * only its validation border. A label below the confirmation field shows mismatches.</p>
 */
public class PasswordChecklistDemo extends Application {

    private static final PseudoClass MET = PseudoClass.getPseudoClass("met");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        RXPasswordField password = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();
        Label confirmMessage = new Label();

        // Each requirement has a code and display text. LinkedHashMap preserves their order in the checklist.
        Map<String, String> requirements = new LinkedHashMap<>();
        requirements.put("length", "At least 10 characters");
        requirements.put("upper", "An uppercase letter");
        requirements.put("lower", "A lowercase letter");
        requirements.put("digit", "A digit");
        requirements.put("symbol", "A symbol, such as ! or #");

        validator = new RXValidator();
        // Run all rules so the checklist can show every unmet requirement. By default the first error stops the check.
        // Each rule returns null when satisfied, or an error from missing(...) with the requirement's code.
        // Use rule(...) for coded messages. The errorIf shortcut supplies only fixed text.
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .rule(text -> text.length() >= 10 ? null : missing(requirements, "length"))
                .rule(text -> text.chars().anyMatch(Character::isUpperCase) ? null : missing(requirements, "upper"))
                .rule(text -> text.chars().anyMatch(Character::isLowerCase) ? null : missing(requirements, "lower"))
                .rule(text -> text.chars().anyMatch(Character::isDigit) ? null : missing(requirements, "digit"))
                .rule(text -> text.chars().anyMatch(c -> !Character.isLetterOrDigit(c))
                        ? null : missing(requirements, "symbol"));
        // Compare both fields again whenever either value changes. The condition reads both values directly.
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .errorIf(() -> !confirm.getText().equals(password.getText()), "The passwords do not match");

        VBox checklist = new VBox();
        checklist.getStyleClass().add("checklist");
        Map<String, HBox> items = new LinkedHashMap<>();
        requirements.forEach((code, text) -> {
            Region icon = new Region();
            icon.getStyleClass().add("icon");
            RXSizing.lockToPrefSize(icon);
            HBox item = new HBox(icon, new Label(text));
            item.getStyleClass().add("requirement");
            items.put(code, item);
            checklist.getChildren().add(item);
        });

        // The checklist guides the user from the first keystroke. It reads messagesProperty(), which always
        // contains the current messages. Cards, icons and message labels use visibleMessagesProperty(),
        // which gets its contents when the check is revealed.
        // Refresh the rows on each change and once now for the initial values.
        passwordCheck.messagesProperty().addListener((obs, old, messages) -> tick(items, messages));
        tick(items, passwordCheck.getMessages());

        // The checklist explains the password errors, so turn off the hint card and icons but keep the border.
        // Passing a Label to show(...) directs the confirmation messages to that label.
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconVisible(false)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm, confirmMessage);

        Label result = new Label();
        result.getStyleClass().add("result");
        Button save = new Button("Change password");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            // Reveal every check and see whether the whole form passes now.
            if (validator.validate()) {
                result.setText("Password changed. (Nothing was sent.)");
            } else {
                result.setText("");
                // Focus the first field with an error.
                feedback.focusFirstBlocking(validator);
            }
        });

        VBox page = new VBox(ValidationDemoSupport.header("Password checklist",
                "Type a password and watch the list: each requirement is ticked off as soon as it is met."),
                ValidationDemoSupport.row("New password", password),
                checklist,
                new VBox(4.0, ValidationDemoSupport.row("Confirm password", confirm), confirmMessage),
                save, result);

        primaryStage.setScene(ValidationDemoSupport.scene(page, 400.0, 470.0));
        primaryStage.setTitle("RXValidator - Password Checklist");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // Release the feedback and validator when the form closes to remove their listeners.
        feedback.dispose();
        validator.dispose();
    }

    // A requirement is met when its code is absent from the current messages.
    private static void tick(Map<String, HBox> items, List<RXValidationMessage> messages) {
        Set<String> unmet = messages.stream().map(RXValidationMessage::code).collect(Collectors.toSet());
        items.forEach((code, item) -> item.pseudoClassStateChanged(MET, !unmet.contains(code)));
    }

    // The checklist uses a stable code so translating the message text does not affect the check marks.
    private static RXValidationMessage missing(Map<String, String> requirements, String code) {
        return RXValidationMessage.error(requirements.get(code)).withCode(code);
    }
}
