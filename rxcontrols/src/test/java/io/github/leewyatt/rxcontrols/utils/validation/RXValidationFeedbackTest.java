package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * {@link RXValidationFeedback} on a form shown in a real window with real
 * pulses: an untouched form shows nothing, a field shows its messages once the
 * focus leaves it, a submit moves the focus to the first field that holds the
 * form up, two checks on one field do not overwrite each other, material
 * fields get their error text, bound properties are left alone, and dispose
 * takes everything back.
 */
class RXValidationFeedbackTest {

    private static final long TIMEOUT_SECONDS = 10;
    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("rx-warning");
    private static final PseudoClass VALIDATING = PseudoClass.getPseudoClass("rx-validating");
    private static final PseudoClass VALID = PseudoClass.getPseudoClass("rx-valid");
    private static final String SHORT = "Short names are hard to find";
    private static final String CHECKING = "Checking...";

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
        assumeTrue(windowFocused(username), "the test window did not receive focus");
        waitFor("the user name field has the focus", username::isFocused);

        fx(() -> username.setText("a"));
        pulses();
        fx(() -> assertMarks(username, false, false, false, false));

        fx(password::requestFocus);
        waitFor("the password field has the focus", password::isFocused);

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
                    .rule(text -> !text.isEmpty(), SignUpForm.USERNAME_REQUIRED);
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

    // ==================== Asynchronous rules ====================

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
    void aMaterialFieldShowsItsFirstErrorItselfAndGetsItsTextBack() {
        SignUpForm form = new SignUpForm();
        RXMaterialTextField username = new RXMaterialTextField();
        fx(() -> {
            username.setErrorText("Set by the application");
            RXValidator validator = new RXValidator();
            form.install(validator);
            feedback = new RXValidationFeedback().show(form.usernameCheck, username);
            show(new VBox(username));
            validator.validate();
        });
        pulses();

        fx(() -> {
            assertTrue(username.isInvalid());
            assertEquals(SignUpForm.USERNAME_REQUIRED, username.getErrorText());
            form.username.set("abc");
        });
        pulses();

        fx(() -> {
            assertFalse(username.isInvalid());
            assertEquals("Set by the application", username.getErrorText());
            form.username.set("");
            feedback.displays(RXValidationFeedback.Display.HINT_CARD);
        });
        pulses();

        fx(() -> {
            assertTrue(username.isInvalid(), "the marks do not depend on the displays");
            assertEquals("Set by the application", username.getErrorText());
        });
    }

    @Test
    void boundPropertiesAreLeftAlone() {
        SignUpForm form = new SignUpForm();
        RXMaterialTextField username = new RXMaterialTextField();
        SimpleBooleanProperty appInvalid = new SimpleBooleanProperty(false);
        SimpleStringProperty appErrorText = new SimpleStringProperty("From the model");
        SimpleStringProperty appHelp = new SimpleStringProperty("Help from the model");
        fx(() -> {
            username.invalidProperty().bind(appInvalid);
            username.errorTextProperty().bind(appErrorText);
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
            assertFalse(username.isInvalid());
            assertEquals("From the model", username.getErrorText());
            assertEquals("Help from the model", username.getAccessibleHelp());
            feedback.dispose();
            assertFalse(username.isInvalid());
            assertEquals("From the model", username.getErrorText());
        });
    }

    // ==================== Disposal ====================

    @Test
    void disposeTakesBackWhatWasShownAndStopsObserving() {
        SignUpForm form = new SignUpForm();
        RXMaterialTextField username = new RXMaterialTextField();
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
            assertTrue(username.isInvalid());
            assertEquals(SignUpForm.PASSWORD_REQUIRED, password.getAccessibleHelp());
            feedback.dispose();

            assertMarks(username, false, false, false, false);
            assertFalse(username.isInvalid());
            assertEquals("", username.getErrorText());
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

    // A check is revealed when a node loses the focus, and a node is focused
    // only while the OS has given its window the focus: parallel test runs or
    // a locked screen can keep it from being granted.
    private static boolean windowFocused(Node node) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadline) {
            if (call(() -> node.getScene().getWindow().isFocused())) {
                return true;
            }
            sleep(10);
        }
        return false;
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
