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
 * A new-password form whose requirements are a live checklist. The password
 * check reports every unmet requirement at once ({@code reportAll}) and each
 * message carries a code. The checklist reads the check's {@code messages},
 * which always describe the current input, so it follows every key; the
 * field's frame waits until the user stops typing or leaves the field, as the
 * feedback does for every field. The feedback writes no text of its own here, and the confirmation
 * writes its message to a label under the field.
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

        Map<String, String> requirements = new LinkedHashMap<>();
        requirements.put("length", "At least 10 characters");
        requirements.put("upper", "An uppercase letter");
        requirements.put("lower", "A lowercase letter");
        requirements.put("digit", "A digit");
        requirements.put("symbol", "A symbol, such as ! or #");

        validator = new RXValidator();
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .rule(text -> text.length() >= 10 ? null : missing(requirements, "length"))
                .rule(text -> text.chars().anyMatch(Character::isUpperCase) ? null : missing(requirements, "upper"))
                .rule(text -> text.chars().anyMatch(Character::isLowerCase) ? null : missing(requirements, "lower"))
                .rule(text -> text.chars().anyMatch(Character::isDigit) ? null : missing(requirements, "digit"))
                .rule(text -> text.chars().anyMatch(c -> !Character.isLetterOrDigit(c))
                        ? null : missing(requirements, "symbol"));
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .rule(() -> confirm.getText().equals(password.getText())
                        ? null : RXValidationMessage.error("The passwords do not match"));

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

        // The checklist is guidance, so it shows the messages before the
        // field is left.
        passwordCheck.messagesProperty().addListener((obs, old, messages) -> tick(items, messages));
        tick(items, passwordCheck.getMessages());

        // The checklist says what the password needs, so the form shows no
        // hint card and no icons; the fields still get their frames.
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
            if (validator.validate()) {
                result.setText("Password changed. (Nothing was sent.)");
            } else {
                result.setText("");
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
        feedback.dispose();
        validator.dispose();
    }

    private static void tick(Map<String, HBox> items, List<RXValidationMessage> messages) {
        Set<String> unmet = messages.stream().map(RXValidationMessage::code).collect(Collectors.toSet());
        items.forEach((code, item) -> item.pseudoClassStateChanged(MET, !unmet.contains(code)));
    }

    private static RXValidationMessage missing(Map<String, String> requirements, String code) {
        return RXValidationMessage.error(requirements.get(code)).withCode(code);
    }
}
