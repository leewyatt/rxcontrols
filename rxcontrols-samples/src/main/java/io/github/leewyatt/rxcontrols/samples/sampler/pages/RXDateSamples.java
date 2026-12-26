package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCalendarView;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXDate page: date pickers for a birthday, a delivery day, two text formats and a
 * read-only due date, and RXCalendarView inline on the page and with week numbers.
 */
public final class RXDateSamples {

    private static final double FIELD_WIDTH = 220.0;

    private RXDateSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXDate.description"),
                List.of(example("RXDate.usage1"),
                        example("RXDate.usage2")),
                List.of(
                        SampleCard.medium(example("RXDate.dateOfBirth.title"),
                                example("RXDate.dateOfBirth.hint"),
                                birthday()).forType(RXDatePicker.class),
                        SampleCard.medium(example("RXDate.deliveryDay.title"),
                                example("RXDate.deliveryDay.hint"),
                                delivery()).forType(RXDatePicker.class),
                        SampleCard.medium(example("RXDate.localeAndConverter.title"),
                                example("RXDate.localeAndConverter.hint"),
                                formats()).forType(RXDatePicker.class),
                        SampleCard.medium(example("RXDate.readOnlyAndClearable.title"),
                                example("RXDate.readOnlyAndClearable.hint"),
                                dueDate()).forType(RXDatePicker.class),
                        SampleCard.large(example("RXDate.inlineCalendar.title"),
                                example("RXDate.inlineCalendar.hint"),
                                inlineCalendar()).forType(RXCalendarView.class),
                        SampleCard.large(example("RXDate.weekNumbers.title"),
                                example("RXDate.weekNumbers.hint"),
                                weekNumbers()).forType(RXCalendarView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node birthday() {
        RXDatePicker picker = new RXDatePicker(LocalDate.of(1992, 5, 14));
        picker.setPromptText(ui("RXDate.yourBirthday"));
        picker.setMaxDate(LocalDate.now());
        return DateTimeKit.field(ui("RXDate.birthday"), DateTimeKit.icon("person-shape", "violet"), picker, FIELD_WIDTH);
    }

    private static Node delivery() {
        LocalDate today = LocalDate.now();
        RXDatePicker picker = new RXDatePicker(nextWeekday(today.plusDays(2)));
        picker.setMinDate(today.plusDays(1));
        picker.setMaxDate(today.plusWeeks(3));
        picker.setDateFilter(DateTimeKit::isWeekday);
        return DateTimeKit.field(ui("RXDate.deliveryDay"), DateTimeKit.icon("truck-shape", "orange"), picker, FIELD_WIDTH,
                DateTimeKit.text(ui("RXDate.weekdaysInTheNextThreeWeeks"), "hint"));
    }

    private static Node formats() {
        LocalDate day = LocalDate.now().plusDays(10);
        RXDatePicker german = new RXDatePicker(day);
        german.setLocale(Locale.GERMANY);
        RXDatePicker custom = new RXDatePicker(day);
        custom.setConverter(DateTimeKit.converter("EEE, MMM d, yyyy", LocalDate::from));
        VBox box = new VBox(14.0,
                DateTimeKit.field(ui("RXDate.germanLocale"), DateTimeKit.icon("globe-shape", "sky"), german, FIELD_WIDTH),
                DateTimeKit.field(ui("RXDate.customConverter"), DateTimeKit.icon("text-shape", "teal"), custom, FIELD_WIDTH));
        box.setFillWidth(false);
        return box;
    }

    private static Node dueDate() {
        RXDatePicker picker = new RXDatePicker(LocalDate.now().plusDays(5));
        picker.setEditable(false);
        picker.setClearable(true);
        picker.setPromptText(ui("RXDate.noDueDate"));
        return DateTimeKit.field(ui("RXDate.dueDate"), DateTimeKit.icon("flag-shape", "rose"), picker, FIELD_WIDTH);
    }

    private static Node inlineCalendar() {
        RXCalendarView calendar = new RXCalendarView(LocalDate.now());
        Label day = DateTimeKit.bound("panel-value",
                () -> calendar.getValue() == null ? ui("RXDate.pickADay") : DateTimeKit.day(calendar.getValue()),
                calendar.valueProperty());
        VBox box = new VBox(12.0, calendar, day);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node weekNumbers() {
        RXCalendarView calendar = new RXCalendarView(LocalDate.now());
        calendar.getStyleClass().add("accent-teal");
        calendar.setShowWeekNumbers(true);
        calendar.setWeekFields(WeekFields.ISO);
        calendar.setShowAdjacentDays(false);
        return calendar;
    }

    private static LocalDate nextWeekday(LocalDate day) {
        LocalDate next = day;
        while (!DateTimeKit.isWeekday(next)) {
            next = next.plusDays(1);
        }
        return next;
    }
}
