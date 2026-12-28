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

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXMaterialTextField page: the floating label, a check shown with the validation
 * feedback, icons with the built-in clear button, a character counter, a unit and labels
 * that always stay above the field.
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
                example("RXMaterialTextField.description"),
                List.of(
                        SampleCard.medium(example("RXMaterialTextField.floatingLabel.title"),
                                example("RXMaterialTextField.floatingLabel.hint"),
                                floatingLabels()),
                        SampleCard.medium(example("RXMaterialTextField.validation.title"),
                                example("RXMaterialTextField.validation.hint"),
                                validatedField(life)),
                        SampleCard.medium(example("RXMaterialTextField.iconAndClearButton.title"),
                                example("RXMaterialTextField.iconAndClearButton.hint"),
                                clearableField()),
                        SampleCard.medium(example("RXMaterialTextField.characterCounter.title"),
                                example("RXMaterialTextField.characterCounter.hint"),
                                counterField()),
                        SampleCard.medium(example("RXMaterialTextField.unit.title"),
                                example("RXMaterialTextField.unit.hint"),
                                unitField()),
                        SampleCard.medium(example("RXMaterialTextField.fixedLabel.title"),
                                example("RXMaterialTextField.fixedLabel.hint"),
                                fixedLabels())),
                SampleContent.class.getResource("rx-material-field-samples.css").toExternalForm());
    }

    private static Node floatingLabels() {
        RXMaterialTextField empty = field(ui("common.email"));
        empty.setLabelGraphic(FieldSlots.glyph("mail-glyph"));
        RXMaterialTextField filled = field(ui("common.fullName"));
        filled.setText("Ada Lovelace");
        filled.setLabelGraphic(FieldSlots.glyph("person-glyph"));
        return new VBox(16.0, empty, filled);
    }

    private static Node validatedField(SampleLifecycle life) {
        RXMaterialTextField field = field(ui("common.email"));
        field.setText("ada@example");
        Label message = new Label();

        RXValidator validator = new RXValidator();
        RXCheck emailCheck = validator.check(field.textProperty())
                .errorIf(text -> !text.isEmpty() && !text.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
                        ui("RXMaterialTextField.enterAnAddressLikeNameExample"));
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
        RXMaterialTextField field = field(ui("common.fullName"));
        field.setText("Grace Hopper");
        field.setLeading(FieldSlots.glyph("person-glyph"));
        return field;
    }

    private static Node counterField() {
        RXMaterialTextField field = field(ui("RXMaterialTextField.shortBio"));
        field.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().length() <= BIO_LIMIT ? change : null));
        field.setText(ui("RXMaterialTextField.writesCompilersForFun"));
        Label counter = new Label();
        counter.textProperty().bind(Bindings.createStringBinding(
                () -> field.getText().length() + " / " + BIO_LIMIT, field.textProperty()));
        return new VBox(4.0, field, counter);
    }

    private static Node unitField() {
        RXMaterialTextField field = field(ui("RXMaterialTextField.weight"));
        field.setText("72");
        field.setClearable(false);
        field.setTrailing(FieldSlots.unit("kg"));
        return field;
    }

    private static Node fixedLabels() {
        RXMaterialTextField name = field(ui("common.fullName"));
        name.setFloatingLabel(false);
        RXMaterialTextField city = field(ui("common.city"));
        city.setText("Lisbon");
        city.setFloatingLabel(false);
        city.setLabelFloatScale(1.0);
        return new VBox(16.0, name, city);
    }

    private static RXMaterialTextField field(String label) {
        RXMaterialTextField field = new RXMaterialTextField();
        field.setLabelText(label);
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }
}
