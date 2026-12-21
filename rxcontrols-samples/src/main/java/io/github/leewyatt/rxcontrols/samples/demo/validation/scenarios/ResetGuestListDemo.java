package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reuses a form to add guests to a list, one at a time.
 *
 * <p>After adding a guest, the form clears its fields and calls {@code reset()} to hide
 * the messages. The next guest can start with empty fields and no visible errors.</p>
 *
 * <p>The form rejects an email address already on the guest list. The email check uses
 * {@code dependsOn} to watch the list as well as the email text. Feedback uses the
 * default hint card and icons.</p>
 */
public class ResetGuestListDemo extends Application {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        ObservableList<String> guests = FXCollections.observableArrayList();
        RXTextField name = new RXTextField();
        name.setPromptText("Name");
        RXTextField email = new RXTextField();
        email.setPromptText("Email");

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter the guest's name");
        // dependsOn accepts any Observable, including this ObservableList. Adding a guest reruns
        // the email rules. The third rule looks for an existing address using a case-insensitive comparison.
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .dependsOn(guests)
                .errorIf(String::isBlank, "Enter the guest's email address")
                .errorIf(text -> !EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com")
                .errorIf(text -> guests.stream().anyMatch(guest -> guest.endsWith("<" + normalized(text) + ">")),
                        "This guest is on the list already");

        // Default feedback shows messages in the hint card that follows focus and in each field icon's tooltip.
        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(emailCheck, email);

        Button add = new Button("Add");
        // Making Add the default button lets the user submit by pressing Enter in either field.
        add.setDefaultButton(true);
        add.setOnAction(event -> {
            // validate() reveals all checks. If a field has an error, focus it and skip adding the guest.
            if (!validator.validate()) {
                feedback.focusFirstBlocking(validator);
                return;
            }
            guests.add(name.getText().strip() + " <" + normalized(email.getText()) + ">");
            // Clear the inputs first, reset feedback, then move focus.
            // Clearing a focused field counts as an edit and can schedule a required-field message
            // after a one-second pause. Calling reset() afterwards cancels it. Clearing after reset()
            // would schedule the message again.
            // reset() hides messages for every check. The rules still evaluate both empty fields as
            // invalid, but the form looks untouched.
            // Finally, return focus to the name field. The first focus loss after reset() does not
            // reveal the field that held focus during the reset. This keeps the newly cleared email
            // field from turning red when the user submitted it with Enter.
            name.clear();
            email.clear();
            validator.reset();
            name.requestFocus();
        });

        HBox.setHgrow(name, Priority.ALWAYS);
        HBox.setHgrow(email, Priority.ALWAYS);
        HBox entry = new HBox(8.0, name, email, add);
        entry.setAlignment(Pos.CENTER_LEFT);

        ListView<String> list = new ListView<>(guests);
        list.setPlaceholder(new Label("No guests yet"));
        VBox.setVgrow(list, Priority.ALWAYS);

        Label hint = new Label("Add a guest with Enter: the fields clear and stay quiet for the next one. "
                + "Adding the same address twice is refused.");
        hint.setWrapText(true);
        hint.setMinHeight(Region.USE_PREF_SIZE);

        VBox page = new VBox(12.0, hint, entry, list);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 520.0, 420.0));
        stage.setTitle("Validation - Reset after each entry");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator to release their listeners on the fields, inputs, and guest list.
        feedback.dispose();
        validator.dispose();
    }

    // Trim surrounding whitespace and use lowercase for case-insensitive email comparisons.
    private static String normalized(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
