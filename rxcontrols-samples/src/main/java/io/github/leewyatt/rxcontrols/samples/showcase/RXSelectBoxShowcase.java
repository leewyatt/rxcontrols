package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Showcase application for {@link RXSelectBox}.
 *
 * <p>Exposes the selection mode (single / multiple), the searchable popup and its
 * no-match placeholder (none, a single row, or a taller {@code RXPlaceholder}), the
 * built-in Clear / Select All actions, {@code visibleRowCount}, and the {@code readOnly} / {@code disabled} states over a
 * virtualized list of items.</p>
 */
public class RXSelectBoxShowcase extends RXShowcaseApplication {

    private static final List<String> LANGUAGES = List.of(
            "Java", "Kotlin", "Scala", "Groovy", "Clojure", "JavaScript", "TypeScript",
            "Python", "Ruby", "Go", "Rust", "C", "C++", "C#", "Swift", "Objective-C",
            "PHP", "Perl", "Haskell", "Elixir", "Erlang", "Dart", "Lua", "R",
            "Julia", "F#", "OCaml", "Zig", "Nim", "Crystal");

    private RXSelectBox<String> selectBox;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXSelectBox";
    }

    @Override
    protected String subtitle() {
        return "Searchable, virtualized single / multiple selector";
    }

    @Override
    protected String windowTitle() {
        return "RXSelectBox Showcase";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-select-box-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        selectBox = new RXSelectBox<>(FXCollections.observableArrayList(LANGUAGES));
        selectBox.setPromptText("Choose a language");
        selectBox.setSearchPromptText("Search languages");
        selectBox.setPrefWidth(200.0);

        Label stateLabel = new Label();
        stateLabel.getStyleClass().add("state-label");
        stateLabel.setWrapText(true);
        stateLabel.textProperty().bind(Bindings.createStringBinding(
                this::describeSelection, selectBox.getSelectionModel().getSelectedItems()));

        VBox box = new VBox(20.0, selectBox, stateLabel);
        box.getStyleClass().add("select-box-preview");
        box.setAlignment(Pos.TOP_CENTER);
        return box;
    }

    private String describeSelection() {
        List<String> selected = selectBox.getSelectedItems();
        if (selected.isEmpty()) {
            return "Nothing selected";
        }
        return "Selected: " + String.join(", ", selected);
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Selection", buildSelectionGrid()),
                section("Search", buildSearchGrid()),
                section("Actions", buildActionsGrid()),
                section("Popup", buildPopupGrid()),
                section("State", buildStateGrid()));
    }

    // ==================== Sections ====================

    private Node buildSelectionGrid() {
        ComboBox<SelectionMode> mode = new ComboBox<>();
        mode.getItems().setAll(SelectionMode.SINGLE, SelectionMode.MULTIPLE);
        mode.setMaxWidth(Double.MAX_VALUE);
        mode.valueProperty().bindBidirectional(selectBox.selectionModeProperty());

        CheckBox autoHide = new CheckBox("hideOnSelect");
        autoHide.selectedProperty().bindBidirectional(selectBox.hideOnSelectProperty());

        return createGrid(
                row("Mode", mode),
                row(autoHide));
    }

    private Node buildSearchGrid() {
        CheckBox searchable = new CheckBox("searchable");
        searchable.selectedProperty().bindBidirectional(selectBox.searchableProperty());

        CheckBox clearOnHide = new CheckBox("clearSearchOnHide");
        clearOnHide.selectedProperty().bindBidirectional(selectBox.clearSearchOnHideProperty());

        // Built once; the choice swaps them in and out.
        Node singleRow = singleRowPlaceholder();
        Node full = fullPlaceholder();
        ComboBox<PlaceholderKind> placeholder = new ComboBox<>();
        placeholder.getItems().setAll(PlaceholderKind.values());
        placeholder.setMaxWidth(Double.MAX_VALUE);
        placeholder.valueProperty().addListener((obs, old, kind) -> selectBox.setPlaceholder(
                kind == PlaceholderKind.SINGLE_ROW ? singleRow : kind == PlaceholderKind.FULL ? full : null));
        placeholder.setValue(PlaceholderKind.SINGLE_ROW);

        return createGrid(
                row(searchable),
                row(clearOnHide),
                row("Placeholder", placeholder));
    }

    /** What the popup shows when the search matches nothing. */
    private enum PlaceholderKind {
        NONE("None"),
        SINGLE_ROW("Single row"),
        FULL("RXPlaceholder");

        private final String label;

        PlaceholderKind(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static Node singleRowPlaceholder() {
        HBox row = new HBox(6.0, searchGlyph(), new Label("No matching languages"));
        row.getStyleClass().add("no-match");
        row.setAlignment(Pos.CENTER);
        return row;
    }

    // Taller than a row, with a description that wraps: the empty popup grows to fit it.
    private static Node fullPlaceholder() {
        RXPlaceholder placeholder = new RXPlaceholder("No matching languages", searchGlyph());
        placeholder.setDescription("Check the spelling, or try a shorter word.");
        return placeholder;
    }

    private static Region searchGlyph() {
        Region glyph = new Region();
        glyph.getStyleClass().add("search-glyph");
        RXSizing.lockToPrefSize(glyph);
        return glyph;
    }

    private Node buildActionsGrid() {
        CheckBox showClear = new CheckBox("clearButtonVisible");
        showClear.selectedProperty().bindBidirectional(selectBox.clearButtonVisibleProperty());

        CheckBox showSelectAll = new CheckBox("selectAllButtonVisible (multiple only)");
        showSelectAll.selectedProperty().bindBidirectional(selectBox.selectAllButtonVisibleProperty());

        return createGrid(
                row(showClear),
                row(showSelectAll));
    }

    private Node buildPopupGrid() {
        Slider rows = createSlider(2.0, 15.0, selectBox.getVisibleRowCount());
        selectBox.visibleRowCountProperty().bind(Bindings.createIntegerBinding(
                () -> (int) Math.round(rows.getValue()), rows.valueProperty()));
        Label rowsValue = createValueLabel(rows, "%.0f");

        return createGrid(
                row("Visible rows", rows, rowsValue));
    }

    private Node buildStateGrid() {
        CheckBox readOnly = new CheckBox("readOnly");
        readOnly.selectedProperty().bindBidirectional(selectBox.readOnlyProperty());

        CheckBox disabled = new CheckBox("disabled");
        selectBox.disableProperty().bind(disabled.selectedProperty());

        return createGrid(
                row(readOnly),
                row(disabled));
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
