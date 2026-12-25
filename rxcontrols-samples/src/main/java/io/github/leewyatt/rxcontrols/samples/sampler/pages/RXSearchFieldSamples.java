package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.RXSearchFieldCell;
import io.github.leewyatt.rxcontrols.samples.support.FileCatalog;
import io.github.leewyatt.rxcontrols.samples.support.FileCatalog.SampleFile;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXSearchField page: a word search that records each search, a file catalog that returns the selected file
 * with its folder, a field with recent searches and no suggestion source, and a search whose requests fail until
 * the user retries.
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
                example("RXSearchField.description"),
                List.of(example("RXSearchField.usage1"),
                        example("RXSearchField.usage2")),
                List.of(
                        SampleCard.medium(example("RXSearchField.recentSearches.title"),
                                example("RXSearchField.recentSearches.hint"),
                                wordSearch()),
                        SampleCard.medium(example("RXSearchField.fileSearch.title"),
                                example("RXSearchField.fileSearch.hint"),
                                fileSearch()),
                        SampleCard.medium(example("RXSearchField.recentSearchesOnly.title"),
                                example("RXSearchField.recentSearchesOnly.hint"),
                                historyOnly()),
                        SampleCard.medium(example("RXSearchField.retryAfterAFailure.title"),
                                example("RXSearchField.retryAfterAFailure.hint"),
                                retrySearch())),
                SampleContent.class.getResource("rx-search-field-samples.css").toExternalForm());
    }

    private static Node wordSearch() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText(ui("RXSearchField.searchEGJava"));
        search.getHistory().setAll("javafx css", "virtual threads");
        search.setSuggestionFactory(query -> CompletableFuture.completedFuture(matchingWords(query)));
        Label searched = picked(ui("RXSearchField.pressEnterOrPickARow"));
        search.setOnSubmitted(event -> searched.setText(ui("RXSearchField.searchedFor").formatted(event.getQuery())));
        return new VBox(10.0, search, searched);
    }

    private static Node fileSearch() {
        RXSearchField<SampleFile> search = sized(new RXSearchField<>());
        search.setPromptText(ui("RXSearchField.searchSampleFilesEGCheck"));
        search.getHistory().setAll("packing", "meeting notes");
        search.setConverter(FileCatalog.FILE_NAME);
        search.setCellFactory(view -> new FileCell());
        search.setSuggestionFactory(FileCatalog::search);
        Label result = picked(ui("RXSearchField.chooseAFileToSeeIts"));
        search.setOnSubmitted(event -> {
            SampleFile file = event.getItem();
            if (file != null) {
                result.setText(file.path());
            } else {
                result.setText(ui("RXSearchField.searchedFor").formatted(event.getQuery()));
            }
        });
        return new VBox(10.0, search, result);
    }

    private static Node historyOnly() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText(ui("RXSearchField.searchYourFiles"));
        search.getHistory().setAll("quarterly report", "budget 2027", "team offsite", "invoice 1043",
                "design review", "release notes", "onboarding checklist", "travel policy");
        Label searched = picked(ui("RXSearchField.clickIntoTheFieldToSee"));
        search.setOnSubmitted(event -> searched.setText(ui("RXSearchField.searchedFor").formatted(event.getQuery())));
        return new VBox(10.0, search, searched);
    }

    private static Node retrySearch() {
        RXSearchField<String> search = sized(new RXSearchField<>());
        search.setPromptText(ui("RXSearchField.searchEGJava"));
        search.getHistory().setAll("java records", "gradle");
        AtomicBoolean retrying = new AtomicBoolean();
        String reason = ui("common.theServerCouldNotBeReached");
        Executor service = CompletableFuture.delayedExecutor(400, TimeUnit.MILLISECONDS);
        search.setSuggestionFactory(query -> {
            boolean answers = retrying.getAndSet(false);
            return CompletableFuture.supplyAsync(() -> {
                if (!answers) {
                    throw new IllegalStateException(reason);
                }
                return matchingWords(query);
            }, service);
        });
        search.setErrorContent(retryContent(reason, () -> {
            retrying.set(true);
            // Closing ends the failed request; opening again asks the service at once.
            search.hideSuggestions();
            search.showSuggestions();
        }));
        Label searched = picked(ui("RXSearchField.pressEnterOrPickARow"));
        search.setOnSubmitted(event -> searched.setText(ui("RXSearchField.searchedFor").formatted(event.getQuery())));
        return new VBox(10.0, search, searched);
    }

    private static Node retryContent(String reason, Runnable onRetry) {
        Label message = new Label(reason);
        message.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(message, Priority.ALWAYS);
        Button retry = new Button(ui("common.retry"));
        retry.setMinWidth(Region.USE_PREF_SIZE);
        // Keeps the focus, and with it the keys, in the field.
        retry.setFocusTraversable(false);
        retry.setOnAction(event -> onRetry.run());
        HBox content = new HBox(8.0, message, retry);
        content.setAlignment(Pos.CENTER_LEFT);
        return content;
    }

    private static List<String> matchingWords(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        return WORDS.stream().filter(word -> word.contains(needle)).toList();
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

    // Only the suggestion rows are drawn here; the recent searches stay the built-in rows.
    private static final class FileCell extends RXSearchFieldCell<SampleFile> {

        private final Label title = new Label();
        private final Label description = new Label();
        private final VBox lines = new VBox(2.0, title, description);

        FileCell() {
            getStyleClass().add("file-cell");
            description.getStyleClass().add("description");
        }

        @Override
        protected void updateSuggestion(SampleFile file) {
            title.setText(suggestionText(file));
            description.setText(file.folder());
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setGraphic(lines);
        }
    }
}
