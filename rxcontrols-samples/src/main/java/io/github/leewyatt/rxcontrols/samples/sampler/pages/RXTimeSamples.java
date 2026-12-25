package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXTimePicker;
import io.github.leewyatt.rxcontrols.RXTimeView;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXTime page: time pickers for an alarm on a 12-hour clock and appointment slots
 * within opening hours, and RXTimeView as an inline setting and with a seconds column.
 */
public final class RXTimeSamples {

    private static final double FIELD_WIDTH = 200.0;

    private RXTimeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTime.description"),
                List.of(example("RXTime.usage1"),
                        example("RXTime.usage2")),
                List.of(
                        SampleCard.medium(example("RXTime.alarm.title"),
                                example("RXTime.alarm.hint"),
                                alarm()).forType(RXTimePicker.class),
                        SampleCard.medium(example("RXTime.appointmentSlots.title"),
                                example("RXTime.appointmentSlots.hint"),
                                appointment()).forType(RXTimePicker.class),
                        SampleCard.large(example("RXTime.dailyDigest.title"),
                                example("RXTime.dailyDigest.hint"),
                                digest()).forType(RXTimeView.class),
                        SampleCard.large(example("RXTime.secondsColumn.title"),
                                example("RXTime.secondsColumn.hint"),
                                raceStart()).forType(RXTimeView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node alarm() {
        RXTimePicker picker = new RXTimePicker(LocalTime.of(6, 30));
        picker.setLocale(Locale.US);
        picker.setTwelveHourClock(true);
        return DateTimeKit.field(ui("RXTime.wakeMeAt"), DateTimeKit.icon("alarm-shape", "rose"), picker, FIELD_WIDTH,
                DateTimeKit.text(ui("RXTime.weekdays"), "hint"));
    }

    private static Node appointment() {
        RXTimePicker picker = new RXTimePicker(LocalTime.of(10, 30));
        picker.setMinTime(LocalTime.of(9, 0));
        picker.setMaxTime(LocalTime.of(17, 0));
        picker.setMinuteStep(30);
        picker.setTimeFilter(time -> time.getHour() != 12);
        return DateTimeKit.field(ui("RXTime.appointment"), DateTimeKit.icon("clock-shape", "teal"), picker, FIELD_WIDTH,
                DateTimeKit.text(ui("RXTime.900To1700Closed"), "hint"));
    }

    private static Node digest() {
        RXTimeView view = new RXTimeView(LocalTime.of(8, 0));
        view.getStyleClass().add("accent-indigo");
        view.setMinuteStep(15);
        Label next = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? ui("common.off")
                : DateTimeKit.time(view.getValue()), view.valueProperty());
        Label note = DateTimeKit.text(ui("RXTime.aSummaryOfNewCommentsAnd"), "hint");
        note.setWrapText(true);
        VBox panel = DateTimeKit.panel(ui("RXTime.dailyDigest"), 170.0, next, note);
        return row(view, panel);
    }

    private static Node raceStart() {
        RXTimeView view = new RXTimeView(LocalTime.of(7, 30, 15));
        view.getStyleClass().add("accent-orange");
        view.setShowSeconds(true);
        Label start = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : view.getValue().toString(), view.valueProperty());
        VBox panel = DateTimeKit.panel(ui("RXTime.wave2Start"), 150.0, start,
                DateTimeKit.text(ui("RXTime.cityHalfMarathon"), "hint"));
        return row(view, panel);
    }

    private static Node row(Node view, Node panel) {
        HBox row = new HBox(16.0, view, panel);
        row.setAlignment(Pos.CENTER);
        return row;
    }
}
