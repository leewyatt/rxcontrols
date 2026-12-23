package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXColorFormat;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXColorPresetGroup;
import io.github.leewyatt.rxcontrols.RXColorView;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXColor page: a brand color field with presets and a copy button, an
 * optional highlight color that can be cleared,
 * an inline opaque text color editor in RGB with a clear button, and RXColorView
 * as an inline editor.
 */
public final class RXColorSamples {

    private RXColorSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXColor.description"),
                List.of(example("RXColor.usage1"),
                        example("RXColor.usage2")),
                List.of(
                        SampleCard.medium(example("RXColor.brandColor.title"),
                                example("RXColor.brandColor.hint"),
                                brand()).forType(RXColorPicker.class),
                        SampleCard.medium(example("RXColor.optionalHighlight.title"),
                                example("RXColor.optionalHighlight.hint"),
                                highlight()).forType(RXColorPicker.class),
                        SampleCard.medium(example("RXColor.opaqueTextColor.title"),
                                example("RXColor.opaqueTextColor.hint"),
                                textColor()).forType(RXColorView.class),
                        SampleCard.medium(example("RXColor.inlineEditor.title"),
                                example("RXColor.inlineEditor.hint"),
                                inline()).forType(RXColorView.class)),
                null);
    }

    private static Node brand() {
        RXColorPicker picker = new RXColorPicker(Color.web("#1769AA"));
        picker.setColorLabelVisible(true);
        picker.setCopyButtonVisible(true);
        picker.setArrowVisible(false);
        picker.setAccessibleText(ui("RXColor.brandColor"));
        picker.getPresets().add(new RXColorPresetGroup(ui("common.brand"), Color.web("#1769AA"), Color.web("#F57C00"),
                Color.web("#2E7D32"), Color.web("#C62828"), Color.web("#6A1B9A")));
        return row(ui("common.brand"), picker);
    }

    private static Node highlight() {
        RXColorPicker picker = new RXColorPicker(null);
        picker.setClearable(true);
        picker.setColorLabelVisible(true);
        picker.setPromptText(ui("RXColor.noHighlight"));
        picker.setAccessibleText(ui("RXColor.highlightColor"));
        picker.getPresets().add(new RXColorPresetGroup(null, Color.rgb(255, 235, 59, 0.5),
                Color.rgb(129, 199, 132, 0.5), Color.rgb(100, 181, 246, 0.5)));
        return row(ui("RXColor.highlight"), picker);
    }

    private static Node textColor() {
        RXColorView view = new RXColorView(Color.web("#263238"));
        view.setAlphaEnabled(false);
        view.setFormat(RXColorFormat.RGB);
        view.setClearable(true);
        view.setAccessibleText(ui("RXColor.textColor"));
        return view;
    }

    private static Node inline() {
        return new RXColorView(Color.web("#F57C00"));
    }

    private static HBox row(String label, Node control) {
        HBox row = new HBox(12.0, new Label(label), control);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
