package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.stream.RXObservableStream;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Search as you type: the input is debounced, an unchanged query is not sent again, and only the answer to the
 * latest query is shown. Enter, the Search button and the Retry button of the error view search right away, even
 * when the text has not changed. The results sit in an {@code RXStatePane}, whose loading overlay follows the busy
 * callback of {@code switchMapAsync}.
 */
public class SearchDemo extends Application {

    private static final int MIN_QUERY_LENGTH = 2;
    private static final double FAILURE_RATE = 0.2;
    private static final List<String> LANGUAGES = List.of(
            "Ada", "C", "C#", "C++", "Clojure", "COBOL", "Dart", "Elixir", "Elm", "Erlang", "F#", "Fortran", "Go",
            "Groovy", "Haskell", "Java", "JavaScript", "Julia", "Kotlin", "Lisp", "Lua", "MATLAB", "Nim", "OCaml",
            "Pascal", "Perl", "PHP", "Prolog", "Python", "R", "Racket", "Ruby", "Rust", "Scala", "Scheme",
            "Smalltalk", "SQL", "Swift", "TypeScript", "Zig");

    private record SearchResult(String query, List<String> matches) {
    }

    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        Region searchIcon = new Region();
        searchIcon.getStyleClass().add("search-icon");
        RXSizing.lockToPrefSize(searchIcon);

        RXTextField searchField = new RXTextField();
        searchField.setPromptText("Search programming languages");
        searchField.setLeading(searchIcon);
        HBox.setHgrow(searchField, Priority.ALWAYS);
        RXButton searchButton = new RXButton("Search");
        HBox searchBar = new HBox(8.0, searchField, searchButton);
        searchBar.setAlignment(Pos.CENTER_LEFT);

        RXListView<String> resultList = new RXListView<>();
        RXPlaceholder emptyView = new RXPlaceholder("Type at least " + MIN_QUERY_LENGTH + " characters");
        RXButton retryButton = new RXButton("Retry");
        RXPlaceholder errorView = new RXPlaceholder("Search failed");
        errorView.getActions().add(retryButton);

        RXStatePane results = new RXStatePane();
        results.setContent(resultList);
        results.setEmptyContent(emptyView);
        results.setErrorContent(errorView);
        results.setLoadingText("Searching...");
        results.showEmpty();
        VBox.setVgrow(results, Priority.ALWAYS);

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("hint");

        // Typing: wait for a pause, and skip a query that equals the previous one.
        RXObservableStream<String> typed = RXStreams.values(searchField.textProperty())
                .debounce(Duration.millis(300))
                .map(String::trim)
                .distinctUntilChanged();

        // Enter, Search or Retry: search right away, even for an unchanged query.
        RXObservableStream<String> forced = RXStreams.merge(
                        RXStreams.events(searchField, ActionEvent.ACTION),
                        RXStreams.events(searchButton, ActionEvent.ACTION),
                        RXStreams.events(retryButton, ActionEvent.ACTION))
                .map(event -> searchField.getText().trim());

        subscription = typed.mergeWith(forced)
                // A short query is answered inside the mapper, so it also replaces a search that is still running.
                .switchMapAsync(query -> query.length() < MIN_QUERY_LENGTH
                        ? CompletableFuture.completedFuture(new SearchResult(query, List.of()))
                        : search(query), results::setLoading)
                .subscribe(
                        result -> {
                            if (result.query().length() < MIN_QUERY_LENGTH) {
                                emptyView.setTitle("Type at least " + MIN_QUERY_LENGTH + " characters");
                                results.showEmpty();
                                statusLabel.setText("");
                            } else if (result.matches().isEmpty()) {
                                emptyView.setTitle("No language matches \"" + result.query() + "\"");
                                results.showEmpty();
                                statusLabel.setText("0 results");
                            } else {
                                resultList.getItems().setAll(result.matches());
                                results.showContent();
                                statusLabel.setText(result.matches().size() + " results for \""
                                        + result.query() + "\"");
                            }
                        },
                        error -> {
                            errorView.setDescription(error.getMessage());
                            results.showError();
                            statusLabel.setText("");
                        });

        VBox root = new VBox(DemoSupport.header("Search as you type",
                "Results follow the latest query only: a slow answer to an older query never replaces a newer one. "
                        + "About one search in five fails on purpose; Retry, Enter or Search tries again."),
                searchBar, results, statusLabel);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 460.0, 520.0));
        primaryStage.setTitle("RXStreams - Search");
        primaryStage.show();
    }

    // Runs on the FX thread; the returned future completes on a background thread.
    private static CompletableFuture<SearchResult> search(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(200, 800);
            if (DemoSupport.fails(FAILURE_RATE)) {
                throw new IllegalStateException("The search service did not answer. (Simulated failure)");
            }
            List<String> matches = LANGUAGES.stream()
                    .filter(language -> language.toLowerCase(Locale.ROOT).contains(needle))
                    .toList();
            return new SearchResult(query, matches);
        });
    }

    @Override
    public void stop() {
        subscription.unsubscribe();
    }

    /**
     * Launches the demo.
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
