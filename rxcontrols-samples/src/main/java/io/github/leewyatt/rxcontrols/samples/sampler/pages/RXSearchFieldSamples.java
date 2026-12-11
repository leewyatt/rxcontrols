package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.samples.support.FileCatalog;
import io.github.leewyatt.rxcontrols.samples.support.FileCatalog.SampleFile;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The RXSearchField page: a word search that records each search, a file catalog that returns the selected file
 * with its folder, and a field with recent searches and no suggestion source.
 */
public final class RXSearchFieldSamples {

    private static final double FIELD_WIDTH = 260.0;

    private static final List<String> WORDS = List.of(
            "java", "javafx", "javafx css", "javadoc", "java records", "javascript", "jakarta ee", "jvm",
            "kotlin", "gradle", "maven", "spring boot", "junit", "virtual threads", "pattern matching",
            "stream api", "sealed classes", "text blocks", "switch expressions", "modules");

    private RXSearchFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "A search field whose popup lists the user's recent searches and then every suggestion of a source, "
                        + "which may answer later, and that reports each search once.",
                List.of("Search boxes where users repeat earlier searches, with suggestions from a service or a large list.",
                        "To complete a field from a local list, with no recent searches, use RXAutoCompleteField or RXAutoCompletion."),
                List.of(
                        SampleCard.medium("Recent searches",
                                "Each search is recorded; click into the empty field or press Down to run one again.",
                                wordSearch()),
                        SampleCard.medium("File search",
                                "Search by name or folder. Choose a file to see its path, or press Enter to submit the text.",
                                fileSearch()),
                        SampleCard.medium("Recent searches only",
                                "Without a suggestion source, the popup lists the recent searches that match the text.",
                                historyOnly())),
                SampleContent.class.getResource("rx-search-field-samples.css").toExternalForm());
    }

    private static Node wordSearch() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText("Search, e.g. \"java\"");
        search.getHistory().setAll("javafx css", "virtual threads");
        search.setSuggestionFactory(query -> {
            String needle = query.toLowerCase(Locale.ROOT);
            return CompletableFuture.completedFuture(WORDS.stream().filter(word -> word.contains(needle)).toList());
        });
        Label searched = picked("Press Enter or pick a row to search");
        search.setOnSubmitted(event -> searched.setText("Searched for \"" + event.getQuery() + "\""));
        return new VBox(10.0, search, searched);
    }

    private static Node fileSearch() {
        RXSearchField<SampleFile> search = sized(new RXSearchField<>());
        search.setPromptText("Search sample files, e.g. \"check\"");
        search.getHistory().setAll("packing", "meeting notes");
        search.setConverter(FileCatalog.FILE_NAME);
        search.setSuggestionCellFactory(view -> new FileCell());
        search.setSuggestionFactory(FileCatalog::search);
        Label result = picked("Choose a file to see its full path");
        search.setOnSubmitted(event -> {
            SampleFile file = event.getItem();
            if (file != null) {
                result.setText(file.path());
            } else {
                result.setText("Searched for \"" + event.getQuery() + "\"");
            }
        });
        return new VBox(10.0, search, result);
    }

    private static Node historyOnly() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText("Search your files");
        search.getHistory().setAll("quarterly report", "budget 2027", "team offsite", "invoice 1043",
                "design review", "release notes", "onboarding checklist", "travel policy");
        Label searched = picked("Click into the field to see the recent searches");
        search.setOnSubmitted(event -> searched.setText("Searched for \"" + event.getQuery() + "\""));
        return new VBox(10.0, search, searched);
    }

    private static Label picked(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("picked");
        label.setWrapText(true);
        label.setMaxWidth(FIELD_WIDTH);
        return label;
    }

    private static <T extends Region> T sized(T field) {
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }

    private static final class FileCell extends RXListCell<SampleFile> {

        private final Label title = new Label();
        private final Label description = new Label();
        private final VBox lines = new VBox(2.0, title, description);

        FileCell() {
            getStyleClass().add("file-cell");
            description.getStyleClass().add("description");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(SampleFile file, boolean empty) {
            super.updateItem(file, empty);
            setText(null);
            if (empty || file == null) {
                setGraphic(null);
            } else {
                title.setText(primaryText(file));
                description.setText(file.folder());
                setGraphic(lines);
            }
        }
    }
}
