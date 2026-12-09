package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.binding.Bindings;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The RXMaterialTextField page: the floating label, a check shown with the validation
 * feedback, icons with the built-in clear button, a character counter and a unit.
 */
public final class RXMaterialTextFieldSamples {

    private static final double FIELD_WIDTH = 260.0;
    private static final int BIO_LIMIT = 40;

    private RXMaterialTextFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                "A Material Design text field with a floating label, an activation line and side slots.",
                List.of("Forms where the label should stay visible while typing.",
                        "For a plain field that fits a dense toolbar or table, use RXTextField."),
                List.of(
                        SampleCard.medium("Floating label",
                                "The label and its labelGraphic icon sit inside an empty field and float above it "
                                        + "once the field has focus or text.",
                                floatingLabels()),
                        SampleCard.medium("Validation",
                                "RXValidationFeedback colors the label and the lines and writes the message to a"
                                        + " label under the field; here the address is checked as you type.",
                                validatedField(life)),
                        SampleCard.medium("Icon and clear button",
                                "An icon in the leading slot; the built-in clear button is on by default.",
                                clearableField()),
                        SampleCard.medium("Character counter",
                                "A label under the field counts characters; a TextFormatter stops input at the limit.",
                                counterField()),
                        SampleCard.medium("Unit",
                                "A label in the trailing slot names the unit; the clear button is turned off to keep it short.",
                                unitField())),
                SampleContent.class.getResource("rx-material-field-samples.css").toExternalForm());
    }

    private static Node floatingLabels() {
        RXMaterialTextField empty = field("Email");
        empty.setLabelGraphic(FieldSlots.glyph("mail-glyph"));
        RXMaterialTextField filled = field("Full name");
        filled.setText("Ada Lovelace");
        filled.setLabelGraphic(FieldSlots.glyph("person-glyph"));
        return new VBox(16.0, empty, filled);
    }

    private static Node validatedField(SampleLifecycle life) {
        RXMaterialTextField field = field("Email");
        field.setText("ada@example");
        Label message = new Label();

        RXValidator validator = new RXValidator();
        RXCheck emailCheck = validator.check(field.textProperty())
                .errorIf(text -> !text.isEmpty() && !text.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
                        "Enter an address like name@example.com");
        // Shown from the start, so the message follows every key instead of
        // waiting until the user stops typing or leaves the field.
        emailCheck.setRevealed(true);
        RXValidationFeedback feedback = new RXValidationFeedback().show(emailCheck, field, message);
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        return new VBox(4.0, field, message);
    }

    private static Node clearableField() {
        RXMaterialTextField field = field("Full name");
        field.setText("Grace Hopper");
        field.setLeading(FieldSlots.glyph("person-glyph"));
        return field;
    }

    private static Node counterField() {
        RXMaterialTextField field = field("Short bio");
        field.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().length() <= BIO_LIMIT ? change : null));
        field.setText("Writes compilers for fun");
        Label counter = new Label();
        counter.textProperty().bind(Bindings.createStringBinding(
                () -> field.getText().length() + " / " + BIO_LIMIT, field.textProperty()));
        return new VBox(4.0, field, counter);
    }

    private static Node unitField() {
        RXMaterialTextField field = field("Weight");
        field.setText("72");
        field.setClearable(false);
        field.setTrailing(FieldSlots.unit("kg"));
        return field;
    }

    private static RXMaterialTextField field(String label) {
        RXMaterialTextField field = new RXMaterialTextField();
        field.setLabelText(label);
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }
}
