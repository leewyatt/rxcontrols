package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXNumberSpinner.ButtonLayout;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.text;

/**
 * The RXNumberSpinner page: a round guest counter, whole and decimal steps with units, a
 * quantity that changes a total, typing next to buttons only and the six button layouts.
 */
public final class RXNumberSpinnerSamples {

    private static final String STYLESHEET =
            RXNumberSpinnerSamples.class.getResource("rx-number-samples.css").toExternalForm();
    private static final BigDecimal UNIT_PRICE = new BigDecimal("24.50");

    private RXNumberSpinnerSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXNumberSpinner.description"),
                List.of(
                        SampleCard.medium(example("RXNumberSpinner.guests.title"),
                                example("RXNumberSpinner.guests.hint"),
                                guests()),
                        SampleCard.medium(example("RXNumberSpinner.steps.title"),
                                example("RXNumberSpinner.steps.hint"),
                                steps()),
                        SampleCard.medium(example("RXNumberSpinner.quantity.title"),
                                example("RXNumberSpinner.quantity.hint"),
                                quantity()),
                        SampleCard.medium(example("RXNumberSpinner.editing.title"),
                                example("RXNumberSpinner.editing.hint"),
                                editing()),
                        SampleCard.wide(example("RXNumberSpinner.layouts.title"),
                                example("RXNumberSpinner.layouts.hint"),
                                layouts())),
                STYLESHEET);
    }

    // ==================== Guests ====================

    private static Node guests() {
        RXNumberSpinner spinner = new RXNumberSpinner(0, 999, 2);
        spinner.setNumberFormat(NumberFormat.getIntegerInstance());
        spinner.getStyleClass().add("round");
        VBox box = new VBox(8.0, spinner, text(ui("common.guests"), "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Steps ====================

    private static Node steps() {
        RXNumberSpinner volume = new RXNumberSpinner(0, 100, 40);
        volume.setStep(5);
        volume.setNumberFormat(new DecimalFormat("0'%'"));

        RXNumberSpinner weight = new RXNumberSpinner(0, 20, 1.5);
        weight.setStep(0.25);
        weight.setNumberFormat(new DecimalFormat("0.00 kg"));

        RXNumberSpinner temperature = new RXNumberSpinner(-30, 45, 21.5);
        temperature.setStep(0.1);
        temperature.setNumberFormat(new DecimalFormat("0.0 °C"));

        GridPane grid = new GridPane();
        grid.setHgap(18.0);
        grid.setVgap(10.0);
        stepRow(grid, 0, ui("RXNumberSpinner.volume"), volume);
        stepRow(grid, 1, ui("RXNumberSpinner.weight"), weight);
        stepRow(grid, 2, ui("RXNumberSpinner.temperature"), temperature);
        grid.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return grid;
    }

    private static void stepRow(GridPane grid, int row, String name, RXNumberSpinner spinner) {
        spinner.setPrefWidth(140.0);
        Node[] cells = {text(name, "copy"), spinner, text("setStep(" + spinner.getStep() + ")", "code")};
        for (Node cell : cells) {
            GridPane.setValignment(cell, VPos.BASELINE);
        }
        grid.addRow(row, cells);
    }

    // ==================== Quantity ====================

    private static Node quantity() {
        RXNumberSpinner spinner = new RXNumberSpinner(1, 99, 2);
        spinner.setNumberFormat(NumberFormat.getIntegerInstance());
        spinner.setButtonLayout(ButtonLayout.END_VERTICAL);
        NumberFormat dollars = NumberFormat.getCurrencyInstance(Locale.US);
        RXNumberFlow total = new RXNumberFlow();
        total.setNumberFormat(dollars);
        total.getStyleClass().add("price");
        total.valueProperty().bind(Bindings.createObjectBinding(
                () -> UNIT_PRICE.multiply(BigDecimal.valueOf(spinner.getValue().intValue())),
                spinner.valueProperty()));

        VBox product = new VBox(2.0, text(ui("common.deskLamp"), "headline"), text(dollars.format(UNIT_PRICE), "muted"));
        HBox line = new HBox(24.0, product, spinner, total);
        line.setAlignment(Pos.CENTER_LEFT);
        // The total has room to grow and pushes nothing.
        line.setPrefWidth(340.0);
        line.setMaxWidth(Region.USE_PREF_SIZE);
        return line;
    }

    // ==================== Editing ====================

    private static Node editing() {
        RXNumberSpinner editable = new RXNumberSpinner(0, 500, 85);
        RXNumberSpinner buttonsOnly = new RXNumberSpinner(0, 500, 85);
        buttonsOnly.setEditable(false);
        HBox row = new HBox(28.0, edited("editable = true", editable), edited("editable = false", buttonsOnly));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node edited(String name, RXNumberSpinner spinner) {
        int[] changes = {0};
        spinner.valueProperty().addListener(observable -> changes[0]++);
        Label value = text("", "committed-value");
        value.textProperty().bind(Bindings.createStringBinding(
                () -> "value = " + spinner.getValue() + "  (" + changes[0] + ")", spinner.valueProperty()));
        VBox box = new VBox(8.0, text(name, "code"), spinner, value);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Layouts ====================

    private static Node layouts() {
        RXFlowPane pane = new RXFlowPane();
        pane.setHgap(28.0);
        pane.setVgap(18.0);
        pane.setAlignment(Pos.CENTER);
        pane.setRowValignment(VPos.BOTTOM);
        for (ButtonLayout layout : ButtonLayout.values()) {
            RXNumberSpinner spinner = new RXNumberSpinner(0, 100, 50);
            spinner.setButtonLayout(layout);
            VBox box = new VBox(8.0, spinner, text(layout.name(), "code"));
            box.setAlignment(Pos.CENTER);
            pane.getChildren().add(box);
        }
        return pane;
    }
}
