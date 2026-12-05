package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * A sign-up form whose username is checked by a slow server. {@code switchMapAsync} waits for a typing pause and
 * drops the verdict on an outdated name; {@code onErrorReturn} turns a failed check into a verdict of its own;
 * {@code startWith} supplies the verdict for the untouched field, so that {@code combineLatest} can work out the
 * form state before the first check. The button is enabled only while every field passes and no check is running.
 */
public class SignUpFormDemo extends Application {

    private static final int MIN_USERNAME_LENGTH = 3;
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final double FAILURE_RATE = 0.1;
    private static final Set<String> TAKEN_USERNAMES = Set.of(
            "admin", "alice", "bob", "charlie", "david", "demo", "guest", "jane", "john", "root", "test", "user");

    private enum Verdict {
        EMPTY, TOO_SHORT, AVAILABLE, TAKEN, CHECK_FAILED
    }

    private enum Check {
        EMPTY, INVALID, VALID
    }

    private record FormState(boolean checking, Verdict username, Check email, Check password) {

        boolean ready() {
            return !checking && username == Verdict.AVAILABLE && email == Check.VALID && password == Check.VALID;
        }
    }

    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        BooleanProperty checking = new SimpleBooleanProperty();
        RXCircularProgressIndicator busyIndicator = new RXCircularProgressIndicator(-1);
        busyIndicator.getStyleClass().add("busy-indicator");
        RXSizing.lockToPrefSize(busyIndicator);
        busyIndicator.visibleProperty().bind(checking);

        RXMaterialTextField usernameField = new RXMaterialTextField();
        usernameField.setLabelText("Username");
        usernameField.setTrailing(busyIndicator);
        RXMaterialTextField emailField = new RXMaterialTextField();
        emailField.setLabelText("Email");
        emailField.setErrorText("Enter an address such as ann@example.com");
        RXMaterialPasswordField passwordField = new RXMaterialPasswordField();
        passwordField.setLabelText("Password");
        passwordField.setHelperText("At least " + MIN_PASSWORD_LENGTH + " characters");

        RXButton createButton = new RXButton("Create account");
        Label resultLabel = new Label();
        Label hint = new Label("Taken names: " + String.join(", ", TAKEN_USERNAMES.stream().sorted().toList()));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        RXObservableStream<Verdict> usernameVerdicts = RXStreams.values(usernameField.textProperty())
                .map(String::trim)
                .distinctUntilChanged()
                .switchMapAsync(Duration.millis(300), SignUpFormDemo::checkUsername, checking::set)
                .onErrorReturn(Verdict.CHECK_FAILED)
                .startWith(Verdict.EMPTY);

        subscription = RXStreams.combineLatest(
                        RXStreams.values(checking, true),
                        usernameVerdicts,
                        RXStreams.values(emailField.textProperty(), true).map(SignUpFormDemo::checkEmail),
                        RXStreams.values(passwordField.textProperty(), true).map(SignUpFormDemo::checkPassword),
                        FormState::new)
                .subscribe(state -> {
                    showUsername(usernameField, state);
                    emailField.setInvalid(state.email() == Check.INVALID);
                    // No error text: the helper text is shown in the error color.
                    passwordField.setInvalid(state.password() == Check.INVALID);
                    createButton.setDisable(!state.ready());
                });

        createButton.setOnAction(event -> resultLabel.setText(
                "Welcome, " + usernameField.getText().trim() + "! (Nothing was sent.)"));

        VBox root = new VBox(DemoSupport.header("Sign-up form",
                "The username is checked by a slow server after each pause in typing; the other fields are "
                        + "checked locally. About one check in ten fails on purpose."),
                usernameField, emailField, passwordField, createButton, resultLabel, hint);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 420.0, 520.0));
        primaryStage.setTitle("RXStreams - Sign-up Form");
        primaryStage.show();
    }

    private static CompletableFuture<Verdict> checkUsername(String name) {
        if (name.isEmpty()) {
            return CompletableFuture.completedFuture(Verdict.EMPTY);
        }
        if (name.length() < MIN_USERNAME_LENGTH) {
            return CompletableFuture.completedFuture(Verdict.TOO_SHORT);
        }
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(500, 1000);
            if (DemoSupport.fails(FAILURE_RATE)) {
                throw new IllegalStateException("The server did not answer. (Simulated failure)");
            }
            return TAKEN_USERNAMES.contains(name.toLowerCase(Locale.ROOT)) ? Verdict.TAKEN : Verdict.AVAILABLE;
        });
    }

    private static Check checkEmail(String text) {
        String email = text.trim();
        if (email.isEmpty()) {
            return Check.EMPTY;
        }
        int at = email.indexOf('@');
        boolean valid = at > 0 && at == email.lastIndexOf('@') && email.indexOf('.', at) > at + 1
                && !email.endsWith(".");
        return valid ? Check.VALID : Check.INVALID;
    }

    private static Check checkPassword(String text) {
        if (text.isEmpty()) {
            return Check.EMPTY;
        }
        return text.length() >= MIN_PASSWORD_LENGTH ? Check.VALID : Check.INVALID;
    }

    private static void showUsername(RXMaterialTextField field, FormState state) {
        if (state.checking()) {
            field.setInvalid(false);
            field.setHelperText("Checking...");
            return;
        }
        switch (state.username()) {
            case EMPTY -> {
                field.setInvalid(false);
                field.setHelperText("At least " + MIN_USERNAME_LENGTH + " characters");
            }
            case TOO_SHORT -> {
                field.setInvalid(true);
                field.setErrorText("At least " + MIN_USERNAME_LENGTH + " characters");
            }
            case AVAILABLE -> {
                field.setInvalid(false);
                field.setHelperText("Available");
            }
            case TAKEN -> {
                field.setInvalid(true);
                field.setErrorText("This name is taken");
            }
            case CHECK_FAILED -> {
                field.setInvalid(true);
                field.setErrorText("Could not check the name; edit it to try again");
            }
        }
    }

    @Override
    public void stop() {
        subscription.unsubscribe();
    }

    /**
     * Launches the demo.
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
