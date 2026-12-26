package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.css.PseudoClass;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static io.github.leewyatt.rxcontrols.RXStepTest.fx;
import static io.github.leewyatt.rxcontrols.RXStepperSkinTest.clickThroughScene;
import static io.github.leewyatt.rxcontrols.RXStepperSkinTest.press;
import static io.github.leewyatt.rxcontrols.RXStepperSkinTest.pressMouse;
import static io.github.leewyatt.rxcontrols.RXStepperSkinTest.steps;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests for where the focus goes after an {@link RXStepper} navigation, in a
 * real window with real validators and feedback: a blocked step focuses its
 * first wrong field wherever the focus was, a move that goes through takes
 * the focus along only when it was in the stepper, and a header-only stepper
 * leaves the focus where the step's hook put it. Enter on the current
 * step's header is left to the default button. The focused header is
 * marked for the keyboard, not after a click.
 *
 * <p>Tagged {@code "ui"} so a headless run can exclude it
 * ({@code -DexcludedGroups=ui}).</p>
 */
@Tag("ui")
public class RXStepperFocusTest {

    private Stage stage;
    private final List<Form> forms = new ArrayList<>();

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @AfterEach
    public void cleanUp() throws InterruptedException {
        fx(() -> {
            for (Form form : forms) {
                form.dispose();
            }
            forms.clear();
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Blocked ====================

    @Test
    public void nextOnAWrongStepFocusesItsFirstWrongField() throws Exception {
        fx(() -> {
            Form account = form("");
            Form address = form("");
            RXStepper stepper = new RXStepper(account.step(), address.step());
            Button next = show(stepper);
            next.requestFocus();

            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(account.field, focusOwner());
        });
    }

    @Test
    public void removingTheCurrentStepAndClearingTheListKeepFocusInTheStepper() throws Exception {
        fx(() -> {
            Form first = form("Ada");
            Form second = form("Kyoto");
            RXStepper stepper = new RXStepper(first.step(), second.step());
            stepper.setAnimated(false);
            show(stepper);
            first.field.requestFocus();
            stepper.getSteps().remove(0);
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(stepper, focusOwner());
            second.field.requestFocus();
            assertSame(second.field, focusOwner());
            stepper.getSteps().clear();
            assertSame(stepper, focusOwner());
            assertEquals(-1, stepper.getCurrentIndex());
        });
    }

    @Test
    public void aPressOnALockedHeaderLeavesTheFocusAlone() throws Exception {
        fx(() -> {
            Form account = form("");
            RXStepper stepper = new RXStepper(account.step(), form("").step(), form("").step());
            Button next = show(stepper);
            next.requestFocus();

            clickThroughScene(stepper.getScene(), steps(stepper).get(1));
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(next, focusOwner());

            account.field.setText("Ada");
            clickThroughScene(stepper.getScene(), steps(stepper).get(1));
            assertEquals(1, stepper.getCurrentIndex(), "the same click goes there once the step passes");
        });
    }

    @Test
    public void aScreenReaderPressOnALockedHeaderLeavesTheFocusInTheField() throws Exception {
        fx(() -> {
            Form account = form("");
            RXStepper stepper = new RXStepper(account.step(), form("").step());
            show(stepper);
            account.field.requestFocus();
            assertSame(account.field, focusOwner());

            // macOS presses with FIRE; Windows selects a tab item with REQUEST_FOCUS.
            steps(stepper).get(1).executeAccessibleAction(AccessibleAction.FIRE);
            steps(stepper).get(1).executeAccessibleAction(AccessibleAction.REQUEST_FOCUS);
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(account.field, focusOwner(), "typing still reaches the field");
        });
    }

    @Test
    public void finishGoesBackToTheEarliestWrongStepAndFocusesIt() throws Exception {
        Form account = form("Ada");
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            Form address = form("Main Street");
            stepper[0] = new RXStepper(account.step(), address.step(), new RXStep("Confirm"));
            Button next = show(stepper[0]);
            stepper[0].next();
            stepper[0].next();
            assertEquals(2, stepper[0].getCurrentIndex());
            account.field.setText("");
            next.requestFocus();

            stepper[0].finish();
            assertEquals(0, stepper[0].getCurrentIndex());
            assertSame(account.field, focusOwner(), "focused while its content moves in");
        });
        PulseTestSupport.waitPulses(600);
        fx(() -> {
            assertSame(account.field, focusOwner());
            assertTrue(account.field.getParent().getParent().isVisible());
        });
    }

    @Test
    public void verticalFinishFocusesTheWrongFieldWhileItUnfolds() throws Exception {
        Form account = form("Ada");
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            stepper[0] = new RXStepper(account.step(), form("Main Street").step(), new RXStep("Confirm"));
            stepper[0].setOrientation(Orientation.VERTICAL);
            Button next = show(stepper[0]);
            stepper[0].next();
            stepper[0].next();
            account.field.setText("");
            next.requestFocus();

            stepper[0].finish();
            assertEquals(0, stepper[0].getCurrentIndex());
            assertSame(account.field, focusOwner());
        });
        PulseTestSupport.waitPulses(600);
        fx(() -> assertSame(account.field, focusOwner()));
    }

    @Test
    public void aHookThatLeavesTheContentPutsTheFocusOnTheStepper() throws Exception {
        fx(() -> {
            ManualStepValidation rejecting = new ManualStepValidation()
                    .answerAtOnce(RXValidationOutcome.REJECTED);
            RXStep first = new RXStep("First");
            first.setContent(new VBox(new TextField()));
            first.setValidation(rejecting);
            RXStepper stepper = new RXStepper(first, new RXStep("Second"), new RXStep("Third"));
            Button next = show(stepper);
            next.requestFocus();

            stepper.next();
            assertEquals(1, rejecting.focusCalls);
            assertSame(stepper, focusOwner());
            assertSame(steps(stepper).get(0), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

            // The roving focus was moved away; the blocked step takes it back.
            press(stepper, KeyCode.RIGHT);
            press(stepper, KeyCode.RIGHT);
            assertSame(steps(stepper).get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            press(stepper, KeyCode.ENTER);
            assertSame(steps(stepper).get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "Enter on a locked header does nothing");
            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(stepper, focusOwner());
            assertSame(steps(stepper).get(0), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void headerOnlyStepperLeavesTheFocusWhereTheHookPutIt() throws Exception {
        fx(() -> {
            Form account = form("");
            RXStep step = new RXStep("Account");
            step.setValidation(RXStep.Validation.of(account.validator, account.feedback));
            RXStepper stepper = new RXStepper(step, new RXStep("Address"));
            stage = new Stage();
            Button next = new Button("Next");
            stage.setScene(new Scene(new VBox(stepper, account.field, next), 600.0, 400.0));
            stage.show();
            next.requestFocus();

            stepper.next();
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(account.field, focusOwner());
        });
    }

    // ==================== Went through ====================

    @Test
    public void aMoveTakesTheFocusAlongWhenItWasInTheStepper() throws Exception {
        fx(() -> {
            Form account = form("Ada");
            RXStepper stepper = new RXStepper(account.step(), form("").step());
            show(stepper);
            account.field.requestFocus();

            stepper.next();
            assertEquals(1, stepper.getCurrentIndex());
            assertSame(stepper, focusOwner(), "the leaving content keeps no focus");
            assertSame(steps(stepper).get(1), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void aMoveLeavesTheFocusOutsideTheStepper() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(form("Ada").step(), form("").step());
            Button next = show(stepper);
            next.requestFocus();

            stepper.next();
            assertEquals(1, stepper.getCurrentIndex());
            assertSame(next, focusOwner());
            stepper.previous();
            assertSame(next, focusOwner());
        });
    }

    @Test
    public void enterOnTheCurrentStepReachesTheDefaultButton() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(form("Ada").step(), form("Ada").step(), form("Ada").step());
            Button next = show(stepper);
            next.setDefaultButton(true);
            int[] fired = {0};
            next.setOnAction(event -> {
                fired[0]++;
                stepper.next();
            });
            stepper.requestFocus();

            press(stepper, KeyCode.ENTER);
            assertEquals(1, fired[0], "the stepper leaves a key it does nothing with");
            assertEquals(1, stepper.getCurrentIndex());
            assertSame(stepper, focusOwner());
            press(stepper, KeyCode.ENTER);
            assertEquals(2, stepper.getCurrentIndex());

            press(stepper, KeyCode.LEFT);
            press(stepper, KeyCode.ENTER);
            assertEquals(1, stepper.getCurrentIndex(), "Enter on another step goes there");
            assertEquals(2, fired[0], "and is not passed on");
        });
    }

    // ==================== Focus mark ====================

    @Test
    public void theFocusedHeaderIsMarkedForTheKeyboardOnly() throws Exception {
        AtomicReference<RXStepper> shown = new AtomicReference<>();
        AtomicReference<Button> button = new AtomicReference<>();
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            Button next = show(stepper);
            stage.requestFocus();
            next.requestFocus();
            shown.set(stepper);
            button.set(next);
        });
        boolean[] windowFocused = {false};
        fx(() -> windowFocused[0] = button.get().isFocused());
        // Node.focused needs a focused window, which a test run cannot always get.
        assumeTrue(windowFocused[0], "the test window did not receive focus");

        fx(() -> {
            RXStepper stepper = shown.get();
            Button next = button.get();
            List<Node> headers = steps(stepper);

            pressMouse(headers.get(1));
            assertTrue(stepper.isFocused());
            assertFalse(focusShown(stepper), "a click gives the focus without the mark");

            press(stepper, KeyCode.RIGHT);
            assertTrue(focusShown(stepper), "a key brings the mark back");

            pressMouse(headers.get(2));
            assertEquals(2, stepper.getCurrentIndex());
            assertFalse(focusShown(stepper), "a click on another header takes it away again");

            press(stepper, KeyCode.LEFT);
            headers.get(0).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(0, stepper.getCurrentIndex());
            assertTrue(focusShown(stepper), "a screen reader's press is not a click");

            next.requestFocus();
            stepper.requestFocus();
            assertTrue(focusShown(stepper), "focus from code is marked");
        });
    }

    // ==================== Helpers ====================

    private static boolean focusShown(Node node) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass("focus-shown"));
    }

    /** Shows the stepper above an application's button row; returns its Next button. */
    private Button show(RXStepper stepper) {
        Button next = new Button("Next");
        stage = new Stage();
        stage.setScene(new Scene(new VBox(stepper, next), 600.0, 400.0));
        stage.show();
        return next;
    }

    private Node focusOwner() {
        return stage.getScene().getFocusOwner();
    }

    private Form form(String text) {
        Form form = new Form(text);
        forms.add(form);
        return form;
    }

    /** One required text field shown with its own validator and feedback. */
    private static final class Form {

        final TextField field = new TextField();
        final RXValidator validator = new RXValidator();
        final RXValidationFeedback feedback = new RXValidationFeedback().hintCardVisible(false);

        Form(String text) {
            field.setText(text);
            feedback.show(validator.check(field.textProperty())
                    .errorIf(value -> value == null || value.isEmpty(), "Required"), field);
        }

        RXStep step() {
            RXStep step = new RXStep("Form");
            step.setContent(new VBox(field));
            step.setValidation(RXStep.Validation.of(validator, feedback));
            return step;
        }

        void dispose() {
            feedback.dispose();
            validator.dispose();
        }
    }
}
