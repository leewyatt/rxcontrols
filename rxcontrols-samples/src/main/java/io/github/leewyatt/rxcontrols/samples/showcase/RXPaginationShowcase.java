package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPaginationModel;
import io.github.leewyatt.rxcontrols.samples.demo.RXPaginationDemo;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.Locale;

/**
 * Showcase application for {@link RXPagination}.
 *
 * <p>Exposes the paging state (total, page size, current page), the display mode, the
 * number of page buttons around the current page and at the ends, the total, page size
 * selector and page jumper, and the font size, right-to-left orientation and disabled
 * state. Under the bar it shows the snapshot of the bar's own model. A page size outside
 * the selector's options shows that the selector keeps the current value without writing
 * it back. For a minimal example see {@link RXPaginationDemo}.</p>
 */
public class RXPaginationShowcase extends RXShowcaseApplication {

    private final RXPagination pagination = new RXPagination();
    private final VBox preview = new VBox(16.0);

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXPagination";
    }

    @Override
    protected String subtitle() {
        return "Page buttons, compact modes, page size and jumper";
    }

    @Override
    protected String windowTitle() {
        return "RXPagination Showcase";
    }

    @Override
    protected double sceneWidth() {
        return 1120.0;
    }

    @Override
    protected Node createPreview() {
        RXPaginationModel model = pagination.getModel();
        model.setTotalItems(1234);
        model.setCurrentPageIndex(5);
        pagination.setTotalVisible(true);

        Label state = new Label();
        state.textProperty().bind(Bindings.createStringBinding(() -> {
            RXPaginationModel.Snapshot snapshot = model.getSnapshot();
            return String.format(Locale.ROOT, "totalItems %d · pageSize %d · pageCount %d · currentPageIndex %d",
                    snapshot.totalItems(), snapshot.pageSize(), snapshot.pageCount(), snapshot.currentPageIndex());
        }, model.snapshotProperty()));

        Label description = new Label("Each button is a Tab stop. The page inputs take Enter, and also commit "
                + "when they lose the focus; Escape drops what was typed. A new page size keeps the first "
                + "item of the current page in view.");
        description.setWrapText(true);
        description.setTextAlignment(TextAlignment.CENTER);
        description.setMaxWidth(560.0);

        preview.getChildren().setAll(pagination, state, description);
        preview.setAlignment(Pos.CENTER);
        preview.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Paging", buildPagingGrid()),
                section("Parts", buildPartsGrid()),
                section("Appearance", buildAppearanceGrid()));
    }

    // ==================== Sections ====================

    private Node buildPagingGrid() {
        RXPaginationModel model = pagination.getModel();
        Slider total = createSlider(0.0, 5000.0, model.getTotalItems());
        total.valueProperty().addListener((observable, was, is) -> model.setTotalItems(is.intValue()));
        Label totalLabel = createValueLabel(total, "%.0f");

        ComboBox<Integer> pageSize = new ComboBox<>();
        // 7 is not one of the selector's options.
        pageSize.getItems().setAll(5, 7, 10, 20, 50, 100);
        pageSize.setValue(model.getPageSize());
        pageSize.setMaxWidth(Double.MAX_VALUE);
        pageSize.valueProperty().addListener((observable, was, is) -> model.setPageSize(is));
        model.pageSizeProperty().addListener((observable, was, is) -> pageSize.setValue(is.intValue()));

        Button first = new Button("First page");
        first.setOnAction(event -> model.setCurrentPageIndex(0));
        Button last = new Button("Last page");
        last.setOnAction(event -> model.setCurrentPageIndex(model.getPageCount() - 1));

        return createGrid(
                row("Total items", total, totalLabel),
                row("Page size", pageSize),
                row("Go to", first, last));
    }

    private Node buildPartsGrid() {
        ComboBox<DisplayMode> mode = new ComboBox<>();
        mode.getItems().setAll(DisplayMode.values());
        mode.setValue(pagination.getDisplayMode());
        mode.setMaxWidth(Double.MAX_VALUE);
        pagination.displayModeProperty().bind(mode.valueProperty());

        Slider siblings = createSlider(0.0, 4.0, pagination.getSiblingCount());
        integerSteps(siblings);
        siblings.valueProperty().addListener((observable, was, is) ->
                pagination.setSiblingCount((int) Math.round(is.doubleValue())));
        Slider boundaries = createSlider(0.0, 3.0, pagination.getBoundaryCount());
        integerSteps(boundaries);
        boundaries.valueProperty().addListener((observable, was, is) ->
                pagination.setBoundaryCount((int) Math.round(is.doubleValue())));

        CheckBox total = new CheckBox("Total");
        total.setSelected(pagination.isTotalVisible());
        pagination.totalVisibleProperty().bind(total.selectedProperty());
        CheckBox selector = new CheckBox("Page size selector");
        pagination.pageSizeSelectorVisibleProperty().bind(selector.selectedProperty());
        CheckBox jumper = new CheckBox("Page jumper");
        pagination.pageJumperVisibleProperty().bind(jumper.selectedProperty());

        return createGrid(
                row("Display mode", mode),
                row("Sibling count", siblings, createValueLabel(siblings, "%.0f")),
                row("Boundary count", boundaries, createValueLabel(boundaries, "%.0f")),
                row(total),
                row(selector),
                row(jumper));
    }

    private Node buildAppearanceGrid() {
        ComboBox<Integer> fontSize = new ComboBox<>();
        fontSize.getItems().setAll(12, 13, 14, 16, 20);
        fontSize.setValue(12);
        fontSize.setMaxWidth(Double.MAX_VALUE);
        fontSize.valueProperty().addListener((observable, was, is) ->
                preview.setStyle("-fx-font-size: " + is + "px;"));

        CheckBox rightToLeft = new CheckBox("Right-to-left");
        rightToLeft.selectedProperty().addListener((observable, was, is) -> pagination.setNodeOrientation(
                is ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT));
        CheckBox disabled = new CheckBox("Disabled");
        pagination.disableProperty().bind(disabled.selectedProperty());

        return createGrid(
                row("Font size", fontSize),
                row(rightToLeft),
                row(disabled));
    }

    private static void integerSteps(Slider slider) {
        slider.setMajorTickUnit(1.0);
        slider.setMinorTickCount(0);
        slider.setSnapToTicks(true);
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
