package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListSection;
import io.github.leewyatt.rxcontrols.RXListSectionHeaderCell;
import io.github.leewyatt.rxcontrols.RXListSelectionVisualMode;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXListVisibleRange;
import io.github.leewyatt.rxcontrols.ScrollAlignment;
import io.github.leewyatt.rxcontrols.SmoothScrollMode;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Showcase for {@link RXListView}. Renders a virtualized list of {@value
 * #ITEM_COUNT} rows and exposes the M1 knobs — selection mode and visual mode
 * (row / checkmark / checkbox / auto, the appearance of the single selection) and
 * fixed cell size — plus scroll-to-item / scroll-by controls, clear / restore of the
 * items (showing the placeholder), grouping with sticky and collapsible sections, an
 * activation status line and a live readout of the row count, visible range and
 * selected count, so virtualization and the selection across visual modes can be
 * exercised at scale.
 */
public class RXListViewShowcase extends RXShowcaseApplication {

    private static final int ITEM_COUNT = 10_000;

    private RXListView<Integer> list;
    private ObservableList<Integer> items;
    private final Label actionStatus = new Label("Click to select · double-click to activate");

    @Override
    protected String title() {
        return "RXListView";
    }

    @Override
    protected String subtitle() {
        return ITEM_COUNT + " virtualized rows — flip selection mode / visual mode to see row vs checkbox selection";
    }

    @Override
    protected Node createPreview() {
        items = FXCollections.observableArrayList();
        for (int i = 0; i < ITEM_COUNT; i++) {
            items.add(i);
        }
        list = new RXListView<>(items);
        list.setOnAction(event -> actionStatus.setText("Activated: Item " + event.getItem()));
        list.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                return value == null ? "" : "Item " + value;
            }

            @Override
            public Integer fromString(String string) {
                return Integer.valueOf(string.replace("Item ", "").trim());
            }
        });
        Label placeholder = new Label("No items");
        list.setPlaceholder(placeholder);
        logSelectionChanges();
        return list;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Items", itemsGrid()),
                section("Selection", selectionGrid()),
                section("Row height", cellSizeGrid()),
                section("Sections", sectionsGrid()),
                section("Smooth scroll", smoothScrollGrid()),
                section("Scroll", scrollGrid()),
                section("Metrics", metricsGrid()));
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-list-view-showcase.css").toExternalForm();
    }

    // ==================== Sections ====================

    private Node itemsGrid() {
        Button clear = new Button("Clear items");
        clear.setOnAction(e -> items.clear());
        Button restore = new Button("Restore items");
        restore.setOnAction(e -> {
            items.clear();
            for (int i = 0; i < ITEM_COUNT; i++) {
                items.add(i);
            }
        });
        HBox box = new HBox(8.0, clear, restore);
        box.setAlignment(Pos.CENTER_LEFT);
        return createGrid(
                row(box),
                row(hint("Clearing shows the placeholder and the :empty pseudo-class.")));
    }

    private Node selectionGrid() {
        ChoiceBox<SelectionMode> mode = new ChoiceBox<>(
                FXCollections.observableArrayList(SelectionMode.SINGLE, SelectionMode.MULTIPLE));
        mode.setValue(list.getSelectionMode());
        mode.valueProperty().addListener((obs, old, value) -> list.setSelectionMode(value));

        ChoiceBox<RXListSelectionVisualMode> visual = new ChoiceBox<>(
                FXCollections.observableArrayList(RXListSelectionVisualMode.values()));
        visual.setValue(list.getSelectionVisualMode());
        visual.valueProperty().addListener((obs, old, value) -> list.setSelectionVisualMode(value));

        return createGrid(
                row("Mode", mode),
                row("Visual", visual),
                row(actionStatus),
                row(hint("Visual mode is purely the appearance of one selection — switch it freely without losing "
                        + "state. ROW/CHECKMARK: click replaces, Ctrl toggles, arrows select. CHECKBOX: click "
                        + "toggles, arrows move the cursor, Space toggles. Shift extends a range; Enter or "
                        + "double-click activates.")));
    }

    private Node cellSizeGrid() {
        Slider cellSize = createSlider(20, 72, list.getFixedCellSize());
        cellSize.valueProperty().addListener((obs, old, value) -> {
            if (!cellSize.isDisabled()) {
                list.setFixedCellSize(value.doubleValue());
            }
        });

        Slider estimate = createSlider(40, 160, list.getEstimatedCellSize());
        estimate.valueProperty().addListener((obs, old, value) -> list.setEstimatedCellSize(value.doubleValue()));

        CheckBox variable = new CheckBox("Size rows to content");
        variable.selectedProperty().addListener((obs, old, on) -> {
            cellSize.setDisable(on);
            if (on) {
                // Variable height: each row wraps its text to a different height —
                // standard Labeled wrapText on the cell itself.
                list.setCellFactory(view -> new RXListCell<>() {
                    {
                        setWrapText(true);
                    }

                    @Override
                    protected void updateItem(Integer item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(empty || item == null ? null : describe(item));
                    }
                });
                list.setFixedCellSize(0);
            } else {
                list.setCellFactory(null);
                list.setFixedCellSize(cellSize.getValue());
            }
        });

        return createGrid(
                row("Cell size", cellSize, createValueLabel(cellSize, "%.0f px")),
                row("Variable", variable),
                row("Estimate", estimate, createValueLabel(estimate, "%.0f px")),
                row(hint("Variable height sizes each row to its content (fixedCellSize <= 0, like ListView). "
                        + "Unmeasured rows use the estimate until they scroll into view and are measured.")));
    }

    // Multi-line, varying-length content so variable-height rows wrap to different heights.
    private static String describe(int item) {
        StringBuilder text = new StringBuilder("Item ").append(item).append(" — ");
        int sentences = 1 + (item % 5);
        for (int i = 0; i < sentences; i++) {
            text.append("variable height content that wraps across multiple lines. ");
        }
        return text.toString();
    }

    private Node sectionsGrid() {
        CheckBox grouped = new CheckBox("Group by hundreds");
        grouped.setSelected(false);
        // On: derive a section per hundred (10000 items -> 100 sections). Off: flat.
        grouped.selectedProperty().addListener((obs, old, on) ->
                list.setSectionKeyFactory(on ? value -> value / 100 : null));

        CheckBox headers = new CheckBox("Show headers");
        headers.setSelected(list.isShowSectionHeaders());
        headers.selectedProperty().addListener((obs, old, on) -> list.setShowSectionHeaders(on));

        CheckBox sticky = new CheckBox("Sticky header");
        sticky.setSelected(list.isStickySectionHeader());
        sticky.selectedProperty().addListener((obs, old, on) -> list.setStickySectionHeader(on));

        CheckBox collapsible = new CheckBox("Collapsible sections");
        collapsible.setSelected(list.isCollapsibleSections());
        collapsible.selectedProperty().addListener((obs, old, on) -> list.setCollapsibleSections(on));

        Button expandAll = new Button("Expand all");
        expandAll.setOnAction(e -> list.expandAllSections());
        Button collapseAll = new Button("Collapse all");
        collapseAll.setOnAction(e -> list.collapseAllSections());
        HBox collapseBox = new HBox(8.0, expandAll, collapseAll);
        collapseBox.setAlignment(Pos.CENTER_LEFT);

        Label collapsedKeys = new Label();
        collapsedKeys.textProperty().bind(Bindings.createStringBinding(
                () -> list.getCollapsedSectionKeys().size() + " key(s) collapsed", list.getCollapsedSectionKeys()));

        // A custom header renders its own content; the arrow is still added by the
        // header's skin, and the "Hide arrows" style class shows the CSS opt-out.
        CheckBox customHeaders = new CheckBox("Custom headers");
        customHeaders.selectedProperty().addListener((obs, old, on) ->
                list.setSectionHeaderFactory(on ? view -> new CountingHeader() : null));
        CheckBox hideArrows = new CheckBox("Hide arrows");
        hideArrows.selectedProperty().addListener((obs, old, on) -> {
            if (on) {
                list.getStyleClass().add("hide-arrows");
            } else {
                list.getStyleClass().remove("hide-arrows");
            }
        });
        HBox headerBox = new HBox(12.0, customHeaders, hideArrows);
        headerBox.setAlignment(Pos.CENTER_LEFT);

        Slider headerHeight = createSlider(20, 64, list.getSectionHeaderHeight());
        headerHeight.valueProperty().addListener((obs, old, value) ->
                list.setSectionHeaderHeight(value.doubleValue()));

        Slider spacing = createSlider(0, 40, list.getSectionSpacing());
        spacing.valueProperty().addListener((obs, old, value) -> list.setSectionSpacing(value.doubleValue()));

        TextField sectionKey = new TextField("50");
        sectionKey.setPrefColumnCount(5);
        Button goSection = new Button("Scroll to section");
        goSection.setOnAction(e -> scrollToSection(sectionKey.getText()));
        Button toggleSection = new Button("Toggle section");
        toggleSection.setOnAction(e -> toggleSection(sectionKey.getText()));
        HBox sectionBox = new HBox(8.0, sectionKey, goSection, toggleSection);
        sectionBox.setAlignment(Pos.CENTER_LEFT);

        Label topSection = new Label();
        topSection.textProperty().bind(Bindings.createStringBinding(
                () -> describeSection(list.getVisibleSection()), list.visibleSectionProperty()));

        return createGrid(
                row("Grouping", grouped),
                row("Headers", headers),
                row("Sticky", sticky),
                row("Collapse", collapsible),
                row(collapseBox),
                row("Collapsed", collapsedKeys),
                row("Header", headerBox),
                row("Header h", headerHeight, createValueLabel(headerHeight, "%.0f px")),
                row("Spacing", spacing, createValueLabel(spacing, "%.0f px")),
                row(sectionBox),
                row("Top section", topSection),
                row(hint("Grouping derives sections from the items (no item is moved). Headers are a separate "
                        + "pooled row type and are never selected; arrow keys skip them unless sections are "
                        + "collapsible. With headers off, sections are still computed so scroll-to-section keeps "
                        + "working.")),
                row(hint("Collapsible: click a header (or the sticky one) to collapse it; the keyboard cursor "
                        + "then stops on headers — Space / Enter toggle, Left collapses, Right expands. Collapsed "
                        + "state is kept per key, also while the switch is off or headers are hidden — so "
                        + "toggling a key no section has (yet) is recorded too. Scroll to item expands a "
                        + "collapsed target.")));
    }

    private Node smoothScrollGrid() {
        CheckBox enabled = new CheckBox("Smooth wheel scrolling");
        enabled.setSelected(list.isSmoothScrolling());
        enabled.selectedProperty().addListener((obs, old, value) -> list.setSmoothScrolling(value));

        ChoiceBox<SmoothScrollMode> mode = new ChoiceBox<>(
                FXCollections.observableArrayList(SmoothScrollMode.values()));
        mode.setValue(list.getSmoothScrollMode());
        mode.valueProperty().addListener((obs, old, value) -> list.setSmoothScrollMode(value));

        Slider multiplier = createSlider(0.25, 4.0, list.getWheelMultiplier());
        multiplier.valueProperty().addListener((obs, old, value) -> list.setWheelMultiplier(value.doubleValue()));

        return createGrid(
                row(enabled),
                row("Mode", mode),
                row("Wheel multiplier", multiplier, createValueLabel(multiplier, "%.2fx")));
    }

    private void scrollToSection(String text) {
        try {
            list.scrollToSection(Integer.parseInt(text.trim()), ScrollAlignment.START);
        } catch (NumberFormatException ignored) {
            // Leave an unparseable key alone rather than disrupting the view.
        }
    }

    private void toggleSection(String text) {
        try {
            int key = Integer.parseInt(text.trim());
            list.setSectionExpanded(key, !list.isSectionExpanded(key));
        } catch (NumberFormatException ignored) {
            // Leave an unparseable key alone rather than disrupting the view.
        }
    }

    /** A custom section header: the key plus the section's item count and state. */
    private static final class CountingHeader extends RXListSectionHeaderCell {
        @Override
        protected void updateItem(RXListSection section, boolean empty) {
            super.updateItem(section, empty);
            if (!empty && section != null) {
                String state = isCollapsible() && !isExpanded() ? " · collapsed" : "";
                setText("Hundred " + section.key() + " — " + section.itemCount() + " items" + state);
            }
        }
    }

    private static String describeSection(RXListSection section) {
        return section == null ? "—" : "key " + section.key() + " (" + section.itemCount() + " items)";
    }

    private Node scrollGrid() {
        TextField index = new TextField("5000");
        index.setPrefColumnCount(6);
        ChoiceBox<ScrollAlignment> alignment = new ChoiceBox<>(
                FXCollections.observableArrayList(ScrollAlignment.values()));
        alignment.setValue(ScrollAlignment.NEAREST);
        Button goItem = new Button("Scroll to item");
        goItem.setOnAction(e -> scrollToItem(index.getText(), alignment.getValue()));
        HBox itemBox = new HBox(8.0, index, alignment, goItem);
        itemBox.setAlignment(Pos.CENTER_LEFT);

        Button up = new Button("- 400 px");
        up.setOnAction(e -> list.scrollBy(-400));
        Button down = new Button("+ 400 px");
        down.setOnAction(e -> list.scrollBy(400));
        HBox byBox = new HBox(8.0, up, down);
        byBox.setAlignment(Pos.CENTER_LEFT);

        return createGrid(row(itemBox), row(byBox));
    }

    private void scrollToItem(String text, ScrollAlignment alignment) {
        try {
            list.scrollTo(Integer.parseInt(text.trim()), alignment);
        } catch (NumberFormatException ignored) {
            // Leave an unparseable index alone rather than disrupting the view.
        }
    }

    private Node metricsGrid() {
        Label rows = new Label();
        rows.textProperty().bind(list.rowCountProperty().asString());
        Label range = new Label();
        range.textProperty().bind(Bindings.createStringBinding(
                () -> describe(list.getVisibleRange()), list.visibleRangeProperty()));
        range.setWrapText(true);
        Label selected = new Label();
        selected.textProperty().bind(Bindings.size(list.getSelectionModel().getSelectedIndices()).asString());
        return createGrid(
                row("Rows", rows),
                row("Visible", range),
                row("Selected", selected));
    }

    private static String describe(RXListVisibleRange range) {
        if (range == null || range.isEmpty()) {
            return "—";
        }
        return "items " + range.firstIndex() + ".." + range.lastIndex() + " (" + range.size() + " visible)";
    }

    private void logSelectionChanges() {
        list.getSelectionModel().getSelectedIndices().addListener((ListChangeListener<Integer>) change ->
                System.out.println("RXListView selected indices: "
                        + List.copyOf(list.getSelectionModel().getSelectedIndices())));
    }

    private Label hint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("hint");
        label.setWrapText(true);
        return label;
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
