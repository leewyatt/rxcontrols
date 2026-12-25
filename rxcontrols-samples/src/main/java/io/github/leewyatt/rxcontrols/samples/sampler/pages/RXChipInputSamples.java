package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXChipInput.CustomInputPolicy;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.binding.Bindings;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXChipInput page: free tags, picking only from a list, adding new options to the
 * list, and chips with their own graphic.
 */
public final class RXChipInputSamples {

    private static final double INPUT_WIDTH = 360.0;

    private static final List<String> PEOPLE = List.of("Ada Lovelace", "Alan Turing", "Barbara Liskov",
            "Donald Knuth", "Edsger Dijkstra", "Frances Allen", "Grace Hopper", "John Backus",
            "Ken Thompson", "Margaret Hamilton", "Niklaus Wirth", "Radia Perlman");

    private RXChipInputSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXChipInput.description"),
                List.of(example("RXChipInput.usage1"),
                        example("RXChipInput.usage2")),
                List.of(
                        SampleCard.large(example("RXChipInput.freeTags.title"),
                                example("RXChipInput.freeTags.hint"),
                                freeTags()),
                        SampleCard.large(example("RXChipInput.pickFromAList.title"),
                                example("RXChipInput.pickFromAList.hint"),
                                strictPicker()),
                        SampleCard.large(example("RXChipInput.createNewOptions.title"),
                                example("RXChipInput.createNewOptions.hint"),
                                creatingInput()),
                        SampleCard.large(example("RXChipInput.customChips.title"),
                                example("RXChipInput.customChips.hint"),
                                labelInput())),
                SampleContent.class.getResource("rx-chip-input-samples.css").toExternalForm());
    }

    private static Node freeTags() {
        RXChipInput<String> input = sized(new RXChipInput<>());
        input.setPromptText(ui("RXChipInput.addATag"));
        input.setCustomInputPolicy(CustomInputPolicy.FREE);
        input.getSeparatorKeys().add(KeyCode.COMMA);
        input.getChips().setAll("javafx", ui("common.desktopTag"), ui("common.uiTag"));
        return input;
    }

    private static Node strictPicker() {
        RXChipInput<String> input = sized(new RXChipInput<>());
        input.setPromptText(ui("RXChipInput.addAReviewer"));
        input.setCustomInputPolicy(CustomInputPolicy.STRICT);
        input.getSuggestions().setAll(PEOPLE);
        input.getChips().setAll("Grace Hopper", "Alan Turing");
        return input;
    }

    private static Node creatingInput() {
        RXChipInput<String> input = sized(new RXChipInput<>());
        input.setPromptText(ui("RXChipInput.addATopic"));
        input.setCustomInputPolicy(CustomInputPolicy.CREATE);
        input.getSuggestions().setAll(ui("common.layout"), ui("common.styling"), ui("common.animation"), ui("common.accessibility"));
        input.getChips().setAll(ui("common.layout"));
        Label count = new Label();
        count.getStyleClass().add("chip-count");
        count.textProperty().bind(Bindings.size(input.getSuggestions()).asString(ui("RXChipInput.topicsToChooseFrom")));
        return new VBox(10.0, input, count);
    }

    private static Node labelInput() {
        RXChipInput<String> input = sized(new RXChipInput<>());
        input.setPromptText(ui("RXChipInput.addALabel"));
        input.setCustomInputPolicy(CustomInputPolicy.STRICT);
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put(ui("RXChipInput.bug"), "bug");
        labels.put(ui("RXChipInput.feature"), "feature");
        labels.put(ui("RXChipInput.docs"), "docs");
        labels.put(ui("RXChipInput.question"), "question");
        labels.put(ui("RXChipInput.performance"), "performance");
        input.getSuggestions().setAll(labels.keySet());
        input.setChipFactory(label -> {
            Region dot = new Region();
            dot.getStyleClass().addAll("label-dot", labels.get(label));
            RXSizing.lockToPrefSize(dot);
            RXChip chip = new RXChip(label, dot);
            chip.setRemovable(true);
            return chip;
        });
        input.getChips().setAll(ui("RXChipInput.bug"), ui("RXChipInput.performance"));
        return input;
    }

    private static <T> RXChipInput<T> sized(RXChipInput<T> input) {
        input.setPrefWidth(INPUT_WIDTH);
        input.setMaxWidth(Region.USE_PREF_SIZE);
        return input;
    }
}
