package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXReveal.Pose;
import io.github.leewyatt.rxcontrols.RXReveal.ShowTrigger;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Showcase application for {@link RXReveal}.
 *
 * <p>The cards of a page that scrolls belong to one instance. The commands act on all of
 * them; with a view trigger each card enters when it is scrolled into view. The panel holds
 * every property: the trigger, the time and order of the cards, and the poses they come from
 * and go to.</p>
 */
public class RXRevealShowcase extends RXShowcaseApplication {

    private static final int ROWS = 9;
    private static final int COLUMNS = 3;

    private final RXReveal reveal = new RXReveal();
    private final Label lastEvent = new Label("no event yet");

    private ComboBox<Side> enterBox;
    private ComboBox<Side> exitBox;
    private Slider distanceSlider;
    private Slider opacitySlider;
    private Slider scaleSlider;
    private Slider rotateSlider;

    /** Where a card comes from or goes to, seen from its own place. */
    private enum Side {
        BELOW(0.0, 1.0),
        ABOVE(0.0, -1.0),
        LEFT(-1.0, 0.0),
        RIGHT(1.0, 0.0),
        IN_PLACE(0.0, 0.0);

        private final double x;
        private final double y;

        Side(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXReveal";
    }

    @Override
    protected String subtitle() {
        return "Nodes of a page enter and leave one after the other";
    }

    @Override
    protected String windowTitle() {
        return "RXReveal Showcase";
    }

    @Override
    protected double sceneHeight() {
        return 780.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-reveal-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        VBox page = new VBox(16.0);
        page.getStyleClass().add("reveal-page");
        List<Node> cards = new ArrayList<>();
        for (int i = 0; i < ROWS; i++) {
            HBox row = new HBox(16.0);
            for (int j = 0; j < COLUMNS; j++) {
                Label card = new Label(String.valueOf(cards.size() + 1));
                card.getStyleClass().add("reveal-card");
                card.setMinWidth(0.0);
                card.setPrefWidth(0.0);
                card.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(card, Priority.ALWAYS);
                row.getChildren().add(card);
                cards.add(card);
            }
            page.getChildren().add(row);
        }
        reveal.getNodes().addAll(cards);
        reveal.setOnShown(event -> lastEvent.setText("onShown"));
        reveal.setOnHidden(event -> lastEvent.setText("onHidden"));
        reveal.playEntrance();

        ScrollPane pane = new ScrollPane(page);
        pane.getStyleClass().add("reveal-view");
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(pane, Priority.ALWAYS);

        Label state = new Label();
        state.getStyleClass().add("muted-label");
        state.textProperty().bind(Bindings.createStringBinding(
                () -> "showing = " + reveal.isShowing() + ",  " + lastEvent.getText(),
                reveal.showingProperty(), lastEvent.textProperty()));
        VBox preview = new VBox(12.0, pane, state);
        preview.setAlignment(Pos.CENTER);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Trigger", buildTriggerGrid()),
                section("Commands", buildCommandGrid()),
                section("Time and order", buildTimeGrid()),
                section("Pose", buildPoseGrid()));
    }

    // ==================== Sections ====================

    private Node buildTriggerGrid() {
        ComboBox<ShowTrigger> triggerBox = new ComboBox<>();
        triggerBox.getItems().setAll(ShowTrigger.values());
        triggerBox.setMaxWidth(Double.MAX_VALUE);
        triggerBox.valueProperty().bindBidirectional(reveal.showTriggerProperty());
        Slider thresholdSlider = createSlider(0.0, 1.0, reveal.getViewThreshold());
        reveal.viewThresholdProperty().bind(thresholdSlider.valueProperty());
        return createGrid(
                row("Show trigger", triggerBox),
                row("View threshold", thresholdSlider, createValueLabel(thresholdSlider, "%.2f")),
                row(hint("Scroll the cards. With MANUAL only the commands play.")));
    }

    private Node buildCommandGrid() {
        GridPane commands = new GridPane();
        commands.setHgap(8.0);
        commands.setVgap(8.0);
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50.0);
        commands.getColumnConstraints().addAll(half, half);
        commands.addRow(0, button("show()", reveal::show), button("hide()", reveal::hide));
        commands.addRow(1, button("toggle()", reveal::toggle), button("playEntrance()", reveal::playEntrance));
        CheckBox animatedBox = new CheckBox("Animated");
        animatedBox.selectedProperty().bindBidirectional(reveal.animatedProperty());
        return createGrid(row(commands), row(animatedBox),
                row(hint("Click quickly: cards on their way turn round where they are.")));
    }

    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static Label hint(String text) {
        Label hint = new Label(text);
        hint.getStyleClass().add("hint-label");
        hint.setWrapText(true);
        return hint;
    }

    private Node buildTimeGrid() {
        Slider enterSlider = millisSlider(0.0, 2000.0, RXReveal.DEFAULT_ENTER_DURATION, reveal::setEnterDuration);
        Slider delaySlider = millisSlider(0.0, 2000.0, RXReveal.DEFAULT_ENTER_DELAY, reveal::setEnterDelay);
        Slider exitSlider = millisSlider(0.0, 2000.0, RXReveal.DEFAULT_EXIT_DURATION, reveal::setExitDuration);
        Slider staggerSlider = millisSlider(0.0, 300.0, RXReveal.DEFAULT_STAGGER_DELAY, reveal::setStaggerDelay);
        CheckBox reversedBox = new CheckBox("Exit reversed");
        reversedBox.selectedProperty().bindBidirectional(reveal.exitReversedProperty());
        return createGrid(
                row("Enter duration", enterSlider, createValueLabel(enterSlider, "%.0f ms")),
                row("Enter delay", delaySlider, createValueLabel(delaySlider, "%.0f ms")),
                row("Exit duration", exitSlider, createValueLabel(exitSlider, "%.0f ms")),
                row("Stagger delay", staggerSlider, createValueLabel(staggerSlider, "%.0f ms")),
                row(reversedBox),
                row(hint("A stagger delay of 0 ms starts all cards together.")));
    }

    private Slider millisSlider(double min, double max, Duration start, Consumer<Duration> target) {
        Slider slider = createSlider(min, max, start.toMillis());
        slider.valueProperty().addListener((observable, before, value) ->
                target.accept(Duration.millis(value.doubleValue())));
        return slider;
    }

    private Node buildPoseGrid() {
        enterBox = sideBox(Side.BELOW);
        exitBox = sideBox(null);
        exitBox.setPromptText("Way back (null)");
        distanceSlider = createSlider(0.0, 160.0, 16.0);
        opacitySlider = createSlider(0.0, 1.0, 0.0);
        scaleSlider = createSlider(0.0, 2.0, 1.0);
        rotateSlider = createSlider(-180.0, 180.0, 0.0);
        List<ObservableValue<?>> inputs = List.of(enterBox.valueProperty(), exitBox.valueProperty(),
                distanceSlider.valueProperty(), opacitySlider.valueProperty(), scaleSlider.valueProperty(),
                rotateSlider.valueProperty());
        inputs.forEach(input -> input.addListener((observable, before, value) -> updatePoses()));
        Button back = button("Way back", () -> exitBox.setValue(null));
        return createGrid(
                row("Enter from", enterBox),
                row("Exit to", new HBox(8.0, exitBox, back)),
                row("Distance", distanceSlider, createValueLabel(distanceSlider, "%.0f px")),
                row("Opacity", opacitySlider, createValueLabel(opacitySlider, "%.2f")),
                row("Scale", scaleSlider, createValueLabel(scaleSlider, "%.2f")),
                row("Rotate", rotateSlider, createValueLabel(rotateSlider, "%.0f°")));
    }

    private static ComboBox<Side> sideBox(Side start) {
        ComboBox<Side> box = new ComboBox<>();
        box.getItems().setAll(Side.values());
        box.setValue(start);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private void updatePoses() {
        reveal.setEnterFrom(pose(enterBox.getValue()));
        reveal.setExitTo(exitBox.getValue() == null ? null : pose(exitBox.getValue()));
    }

    private Pose pose(Side side) {
        double distance = distanceSlider.getValue();
        return new Pose(opacitySlider.getValue(), side.x * distance, side.y * distance, scaleSlider.getValue(),
                rotateSlider.getValue());
    }

    public static void main(String[] args) {
        launch(args);
    }
}
