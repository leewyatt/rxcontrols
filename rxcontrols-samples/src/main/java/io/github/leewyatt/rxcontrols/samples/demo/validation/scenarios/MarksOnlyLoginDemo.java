package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Marks only: a sign-in form whose fields turn red when they are left empty,
 * with no hint card and no icons, because what is wrong is plain to see. The
 * button stays disabled until both fields are filled in.
 */
public class MarksOnlyLoginDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField user = new TextField();
        user.setPromptText("User name or email");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");

        validator = new RXValidator();
        RXValueCheck<String> userCheck = validator.check(user.textProperty())
                .rule(text -> !text.isBlank(), "Enter your user name or email");
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .rule(text -> !text.isEmpty(), "Enter your password");

        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconVisible(false)
                .show(userCheck, user)
                .show(passwordCheck, password);

        Label result = new Label();
        Button signIn = new Button("Sign in");
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.disableProperty().bind(validator.statusProperty().isNotEqualTo(RXValidationStatus.VALID));
        signIn.setOnAction(event -> result.setText("Signed in as " + user.getText().strip() + " (nothing was sent)"));

        Label hint = new Label("Click into a field, then into the other one: the empty field you left turns red. "
                + "Sign in is enabled once both fields are filled in.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, user, password, signIn, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 360.0, 300.0));
        stage.setTitle("Validation - Marks only");
        stage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
