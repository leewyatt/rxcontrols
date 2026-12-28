package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXDecimalField;
import io.github.leewyatt.rxcontrols.RXDoubleField;
import io.github.leewyatt.rxcontrols.RXIntegerField;
import io.github.leewyatt.rxcontrols.RXLongField;
import io.github.leewyatt.rxcontrols.RXSlider;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The number fields page: one card per field type, each with a value that suits it, a
 * card on when a typed value is committed and a field that shares its value with a slider.
 */
public final class NumberFieldSamples {

    private static final double FIELD_WIDTH = 220.0;

    private NumberFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("NumberField.description"),
                List.of(
                        SampleCard.medium("RXIntegerField",
                                example("NumberField.rxIntegerField.hint"),
                                integerField()).forType(RXIntegerField.class),
                        SampleCard.medium("RXLongField",
                                example("NumberField.rxLongField.hint"),
                                longField()).forType(RXLongField.class),
                        SampleCard.medium("RXDoubleField",
                                example("NumberField.rxDoubleField.hint"),
                                doubleField()).forType(RXDoubleField.class),
                        SampleCard.medium("RXDecimalField",
                                example("NumberField.rxDecimalField.hint"),
                                decimalField()).forType(RXDecimalField.class),
                        SampleCard.medium(example("NumberField.commitOnEnterOrFocus.title"),
                                example("NumberField.commitOnEnterOrFocus.hint"),
                                committedValue()),
                        SampleCard.medium(example("NumberField.withASlider.title"),
                                example("NumberField.withASlider.hint"),
                                fieldWithSlider())),
                SampleContent.class.getResource("rx-number-field-samples.css").toExternalForm());
    }

    private static Node integerField() {
        RXIntegerField field = new RXIntegerField(25);
        field.setMin(1);
        field.setMax(999);
        field.setTrailing(FieldSlots.trailingAddon(field, ui("NumberField.pcs")));
        return sized(field);
    }

    private static Node longField() {
        RXLongField field = new RXLongField(8_589_934_592L);
        Region glyph = new Region();
        glyph.getStyleClass().addAll("glyph", "storage-glyph");
        RXSizing.lockToPrefSize(glyph);
        field.setLeading(glyph);
        field.setTrailing(FieldSlots.unit(ui("NumberField.bytes")));
        return sized(field);
    }

    private static Node doubleField() {
        RXDoubleField field = new RXDoubleField(36.6);
        field.setMin(35.0);
        field.setMax(42.0);
        field.setTrailing(FieldSlots.trailingAddon(field, "°C"));
        return sized(field);
    }

    private static Node decimalField() {
        RXDecimalField field = new RXDecimalField(new BigDecimal("1299.00"));
        field.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
        return sized(field);
    }

    private static Node committedValue() {
        RXIntegerField field = new RXIntegerField(520);
        field.setPromptText(ui("NumberField.quantity"));
        Label value = new Label();
        value.getStyleClass().add("committed-value");
        value.textProperty().bind(Bindings.createStringBinding(
                () -> "value = " + (field.getValue() == null ? "null" : field.getValue()),
                field.valueProperty()));
        VBox box = new VBox(10.0, sized(field), value);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node fieldWithSlider() {
        RXSlider slider = new RXSlider(0.0, 100.0, 65.0);
        slider.setPrefWidth(160.0);
        RXIntegerField field = new RXIntegerField(65);
        field.setRange(0, 100);
        field.setTrailing(FieldSlots.trailingAddon(field, "%"));
        field.setPrefWidth(88.0);
        field.setMinWidth(Region.USE_PREF_SIZE);
        slider.valueProperty().addListener((obs, old, value) ->
                field.setValue((int) Math.round(value.doubleValue())));
        field.valueProperty().addListener((obs, old, value) -> {
            if (value != null) {
                slider.setValue(value);
            }
        });
        HBox row = new HBox(14.0, slider, field);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXTextField sized(RXTextField field) {
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }
}
