package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXDateTimeRange;
import io.github.leewyatt.rxcontrols.RXDateTimeRangePicker;
import javafx.scene.Node;
import javafx.scene.control.Label;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXDateTimeRange page: a maintenance window on half hours, a car rental within
 * opening hours, a clearable log search down to the second and an event on a 12-hour clock.
 */
public final class RXDateTimeRangeSamples {

    private static final double FIELD_WIDTH = 400.0;

    private RXDateTimeRangeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXDateTimeRange.description"),
                List.of(example("RXDateTimeRange.usage1"),
                        example("RXDateTimeRange.usage2")),
                List.of(
                        SampleCard.large(example("RXDateTimeRange.maintenanceWindow.title"),
                                example("RXDateTimeRange.maintenanceWindow.hint"),
                                maintenance()),
                        SampleCard.large(example("RXDateTimeRange.carRental.title"),
                                example("RXDateTimeRange.carRental.hint"),
                                carRental()),
                        SampleCard.large(example("RXDateTimeRange.logSearch.title"),
                                example("RXDateTimeRange.logSearch.hint"),
                                logSearch()),
                        SampleCard.large(example("RXDateTimeRange.12HourClock.title"),
                                example("RXDateTimeRange.12HourClock.hint"),
                                event())),
                DateTimeKit.STYLESHEET);
    }

    private static Node maintenance() {
        LocalDate saturday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.SATURDAY));
        RXDateTimeRangePicker picker = new RXDateTimeRangePicker(
                RXDateTimeRange.of(saturday.atTime(22, 0), saturday.plusDays(1).atTime(2, 30)));
        picker.setMinuteStep(30);
        Label length = DateTimeKit.bound("result", () -> picker.getValue() == null ? ui("RXDateTimeRange.noWindow")
                : ui("RXDateTimeRange.downFor").formatted(DateTimeKit.duration(picker.getValue().duration())),
                picker.valueProperty());
        return DateTimeKit.field(ui("RXDateTimeRange.plannedDowntime"), DateTimeKit.icon("bell-shape", "rose"), picker, FIELD_WIDTH,
                length);
    }

    private static Node carRental() {
        LocalDate pickUp = LocalDate.now().plusDays(3);
        RXDateTimeRangePicker picker = new RXDateTimeRangePicker(
                RXDateTimeRange.of(pickUp.atTime(9, 0), pickUp.plusDays(4).atTime(18, 0)));
        picker.setStartPromptText(ui("RXDateTimeRange.pickUp"));
        picker.setEndPromptText(ui("RXDateTimeRange.dropOff"));
        picker.setMinuteStep(30);
        picker.setMinDateTime(LocalDateTime.now());
        picker.setTimeFilter(time -> !time.isBefore(LocalTime.of(8, 0)) && !time.isAfter(LocalTime.of(20, 0)));
        Label days = DateTimeKit.bound("result", () -> picker.getValue() == null ? ui("common.pickYourDates")
                        : count("RXDateTimeRange.rentalDay", rentalDays(picker.getValue())),
                picker.valueProperty());
        return DateTimeKit.field(ui("RXDateTimeRange.rentalPeriod"), DateTimeKit.icon("car-shape", "orange"), picker, FIELD_WIDTH,
                days, DateTimeKit.text(ui("RXDateTimeRange.deskOpen800To20"), "hint"));
    }

    private static Node logSearch() {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        RXDateTimeRangePicker picker = new RXDateTimeRangePicker(RXDateTimeRange.of(now.minusMinutes(45), now));
        picker.setShowSeconds(true);
        picker.setMaxDateTime(now);
        picker.setClearable(true);
        return DateTimeKit.field(ui("RXDateTimeRange.searchLogsBetween"), DateTimeKit.icon("search-shape", "indigo"), picker,
                FIELD_WIDTH, DateTimeKit.text("level:error  service:checkout", "hint"));
    }

    private static Node event() {
        LocalDate day = LocalDate.now().plusWeeks(3).with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
        RXDateTimeRangePicker picker = new RXDateTimeRangePicker(
                RXDateTimeRange.of(day.atTime(18, 30), day.atTime(22, 0)));
        picker.setLocale(Locale.US);
        picker.setTwelveHourClock(true);
        picker.setMinuteStep(15);
        return DateTimeKit.field(ui("RXDateTimeRange.launchParty"), DateTimeKit.icon("calendar-shape", "pink"), picker, FIELD_WIDTH);
    }

    private static long rentalDays(RXDateTimeRange range) {
        long hours = ChronoUnit.HOURS.between(range.start(), range.end());
        return Math.max(1, (hours + 23) / 24);
    }
}
