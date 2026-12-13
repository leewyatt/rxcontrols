package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXFilterField;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;

/**
 * The RXFilterField page: a list filtered on every keystroke, a field whose earlier filters come back on request,
 * and a field with a match count in its trailing slot.
 */
public final class RXFilterFieldSamples {

    private static final double FIELD_WIDTH = 260.0;

    private static final List<String> WORDS = List.of(
            "java", "javafx", "javafx css", "javadoc", "java records", "javascript", "jakarta ee", "jvm",
            "kotlin", "gradle", "maven", "spring boot", "junit", "virtual threads", "pattern matching",
            "stream api", "sealed classes", "text blocks", "switch expressions", "modules");

    private RXFilterFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A filter box for content that follows every keystroke. Nothing pops up while the user types; "
                        + "the search icon or Down lists the earlier filters.",
                List.of("Filter boxes above a list, table or tree that the application narrows as the text changes.",
                        "To search with suggestions from a source and report each search once, use RXSearchField."),
                List.of(
                        SampleCard.medium("Live filter",
                                "The list follows the text. Escape clears the field.",
                                liveFilter()),
                        SampleCard.medium("Earlier filters",
                                "Click the search icon or press Down. Enter, or clicking into the list, remembers the text.",
                                earlierFilters()),
                        SampleCard.medium("Match count",
                                "The trailing slot shows how many entries match.",
                                matchCount())),
                SampleContent.class.getResource("rx-filter-field-samples.css").toExternalForm());
    }

    private static Node liveFilter() {
        RXFilterField filter = sized(new RXFilterField());
        filter.setPromptText("Filter, e.g. \"java\"");
        return new VBox(10.0, filter, filteredList(filter));
    }

    private static Node earlierFilters() {
        RXFilterField filter = sized(new RXFilterField());
        filter.setPromptText("Filter the list");
        filter.getHistory().setAll("javafx", "virtual threads", "classes");
        Label remembered = new Label();
        remembered.getStyleClass().add("readout");
        remembered.setWrapText(true);
        remembered.setMaxWidth(FIELD_WIDTH);
        remembered.textProperty().bind(Bindings.createStringBinding(
                () -> "Remembered: " + String.join(", ", filter.getHistory()), filter.getHistory()));
        return new VBox(10.0, filter, filteredList(filter), remembered);
    }

    private static Node matchCount() {
        RXFilterField filter = sized(new RXFilterField());
        filter.setPromptText("Filter the list");
        ListView<String> list = filteredList(filter);
        Label count = new Label();
        count.getStyleClass().add("match-count");
        count.textProperty().bind(Bindings.size(list.getItems()).asString("%d / " + WORDS.size()));
        filter.setTrailing(count);
        return new VBox(10.0, filter, list);
    }

    // A list of the words that contain the field's text.
    private static ListView<String> filteredList(RXFilterField filter) {
        FilteredList<String> shown = new FilteredList<>(FXCollections.observableArrayList(WORDS));
        filter.textProperty().addListener((obs, old, text) -> {
            String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
            shown.setPredicate(word -> word.contains(needle));
        });
        ListView<String> list = sized(new ListView<>(shown));
        list.setPrefHeight(150.0);
        list.setPlaceholder(new Label("Nothing matches"));
        return list;
    }

    private static <T extends Region> T sized(T node) {
        node.setPrefWidth(FIELD_WIDTH);
        node.setMaxWidth(Region.USE_PREF_SIZE);
        return node;
    }
}
