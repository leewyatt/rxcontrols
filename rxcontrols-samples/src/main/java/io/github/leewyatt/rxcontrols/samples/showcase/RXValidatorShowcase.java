package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback.HintCardTrigger;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Showcase application for {@code RXValidator} and {@code RXValidationFeedback}.
 *
 * <p>The preview is a sign-up form: a user name that a pretend server checks,
 * an email address that can draw a warning, a password that reports every
 * rule it breaks, a confirmation, a JavaFX combo box and a check box. The
 * control panel turns each way of showing the messages on and off on its own:
 * the hint card that follows focus or hover, the icons with their tooltips, and
 * labels under the fields, which replace the other two. The icons tell an
 * error, a warning and a field that waits for the server apart by their
 * shape, and the user name and the password can also show a check mark when
 * they pass. It also sets how long the typing pauses before a field shows its
 * messages, the card's placement, the text shown while the server answers,
 * the check marks, the icons' point and offset, the server's delay and the
 * form's direction, and reads out the validator's status.</p>
 */
public class RXValidatorShowcase extends RXShowcaseApplication {

    private static final Set<String> TAKEN = Set.of("admin", "bob", "root");

    private final RXValidator validator = new RXValidator();
    private final List<Field> fields = new ArrayList<>();
    private final BooleanProperty labelsShown = new SimpleBooleanProperty(this, "labelsShown");
    private final Label result = new Label();
    private RXValidationFeedback feedback;
    private VBox preview;

    // The feedback's settings, kept here because showing labels builds a new feedback.
    private boolean hintCardVisible = true;
    private HintCardTrigger hintCardTrigger = HintCardTrigger.FOCUS;
    private double hoverDelayMillis = RXValidationFeedback.DEFAULT_HINT_CARD_SHOW_DELAY.toMillis();
    private boolean iconVisible = true;
    private RXPlacement hintCardPlacement = RXPlacement.BOTTOM_START;
    private String pendingText = "Checking the name...";
    private boolean revealOnPause = true;
    private double revealDelaySeconds = RXValidationFeedback.DEFAULT_REVEAL_DELAY.toSeconds();
    private Pos iconPosition = Pos.TOP_RIGHT;
    private boolean validIcons = true;
    private double iconOffsetX;
    private double iconOffsetY;
    private double serverDelaySeconds = 1.2;

    private RXTextField userName;
    private RXTextField email;
    private RXPasswordField password;
    private RXPasswordField confirm;
    private ComboBox<String> country;
    private CheckBox terms;

    @Override
    protected String title() {
        return "RXValidator";
    }

    @Override
    protected String subtitle() {
        return "Form checks with marks, a hint card, icons with tooltips or message labels.";
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-validator-showcase.css").toExternalForm();
    }

    @Override
    protected double sceneHeight() {
        return 720.0;
    }

    // ==================== Preview ====================

    @Override
    protected Node createPreview() {
        userName = new RXTextField();
        email = new RXTextField();
        password = new RXPasswordField();
        confirm = new RXPasswordField();
        country = new ComboBox<>(FXCollections.observableArrayList("Canada", "China", "France", "Germany", "Japan"));
        country.setPromptText("Choose a country");
        country.setMaxWidth(Double.MAX_VALUE);
        terms = new CheckBox("I accept the terms");

        RXCheck nameCheck = validator.check(userName.textProperty())
                .errorIf(String::isBlank, "Enter a user name")
                .errorIf(text -> text.strip().length() < 3, "Use at least 3 characters")
                .asyncRule(this::isFree, free -> free ? null : RXValidationMessage.error("This name is taken"));
        RXCheck emailCheck = validator.check(email.textProperty())
                .errorIf(String::isBlank, "Enter an email address")
                .errorIf(text -> !text.strip().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
                        "Enter an address like name@company.com")
                .warnIf(text -> text.strip().toLowerCase(Locale.ROOT).endsWith("@example.com"),
                        "Mail to example.com is never delivered");
        RXCheck passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .errorIf(text -> text.length() < 8, "Use at least 8 characters")
                .errorIf(text -> text.chars().noneMatch(Character::isDigit), "Add a digit")
                .errorIf(text -> text.chars().noneMatch(Character::isUpperCase), "Add an uppercase letter")
                .warnIf(text -> text.chars().allMatch(Character::isLetterOrDigit), "A symbol makes it stronger");
        RXCheck confirmCheck = validator.check(confirm.textProperty())
                .dependsOn(password.textProperty())
                .errorIf(text -> !text.equals(password.getText()), "The passwords do not match");
        RXCheck countryCheck = validator.check(country.valueProperty())
                .errorIf(Objects::isNull, "Choose a country");
        RXCheck termsCheck = validator.check(terms.selectedProperty())
                .errorIf(selected -> !selected, "Accept the terms to continue");

        VBox form = new VBox(12.0,
                field("User name (taken: admin, bob, root)", userName, nameCheck, "We check whether the name is available."),
                field("Email", email, emailCheck, "Use an address where you can receive mail."),
                field("Password", password, passwordCheck, ""),
                field("Confirm password", confirm, confirmCheck, ""),
                field("Country", country, countryCheck, ""),
                field(null, terms, termsCheck, ""));
        form.getStyleClass().add("validator-form");
        buildFeedback();

        Button create = new Button("Create account");
        create.setDefaultButton(true);
        create.disableProperty().bind(validator.validatingProperty());
        create.setOnAction(event -> submit());
        result.getStyleClass().add("result");
        HBox actions = new HBox(12.0, create, result);
        actions.setAlignment(Pos.CENTER_LEFT);

        Label heading = new Label("Sign up");
        heading.getStyleClass().add("preview-heading");
        Label hint = new Label("Stop typing in a field or leave it to see what is wrong with it, or press "
                + "Create account to check them all. Point at an icon for its messages.");
        hint.getStyleClass().add("preview-hint");
        hint.setWrapText(true);
        hint.setMinHeight(Region.USE_PREF_SIZE);

        preview = new VBox(14.0, heading, hint, form, actions);
        preview.getStyleClass().add("preview-content");
        preview.setFillWidth(true);
        preview.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return preview;
    }

    private VBox field(String caption, Node node, RXCheck check, String helpText) {
        Label message = new Label(helpText);
        message.setWrapText(true);
        message.setMinHeight(Region.USE_PREF_SIZE);
        BooleanBinding shown = labelsShown.and(message.textProperty().isNotEmpty());
        message.visibleProperty().bind(shown);
        message.managedProperty().bind(shown);
        fields.add(new Field(check, node, message));
        VBox row = new VBox(4.0);
        if (caption != null) {
            Label label = new Label(caption);
            label.setLabelFor(node);
            row.getChildren().add(label);
        }
        row.getChildren().addAll(node, message);
        return row;
    }

    // How a form shows its messages is chosen per node when it is shown, so
    // switching labels on or off takes a new feedback; the checks stay revealed.
    private void buildFeedback() {
        if (feedback != null) {
            feedback.dispose();
        }
        feedback = new RXValidationFeedback()
                .hintCardVisible(hintCardVisible)
                .hintCardTrigger(hintCardTrigger)
                .hintCardShowDelay(Duration.millis(hoverDelayMillis))
                .iconVisible(iconVisible)
                .hintCardPlacement(hintCardPlacement)
                .pendingText(pendingText)
                .revealDelay(revealDelay())
                .iconPosition(iconPosition)
                .iconOffset(iconOffsetX, iconOffsetY);
        for (Field field : fields) {
            if (labelsShown.get()) {
                feedback.show(field.check(), field.node(), field.message());
            } else {
                feedback.show(field.check(), field.node());
            }
        }
        showValidIcons();
    }

    // A check mark says something only where the user could not be sure:
    // whether the name is free, whether the password meets its rules.
    private void showValidIcons() {
        feedback.validIconVisible(userName, validIcons).validIconVisible(password, validIcons);
    }

    private Duration revealDelay() {
        return revealOnPause ? Duration.seconds(revealDelaySeconds) : Duration.INDEFINITE;
    }

    private void submit() {
        result.setText("");
        validator.validate(outcome -> {
            if (outcome == RXValidationOutcome.PASSED) {
                result.setText("Welcome, " + userName.getText().strip() + "! (Nothing was sent.)");
            } else if (outcome != RXValidationOutcome.SUPERSEDED) {
                feedback.focusFirstBlocking(validator);
            }
        });
    }

    private CompletableFuture<Boolean> isFree(String name) {
        boolean free = !TAKEN.contains(name.strip().toLowerCase(Locale.ROOT));
        return CompletableFuture.supplyAsync(() -> free, CompletableFuture.delayedExecutor(
                Math.round(serverDelaySeconds * 1000.0), TimeUnit.MILLISECONDS));
    }

    // ==================== Control panel ====================

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Feedback", feedbackGrid()),
                section("Hint card", hintCardGrid()),
                section("Icons", iconGrid()),
                section("Form", formGrid()),
                section("State", stateBox()));
    }

    private Node feedbackGrid() {
        CheckBox card = new CheckBox("Hint card");
        card.setSelected(hintCardVisible);
        card.selectedProperty().addListener((obs, old, on) -> {
            hintCardVisible = on;
            feedback.hintCardVisible(on);
        });
        CheckBox icons = new CheckBox("Icons, with the messages in tooltips");
        icons.setSelected(iconVisible);
        icons.selectedProperty().addListener((obs, old, on) -> {
            iconVisible = on;
            feedback.iconVisible(on);
        });
        card.disableProperty().bind(labelsShown);
        icons.disableProperty().bind(labelsShown);

        CheckBox labels = new CheckBox("Labels under the fields");
        labels.selectedProperty().addListener((obs, old, on) -> {
            labelsShown.set(on);
            buildFeedback();
        });
        Label note = new Label("Labels replace the cards and icons. Field marks stay on. Messages temporarily "
                + "replace the help text under User name and Email.");
        note.getStyleClass().add("note");
        note.setWrapText(true);
        note.setMinHeight(Region.USE_PREF_SIZE);

        TextField pending = new TextField(pendingText);
        pending.setPromptText("None");
        pending.textProperty().addListener((obs, old, text) -> {
            pendingText = text;
            feedback.pendingText(text);
        });

        CheckBox onPause = new CheckBox("Show a field's messages when the typing pauses");
        onPause.setSelected(revealOnPause);
        Slider pause = createSlider(0.0, 3.0, revealDelaySeconds);
        pause.disableProperty().bind(onPause.selectedProperty().not());
        onPause.selectedProperty().addListener((obs, old, on) -> {
            revealOnPause = on;
            feedback.revealDelay(revealDelay());
        });
        pause.valueProperty().addListener((obs, old, value) -> {
            revealDelaySeconds = value.doubleValue();
            feedback.revealDelay(revealDelay());
        });

        return createGrid(
                row(card),
                row(icons),
                row(labels),
                row(note),
                row("Pending text", pending),
                row(onPause),
                row("Pause", pause, createValueLabel(pause, "%.1f s")));
    }

    private Node hintCardGrid() {
        ComboBox<HintCardTrigger> trigger = new ComboBox<>(FXCollections.observableArrayList(HintCardTrigger.values()));
        trigger.setValue(hintCardTrigger);
        trigger.setMaxWidth(Double.MAX_VALUE);
        trigger.valueProperty().addListener((obs, old, value) -> {
            hintCardTrigger = value;
            feedback.hintCardTrigger(value);
        });
        Slider delay = createSlider(0.0, 1500.0, hoverDelayMillis);
        delay.disableProperty().bind(trigger.valueProperty().isEqualTo(HintCardTrigger.FOCUS));
        delay.valueProperty().addListener((obs, old, value) -> {
            hoverDelayMillis = value.doubleValue();
            feedback.hintCardShowDelay(Duration.millis(hoverDelayMillis));
        });
        ComboBox<RXPlacement> placement = new ComboBox<>(FXCollections.observableArrayList(RXPlacement.values()));
        placement.setValue(hintCardPlacement);
        placement.setMaxWidth(Double.MAX_VALUE);
        placement.valueProperty().addListener((obs, old, value) -> {
            hintCardPlacement = value;
            feedback.hintCardPlacement(value);
        });
        Node grid = createGrid(row("Trigger", trigger),
                row("Hover delay", delay, createValueLabel(delay, "%.0f ms")),
                row("Placement", placement));
        grid.disableProperty().bind(labelsShown);
        return grid;
    }

    private Node iconGrid() {
        ComboBox<Pos> position = new ComboBox<>(FXCollections.observableArrayList(Pos.values()));
        position.setValue(iconPosition);
        position.setMaxWidth(Double.MAX_VALUE);
        position.valueProperty().addListener((obs, old, value) -> {
            iconPosition = value;
            feedback.iconPosition(value);
        });
        final double reach = 24.0;
        Slider offsetX = createSlider(-reach, reach, iconOffsetX);
        offsetX.valueProperty().addListener((obs, old, value) -> {
            iconOffsetX = value.doubleValue();
            feedback.iconOffset(iconOffsetX, iconOffsetY);
        });
        Slider offsetY = createSlider(-reach, reach, iconOffsetY);
        offsetY.valueProperty().addListener((obs, old, value) -> {
            iconOffsetY = value.doubleValue();
            feedback.iconOffset(iconOffsetX, iconOffsetY);
        });
        CheckBox validMarks = new CheckBox("Check marks on User name and Password when they pass");
        validMarks.setSelected(validIcons);
        validMarks.selectedProperty().addListener((obs, old, on) -> {
            validIcons = on;
            showValidIcons();
        });
        Node grid = createGrid(
                row(validMarks),
                row("Position", position),
                row("Offset x", offsetX, createValueLabel(offsetX, "%.0f px")),
                row("Offset y", offsetY, createValueLabel(offsetY, "%.0f px")));
        grid.disableProperty().bind(labelsShown);
        return grid;
    }

    private Node formGrid() {
        CheckBox rightToLeft = new CheckBox("Right to left");
        rightToLeft.selectedProperty().addListener((obs, old, on) -> preview.setNodeOrientation(
                on ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT));

        Slider delay = createSlider(0.2, 3.0, serverDelaySeconds);
        delay.valueProperty().addListener((obs, old, value) -> serverDelaySeconds = value.doubleValue());

        Button fill = new Button("Fill in");
        fill.setOnAction(event -> {
            userName.setText("ada");
            email.setText("ada@company.com");
            password.setText("Secret-2026");
            confirm.setText("Secret-2026");
            country.setValue("Canada");
            terms.setSelected(true);
        });
        Button clear = new Button("Clear + reset()");
        clear.setOnAction(event -> {
            userName.clear();
            email.clear();
            password.clear();
            confirm.clear();
            country.setValue(null);
            terms.setSelected(false);
            validator.reset();
            result.setText("");
        });
        HBox commands = new HBox(8.0, fill, clear);

        return createGrid(
                row(rightToLeft),
                row("Server delay", delay, createValueLabel(delay, "%.1f s")),
                row(commands));
    }

    private Node stateBox() {
        Label status = new Label();
        status.textProperty().bind(Bindings.createStringBinding(
                () -> "status: " + validator.getStatus(), validator.statusProperty()));
        Label validating = new Label();
        validating.textProperty().bind(Bindings.createStringBinding(
                () -> "validating: " + validator.isValidating(), validator.validatingProperty()));
        return new VBox(6.0, status, validating);
    }

    private record Field(RXCheck check, Node node, Label message) {
    }

    public static void main(String[] args) {
        launch(args);
    }
}
