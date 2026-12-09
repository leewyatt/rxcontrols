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
 * A form used again and again: guests are added to a list one after another.
 * After each guest the fields are cleared and {@code reset()} hides the
 * messages again, so the empty form does not greet the next entry with
 * errors. An address already on the list is refused: the check also depends
 * on the list. The default feedback (hint card and icons) is used.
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
                .rule(text -> !text.isBlank(), "Enter the guest's name");
        RXValueCheck<String> emailCheck = validator.check(email.textProperty())
                .dependsOn(guests)
                .rule(text -> !text.isBlank(), "Enter the guest's email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com")
                .rule(text -> guests.stream().noneMatch(guest -> guest.endsWith("<" + normalized(text) + ">")),
                        "This guest is on the list already");

        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(emailCheck, email);

        Button add = new Button("Add");
        add.setDefaultButton(true);
        add.setOnAction(event -> {
            if (!validator.validate()) {
                feedback.focusFirstBlocking(validator);
                return;
            }
            guests.add(name.getText().strip() + " <" + normalized(email.getText()) + ">");
            // Clear first, then reset: a change made after reset() counts as
            // the user's typing.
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
        feedback.dispose();
        validator.dispose();
    }

    private static String normalized(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
