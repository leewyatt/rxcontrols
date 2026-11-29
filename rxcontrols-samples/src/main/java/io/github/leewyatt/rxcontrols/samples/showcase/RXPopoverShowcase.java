package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXSlider;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

import java.util.List;

/**
 * Showcase application for {@link RXPopover}.
 *
 * <p>The preview opens one popover from a button in the middle of the area, so
 * every placement has room; a hint at the bottom says how to open it. The right
 * pane switches its placement, gap, arrow, reading direction, opening on hover
 * with its two delays, whether a click outside or Escape closes it, and content
 * (a short text with two actions, or a form whose first field takes the focus),
 * and shows the reason the popover last closed: Escape, a click outside, the
 * pointer leaving a popover opened on hover, or a programmatic close from one of
 * its buttons. The arrow shapes other than the default triangle come from this
 * showcase's stylesheet: a style class on the popover gives its arrow another
 * {@code -fx-shape} and size.</p>
 */
public class RXPopoverShowcase extends RXShowcaseApplication {

    private static final String TEXT_CONTENT = "Text and actions";
    private static final String FORM_CONTENT = "Form";
    private static final String CLICK_HINT = "Escape, a click outside or a button in the card closes it.";
    private static final String HOVER_HINT = "Point at the button to open it; it closes once the pointer has left "
            + "the button and the card. A click in the card keeps it open.";

    private enum ArrowShape {
        TRIANGLE("Triangle", null),
        SPEECH_TAIL("Speech tail", "arrow-tail"),
        PIN("Pin", "arrow-pin"),
        THOUGHT("Thought bubble", "arrow-thought");

        private final String label;
        private final String styleClass;

        ArrowShape(String label, String styleClass) {
            this.label = label;
            this.styleClass = styleClass;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final RXPopover popover = new RXPopover();
    private final Label lastClose = new Label("none yet");
    private final Label state = new Label("closed");
    private final Label hint = new Label(CLICK_HINT);
    private Node textContent;
    private Node formContent;
    private RXButton trigger;
    private StackPane preview;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXPopover";
    }

    @Override
    protected String subtitle() {
        return "Anchored floating card";
    }

    @Override
    protected String windowTitle() {
        return "RXPopover Showcase";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-popover-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        textContent = buildTextContent();
        formContent = buildFormContent();
        popover.setContent(textContent);
        popover.setOnHidden(event -> lastClose.setText(String.valueOf(event.getReason())));
        popover.showingProperty().addListener((obs, was, now) -> state.setText(now ? "open" : "closed"));

        trigger = new RXButton("Open popover");
        trigger.setOnAction(event -> popover.toggle(trigger));

        hint.getStyleClass().add("preview-hint");
        hint.setWrapText(true);
        hint.setTextAlignment(TextAlignment.CENTER);
        hint.setAlignment(Pos.CENTER);
        hint.setMaxWidth(380.0);
        // The button stays in the middle when the hint grows to two lines.
        preview = new StackPane(trigger, hint);
        StackPane.setAlignment(hint, Pos.BOTTOM_CENTER);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Placement", buildPlacementGrid()),
                section("Hover", buildHoverGrid()),
                section("Closing", buildClosingGrid()),
                section("Content", buildContentGrid()),
                section("Events", buildEventsGrid()));
    }

    // ==================== Sections ====================

    private Node buildPlacementGrid() {
        ComboBox<RXPlacement> placement = new ComboBox<>();
        placement.getItems().setAll(RXPlacement.values());
        placement.setValue(popover.getPlacement());
        placement.setMaxWidth(Double.MAX_VALUE);
        popover.placementProperty().bind(placement.valueProperty());

        Slider gap = createSlider(-8.0, 24.0, popover.getGap());
        popover.gapProperty().bind(gap.valueProperty());
        Label gapValue = createValueLabel(gap, "%.0f px");

        CheckBox arrow = new CheckBox("Show arrow");
        arrow.setSelected(popover.isArrowVisible());
        popover.arrowVisibleProperty().bind(arrow.selectedProperty());

        ComboBox<ArrowShape> shape = new ComboBox<>();
        shape.getItems().setAll(ArrowShape.values());
        shape.setValue(ArrowShape.TRIANGLE);
        shape.setMaxWidth(Double.MAX_VALUE);
        shape.disableProperty().bind(arrow.selectedProperty().not());
        shape.valueProperty().addListener((obs, old, value) -> {
            if (old != null && old.styleClass != null) {
                popover.getStyleClass().remove(old.styleClass);
            }
            if (value != null && value.styleClass != null) {
                popover.getStyleClass().add(value.styleClass);
            }
        });

        // START and END follow the trigger's direction, and so does the content.
        CheckBox rightToLeft = new CheckBox("Right to left");
        preview.nodeOrientationProperty().bind(Bindings.when(rightToLeft.selectedProperty())
                .then(NodeOrientation.RIGHT_TO_LEFT)
                .otherwise(NodeOrientation.LEFT_TO_RIGHT));

        return createGrid(
                row("Placement", placement),
                row("Gap", gap, gapValue),
                row(arrow),
                row("Arrow", shape),
                row(rightToLeft));
    }

    // A click on the trigger still toggles: on a popover opened on hover it closes it.
    private Node buildHoverGrid() {
        CheckBox onHover = new CheckBox("Open on hover");
        onHover.selectedProperty().addListener((obs, was, now) -> {
            if (now) {
                popover.installHover(trigger);
            } else {
                popover.uninstallHover(trigger);
            }
        });
        hint.textProperty().bind(Bindings.when(onHover.selectedProperty()).then(HOVER_HINT).otherwise(CLICK_HINT));

        Slider openDelay = createSlider(0.0, 1000.0, popover.getHoverOpenDelay().toMillis());
        popover.hoverOpenDelayProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(openDelay.getValue()), openDelay.valueProperty()));
        openDelay.disableProperty().bind(onHover.selectedProperty().not());

        Slider closeDelay = createSlider(0.0, 1000.0, popover.getHoverCloseDelay().toMillis());
        popover.hoverCloseDelayProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(closeDelay.getValue()), closeDelay.valueProperty()));
        closeDelay.disableProperty().bind(onHover.selectedProperty().not());

        return createGrid(
                row(onHover),
                row("Open delay", openDelay, createValueLabel(openDelay, "%.0f ms")),
                row("Close delay", closeDelay, createValueLabel(closeDelay, "%.0f ms")));
    }

    // With both off, the buttons in the card are the way to close it.
    private Node buildClosingGrid() {
        CheckBox autoHide = new CheckBox("Close on a click outside");
        autoHide.setSelected(popover.isAutoHide());
        popover.autoHideProperty().bind(autoHide.selectedProperty());
        CheckBox hideOnEscape = new CheckBox("Close on Escape");
        hideOnEscape.setSelected(popover.isHideOnEscape());
        popover.hideOnEscapeProperty().bind(hideOnEscape.selectedProperty());
        return createGrid(row(autoHide), row(hideOnEscape));
    }

    private Node buildContentGrid() {
        ComboBox<String> content = new ComboBox<>();
        content.getItems().setAll(TEXT_CONTENT, FORM_CONTENT);
        content.setValue(TEXT_CONTENT);
        content.setMaxWidth(Double.MAX_VALUE);
        content.valueProperty().addListener((obs, old, value) ->
                popover.setContent(FORM_CONTENT.equals(value) ? formContent : textContent));
        return createGrid(row("Content", content));
    }

    private Node buildEventsGrid() {
        return createGrid(
                row("Showing", state),
                row("Last close", lastClose));
    }

    // ==================== Content ====================

    private Node buildTextContent() {
        Label title = new Label("Share this board");
        title.setStyle("-fx-font-weight: bold;");
        Label text = new Label("Anyone with the link can view the board. Editors you invite can change it.");
        text.setWrapText(true);
        text.setMaxWidth(260.0);
        RXButton later = new RXButton("Not now");
        RXButton copy = new RXButton("Copy link");
        later.setOnAction(event -> popover.hide());
        copy.setOnAction(event -> popover.hide());
        HBox actions = new HBox(8.0, later, copy);
        actions.setAlignment(Pos.CENTER_RIGHT);
        return new VBox(10.0, title, text, actions);
    }

    private Node buildFormContent() {
        RXTextField name = new RXTextField();
        name.setPromptText("Name");
        RXCheckBox notify = new RXCheckBox("Notify by email");
        RXSlider priority = new RXSlider();
        RXButton save = new RXButton("Save");
        save.setOnAction(event -> popover.hide());
        HBox actions = new HBox(save);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox form = new VBox(10.0, new Label("Name"), name, notify, new Label("Priority"), priority, actions);
        form.setPrefWidth(240.0);
        return form;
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
