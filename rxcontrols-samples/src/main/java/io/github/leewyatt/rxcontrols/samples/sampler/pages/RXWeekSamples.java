package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXWeekPicker;
import io.github.leewyatt.rxcontrols.RXWeekView;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXWeek page: week pickers for a timesheet and a sprint with a custom text, and
 * RXWeekView as a weekly report and as a pay calendar that allows every other week.
 */
public final class RXWeekSamples {

    private static final double FIELD_WIDTH = 220.0;

    private RXWeekSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXWeek.description"),
                List.of(example("RXWeek.usage1"),
                        example("RXWeek.usage2")),
                List.of(
                        SampleCard.medium(example("RXWeek.timesheet.title"),
                                example("RXWeek.timesheet.hint"),
                                timesheet()).forType(RXWeekPicker.class),
                        SampleCard.medium(example("RXWeek.sprintWeek.title"),
                                example("RXWeek.sprintWeek.hint"),
                                sprintWeek()).forType(RXWeekPicker.class),
                        SampleCard.wide(example("RXWeek.weeklyReport.title"),
                                example("RXWeek.weeklyReport.hint"),
                                weeklyReport()).forType(RXWeekView.class),
                        SampleCard.wide(example("RXWeek.everyOtherWeek.title"),
                                example("RXWeek.everyOtherWeek.hint"),
                                payWeeks()).forType(RXWeekView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node timesheet() {
        RXWeekPicker picker = new RXWeekPicker(LocalDate.now());
        Label days = DateTimeKit.bound("hint", () -> picker.getValue() == null ? ui("RXWeek.noWeek")
                : span(picker.getValue(), WeekFields.of(Locale.getDefault(Locale.Category.FORMAT))),
                picker.valueProperty());
        return DateTimeKit.field(ui("RXWeek.timesheetFor"), DateTimeKit.icon("work-shape", "sky"), picker, FIELD_WIDTH, days);
    }

    private static Node sprintWeek() {
        LocalDate today = LocalDate.now();
        RXWeekPicker picker = new RXWeekPicker(today.plusWeeks(2));
        picker.setMinWeek(today);
        picker.setMaxWeek(today.plusWeeks(8));
        picker.setEditable(false);
        picker.setConverter(DateTimeKit.converter(ui("RXWeek.weekPattern"), LocalDate::from));
        return DateTimeKit.field(ui("RXWeek.sprint25Starts"), DateTimeKit.icon("flag-shape", "orange"), picker,
                FIELD_WIDTH);
    }

    private static Node weeklyReport() {
        RXWeekView view = new RXWeekView(LocalDate.now());
        view.getStyleClass().add("accent-orange");
        view.setWeekFields(WeekFields.ISO);
        Label week = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : ui("RXWeek.week").formatted(view.getValue().get(WeekFields.ISO.weekOfWeekBasedYear())),
                view.valueProperty());
        Label days = DateTimeKit.bound("hint", () -> view.getValue() == null ? ""
                : span(view.getValue(), WeekFields.ISO), view.valueProperty());
        Label hours = DateTimeKit.bound("body", () -> view.getValue() == null ? ""
                : ui("RXWeek.hoursLogged").formatted(hoursLogged(view.getValue())), view.valueProperty());
        days.setWrapText(true);
        VBox panel = DateTimeKit.panel(ui("RXWeek.report"), 160.0, week, days, hours);
        HBox row = new HBox(16.0, view, panel);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node payWeeks() {
        WeekFields rules = WeekFields.ISO;
        LocalDate today = LocalDate.now();
        LocalDate payWeek = today.get(rules.weekOfWeekBasedYear()) % 2 == 0 ? today : today.plusWeeks(1);
        RXWeekView view = new RXWeekView(payWeek);
        view.getStyleClass().add("accent-teal");
        view.setWeekFields(rules);
        view.setWeekFilter(day -> day.get(rules.weekOfWeekBasedYear()) % 2 == 0);
        return view;
    }

    private static String span(LocalDate day, WeekFields rules) {
        LocalDate first = day.with(rules.dayOfWeek(), 1);
        return DateTimeKit.shortDay(first) + " – " + DateTimeKit.shortDay(first.plusDays(6));
    }

    private static String hoursLogged(LocalDate day) {
        int week = day.get(WeekFields.ISO.weekOfWeekBasedYear());
        double hours = 32 + (week * 7) % 9 + (week % 2 == 0 ? 0.5 : 0.0);
        return NumberFormat.getNumberInstance().format(hours);
    }
}
