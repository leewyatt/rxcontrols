package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXDateRange;
import io.github.leewyatt.rxcontrols.RXWeekRangePicker;
import io.github.leewyatt.rxcontrols.RXWeekRangeView;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXWeekRange page: week range pickers for a sprint and for comparing two periods,
 * and RXWeekRangeView as a release plan over two months and as a one-month planner that
 * starts this week.
 */
public final class RXWeekRangeSamples {

    private static final double FIELD_WIDTH = 250.0;

    private RXWeekRangeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXWeekRange.description"),
                List.of(example("RXWeekRange.usage1"),
                        example("RXWeekRange.usage2")),
                List.of(
                        SampleCard.medium(example("RXWeekRange.sprint.title"),
                                example("RXWeekRange.sprint.hint"),
                                sprint()).forType(RXWeekRangePicker.class),
                        SampleCard.medium(example("RXWeekRange.comparePeriods.title"),
                                example("RXWeekRange.comparePeriods.hint"),
                                compare()).forType(RXWeekRangePicker.class),
                        SampleCard.wide(example("RXWeekRange.releasePlan.title"),
                                example("RXWeekRange.releasePlan.hint"),
                                releasePlan()).forType(RXWeekRangeView.class),
                        SampleCard.wide(example("RXWeekRange.planAhead.title"),
                                example("RXWeekRange.planAhead.hint"),
                                planAhead()).forType(RXWeekRangeView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node sprint() {
        LocalDate monday = thisMonday();
        RXWeekRangePicker picker = new RXWeekRangePicker(RXDateRange.of(monday, monday.plusDays(13)));
        picker.setWeekFields(WeekFields.ISO);
        Label weeks = DateTimeKit.bound("result", () -> picker.getValue() == null ? ui("RXWeekRange.noSprint")
                : count("common.week", weeks(picker.getValue())), picker.valueProperty());
        return DateTimeKit.field(ui("common.sprint24"), DateTimeKit.icon("flag-shape", "orange"), picker, FIELD_WIDTH, weeks);
    }

    private static Node compare() {
        LocalDate monday = thisMonday();
        RXWeekRangePicker current = new RXWeekRangePicker(RXDateRange.of(monday.minusWeeks(3), monday.plusDays(6)));
        RXWeekRangePicker previous = new RXWeekRangePicker(
                RXDateRange.of(monday.minusWeeks(7), monday.minusWeeks(4).plusDays(6)));
        current.setWeekFields(WeekFields.ISO);
        previous.setWeekFields(WeekFields.ISO);
        VBox box = new VBox(14.0,
                DateTimeKit.field(ui("RXWeekRange.thisPeriod"), DateTimeKit.icon("chart-shape", "indigo"), current, FIELD_WIDTH),
                DateTimeKit.field(ui("RXWeekRange.comparedWith"), DateTimeKit.icon("chart-shape", "pink"), previous, FIELD_WIDTH));
        box.setFillWidth(false);
        return box;
    }

    private static Node[] releasePlan() {
        LocalDate monday = thisMonday().plusWeeks(1);
        RXWeekRangeView view = new RXWeekRangeView(RXDateRange.of(monday, monday.plusWeeks(4).minusDays(1)));
        view.getStyleClass().add("accent-indigo");
        view.setWeekFields(WeekFields.ISO);
        Label length = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : count("common.week", weeks(view.getValue())), view.valueProperty());
        Label first = DateTimeKit.bound("body", () -> view.getValue() == null ? "–"
                : "W" + view.getValue().start().get(WeekFields.ISO.weekOfWeekBasedYear()), view.valueProperty());
        Label last = DateTimeKit.bound("body", () -> view.getValue() == null ? "–"
                : "W" + view.getValue().end().get(WeekFields.ISO.weekOfWeekBasedYear()), view.valueProperty());
        VBox panel = DateTimeKit.panel(ui("common.release32"), 160.0, length,
                DateTimeKit.pair(ui("RXWeekRange.firstWeek"), first), DateTimeKit.pair(ui("RXWeekRange.lastWeek"), last));
        return new Node[] {view, panel};
    }

    private static Node[] planAhead() {
        LocalDate monday = thisMonday();
        RXWeekRangeView view = new RXWeekRangeView(RXDateRange.of(monday.plusWeeks(1), monday.plusWeeks(3).minusDays(1)));
        view.getStyleClass().add("accent-orange");
        view.setMonthCount(1);
        view.setWeekFields(WeekFields.ISO);
        view.setMinWeek(monday);
        Label length = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : count("common.week", weeks(view.getValue())), view.valueProperty());
        Label note = DateTimeKit.text(ui("RXWeekRange.holidayCampaignSocialPostsAndTwo"), "hint");
        note.setWrapText(true);
        VBox panel = DateTimeKit.panel(ui("RXWeekRange.campaign"), 180.0, length, note);
        return new Node[] {view, panel};
    }

    private static long weeks(RXDateRange range) {
        return (range.lengthInDays() + 6) / 7;
    }

    private static LocalDate thisMonday() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
