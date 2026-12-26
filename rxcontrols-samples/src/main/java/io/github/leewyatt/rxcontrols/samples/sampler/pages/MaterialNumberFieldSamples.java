package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXMaterialDecimalField;
import io.github.leewyatt.rxcontrols.RXMaterialDoubleField;
import io.github.leewyatt.rxcontrols.RXMaterialIntegerField;
import io.github.leewyatt.rxcontrols.RXMaterialLongField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The Material number fields page: one card per field type, each with a label, a helper
 * text that states its range and a value that suits it.
 */
public final class MaterialNumberFieldSamples {

    private static final double FIELD_WIDTH = 240.0;

    private MaterialNumberFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("MaterialNumberField.description"),
                List.of(example("MaterialNumberField.usage1"),
                        example("MaterialNumberField.usage2")),
                List.of(
                        SampleCard.medium("RXMaterialIntegerField",
                                example("MaterialNumberField.rxMaterialIntegerField.hint"),
                                integerField()).forType(RXMaterialIntegerField.class),
                        SampleCard.medium("RXMaterialLongField",
                                example("MaterialNumberField.rxMaterialLongField.hint"),
                                longField()).forType(RXMaterialLongField.class),
                        SampleCard.medium("RXMaterialDoubleField",
                                example("MaterialNumberField.rxMaterialDoubleField.hint"),
                                doubleField()).forType(RXMaterialDoubleField.class),
                        SampleCard.medium("RXMaterialDecimalField",
                                example("MaterialNumberField.rxMaterialDecimalField.hint"),
                                decimalField()).forType(RXMaterialDecimalField.class)),
                SampleContent.class.getResource("rx-material-field-samples.css").toExternalForm());
    }

    private static Node integerField() {
        RXMaterialIntegerField field = new RXMaterialIntegerField(8);
        field.setRange(1, 12);
        field.setLabelText(ui("common.guests"));
        return sized(field);
    }

    private static Node longField() {
        RXMaterialLongField field = new RXMaterialLongField(3_200_000_000L);
        field.setLabelText(ui("MaterialNumberField.monthlyPageViews"));
        return sized(field);
    }

    private static Node doubleField() {
        RXMaterialDoubleField field = new RXMaterialDoubleField(1.75);
        field.setRange(0.5, 2.5);
        field.setLabelText(ui("common.height"));
        field.setClearable(false);
        field.setTrailing(FieldSlots.unit("m"));
        return sized(field);
    }

    private static Node decimalField() {
        RXMaterialDecimalField field = new RXMaterialDecimalField(new BigDecimal("39.90"));
        field.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
        field.setLabelText(ui("common.price"));
        return sized(field);
    }

    private static RXMaterialTextField sized(RXMaterialTextField field) {
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }
}
