package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Sample "set a new password" form demonstrating {@link RXMaterialPasswordField}:
 * the floating label, the built-in reveal (eye) toggle and clear button, a
 * leading lock icon, and checks shown with {@link RXValidationFeedback} once the
 * user stops typing in a field or leaves it: a minimum length on the new password and a match on the
 * confirmation, each with its message in a label under the field. Icons are
 * shape-backed {@code Region}s.
 */
public class RXMaterialPasswordFieldDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        Label heading = new Label("Set a new password");
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        RXMaterialPasswordField password = new RXMaterialPasswordField();
        password.setLabelText("New password");
        password.setLeading(icon());
        Label passwordMessage = new Label();

        RXMaterialPasswordField confirm = new RXMaterialPasswordField();
        confirm.setLabelText("Confirm password");
        confirm.setLeading(icon());
        Label confirmMessage = new Label();

        validator = new RXValidator();
        RXCheck passwordCheck = validator.check(password.textProperty())
                .rule(text -> text.length() >= 8, "Use at least 8 characters");
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .rule(() -> confirm.getText().equals(password.getText())
                        ? null : RXValidationMessage.error("Passwords do not match"));
        feedback = new RXValidationFeedback()
                .show(passwordCheck, password, passwordMessage)
                .show(confirmCheck, confirm, confirmMessage);

        Button submit = new Button("Update password");
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);

        VBox form = new VBox(20.0, heading, new VBox(4.0, password, passwordMessage),
                new VBox(4.0, confirm, confirmMessage), submit);
        form.setAlignment(Pos.TOP_LEFT);
        form.setStyle("-fx-padding: 32; -fx-background-color: -fx-background;");
        form.setFillWidth(true);

        // The overlay pane brings the library's style sheet, which colors the message labels.
        primaryStage.setScene(new Scene(new RXOverlayPane(form), 380, 400));
        primaryStage.setTitle("RXMaterialPasswordField Demo");
        primaryStage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    // Material lock icon (24x24 viewBox), rendered as a shape-backed Region.
    private static final String LOCK_SHAPE =
            "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 "
                    + "2-.9 2-2V10c0-1.1-.9-2-2-2zM12 17c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0"
                    + "-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z";

    private static Region icon() {
        Region region = new Region();
        region.setStyle("-fx-background-color: -rx-on-surface-secondary; -fx-shape: \"" + LOCK_SHAPE + "\";"
                + " -fx-pref-width: 18px; -fx-pref-height: 18px;");
        RXSizing.lockToPrefSize(region);
        return region;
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
