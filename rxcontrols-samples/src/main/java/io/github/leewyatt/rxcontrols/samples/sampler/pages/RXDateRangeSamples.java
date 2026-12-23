package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDateRange;
import io.github.leewyatt.rxcontrols.RXDateRangePicker;
import io.github.leewyatt.rxcontrols.RXDateRangeView;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.function.Supplier;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXDateRange page: range pickers for a hotel stay and a report period with preset
 * buttons, and RXDateRangeView as a leave request that skips weekends and as a
 * one-month sprint planner.
 */
public final class RXDateRangeSamples {

    private static final double FIELD_WIDTH = 250.0;

    private RXDateRangeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXDateRange.description"),
                List.of(example("RXDateRange.usage1"),
                        example("RXDateRange.usage2")),
                List.of(
                        SampleCard.medium(example("RXDateRange.hotelStay.title"),
                                example("RXDateRange.hotelStay.hint"),
                                hotelStay()).forType(RXDateRangePicker.class),
                        SampleCard.medium(example("RXDateRange.reportPeriod.title"),
                                example("RXDateRange.reportPeriod.hint"),
                                reportPeriod()).forType(RXDateRangePicker.class),
                        SampleCard.wide(example("RXDateRange.leaveRequest.title"),
                                example("RXDateRange.leaveRequest.hint"),
                                leaveRequest()).forType(RXDateRangeView.class),
                        SampleCard.wide(example("RXDateRange.sprintPlanner.title"),
                                example("RXDateRange.sprintPlanner.hint"),
                                sprintPlanner()).forType(RXDateRangeView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node hotelStay() {
        LocalDate today = LocalDate.now();
        RXDateRangePicker picker = new RXDateRangePicker();
        picker.setStartPromptText(ui("RXDateRange.checkIn"));
        picker.setEndPromptText(ui("RXDateRange.checkOut"));
        picker.setMinDate(today);
        picker.setValue(RXDateRange.of(today.plusDays(14), today.plusDays(17)));
        Label nights = DateTimeKit.bound("result", () -> picker.getValue() == null ? ui("common.pickYourDates")
                        : count("RXDateRange.night",
                                ChronoUnit.DAYS.between(picker.getValue().start(), picker.getValue().end())),
                picker.valueProperty());
        return DateTimeKit.field(ui("RXDateRange.yourStay"), DateTimeKit.icon("bed-shape", "teal"), picker, FIELD_WIDTH, nights);
    }

    private static Node reportPeriod() {
        LocalDate today = LocalDate.now();
        RXDateRangePicker picker = new RXDateRangePicker();
        picker.setMaxDate(today);
        picker.setValue(RXDateRange.of(today.minusDays(6), today));
        LocalDate lastMonth = today.minusMonths(1);
        RXFlowPane presets = new RXFlowPane(6.0, 6.0,
                preset(picker, ui("RXDateRange.last7Days"), () -> RXDateRange.of(today.minusDays(6), today)),
                preset(picker, ui("RXDateRange.thisMonth"), () -> RXDateRange.of(today.withDayOfMonth(1), today)),
                preset(picker, ui("RXDateRange.lastMonth"), () -> RXDateRange.of(lastMonth.withDayOfMonth(1),
                        lastMonth.with(TemporalAdjusters.lastDayOfMonth()))));
        presets.setPrefWrapLength(FIELD_WIDTH);
        return DateTimeKit.field(ui("RXDateRange.salesReport"), DateTimeKit.icon("chart-shape", "indigo"), picker, FIELD_WIDTH,
                presets);
    }

    private static RXButton preset(RXDateRangePicker picker, String text, Supplier<RXDateRange> range) {
        RXButton button = new RXButton(text);
        button.getStyleClass().add("preset");
        button.setOnAction(event -> picker.setValue(range.get()));
        return button;
    }

    private static Node[] leaveRequest() {
        LocalDate start = nextMonday(LocalDate.now().plusWeeks(2));
        RXDateRangeView view = new RXDateRangeView(RXDateRange.of(start, start.plusDays(11)));
        view.getStyleClass().add("accent-violet");
        view.setMinDate(LocalDate.now());
        view.setDateFilter(DateTimeKit::isWeekday);
        Label from = DateTimeKit.bound("body", () -> view.getValue() == null ? "–"
                : DateTimeKit.day(view.getValue().start()), view.valueProperty());
        Label to = DateTimeKit.bound("body", () -> view.getValue() == null ? "–"
                : DateTimeKit.day(view.getValue().end()), view.valueProperty());
        Label days = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                        : count("RXDateRange.workday",
                                DateTimeKit.workdays(view.getValue().start(), view.getValue().end())),
                view.valueProperty());
        VBox panel = DateTimeKit.panel(ui("RXDateRange.leaveRequest"), 190.0, days,
                DateTimeKit.pair(ui("common.from"), from), DateTimeKit.pair(ui("common.to"), to),
                DateTimeKit.text(ui("RXDateRange.18DaysLeftThisYear"), "hint"));
        return new Node[] {view, panel};
    }

    private static Node[] sprintPlanner() {
        LocalDate start = nextMonday(LocalDate.now());
        RXDateRangeView view = new RXDateRangeView(RXDateRange.of(start, start.plusDays(11)));
        view.getStyleClass().add("accent-teal");
        view.setMonthCount(1);
        view.setShowWeekNumbers(true);
        Label length = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : count("common.day", view.getValue().lengthInDays()), view.valueProperty());
        Label first = DateTimeKit.bound("body", () -> view.getValue() == null ? "–"
                : DateTimeKit.day(view.getValue().start()), view.valueProperty());
        Label last = DateTimeKit.bound("body", () -> view.getValue() == null ? "–"
                : DateTimeKit.day(view.getValue().end()), view.valueProperty());
        VBox panel = DateTimeKit.panel(ui("common.sprint24"), 190.0, length,
                DateTimeKit.pair(ui("RXDateRange.starts"), first), DateTimeKit.pair(ui("RXDateRange.ends"), last),
                NavKit.wrapped(ui("RXDateRange.goalShipTheNewCheckout"), "hint"));
        return new Node[] {view, panel};
    }

    private static LocalDate nextMonday(LocalDate day) {
        return day.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
    }
}
