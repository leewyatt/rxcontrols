package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXYearPicker;
import io.github.leewyatt.rxcontrols.RXYearView;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.Year;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXYear page: year pickers for a car's model year and a clearable graduation year,
 * and RXYearView as a photo archive with gaps and as a fiscal-year switcher.
 */
public final class RXYearSamples {

    private static final double FIELD_WIDTH = 180.0;
    private static final int FIRST_PHOTO_YEAR = 2014;

    private RXYearSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXYear.description"),
                List.of(example("RXYear.usage1"),
                        example("RXYear.usage2")),
                List.of(
                        SampleCard.medium(example("RXYear.modelYear.title"),
                                example("RXYear.modelYear.hint"),
                                modelYear()).forType(RXYearPicker.class),
                        SampleCard.medium(example("RXYear.graduationYear.title"),
                                example("RXYear.graduationYear.hint"),
                                graduation()).forType(RXYearPicker.class),
                        SampleCard.wide(example("RXYear.photoArchive.title"),
                                example("RXYear.photoArchive.hint"),
                                photos()).forType(RXYearView.class),
                        SampleCard.wide(example("RXYear.fiscalYear.title"),
                                example("RXYear.fiscalYear.hint"),
                                fiscalYear()).forType(RXYearView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node modelYear() {
        Year now = Year.now();
        RXYearPicker picker = new RXYearPicker(Year.of(2021));
        picker.setMinYear(Year.of(1990));
        picker.setMaxYear(now.plusYears(1));
        return DateTimeKit.field(ui("RXYear.modelYear"), DateTimeKit.icon("car-shape", "sky"), picker, FIELD_WIDTH,
                DateTimeKit.text("1990 – " + now.plusYears(1), "hint"));
    }

    private static Node graduation() {
        RXYearPicker picker = new RXYearPicker(Year.now().plusYears(2));
        picker.setClearable(true);
        picker.setPromptText(ui("RXYear.optional"));
        return DateTimeKit.field(ui("RXYear.graduationYear"), DateTimeKit.icon("school-shape", "violet"), picker, FIELD_WIDTH);
    }

    private static Node photos() {
        Year now = Year.now();
        RXYearView view = new RXYearView(now.minusYears(1));
        view.getStyleClass().add("accent-pink");
        view.setMinYear(Year.of(FIRST_PHOTO_YEAR));
        view.setMaxYear(now);
        view.setYearFilter(year -> year.getValue() != 2020);
        Label count = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : String.format(ui("RXYear.dPhotos"), photoCount(view.getValue())), view.valueProperty());
        Label note = DateTimeKit.text(ui("RXYear.noPhotosFrom2020"), "hint");
        VBox panel = DateTimeKit.panel(ui("RXYear.leeWyattSLibrary"), 170.0, count, note);
        return row(view, panel);
    }

    private static Node fiscalYear() {
        Year now = Year.now();
        RXYearView view = new RXYearView(now);
        view.getStyleClass().add("accent-indigo");
        view.setMaxYear(now.plusYears(1));
        Label name = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : ui("RXYear.fy").formatted(view.getValue().getValue()), view.valueProperty());
        Label span = DateTimeKit.bound("hint", () -> view.getValue() == null ? ""
                : ui("RXYear.fiscalPeriod").formatted(view.getValue().minusYears(1), view.getValue()),
                view.valueProperty());
        VBox panel = DateTimeKit.panel(ui("RXYear.fiscalYear"), 170.0, name, span);
        return row(view, panel);
    }

    private static int photoCount(Year year) {
        return 380 + (year.getValue() * 137) % 1100;
    }

    private static Node row(Node view, Node panel) {
        HBox row = new HBox(16.0, view, panel);
        row.setAlignment(Pos.CENTER);
        return row;
    }
}
