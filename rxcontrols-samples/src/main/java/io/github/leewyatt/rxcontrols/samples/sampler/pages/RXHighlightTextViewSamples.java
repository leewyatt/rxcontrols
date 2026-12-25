package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXHighlightTextView.MatchRules;
import io.github.leewyatt.rxcontrols.RXTextField;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXHighlightTextView page: a search field that highlights as you type, a log whose
 * lines can be selected and copied, dates and prices found by regular expressions,
 * case-sensitive and case-insensitive matching side by side, a list of questions filtered
 * by the matched state, and highlight colors that read well on light and dark themes.
 */
public final class RXHighlightTextViewSamples {

    private static final double TEXT_WIDTH = 400.0;

    private static final String LOG = "09:41:02  INFO   Server started on port 8080\n"
            + "09:41:05  WARN   Disk is 90% full\n"
            + "09:41:07  ERROR  Payment service did not answer\n"
            + "09:41:09  INFO   Retrying the payment service\n"
            + "09:41:12  ERROR  Payment service did not answer";

    private RXHighlightTextViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXHighlightTextView.description"),
                List.of(example("RXHighlightTextView.usage1"),
                        example("RXHighlightTextView.usage2")),
                List.of(
                        SampleCard.large(example("RXHighlightTextView.searchAsYouType.title"),
                                example("RXHighlightTextView.searchAsYouType.hint"),
                                search()),
                        SampleCard.large(example("RXHighlightTextView.selectAndCopy.title"),
                                example("RXHighlightTextView.selectAndCopy.hint"),
                                selectAndCopy()),
                        SampleCard.large(example("RXHighlightTextView.regularExpressions.title"),
                                example("RXHighlightTextView.regularExpressions.hint"),
                                regex()),
                        SampleCard.large(example("RXHighlightTextView.matchCase.title"),
                                example("RXHighlightTextView.matchCase.hint"),
                                matchCase()),
                        SampleCard.large(example("RXHighlightTextView.filterQuestions.title"),
                                example("RXHighlightTextView.filterQuestions.hint"),
                                questions()),
                        SampleCard.large(example("RXHighlightTextView.highlightColors.title"),
                                example("RXHighlightTextView.highlightColors.hint"),
                                colors())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Search as you type ====================

    private static Node search() {
        RXHighlightTextView view = sized(new RXHighlightTextView(ui("RXHighlightTextView.thisReleaseMakesTheListView")));
        RXTextField field = searchField(ui("RXHighlightTextView.searchTheReleaseNotes"));
        field.textProperty().addListener((obs, old, value) -> view.getKeywords().setAll(words(value)));
        field.setText(ui("RXHighlightTextView.viewRows"));
        Label count = text("", "hint");
        count.textProperty().bind(Bindings.createStringBinding(() -> {
            int matches = view.getHighlightRanges().size();
            return count("RXHighlightTextView.matches", matches);
        }, view.highlightRangesProperty()));
        return column(field, view, count);
    }

    // ==================== Select and copy ====================

    private static Node selectAndCopy() {
        RXHighlightTextView view = new RXHighlightTextView(LOG, "error");
        view.setSelectable(true);
        view.setFocusTraversable(true);
        view.getStyleClass().add("mono");
        view.setLineSpacing(6.0);
        int firstError = LOG.indexOf("09:41:07");
        view.selectRange(firstError, LOG.indexOf('\n', firstError));
        VBox log = new VBox(view);
        log.getStyleClass().add("receipt");
        Label count = text("", "hint");
        count.textProperty().bind(Bindings.createStringBinding(() -> {
            int length = view.getSelectedText().length();
            return length == 0 ? ui("common.nothingSelected") : count("common.charactersSelected", length);
        }, view.selectedTextProperty()));
        RXCopyButton copy = new RXCopyButton(ui("common.copy"));
        copy.setContentFactory(() -> RXCopyButton.textContent(view.getSelectedText()));
        copy.disableProperty().bind(view.selectedTextProperty().isEmpty());
        HBox actions = new HBox(8.0, count, spacer(), copy);
        actions.setAlignment(Pos.CENTER_LEFT);
        return column(log, actions);
    }

    // ==================== Regular expressions ====================

    private static Node regex() {
        RXHighlightTextView view = sized(new RXHighlightTextView(ui("RXHighlightTextView.invoiceSentOn20260314")));
        view.getStyleClass().add("teal");
        view.setMatchRules(MatchRules.REGEX);
        view.getKeywords().setAll("\\d{4}-\\d{2}-\\d{2}", "\\$[\\d,]+\\.\\d{2}");
        Label patterns = text("\\d{4}-\\d{2}-\\d{2}    \\$[\\d,]+\\.\\d{2}", "value");
        return column(patterns, view);
    }

    // ==================== Match case ====================

    private static Node matchCase() {
        RXHighlightTextView ignore = sized(new RXHighlightTextView(ui("RXHighlightTextView.writeJavaJavaOrJavaA"), "java"));
        RXHighlightTextView exact = sized(new RXHighlightTextView(ui("RXHighlightTextView.writeJavaJavaOrJavaA"), "Java"));
        exact.setMatchRules(MatchRules.LITERAL_CASE_SENSITIVE);
        return column(text(ui("RXHighlightTextView.ignoreCaseJava"), "hint"), ignore,
                text(ui("RXHighlightTextView.matchCaseJava"), "hint"), exact);
    }

    // ==================== Filter questions ====================

    private static Node questions() {
        String[][] questionsData = {
                {ui("common.howDoIResetMyPassword"), ui("RXHighlightTextView.openTheSignInPageAnd")},
                {ui("RXHighlightTextView.canIChangeMyEmailAddress"), ui("RXHighlightTextView.yesGoToSettingsThenAccount")},
                {ui("RXHighlightTextView.howLongDoesShippingTake"), ui("RXHighlightTextView.mostOrdersArriveInThreeTo")},
                {ui("RXHighlightTextView.doYouShipAbroad"), ui("RXHighlightTextView.weShipTo40CountriesShipping")},
                {ui("RXHighlightTextView.howDoICancelAnOrder"), ui("RXHighlightTextView.ordersCanBeCancelledFromThe")}};
        RXTextField field = searchField(ui("RXHighlightTextView.searchHelp"));
        VBox list = new VBox(10.0);
        for (String[] question : questionsData) {
            Label title = text(question[0], "name");
            RXHighlightTextView answer = sized(new RXHighlightTextView(question[1]));
            field.textProperty().addListener((obs, old, value) -> answer.getKeywords().setAll(words(value)));
            VBox entry = new VBox(2.0, title, answer);
            BooleanBinding shown = field.textProperty().isEmpty().or(answer.matchedProperty());
            entry.visibleProperty().bind(shown);
            entry.managedProperty().bind(shown);
            list.getChildren().add(entry);
        }
        field.setText(ui("RXHighlightTextView.order"));
        return column(field, list);
    }

    // ==================== Highlight colors ====================

    private static Node colors() {
        RXHighlightTextView standard = sized(new RXHighlightTextView(
                ui("RXHighlightTextView.theDefaultMarkerTakesItsColor"), ui("RXHighlightTextView.defaultMarker")));
        RXHighlightTextView pink = sized(new RXHighlightTextView(ui("RXHighlightTextView.aPinkMarkerDrawsTheEye"),
                ui("RXHighlightTextView.pink")));
        pink.getStyleClass().add("pink");
        RXHighlightTextView sky = sized(new RXHighlightTextView(ui("RXHighlightTextView.aSkyBlueMarkerFeelsCalm"),
                ui("RXHighlightTextView.skyBlue")));
        sky.getStyleClass().add("sky");
        return column(standard, pink, sky);
    }

    // ==================== Helpers ====================

    private static List<String> words(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.asList(value.trim().toLowerCase(Locale.ROOT).split("\\s+"));
    }

    private static RXTextField searchField(String prompt) {
        RXTextField field = new RXTextField();
        field.setPromptText(prompt);
        field.setLeading(icon("search-icon"));
        return field;
    }

    private static RXHighlightTextView sized(RXHighlightTextView view) {
        view.setPrefWidth(TEXT_WIDTH);
        return view;
    }

    private static VBox column(Node... nodes) {
        VBox column = new VBox(12.0, nodes);
        column.setAlignment(Pos.TOP_LEFT);
        column.setPrefWidth(TEXT_WIDTH);
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }
}
