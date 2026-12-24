package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXTextView;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTextView page: an article paragraph to select and copy, order details with codes
 * people copy, custom selection colors, a read-only text whose sentences are marked from
 * code, a centered quote and a justified paragraph.
 */
public final class RXTextViewSamples {

    private static final double TEXT_WIDTH = 400.0;

    private RXTextViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTextView.description"),
                List.of(example("RXTextView.usage1"),
                        example("RXTextView.usage2")),
                List.of(
                        SampleCard.large(example("RXTextView.selectAndCopy.title"),
                                example("RXTextView.selectAndCopy.hint"),
                                article()),
                        SampleCard.large(example("RXTextView.codesToCopy.title"),
                                example("RXTextView.codesToCopy.hint"),
                                order()),
                        SampleCard.large(example("RXTextView.selectionColors.title"),
                                example("RXTextView.selectionColors.hint"),
                                colors()),
                        SampleCard.large(example("RXTextView.markedFromCode.title"),
                                example("RXTextView.markedFromCode.hint"),
                                steps()),
                        SampleCard.large(example("RXTextView.centeredQuote.title"),
                                example("RXTextView.centeredQuote.hint"),
                                quote()),
                        SampleCard.large(example("RXTextView.justified.title"),
                                example("RXTextView.justified.hint"),
                                justified())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Select and copy ====================

    private static Node article() {
        RXTextView view = sized(new RXTextView(ui("RXTextView.lighthousesWereOnceKeptByFamilies")));
        view.setLineSpacing(4.0);
        Label count = text("", "hint");
        count.textProperty().bind(Bindings.createStringBinding(() -> {
            int length = view.getSelectedText().length();
            return length == 0 ? ui("common.nothingSelected") : count("common.charactersSelected", length);
        }, view.selectedTextProperty()));
        RXCopyButton copy = new RXCopyButton(ui("common.copy"));
        copy.setContentFactory(() -> RXCopyButton.textContent(view.getSelectedText()));
        copy.disableProperty().bind(view.selectedTextProperty().isEmpty());
        select(view, ui("RXTextView.initialSelection"));
        HBox actions = new HBox(8.0, count, spacer(), copy);
        actions.setAlignment(Pos.CENTER_LEFT);
        return column(view, actions);
    }

    // ==================== Codes to copy ====================

    private static Node order() {
        RXTextView view = sized(new RXTextView(ui("RXTextView.orderNumberRx204807731Tracking")));
        view.getStyleClass().add("mono");
        view.setLineSpacing(6.0);
        RXButton all = plain(ui("RXTextView.selectAll"));
        all.setOnAction(event -> {
            view.requestFocus();
            view.selectAll();
        });
        VBox receipt = new VBox(view);
        receipt.getStyleClass().add("receipt");
        HBox actions = new HBox(8.0, text(ui("RXTextView.pressCtrlOrCmdCTo"), "hint"), spacer(), all);
        actions.setAlignment(Pos.CENTER_LEFT);
        return column(receipt, actions);
    }

    // ==================== Selection colors ====================

    private static Node colors() {
        RXTextView pink = sized(new RXTextView(ui("RXTextView.selectAnyWordsInThisLine")));
        pink.setSelectionFill(Color.web("#ec4899"));
        pink.setSelectedTextFill(Color.WHITE);
        select(pink, ui("RXTextView.pinkSelection"));
        RXTextView amber = sized(new RXTextView(ui("RXTextView.thisOneMarksTextWithA")));
        amber.setSelectionFill(Color.web("#fde68a"));
        amber.setSelectedTextFill(Color.web("#1f2937"));
        select(amber, ui("RXTextView.softAmber"));
        return column(pink, amber);
    }

    // ==================== Marked from code ====================

    private static Node steps() {
        String[] sentences = {
                ui("RXTextView.preheatTheOvenTo200Degrees"),
                ui("RXTextView.cutThePotatoesIntoThinSlices"),
                ui("RXTextView.tossThemWithOilSaltAnd"),
                ui("RXTextView.bakeForTwentyFiveMinutesUntil")};
        RXTextView view = sized(new RXTextView(String.join("", sentences)));
        view.setSelectable(false);
        view.setLineSpacing(4.0);
        view.setSelectionFill(Color.web("#14b8a6", 0.28));
        int[] step = {0};
        Label counter = text("", "hint");
        Runnable mark = () -> {
            int start = 0;
            for (int i = 0; i < step[0]; i++) {
                start += sentences[i].length();
            }
            view.selectRange(start, start + sentences[step[0]].trim().length());
            counter.setText(ui("RXTextView.step").formatted(step[0] + 1, sentences.length));
        };
        mark.run();
        RXButton back = plain(ui("RXTextView.back"));
        back.setOnAction(event -> {
            step[0] = Math.max(0, step[0] - 1);
            mark.run();
        });
        RXButton next = plain(ui("RXTextView.nextStep"));
        next.setOnAction(event -> {
            step[0] = Math.min(sentences.length - 1, step[0] + 1);
            mark.run();
        });
        HBox actions = new HBox(8.0, counter, spacer(), back, next);
        actions.setAlignment(Pos.CENTER_LEFT);
        return column(view, actions);
    }

    // ==================== Centered quote ====================

    private static Node quote() {
        RXTextView view = sized(new RXTextView(ui("RXTextView.aGoodToolDisappearsInYour")));
        view.getStyleClass().add("quote");
        view.setTextAlignment(TextAlignment.CENTER);
        view.setLineSpacing(8.0);
        Label author = text("Lee Wyatt", "hint");
        VBox box = column(view, author);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Justified ====================

    private static Node justified() {
        RXTextView view = sized(new RXTextView(ui("RXTextView.justifiedTextLinesUpWithBoth")));
        view.setTextAlignment(TextAlignment.JUSTIFY);
        view.setLineSpacing(4.0);
        return column(view);
    }

    // ==================== Helpers ====================

    private static void select(RXTextView view, String part) {
        int start = view.getText().indexOf(part);
        view.selectRange(start, start + part.length());
    }

    private static RXTextView sized(RXTextView view) {
        view.setPrefWidth(TEXT_WIDTH);
        return view;
    }

    private static VBox column(Node... nodes) {
        VBox column = new VBox(14.0, nodes);
        column.setPrefWidth(TEXT_WIDTH);
        column.setMaxWidth(Region.USE_PREF_SIZE);
        return column;
    }
}
