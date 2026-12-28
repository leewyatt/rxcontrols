package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSmoothScrollSupport;
import io.github.leewyatt.rxcontrols.RXSmoothScroller;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Application;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Demo for an {@link RXFormPane} whose fields come and go: a company has two fields more than a
 * person, and contacts are added, moved and removed. The messages stay with their contact, a
 * field that is not shown is not checked, and adding a contact and removing it again leaves
 * nothing to save.
 */
public class RXFormPaneContactsDemo extends Application {

    private enum Kind {
        PERSON, COMPANY
    }

    private record ContactData(String name, String phone) {
    }

    private final RXFormPane form = new RXFormPane();
    private final RXSegmentedControl<Kind> kind = new RXSegmentedControl<>(
            RXSegmentedItem.of(Kind.PERSON, "Person"), RXSegmentedItem.of(Kind.COMPANY, "Company"));
    private final RXTextField name = new RXTextField("Lee");
    private final RXTextField company = new RXTextField();
    private final RXTextField taxNumber = new RXTextField();
    // The list also reports what is typed into a contact.
    private final ObservableList<Contact> contacts = FXCollections.observableArrayList(
            contact -> new Observable[] {contact.name.textProperty(), contact.phone.textProperty()});

    private final RXValidator validator = new RXValidator();
    private final RXValidationFeedback feedback = new RXValidationFeedback();
    private final RXChangeTracker changes = new RXChangeTracker();
    private RXSmoothScroller scroller;

    @Override
    public void start(Stage stage) {
        kind.setValue(Kind.PERSON);
        BooleanBinding forCompany = Bindings.equal(kind.valueProperty(), Kind.COMPANY);
        RXFormItem nameItem = required("Customer name", name);
        RXFormItem companyItem = required("Company name", company);
        RXFormItem taxItem = required("Tax number", taxNumber);
        taxItem.setHelpText("Two letters and nine digits. DE000000000 is unknown to the server.");
        for (RXFormItem item : List.of(companyItem, taxItem)) {
            item.visibleProperty().bind(forCompany);
            item.managedProperty().bind(forCompany);
        }

        RXCheck nameCheck = validator.check(name.textProperty())
                .errorIf(String::isBlank, "Enter the name of the customer");
        // Checked for a company only. An answer that comes after the switch to a person is dropped.
        RXCheck companyCheck = validator.check(company.textProperty())
                .errorIf(String::isBlank, "Enter the name of the company")
                .when(forCompany);
        RXCheck taxCheck = validator.check(taxNumber.textProperty())
                .errorIf(text -> !text.strip().matches("[A-Z]{2}\\d{9}"), "Write it like DE123456789")
                .asyncRule(text -> isKnown(text.strip()),
                        known -> known ? null : RXValidationMessage.error("The server does not know this number"))
                .when(forCompany);
        feedback.pendingText("Checking...")
                .show(nameCheck, name, nameItem)
                .show(companyCheck, company, companyItem)
                .show(taxCheck, taxNumber, taxItem);

        // The company fields count for a company only: they come before the kind, so that a
        // reset writes them while they still count.
        changes.track(() -> forCompany.get() ? company.getText() : "", company::setText,
                company.textProperty(), forCompany);
        changes.track(() -> forCompany.get() ? taxNumber.getText() : "", taxNumber::setText,
                taxNumber.textProperty(), forCompany);
        changes.track(kind.valueProperty());
        changes.track(name.textProperty());
        // Compared by what is in the contacts, not by which rows are shown.
        changes.track(this::readContacts, this::writeContacts, contacts);

        Button add = new Button("Add contact");
        add.setOnAction(event -> {
            Contact contact = new Contact("", "");
            contacts.add(contact);
            contact.name.requestFocus();
        });
        form.getChildren().addAll(new RXFormItem("Kind", kind), nameItem, companyItem, taxItem,
                new Separator(), new RXFormItem(null, add));
        contacts.addListener((ListChangeListener<Contact>) change -> showContacts());
        writeContacts(List.of(new ContactData("Ann", "030 1234"), new ContactData("Ann", "030 5678")));
        changes.accept();

        ScrollPane scrollPane = new ScrollPane(form);
        scrollPane.setFitToWidth(true);
        form.setPadding(new Insets(24.0));
        scroller = RXSmoothScrollSupport.install(scrollPane);

        Label result = new Label();
        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.disableProperty().bind(changes.dirtyProperty().not());
        save.setOnAction(event -> validator.validate(outcome -> {
            if (outcome == RXValidationOutcome.PASSED) {
                changes.accept();
                result.setText("Saved. (Nothing was sent.)");
            } else if (outcome != RXValidationOutcome.SUPERSEDED) {
                result.setText("");
                showFirstBlocking();
            }
        }));
        Button reset = new Button("Reset");
        reset.disableProperty().bind(changes.dirtyProperty().not());
        reset.setOnAction(event -> {
            changes.reset();
            validator.reset();
        });
        HBox buttons = new HBox(8.0, save, reset, result);
        buttons.setAlignment(Pos.CENTER_LEFT);
        buttons.setPadding(new Insets(12.0, 24.0, 12.0, 24.0));
        BorderPane page = new BorderPane(scrollPane);
        page.setBottom(buttons);
        stage.setScene(new Scene(page, 560.0, 440.0));
        stage.setTitle("RXFormPane Contacts Demo");
        stage.show();
    }

    // The contacts in the order they are shown in, which is not the order their checks were added
    // in once a contact has been moved.
    private void showFirstBlocking() {
        if (!feedback.focusFirstBlocking(validator)) {
            for (Contact contact : contacts) {
                if (contact.feedback.focusFirstBlocking(contact.validator)) {
                    break;
                }
            }
        }
        // The messages have just moved the fields below them. New messages have no height
        // before their styles are applied.
        form.getScene().getRoot().applyCss();
        form.getScene().getRoot().layout();
        scroller.scrollTo(form.getScene().getFocusOwner());
    }

    // ==================== Contacts ====================

    private List<ContactData> readContacts() {
        return contacts.stream()
                .map(contact -> new ContactData(contact.name.getText(), contact.phone.getText()))
                .toList();
    }

    private void writeContacts(List<ContactData> data) {
        List<Contact> former = List.copyOf(contacts);
        contacts.setAll(data.stream().map(contact -> new Contact(contact.name(), contact.phone())).toList());
        former.forEach(Contact::dispose);
    }

    private void showContacts() {
        List<Node> items = new ArrayList<>(form.getChildren());
        items.removeIf(item -> item.getUserData() instanceof Contact);
        for (int i = 0; i < contacts.size(); i++) {
            Contact contact = contacts.get(i);
            contact.item.setLabel("Contact " + (i + 1));
            contact.up.setDisable(i == 0);
            // Before the button that adds a contact.
            items.add(items.size() - 1, contact.item);
        }
        if (!items.equals(form.getChildren())) {
            form.getChildren().setAll(items);
        }
    }

    private final class Contact {

        private final RXTextField name;
        private final RXTextField phone;
        private final Button up = new Button("Up");
        private final RXFormItem item;
        private final RXValidator validator = new RXValidator();
        private final RXValidationFeedback feedback = new RXValidationFeedback();

        private Contact(String initialName, String initialPhone) {
            name = new RXTextField(initialName);
            name.setPromptText("Name");
            phone = new RXTextField(initialPhone);
            phone.setPromptText("Phone");
            HBox.setHgrow(name, Priority.ALWAYS);
            HBox.setHgrow(phone, Priority.ALWAYS);
            up.setMinWidth(Region.USE_PREF_SIZE);
            up.setOnAction(event -> {
                int index = contacts.indexOf(this);
                List<Contact> moved = new ArrayList<>(contacts);
                moved.remove(index);
                moved.add(index - 1, this);
                contacts.setAll(moved);
            });
            Button remove = new Button("Remove");
            remove.setMinWidth(Region.USE_PREF_SIZE);
            remove.setOnAction(event -> {
                contacts.remove(this);
                dispose();
            });
            HBox row = new HBox(8.0, name, phone, up, remove);
            row.setAlignment(Pos.BASELINE_LEFT);
            item = new RXFormItem(null, row);
            item.setUserData(this);

            // Both inputs report in the same place, under the row.
            RXCheck nameCheck = validator.check(name.textProperty())
                    .errorIf(String::isBlank, "Enter a name");
            RXCheck phoneCheck = validator.check(phone.textProperty())
                    .errorIf(text -> !text.strip().matches("[+0-9][0-9 ]{3,}"), "Enter a phone number");
            feedback.show(nameCheck, name, item).show(phoneCheck, phone, item);
            RXFormPaneContactsDemo.this.validator.include(validator);
        }

        // Leaves the validator of the form, too.
        private void dispose() {
            feedback.dispose();
            validator.dispose();
        }
    }

    // ==================== Support ====================

    private static RXFormItem required(String label, Node content) {
        RXFormItem item = new RXFormItem(label, content);
        item.setRequired(true);
        return item;
    }

    // Answers after a moment, on another thread, like a real server.
    private static CompletableFuture<Boolean> isKnown(String number) {
        return CompletableFuture.supplyAsync(() -> !number.endsWith("000000000"),
                CompletableFuture.delayedExecutor(1500, TimeUnit.MILLISECONDS));
    }

    @Override
    public void stop() {
        changes.dispose();
        contacts.forEach(Contact::dispose);
        feedback.dispose();
        validator.dispose();
        scroller.dispose();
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
