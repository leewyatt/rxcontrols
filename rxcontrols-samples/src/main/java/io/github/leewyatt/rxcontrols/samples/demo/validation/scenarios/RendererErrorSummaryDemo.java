package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Uses a custom renderer to collect problems at the top of a library card application.
 * Each message is a link that moves focus to the corresponding field.
 *
 * <p>Feedback normally displays messages in hint cards, icons, or labels.
 * With {@code show(check, field, renderer)}, it passes the visible messages to the
 * renderer whenever that field's list changes. The application decides how to display
 * them. Fields still receive their usual error borders.</p>
 */
public class RendererErrorSummaryDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern PHONE_DIGITS = Pattern.compile("\\d{7,15}");

    // A renderer receives messages for one field at a time. Keep each field's current list
    // so the summary can display all fields together.
    private final Map<Node, List<RXValidationMessage>> problems = new LinkedHashMap<>();
    private final VBox summaryLinks = new VBox(2.0);
    private final VBox summary = new VBox(6.0);

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField name = new TextField();
        DatePicker birthDate = new DatePicker();
        birthDate.setMaxWidth(Double.MAX_VALUE);
        TextField email = new TextField();
        TextField phone = new TextField();
        phone.setPromptText("Optional");
        CheckBox rules = new CheckBox("I have read the library rules");

        // Insert the fields into the LinkedHashMap in form order. The summary then follows the
        // form regardless of which field reports first.
        for (Node field : List.of(name, birthDate, email, phone, rules)) {
            problems.put(field, List.of());
        }

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter your full name");
        // The second rule runs only when a date has been selected, so date is non-null here.
        RXValueCheck<LocalDate> birthDateCheck = validator.check(birthDate.valueProperty())
                .errorIf(Objects::isNull, "Enter your date of birth")
                .errorIf(date -> date.isAfter(LocalDate.now().minusYears(5)), "Children under 5 get their card at the desk");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter your email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an email address such as ann@example.com");
        // This field is optional. Check its format only when it contains text.
        RXValueCheck<String> phoneCheck = validator.check(phone.textProperty())
                .errorIf(text -> !text.isBlank() && !PHONE_DIGITS.matcher(text.replaceAll("[\\s()+-]", "")).matches(),
                        "Enter a phone number of 7 to 15 digits, or leave it empty");
        RXValueCheck<Boolean> rulesCheck = validator.check(rules.selectedProperty())
                .errorIf(selected -> !selected, "Confirm that you have read the library rules");

        // The renderer passed to show(check, field, renderer) receives the field's visible
        // messages. Its list is empty until the check is revealed and becomes empty again when
        // the problem is fixed. The summary stays hidden on an untouched form, and correcting
        // a field removes its entry.
        feedback = new RXValidationFeedback()
                .show(nameCheck, name, messages -> showProblems(name, messages))
                .show(birthDateCheck, birthDate, messages -> showProblems(birthDate, messages))
                .show(emailCheck, email, messages -> showProblems(email, messages))
                .show(phoneCheck, phone, messages -> showProblems(phone, messages))
                .show(rulesCheck, rules, messages -> showProblems(rules, messages));

        Label summaryTitle = new Label("There is a problem");
        summaryTitle.setStyle("-fx-font-weight: bold;");
        summary.getChildren().addAll(summaryTitle, summaryLinks);
        summary.setPadding(new Insets(10.0));
        summary.setStyle("-fx-border-color: -rx-danger; -fx-border-width: 0 0 0 4;");
        summary.setVisible(false);
        summary.setManaged(false);

        Label result = new Label();
        Button apply = new Button("Apply for a card");
        apply.setDefaultButton(true);
        apply.setOnAction(event -> {
            // validate() reveals all checks so the summary includes every field's current messages.
            if (validator.validate()) {
                result.setText("Application sent (nothing was sent)");
            } else {
                result.setText("");
                // Focus the first field with an error.
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Apply for a card with empty fields: the summary at the top lists every "
                + "problem. Click a line to go to its field; a line goes away when its field is fixed.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, summary,
                new VBox(4.0, new Label("Full name"), name),
                new VBox(4.0, new Label("Date of birth"), birthDate),
                new VBox(4.0, new Label("Email"), email),
                new VBox(4.0, new Label("Phone"), phone),
                rules, apply, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 640.0));
        stage.setTitle("Validation - Error summary from a renderer");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator. Feedback sends each renderer a final empty list.
        feedback.dispose();
        validator.dispose();
    }

    // Stores one field's messages and rebuilds the summary in form order. Each message is
    // a link that focuses its field. The summary is hidden when no messages remain.
    private void showProblems(Node field, List<RXValidationMessage> messages) {
        problems.put(field, messages);
        summaryLinks.getChildren().clear();
        problems.forEach((node, list) -> {
            for (RXValidationMessage message : list) {
                Hyperlink link = new Hyperlink(message.text());
                link.setOnAction(event -> node.requestFocus());
                summaryLinks.getChildren().add(link);
            }
        });
        boolean any = !summaryLinks.getChildren().isEmpty();
        summary.setVisible(any);
        summary.setManaged(any);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
