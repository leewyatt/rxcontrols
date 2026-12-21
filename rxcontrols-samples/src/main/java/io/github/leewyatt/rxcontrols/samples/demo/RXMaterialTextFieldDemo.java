package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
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
 * Sample profile form demonstrating {@link RXMaterialTextField}: floating labels,
 * leading icons, the built-in clear button, and a check on the email field
 * shown with {@link RXValidationFeedback} once the user stops typing in it or
 * leaves it: the field's label and lines take the error color and the message
 * goes to a label under the field. Icons are shape-backed {@code Region}s, not text glyphs. The
 * password sibling has its own {@code RXMaterialPasswordFieldDemo}.
 */
public class RXMaterialTextFieldDemo extends Application {

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage primaryStage) {
        Label heading = new Label("Edit your profile");
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        RXMaterialTextField name = new RXMaterialTextField();
        name.setLabelText("Full name");
        name.setLeading(icon(PERSON_SHAPE));

        RXMaterialTextField email = new RXMaterialTextField();
        email.setLabelText("Email");
        email.setLeading(icon(MAIL_SHAPE));
        Label emailMessage = new Label();

        validator = new RXValidator();
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(text -> !text.contains("@"), "Enter a valid email address");
        feedback = new RXValidationFeedback().show(emailCheck, email, emailMessage);

        RXMaterialTextField displayName = new RXMaterialTextField();
        displayName.setLabelText("Display name");

        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.setMaxWidth(Double.MAX_VALUE);

        VBox form = new VBox(20.0, heading, name, new VBox(4.0, email, emailMessage), displayName, save);
        form.setAlignment(Pos.TOP_LEFT);
        form.setStyle("-fx-padding: 32; -fx-background-color: -fx-background;");
        form.setFillWidth(true);

        // The overlay pane brings the library's style sheet, which colors the message label.
        primaryStage.setScene(new Scene(new RXOverlayPane(form), 380, 440));
        primaryStage.setTitle("RXMaterialTextField Demo");
        primaryStage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    // Material icons (24x24 viewBox), rendered as shape-backed Regions.
    private static final String PERSON_SHAPE =
            "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 "
                    + "0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z";
    private static final String MAIL_SHAPE =
            "M20 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 "
                    + "4l-8 5-8-5V6l8 5 8-5v2z";

    private static Region icon(String shape) {
        Region region = new Region();
        region.setStyle("-fx-background-color: -rx-on-surface-secondary; -fx-shape: \"" + shape + "\";"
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
