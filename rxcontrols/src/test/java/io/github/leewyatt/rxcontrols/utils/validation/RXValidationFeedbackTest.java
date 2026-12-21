package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link RXValidationFeedback} on a form shown in a real window with real
 * pulses: an untouched form shows nothing, a field shows its messages once the
 * focus leaves it for another node but not while the focus moves inside it,
 * and once the typing in it pauses, for all checks of the focused node
 * together when one of them has something to say; a zero pause shows them at
 * the change, an indefinite one waits for the focus to leave, and reset,
 * dispose or closing the window drop a reveal that waits; the field that
 * holds the focus at a reset stays quiet when the focus first leaves it
 * unchanged; a
 * submit moves the focus to the first field that holds the form up, two checks
 * on one field do not overwrite each other, a renderer hears of each list of
 * messages once, a check that waits is marked only once revealed, a material
 * field is marked like any node, a bound accessible help is left alone, a
 * message label shows its own text, without the error mark, while its node
 * has nothing to say, and dispose takes everything back.
 */
class RXValidationFeedbackTest {

    private static final long TIMEOUT_SECONDS = 10;
    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("rx-warning");
    private static final PseudoClass VALIDATING = PseudoClass.getPseudoClass("rx-validating");
    private static final PseudoClass VALID = PseudoClass.getPseudoClass("rx-valid");
    private static final String SHORT = "Short names are hard to find";
    private static final String CHECKING = "Checking...";
    private static final String HELP = "Letters, digits and underscores";
    private static final long PAUSE_MILLIS = 200;

    private final List<Stage> stages = new ArrayList<>();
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
            if (feedback != null) {
                feedback.dispose();
            }
            stages.forEach(Stage::close);
        });
    }

    // ==================== Revealing ====================

    @Test
    void anUntouchedFormShowsNothing() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        Label message = new Label();
        fx(() -> {
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message));
        });
        pulses();

        fx(() -> {
            assertEquals(RXValidationStatus.INVALID, form.usernameCheck.getStatus());
            assertMarks(username, false, false, false, false);
            assertEquals("", message.getText());
            assertNull(username.getAccessibleHelp());
        });
    }

    @Test
    void aFieldShowsItsMessagesAfterTheFocusLeavesIt() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        Label usernameMessage = new Label();
        Label passwordMessage = new Label();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username, usernameMessage)
                    .show(form.passwordCheck, password, passwordMessage);
            show(new VBox(username, usernameMessage, password, passwordMessage));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        fx(() -> username.setText("a"));
        pulses();
        fx(() -> assertMarks(username, false, false, false, false));

        fx(password::requestFocus);
        waitFor("the password field has the focus", () -> ownsFocus(password));

        fx(() -> {
            assertMarks(username, true, false, false, false);
            assertTrue(usernameMessage.getPseudoClassStates().contains(INVALID));
            assertEquals(SignUpForm.USERNAME_LENGTH, usernameMessage.getText());
            assertEquals(SignUpForm.USERNAME_LENGTH, username.getAccessibleHelp());
            assertMarks(password, false, false, false, false);
            assertEquals("", passwordMessage.getText());
        });
    }

    @Test
    void focusThatMovesInsideANodeDoesNotLeaveIt() {
        ToggleGroup plans = new ToggleGroup();
        RadioButton basic = new RadioButton("Basic");
        RadioButton pro = new RadioButton("Pro");
        VBox plan = new VBox(basic, pro);
        TextField name = new TextField();
        Label message = new Label();
        AtomicReference<RXCheck> planCheck = new AtomicReference<>();
        fx(() -> {
            basic.setToggleGroup(plans);
            pro.setToggleGroup(plans);
            RXValidator validator = new RXValidator();
            planCheck.set(validator.check(plans.selectedToggleProperty())
                    .errorIf(toggle -> toggle == null, "Choose a plan"));
            feedback = new RXValidationFeedback().show(planCheck.get(), plan, message);
            show(new VBox(plan, message, name));
            basic.requestFocus();
        });
        waitFor("the first plan has the focus", () -> ownsFocus(basic));

        fx(pro::requestFocus);
        waitFor("the second plan has the focus", () -> ownsFocus(pro));
        pulses();
        fx(() -> {
            assertFalse(planCheck.get().isRevealed());
            assertEquals("", message.getText());
        });

        fx(name::requestFocus);
        waitFor("the name field has the focus", () -> ownsFocus(name));
        fx(() -> {
            assertTrue(planCheck.get().isRevealed());
            assertMarks(plan, true, false, false, false);
            assertEquals("Choose a plan", message.getText());
        });
    }

    // ==================== Revealing after a pause ====================

    @Test
    void aFocusedFieldShowsItsMessagesOnceTheTypingPauses() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        Label message = new Label();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback().show(form.usernameCheck, username, message);
            show(new VBox(username, message));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        // Each change starts the one-second pause again: 1.2 s after the first
        // change and 0.6 s after the second, nothing is shown yet.
        fx(() -> username.setText("a"));
        sleep(600);
        fx(() -> username.setText("ab"));
        sleep(600);
        fx(() -> {
            assertFalse(form.usernameCheck.isRevealed());
            assertMarks(username, false, false, false, false);
            assertEquals("", message.getText());
        });

        waitFor("the field shows its message", () -> SignUpForm.USERNAME_LENGTH.equals(message.getText()));
        fx(() -> {
            assertTrue(ownsFocus(username), "while the user is still in the field");
            assertMarks(username, true, false, false, false);
        });
    }

    @Test
    void aPauseRevealsTheFocusedNodeOnlyWhenItHasSomethingToSay() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        TextField confirm = new TextField();
        Label confirmMessage = new Label();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            password.textProperty().bindBidirectional(form.password);
            confirm.textProperty().bindBidirectional(form.confirm);
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .revealDelay(Duration.millis(PAUSE_MILLIS))
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password)
                    .show(form.confirmCheck, confirm, confirmMessage);
            show(new VBox(username, password, confirm, confirmMessage));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        fx(() -> username.setText("abc"));
        sleep(3 * PAUSE_MILLIS);
        fx(() -> {
            assertFalse(form.usernameCheck.isRevealed(), "a check that passes is not revealed");
            assertMarks(username, false, false, false, false);
        });

        fx(password::requestFocus);
        waitFor("the password field has the focus", () -> ownsFocus(password));
        // The confirmation reads the password too, but its node does not have
        // the focus, and neither has it when its own input changes.
        fx(() -> {
            password.setText("x");
            form.confirm.set("y");
        });
        waitFor("the password field shows its messages", form.passwordCheck::isRevealed);
        sleep(3 * PAUSE_MILLIS);
        fx(() -> {
            assertMarks(password, true, false, false, false);
            assertFalse(form.confirmCheck.isRevealed());
            assertMarks(confirm, false, false, false, false);
            assertEquals("", confirmMessage.getText());
        });
    }

    @Test
    void aPauseRevealsEveryCheckOfTheNodeTogether() {
        StringProperty title = new SimpleStringProperty("");
        TextField field = new TextField();
        AtomicReference<RXCheck> length = new AtomicReference<>();
        AtomicReference<RXCheck> punctuation = new AtomicReference<>();
        fx(() -> {
            RXValidator validator = new RXValidator();
            length.set(validator.check(title).errorIf(text -> text.length() < 3, "Use at least 3 characters"));
            punctuation.set(validator.check(title).errorIf(text -> text.contains("!"), "Leave out the !"));
            feedback = new RXValidationFeedback()
                    .revealDelay(Duration.ZERO)
                    .show(length.get(), field)
                    .show(punctuation.get(), field);
            show(new VBox(field));
            field.requestFocus();
        });
        waitFor("the field has the focus", () -> ownsFocus(field));

        fx(() -> {
            title.set("a");
            assertTrue(length.get().isRevealed());
            assertTrue(punctuation.get().isRevealed(), "the node's check that passes is revealed with the other");

            title.set("abc!");
            assertEquals(List.of("Leave out the !"), RXValidatorSyncTest.texts(punctuation.get().getVisibleMessages()));
            assertMarks(field, true, false, false, false);
        });
    }

    @Test
    void aZeroPauseShowsTheMessagesAtTheChangeAndAnIndefiniteOneWaitsForTheFocusToLeave() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        Label message = new Label();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .revealDelay(Duration.ZERO)
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message, password));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        fx(() -> {
            username.setText("a");
            assertTrue(form.usernameCheck.isRevealed(), "at the change itself");
            assertEquals(SignUpForm.USERNAME_LENGTH, message.getText());

            validator.get().reset();
            feedback.revealDelay(Duration.INDEFINITE);
            username.setText("ab");
        });
        // Longer than the default pause.
        sleep(1500);
        fx(() -> {
            assertFalse(form.usernameCheck.isRevealed());
            assertEquals("", message.getText());
        });

        fx(password::requestFocus);
        waitFor("the password field has the focus", () -> ownsFocus(password));
        fx(() -> {
            assertTrue(form.usernameCheck.isRevealed());
            assertEquals(SignUpForm.USERNAME_LENGTH, message.getText());
        });
    }

    @Test
    void resetAndDisposeDropARevealThatWaitsForItsPause() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        Label message = new Label();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .revealDelay(Duration.millis(PAUSE_MILLIS))
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        // A field that is cleared after it was submitted, while it keeps the
        // focus: the empty value fails, but the form is fresh again.
        fx(() -> username.setText("abc"));
        fx(() -> {
            username.setText("");
            validator.get().reset();
        });
        sleep(3 * PAUSE_MILLIS);
        fx(() -> {
            assertFalse(form.usernameCheck.isRevealed());
            assertMarks(username, false, false, false, false);
            assertEquals("", message.getText());
        });

        fx(() -> {
            username.setText("a");
            feedback.dispose();
        });
        sleep(3 * PAUSE_MILLIS);
        fx(() -> assertFalse(form.usernameCheck.isRevealed()));
    }

    @Test
    void theFieldFocusedAtAResetStaysQuietWhenTheFocusFirstLeavesItUnchanged() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            password.textProperty().bindBidirectional(form.password);
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .revealDelay(Duration.INDEFINITE)
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password);
            show(new VBox(username, password));
            password.requestFocus();
        });
        waitFor("the password field has the focus", () -> ownsFocus(password));

        // The user submits from the last field; the application clears the
        // form, resets it and moves the focus back to the first field.
        fx(() -> password.setText("abc"));
        fx(() -> {
            password.setText("");
            validator.get().reset();
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));
        fx(() -> {
            assertFalse(form.passwordCheck.isRevealed());
            assertMarks(password, false, false, false, false);
        });

        // Only that first leave: the user leaving the fields afterwards still
        // reveals them.
        fx(password::requestFocus);
        waitFor("the password field has the focus", () -> ownsFocus(password));
        fx(username::requestFocus);
        waitFor("the user name field has the focus", () -> ownsFocus(username));
        fx(() -> {
            assertTrue(form.usernameCheck.isRevealed(), "it did not hold the focus at the reset");
            assertTrue(form.passwordCheck.isRevealed());
        });

        // A change after the reset is the user's.
        fx(() -> {
            validator.get().reset();
            username.setText("a");
            password.requestFocus();
        });
        waitFor("the password field has the focus", () -> ownsFocus(password));
        fx(() -> assertTrue(form.usernameCheck.isRevealed()));
    }

    @Test
    void closingTheWindowDropsARevealThatWaitsForItsPause() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        Label message = new Label();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .revealDelay(Duration.millis(PAUSE_MILLIS))
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        // The user types and closes the window; the application then clears
        // the closed form, whose field still owns the focus of its scene.
        fx(() -> {
            username.setText("a");
            stages.forEach(Stage::close);
        });
        sleep(3 * PAUSE_MILLIS);
        fx(() -> {
            assertFalse(form.usernameCheck.isRevealed());
            username.setText("");
        });
        sleep(3 * PAUSE_MILLIS);
        fx(() -> {
            assertTrue(ownsFocus(username));
            assertFalse(form.usernameCheck.isRevealed());
            assertEquals("", message.getText());
        });
    }

    @Test
    void aSubmitRevealsEveryCheckAndFocusesTheFirstBlockingField() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        TextField age = new TextField();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            validator.set(new RXValidator());
            form.install(validator.get());
            form.username.set("abc");
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password)
                    .show(form.ageCheck, age);
            show(new VBox(username, password, age));
            username.requestFocus();
        });
        waitFor("the user name field has the focus", () -> ownsFocus(username));

        fx(() -> {
            assertFalse(validator.get().validate());
            assertTrue(feedback.focusFirstBlocking(validator.get()));
        });
        waitFor("the password field has the focus", () -> ownsFocus(password));

        fx(() -> {
            assertMarks(username, false, false, false, true);
            assertMarks(password, true, false, false, false);
            assertMarks(age, true, false, false, false);
            assertSame(password, password.getScene().getFocusOwner());
        });
    }

    // ==================== Several checks on one node ====================

    @Test
    void twoChecksOnOneFieldShowTogetherAndNeitherWipesTheOther() {
        StringProperty name = new SimpleStringProperty("");
        TextField field = new TextField();
        Label message = new Label();
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            validator.set(new RXValidator());
            RXValueCheck<String> required = validator.get().check(name)
                    .errorIf(String::isEmpty, SignUpForm.USERNAME_REQUIRED);
            RXValueCheck<String> length = validator.get().check(name)
                    .rule(text -> text.length() >= 3 ? null : RXValidationMessage.warning(SHORT));
            feedback = new RXValidationFeedback()
                    .show(required, field, message)
                    .show(length, field);
            show(new VBox(field, message));
            validator.get().validate();
        });
        pulses();

        fx(() -> {
            assertMarks(field, true, false, false, false);
            assertEquals(SignUpForm.USERNAME_REQUIRED + "\n" + SHORT, message.getText());
            name.set("ab");
        });
        pulses();

        fx(() -> {
            assertMarks(field, false, true, false, false);
            assertTrue(message.getPseudoClassStates().contains(WARNING));
            assertEquals(SHORT, message.getText());
            name.set("abc");
        });
        pulses();

        fx(() -> {
            assertMarks(field, false, false, false, true);
            assertEquals("", message.getText());
            assertNull(field.getAccessibleHelp());
        });
    }

    @Test
    void aRendererReceivesTheMessagesOfItsNodeAndAnEmptyListAtDispose() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        List<List<RXValidationMessage>> received = new ArrayList<>();
        fx(() -> {
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username, received::add);
            show(new VBox(username));
            validator.validate();
        });
        pulses();

        fx(() -> {
            List<RXValidationMessage> last = received.get(received.size() - 1);
            assertEquals(List.of(RXValidationMessage.error(SignUpForm.USERNAME_REQUIRED)), last);
            feedback.dispose();
            assertEquals(List.of(), received.get(received.size() - 1));
            assertMarks(username, false, false, false, false);
        });
    }

    @Test
    void aRendererIsCalledOnceForEachChangeOfItsMessages() {
        StringProperty name = new SimpleStringProperty("");
        TextField field = new TextField();
        List<List<String>> received = new ArrayList<>();
        Consumer<List<RXValidationMessage>> renderer = messages -> received.add(RXValidatorSyncTest.texts(messages));
        fx(() -> {
            RXValidator validator = new RXValidator();
            RXValueCheck<String> required = validator.check(name).errorIf(String::isEmpty, SignUpForm.USERNAME_REQUIRED);
            RXValueCheck<String> tooLong = validator.check(name)
                    .errorIf(text -> text.length() > 20, "Use at most 20 characters");
            feedback = new RXValidationFeedback().show(required, field, renderer);
            assertEquals(List.of(List.of()), received);

            // Revealed, then fixed, then broken again: the status and the
            // messages change together each time.
            validator.validate();
            name.set("abcd");
            name.set("");
            assertEquals(List.of(List.of(), List.of(SignUpForm.USERNAME_REQUIRED), List.of(),
                    List.of(SignUpForm.USERNAME_REQUIRED)), received);

            // The same renderer for a second check that has nothing to say: its
            // place is cleared and written again, though the list is the same.
            received.clear();
            feedback.show(tooLong, field, renderer);
            assertEquals(List.of(List.of(), List.of(SignUpForm.USERNAME_REQUIRED)), received);
            validator.dispose();
        });
    }

    // ==================== Asynchronous rules ====================

    @Test
    void anUnrevealedCheckThatWaitsLeavesItsNodeUnmarked() {
        TextField field = new TextField();
        Label message = new Label();
        fx(() -> {
            RXValidator validator = new RXValidator();
            // A value filled in before the form opens, whose lookup never answers.
            RXValueCheck<String> check = validator.check(new SimpleStringProperty("abc"))
                    .asyncRule(value -> new CompletableFuture<RXValidationMessage>());
            feedback = new RXValidationFeedback().show(check, field, message);
            assertEquals(RXValidationStatus.PENDING, check.getStatus());
            assertMarks(field, false, false, false, false);
            assertMarks(message, false, false, false, false);

            check.setRevealed(true);
            assertMarks(field, false, false, true, false);
            assertMarks(message, false, false, true, false);
            validator.dispose();
        });
    }

    @Test
    void whileALookupRunsTheFieldKeepsItsLastResultAndShowsThePendingText() {
        SignUpForm form = new SignUpForm();
        FakeUsernameService service = new FakeUsernameService();
        TextField username = new TextField();
        Label message = new Label();
        fx(() -> {
            RXValidator validator = new RXValidator();
            form.install(validator, service);
            form.usernameCheck.asyncDelay(Duration.ZERO);
            form.username.set("abc");
            feedback = new RXValidationFeedback()
                    .pendingText(CHECKING)
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message));
            validator.validate();
        });
        waitFor("the first lookup is sent", () -> service.requests().size() == 1);
        service.request(0).answer(false);
        waitFor("the name is taken", () -> form.usernameCheck.getStatus() == RXValidationStatus.INVALID);

        fx(() -> {
            assertMarks(username, true, false, false, false);
            assertEquals(SignUpForm.USERNAME_TAKEN, message.getText());
            form.username.set("abd");
        });
        waitFor("the second lookup is sent", () -> service.requests().size() == 2);

        fx(() -> {
            assertEquals(RXValidationStatus.PENDING, form.usernameCheck.getStatus());
            assertMarks(username, true, false, true, false);
            assertEquals(CHECKING, message.getText());
        });
        service.request(1).answer(true);
        waitFor("the name is free", () -> form.usernameCheck.getStatus() == RXValidationStatus.VALID);

        fx(() -> {
            assertMarks(username, false, false, false, true);
            assertEquals("", message.getText());
        });
    }

    // ==================== Material fields ====================

    @Test
    void aMaterialFieldIsMarkedLikeAnyNode() {
        SignUpForm form = new SignUpForm();
        RXMaterialTextField username = new RXMaterialTextField();
        fx(() -> {
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback().show(form.usernameCheck, username);
            show(new VBox(username));
            validator.validate();
        });
        pulses();

        fx(() -> {
            assertMarks(username, true, false, false, false);
            assertEquals(SignUpForm.USERNAME_REQUIRED, username.getAccessibleHelp());
            form.username.set("abc");
        });
        pulses();

        fx(() -> assertMarks(username, false, false, false, true));
    }

    @Test
    void aBoundAccessibleHelpIsLeftAlone() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        SimpleStringProperty appHelp = new SimpleStringProperty("Help from the model");
        fx(() -> {
            username.accessibleHelpProperty().bind(appHelp);
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback().show(form.usernameCheck, username);
            show(new VBox(username));
            validator.validate();
        });
        pulses();

        fx(() -> {
            assertTrue(username.getPseudoClassStates().contains(INVALID));
            assertEquals("Help from the model", username.getAccessibleHelp());
            feedback.dispose();
            assertEquals("Help from the model", username.getAccessibleHelp());
        });
    }

    // ==================== Message labels ====================

    @Test
    void aLabelShowsItsOwnTextWhileItsNodeHasNoMessages() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        Label message = new Label(HELP);
        AtomicReference<RXValidator> validator = new AtomicReference<>();
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            validator.set(new RXValidator());
            form.install(validator.get());
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message));
        });
        pulses();

        fx(() -> {
            assertEquals(HELP, message.getText(), "an untouched form");
            assertMarks(message, false, false, false, false);

            validator.get().validate();
            assertEquals(SignUpForm.USERNAME_REQUIRED, message.getText());
            assertTrue(message.getPseudoClassStates().contains(INVALID));

            form.username.set("abc");
            assertEquals(HELP, message.getText(), "a value that passes");
            assertFalse(message.getPseudoClassStates().contains(INVALID));

            form.username.set("a");
            assertEquals(SignUpForm.USERNAME_LENGTH, message.getText());

            validator.get().reset();
            assertEquals(HELP, message.getText(), "after a reset");
            assertMarks(message, false, false, false, false);
        });
    }

    @Test
    void aLabelShownAgainKeepsItsOwnTextAndGetsItBackWhenDisposed() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        Label message = new Label(HELP);
        fx(() -> {
            username.textProperty().bindBidirectional(form.username);
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username, message);
            show(new VBox(username, message));
            validator.validate();
        });
        pulses();

        fx(() -> {
            assertEquals(SignUpForm.USERNAME_REQUIRED, message.getText());
            feedback.show(form.usernameCheck, username, message);
            assertEquals(SignUpForm.USERNAME_REQUIRED, message.getText(), "shown again while it shows a message");

            form.username.set("abc");
            assertEquals(HELP, message.getText(), "its own text, not the message it showed at the second call");

            form.username.set("a");
            assertEquals(SignUpForm.USERNAME_LENGTH, message.getText());
            feedback.dispose();
            assertEquals(HELP, message.getText());
            assertMarks(message, false, false, false, false);

            form.username.set("");
            assertEquals(HELP, message.getText(), "no longer written after dispose");
        });
    }

    @Test
    void aLabelShowsItsOwnTextUnmarkedWhileItsCheckWaitsOrCouldNotBeChecked() {
        SignUpForm form = new SignUpForm();
        FakeUsernameService service = new FakeUsernameService();
        TextField username = new TextField();
        Label message = new Label(HELP);
        fx(() -> {
            RXValidator validator = new RXValidator();
            form.install(validator);
            // Neither a pending text nor a description of a failure: the label has no message then.
            form.usernameCheck.asyncRule(service::isAvailable,
                    free -> free ? null : RXValidationMessage.error(SignUpForm.USERNAME_TAKEN));
            form.usernameCheck.asyncDelay(Duration.ZERO);
            form.username.set("abc");
            feedback = new RXValidationFeedback().show(form.usernameCheck, username, message);
            show(new VBox(username, message));
            validator.validate();
        });
        waitFor("the first lookup is sent", () -> service.requests().size() == 1);
        service.request(0).answer(false);
        waitFor("the name is taken", () -> form.usernameCheck.getStatus() == RXValidationStatus.INVALID);

        fx(() -> {
            assertEquals(SignUpForm.USERNAME_TAKEN, message.getText());
            assertTrue(message.getPseudoClassStates().contains(INVALID));
            form.username.set("abd");
        });
        waitFor("the second lookup is sent", () -> service.requests().size() == 2);

        fx(() -> {
            assertMarks(username, true, false, true, false);
            assertEquals(HELP, message.getText(), "waiting without a pending text");
            assertFalse(message.getPseudoClassStates().contains(INVALID));
        });
        service.request(1).fail(new IllegalStateException("offline"));
        waitFor("the lookup failed", () -> form.usernameCheck.getStatus() == RXValidationStatus.FAILED);

        fx(() -> {
            assertTrue(username.getPseudoClassStates().contains(INVALID));
            assertEquals(HELP, message.getText(), "failed without a description");
            assertFalse(message.getPseudoClassStates().contains(INVALID));
        });
    }

    // ==================== Disposal ====================

    @Test
    void disposeTakesBackWhatWasShownAndStopsObserving() {
        SignUpForm form = new SignUpForm();
        TextField username = new TextField();
        TextField password = new TextField();
        Label passwordMessage = new Label();
        fx(() -> {
            password.setAccessibleHelp("At least 8 characters");
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback()
                    .show(form.usernameCheck, username)
                    .show(form.passwordCheck, password, passwordMessage);
            show(new VBox(username, password, passwordMessage));
            validator.validate();
        });
        pulses();

        fx(() -> {
            assertMarks(username, true, false, false, false);
            assertEquals(SignUpForm.PASSWORD_REQUIRED, password.getAccessibleHelp());
            feedback.dispose();

            assertMarks(username, false, false, false, false);
            assertNull(username.getAccessibleHelp());
            assertMarks(password, false, false, false, false);
            assertFalse(passwordMessage.getPseudoClassStates().contains(INVALID));
            assertEquals("", passwordMessage.getText());
            assertEquals("At least 8 characters", password.getAccessibleHelp());

            form.password.set("x");
            assertMarks(password, false, false, false, false);
            assertEquals("", passwordMessage.getText());
        });
    }

    // ==================== Helpers ====================

    private static void assertMarks(Node node, boolean invalid, boolean warning, boolean validating, boolean valid) {
        String expected = "invalid=" + invalid + " warning=" + warning
                + " validating=" + validating + " valid=" + valid;
        String actual = "invalid=" + node.getPseudoClassStates().contains(INVALID)
                + " warning=" + node.getPseudoClassStates().contains(WARNING)
                + " validating=" + node.getPseudoClassStates().contains(VALIDATING)
                + " valid=" + node.getPseudoClassStates().contains(VALID);
        assertEquals(expected, actual);
    }

    private void show(Parent content) {
        Stage stage = new Stage();
        stage.setScene(new Scene(new RXOverlayPane(content), 320, 240));
        stages.add(stage);
        stage.show();
        stage.toFront();
        stage.requestFocus();
    }

    private static boolean ownsFocus(Node node) {
        return node.getScene() != null && node.getScene().getFocusOwner() == node;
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
