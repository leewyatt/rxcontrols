package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDialogContent;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTourStep;
import io.github.leewyatt.rxcontrols.event.RXTourEvent;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/**
 * Showcase application for {@link RXTour}.
 *
 * <p>The preview is a small application in an overlay pane of its own, so a
 * tour covers the preview and leaves the property panel usable: a tool bar,
 * a form, a list, a scroll pane with a button far down, and a badge that
 * moves back and forth. The Tour section picks one of seven tours and starts
 * or ends it: a walk through the window; a target deep in a scroll pane,
 * brought into view; a moving target that the card follows; an interactive
 * step that waits for the Settings button, then a step on the dialog it
 * opens that waits for its OK button; a step with custom content; a target set a second after
 * the step shows; and a Next that the application holds for a second
 * before calling {@code next()}. The other sections set every property of
 * the tour, including the placement, the spotlight padding and radius and
 * the reading direction, and the Events section lists what the tour fires.</p>
 */
public class RXTourShowcase extends RXShowcaseApplication {

    private enum Scenario {
        WALK("A walk through the window"),
        SCROLL("A target deep in a scroll pane"),
        MOVING("A moving target"),
        DIALOG("An interactive step opens a dialog"),
        CUSTOM("Custom content"),
        LATER("A target set a second later"),
        HOLD("Next held for a second");

        private final String text;

        Scenario(String text) {
            this.text = text;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    private final RXTour tour = new RXTour();
    private final ObservableList<String> log = FXCollections.observableArrayList();
    private final ComboBox<Scenario> scenario = new ComboBox<>(FXCollections.observableArrayList(Scenario.values()));
    private RXOverlayPane previewPane;
    private Button newButton;
    private Button settingsButton;
    private Button deepButton;
    private TextField nameField;
    private ListView<String> notes;
    private Label badge;
    private TranslateTransition moving;
    private final TextField dialogName = new TextField();
    private final RXDialog<ButtonType> dialog = new RXDialog<>();
    // The step after Settings points at the dialog's card, which exists once
    // the dialog shows: its field and its OK button can then be used.
    private final RXTourStep dialogStep = new RXTourStep(null, "Display name",
            "Type a name, then click OK: this step waits for it too.");

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXTour";
    }

    @Override
    protected String subtitle() {
        return "A step-by-step guided tour with a moving spotlight";
    }

    @Override
    protected String windowTitle() {
        return "RXTour Showcase";
    }

    @Override
    protected Node createPreview() {
        newButton = new Button("New");
        settingsButton = new Button("Settings…");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        ToolBar toolBar = new ToolBar(newButton, new Button("Save"), new Separator(), settingsButton, spacer);

        notes = new ListView<>(FXCollections.observableArrayList("Inbox", "Projects", "Archive"));
        notes.setPrefWidth(160.0);

        nameField = new TextField("Untitled");
        VBox form = new VBox(6.0, new Label("Name"), nameField);

        deepButton = new Button("Far down");
        Region above = new Region();
        above.setPrefHeight(420.0);
        Region below = new Region();
        below.setPrefHeight(200.0);
        VBox farDown = new VBox(above, deepButton, below);
        farDown.setPadding(new Insets(8.0));
        ScrollPane scroll = new ScrollPane(farDown);
        scroll.setPrefHeight(140.0);
        scroll.setFitToWidth(true);

        badge = new Label("Moving");
        badge.setStyle("-fx-background-color: -fx-accent; -fx-text-fill: white; -fx-padding: 4 10;"
                + " -fx-background-radius: 999;");
        Pane track = new Pane(badge);
        track.setPrefHeight(40.0);
        badge.relocate(0.0, 8.0);
        moving = new TranslateTransition(Duration.seconds(2.0), badge);
        moving.setByX(260.0);
        moving.setAutoReverse(true);
        moving.setCycleCount(Animation.INDEFINITE);

        VBox center = new VBox(14.0, form, new Label("A long list"), scroll, track);
        center.setPadding(new Insets(16.0));
        BorderPane app = new BorderPane(center);
        app.setTop(toolBar);
        app.setLeft(notes);

        RXDialogContent settings = new RXDialogContent();
        settings.setHeaderText("Settings");
        settings.setContent(new VBox(8.0, new Label("Display name"), dialogName));
        dialog.setContent(settings);
        dialog.setPrefCardWidth(300.0);
        dialog.getButtonTypes().setAll(ButtonType.OK);
        dialogStep.setAdvanceOn(ActionEvent.ACTION);
        settingsButton.setOnAction(event -> {
            dialog.show(settingsButton);
            dialogStep.setTarget(dialog.lookup(".rx-dialog > .panel"));
            dialogName.requestFocus();
        });

        tour.addEventFilter(RXTourEvent.ANY, event -> {
            String name = event.getEventType().getName().substring("RX_TOUR_".length());
            String reason = event.getReason() == null ? "" : " " + event.getReason();
            log.add(0, name + "  " + event.getFromIndex() + " → " + event.getToIndex() + reason);
        });
        tour.addEventHandler(RXTourEvent.ENDED, event -> moving.stop());

        previewPane = new RXOverlayPane(app);
        return previewPane;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Tour", buildTourGrid()),
                section("Behavior", buildBehaviorGrid()),
                section("Appearance", buildAppearanceGrid()),
                section("Events", buildEventsGrid()));
    }

    // ==================== Sections ====================

    private Node buildTourGrid() {
        scenario.setValue(Scenario.WALK);
        scenario.setMaxWidth(Double.MAX_VALUE);
        Button start = new Button("Start");
        start.setOnAction(event -> startScenario(scenario.getValue()));
        Button end = new Button("end()");
        end.setOnAction(event -> tour.end());
        Label current = new Label();
        current.textProperty().bind(Bindings.createStringBinding(() -> {
            RXTourStep step = tour.getCurrentStep();
            return tour.isShowing() ? (tour.getCurrentIndex() + 1) + " of " + tour.getSteps().size()
                    + (step == null || step.getTitle() == null ? "" : ": " + step.getTitle()) : "not running";
        }, tour.currentIndexProperty(), tour.currentStepProperty(), tour.showingProperty()));
        return createGrid(row(scenario), row(new HBox(8.0, start, end)), row("Step", current));
    }

    private Node buildBehaviorGrid() {
        return createGrid(
                row(check("Target can be used", tour.targetInteractiveProperty().get(),
                        box -> tour.targetInteractiveProperty().bind(box.selectedProperty()))),
                row(check("Escape ends the tour", tour.isCloseOnEscape(),
                        box -> tour.closeOnEscapeProperty().bind(box.selectedProperty()))),
                row(check("A click on the backdrop ends it", tour.isCloseOnBackdropClick(),
                        box -> tour.closeOnBackdropClickProperty().bind(box.selectedProperty()))),
                row(check("Arrow keys move between steps", tour.isKeyboardNavigation(),
                        box -> tour.keyboardNavigationProperty().bind(box.selectedProperty()))),
                row(check("Scroll targets into view", tour.isScrollIntoView(),
                        box -> tour.scrollIntoViewProperty().bind(box.selectedProperty()))));
    }

    private Node buildAppearanceGrid() {
        ComboBox<RXPlacement> placement = new ComboBox<>(FXCollections.observableArrayList(RXPlacement.values()));
        placement.setValue(tour.getPlacement());
        placement.setMaxWidth(Double.MAX_VALUE);
        tour.placementProperty().bind(placement.valueProperty());
        Slider padding = createSlider(0.0, 24.0, tour.getSpotlightPadding());
        tour.spotlightPaddingProperty().bind(padding.valueProperty());
        Slider radius = createSlider(0.0, 24.0, tour.getSpotlightRadius());
        tour.spotlightRadiusProperty().bind(radius.valueProperty());
        CheckBox rightToLeft = new CheckBox("Right to left");
        previewPane.nodeOrientationProperty().bind(Bindings.when(rightToLeft.selectedProperty())
                .then(NodeOrientation.RIGHT_TO_LEFT)
                .otherwise(NodeOrientation.LEFT_TO_RIGHT));
        return createGrid(
                row(check("Backdrop", tour.isBackdropVisible(), box -> tour.backdropVisibleProperty().bind(box.selectedProperty()))),
                row(check("Animated", tour.isAnimated(), box -> tour.animatedProperty().bind(box.selectedProperty()))),
                row(check("Arrow", tour.isArrowVisible(), box -> tour.arrowVisibleProperty().bind(box.selectedProperty()))),
                row(check("Close button", tour.isCloseButtonVisible(),
                        box -> tour.closeButtonVisibleProperty().bind(box.selectedProperty()))),
                row(check("Step dots", tour.isIndicatorsVisible(),
                        box -> tour.indicatorsVisibleProperty().bind(box.selectedProperty()))),
                row("Placement", placement),
                row("Padding", padding, createValueLabel(padding, "%.0f px")),
                row("Radius", radius, createValueLabel(radius, "%.0f px")),
                row(rightToLeft));
    }

    private Node buildEventsGrid() {
        ListView<String> events = new ListView<>(log);
        events.setPrefHeight(160.0);
        events.setFocusTraversable(false);
        Button clear = new Button("Clear");
        clear.setOnAction(event -> log.clear());
        return createGrid(row(events), row(clear));
    }

    // ==================== Scenarios ====================

    private void startScenario(Scenario value) {
        tour.end();
        tour.setOnStepShown(null);
        tour.setOnStepChangeRequest(null);
        moving.stop();
        badge.setTranslateX(0.0);
        switch (value) {
            case WALK -> tour.getSteps().setAll(
                    new RXTourStep(null, "Welcome", "A walk through this small window. Next, Previous, the arrow "
                            + "keys and Escape drive the tour."),
                    new RXTourStep(newButton, "New", "Starts an empty document."),
                    new RXTourStep(nameField, "Name", "Every document has a name. The field can be used while "
                            + "the tour runs."),
                    new RXTourStep(notes, "Folders", "Documents live in folders."),
                    new RXTourStep(null, "Done", "That's the whole window."));
            case SCROLL -> tour.getSteps().setAll(
                    new RXTourStep(nameField, "Above", "The next target is far down a scroll pane."),
                    new RXTourStep(deepButton, "Far down", "The tour scrolled it into view first."));
            case MOVING -> {
                moving.playFromStart();
                tour.getSteps().setAll(
                        new RXTourStep(badge, "A moving target", "The card and the highlight follow it."),
                        new RXTourStep(newButton, "Still", "Back to a target that stays put."));
            }
            case DIALOG -> {
                RXTourStep open = new RXTourStep(settingsButton, "Settings",
                        "Click Settings to go on: this step waits for it.");
                open.setAdvanceOn(ActionEvent.ACTION);
                tour.getSteps().setAll(open, dialogStep,
                        new RXTourStep(notes, "Back", "The dialog has closed and the tour goes on."));
            }
            case CUSTOM -> {
                RXTourStep custom = new RXTourStep(newButton, "Custom content", null);
                ProgressBar progress = new ProgressBar(0.6);
                progress.setMaxWidth(Double.MAX_VALUE);
                custom.setContent(new VBox(6.0, new Label("Any node can replace the description:"), progress,
                        new Label("60% of the setup is done.")));
                tour.getSteps().setAll(custom, new RXTourStep(nameField, "Name", "A plain step again."));
            }
            case LATER -> {
                RXTourStep later = new RXTourStep(null, "Loading", "The target is set a second after this "
                        + "step shows; the card moves to it then.");
                tour.getSteps().setAll(new RXTourStep(nameField, "Name", "The next step has no target yet."),
                        later);
                tour.setOnStepShown(event -> {
                    if (event.getToIndex() == 1) {
                        PauseTransition delay = new PauseTransition(Duration.seconds(1.0));
                        delay.setOnFinished(done -> later.setTarget(newButton));
                        delay.play();
                    }
                });
            }
            case HOLD -> {
                tour.getSteps().setAll(
                        new RXTourStep(nameField, "Saving first", "Next saves for a second before it goes on."),
                        new RXTourStep(newButton, "Saved", "The application called next() when it was done."));
                tour.setOnStepChangeRequest(event -> {
                    if (event.getFromIndex() == 0 && event.getToIndex() == 1) {
                        event.consume();
                        log.add(0, "saving…");
                        PauseTransition delay = new PauseTransition(Duration.seconds(1.0));
                        delay.setOnFinished(done -> tour.next());
                        delay.play();
                    }
                });
            }
            default -> {
            }
        }
        tour.start(previewPane);
    }

    // ==================== Helpers ====================

    private static CheckBox check(String text, boolean selected, Consumer<CheckBox> bind) {
        CheckBox box = new CheckBox(text);
        box.setSelected(selected);
        bind.accept(box);
        return box;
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
