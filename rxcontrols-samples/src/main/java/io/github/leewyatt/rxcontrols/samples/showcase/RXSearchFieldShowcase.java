package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.samples.demo.RXSearchFieldDemo;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Showcase application for {@link RXSearchField}.
 *
 * <p>The preview searches a generated catalog of 20, 10,000 or 100,000 entries through a simulated service that
 * filters on a background executor. The right pane drives the service (latency, failures, empty answers, and answers
 * that arrive out of order), the request delay, the rows of the popup ({@code visibleRowCount},
 * {@code historyRowLimit}, {@code historyCapacity}, {@code historyFilterFactory}), the converter, the suggestion
 * and history cells and the content shown after a failure ({@code errorContent}), and the field itself ({@code clearable}, {@code searchIconVisible}, {@code editable}, right-to-left, font
 * size). Two more search fields open in an {@code RXDialog} and an {@code RXPopover}, to try Escape and Enter
 * inside an overlay. Under the field, readouts
 * show {@code loading}, {@code error} and {@code popupShowing}, and a log lists each request the service received,
 * how it ended, and each submitted search with its query and item.
 *
 * <p>For a sample file search with thumbnail previews and saved recent searches see {@link RXSearchFieldDemo}.
 */
public class RXSearchFieldShowcase extends RXShowcaseApplication {

    private static final int LOG_LIMIT = 200;

    // The field, its readouts and the log line up in one column.
    private static final double PREVIEW_WIDTH = 380.0;

    // Every other request takes this many times the latency when answers arrive out of order.
    private static final int SLOW_FACTOR = 3;

    private static final List<String> TOPICS = List.of(
            "java", "javafx", "javafx css", "java records", "javadoc", "javascript", "kotlin", "gradle",
            "maven", "spring boot", "junit", "jackson", "jdbc", "jvm tuning", "json", "jakarta ee",
            "lambda", "stream api", "virtual threads", "pattern matching");

    private static final List<String> KINDS = List.of(
            "tutorial", "guide", "example", "reference", "cheat sheet", "faq", "release notes", "talk");

    private static final StringConverter<String> UPPER_CASE = new StringConverter<>() {
        @Override
        public String toString(String value) {
            return value == null ? "" : value.toUpperCase(Locale.ROOT);
        }

        @Override
        public String fromString(String text) {
            return text;
        }
    };

    private static final Callback<RXListView<String>, RXListCell<String>> POSITION_CELLS = view -> new PositionCell();

    private static final Callback<RXListView<String>, RXListCell<String>> RECENT_CELLS = view -> new RecentCell();

    private static final Function<String, Predicate<String>> PREFIX_MATCH = query -> {
        String prefix = query.toLowerCase(Locale.ROOT);
        return entry -> entry != null && entry.toLowerCase(Locale.ROOT).startsWith(prefix);
    };

    private final ListView<String> log = new ListView<>();
    private RXSearchField<String> field;
    private VBox preview;

    // The simulated service; read on the JavaFX thread when a request starts.
    private List<String> catalog = TOPICS;
    private long latencyMillis = 400;
    private boolean failing;
    private boolean answeringNothing;
    private boolean outOfOrder;
    private long requestCount;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXSearchField";
    }

    @Override
    protected String subtitle() {
        return "Search field with recent searches and asynchronous suggestions";
    }

    @Override
    protected String windowTitle() {
        return "RXSearchField Showcase";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-search-field-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        field = new RXSearchField<>();
        field.setPromptText("Search the catalog, e.g. \"java\"");
        field.setPrefWidth(PREVIEW_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        field.getHistory().setAll("javafx css", "java records", "gradle");
        replaceSource();
        field.setOnSubmitted(event -> appendLog(event.getItem() == null
                ? "Submitted \"" + event.getQuery() + "\" as text"
                : "Submitted \"" + event.getQuery() + "\", item \"" + event.getItem() + "\""));

        Label readout = new Label();
        readout.getStyleClass().add("field-readout");
        readout.textProperty().bind(Bindings.createStringBinding(
                () -> "Loading: " + field.isLoading()
                        + "\nError: " + (field.getError() == null ? "—" : field.getError().getMessage())
                        + "\nPopup showing: " + field.isPopupShowing(),
                field.loadingProperty(), field.errorProperty(), field.popupShowingProperty()));

        log.getStyleClass().add("event-log");
        log.setPrefSize(PREVIEW_WIDTH, 220.0);
        log.setMaxWidth(Region.USE_PREF_SIZE);
        log.setFocusTraversable(false);
        Button clearLog = new Button("Clear log");
        clearLog.setOnAction(event -> log.getItems().clear());

        preview = new VBox(14.0, field, readout, log, clearLog);
        preview.getStyleClass().add("search-field-preview");
        preview.setMaxWidth(Region.USE_PREF_SIZE);
        preview.setMaxHeight(Double.MAX_VALUE);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Suggestions", buildSuggestionsGrid()),
                section("Recent searches", buildHistoryGrid()),
                section("Popup", buildPopupGrid()),
                section("Field", buildFieldGrid()));
    }

    // ==================== Sections ====================

    private Node buildSuggestionsGrid() {
        ComboBox<CatalogSize> size = new ComboBox<>();
        size.getItems().setAll(CatalogSize.values());
        size.setValue(CatalogSize.SMALL);
        size.setMaxWidth(Double.MAX_VALUE);
        size.valueProperty().addListener((obs, old, value) -> {
            if (value != null) {
                catalog = catalog(value.entries());
                replaceSource();
            }
        });

        Slider delay = createSlider(0.0, 1000.0, RXSearchField.DEFAULT_REQUEST_DELAY.toMillis());
        delay.valueProperty().addListener((obs, old, value) ->
                field.setRequestDelay(Duration.millis(Math.round(value.doubleValue()))));

        Slider latency = createSlider(0.0, 3000.0, latencyMillis);
        latency.valueProperty().addListener((obs, old, value) -> latencyMillis = Math.round(value.doubleValue()));

        CheckBox fails = new CheckBox("Service fails");
        fails.selectedProperty().addListener((obs, old, value) -> {
            failing = value;
            replaceSource();
        });
        CheckBox nothing = new CheckBox("No suggestions");
        nothing.selectedProperty().addListener((obs, old, value) -> {
            answeringNothing = value;
            replaceSource();
        });
        CheckBox reversed = new CheckBox("Answers out of order");
        reversed.selectedProperty().addListener((obs, old, value) -> outOfOrder = value);

        Label hint = new Label("Out of order: every other request takes " + SLOW_FACTOR + " times as long and "
                + "ignores cancel, so an older answer arrives after a newer one. The field shows only the newest. "
                + "After changing the catalog or the service, click back into the field or press Down: it asks "
                + "again at once instead of showing the old answer.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        return createGrid(
                row("Catalog", size),
                row("Request delay", delay, createValueLabel(delay, "%.0f ms")),
                row("Latency", latency, createValueLabel(latency, "%.0f ms")),
                row(fails),
                row(nothing),
                row(reversed),
                row(hint));
    }

    private Node buildHistoryGrid() {
        Slider capacity = createSlider(0.0, 50.0, RXSearchField.DEFAULT_HISTORY_CAPACITY);
        capacity.valueProperty().addListener((obs, old, value) ->
                field.setHistoryCapacity((int) Math.round(value.doubleValue())));

        Slider rowLimit = createSlider(0.0, 10.0, RXSearchField.DEFAULT_HISTORY_ROW_LIMIT);
        rowLimit.valueProperty().addListener((obs, old, value) ->
                field.setHistoryRowLimit((int) Math.round(value.doubleValue())));

        CheckBox prefix = new CheckBox("Match from the start (history filter factory)");
        prefix.selectedProperty().addListener((obs, old, value) ->
                field.setHistoryFilterFactory(value ? PREFIX_MATCH : RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY));

        Button clear = new Button("Clear recent searches");
        clear.setMaxWidth(Double.MAX_VALUE);
        clear.setOnAction(event -> field.getHistory().clear());

        Label hint = new Label("Capacity 0 shows the recent searches but records no new ones. History rows "
                + "caps how many show above the suggestions once there is text.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        return createGrid(
                row("Capacity", capacity, createValueLabel(capacity, "%.0f")),
                row("History rows", rowLimit, createValueLabel(rowLimit, "%.0f")),
                row(prefix),
                row(clear),
                row(hint));
    }

    private Node buildPopupGrid() {
        Slider rows = createSlider(1.0, 20.0, RXSearchField.DEFAULT_VISIBLE_ROW_COUNT);
        rows.valueProperty().addListener((obs, old, value) ->
                field.setVisibleRowCount((int) Math.round(value.doubleValue())));

        CheckBox upperCase = new CheckBox("Upper-case text (converter)");
        upperCase.selectedProperty().addListener((obs, old, value) -> field.setConverter(value ? UPPER_CASE : null));
        CheckBox positions = new CheckBox("Two-line cells (suggestion cell factory)");
        positions.selectedProperty().addListener((obs, old, value) ->
                field.setSuggestionCellFactory(value ? POSITION_CELLS : null));
        CheckBox recent = new CheckBox("Numbered recent searches (history cell factory)");
        recent.selectedProperty().addListener((obs, old, value) ->
                field.setHistoryCellFactory(value ? RECENT_CELLS : null));
        Node retryContent = buildRetryContent();
        CheckBox retry = new CheckBox("Reason and Retry after a failure (error content)");
        retry.selectedProperty().addListener((obs, old, value) -> field.setErrorContent(value ? retryContent : null));

        // The popup opens only while the field has the focus, so the button hands it back first.
        Button show = new Button("Show suggestions");
        show.setMaxWidth(Double.MAX_VALUE);
        show.setOnAction(event -> {
            field.requestFocus();
            field.showSuggestions();
        });

        return createGrid(
                row("Visible rows", rows, createValueLabel(rows, "%.0f")),
                row(upperCase),
                row(positions),
                row(recent),
                row(retry),
                row(show));
    }

    // Shown under the rows in place of the built-in message while the field's error is set.
    private Node buildRetryContent() {
        Label reason = new Label();
        reason.textProperty().bind(Bindings.createStringBinding(
                () -> field.getError() == null ? "" : "Failed: " + field.getError().getMessage(),
                field.errorProperty()));
        reason.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(reason, Priority.ALWAYS);

        Button again = new Button("Retry");
        // The focus stays in the field: a button that took it would also take the field's keys.
        again.setFocusTraversable(false);
        // Closing ends the failed round, and opening again asks the service at once.
        again.setOnAction(event -> {
            field.hideSuggestions();
            field.showSuggestions();
        });

        HBox content = new HBox(8.0, reason, again);
        content.getStyleClass().add("retry-content");
        return content;
    }

    private Node buildFieldGrid() {
        CheckBox clearable = new CheckBox("Clearable");
        clearable.selectedProperty().bindBidirectional(field.clearableProperty());
        CheckBox searchIcon = new CheckBox("Search icon");
        searchIcon.selectedProperty().bindBidirectional(field.searchIconVisibleProperty());
        CheckBox editable = new CheckBox("Editable");
        editable.selectedProperty().bindBidirectional(field.editableProperty());
        CheckBox rtl = new CheckBox("Right to left");
        rtl.selectedProperty().addListener((obs, old, value) -> preview.setNodeOrientation(
                value ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));

        Slider fontSize = createSlider(10.0, 22.0, 13.0);
        fontSize.valueProperty().addListener((obs, old, value) ->
                field.setStyle(String.format(Locale.ROOT, "-fx-font-size: %.0fpx;", value.doubleValue())));

        // Escape inside an overlay: the suggestions first, then the text, then the overlay. With an empty
        // field, Enter is left to the dialog's default button.
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(overlaySearch("Search inside a dialog"));
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        Button inDialog = new Button("Open in dialog");
        inDialog.setMaxWidth(Double.MAX_VALUE);
        inDialog.setOnAction(event -> dialog.show(inDialog));

        RXPopover popover = new RXPopover(overlaySearch("Search inside a popover"));
        Button inPopover = new Button("Open in popover");
        inPopover.setMaxWidth(Double.MAX_VALUE);
        inPopover.setOnAction(event -> popover.show(inPopover));

        Label hint = new Label("In a dialog or popover, Escape first closes the suggestions, then clears the text, "
                + "then closes the overlay. With an empty field, Enter presses the dialog's OK button.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        HBox switches = new HBox(16.0, clearable, searchIcon, editable);
        return createGrid(
                row(switches),
                row(rtl),
                row("Font size", fontSize, createValueLabel(fontSize, "%.0f px")),
                row(inDialog),
                row(inPopover),
                row(hint));
    }

    private Node overlaySearch(String title) {
        RXSearchField<String> search = new RXSearchField<>();
        search.setPrefWidth(PREVIEW_WIDTH);
        search.getHistory().setAll("javafx css", "gradle");
        search.setSuggestionFactory(this::ask);
        search.setOnSubmitted(event -> appendLog("Submitted \"" + event.getQuery() + "\" in an overlay"));
        return new VBox(10.0, new Label(title), search);
    }

    // ==================== Simulated service ====================

    // A new factory every time: the field drops the answer it has, so the next click into the field or Down asks
    // the new source instead of showing the old catalog.
    private void replaceSource() {
        field.setSuggestionFactory(query -> ask(query));
    }

    private CompletionStage<List<String>> ask(String query) {
        long number = ++requestCount;
        boolean slow = outOfOrder && number % 2 == 1;
        long delay = slow ? latencyMillis * SLOW_FACTOR : latencyMillis;
        List<String> source = catalog;
        boolean fail = failing;
        boolean none = answeringNothing;
        appendLog("#" + number + " asked for \"" + query + "\"" + (slow ? " (slow)" : ""));

        CompletableFuture<List<String>> answer = CompletableFuture.supplyAsync(
                () -> answer(query, source, fail, none), CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
        // The service answers on its executor; the log lives on the JavaFX thread.
        answer.whenCompleteAsync((found, failure) -> appendLog(outcome(number, found, failure)), Platform::runLater);
        // A slow answer cannot be cancelled, so it still arrives after a newer request has replaced it.
        return slow ? answer.minimalCompletionStage() : answer;
    }

    private static List<String> answer(String query, List<String> source, boolean fail, boolean none) {
        if (fail) {
            throw new IllegalStateException("The service is unavailable");
        }
        if (none) {
            return List.of();
        }
        String needle = query.toLowerCase(Locale.ROOT);
        return source.stream().filter(entry -> entry.contains(needle)).toList();
    }

    private static String outcome(long number, List<String> found, Throwable failure) {
        if (failure instanceof CancellationException) {
            return "#" + number + " cancelled";
        }
        if (failure != null) {
            Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                    ? failure.getCause() : failure;
            return "#" + number + " failed: " + cause.getMessage();
        }
        return String.format(Locale.ROOT, "#%d answered with %,d suggestions", number, found.size());
    }

    private void appendLog(String line) {
        log.getItems().add(line);
        if (log.getItems().size() > LOG_LIMIT) {
            log.getItems().remove(0);
        }
        log.scrollTo(log.getItems().size() - 1);
    }

    // Topic, kind and number, e.g. "javafx guide 21": a query like "java" matches thousands of entries.
    private static List<String> catalog(int size) {
        if (size <= TOPICS.size()) {
            return TOPICS.subList(0, size);
        }
        List<String> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(TOPICS.get(i % TOPICS.size()) + " " + KINDS.get(i / TOPICS.size() % KINDS.size()) + " " + (i + 1));
        }
        return List.copyOf(entries);
    }

    private enum CatalogSize {
        SMALL("20 entries", 20),
        LARGE("10,000 entries", 10_000),
        HUGE("100,000 entries", 100_000);

        private final String label;
        private final int entries;

        CatalogSize(String label, int entries) {
            this.label = label;
            this.entries = entries;
        }

        int entries() {
            return entries;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    // ==================== Suggestion cell ====================

    // Shows where the suggestion sits among all of them: the cell's index and list view are those of the
    // suggestions, not of the popup's rows. The nodes are fields: updateItem runs each time the cell is re-bound.
    private static final class PositionCell extends RXListCell<String> {

        private final Label text = new Label();
        private final Label position = new Label();
        private final VBox lines = new VBox(2.0, text, position);

        PositionCell() {
            getStyleClass().add("position-cell");
            position.getStyleClass().add("position");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                text.setText(primaryText(item));
                position.setText(String.format(Locale.ROOT, "Suggestion %,d of %,d",
                        getIndex() + 1, getListView().getItems().size()));
                setText(null);
                setGraphic(lines);
            }
        }
    }

    // ==================== History cell ====================

    // Draws the text part of a history row; the history icon and the remove button stay the popup's. The
    // cell's index and list view are those of the recent searches the popup shows.
    private static final class RecentCell extends RXListCell<String> {

        private final Label text = new Label();
        private final Label position = new Label();
        private final HBox line = new HBox(8.0, text, position);

        RecentCell() {
            getStyleClass().add("recent-cell");
            position.getStyleClass().add("position");
            text.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(text, Priority.ALWAYS);
            position.setMinWidth(Region.USE_PREF_SIZE);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                text.setText(item);
                position.setText(String.format(Locale.ROOT, "recent %d of %d",
                        getIndex() + 1, getListView().getItems().size()));
                setText(null);
                setGraphic(line);
            }
        }
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
