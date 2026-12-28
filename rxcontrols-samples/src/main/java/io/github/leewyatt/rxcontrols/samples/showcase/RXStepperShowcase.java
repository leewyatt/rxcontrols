package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXStep;
import io.github.leewyatt.rxcontrols.RXStepper;
import io.github.leewyatt.rxcontrols.RXStepper.LabelPlacement;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.animation.page.AnimBox;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimParallax;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Showcase application for {@link RXStepper}: both orientations and label
 * placements, linear and free navigation, a required second step, the content
 * animations of the horizontal layout and the duration, preserved content,
 * header-only steps, the description, optional mark and graphic of each
 * step, and the word on the optional ones. Each step's content has its own
 * Back and Next buttons, as a wizard would; the control panel calls
 * {@code previous()}, {@code next()}, {@code finish()} and {@code reset()}
 * directly, which also drives a stepper whose steps have no content.
 */
public class RXStepperShowcase extends RXShowcaseApplication {

    private static final String ANIM_NONE = "None";
    private static final String ANIM_SLIDE = "Slide";
    private static final String ANIM_FADE = "Fade";
    private static final String ANIM_PARALLAX = "Parallax";
    private static final String ANIM_BOX = "Box";

    private static final String[] TITLES = {"Account", "Profile", "Plan", "Payment", "Team", "Review"};

    private RXStepper stepper;
    private Label readout;
    private final List<RXStep> steps = new ArrayList<>();
    private final List<VBox> pages = new ArrayList<>();
    private final List<Button> nextButtons = new ArrayList<>();
    private final List<Region> glyphs = new ArrayList<>();
    private final CheckBox contentBox = new CheckBox();
    private final CheckBox descriptionBox = new CheckBox();
    private final CheckBox optionalBox = new CheckBox();
    private final CheckBox graphicBox = new CheckBox();
    private final CheckBox requiredBox = new CheckBox();
    private final Slider countSlider = createSlider(2.0, TITLES.length, 4.0);

    private final RXTextField requiredField = new RXTextField();
    private final Label requiredMessage = new Label();
    private final RXValidator validator = new RXValidator();
    private RXStep.Validation requiredValidation;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXStepper";
    }

    @Override
    protected String subtitle() {
        return "Steps of a long task with their headers and content";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-stepper-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        requiredField.setPromptText("Required while the switch is on");
        requiredMessage.setWrapText(true);
        RXCheck check = validator.check(requiredField.textProperty())
                .errorIf(String::isBlank, "Fill in this field to go on");
        RXValidationFeedback feedback = new RXValidationFeedback().show(check, requiredField, requiredMessage);
        requiredValidation = RXStep.Validation.of(validator, feedback);

        for (int i = 0; i < TITLES.length; i++) {
            steps.add(new RXStep(TITLES[i]));
            pages.add(page(i, TITLES[i]));
            Region glyph = new Region();
            glyph.getStyleClass().add("glyph");
            RXSizing.lockToPrefSize(glyph);
            glyphs.add(glyph);
        }
        contentBox.setSelected(true);
        applyOptions();
        stepper = new RXStepper();
        stepper.setPrefWidth(620.0);
        stepper.setMaxWidth(Double.MAX_VALUE);
        updateCount();

        readout = new Label();
        readout.getStyleClass().add("readout");
        stepper.currentIndexProperty().addListener((observable, oldValue, newValue) -> updateReadout());
        stepper.finishedProperty().addListener((observable, oldValue, newValue) -> updateReadout());
        stepper.validatingProperty().addListener((observable, oldValue, newValue) -> updateReadout());
        updateReadout();

        VBox preview = new VBox(16.0, stepper, readout);
        preview.getStyleClass().addAll("live-preview", "stepper-preview");
        preview.setAlignment(Pos.CENTER);
        preview.setMaxWidth(Double.MAX_VALUE);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Layout", buildLayoutGrid()),
                section("Navigation", buildNavigationGrid()),
                section("Animation", buildAnimationGrid()),
                section("Content", buildContentGrid()),
                section("Steps", buildStepsGrid()));
    }

    // ==================== Sections ====================

    private Node buildLayoutGrid() {
        ComboBox<Orientation> orientationBox = new ComboBox<>();
        orientationBox.getItems().setAll(Orientation.values());
        orientationBox.setValue(stepper.getOrientation());
        orientationBox.setMaxWidth(Double.MAX_VALUE);
        stepper.orientationProperty().bind(orientationBox.valueProperty());

        ComboBox<LabelPlacement> placementBox = new ComboBox<>();
        placementBox.getItems().setAll(LabelPlacement.values());
        placementBox.setValue(stepper.getLabelPlacement());
        placementBox.setMaxWidth(Double.MAX_VALUE);
        stepper.labelPlacementProperty().bind(placementBox.valueProperty());
        // The vertical layout always puts the label beside the icon.
        placementBox.disableProperty().bind(stepper.orientationProperty().isEqualTo(Orientation.VERTICAL));

        return createGrid(
                row("Orientation", orientationBox),
                row("Label placement", placementBox),
                row(hint("Label placement applies to the horizontal layout. The vertical layout puts the"
                        + " labels beside the icon.")));
    }

    private Node buildNavigationGrid() {
        CheckBox linearBox = new CheckBox();
        linearBox.setSelected(stepper.isLinear());
        stepper.linearProperty().bind(linearBox.selectedProperty());

        requiredBox.selectedProperty().addListener((observable, oldValue, newValue) -> applyOptions());

        Button previous = new Button("previous()");
        previous.setOnAction(event -> stepper.previous());
        Button next = new Button("next()");
        next.setOnAction(event -> stepper.next());
        Button finish = new Button("finish()");
        finish.setOnAction(event -> stepper.finish());
        Button reset = new Button("reset()");
        reset.setOnAction(event -> stepper.reset());
        FlowPane calls = new FlowPane(8.0, 8.0, previous, next, finish, reset);

        return createGrid(
                row(calls),
                row(hint("The buttons call the stepper's methods, as an application's own buttons would; they"
                        + " also drive a stepper whose steps have no content.")),
                row("Linear", linearBox),
                row("Step 2 required", requiredBox),
                row(hint("Linear validates going forward, and a header ahead opens once the steps before it"
                        + " pass; otherwise the headers move at once and only finishing validates. With the"
                        + " switch on, step 2 holds the stepper up until its field is filled.")));
    }

    private Node buildAnimationGrid() {
        CheckBox animatedBox = new CheckBox();
        animatedBox.setSelected(stepper.isAnimated());
        stepper.animatedProperty().bind(animatedBox.selectedProperty());

        ComboBox<String> animationBox = new ComboBox<>();
        animationBox.getItems().setAll(ANIM_NONE, ANIM_SLIDE, ANIM_FADE, ANIM_PARALLAX, ANIM_BOX);
        animationBox.setValue(ANIM_SLIDE);
        animationBox.setMaxWidth(Double.MAX_VALUE);
        animationBox.valueProperty().addListener((observable, oldValue, newValue) ->
                stepper.setContentAnimation(contentAnimationFor(newValue)));
        // The vertical layout never plays the content animation, so the choice is off there.
        animationBox.disableProperty().bind(stepper.orientationProperty().isEqualTo(Orientation.VERTICAL));

        Slider durationSlider = createSlider(0.0, 1000.0, stepper.getAnimationDuration().toMillis());
        durationSlider.valueProperty().addListener((observable, oldValue, newValue) ->
                stepper.setAnimationDuration(Duration.millis(newValue.doubleValue())));

        return createGrid(
                row("Animated", animatedBox),
                row("Content animation", animationBox),
                row("Duration", durationSlider, createValueLabel(durationSlider, "%.0f ms")),
                row(hint("Content animation applies to the horizontal layout. The vertical layout only folds"
                        + " and unfolds the content, over the same duration.")));
    }

    private Node buildContentGrid() {
        CheckBox preserveBox = new CheckBox();
        preserveBox.setSelected(stepper.isPreserveContent());
        stepper.preserveContentProperty().bind(preserveBox.selectedProperty());

        contentBox.selectedProperty().addListener((observable, oldValue, newValue) -> applyOptions());

        return createGrid(
                row("Preserve content", preserveBox),
                row("Steps have content", contentBox),
                row(hint("Preserve content keeps every step's content in the stepper, so its size does not"
                        + " change between steps. Without content the stepper shows only the headers.")));
    }

    private Node buildStepsGrid() {
        countSlider.setMajorTickUnit(1.0);
        countSlider.setMinorTickCount(0);
        countSlider.setSnapToTicks(true);
        countSlider.valueProperty().addListener((observable, oldValue, newValue) -> updateCount());
        descriptionBox.selectedProperty().addListener((observable, oldValue, newValue) -> applyOptions());
        optionalBox.selectedProperty().addListener((observable, oldValue, newValue) -> applyOptions());
        graphicBox.selectedProperty().addListener((observable, oldValue, newValue) -> applyOptions());
        TextField optionalText = new TextField();
        optionalText.textProperty().bindBidirectional(stepper.optionalTextProperty());

        return createGrid(
                row("Steps", countSlider, createValueLabel(countSlider, "%.0f")),
                row("Descriptions", descriptionBox),
                row("Step 3 optional", optionalBox),
                row("Optional text", optionalText),
                row("Graphics", graphicBox));
    }

    // ==================== Steps ====================

    // The steps are created once; the switches change them in place, so the
    // stepper keeps its current step.
    private void updateCount() {
        int count = (int) Math.round(countSlider.getValue());
        if (count == stepper.getSteps().size()) {
            return;
        }
        if (count < stepper.getSteps().size()) {
            stepper.getSteps().remove(count, stepper.getSteps().size());
        } else {
            for (int i = stepper.getSteps().size(); i < count; i++) {
                stepper.getSteps().add(steps.get(i));
            }
        }
        // Next on the last step finishes.
        for (int i = 0; i < nextButtons.size(); i++) {
            nextButtons.get(i).setText(i == count - 1 ? "Finish" : "Next");
        }
    }

    private void applyOptions() {
        for (int i = 0; i < steps.size(); i++) {
            RXStep step = steps.get(i);
            step.setContent(contentBox.isSelected() ? pages.get(i) : null);
            step.setDescription(descriptionBox.isSelected() ? "Step " + (i + 1) + " of the setup" : null);
            step.setOptional(optionalBox.isSelected() && i == 2);
            step.setGraphic(graphicBox.isSelected() ? glyphs.get(i) : null);
            step.setValidation(requiredBox.isSelected() && i == 1 ? requiredValidation : null);
        }
    }

    private VBox page(int index, String title) {
        Label heading = new Label(title);
        heading.getStyleClass().add("title");
        Label caption = new Label("The content of step " + (index + 1) + ". Back and Next move between steps;"
                + " a click on a header goes there, in a linear stepper once the steps before it pass.");
        caption.getStyleClass().add("caption");
        caption.setWrapText(true);

        Button back = new Button("Back");
        back.setDisable(index == 0);
        back.setOnAction(event -> stepper.previous());
        Button next = new Button("Next");
        next.setOnAction(event -> stepper.next());
        nextButtons.add(next);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox actions = new HBox(8.0, back, gap, next);
        actions.getStyleClass().add("actions");

        VBox page = new VBox(8.0, heading, caption);
        if (index == 1) {
            page.getChildren().addAll(requiredField, requiredMessage);
        }
        page.getChildren().add(actions);
        page.getStyleClass().add("page");
        return page;
    }

    // ==================== Helpers ====================

    private void updateReadout() {
        String state = stepper.isValidating() ? "validating"
                : stepper.isFinished() ? "finished" : "in progress";
        readout.setText("Current index " + stepper.getCurrentIndex() + "  ·  " + state);
    }

    private Label hint(String text) {
        Label hint = new Label(text);
        hint.getStyleClass().add("hint-label");
        hint.setWrapText(true);
        return hint;
    }

    private static PageAnimation contentAnimationFor(String name) {
        switch (name) {
            case ANIM_SLIDE:
                return new AnimSlide();
            case ANIM_FADE:
                return new AnimFade();
            case ANIM_PARALLAX:
                return new AnimParallax();
            case ANIM_BOX:
                return new AnimBox();
            default:
                return null;
        }
    }
}
