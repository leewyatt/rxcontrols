package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import io.github.leewyatt.rxcontrols.RXHierarchyView.LevelAlignment;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.ZoomControls;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Showcase for {@link RXHierarchyView}: the departments of a company, with plain cards or with
 * cards that hold a description and a button, in a scroll pane or a zoom pane. The panel covers
 * the direction, the gaps, the alignment of the levels, the corners of the lines, collapsing, the
 * selection, the animation and right-to-left, and adds, renames, moves and removes departments while the view is shown.
 */
public class RXHierarchyViewShowcase extends RXShowcaseApplication {

    private enum Chart {
        COMPANY("Departments"), CHAIN("One below the other"), LARGE("400 departments"), NONE("No departments");

        private final String label;

        Chart(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Cards {
        PLAIN("Text"), DETAILED("Description and button");

        private final String label;

        Cards(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Holder {
        SCROLL_PANE("ScrollPane"), ZOOM_PANE("RXZoomPane");

        private final String label;

        Holder(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Selecting {
        SINGLE("One"), MULTIPLE("Several"), NONE("Nothing (no model)");

        private final String label;

        Selecting(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private record Department(String name, String description) {

        @Override
        public String toString() {
            return name;
        }
    }

    private final RXHierarchyView<Department> view = new RXHierarchyView<>();
    private final MultipleSelectionModel<TreeItem<Department>> selection = view.getSelectionModel();
    private final StackPane holder = new StackPane();
    private final Label status = new Label("Double-click a card, or press Enter");
    private int added;

    @Override
    protected String title() {
        return "RXHierarchyView";
    }

    @Override
    protected String subtitle() {
        return "Cards and lines that show who or what is below whom";
    }

    @Override
    protected double sceneWidth() {
        return 1240.0;
    }

    @Override
    protected double sceneHeight() {
        return 800.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-hierarchy-view-showcase.css").toExternalForm();
    }

    // ==================== Preview ====================

    @Override
    protected Node createPreview() {
        view.setRoot(createChart(Chart.COMPANY));
        view.setCollapsible(true);
        view.setPlaceholder(new Label("There are no departments"));
        view.setOnAction(event -> status.setText("Activated: " + event.getTreeItem().getValue()));
        hold(Holder.SCROLL_PANE);

        VBox preview = new VBox(12.0, holder, status);
        preview.getStyleClass().add("hierarchy-view-preview");
        VBox.setVgrow(holder, Priority.ALWAYS);
        return preview;
    }

    private void hold(Holder value) {
        // The view can only be in one of them.
        holder.getChildren().clear();
        if (value == Holder.ZOOM_PANE) {
            RXZoomPane zoomPane = new RXZoomPane(view);
            VBox.setVgrow(zoomPane, Priority.ALWAYS);
            holder.getChildren().add(new VBox(8.0, zoomPane, new ZoomControls(zoomPane)));
        } else {
            ScrollPane scrollPane = new ScrollPane(view);
            scrollPane.setFitToWidth(true);
            scrollPane.setFitToHeight(true);
            scrollPane.setPannable(true);
            holder.getChildren().add(scrollPane);
        }
    }

    private final class DepartmentCell extends RXHierarchyCell<Department> {

        private final Label name = new Label();
        private final Label description = new Label();
        private final Button contact = new Button("Contact");
        private final VBox card = new VBox(6.0, name, description, contact);

        private DepartmentCell() {
            getStyleClass().add("department-cell");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            name.getStyleClass().add("name");
            description.getStyleClass().add("description");
            description.setWrapText(true);
            card.setMaxWidth(190.0);
            contact.setOnAction(event -> status.setText("Contact: " + getItem()));
        }

        @Override
        protected void updateItem(Department department, boolean empty) {
            super.updateItem(department, empty);
            if (empty || department == null) {
                setGraphic(null);
                return;
            }
            name.setText(department.name());
            description.setText(department.description());
            setGraphic(card);
        }
    }

    // ==================== Sections ====================

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Chart", chartGrid()),
                section("Layout", layoutGrid()),
                section("Collapsing", collapsingGrid()),
                section("Selection", selectionGrid()),
                section("Changes", changesGrid()),
                section("Animation", animationGrid()),
                section("View", viewGrid()));
    }

    private Node chartGrid() {
        ChoiceBox<Chart> chart = new ChoiceBox<>();
        chart.getItems().setAll(Chart.values());
        chart.setValue(Chart.COMPANY);
        chart.valueProperty().addListener((obs, old, value) -> {
            view.setRoot(createChart(value));
            view.scrollTo(view.getRoot(), RXScrollAlignment.CENTER);
        });
        ChoiceBox<Cards> cards = new ChoiceBox<>();
        cards.getItems().setAll(Cards.values());
        cards.setValue(Cards.PLAIN);
        cards.valueProperty().addListener((obs, old, value) ->
                view.setCellFactory(value == Cards.DETAILED ? hierarchyView -> new DepartmentCell() : null));
        CheckBox upperCase = new CheckBox("Upper-case names (converter)");
        upperCase.disableProperty().bind(cards.valueProperty().isEqualTo(Cards.DETAILED));
        upperCase.selectedProperty().addListener((obs, old, checked) ->
                view.setConverter(checked ? new UpperCaseConverter() : null));
        CheckBox showRoot = new CheckBox("Show the root");
        showRoot.selectedProperty().bindBidirectional(view.showRootProperty());
        ChoiceBox<Holder> place = new ChoiceBox<>();
        place.getItems().setAll(Holder.values());
        place.setValue(Holder.SCROLL_PANE);
        place.valueProperty().addListener((obs, old, value) -> hold(value));
        return createGrid(
                row("Data", chart),
                row("Cards", cards),
                row(upperCase),
                row(showRoot),
                row("Inside", place),
                row(hint("Drag next to the cards to move the chart. In the zoom pane, the wheel or a pinch zooms.")));
    }

    private Node layoutGrid() {
        ChoiceBox<Direction> direction = new ChoiceBox<>();
        direction.getItems().setAll(Direction.values());
        direction.valueProperty().bindBidirectional(view.directionProperty());
        Slider siblingGap = createSlider(0.0, 120.0, view.getSiblingGap());
        view.siblingGapProperty().bind(siblingGap.valueProperty());
        Slider branchGap = createSlider(0.0, 120.0, view.getBranchGap());
        view.branchGapProperty().bind(branchGap.valueProperty());
        Slider levelGap = createSlider(0.0, 120.0, view.getLevelGap());
        view.levelGapProperty().bind(levelGap.valueProperty());
        ChoiceBox<LevelAlignment> alignment = new ChoiceBox<>();
        alignment.getItems().setAll(LevelAlignment.values());
        alignment.valueProperty().bindBidirectional(view.levelAlignmentProperty());
        Slider radius = createSlider(0.0, 40.0, view.getConnectorRadius());
        view.connectorRadiusProperty().bind(radius.valueProperty());
        return createGrid(
                row("Direction", direction),
                row("Sibling gap", siblingGap, createValueLabel(siblingGap, "%.0f px")),
                row("Branch gap", branchGap, createValueLabel(branchGap, "%.0f px")),
                row("Level gap", levelGap, createValueLabel(levelGap, "%.0f px")),
                row("Level alignment", alignment),
                row("Line corners", radius, createValueLabel(radius, "%.0f px")),
                row(hint("The alignment shows where the cards of a level differ in height, or in width if the chart "
                        + "grows to a side. Cards with a description do.")));
    }

    private Node collapsingGrid() {
        CheckBox collapsible = new CheckBox("Collapsible");
        collapsible.selectedProperty().bindBidirectional(view.collapsibleProperty());
        Button all = new Button("Expand all");
        all.setOnAction(event -> view.expandAll());
        Button none = new Button("Collapse all");
        none.setOnAction(event -> view.collapseAll());
        Button first = new Button("First two levels");
        first.setOnAction(event -> view.expandToLevel(1));
        HBox buttons = controls(all, none);
        buttons.disableProperty().bind(collapsible.selectedProperty().not());
        first.disableProperty().bind(collapsible.selectedProperty().not());
        return createGrid(
                row(collapsible),
                row(buttons),
                row(controls(first)),
                row(hint("With the keyboard: the arrow that leads to the children expands a branch, + and - expand "
                        + "and collapse it, and * expands it together with its siblings.")));
    }

    private Node selectionGrid() {
        ChoiceBox<Selecting> selecting = new ChoiceBox<>();
        selecting.getItems().setAll(Selecting.values());
        selecting.setValue(Selecting.SINGLE);
        selecting.valueProperty().addListener((obs, old, value) -> {
            selection.clearSelection();
            selection.setSelectionMode(value == Selecting.MULTIPLE ? SelectionMode.MULTIPLE : SelectionMode.SINGLE);
            view.setSelectionModel(value == Selecting.NONE ? null : selection);
        });
        Label selected = new Label();
        selected.textProperty().bind(Bindings.createStringBinding(
                () -> String.valueOf(selection.getSelectedItems().size()), selection.getSelectedItems()));
        Label cursor = new Label();
        showName(cursor, view.getFocusedItem());
        view.focusedItemProperty().addListener((obs, old, item) -> showName(cursor, item));
        ChoiceBox<RXScrollAlignment> alignment = new ChoiceBox<>();
        alignment.getItems().setAll(RXScrollAlignment.values());
        alignment.setValue(RXScrollAlignment.CENTER);
        Button go = new Button("Scroll to selected");
        go.disableProperty().bind(nothingSelected());
        go.setOnAction(event -> view.scrollTo(selection.getSelectedItem(), alignment.getValue()));
        return createGrid(
                row("Click selects", selecting),
                row("Selected", selected),
                row("Cursor", cursor),
                row("Alignment", alignment),
                row(controls(go)),
                row(hint("With several, hold Shift or the shortcut key to add a card or to take it out.")));
    }

    // Also the new one after the item was renamed.
    private static void showName(Label label, TreeItem<Department> item) {
        label.textProperty().unbind();
        if (item == null) {
            label.setText("–");
        } else {
            label.textProperty().bind(Bindings.createStringBinding(() -> item.getValue().name(), item.valueProperty()));
        }
    }

    private Node changesGrid() {
        Button add = new Button("Add below");
        add.disableProperty().bind(nothingSelected());
        add.setOnAction(event -> addDepartment());
        Button rename = new Button("Rename");
        rename.disableProperty().bind(nothingSelected());
        rename.setOnAction(event -> {
            Department old = selection.getSelectedItem().getValue();
            selection.getSelectedItem().setValue(
                    new Department(old.name() + " and more", old.description()));
        });
        Button first = new Button("Move to the front");
        first.disableProperty().bind(nothingSelected());
        first.setOnAction(event -> moveToFront());
        Button remove = new Button("Remove");
        remove.disableProperty().bind(nothingSelected());
        remove.setOnAction(event -> List.copyOf(selection.getSelectedItems()).forEach(this::remove));
        return createGrid(
                row(controls(add, rename)),
                row(controls(first, remove)),
                row(hint("The changes are made to the tree items. The view follows.")));
    }

    private Node animationGrid() {
        CheckBox animated = new CheckBox("Animated");
        animated.selectedProperty().bindBidirectional(view.animatedProperty());
        Slider duration = createSlider(50.0, 3000.0, view.getAnimationDuration().toMillis());
        view.animationDurationProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(duration.getValue()), duration.valueProperty()));
        return createGrid(
                row(animated),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")),
                row(hint("Make it slow, then collapse, expand or turn the chart while it still moves.")));
    }

    private Node viewGrid() {
        CheckBox rightToLeft = new CheckBox("Right to left");
        rightToLeft.selectedProperty().addListener((obs, old, checked) ->
                view.setNodeOrientation(checked ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));
        CheckBox disabled = new CheckBox("Disabled");
        view.disableProperty().bind(disabled.selectedProperty());
        return createGrid(row(rightToLeft), row(disabled));
    }

    private BooleanBinding nothingSelected() {
        return selection.selectedItemProperty().isNull();
    }

    private static HBox controls(Node... nodes) {
        HBox box = new HBox(10.0, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Label hint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("hint");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    // ==================== Data ====================

    private void addDepartment() {
        TreeItem<Department> parent = selection.getSelectedItem();
        TreeItem<Department> department = department("Department " + ++added, "Has just been founded.");
        parent.getChildren().add(department);
        parent.setExpanded(true);
        view.scrollTo(department);
    }

    private void moveToFront() {
        TreeItem<Department> item = selection.getSelectedItem();
        TreeItem<Department> parent = item.getParent();
        if (parent != null && parent.getChildren().indexOf(item) > 0) {
            parent.getChildren().remove(item);
            parent.getChildren().add(0, item);
            selection.select(item);
        }
    }

    private void remove(TreeItem<Department> item) {
        if (item == view.getRoot()) {
            view.setRoot(null);
        } else if (item.getParent() != null) {
            item.getParent().getChildren().remove(item);
        }
    }

    private static TreeItem<Department> createChart(Chart chart) {
        return switch (chart) {
            case COMPANY -> createCompany();
            case CHAIN -> createChain();
            case LARGE -> createLarge();
            case NONE -> null;
        };
    }

    private static TreeItem<Department> createCompany() {
        return department("Company", "Decides where we go next.",
                department("Production", "Builds everything we sell, in three shifts.",
                        department("Assembly", "Two lines."),
                        department("Paint shop", "Closed on Fridays for cleaning."),
                        department("Quality", "Looks at every tenth piece.")),
                department("Sales", "Talks to customers.",
                        department("Europe", "Offices in Lyon, Graz and Porto."),
                        department("Asia", "Office in Osaka.")),
                department("Research and development", "Works on the products of the year after next.",
                        department("Materials", "Lighter and stronger.",
                                department("Laboratory", "Second floor."),
                                department("Test stand", "Wear ear protection."))));
    }

    private static TreeItem<Department> createChain() {
        TreeItem<Department> root = department("Level 1", "The top of the chain.");
        root.setExpanded(true);
        TreeItem<Department> last = root;
        for (int level = 2; level <= 6; level++) {
            TreeItem<Department> next = department("Level " + level, "Has one card above it.");
            next.setExpanded(true);
            last.getChildren().add(next);
            last = next;
        }
        return root;
    }

    private static TreeItem<Department> createLarge() {
        TreeItem<Department> root = department("Department 1", "Everything else is below.");
        root.setExpanded(true);
        Deque<TreeItem<Department>> parents = new ArrayDeque<>(List.of(root));
        int number = 1;
        while (number < 400) {
            TreeItem<Department> parent = parents.remove();
            for (int i = 0; i < 2 + number % 3 && number < 400; i++) {
                TreeItem<Department> child = department("Department " + ++number, "One of many.");
                child.setExpanded(true);
                parent.getChildren().add(child);
                parents.add(child);
            }
        }
        return root;
    }

    @SafeVarargs
    private static TreeItem<Department> department(String name, String description, TreeItem<Department>... children) {
        TreeItem<Department> item = new TreeItem<>(new Department(name, description));
        item.setExpanded(children.length > 0);
        item.getChildren().addAll(List.of(children));
        return item;
    }

    private static final class UpperCaseConverter extends StringConverter<Department> {

        @Override
        public String toString(Department department) {
            return department.name().toUpperCase();
        }

        @Override
        public Department fromString(String string) {
            return null;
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
