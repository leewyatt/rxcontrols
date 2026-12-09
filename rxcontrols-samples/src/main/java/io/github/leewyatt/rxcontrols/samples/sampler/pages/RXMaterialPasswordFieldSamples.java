package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The RXMaterialPasswordField page: the built-in reveal and clear buttons, a length rule
 * shown with the validation feedback, a leading icon, and a field with both buttons
 * turned off.
 */
public final class RXMaterialPasswordFieldSamples {

    private static final double FIELD_WIDTH = 260.0;
    private static final int MIN_LENGTH = 8;

    private RXMaterialPasswordFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                "A Material Design password field with a floating label, an activation line and a built-in reveal button.",
                List.of("Sign-in and sign-up forms built from Material fields.",
                        "For a plain password field with your own slot nodes, use RXPasswordField."),
                List.of(
                        SampleCard.medium("Built-in buttons",
                                "On by default: the eye switches between dots and plain text, the cross empties the field.",
                                revealField()),
                        SampleCard.medium("Length rule",
                                "RXValidationFeedback colors the field and writes what is missing to a label under it,"
                                        + " as you type.",
                                ruleField(life)),
                        SampleCard.medium("Leading icon",
                                "Any node can go in the leading slot, here a lock in front of the label.",
                                lockField()),
                        SampleCard.medium("No buttons",
                                "Turn both buttons off where they do not help, such as a one-time code; echoChar masks it with stars.",
                                codeField())),
                SampleContent.class.getResource("rx-material-field-samples.css").toExternalForm());
    }

    private static Node revealField() {
        RXMaterialPasswordField field = field("Password");
        field.setText("open-sesame");
        return field;
    }

    private static Node ruleField(SampleLifecycle life) {
        RXMaterialPasswordField field = field("New password");
        field.setText("abc12");
        Label message = new Label();

        RXValidator validator = new RXValidator();
        RXCheck lengthCheck = validator.check(field.textProperty())
                .rule(text -> (text.isEmpty() || text.length() >= MIN_LENGTH) ? null
                        : RXValidationMessage.error((MIN_LENGTH - text.length()) + " more characters needed"));
        // Shown from the start, so the message follows every key instead of
        // waiting until the user stops typing or leaves the field.
        lengthCheck.setRevealed(true);
        RXValidationFeedback feedback = new RXValidationFeedback().show(lengthCheck, field, message);
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        return new VBox(4.0, field, message);
    }

    private static Node lockField() {
        RXMaterialPasswordField field = field("Master password");
        field.setLeading(FieldSlots.glyph("lock-glyph"));
        return field;
    }

    private static Node codeField() {
        RXMaterialPasswordField field = field("One-time code");
        field.setText("482913");
        field.setClearable(false);
        field.setRevealButtonVisible(false);
        field.setEchoChar('★');
        return field;
    }

    private static RXMaterialPasswordField field(String label) {
        RXMaterialPasswordField field = new RXMaterialPasswordField();
        field.setLabelText(label);
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }
}
