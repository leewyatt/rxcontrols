package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDialogContent;
import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.samples.demo.RXFilterFieldDemo;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Showcase application for {@link RXFilterField}.
 *
 * <p>The preview filters a list of 160 entries on every keystroke. Under the field, readouts show
 * {@code popupShowing}, how many entries match and how many filters the history holds, and a log lists each action
 * event the field fires and each change of the history, so Enter, a picked entry and moving the focus to the list
 * can be told apart. The right pane drives the history ({@code historyCapacity}, {@code recordOnFocusLost}, showing
 * it and clearing it), the popup ({@code visibleRowCount}, {@code cellFactory}) and the field itself ({@code clearable},
 * {@code searchIconVisible}, {@code editable}, a match count in the trailing slot, right-to-left, font size). Two
 * more filter fields open in an {@code RXDialog} and an {@code RXPopover}, to try Escape and Enter inside an
 * overlay.
 *
 * <p>For a table of books filtered by title and description, with saved filters, see {@link RXFilterFieldDemo}.
 */
public class RXFilterFieldShowcase extends RXShowcaseApplication {

    private static final int LOG_LIMIT = 200;

    // The field, its readouts, the list and the log line up in one column.
    private static final double PREVIEW_WIDTH = 380.0;

    private static final List<String> TOPICS = List.of(
            "java", "javafx", "javafx css", "java records", "javadoc", "javascript", "kotlin", "gradle",
            "maven", "spring boot", "junit", "jackson", "jdbc", "jvm tuning", "json", "jakarta ee",
            "lambda", "stream api", "virtual threads", "pattern matching");

    private static final List<String> KINDS = List.of(
            "tutorial", "guide", "example", "reference", "cheat sheet", "faq", "release notes", "talk");

    private final FilteredList<String> shown = new FilteredList<>(FXCollections.observableArrayList(catalog()));
    private final ListView<String> log = new ListView<>();
    private final Label matchCount = new Label();
    private RXFilterField field;
    private VBox preview;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXFilterField";
    }

    @Override
    protected String subtitle() {
        return "Filter box that lists earlier filters only on request";
    }

    @Override
    protected String windowTitle() {
        return "RXFilterField Showcase";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-filter-field-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        field = new RXFilterField();
        field.setPromptText("Filter the list, e.g. \"java\"");
        field.setPrefWidth(PREVIEW_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        field.getHistory().setAll("javafx css", "gradle guide", "talk");
        field.textProperty().addListener((obs, old, text) -> shown.setPredicate(matching(text)));
        // A handler, not onAction: with onAction set, Enter would no longer reach a default button.
        field.addEventHandler(ActionEvent.ACTION, event -> appendLog("Action event with \"" + field.getText() + "\""));
        field.getHistory().addListener((ListChangeListener<String>) change ->
                appendLog("History: " + summary(change.getList())));

        matchCount.getStyleClass().add("match-count");
        matchCount.textProperty().bind(Bindings.size(shown).asString("%d / " + shown.getSource().size()));

        Label readout = new Label();
        readout.getStyleClass().add("field-readout");
        readout.textProperty().bind(Bindings.createStringBinding(
                () -> "Popup showing: " + field.isPopupShowing()
                        + "\nMatches: " + shown.size() + " of " + shown.getSource().size()
                        + "\nHistory: " + field.getHistory().size() + " filters",
                field.popupShowingProperty(), shown, field.getHistory()));

        ListView<String> matches = new ListView<>(shown);
        matches.getStyleClass().add("matches");
        matches.setPrefSize(PREVIEW_WIDTH, 180.0);
        matches.setMaxWidth(Region.USE_PREF_SIZE);
        matches.setPlaceholder(new Label("Nothing matches the filter"));

        log.getStyleClass().add("event-log");
        log.setPrefSize(PREVIEW_WIDTH, 130.0);
        log.setMaxWidth(Region.USE_PREF_SIZE);
        log.setFocusTraversable(false);
        Button clearLog = new Button("Clear log");
        clearLog.setOnAction(event -> log.getItems().clear());

        preview = new VBox(14.0, field, readout, matches, log, clearLog);
        preview.getStyleClass().add("filter-field-preview");
        preview.setMaxWidth(Region.USE_PREF_SIZE);
        preview.setMaxHeight(Double.MAX_VALUE);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("History", buildHistoryGrid()),
                section("Popup", buildPopupGrid()),
                section("Field", buildFieldGrid()));
    }

    // ==================== Sections ====================

    private Node buildHistoryGrid() {
        Slider capacity = createSlider(0.0, 50.0, RXFilterField.DEFAULT_HISTORY_CAPACITY);
        capacity.valueProperty().addListener((obs, old, value) ->
                field.setHistoryCapacity((int) Math.round(value.doubleValue())));

        CheckBox onFocusLost = new CheckBox("Record when focus moves on");
        onFocusLost.selectedProperty().bindBidirectional(field.recordOnFocusLostProperty());

        // The history opens only while the field has the focus, so the button hands it back first.
        Button show = new Button("Show history");
        show.setMaxWidth(Double.MAX_VALUE);
        show.setOnAction(event -> {
            field.requestFocus();
            field.showHistory();
        });

        Button clear = new Button("Clear history");
        clear.setMaxWidth(Double.MAX_VALUE);
        clear.setOnAction(event -> field.getHistory().clear());

        Label hint = new Label("Typing never opens the history: click the search icon or press Down. Enter and a "
                + "picked entry record the text. So does moving the focus to another control (click the list, "
                + "press Tab) unless that is switched off; switching to another window never does. Capacity 0 "
                + "keeps the entries but records no new ones. With an empty history the arrow beside the icon "
                + "disappears.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        return createGrid(
                row("Capacity", capacity, createValueLabel(capacity, "%.0f")),
                row(onFocusLost),
                row(show),
                row(clear),
                row(hint));
    }

    private Node buildPopupGrid() {
        Slider rows = createSlider(1.0, 20.0, RXFilterField.DEFAULT_VISIBLE_ROW_COUNT);
        rows.valueProperty().addListener((obs, old, value) ->
                field.setVisibleRowCount((int) Math.round(value.doubleValue())));

        CheckBox counts = new CheckBox("Entries each filter matches (cell factory)");
        counts.selectedProperty().addListener((obs, old, value) ->
                field.setCellFactory(value ? view -> new CountCell() : null));

        Button fill = new Button("Fill the history with 12 filters");
        fill.setMaxWidth(Double.MAX_VALUE);
        fill.setOnAction(event -> field.getHistory().setAll(TOPICS.subList(0, 12)));

        return createGrid(
                row("Visible rows", rows, createValueLabel(rows, "%.0f")),
                row(counts),
                row(fill));
    }

    private Node buildFieldGrid() {
        CheckBox clearable = new CheckBox("Clearable");
        clearable.selectedProperty().bindBidirectional(field.clearableProperty());
        CheckBox searchIcon = new CheckBox("Search icon");
        searchIcon.selectedProperty().bindBidirectional(field.searchIconVisibleProperty());
        CheckBox editable = new CheckBox("Editable");
        editable.selectedProperty().bindBidirectional(field.editableProperty());
        CheckBox count = new CheckBox("Match count in the trailing slot");
        count.selectedProperty().addListener((obs, old, value) -> field.setTrailing(value ? matchCount : null));
        CheckBox rtl = new CheckBox("Right to left");
        rtl.selectedProperty().addListener((obs, old, value) -> preview.setNodeOrientation(
                value ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));

        Slider fontSize = createSlider(10.0, 22.0, 13.0);
        fontSize.valueProperty().addListener((obs, old, value) ->
                field.setStyle(String.format(Locale.ROOT, "-fx-font-size: %.0fpx;", value.doubleValue())));

        // Escape inside an overlay: the history first, then the text, then the overlay. Enter without a
        // highlighted entry is left to the dialog's default button.
        RXDialogContent content = new RXDialogContent();
        content.setHeaderText("Filter inside a dialog");
        content.setContent(overlayFilter());
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        Button inDialog = new Button("Open in dialog");
        inDialog.setMaxWidth(Double.MAX_VALUE);
        inDialog.setOnAction(event -> dialog.show(inDialog));

        RXPopover popover = new RXPopover(new VBox(10.0, new Label("Filter inside a popover"), overlayFilter()));
        Button inPopover = new Button("Open in popover");
        inPopover.setMaxWidth(Double.MAX_VALUE);
        inPopover.setOnAction(event -> popover.show(inPopover));

        Label hint = new Label("In a dialog or popover, Escape first closes the history, then clears the text, "
                + "then closes the overlay. Enter on a highlighted entry takes it; otherwise Enter also presses "
                + "the dialog's OK button.");
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);

        HBox switches = new HBox(16.0, clearable, searchIcon, editable);
        return createGrid(
                row(switches),
                row(count),
                row(rtl),
                row("Font size", fontSize, createValueLabel(fontSize, "%.0f px")),
                row(inDialog),
                row(inPopover),
                row(hint));
    }

    private RXFilterField overlayFilter() {
        RXFilterField filter = new RXFilterField();
        filter.setPrefWidth(PREVIEW_WIDTH);
        filter.getHistory().setAll("javafx css", "gradle guide");
        filter.getHistory().addListener((ListChangeListener<String>) change ->
                appendLog("History in an overlay: " + summary(change.getList())));
        return filter;
    }

    // ==================== Filtered list ====================

    private static Predicate<String> matching(String text) {
        String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return entry -> entry.contains(needle);
    }

    // Topic and kind, e.g. "javafx guide": a filter like "java" leaves dozens of entries.
    private static List<String> catalog() {
        List<String> entries = new ArrayList<>(TOPICS.size() * KINDS.size());
        for (String topic : TOPICS) {
            for (String kind : KINDS) {
                entries.add(topic + " " + kind);
            }
        }
        return entries;
    }

    // The newest filters and how many there are: a full history does not fit one log line.
    private static String summary(List<? extends String> history) {
        final int shownEntries = 3;
        if (history.isEmpty()) {
            return "empty";
        }
        String newest = String.join(", ", history.subList(0, Math.min(shownEntries, history.size())));
        return history.size() > shownEntries ? newest + ", … (" + history.size() + " filters)" : newest;
    }

    private void appendLog(String line) {
        log.getItems().add(line);
        if (log.getItems().size() > LOG_LIMIT) {
            log.getItems().remove(0);
        }
        log.scrollTo(log.getItems().size() - 1);
    }

    // ==================== History cell ====================

    // A whole row of the history popup: the filter and how many entries of the list it matches. It replaces the
    // built-in row, so it has no remove button; Shift+Delete still removes the highlighted filter. The nodes are
    // fields: updateItem runs each time the cell is re-bound.
    private final class CountCell extends RXListCell<String> {

        private final Label text = new Label();
        private final Label count = new Label();
        private final HBox line = new HBox(8.0, text, count);

        CountCell() {
            count.getStyleClass().add("match-count");
            text.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(text, Priority.ALWAYS);
            count.setMinWidth(Region.USE_PREF_SIZE);
            line.setAlignment(Pos.CENTER_LEFT);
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
                count.setText(String.valueOf(shown.getSource().stream().filter(matching(item)).count()));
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
