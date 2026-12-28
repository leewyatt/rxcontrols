package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXStep;
import io.github.leewyatt.rxcontrols.RXStepper;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Demo for {@link RXFormPane} in an {@link RXStepper}: a registration in two steps. The messages
 * stand under the inputs. The user name is checked by a pretend server when the step is left:
 * "alex" is taken, and an answer about a name that was changed in the meantime is ignored.
 */
public class RXFormPaneStepperDemo extends Application {

    private final RXValidator account = new RXValidator();
    private final RXValidator profile = new RXValidator();
    private final RXValidationFeedback accountFeedback = new RXValidationFeedback();
    private final RXValidationFeedback profileFeedback = new RXValidationFeedback();

    @Override
    public void start(Stage stage) {
        RXStep accountStep = new RXStep("Account", accountForm());
        accountStep.setValidation(RXStep.Validation.of(account, accountFeedback));
        RXStep profileStep = new RXStep("Profile", profileForm());
        profileStep.setValidation(RXStep.Validation.of(profile, profileFeedback));
        RXStepper stepper = new RXStepper(accountStep, profileStep);

        Button back = new Button("Back");
        back.disableProperty().bind(stepper.currentIndexProperty().isEqualTo(0).or(stepper.finishedProperty()));
        back.setOnAction(event -> stepper.previous());
        Button next = new Button();
        next.setDefaultButton(true);
        next.textProperty().bind(Bindings.when(stepper.currentIndexProperty().isEqualTo(1))
                .then("Register").otherwise("Next"));
        next.disableProperty().bind(stepper.finishedProperty());
        next.setOnAction(event -> stepper.next());
        Label state = new Label();
        state.textProperty().bind(Bindings.when(stepper.validatingProperty()).then("Checking the user name...")
                .otherwise(Bindings.when(stepper.finishedProperty()).then("Registered. (Nothing was sent.)")
                        .otherwise("")));
        HBox buttons = new HBox(8.0, back, next, state);
        buttons.setAlignment(Pos.CENTER_LEFT);

        BorderPane page = new BorderPane(stepper);
        page.setBottom(buttons);
        page.setPadding(new Insets(24.0));
        stage.setScene(new Scene(page, 520.0, 400.0));
        stage.setTitle("RXFormPane Stepper Demo");
        stage.show();
    }

    private RXFormPane accountForm() {
        RXTextField userName = new RXTextField();
        RXPasswordField password = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();
        RXFormItem userNameItem = required("User name", userName);
        userNameItem.setHelpText("Lowercase letters and digits.");
        RXFormItem passwordItem = required("Password", password);
        RXFormItem confirmItem = required("Repeat password", confirm);

        RXCheck userNameCheck = account.check(userName.textProperty())
                .errorIf(text -> !text.strip().matches("[a-z0-9]{3,}"),
                        "Use at least 3 lowercase letters or digits")
                .asyncRule(text -> isFree(text.strip()),
                        free -> free ? null : RXValidationMessage.error("This name is taken"))
                .asyncOnDemand();
        RXCheck passwordCheck = account.check(password.textProperty())
                .errorIf(text -> text.length() < 8, "Use at least 8 characters");
        RXCheck confirmCheck = account.check(password.textProperty(), confirm.textProperty())
                .errorIf(() -> !confirm.getText().equals(password.getText()), "The passwords do not match");
        accountFeedback.show(userNameCheck, userName, userNameItem)
                .show(passwordCheck, password, passwordItem)
                .show(confirmCheck, confirm, confirmItem);
        return new RXFormPane(userNameItem, passwordItem, confirmItem);
    }

    private RXFormPane profileForm() {
        RXTextField fullName = new RXTextField();
        RXSelectBox<String> country = new RXSelectBox<>();
        country.getItems().setAll(List.of("Austria", "France", "Germany", "Italy", "Spain"));
        CheckBox terms = new CheckBox("I accept the terms");
        RXFormItem fullNameItem = required("Full name", fullName);
        RXFormItem countryItem = required("Country", country);
        RXFormItem termsItem = new RXFormItem(null, terms);

        RXCheck fullNameCheck = profile.check(fullName.textProperty())
                .errorIf(String::isBlank, "Enter your name");
        RXCheck countryCheck = profile.check(country.getSelectionModel().selectedItemProperty())
                .errorIf(Objects::isNull, "Choose a country");
        RXCheck termsCheck = profile.check(terms.selectedProperty())
                .errorIf(accepted -> !accepted, "Accept the terms to register");
        profileFeedback.show(fullNameCheck, fullName, fullNameItem)
                .show(countryCheck, country, countryItem)
                .show(termsCheck, terms, termsItem);
        return new RXFormPane(fullNameItem, countryItem, termsItem);
    }

    private static RXFormItem required(String label, Node content) {
        RXFormItem item = new RXFormItem(label, content);
        item.setRequired(true);
        return item;
    }

    // Answers after a moment, on another thread, like a real server.
    private static CompletableFuture<Boolean> isFree(String name) {
        return CompletableFuture.supplyAsync(() -> !"alex".equals(name),
                CompletableFuture.delayedExecutor(1500, TimeUnit.MILLISECONDS));
    }

    @Override
    public void stop() {
        accountFeedback.dispose();
        profileFeedback.dispose();
        account.dispose();
        profile.dispose();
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
