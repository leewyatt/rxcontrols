package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXDateTimePicker;
import io.github.leewyatt.rxcontrols.RXDateTimeView;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXDateTime page: date-time pickers for a meeting on quarter hours and a departure
 * on a 12-hour clock with seconds, and RXDateTimeView for scheduling a post and for
 * booking within business hours.
 */
public final class RXDateTimeSamples {

    private static final double FIELD_WIDTH = 250.0;

    private RXDateTimeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXDateTime.description"),
                List.of(example("RXDateTime.usage1"),
                        example("RXDateTime.usage2")),
                List.of(
                        SampleCard.medium(example("RXDateTime.meetingStart.title"),
                                example("RXDateTime.meetingStart.hint"),
                                meeting()).forType(RXDateTimePicker.class),
                        SampleCard.medium(example("RXDateTime.12HourClockSeconds.title"),
                                example("RXDateTime.12HourClockSeconds.hint"),
                                departure()).forType(RXDateTimePicker.class),
                        SampleCard.wide(example("RXDateTime.scheduleAPost.title"),
                                example("RXDateTime.scheduleAPost.hint"),
                                schedulePost()).forType(RXDateTimeView.class),
                        SampleCard.wide(example("RXDateTime.businessHours.title"),
                                example("RXDateTime.businessHours.hint"),
                                businessHours()).forType(RXDateTimeView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node meeting() {
        RXDateTimePicker picker = new RXDateTimePicker(LocalDate.now().plusDays(1).atTime(10, 0));
        picker.setMinuteStep(15);
        picker.setMinDateTime(LocalDateTime.now());
        return DateTimeKit.field(ui("RXDateTime.startsAt"), DateTimeKit.icon("calendar-shape", "sky"), picker, FIELD_WIDTH);
    }

    private static Node departure() {
        RXDateTimePicker picker = new RXDateTimePicker(LocalDate.now().plusDays(9).atTime(19, 45, 30));
        picker.setLocale(Locale.US);
        picker.setTwelveHourClock(true);
        picker.setShowSeconds(true);
        return DateTimeKit.field(ui("RXDateTime.departure"), DateTimeKit.icon("clock-shape", "amber"), picker, FIELD_WIDTH);
    }

    private static Node[] schedulePost() {
        RXDateTimeView view = new RXDateTimeView(LocalDate.now().plusDays(1).atTime(9, 0));
        view.getStyleClass().add("accent-pink");
        view.setMinuteStep(5);
        view.setMinDateTime(LocalDateTime.now());
        Label when = DateTimeKit.bound("result", () -> view.getValue() == null ? ui("RXDateTime.pickATime")
                : ui("RXDateTime.goesLive").formatted(DateTimeKit.dayTime(view.getValue())), view.valueProperty());
        when.setWrapText(true);
        Label post = DateTimeKit.text(ui("RXDateTime.ourNewDatePickersAreOut"),
                "agenda-item");
        post.setWrapText(true);
        VBox panel = DateTimeKit.panel(SampleAuthor.NAME + "  " + SampleAuthor.X_HANDLE, 220.0, post, when);
        return new Node[] {view, panel};
    }

    private static Node[] businessHours() {
        RXDateTimeView view = new RXDateTimeView(nextWorkday().atTime(14, 0));
        view.getStyleClass().add("accent-teal");
        view.setMinuteStep(30);
        view.setDateFilter(DateTimeKit::isWeekday);
        view.setTimeFilter(time -> !time.isBefore(LocalTime.of(9, 0)) && time.isBefore(LocalTime.of(17, 0)));
        Label slot = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : DateTimeKit.dayTime(view.getValue()), view.valueProperty());
        slot.setWrapText(true);
        VBox panel = DateTimeKit.panel(ui("RXDateTime.supportCall"), 200.0, slot,
                DateTimeKit.text(ui("RXDateTime.weekdays900To1700"), "hint"),
                DateTimeKit.text(ui("RXDateTime.30MinuteSlots"), "hint"));
        return new Node[] {view, panel};
    }

    private static LocalDate nextWorkday() {
        LocalDate day = LocalDate.now().plusDays(1);
        while (!DateTimeKit.isWeekday(day)) {
            day = day.plusDays(1);
        }
        return day;
    }
}
