package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXDialogs;
import io.github.leewyatt.rxcontrols.RXIntegerField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.Snapshot;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.TrackedValue;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Compact demo for {@link RXFormPane} together with {@link RXChangeTracker}: a page that edits a
 * customer. The labels line up and move above the inputs in a narrow window. The save button waits
 * for an edit, and goes back to waiting when the edit is taken back. A save takes two seconds:
 * what is edited in the meantime is kept, and the server writes the name in capitals.
 */
public class RXFormPaneDemo extends Application {

    private record Customer(String name, String email, Integer age, List<String> tags) {
    }

    // What the pretend server has stored.
    private final Map<Integer, Customer> customers = new HashMap<>(Map.of(
            101, new Customer("Lee", "lee@example.com", 28, List.of("A", "B")),
            102, new Customer("Ann", "ann@example.com", 41, List.of())));

    private final RXTextField name = new RXTextField();
    private final RXTextField email = new RXTextField();
    private final RXIntegerField age = new RXIntegerField();
    private final RXChipInput<String> tags = new RXChipInput<>();

    private final RXValidator validator = new RXValidator();
    private final RXValidationFeedback feedback = new RXValidationFeedback();
    private final RXChangeTracker changes = new RXChangeTracker();
    private int shown;

    @Override
    public void start(Stage stage) {
        RXFormItem nameItem = new RXFormItem("Name", name);
        nameItem.setRequired(true);
        RXFormItem emailItem = new RXFormItem("Email", email);
        emailItem.setRequired(true);
        RXFormItem ageItem = new RXFormItem("Age", age);
        age.setMaxWidth(80.0);
        RXFormItem tagsItem = new RXFormItem("Tags", tags);
        tagsItem.setHelpText("Press Enter after each tag.");
        RXFormPane form = new RXFormPane(nameItem, emailItem, ageItem, tagsItem);

        RXCheck nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter a name");
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(text -> !text.strip().matches("[^@\\s]+@[^@\\s]+"), "Enter an address such as ann@example.com");
        RXCheck ageCheck = validator.check(age.valueProperty())
                .errorIf(Objects::isNull, "Enter the age")
                .errorIf(value -> value < 18, "Customers have to be 18 or older");
        feedback.show(nameCheck, name, nameItem)
                .show(emailCheck, email, emailItem)
                .show(ageCheck, age, ageItem);

        TrackedValue<String> trackedName = changes.track(name.textProperty());
        changes.track(email.textProperty());
        // With the field, a number that is still being typed counts too.
        changes.track(age.valueProperty(), age);
        changes.trackList(tags.getChips());

        RXTaskButton save = new RXTaskButton("Save");
        save.setDefaultButton(true);
        save.disableProperty().bind(changes.dirtyProperty().not());
        Button reset = new Button("Reset");
        reset.disableProperty().bind(changes.dirtyProperty().not());
        reset.setOnAction(event -> {
            changes.reset();
            validator.reset();
        });
        Button other = new Button("Other customer");
        Label title = new Label();
        title.setStyle("-fx-font-size: 1.333333em; -fx-font-weight: bold;");

        save.setOnAction(event -> {
            // Takes over a number that is still being typed.
            save.requestFocus();
            if (!validator.validate()) {
                // The check mark of the save before.
                save.resetFeedback();
                feedback.focusFirstBlocking(validator);
                return;
            }
            int id = shown;
            Snapshot sent = changes.snapshot();
            RXTaskButton.Run run = save.start();
            store(new Customer(name.getText(), email.getText(), age.getValue(), List.copyOf(tags.getChips())))
                    .whenCompleteAsync((stored, failure) -> {
                        if (failure != null) {
                            run.fail();
                            return;
                        }
                        run.succeed();
                        customers.put(id, stored);
                        // False when the form shows another customer by now.
                        if (changes.accept(sent)) {
                            trackedName.adopt(stored.name());
                        }
                    }, Platform::runLater);
        });
        other.setOnAction(event -> {
            int next = shown == 101 ? 102 : 101;
            if (!changes.isDirty()) {
                load(next, title);
                return;
            }
            RXDialogs.confirm(other, "Leave this customer?", "The changes in this form are not saved yet.")
                    .thenAccept(button -> {
                        if (button == ButtonType.OK) {
                            load(next, title);
                        }
                    });
        });

        // Without a label: the buttons line up with the inputs.
        form.getChildren().add(new RXFormItem(null, new FlowPane(8.0, 8.0, save, reset, other)));

        VBox page = new VBox(20.0, title, form);
        page.setPadding(new Insets(24.0));
        load(101, title);
        stage.setScene(new Scene(new RXOverlayPane(page), 480.0, 380.0));
        stage.setTitle("RXFormPane Demo");
        stage.show();
    }

    private void load(int id, Label title) {
        Customer customer = customers.get(id);
        shown = id;
        // Takes back a text that is still being typed.
        changes.reset();
        title.setText("Customer " + id);
        name.setText(customer.name());
        email.setText(customer.email());
        age.setValue(customer.age());
        tags.clearInput();
        tags.getChips().setAll(customer.tags());
        // These values are the ones to compare with from now on.
        changes.accept();
        validator.reset();
    }

    // Answers after a moment, on another thread, like a real server.
    private static CompletableFuture<Customer> store(Customer customer) {
        return CompletableFuture.supplyAsync(() -> new Customer(customer.name().strip().toUpperCase(Locale.ROOT),
                        customer.email(), customer.age(), customer.tags()),
                CompletableFuture.delayedExecutor(2, TimeUnit.SECONDS));
    }

    @Override
    public void stop() {
        changes.dispose();
        feedback.dispose();
        validator.dispose();
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
