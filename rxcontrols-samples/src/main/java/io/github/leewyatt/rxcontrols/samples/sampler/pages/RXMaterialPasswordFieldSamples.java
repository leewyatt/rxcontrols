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

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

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
                example("RXMaterialPasswordField.description"),
                List.of(example("RXMaterialPasswordField.usage1"),
                        example("RXMaterialPasswordField.usage2")),
                List.of(
                        SampleCard.medium(example("RXMaterialPasswordField.builtInButtons.title"),
                                example("RXMaterialPasswordField.builtInButtons.hint"),
                                revealField()),
                        SampleCard.medium(example("RXMaterialPasswordField.lengthRule.title"),
                                example("RXMaterialPasswordField.lengthRule.hint"),
                                ruleField(life)),
                        SampleCard.medium(example("RXMaterialPasswordField.leadingIcon.title"),
                                example("RXMaterialPasswordField.leadingIcon.hint"),
                                lockField()),
                        SampleCard.medium(example("RXMaterialPasswordField.noButtons.title"),
                                example("RXMaterialPasswordField.noButtons.hint"),
                                codeField())),
                SampleContent.class.getResource("rx-material-field-samples.css").toExternalForm());
    }

    private static Node revealField() {
        RXMaterialPasswordField field = field(ui("common.password"));
        field.setText("open-sesame");
        return field;
    }

    private static Node ruleField(SampleLifecycle life) {
        RXMaterialPasswordField field = field(ui("common.newPassword"));
        field.setText("abc12");
        Label message = new Label();

        RXValidator validator = new RXValidator();
        RXCheck lengthCheck = validator.check(field.textProperty())
                .rule(text -> (text.isEmpty() || text.length() >= MIN_LENGTH) ? null
                        : RXValidationMessage.error(count("RXMaterialPasswordField.moreCharactersNeeded",
                                MIN_LENGTH - text.length())));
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
        RXMaterialPasswordField field = field(ui("RXMaterialPasswordField.masterPassword"));
        field.setLeading(FieldSlots.glyph("lock-glyph"));
        return field;
    }

    private static Node codeField() {
        RXMaterialPasswordField field = field(ui("RXMaterialPasswordField.oneTimeCode"));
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
