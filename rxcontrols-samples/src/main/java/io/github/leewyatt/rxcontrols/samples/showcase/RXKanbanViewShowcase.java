package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Showcase for {@link RXKanbanView}: a three-column board (plus a backlog column) of
 * draggable cards, with a live control panel for spacing, sizing, drag / reorder
 * toggles and animation. Cards reorder within a column and move across columns by
 * pointer drag; column headers reorder the columns; each footer adds a card so the
 * settle animation and WIP pill are visible.
 */
public class RXKanbanViewShowcase extends RXShowcaseApplication {

    private final AtomicInteger cardSeq = new AtomicInteger(100);
    private RXKanbanView<String> kanban;
    // Initialized eagerly so the createPreview() event handlers never touch a null label
    // if an event arrives before the control panel is built.
    private final Label lastEvent = new Label("(no events yet)");
    private final Label selected = new Label("(none)");

    @Override
    protected String title() {
        return "RXKanbanView";
    }

    @Override
    protected String subtitle() {
        return "Drag cards within and across columns; drag headers to reorder columns";
    }

    @Override
    protected double sceneWidth() {
        return 1440;
    }

    @Override
    protected Node createPreview() {
        kanban = new RXKanbanView<>();
        kanban.getStyleClass().add("kanban-showcase-board");
        kanban.setColumns(sampleColumns());
        kanban.setColumnReorderEnabled(true);
        kanban.setPrefColumnWidth(208.0);
        kanban.setColumnSpacing(16.0);
        kanban.setCardSpacing(10.0);
        kanban.setPrefCardHeight(78.0);
        kanban.setColumnsJustify(RXItemsJustify.CENTER);
        kanban.setColumnHeaderFactory(this::createColumnHeader);

        // Each column footer adds a card, so the settle glide and the WIP pill react.
        kanban.setColumnFooterFactory(column -> {
            Button add = new Button("+ Add card");
            add.setMaxWidth(Double.MAX_VALUE);
            add.setOnAction(e -> column.getCards().add("Card " + cardSeq.incrementAndGet()));
            return add;
        });

        kanban.setOnCardMoved(e -> lastEvent.setText(
                "moved \"" + e.getCard() + "\" " + e.getFromColumn().getTitle()
                        + "[" + e.getFromIndex() + "] → " + e.getToColumn().getTitle()
                        + "[" + e.getToIndex() + "]"));
        kanban.setOnColumnMoved(e -> lastEvent.setText(
                "reordered column \"" + e.getColumn().getTitle() + "\" "
                        + e.getFromIndex() + " → " + e.getToIndex()));
        kanban.setOnCardAction(e -> lastEvent.setText("activated \"" + e.getCard() + "\""));

        return kanban;
    }

    private ObservableList<RXKanbanColumn<String>> sampleColumns() {
        RXKanbanColumn<String> todo = new RXKanbanColumn<>("TODO");
        todo.getCards().addAll("Wire up API", "Draft docs", "Design icon set", "Review PR #42");
        RXKanbanColumn<String> doing = new RXKanbanColumn<>("DOING");
        doing.getCards().addAll("Kanban DnD", "Settle animation", "Interaction polish");
        doing.setWipLimit(3);
        RXKanbanColumn<String> done = new RXKanbanColumn<>("DONE");
        done.getCards().addAll("Column model", "Virtualized viewport", "Board scroll");
        RXKanbanColumn<String> backlog = new RXKanbanColumn<>("BACKLOG");
        backlog.getCards().addAll("Swimlanes", "Keyboard DnD", "Multi-select", "Live regions", "Variable height");
        for (int i = 1; i <= 18; i++) {
            backlog.getCards().add("Backlog item " + i);
        }
        return FXCollections.observableArrayList(todo, doing, done, backlog);
    }

    private Node createColumnHeader(RXKanbanColumn<String> column) {
        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);

        Region dot = new Region();
        dot.getStyleClass().addAll("status-dot", statusDotClass(column));
        RXSizing.lockToPrefSize(dot);

        Label title = new Label();
        title.getStyleClass().add("title");
        title.textProperty().bind(column.titleProperty());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label count = new Label();
        count.getStyleClass().add("wip-indicator");
        count.textProperty().bind(Bindings.createStringBinding(
                () -> {
                    int cardCount = column.getCardCount();
                    int limit = column.getWipLimit();
                    return limit > 0 ? cardCount + "/" + limit : Integer.toString(cardCount);
                },
                column.cardCountProperty(),
                column.wipLimitProperty()));

        header.getChildren().addAll(dot, title, spacer, count);
        return header;
    }

    private String statusDotClass(RXKanbanColumn<String> column) {
        String title = column.getTitle();
        if ("TODO".equals(title)) {
            return "todo";
        }
        if ("DOING".equals(title)) {
            return "doing";
        }
        if ("DONE".equals(title)) {
            return "done";
        }
        if ("BACKLOG".equals(title)) {
            return "backlog";
        }
        return "neutral";
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Layout", layoutGrid()),
                section("Behavior", behaviorGrid()),
                section("Animation", animationGrid()),
                section("Smooth scroll", smoothScrollGrid()),
                section("Activity", activityGrid()));
    }

    private Node layoutGrid() {
        Slider columnWidth = createSlider(160.0, 360.0, kanban.getPrefColumnWidth());
        columnWidth.valueProperty().addListener((o, ov, v) -> kanban.setPrefColumnWidth(v.doubleValue()));
        Slider columnSpacing = createSlider(0.0, 40.0, kanban.getColumnSpacing());
        columnSpacing.valueProperty().addListener((o, ov, v) -> kanban.setColumnSpacing(v.doubleValue()));
        // Column justify governs the spare width; STRETCH grows columns to fill it (capped
        // by max column width), the SPACE_* modes spread the gaps.
        ChoiceBox<RXItemsJustify> justify = new ChoiceBox<>(FXCollections.observableArrayList(RXItemsJustify.values()));
        justify.setValue(kanban.getColumnsJustify());
        justify.valueProperty().addListener((o, ov, v) -> kanban.setColumnsJustify(v));
        // Min column width sets the shrink floor for a narrow board: the far-left end is
        // negative (USE_COMPUTED_SIZE = "auto", no shrink → scroll), 0 lets columns shrink
        // to nothing (never scroll), a positive floor shrinks that far then scrolls. Max
        // column width caps STRETCH growth; negative = "auto" (uncapped).
        Slider minWidth = createSlider(-1.0, 280.0, kanban.getMinColumnWidth());
        minWidth.valueProperty().addListener((o, ov, v) -> kanban.setMinColumnWidth(v.doubleValue()));
        Slider maxWidth = createSlider(-1.0, 480.0, kanban.getMaxColumnWidth());
        maxWidth.valueProperty().addListener((o, ov, v) -> kanban.setMaxColumnWidth(v.doubleValue()));
        Slider cardHeight = createSlider(60.0, 160.0, kanban.getPrefCardHeight());
        cardHeight.valueProperty().addListener((o, ov, v) -> kanban.setPrefCardHeight(v.doubleValue()));
        Slider cardSpacing = createSlider(0.0, 24.0, kanban.getCardSpacing());
        cardSpacing.valueProperty().addListener((o, ov, v) -> kanban.setCardSpacing(v.doubleValue()));
        // Uniform here for brevity; the property (and -rx-column-content-padding) takes four sides.
        // A null padding renders the 6px default.
        Insets initialPadding = kanban.getColumnContentPadding();
        Slider columnContentPadding = createSlider(0.0, 24.0, initialPadding == null ? 6.0 : initialPadding.getTop());
        columnContentPadding.valueProperty().addListener(
                (o, ov, v) -> kanban.setColumnContentPadding(new Insets(v.doubleValue())));
        return createGrid(
                row("Column justify", justify),
                row("Column width", columnWidth, createValueLabel(columnWidth, "%.0f px")),
                row("Min column width", minWidth, sizeOrAutoLabel(minWidth)),
                row("Max column width", maxWidth, sizeOrAutoLabel(maxWidth)),
                row("Column spacing", columnSpacing, createValueLabel(columnSpacing, "%.0f px")),
                row("Card height", cardHeight, createValueLabel(cardHeight, "%.0f px")),
                row("Card spacing", cardSpacing, createValueLabel(cardSpacing, "%.0f px")),
                row("Column content padding", columnContentPadding, createValueLabel(columnContentPadding, "%.0f px")));
    }

    // A value label that renders a negative slider value (USE_COMPUTED_SIZE) as "auto"
    // and any non-negative value as pixels, so the sentinel reads clearly.
    private Label sizeOrAutoLabel(Slider slider) {
        Label label = new Label();
        label.getStyleClass().add("value-label");
        label.textProperty().bind(Bindings.createStringBinding(
                () -> slider.getValue() < 0.0 ? "auto" : String.format("%.0f px", slider.getValue()),
                slider.valueProperty()));
        label.setMinWidth(VALUE_LABEL_MIN_WIDTH);
        label.setAlignment(Pos.CENTER_RIGHT);
        return label;
    }

    private Node behaviorGrid() {
        CheckBox cardDrag = new CheckBox("Card drag & drop");
        cardDrag.setSelected(kanban.isCardDragEnabled());
        cardDrag.selectedProperty().addListener((o, ov, on) -> kanban.setCardDragEnabled(on));
        CheckBox columnReorder = new CheckBox("Column reorder");
        columnReorder.setSelected(kanban.isColumnReorderEnabled());
        columnReorder.selectedProperty().addListener((o, ov, on) -> kanban.setColumnReorderEnabled(on));
        // Toggle the DONE column by IDENTITY, not by index: a column reorder changes
        // indices, so getColumns().get(2) would later resolve to a different column and
        // leave the real one stuck hidden. Bind bidirectionally to the column's own
        // visible property (checked = shown).
        RXKanbanColumn<String> doneColumn = kanban.getColumns().get(2);
        CheckBox showDone = new CheckBox("Show DONE column");
        showDone.selectedProperty().bindBidirectional(doneColumn.visibleProperty());
        return createGrid(
                row(cardDrag),
                row(columnReorder),
                row(showDone));
    }

    private Node animationGrid() {
        CheckBox animated = new CheckBox("Animated");
        animated.setSelected(kanban.isAnimated());
        animated.selectedProperty().addListener((o, ov, on) -> kanban.setAnimated(on));
        Slider duration = createSlider(0.0, 600.0, kanban.getAnimationDuration().toMillis());
        duration.valueProperty().addListener((o, ov, v) -> kanban.setAnimationDuration(Duration.millis(v.doubleValue())));
        return createGrid(
                row(animated),
                row("Duration", duration, createValueLabel(duration, "%.0f ms")));
    }

    private Node smoothScrollGrid() {
        CheckBox enabled = new CheckBox("Smooth wheel scrolling");
        enabled.setSelected(kanban.isSmoothScrolling());
        enabled.selectedProperty().addListener((o, ov, on) -> kanban.setSmoothScrolling(on));

        ChoiceBox<RXSmoothScrollMode> mode = new ChoiceBox<>(
                FXCollections.observableArrayList(RXSmoothScrollMode.values()));
        mode.setValue(kanban.getSmoothScrollMode());
        mode.valueProperty().addListener((o, ov, value) -> kanban.setSmoothScrollMode(value));

        Slider multiplier = createSlider(0.25, 4.0, kanban.getWheelMultiplier());
        multiplier.valueProperty().addListener((o, ov, value) -> kanban.setWheelMultiplier(value.doubleValue()));

        return createGrid(
                row(enabled),
                row("Mode", mode),
                row("Wheel multiplier", multiplier, createValueLabel(multiplier, "%.2fx")));
    }

    private Node activityGrid() {
        kanban.selectedCardProperty().addListener((o, ov, card) -> selected.setText(card == null ? "(none)" : card));
        lastEvent.setWrapText(true);
        lastEvent.setMaxWidth(Double.MAX_VALUE);
        lastEvent.setAlignment(Pos.CENTER_LEFT);
        return createGrid(
                row("Selected", selected),
                row("Last event", lastEvent));
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-kanban-view-showcase.css").toExternalForm();
    }

    /**
     * Launches the showcase.
     *
     * @param args ignored
     */
    public static void main(String[] args) {
        launch(args);
    }
}
