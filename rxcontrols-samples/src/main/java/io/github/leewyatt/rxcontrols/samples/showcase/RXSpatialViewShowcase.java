package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Showcase for {@link RXSpatialView}: a hall of up to 20,000 machines, each with a note field and
 * a button. The panel adds, moves and removes machines, replaces all of them by new objects every
 * second with and without item keys, scrolls to the selected one, and covers the selection, the
 * edges of the world, smooth scrolling and right-to-left. Lines between the machines are drawn on
 * a canvas above the view, which follows {@code visibleBounds}.
 */
public class RXSpatialViewShowcase extends RXShowcaseApplication {

    private static final double STEP_X = 220.0;
    private static final double STEP_Y = 150.0;
    private static final double MACHINE_WIDTH = 170.0;
    private static final double MACHINE_HEIGHT = 100.0;

    private enum Hall {
        LARGE("20,000 machines", 20_000, 200), SMALL("Six machines", 6, 3), EMPTY("No machines", 0, 1);

        private final String label;
        private final int machines;
        private final int perRow;

        Hall(String label, int machines, int perRow) {
            this.label = label;
            this.machines = machines;
            this.perRow = perRow;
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

    /**
     * A machine that can be moved. Two objects can stand for the same machine; the id tells.
     */
    private static final class Machine {

        private final int id;
        private final int parts;
        private Rectangle2D bounds;

        private Machine(int id, int parts, Rectangle2D bounds) {
            this.id = id;
            this.parts = parts;
            this.bounds = bounds;
        }
    }

    private final ObservableList<Machine> machines = FXCollections.observableArrayList();
    private RXSpatialView<Machine> view;
    private MultipleSelectionModel<Machine> selection;
    private final Canvas lines = new Canvas();
    private final ChoiceBox<Hall> hall = new ChoiceBox<>();
    private final CheckBox margin = new CheckBox("World bounds with a margin");
    private final CheckBox showLines = new CheckBox("Lines between the machines");
    private final Label status = new Label("Drag the hall, or turn the wheel");
    private final Label visible = new Label();
    private final Label created = new Label("0");
    private BooleanBinding replacing;
    private int createdCells;
    private int nextId;

    @Override
    protected String title() {
        return "RXSpatialView";
    }

    @Override
    protected String subtitle() {
        return "Look around in a hall with thousands of machines";
    }

    @Override
    protected double sceneWidth() {
        return 1180.0;
    }

    @Override
    protected double sceneHeight() {
        return 780.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-spatial-view-showcase.css").toExternalForm();
    }

    // ==================== Preview ====================

    @Override
    protected Node createPreview() {
        hall.getItems().setAll(Hall.values());
        hall.setValue(Hall.LARGE);
        fill();
        view = new RXSpatialView<>(machines);
        view.setItemBoundsFactory(machine -> machine.bounds);
        view.setItemKeyFactory(machine -> machine.id);
        view.setCellFactory(spatialView -> {
            createdCells++;
            created.setText(String.valueOf(createdCells));
            return new MachineCell();
        });
        view.setPlaceholder(new Label("The hall is empty"));
        selection = view.getSelectionModel();

        // The canvas is not managed: it takes the size of the view and never asks for more.
        lines.setManaged(false);
        lines.setMouseTransparent(true);
        lines.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        lines.widthProperty().bind(view.widthProperty());
        lines.heightProperty().bind(view.heightProperty());
        view.visibleBoundsProperty().addListener((obs, old, bounds) -> {
            visible.setText(String.format("%.0f, %.0f  –  %.0f, %.0f",
                    bounds.getMinX(), bounds.getMinY(), bounds.getMaxX(), bounds.getMaxY()));
            drawLines();
        });
        StackPane layers = new StackPane(view, lines);

        VBox preview = new VBox(12.0, layers, status);
        preview.getStyleClass().add("spatial-view-preview");
        VBox.setVgrow(layers, Priority.ALWAYS);
        return preview;
    }

    // Draws a line from each machine in view to the next one in its row.
    private void drawLines() {
        GraphicsContext graphics = lines.getGraphicsContext2D();
        graphics.clearRect(0.0, 0.0, lines.getWidth(), lines.getHeight());
        if (!showLines.isSelected()) {
            return;
        }
        Rectangle2D area = view.getVisibleBounds();
        // From right to left, the vertical scroll bar is on the left of the visible area.
        boolean rightToLeft = view.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        double left = rightToLeft
                ? view.getWidth() - view.getInsets().getLeft() - area.getWidth() : view.getInsets().getLeft();
        double top = view.getInsets().getTop();
        graphics.save();
        graphics.beginPath();
        graphics.rect(left, top, area.getWidth(), area.getHeight());
        graphics.clip();
        graphics.setStroke(Color.web("#0ea5e9"));
        graphics.setLineWidth(2.0);
        for (int i = 1; i < machines.size(); i++) {
            Rectangle2D from = machines.get(i - 1).bounds;
            Rectangle2D to = machines.get(i).bounds;
            double startY = from.getMinY() + from.getHeight() / 2.0;
            double endY = to.getMinY() + to.getHeight() / 2.0;
            if (to.getMinX() > from.getMaxX()
                    && to.getMinX() > area.getMinX() && from.getMaxX() < area.getMaxX()
                    && Math.max(startY, endY) > area.getMinY() && Math.min(startY, endY) < area.getMaxY()) {
                graphics.strokeLine(from.getMaxX() - area.getMinX() + left, startY - area.getMinY() + top,
                        to.getMinX() - area.getMinX() + left, endY - area.getMinY() + top);
            }
        }
        graphics.restore();
    }

    private final class MachineCell extends RXSpatialCell<Machine> {

        private final Label name = new Label();
        private final Label parts = new Label();
        private final TextField note = new TextField();
        private final Button check = new Button("Check");
        private final VBox card = new VBox(6.0, new HBox(8.0, name, parts), new HBox(6.0, note, check));
        private int shownId = -1;

        private MachineCell() {
            getStyleClass().add("machine-cell");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            name.getStyleClass().add("name");
            parts.getStyleClass().add("hint");
            note.setPromptText("Note");
            check.setMinWidth(Region.USE_PREF_SIZE);
            check.setOnAction(event -> status.setText("Checked: machine " + getItem().id));
            card.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Machine machine, boolean empty) {
            super.updateItem(machine, empty);
            if (empty || machine == null) {
                shownId = -1;
                setGraphic(null);
                return;
            }
            name.setText("Machine " + machine.id);
            parts.setText(machine.parts + " parts");
            if (machine.id != shownId) {
                shownId = machine.id;
                note.clear();
            }
            setGraphic(card);
        }
    }

    // ==================== Sections ====================

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Machines", machinesGrid()),
                section("New data", updatesGrid()),
                section("Selection", selectionGrid()),
                section("Position", positionGrid()),
                section("Scrolling", scrollingGrid()),
                section("View", viewGrid()));
    }

    private Node machinesGrid() {
        hall.valueProperty().addListener((obs, old, value) -> {
            fill();
            updateWorldBounds();
            drawLines();
        });
        Button add = new Button("Add");
        add.setOnAction(event -> addMachine());
        Button remove = new Button("Remove");
        remove.disableProperty().bind(nothingSelected());
        remove.setOnAction(event -> machines.removeAll(Set.copyOf(selection.getSelectedItems())));
        Button move = new Button("Move");
        move.disableProperty().bind(nothingSelected());
        move.setOnAction(event -> moveSelected());
        return createGrid(
                row("Hall", hall),
                row("Selected", controls(add, move, remove)),
                row(hint("Moving changes the object and calls refresh(item), here for each selected machine.")),
                row("Cells", created),
                row(hint("So many cells have been created since the start.")));
    }

    private BooleanBinding nothingSelected() {
        return selection.selectedItemProperty().isNull();
    }

    private Node updatesGrid() {
        Timeline snapshots = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> replaceAll()));
        snapshots.setCycleCount(Animation.INDEFINITE);
        CheckBox replace = new CheckBox("Replace all machines every second");
        replacing = replace.selectedProperty().and(RXTreeShowingProperty.of(view));
        replacing.addListener((obs, old, running) -> {
            if (running) {
                snapshots.play();
            } else {
                snapshots.stop();
            }
        });
        CheckBox keys = new CheckBox("Item keys");
        keys.setSelected(true);
        keys.selectedProperty().addListener((obs, old, checked) ->
                view.setItemKeyFactory(checked ? machine -> machine.id : null));
        return createGrid(row(replace), row(keys),
                row(hint("Type a note while the machines are replaced by new objects. With keys, the text, the "
                        + "focus and the selection stay; without them they are lost every second.")));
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
        Button all = new Button("Select all");
        all.disableProperty().bind(selecting.valueProperty().isNotEqualTo(Selecting.MULTIPLE));
        all.setOnAction(event -> selection.selectAll());
        Button clear = new Button("Clear");
        clear.disableProperty().bind(nothingSelected());
        clear.setOnAction(event -> selection.clearSelection());
        return createGrid(
                row("Click selects", selecting),
                row(controls(all, clear)),
                row(hint("With several, hold Shift or the shortcut key to add a machine or to take it out.")));
    }

    private Node positionGrid() {
        ChoiceBox<RXScrollAlignment> alignment = new ChoiceBox<>();
        alignment.getItems().setAll(RXScrollAlignment.values());
        alignment.setValue(RXScrollAlignment.CENTER);
        Button go = new Button("Scroll to selected");
        go.disableProperty().bind(nothingSelected());
        go.setOnAction(event -> view.scrollTo(selection.getSelectedIndex(), alignment.getValue()));
        Button center = new Button("Center of the hall");
        center.setOnAction(event -> view.centerOn(new Point2D(hallWidth() / 2.0, hallHeight() / 2.0)));
        Button right = new Button("Right by 500");
        right.setOnAction(event -> view.scrollBy(500.0, 0.0));
        margin.selectedProperty().addListener(obs -> updateWorldBounds());
        return createGrid(
                row("Visible", visible),
                row("Alignment", alignment),
                row(controls(go, center)),
                row(controls(right)),
                row(margin),
                row(hint("Without world bounds, the view stops at the outermost machines.")));
    }

    private Node scrollingGrid() {
        CheckBox smooth = new CheckBox("Smooth");
        smooth.selectedProperty().bindBidirectional(view.smoothScrollingProperty());
        ChoiceBox<RXSmoothScrollMode> mode = new ChoiceBox<>();
        mode.getItems().setAll(RXSmoothScrollMode.values());
        mode.valueProperty().bindBidirectional(view.smoothScrollModeProperty());
        Slider wheel = createSlider(0.25, 4.0, view.getWheelMultiplier());
        view.wheelMultiplierProperty().bind(wheel.valueProperty());
        return createGrid(
                row(smooth),
                row("Mode", mode),
                row("Wheel", wheel, createValueLabel(wheel, "%.2f ×")),
                row(hint("Click the floor, then use the arrow keys, Page Up, Page Down, Home and End.")));
    }

    private Node viewGrid() {
        showLines.selectedProperty().addListener(obs -> drawLines());
        CheckBox rightToLeft = new CheckBox("Right to left");
        rightToLeft.selectedProperty().addListener((obs, old, checked) -> {
            view.setNodeOrientation(checked ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT);
            drawLines();
        });
        CheckBox disabled = new CheckBox("Disabled");
        view.disableProperty().bind(disabled.selectedProperty());
        return createGrid(row(showLines), row(rightToLeft), row(disabled));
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

    private void fill() {
        int perRow = hall.getValue().perRow;
        nextId = hall.getValue().machines + 1;
        machines.setAll(IntStream.range(0, hall.getValue().machines).mapToObj(i -> new Machine(i + 1, i * 37 % 90,
                new Rectangle2D(i % perRow * STEP_X, i / perRow * STEP_Y, MACHINE_WIDTH, MACHINE_HEIGHT))).toList());
    }

    private double hallWidth() {
        return hall.getValue().perRow * STEP_X;
    }

    private double hallHeight() {
        return hall.getValue().machines / hall.getValue().perRow * STEP_Y;
    }

    private void updateWorldBounds() {
        view.setWorldBounds(margin.isSelected()
                ? new Rectangle2D(-300.0, -300.0, hallWidth() + 600.0, hallHeight() + 600.0) : null);
    }

    private void addMachine() {
        Rectangle2D area = view.getVisibleBounds();
        Machine machine = new Machine(nextId++, 0, new Rectangle2D(
                area.getMinX() + (area.getWidth() - MACHINE_WIDTH) / 2.0,
                area.getMinY() + (area.getHeight() - MACHINE_HEIGHT) / 2.0, MACHINE_WIDTH, MACHINE_HEIGHT));
        machines.add(machine);
        selection.clearAndSelect(machines.size() - 1);
        view.scrollTo(machine);
    }

    private void moveSelected() {
        for (Machine machine : selection.getSelectedItems()) {
            Rectangle2D bounds = machine.bounds;
            machine.bounds = new Rectangle2D(bounds.getMinX() + 30.0, bounds.getMinY() + 20.0,
                    bounds.getWidth(), bounds.getHeight());
            view.refresh(machine);
        }
        drawLines();
    }

    // Stands in for a server that sends the state of all machines, each time as new objects.
    private void replaceAll() {
        machines.setAll(machines.stream()
                .map(machine -> new Machine(machine.id, (machine.parts + 1) % 90, machine.bounds)).toList());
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
