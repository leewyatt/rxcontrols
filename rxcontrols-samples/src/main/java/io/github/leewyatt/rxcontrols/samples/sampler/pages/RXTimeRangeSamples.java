package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXTimeRange;
import io.github.leewyatt.rxcontrols.RXTimeRangePicker;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXTimeRange page: a shop's opening hours, a night shift past midnight, a lunch
 * break within limits and clearable quiet hours on a 12-hour clock.
 */
public final class RXTimeRangeSamples {

    private static final double FIELD_WIDTH = 250.0;

    private RXTimeRangeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTimeRange.description"),
                List.of(example("RXTimeRange.usage1"),
                        example("RXTimeRange.usage2")),
                List.of(
                        SampleCard.medium(example("RXTimeRange.openingHours.title"),
                                example("RXTimeRange.openingHours.hint"),
                                openingHours()),
                        SampleCard.medium(example("RXTimeRange.nightShift.title"),
                                example("RXTimeRange.nightShift.hint"),
                                nightShift()),
                        SampleCard.medium(example("RXTimeRange.lunchBreak.title"),
                                example("RXTimeRange.lunchBreak.hint"),
                                lunchBreak()),
                        SampleCard.medium(example("RXTimeRange.quietHours.title"),
                                example("RXTimeRange.quietHours.hint"),
                                quietHours())),
                DateTimeKit.STYLESHEET);
    }

    private static Node openingHours() {
        GridPane grid = new GridPane();
        grid.setHgap(10.0);
        grid.setVgap(10.0);
        grid.setAlignment(Pos.CENTER);
        addDay(grid, 0, ui("RXTimeRange.monFri"), RXTimeRange.of(LocalTime.of(9, 0), LocalTime.of(18, 0)));
        addDay(grid, 1, ui("RXTimeRange.saturday"), RXTimeRange.of(LocalTime.of(10, 0), LocalTime.of(16, 0)));
        addDay(grid, 2, ui("RXTimeRange.sunday"), null);
        HBox title = new HBox(6.0, DateTimeKit.icon("store-shape", "lime"), DateTimeKit.text(ui("RXTimeRange.cornerBakery"), "body"));
        title.setAlignment(Pos.CENTER_LEFT);
        return new VBox(10.0, title, grid);
    }

    private static void addDay(GridPane grid, int row, String day, RXTimeRange hours) {
        RXTimeRangePicker picker = new RXTimeRangePicker(hours);
        picker.setMinuteStep(30);
        picker.setStartPromptText(ui("RXTimeRange.closed"));
        picker.setEndPromptText("");
        picker.setClearable(true);
        picker.setPrefWidth(200.0);
        grid.addRow(row, DateTimeKit.text(day, "hint"), picker);
    }

    private static Node nightShift() {
        RXTimeRangePicker picker = new RXTimeRangePicker(RXTimeRange.of(LocalTime.of(22, 0), LocalTime.of(6, 0)));
        picker.setOrdered(false);
        Label length = DateTimeKit.bound("result", () -> {
            RXTimeRange shift = picker.getValue();
            if (shift == null) {
                return ui("RXTimeRange.noShift");
            }
            String duration = DateTimeKit.duration(shift.duration());
            return shift.end().isBefore(shift.start())
                    ? ui("RXTimeRange.endsTheNextDay").formatted(duration) : duration;
        }, picker.valueProperty());
        return DateTimeKit.field(ui("RXTimeRange.nightShift"), DateTimeKit.icon("moon-shape", "indigo"), picker, FIELD_WIDTH, length);
    }

    private static Node lunchBreak() {
        RXTimeRangePicker picker = new RXTimeRangePicker(RXTimeRange.of(LocalTime.of(12, 0), LocalTime.of(12, 45)));
        picker.setMinTime(LocalTime.of(11, 0));
        picker.setMaxTime(LocalTime.of(15, 0));
        picker.setMinuteStep(15);
        Label length = DateTimeKit.bound("result", () -> picker.getValue() == null ? ui("RXTimeRange.noBreak")
                : DateTimeKit.duration(picker.getValue().duration()), picker.valueProperty());
        return DateTimeKit.field(ui("RXTimeRange.lunchBreak"), DateTimeKit.icon("work-shape", "amber"), picker, FIELD_WIDTH, length);
    }

    private static Node quietHours() {
        RXTimeRangePicker picker = new RXTimeRangePicker(RXTimeRange.of(LocalTime.of(22, 0), LocalTime.of(7, 0)));
        picker.setLocale(Locale.US);
        picker.setTwelveHourClock(true);
        picker.setOrdered(false);
        picker.setClearable(true);
        picker.setStartPromptText(ui("common.off"));
        picker.setEndPromptText("");
        return DateTimeKit.field(ui("common.doNotDisturb"), DateTimeKit.icon("bell-shape", "violet"), picker, FIELD_WIDTH,
                DateTimeKit.text(ui("RXTimeRange.notificationsAreHeldDuringTheseHours"), "hint"));
    }
}
