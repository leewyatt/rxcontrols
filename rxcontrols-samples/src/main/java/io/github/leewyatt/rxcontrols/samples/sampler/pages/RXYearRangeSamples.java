package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXYearRange;
import io.github.leewyatt.rxcontrols.RXYearRangePicker;
import io.github.leewyatt.rxcontrols.RXYearRangeView;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXYearRange page: year range pickers for a job on a résumé and a warranty that
 * starts this year, and RXYearRangeView driving a chart over a decade and spanning two
 * decades.
 */
public final class RXYearRangeSamples {

    private static final double FIELD_WIDTH = 240.0;
    private static final int FIRST_CHART_YEAR = 2016;
    private static final double[] DOWNLOADS = {12, 18, 25, 31, 46, 58, 64, 81, 97, 120};

    private RXYearRangeSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXYearRange.description"),
                List.of(example("RXYearRange.usage1"),
                        example("RXYearRange.usage2")),
                List.of(
                        SampleCard.medium(example("RXYearRange.workExperience.title"),
                                example("RXYearRange.workExperience.hint"),
                                experience()).forType(RXYearRangePicker.class),
                        SampleCard.medium(example("RXYearRange.extendedWarranty.title"),
                                example("RXYearRange.extendedWarranty.hint"),
                                warranty()).forType(RXYearRangePicker.class),
                        SampleCard.wide(example("RXYearRange.downloadsByYear.title"),
                                example("RXYearRange.downloadsByYear.hint"),
                                downloads()).forType(RXYearRangeView.class),
                        SampleCard.wide(example("RXYearRange.twoDecades.title"),
                                example("RXYearRange.twoDecades.hint"),
                                career()).forType(RXYearRangeView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static Node experience() {
        RXYearRangePicker picker = new RXYearRangePicker(RXYearRange.of(Year.of(2019), Year.of(2024)));
        picker.setStartPromptText(ui("common.from"));
        picker.setEndPromptText(ui("common.to"));
        picker.setMaxYear(Year.now());
        return DateTimeKit.field(ui("RXYearRange.seniorDesignerNorthwind"), DateTimeKit.icon("work-shape", "amber"), picker,
                FIELD_WIDTH);
    }

    private static Node warranty() {
        Year now = Year.now();
        RXYearRangePicker picker = new RXYearRangePicker(RXYearRange.of(now, now.plusYears(2)));
        picker.setMinYear(now);
        Label years = DateTimeKit.bound("result", () -> picker.getValue() == null ? ui("RXYearRange.noCoverage")
                : ui("RXYearRange.coverage").formatted(count("common.year", picker.getValue().lengthInYears())),
                picker.valueProperty());
        return DateTimeKit.field(ui("RXYearRange.laptopWarranty"), DateTimeKit.icon("doc-shape", "teal"), picker, FIELD_WIDTH, years);
    }

    private static Node[] downloads() {
        RXYearRangeView view = new RXYearRangeView(RXYearRange.of(Year.of(2021), Year.of(2024)));
        view.getStyleClass().add("accent-orange");
        view.setDecadeCount(1);
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < DOWNLOADS.length; i++) {
            labels.add("'" + String.valueOf(FIRST_CHART_YEAR + i).substring(2));
        }
        DateTimeKit.Bars bars = new DateTimeKit.Bars("orange", labels, DOWNLOADS);
        Runnable mark = () -> bars.mark(i -> view.getValue() != null
                && view.getValue().contains(Year.of(FIRST_CHART_YEAR + i)));
        view.valueProperty().addListener(observable -> mark.run());
        mark.run();
        Label total = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : ui("RXYearRange.kDownloads").formatted(total(view.getValue())), view.valueProperty());
        VBox chart = new VBox(12.0, DateTimeKit.text(ui("RXYearRange.downloads").formatted(
                FIRST_CHART_YEAR, FIRST_CHART_YEAR + DOWNLOADS.length - 1), "panel-heading"), total, bars);
        chart.getStyleClass().add("side-panel");
        return new Node[] {view, chart};
    }

    private static Node[] career() {
        RXYearRangeView view = new RXYearRangeView(RXYearRange.of(Year.of(2008), Year.of(2021)));
        view.getStyleClass().add("accent-violet");
        Label length = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : count("common.year", view.getValue().lengthInYears()), view.valueProperty());
        Label note = DateTimeKit.text(ui("RXYearRange.miaChenChessClubMember"), "hint");
        note.setWrapText(true);
        VBox panel = DateTimeKit.panel(ui("RXYearRange.membership"), 160.0, length, note);
        return new Node[] {view, panel};
    }

    private static long total(RXYearRange range) {
        long sum = 0;
        for (int i = 0; i < DOWNLOADS.length; i++) {
            if (range.contains(Year.of(FIRST_CHART_YEAR + i))) {
                sum += (long) DOWNLOADS[i];
            }
        }
        return sum;
    }
}
