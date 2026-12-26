package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXQuarterPicker;
import io.github.leewyatt.rxcontrols.RXQuarterView;
import io.github.leewyatt.rxcontrols.RXYearQuarter;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.Clock;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXQuarter page: quarter pickers for a report and with a custom text, and
 * RXQuarterView next to a quarter's goals and limited to the quarters with published
 * results.
 */
public final class RXQuarterSamples {

    private static final double FIELD_WIDTH = 200.0;

    private RXQuarterSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXQuarter.description"),
                List.of(example("RXQuarter.usage1"),
                        example("RXQuarter.usage2")),
                List.of(
                        SampleCard.medium(example("RXQuarter.quarterlyReport.title"),
                                example("RXQuarter.quarterlyReport.hint"),
                                report()).forType(RXQuarterPicker.class),
                        SampleCard.medium(example("RXQuarter.customText.title"),
                                example("RXQuarter.customText.hint"),
                                customText()).forType(RXQuarterPicker.class),
                        SampleCard.large(example("RXQuarter.teamGoals.title"),
                                example("RXQuarter.teamGoals.hint"),
                                goals()).forType(RXQuarterView.class),
                        SampleCard.large(example("RXQuarter.publishedResults.title"),
                                example("RXQuarter.publishedResults.hint"),
                                results()).forType(RXQuarterView.class)),
                DateTimeKit.STYLESHEET);
    }

    private static RXYearQuarter current() {
        return RXYearQuarter.now(Clock.systemDefaultZone());
    }

    private static Node report() {
        RXQuarterPicker picker = new RXQuarterPicker(current().minusQuarters(1));
        picker.setMaxQuarter(current());
        Label days = DateTimeKit.bound("hint", () -> picker.getValue() == null ? ui("RXQuarter.noQuarter")
                        : DateTimeKit.shortDay(picker.getValue().firstDay()) + " – "
                        + DateTimeKit.shortDay(picker.getValue().lastDay()),
                picker.valueProperty());
        return DateTimeKit.field(ui("RXQuarter.reportFor"), DateTimeKit.icon("chart-shape", "indigo"), picker, FIELD_WIDTH, days);
    }

    private static Node customText() {
        RXQuarterPicker picker = new RXQuarterPicker(current().plusQuarters(1));
        picker.setConverter(new StringConverter<>() {
            @Override
            public String toString(RXYearQuarter value) {
                return value == null ? "" : "Q" + value.quarter() + " " + value.year();
            }

            @Override
            public RXYearQuarter fromString(String text) {
                if (text == null || text.isBlank()) {
                    return null;
                }
                String[] parts = text.trim().split("\\s+");
                if (parts.length != 2 || !parts[0].toUpperCase(Locale.ROOT).startsWith("Q")) {
                    throw new IllegalArgumentException(ui("RXQuarter.expectedQ12026"));
                }
                return RXYearQuarter.of(Integer.parseInt(parts[1]), Integer.parseInt(parts[0].substring(1)));
            }
        });
        return DateTimeKit.field(ui("RXQuarter.taxFiling"), DateTimeKit.icon("doc-shape", "lime"), picker, FIELD_WIDTH);
    }

    private static Node goals() {
        RXQuarterView view = new RXQuarterView(current());
        view.getStyleClass().add("accent-violet");
        Label heading = DateTimeKit.bound("panel-value", () -> view.getValue() == null ? "–"
                : ui("RXQuarter.goals").formatted(view.getValue().quarter()), view.valueProperty());
        Label first = DateTimeKit.bound("agenda-item", () -> goal(view.getValue(), 0), view.valueProperty());
        Label second = DateTimeKit.bound("agenda-item", () -> goal(view.getValue(), 1), view.valueProperty());
        VBox panel = DateTimeKit.panel(ui("common.designTeam"), 246.0, heading, first, second);
        return new VBox(12.0, view, panel);
    }

    private static Node results() {
        RXYearQuarter latest = current().minusQuarters(1);
        RXQuarterView view = new RXQuarterView(latest);
        view.getStyleClass().add("accent-orange");
        view.setMinQuarter(latest.minusQuarters(5));
        view.setMaxQuarter(latest);
        Label note = DateTimeKit.text(ui("RXQuarter.resultsArePublishedAFewWeeks"), "hint");
        note.setWrapText(true);
        note.setMaxWidth(246.0);
        return new VBox(12.0, view, note);
    }

    private static String goal(RXYearQuarter quarter, int slot) {
        if (quarter == null) {
            return "";
        }
        String[][] goals = {
                {ui("RXQuarter.refreshTheIconSet"), ui("RXQuarter.usabilityStudyForSearch")},
                {ui("RXQuarter.shipTheDarkTheme"), ui("RXQuarter.auditColorContrast")},
                {ui("RXQuarter.newOnboardingFlow"), ui("RXQuarter.motionGuidelines")},
                {ui("RXQuarter.designTokens20"), ui("RXQuarter.yearEndReview")}};
        return goals[quarter.quarter() - 1][slot];
    }
}
