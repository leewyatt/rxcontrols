package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.internal.DialogLayer;
import io.github.leewyatt.rxcontrols.internal.ValidationHintLayer;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback.HintCardTrigger;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TitledPane;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The hint card of {@link RXValidationFeedback} on a form shown in a real
 * window with real pulses: an untouched form has no card; typing that pauses
 * brings the card to the field that keeps the focus; after a submit the
 * card stands below the first field that holds the form up and follows the
 * typing and the focus. Hover previews share the card and leave focus and
 * check revelation alone. A waiting check says so. The card stays inside a
 * scroll pane and leaves with a field that scrolls out of sight, and the same
 * in a split pane, an unselected tab and a collapsed titled pane; it works on
 * controls that are not text inputs; it goes above a dialog for a field in
 * the dialog; a material field has its messages in the card like any field;
 * the card hugs the leading edge from right to
 * left; at the end it lines up with the trailing edge, and beside a field it
 * keeps clear of the field's icon, goes to the other side or below where
 * there is no room, and takes left and right as the screen's; fields that show their messages elsewhere, or a form with the card
 * turned off, get no card; without an overlay pane nothing is shown and one
 * warning is logged, and replacing the page under a card logs none; dispose
 * takes the card away; the theme gives the card the frame of the other cards
 * and colors each line by its kind.
 */
class RXValidationHintCardTest {

    private static final long TIMEOUT_SECONDS = 10;
    // Longer than the card's longest animation.
    private static final long SETTLE_MILLIS = 500;
    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final String CHECKING = "Checking...";
    private static final String CHOOSE_COUNTRY = "Choose a country";
    private static final String CHOOSE_START = "Choose a start date";
    private static final String ACCEPT_TERMS = "Accept the terms to continue";
    private static final String SHORT = "Short names are hard to find";

    private final List<Stage> stages = new ArrayList<>();
    private Page page;
    private RXValidationFeedback feedback;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException alreadyRunning) {
            started.countDown();
        }
        if (!started.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    @AfterEach
    void closeWindows() {
        fx(() -> {
            if (page != null) {
                page.feedback.dispose();
                page.validator.dispose();
            }
            if (feedback != null) {
                feedback.dispose();
            }
            stages.forEach(Stage::close);
        });
    }

    // ==================== Following the focus ====================

    @Test
    void anUntouchedFormShowsNoCardEvenOnTheFocusedField() {
        open(360.0);
        fx(page.username::requestFocus);
        waitFor("the user name field has the focus", () -> ownsFocus(page.username));
        pulses();

        fx(() -> {
            assertNull(page.root.lookup(".validation-hint-layer > .morph-card"));
            assertFalse(page.username.getPseudoClassStates().contains(INVALID));
        });
    }

    @Test
    void typingThatPausesShowsTheCardWhileTheFieldKeepsTheFocus() {
        open(360.0);
        fx(page.username::requestFocus);
        waitFor("the user name field has the focus", () -> ownsFocus(page.username));

        fx(() -> page.username.setText("b"));
        pulses();
        fx(() -> assertNull(page.root.lookup(".validation-hint-layer > .morph-card"), "not at the first key"));

        // A lookup that is still out when the typing pauses shows that it
        // waits, and then its answer.
        fx(() -> page.username.setText("bob"));
        waitFor("the lookup is sent", () -> page.service.requests().size() == 1);
        settleOn(page.username, List.of(CHECKING));
        page.service.request(0).answer(false);
        settleOn(page.username, List.of(SignUpForm.USERNAME_TAKEN));
        fx(() -> assertTrue(ownsFocus(page.username)));
    }

    @Test
    void afterASubmitTheCardStandsBelowTheFirstFieldThatHoldsTheFormUp() {
        open(360.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> {
            ValidationHintLayer layer = layer(page.root, 0);
            assertEquals(1, cards(layer), "one card for the whole form");
            assertTrue(card(page.root).isMouseTransparent(), "the card never takes the mouse");
            Bounds field = inLayer(page.username);
            Bounds card = card();
            assertTrue(card.getMinY() >= field.getMaxY(), "below the field");
            assertEquals(field.getMinX(), card.getMinX(), 1.0, "on the field's leading edge");
            assertTrue(page.terms.getPseudoClassStates().contains(INVALID),
                    "every field with an error is marked, not only the focused one");
        });
    }

    @Test
    void theCardFollowsTheTypingAndTheFocus() {
        open(360.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> page.username.setText("ab"));
        settleOn(page.username, List.of(SignUpForm.USERNAME_LENGTH));

        fx(page.password::requestFocus);
        settleOn(page.password, List.of(SignUpForm.PASSWORD_REQUIRED));
        fx(() -> assertEquals(1, cards(layer(page.root, 0)), "still one card"));

        fx(() -> page.password.setText("abc"));
        settleOn(page.password, List.of(SignUpForm.PASSWORD_LENGTH, SignUpForm.PASSWORD_DIGIT,
                SignUpForm.PASSWORD_SYMBOL));

        // The first field has no room above it in the scroll pane, so the card
        // stays below; a field further down has the room.
        fx(() -> {
            page.feedback.hintCardPlacement(RXPlacement.TOP_START);
            page.username.requestFocus();
        });
        settleOn(page.username, List.of(SignUpForm.USERNAME_LENGTH));
        fx(() -> assertTrue(card().getMinY() >= inLayer(page.username).getMaxY(), "no room above"));
        fx(page.age::requestFocus);
        waitFor("the card is above the age field", () -> card() != null
                && card().getMaxY() <= inLayer(page.age).getMinY());
    }

    @Test
    void aWaitingCheckSaysSoAndTheCardLeavesOnceTheFieldIsRight() {
        open(360.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> page.username.setText("bob"));
        waitFor("the lookup is sent", () -> page.service.requests().size() == 1);
        settleOn(page.username, List.of(CHECKING));

        page.service.request(0).answer(false);
        settleOn(page.username, List.of(SignUpForm.USERNAME_TAKEN));

        fx(() -> page.username.setText("abc"));
        waitFor("the second lookup is sent", () -> page.service.requests().size() == 2);
        page.service.request(1).answer(true);
        waitFor("the card is taken out of the layer", () -> card(page.root) == null);
        fx(() -> assertFalse(page.username.getPseudoClassStates().contains(INVALID)));
    }

    // ==================== Hover ====================

    @Test
    void hoverShowsOnlyRevealedMessagesAndNeverMovesFocus() {
        openForHover();
        fx(() -> {
            page.feedback.hintCardTrigger(HintCardTrigger.HOVER).hintCardShowDelay(Duration.ZERO);
            page.username.requestFocus();
            mouse(page.password, MouseEvent.MOUSE_ENTERED);
            assertFalse(page.form.passwordCheck.isRevealed());
            assertNull(card(page.root));
            page.submit();
        });
        settleOn(page.password, List.of(SignUpForm.PASSWORD_REQUIRED));
        fx(() -> {
            assertTrue(ownsFocus(page.username));
            mouse(page.password, MouseEvent.MOUSE_EXITED);
        });
        waitFor("focus alone keeps the hover card hidden", () -> card(page.root) == null);
        fx(() -> page.feedback.hintCardTrigger(HintCardTrigger.FOCUS));
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
    }

    @Test
    void hoverPreviewReturnsToFocusOnExitOrKeyboardInput() {
        openForHover();
        fx(() -> {
            page.feedback.hintCardTrigger(HintCardTrigger.FOCUS_OR_HOVER).hintCardShowDelay(Duration.ZERO);
            page.submit();
        });
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        MorphCard original = call(() -> card(page.root));
        fx(() -> mouse(page.password, MouseEvent.MOUSE_ENTERED));
        settleOn(page.password, List.of(SignUpForm.PASSWORD_REQUIRED));
        fx(() -> {
            assertSame(original, card(page.root));
            assertTrue(ownsFocus(page.username));
            page.username.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.LEFT,
                    false, false, false, false));
        });
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        fx(() -> mouse(page.password, MouseEvent.MOUSE_MOVED));
        settleOn(page.password, List.of(SignUpForm.PASSWORD_REQUIRED));
        fx(() -> mouse(page.password, MouseEvent.MOUSE_EXITED));
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        fx(() -> {
            mouse(page.password, MouseEvent.MOUSE_ENTERED);
            page.age.requestFocus();
        });
        settleOn(page.age, List.of(SignUpForm.AGE_REQUIRED));
    }

    @Test
    void movingBetweenUncheckedControlsEndsAnActiveOrPendingPreview() {
        openForHover();
        TextField notes = new TextField();
        TextField author = new TextField();
        fx(() -> {
            ((VBox) page.root.getContent()).getChildren().add(new HBox(notes, author));
            page.feedback.hintCardTrigger(HintCardTrigger.FOCUS_OR_HOVER).hintCardShowDelay(Duration.ZERO);
            page.validator.validate();
            notes.requestFocus();
            mouse(page.username, MouseEvent.MOUSE_ENTERED);
        });
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        fx(author::requestFocus);
        sleep(SETTLE_MILLIS);
        fx(() -> {
            assertTrue(ownsFocus(author));
            assertNull(card(page.root));
            page.feedback.hintCardShowDelay(Duration.millis(100));
            mouse(page.username, MouseEvent.MOUSE_MOVED);
            notes.requestFocus();
        });
        sleep(SETTLE_MILLIS);
        fx(() -> assertNull(card(page.root)));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void hoveringANestedFieldAndReturningToTheGroupSelectsTheNearestCheck(boolean leaveRange) {
        openForHover();
        TextField start = new TextField();
        TextField end = new TextField();
        TextField guests = new TextField();
        HBox range = new HBox(12.0, start, end);
        VBox trip = new VBox(guests, range);
        fx(() -> {
            ((VBox) page.scroll.getContent()).getChildren().add(0, trip);
            RXCheck tripCheck = page.validator.check(guests.textProperty()).errorIf(String::isBlank, "Trip");
            RXCheck rangeCheck = page.validator.check(end.textProperty()).errorIf(String::isBlank, "Range");
            RXCheck startCheck = page.validator.check(start.textProperty()).errorIf(String::isBlank, "Start");
            page.feedback.show(tripCheck, trip).show(rangeCheck, range).show(startCheck, start)
                    .hintCardShowDelay(Duration.ZERO);
            page.validator.validate();
            mouse(trip, MouseEvent.MOUSE_ENTERED);
            mouse(range, MouseEvent.MOUSE_ENTERED);
            mouse(start, MouseEvent.MOUSE_ENTERED);
            page.feedback.hintCardTrigger(HintCardTrigger.HOVER);
        });
        settleOn(start, List.of("Start"));
        fx(() -> {
            // JavaFX sends exits from the outermost node left to the innermost.
            if (leaveRange) {
                mouse(range, MouseEvent.MOUSE_EXITED);
            }
            mouse(start, MouseEvent.MOUSE_EXITED);
        });
        sleep(SETTLE_MILLIS);
        fx(() -> {
            assertEquals(List.of(leaveRange ? "Trip" : "Range"), lines(page.root));
            mouse(trip, MouseEvent.MOUSE_EXITED);
            if (!leaveRange) {
                mouse(range, MouseEvent.MOUSE_EXITED);
            }
        });
        waitFor("the pointer has left the group", () -> card(page.root) == null);
    }

    @Test
    void aHoverWaitsForItsDelayAndFollowsTheServerReply() {
        openForHover();
        fx(() -> {
            page.feedback.hintCardTrigger(HintCardTrigger.HOVER);
            page.validator.validate();
            page.password.requestFocus();
            mouse(page.username, MouseEvent.MOUSE_ENTERED);
            assertNull(card(page.root));
            mouse(page.username, MouseEvent.MOUSE_EXITED);
        });
        sleep(SETTLE_MILLIS);
        fx(() -> {
            assertNull(card(page.root));
            mouse(page.username, MouseEvent.MOUSE_ENTERED);
        });
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        fx(() -> page.username.setText("bob"));
        waitFor("the lookup is sent", () -> page.service.requests().size() == 1);
        settleOn(page.username, List.of(CHECKING));
        page.service.request(0).answer(false);
        settleOn(page.username, List.of(SignUpForm.USERNAME_TAKEN));
        fx(() -> {
            assertTrue(ownsFocus(page.password));
            page.validator.reset();
        });
        waitFor("reset clears the hovered message", () -> card(page.root) == null);
    }

    @Test
    void changingSettingsAndDisposingCancelAPendingHover() {
        openForHover();
        fx(() -> {
            page.feedback.hintCardTrigger(HintCardTrigger.HOVER).hintCardShowDelay(Duration.seconds(30));
            page.submit();
            mouse(page.password, MouseEvent.MOUSE_ENTERED);
            assertNull(card(page.root));
            page.feedback.hintCardShowDelay(Duration.ZERO);
        });
        settleOn(page.password, List.of(SignUpForm.PASSWORD_REQUIRED));
        fx(() -> page.feedback.hintCardVisible(false));
        waitFor("turning off the card hides the preview", () -> card(page.root) == null);
        fx(() -> {
            mouse(page.password, MouseEvent.MOUSE_EXITED);
            page.feedback.hintCardShowDelay(Duration.millis(100)).hintCardVisible(true);
            mouse(page.username, MouseEvent.MOUSE_ENTERED);
            page.feedback.dispose();
        });
        sleep(SETTLE_MILLIS);
        fx(() -> assertNull(card(page.root)));
    }

    @Test
    void hoverSettingsRejectInvalidArguments() {
        RXValidationFeedback form = new RXValidationFeedback();
        assertThrows(NullPointerException.class, () -> form.hintCardTrigger(null));
        assertThrows(NullPointerException.class, () -> form.hintCardShowDelay(null));
        for (Duration delay : List.of(Duration.millis(-1), Duration.UNKNOWN, Duration.INDEFINITE)) {
            assertThrows(IllegalArgumentException.class, () -> form.hintCardShowDelay(delay));
        }
    }

    private void openForHover() {
        fx(() -> {
            page = new Page();
            // Only the events sent by the test should move the pointer between fields.
            page.root.setMouseTransparent(true);
            show(page.root, 440.0, 360.0);
        });
        pulses();
    }

    private static void mouse(Node field, EventType<MouseEvent> type) {
        field.fireEvent(new MouseEvent(type, 0, 0, 0, 0, MouseButton.NONE, 0, false, false, false, false,
                false, false, false, false, false, false, null));
    }

    // ==================== Scrolling ====================

    @Test
    void theCardStaysInsideTheScrollPaneAndLeavesWithAFieldThatScrollsOutOfSight() {
        open(300.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> {
            page.scroll.setVvalue(1.0);
            page.terms.requestFocus();
        });
        settleOn(page.terms, List.of(ACCEPT_TERMS));
        fx(() -> assertTrue(card().getMaxY() <= inLayer(page.terms).getMinY(),
                "no room below inside the scroll pane: the card is above"));

        fx(() -> page.scroll.setVvalue(0.0));
        waitFor("the card is taken out of the layer", () -> card(page.root) == null);

        fx(() -> page.scroll.setVvalue(1.0));
        settleOn(page.terms, List.of(ACCEPT_TERMS));
    }

    @Test
    void theCardWorksOnControlsThatAreNotTextInputsAndMovesWithAFieldThatScrolls() {
        open(360.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(page.country::requestFocus);
        settleOn(page.country, List.of(CHOOSE_COUNTRY));
        double gap = call(() -> card().getMinY() - inLayer(page.country).getMaxY());
        double before = call(() -> inLayer(page.country).getMinY());

        fx(() -> page.scroll.setVvalue(1.0));
        pulses();
        sleep(SETTLE_MILLIS);
        fx(() -> {
            assertTrue(inLayer(page.country).getMinY() < before - 5.0, "the field moved up");
            assertEquals(gap, card().getMinY() - inLayer(page.country).getMaxY(), 1.0,
                    "the card moved with the field");
        });

        fx(page.start::requestFocus);
        settleOn(page.start, List.of(CHOOSE_START));
    }

    @Test
    void aFieldAtTheBottomOfASplitPaneItemGetsItsCardAbove() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password);
            VBox top = new VBox(username);
            top.setAlignment(Pos.BOTTOM_LEFT);
            SplitPane split = new SplitPane(top, new VBox(password));
            split.setOrientation(Orientation.VERTICAL);
            root.set(new RXOverlayPane(split));
            show(root.get(), 360.0, 300.0);
            validator.get().validate();
            feedback.focusFirstBlocking(validator.get());
        });
        waitFor("the card is shown", () -> List.of(SignUpForm.USERNAME_REQUIRED).equals(lines(root.get())));
        sleep(SETTLE_MILLIS);

        fx(() -> {
            ValidationHintLayer layer = (ValidationHintLayer) card(root.get()).getParent();
            Bounds field = layer.sceneToLocal(username.localToScene(username.getLayoutBounds()));
            assertTrue(box(card(root.get())).getMaxY() <= field.getMinY(),
                    "no room below inside the split pane's item: the card is above");
            validator.get().dispose();
        });
    }

    @Test
    void aFieldInAnUnselectedTabOrACollapsedTitledPaneHasNoCard() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        TextField age = new TextField();
        TabPane tabs = new TabPane();
        TitledPane more = new TitledPane("More", new VBox(age));
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password)
                    .show(form.ageCheck, age);
            VBox second = new VBox(48.0, new Label("Second tab"), password);
            tabs.getTabs().setAll(new Tab("First", new VBox(username)), new Tab("Second", second));
            more.setAnimated(false);
            root.set(new RXOverlayPane(new VBox(12.0, tabs, more)));
            show(root.get(), 360.0, 320.0);
            validator.get().validate();
            feedback.focusFirstBlocking(validator.get());
        });
        waitFor("the card is at the user name", () -> List.of(SignUpForm.USERNAME_REQUIRED).equals(lines(root.get())));

        // JavaFX moves the focus off a node that becomes invisible on the next
        // pulse; the card goes with it and is never left at the hidden field.
        fx(() -> tabs.getSelectionModel().select(1));
        waitFor("no card at the hidden user name", () -> card(root.get()) == null
                || !ownsFocus(username) && !List.of(SignUpForm.USERNAME_REQUIRED).equals(lines(root.get())));
        fx(password::requestFocus);
        waitFor("the card is at the password", () -> List.of(SignUpForm.PASSWORD_REQUIRED).equals(lines(root.get())));

        fx(age::requestFocus);
        waitFor("the card is at the age", () -> List.of(SignUpForm.AGE_REQUIRED).equals(lines(root.get())));
        fx(() -> more.setExpanded(false));
        waitFor("no card at the collapsed age", () -> card(root.get()) == null
                || !ownsFocus(age) && !List.of(SignUpForm.AGE_REQUIRED).equals(lines(root.get())));
        fx(() -> validator.get().dispose());
    }

    // ==================== Where the card lies ====================

    @Test
    void aFieldInADialogGetsItsCardAboveTheDialog() {
        SignUpForm form = new SignUpForm();
        RXDialog<ButtonType> dialog = new RXDialog<>();
        TextField username = new TextField();
        Button owner = new Button("Open");
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback().show(form.usernameCheck, username);
            root.set(new RXOverlayPane(new VBox(owner)));
            show(root.get(), 420.0, 320.0);
            dialog.setAnimated(false);
            dialog.getButtonTypes().setAll(ButtonType.OK);
            dialog.setContent(new VBox(username));
            dialog.show(owner);
        });
        pulses();
        fx(() -> {
            validator.get().validate();
            feedback.focusFirstBlocking(validator.get());
        });
        waitFor("the card is shown", () -> card(root.get()) != null);
        sleep(SETTLE_MILLIS);

        fx(() -> {
            ValidationHintLayer layer = (ValidationHintLayer) card(root.get()).getParent();
            DialogLayer stack = assertInstanceOf(DialogLayer.class, layer.getParent());
            assertEquals(List.of(dialog, layer), stack.getChildrenUnmodifiable());
            assertSame(layer, root.get().lookup(".validation-icon").getParent(), "the icon shares the card's layer");
            Bounds field = layer.sceneToLocal(username.localToScene(username.getLayoutBounds()));
            Bounds card = box(card(root.get()));
            assertTrue(card.getMinY() >= field.getMaxY(), "below the field");
            assertEquals(field.getMinX(), card.getMinX(), 1.0);
        });
        fx(() -> validator.get().dispose());
    }

    @Test
    void bringingTheOnlyDialogToFrontDoesNotLeaveHintLayersBehind() {
        fx(() -> {
            RXOverlayPane root = new RXOverlayPane(new Button("Open"));
            new Scene(root, 640, 420);
            TextField field = new TextField();
            RXDialog<ButtonType> dialog = editor(field);
            dialog.show(root);
            Parent stack = dialog.getParent();
            RXValidator validator = new RXValidator();
            feedback = new RXValidationFeedback().show(validator.check(field.textProperty())
                    .errorIf(String::isBlank, "Required"), field);
            validator.validate();
            dialog.toFront();
            dialog.close();
            assertTrue(stack.getChildrenUnmodifiable().isEmpty());
            validator.dispose();
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void reorderingAnEditorKeepsItsFocusedFieldAndHintsTogether(boolean front) {
        RXOverlayPane root = new RXOverlayPane(new Button("Open"));
        TextField field = new TextField();
        RXDialog<ButtonType> dialog = editor(field);
        RXDialog<ButtonType> other = editor(new TextField());
        RXValidator validator = new RXValidator();
        fx(() -> {
            show(root, 640, 420);
            (front ? dialog : other).show(root);
            (front ? other : dialog).show(root);
            feedback = new RXValidationFeedback().show(validator.check(field.textProperty())
                    .errorIf(String::isBlank, "Required"), field);
            validator.validate();
            field.requestFocus();
        });
        waitFor("the focused editor shows its hint", () -> card(root) != null);
        fx(() -> {
            MorphCard hint = card(root);
            Node icon = root.lookup(".validation-icon");
            Parent layer = hint.getParent();
            Parent stack = dialog.getParent();
            if (front) {
                dialog.toFront();
            } else {
                dialog.toBack();
            }
            assertEquals(front ? List.of(other, dialog, layer) : List.of(dialog, layer, other),
                    stack.getChildrenUnmodifiable());
            assertTrue(ownsFocus(field));
            assertSame(hint, card(root));
            assertSame(layer, icon.getParent());
            dialog.close();
            other.close();
            assertTrue(stack.getChildrenUnmodifiable().isEmpty());
            validator.dispose();
        });
    }

    private static RXDialog<ButtonType> editor(TextField field) {
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setAnimated(false);
        dialog.setModal(false);
        dialog.setContent(field);
        return dialog;
    }

    @Test
    void aMaterialFieldHasAllItsMessagesInTheCard() {
        SignUpForm form = new SignUpForm();
        RXMaterialTextField username = new RXMaterialTextField();
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            validator.set(new RXValidator());
            form.install(validator.get());
            RXCheck shortName = validator.get().check(form.username)
                    .rule(name -> name.length() == 3 ? RXValidationMessage.warning(SHORT) : null);
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username)
                    .show(shortName, username);
            root.set(new RXOverlayPane(new VBox(username)));
            root.get().setPadding(new Insets(24.0));
            show(root.get(), 360.0, 240.0);
        });
        pulses();
        fx(() -> {
            validator.get().validate();
            feedback.focusFirstBlocking(validator.get());
        });
        waitFor("the field has the focus", () -> ownsFocus(username));
        pulses();
        sleep(SETTLE_MILLIS);
        fx(() -> {
            assertEquals(List.of(SignUpForm.USERNAME_REQUIRED), lines(root.get()));
        });

        fx(() -> username.setText("abc"));
        waitFor("the card shows the warning", () -> List.of(SHORT).equals(lines(root.get())));
        fx(() -> validator.get().dispose());
    }

    @Test
    void fromRightToLeftTheCardHugsTheFieldsLeadingEdge() {
        open(360.0);
        fx(() -> page.root.getScene().setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT));
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> assertCardOnTheRight("a whole scene from right to left"));
    }

    @Test
    void aCardTurnsWithAFormThatTurnsRightToLeftUnderIt() {
        open(360.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        // Only the form turns; the pane and its layers stay left to right.
        fx(() -> page.scroll.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT));
        pulses();
        fx(() -> assertCardOnTheRight("a form from right to left"));
    }

    private void assertCardOnTheRight(String message) {
        MorphCard card = card(page.root);
        Bounds cardInScene = card.localToScene(card.getLayoutBounds());
        Bounds fieldInScene = page.username.localToScene(page.username.getLayoutBounds());
        assertEquals(fieldInScene.getMaxX(), cardInScene.getMaxX(), 1.0, message + ": right edges line up");
        assertTrue(cardInScene.getMinY() >= fieldInScene.getMaxY(), message + ": below the field");
        Node icon = card.lookup(".validation-messages > .message-line > .icon");
        Node text = card.lookup(".validation-messages > .message-line > .message");
        assertTrue(icon.localToScene(icon.getLayoutBounds()).getMinX() > text.localToScene(text.getLayoutBounds()).getMaxX(),
                message + ": the line reads from right to left, its icon first");
    }

    // ==================== Placement ====================

    @Test
    void belowAtTheEndTheCardLinesUpWithTheFieldsTrailingEdge() {
        open(360.0);
        fx(() -> page.feedback.hintCardPlacement(RXPlacement.BOTTOM_END));
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> {
            assertEquals(inLayer(page.username).getMaxX(), card().getMaxX(), 1.0, "trailing edges line up");
            assertTrue(card().getMinY() >= inLayer(page.username).getMaxY(), "below the field");
        });
    }

    @Test
    void besideTheFieldTheCardKeepsClearOfItsIconAndFollowsTheFocus() {
        open(360.0);
        fx(() -> {
            page.username.setMaxWidth(Region.USE_PREF_SIZE);
            page.password.setMaxWidth(Region.USE_PREF_SIZE);
            page.feedback.hintCardPlacement(RXPlacement.RIGHT);
        });
        fx(page::submit);
        settleBeside(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        fx(() -> {
            assertArrowClearOfIcon(page.username);
            assertEquals(inLayer(page.username).getCenterY(), card().getCenterY(), 1.0, "centered on the field");
        });

        fx(page.password::requestFocus);
        settleBeside(page.password, List.of(SignUpForm.PASSWORD_REQUIRED));
        fx(() -> assertArrowClearOfIcon(page.password));

        // The icon and the card come back together while the field has the
        // focus. The card appears where it stays: placed before the icon is,
        // it would slide aside as it fades in.
        fx(() -> page.password.setText("Passw0rd!"));
        waitFor("the card is taken out of the layer", () -> card(page.root) == null);
        AtomicReference<Double> appearedAt = new AtomicReference<>();
        fx(() -> {
            page.password.setText("abc");
            appearedAt.set(card(page.root).getLayoutX());
        });
        settleBeside(page.password, List.of(SignUpForm.PASSWORD_LENGTH, SignUpForm.PASSWORD_DIGIT,
                SignUpForm.PASSWORD_SYMBOL));
        fx(() -> {
            assertArrowClearOfIcon(page.password);
            assertEquals(card().getMinX(), appearedAt.get(), 0.5, "the card appears where it stays");
        });
    }

    // The field's icon sits on its top right corner, half outside the field.
    private void assertArrowClearOfIcon(Node field) {
        Bounds card = card();
        Bounds bounds = inLayer(field);
        Bounds icon = inLayer(iconAt(bounds.getMaxX(), bounds.getMinY()));
        Bounds arrow = inLayer(page.root.lookup(".validation-hint-layer > .morph-card > .arrow"));
        assertTrue(icon.getMaxX() > bounds.getMaxX(), "the icon reaches beyond the field");
        assertTrue(arrow.getMaxX() <= card.getMinX() + 1.0, "the arrow is on the edge facing the field");
        assertTrue(arrow.getMinX() > icon.getMaxX(), "the arrow keeps clear of the icon");
    }

    @Test
    void besideAFieldWithNoRoomTheCardGoesToTheOtherSideOrBelow() {
        open(360.0);
        fx(() -> {
            page.username.setMaxWidth(Region.USE_PREF_SIZE);
            ((VBox) page.username.getParent()).setAlignment(Pos.TOP_RIGHT);
            page.feedback.hintCardPlacement(RXPlacement.RIGHT);
        });
        fx(page::submit);
        settleBeside(page.username, List.of(SignUpForm.USERNAME_REQUIRED));
        fx(() -> assertTrue(card().getMaxX() < inLayer(page.username).getMinX(), "no room right, so left"));

        fx(() -> page.username.setMaxWidth(Double.MAX_VALUE));
        waitFor("no room on either side, so below", () -> card() != null
                && card().getMinY() >= inLayer(page.username).getMaxY());
    }

    @Test
    void besideTheFieldLeftAndRightAreTheScreensFromRightToLeft() {
        open(720.0, 360.0);
        fx(() -> {
            page.root.getScene().setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            page.username.setMaxWidth(Region.USE_PREF_SIZE);
            ((VBox) page.username.getParent()).setAlignment(Pos.TOP_CENTER);
            page.feedback.hintCardPlacement(RXPlacement.RIGHT);
        });
        fx(page::submit);
        settleBeside(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> {
            MorphCard card = card(page.root);
            Bounds cardInScene = card.localToScene(card.getLayoutBounds());
            Bounds fieldInScene = page.username.localToScene(page.username.getLayoutBounds());
            assertTrue(cardInScene.getMinX() > fieldInScene.getMaxX(), "on the screen's right");
        });
    }

    // ==================== No card ====================

    @Test
    void aFieldThatShowsItsMessagesElsewhereGetsNoCard() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        TextField age = new TextField();
        TextField confirm = new TextField();
        RXFormItem confirmItem = new RXFormItem("Again", confirm);
        Label usernameMessage = new Label();
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username, usernameMessage)
                    .show(form.passwordCheck, password, messages -> { })
                    .show(form.confirmCheck, confirm, confirmItem)
                    .show(form.ageCheck, age);
            form.confirm.set("else");
            root.set(new RXOverlayPane(new VBox(12.0, username, usernameMessage, password, confirmItem, age)));
            show(root.get(), 360.0, 240.0);
            validator.get().validate();
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));
        pulses();
        fx(() -> assertNull(card(root.get()), "a message label"));

        fx(password::requestFocus);
        waitFor("the password field has the focus", () -> ownsFocus(password));
        pulses();
        fx(() -> assertNull(card(root.get()), "a renderer"));

        fx(confirm::requestFocus);
        waitFor("the second password field has the focus", () -> ownsFocus(confirm));
        pulses();
        fx(() -> assertNull(card(root.get()), "a form item"));

        fx(age::requestFocus);
        waitFor("the card shows the age", () -> List.of(SignUpForm.AGE_REQUIRED).equals(lines(root.get())));

        fx(() -> feedback.hintCardVisible(false));
        waitFor("the card is taken out when it is turned off", () -> card(root.get()) == null);
        fx(() -> feedback.hintCardVisible(true));
        waitFor("the card comes back", () -> List.of(SignUpForm.AGE_REQUIRED).equals(lines(root.get())));
        fx(() -> validator.get().dispose());
    }

    @Test
    void withoutAnOverlayPaneNoCardIsShownAndOneWarningIsLogged() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(RXValidationFeedback.class.getName());
        logger.addHandler(handler);
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        try {
            VBox root = new VBox(username, password);
            fx(() -> {
                validator.set(new RXValidator());
                form.install(validator.get());
                feedback = new RXValidationFeedback()
                        .show(form.usernameCheck, username)
                        .show(form.passwordCheck, password);
                show(root, 320.0, 240.0);
                validator.get().validate();
                feedback.focusFirstBlocking(validator.get());
            });
            waitFor("the user name field has the focus", () -> ownsFocus(username));
            fx(password::requestFocus);
            waitFor("the password field has the focus", () -> ownsFocus(password));
            fx(username::requestFocus);
            waitFor("the user name field has the focus again", () -> ownsFocus(username));
            pulses();

            fx(() -> {
                assertNull(root.lookup(".validation-hint-layer"), "no card anywhere");
                assertTrue(username.getPseudoClassStates().contains(INVALID), "the marks are set");
                assertEquals(RXValidationStatus.INVALID, validator.get().getStatus());
            });
            List<LogRecord> warnings = records.stream().filter(r -> r.getLevel() == Level.WARNING).toList();
            assertEquals(1, warnings.size(), "logged once for the form");
            assertTrue(warnings.get(0).getMessage().contains("no RXOverlayPane above the field node"));
        } finally {
            logger.removeHandler(handler);
            if (validator.get() != null) {
                fx(() -> validator.get().dispose());
            }
        }
    }

    @Test
    void replacingThePageWhileACardShowsLogsNoWarning() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(RXValidationFeedback.class.getName());
        logger.addHandler(handler);
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        try {
            fx(() -> {
                validator.set(new RXValidator());
                form.install(validator.get());
                feedback = new RXValidationFeedback()
                        .show(form.usernameCheck, username)
                        .show(form.passwordCheck, password);
                root.set(new RXOverlayPane(new VBox(12.0, username, password)));
                show(root.get(), 360.0, 240.0);
                validator.get().validate();
                feedback.focusFirstBlocking(validator.get());
            });
            waitFor("the card shows the user name",
                    () -> List.of(SignUpForm.USERNAME_REQUIRED).equals(lines(root.get())));

            // As after a submit: the page goes, and the scene clears its focus owner only in the next pulse.
            fx(() -> root.get().setContent(new Label("Saved")));
            waitFor("the card goes with the page", () -> card(root.get()) == null);

            assertEquals(List.of(), records.stream().filter(r -> r.getLevel() == Level.WARNING)
                    .map(LogRecord::getMessage).toList());
        } finally {
            logger.removeHandler(handler);
            if (validator.get() != null) {
                fx(() -> validator.get().dispose());
            }
        }
    }

    @Test
    void disposeTakesTheCardAwayAtOnce() {
        open(360.0);
        fx(page::submit);
        settleOn(page.username, List.of(SignUpForm.USERNAME_REQUIRED));

        fx(() -> {
            page.feedback.dispose();
            assertTrue(layer(page.root, 0).getChildren().isEmpty());
            page.username.requestFocus();
            page.password.requestFocus();
        });
        pulses();
        fx(() -> assertNull(card(page.root)));
    }

    // ==================== Theme ====================

    @Test
    void theCardHasThePopupCardFrameAndColorsEachLineByItsKind() {
        SignUpForm form = new SignUpForm();
        FakeUsernameService service = new FakeUsernameService();
        TextField username = new TextField();
        Label secondary = new Label("Probe");
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            secondary.setStyle("-fx-text-fill: -rx-on-surface-secondary;");
            username.textProperty().bindBidirectional(form.username);
            validator.set(new RXValidator());
            form.install(validator.get(), service);
            form.usernameCheck.asyncDelay(Duration.ZERO);
            RXCheck shortName = validator.get().check(form.username)
                    .rule(name -> name.length() == 3 ? RXValidationMessage.warning(SHORT) : null);
            feedback = new RXValidationFeedback()
                    .pendingText(CHECKING)
                    .show(form.usernameCheck, username)
                    .show(shortName, username);
            root.set(new RXOverlayPane(new VBox(12.0, username, secondary)));
            show(root.get(), 360.0, 240.0);
            validator.get().validate();
            feedback.focusFirstBlocking(validator.get());
            form.username.set("bob");
        });
        waitFor("the card shows the warning and the pending text",
                () -> List.of(SHORT, CHECKING).equals(lines(root.get())));
        sleep(SETTLE_MILLIS);

        fx(() -> {
            MorphCard card = card(root.get());
            assertEquals(2, card.getBackground().getFills().size(), "outline and fill");
            assertTrue(card.getEffect() instanceof DropShadow);
            List<HBox> rows = rows(root.get());
            assertEquals(Color.web("#e6a23c"), iconFill(rows.get(0)), "a warning");
            assertEquals(secondary.getTextFill(), ((Label) rows.get(1).getChildren().get(1)).getTextFill(),
                    "the pending text is secondary");
        });
        service.request(0).answer(false);
        waitFor("the card shows the error", () -> List.of(SignUpForm.USERNAME_TAKEN, SHORT).equals(lines(root.get())));
        sleep(SETTLE_MILLIS);

        fx(() -> {
            List<HBox> rows = rows(root.get());
            assertEquals(Color.web("#f56c6c"), iconFill(rows.get(0)), "an error");
            assertEquals(Color.web("#e6a23c"), iconFill(rows.get(1)), "a warning");
            validator.get().dispose();
        });
    }

    // ==================== The page ====================

    // A sign-up form in a scroll pane, with a submit button below it. The
    // fields are far enough apart for a one-line card between them.
    private static final class Page {

        private final SignUpForm form = new SignUpForm();
        private final FakeUsernameService service = new FakeUsernameService();
        private final RXValidator validator = new RXValidator();
        private final TextField username = new TextField();
        private final TextField password = new TextField();
        private final TextField age = new TextField();
        private final ComboBox<String> country = new ComboBox<>(FXCollections.observableArrayList("China", "France"));
        private final DatePicker start = new DatePicker();
        private final CheckBox terms = new CheckBox("I accept the terms");
        private final ScrollPane scroll;
        private final RXOverlayPane root;
        private final RXValidationFeedback feedback;

        private Page() {
            username.textProperty().bindBidirectional(form.username);
            password.textProperty().bindBidirectional(form.password);
            age.textProperty().bindBidirectional(form.ageText);
            form.install(validator, service);
            form.usernameCheck.asyncDelay(Duration.ZERO);
            RXCheck countryCheck = validator.check(country.valueProperty())
                    .errorIf(Objects::isNull, CHOOSE_COUNTRY);
            RXCheck startCheck = validator.check(start.valueProperty())
                    .errorIf(Objects::isNull, CHOOSE_START);
            RXCheck termsCheck = validator.check(terms.selectedProperty())
                    .errorIf(selected -> !selected, ACCEPT_TERMS);
            feedback = new RXValidationFeedback()
                    .pendingText(CHECKING)
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password)
                    .show(form.ageCheck, age)
                    .show(countryCheck, country)
                    .show(startCheck, start)
                    .show(termsCheck, terms);
            VBox fields = new VBox(44.0, username, password, age, country, start, terms);
            fields.setPadding(new Insets(12.0));
            scroll = new ScrollPane(fields);
            scroll.setFitToWidth(true);
            Button create = new Button("Create");
            create.setOnAction(event -> submit());
            VBox content = new VBox(8.0, scroll, create);
            content.setPadding(new Insets(0.0, 0.0, 8.0, 0.0));
            root = new RXOverlayPane(content);
        }

        private void submit() {
            validator.validate();
            feedback.focusFirstBlocking(validator);
        }
    }

    private void open(double height) {
        open(440.0, height);
    }

    private void open(double width, double height) {
        fx(() -> {
            page = new Page();
            show(page.root, width, height);
        });
        pulses();
    }

    // ==================== Helpers ====================

    private void settleOn(Node field, List<String> expected) {
        waitFor("the card says " + expected + " next to the field", () -> {
            Bounds card = card();
            if (card == null || !expected.equals(lines(page.root))) {
                return false;
            }
            Bounds anchor = inLayer(field);
            return card.getMinY() >= anchor.getMaxY() - 1.0 || card.getMaxY() <= anchor.getMinY() + 1.0;
        });
        sleep(SETTLE_MILLIS);
        fx(() -> assertEquals(expected, lines(page.root)));
    }

    private void settleBeside(Node field, List<String> expected) {
        waitFor("the card says " + expected + " beside the field", () -> {
            Bounds card = card();
            if (card == null || !expected.equals(lines(page.root))) {
                return false;
            }
            Bounds anchor = inLayer(field);
            return card.getMinX() >= anchor.getMaxX() - 1.0 || card.getMaxX() <= anchor.getMinX() + 1.0;
        });
        sleep(SETTLE_MILLIS);
        fx(() -> assertEquals(expected, lines(page.root)));
    }

    // The icon centered on a point of the layer.
    private Node iconAt(double x, double y) {
        for (Node icon : page.root.lookupAll(".validation-hint-layer > .validation-icon")) {
            Bounds bounds = inLayer(icon);
            if (Math.abs(bounds.getCenterX() - x) <= 1.0 && Math.abs(bounds.getCenterY() - y) <= 1.0) {
                return icon;
            }
        }
        throw new AssertionError("no icon at " + x + ", " + y);
    }

    // The card follows the scene's focus owner. A node is focused only while
    // the OS has given its window the focus, which a test run cannot count on.
    private static boolean ownsFocus(Node node) {
        return node.getScene() != null && node.getScene().getFocusOwner() == node;
    }

    private static ValidationHintLayer layer(RXOverlayPane root, int index) {
        List<ValidationHintLayer> layers = new ArrayList<>();
        for (Node child : root.getChildrenUnmodifiable()) {
            if (child instanceof ValidationHintLayer layer) {
                layers.add(layer);
            }
        }
        return layers.get(index);
    }

    // The layer also holds the icons of the fields, below the card.
    private static MorphCard card(RXOverlayPane root) {
        return (MorphCard) root.lookup(".validation-hint-layer > .morph-card");
    }

    private static int cards(ValidationHintLayer layer) {
        int count = 0;
        for (Node node : layer.getChildren()) {
            if (node instanceof MorphCard) {
                count++;
            }
        }
        return count;
    }

    // The card's box in the layer, without the arrow and the shadow that reach
    // beyond it.
    private Bounds card() {
        MorphCard card = card(page.root);
        return card == null ? null : box(card);
    }

    private static Bounds box(MorphCard card) {
        return new BoundingBox(card.getLayoutX(), card.getLayoutY(), card.getWidth(), card.getHeight());
    }

    private Bounds inLayer(Node node) {
        return layer(page.root, 0).sceneToLocal(node.localToScene(node.getLayoutBounds()));
    }

    // The lines of the content the card shows now, not of one fading out.
    private static List<HBox> rows(RXOverlayPane root) {
        MorphCard card = card(root);
        List<HBox> rows = new ArrayList<>();
        if (card == null) {
            return rows;
        }
        for (Node node : card.lookupAll(".validation-messages > .message-line")) {
            Node wrapper = node.getParent().getParent();
            if (wrapper.isVisible() && wrapper.getOpacity() > 0.99) {
                rows.add((HBox) node);
            }
        }
        return rows;
    }

    private static List<String> lines(RXOverlayPane root) {
        List<String> texts = new ArrayList<>();
        for (HBox row : rows(root)) {
            texts.add(((Label) row.getChildren().get(1)).getText());
        }
        return texts;
    }

    private static Color iconFill(HBox row) {
        Region icon = (Region) row.getChildren().get(0);
        return (Color) icon.getBackground().getFills().get(0).getFill();
    }

    private void show(Parent root, double width, double height) {
        Stage stage = new Stage();
        stage.setScene(new Scene(root, width, height));
        stages.add(stage);
        stage.show();
        stage.toFront();
    }

    private static void pulses() {
        sleep(100);
    }

    private static void fx(Runnable action) {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("The FX thread did not respond");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        Throwable thrown = failure.get();
        if (thrown instanceof Error error) {
            throw error;
        }
        if (thrown instanceof RuntimeException runtime) {
            throw runtime;
        }
    }

    private static <T> T call(Supplier<T> supplier) {
        AtomicReference<T> result = new AtomicReference<>();
        fx(() -> result.set(supplier.get()));
        return result.get();
    }

    private static void waitFor(String what, BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            if (call(condition::getAsBoolean)) {
                return;
            }
            sleep(10);
        }
        throw new AssertionError("Not reached within " + TIMEOUT_SECONDS + " s: " + what);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
