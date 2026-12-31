package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXNumberSpinner.ButtonLayout;
import io.github.leewyatt.rxcontrols.skins.RXNumberSpinnerSkin;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.show;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.startToolkit;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests the value, the steps, the editing and the button layouts of
 * {@link RXNumberSpinner}.
 */
public class RXNumberSpinnerTest {

    @BeforeAll
    static void start() throws InterruptedException {
        startToolkit();
    }

    // ==================== Value and limits ====================

    @Test
    void keepsTheValueWithinTheLimits() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = new RXNumberSpinner(1, 10, 20);
            assertValue(10, spinner);
            spinner.setMax(8);
            assertValue(8, spinner);
            spinner.setValue(-3);
            assertValue(1, spinner);

            spinner.setMin(12);
            assertEquals(12, spinner.getMax(), "the minimum pushes the maximum");
            assertValue(12, spinner);
            spinner.setMax(5);
            assertEquals(5, spinner.getMin(), "the maximum pushes the minimum");
            assertValue(5, spinner);

            spinner.setMin(null);
            spinner.setMax(null);
            spinner.setValue(1_000_000);
            assertEquals(1_000_000, spinner.getValue(), "a number within the limits is kept as it is");
        });
    }

    @Test
    void aBoundValueIsLeftAlone() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(1, 10, 5));
            spinner.valueProperty().bind(new SimpleObjectProperty<>(20));
            spinner.increment();
            spinner.setValue(3);
            type(spinner, "7");
            press(editor(spinner), KeyCode.ENTER);
            assertValue(20, spinner);
            assertEquals("20", editor(spinner).getText());
        });
    }

    @Test
    void followsAnIntegerPropertyBothWays() throws Exception {
        runFx(() -> {
            IntegerProperty guests = new SimpleIntegerProperty(2);
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(1, 10, 5));
            spinner.valueProperty().bindBidirectional(guests);
            assertValue(2, spinner);
            spinner.increment();
            assertEquals(3, guests.get());
            guests.set(7);
            assertValue(7, spinner);
        });
    }

    @Test
    void stepsFromTheValueAndStopsAtTheLimits() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = new RXNumberSpinner(2, 14, 6);
            spinner.setStep(5);
            List<Number> values = values(spinner);
            spinner.increment();
            spinner.increment();
            spinner.increment();
            spinner.decrement();
            spinner.decrement(5);
            assertEquals(List.of("11", "14", "9", "2"), texts(values));

            spinner.setValue(null);
            spinner.increment();
            assertValue(5, spinner);
        });
    }

    // ==================== Editing ====================

    @Test
    void aTypedNumberBecomesTheValueOnce() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            List<Number> values = values(spinner);
            type(spinner, "12");
            assertEditing(spinner, true);
            assertValue(5, spinner);
            press(editor(spinner), KeyCode.ENTER);
            assertEditing(spinner, false);
            assertEquals(List.of("12"), texts(values));

            type(spinner, "500");
            press(editor(spinner), KeyCode.ENTER);
            assertEquals(List.of("12", "100"), texts(values), "the nearer limit");
            assertEquals("100", editor(spinner).getText());
            assertEquals("100", flow(spinner).getText());
        });
    }

    @Test
    void typingReplacesTheNumber() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            for (String digit : List.of("7", "8")) {
                press(editor(spinner), KeyCode.getKeyCode(digit));
                editor(spinner).replaceSelection(digit);
                press(editor(spinner), KeyCode.ENTER);
                assertEquals(digit, editor(spinner).getText());
            }
            assertValue(8, spinner);
        });
    }

    @Test
    void leavingTheFieldCommitsTheTypedNumber() throws Exception {
        RXNumberSpinner spinner = onFx(() -> new RXNumberSpinner(0, 100, 5));
        Button next = onFx(Button::new);
        Stage stage = onFx(() -> {
            Stage window = show(new VBox(spinner, next));
            editor(spinner).requestFocus();
            return window;
        });
        try {
            waitPulses(300);
            assumeTrue(onFx(() -> editor(spinner).isFocused()), "the test window did not receive focus");
            runFx(() -> {
                List<Number> values = values(spinner);
                type(spinner, "12");
                next.requestFocus();
                assertEquals(List.of("12"), texts(values));
                assertEditing(spinner, false);
            });
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void aStepCountsFromTheTypedNumber() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            List<Number> values = values(spinner);
            type(spinner, "12");
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            mouse(increment(spinner), MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY);
            assertEquals(List.of("13"), texts(values));
            assertEditing(spinner, false);

            type(spinner, "40");
            press(editor(spinner), KeyCode.DOWN);
            assertEquals(List.of("13", "39"), texts(values));
        });
    }

    @Test
    void escapeRestoresTheNumberAndIsOtherwiseLeftAlone() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            type(spinner, "12");
            assertTrue(press(editor(spinner), KeyCode.ESCAPE), "used to restore the number");
            assertEditing(spinner, false);
            assertEquals("5", editor(spinner).getText());
            assertValue(5, spinner);
        });
    }

    @Test
    void textThatIsNoNumberRestoresTheNumber() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(-10, 100, 5));
            List<Number> values = values(spinner);
            for (String text : List.of("", "-")) {
                type(spinner, text);
                press(editor(spinner), KeyCode.ENTER);
                assertEquals("5", editor(spinner).getText());
                assertEditing(spinner, false);
            }
            type(spinner, "abc");
            assertEquals("5", editor(spinner).getText(), "letters cannot be typed");
            assertEquals(List.of(), values);
        });
    }

    @Test
    void unchangedTextKeepsTheDecimalsItDoesNotShow() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(null, null, 1.2345));
            spinner.setNumberFormat(new DecimalFormat("0.00"));
            mouse(editor(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            assertEditing(spinner, true);
            press(editor(spinner), KeyCode.ENTER);
            assertEditing(spinner, false);
            assertEquals(1.2345, spinner.getValue());
        });
    }

    @Test
    void aNewValueReplacesWhatIsBeingTyped() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            type(spinner, "12");
            spinner.setValue(30);
            assertEquals("30", editor(spinner).getText());
            press(editor(spinner), KeyCode.ENTER);
            assertValue(30, spinner);
        });
    }

    @Test
    void turningEditingOffDropsWhatIsBeingTyped() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            type(spinner, "12");
            spinner.setEditable(false);
            assertEditing(spinner, false);
            assertEquals("5", editor(spinner).getText());
            mouse(editor(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            assertEditing(spinner, false);

            spinner.setEditable(true);
            type(spinner, "12");
            spinner.setDisable(true);
            assertEditing(spinner, false);
            assertEquals("5", editor(spinner).getText());
            assertValue(5, spinner);
        });
    }

    @Test
    void editsInTheFormatItShows() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 5000, 1234.5));
            spinner.setNumberFormat(new DecimalFormat("$#,##0.00"));
            assertEquals("$1,234.50", editor(spinner).getText());
            assertEquals("$1,234.50", flow(spinner).getText());
            type(spinner, "$2,000.25");
            press(editor(spinner), KeyCode.ENTER);
            assertValue(2000.25, spinner);
        });
    }

    // ==================== Keyboard ====================

    @Test
    void theKeysStepInEveryLayout() throws Exception {
        runFx(() -> {
            for (ButtonLayout layout : ButtonLayout.values()) {
                RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 50));
                spinner.setButtonLayout(layout);
                List<Number> values = values(spinner);
                press(editor(spinner), KeyCode.UP);
                press(editor(spinner), KeyCode.DOWN);
                press(editor(spinner), KeyCode.PAGE_UP);
                press(editor(spinner), KeyCode.PAGE_DOWN);
                editor(spinner).fireEvent(key(KeyCode.UP, true));
                assertEquals(List.of("51", "50", "60", "50", "60"), texts(values), layout.name());
            }
        });
    }

    @Test
    void homeAndEndGoToTheLimitsUnlessTheyMoveTheCaret() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 50));
            press(editor(spinner), KeyCode.END);
            assertValue(50, spinner);
            assertEditing(spinner, true);

            spinner.setEditable(false);
            press(editor(spinner), KeyCode.END);
            assertValue(100, spinner);
            press(editor(spinner), KeyCode.HOME);
            assertValue(0, spinner);
        });
    }

    // ==================== Buttons ====================

    @Test
    void onlyAPlainPrimaryPressSteps() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.SECONDARY);
            assertValue(5, spinner);
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            assertValue(6, spinner);
            mouse(increment(spinner), MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY);
            mouse(decrement(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            assertValue(5, spinner);
        });
    }

    @Test
    void theButtonsAreOffAtTheLimits() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 10, 10));
            assertTrue(increment(spinner).isDisabled());
            assertFalse(decrement(spinner).isDisabled());
            type(spinner, "0");
            assertFalse(increment(spinner).isDisabled(), "counts from the typed number");
            assertTrue(decrement(spinner).isDisabled());
            press(editor(spinner), KeyCode.ESCAPE);
            assertTrue(increment(spinner).isDisabled());
            spinner.setMax(null);
            assertFalse(increment(spinner).isDisabled());
        });
    }

    @Test
    void holdingRepeatsUntilTheButtonIsReleased() throws Exception {
        assertHoldEnds("released", spinner -> mouse(increment(spinner), MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY));
    }

    @Test
    void holdingEndsWhenThePointerLeavesTheButton() throws Exception {
        assertHoldEnds("left", spinner -> mouse(increment(spinner), MouseEvent.MOUSE_EXITED, MouseButton.PRIMARY));
    }

    @Test
    void holdingEndsWhenTheSpinnerIsTakenAway() throws Exception {
        assertHoldEnds("disabled", spinner -> spinner.setDisable(true));
        assertHoldEnds("hidden", spinner -> spinner.setVisible(false));
        assertHoldEnds("removed", spinner -> ((StackPane) spinner.getParent()).getChildren().clear());
        assertHoldEnds("no skin", spinner -> spinner.setSkin(null));
    }

    private static void assertHoldEnds(String reason, Consumer<RXNumberSpinner> end)
            throws Exception {
        RXNumberSpinner spinner = onFx(() -> new RXNumberSpinner(null, null, 0));
        Stage stage = onFx(() -> {
            spinner.setInitialDelay(Duration.millis(40.0));
            spinner.setRepeatDelay(Duration.millis(30.0));
            Stage window = show(new StackPane(spinner));
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            assertValue(1, spinner);
            return window;
        });
        try {
            waitPulses(500);
            int held = onFx(() -> {
                end.accept(spinner);
                return spinner.getValue().intValue();
            });
            assertTrue(held > 3, reason + ": " + held);
            waitPulses(200);
            runFx(() -> assertValue(held, spinner));
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void aListenerThatTakesTheSpinnerAwayEndsTheHold() throws Exception {
        RXNumberSpinner spinner = onFx(() -> new RXNumberSpinner(null, null, 0));
        Stage stage = onFx(() -> {
            spinner.setInitialDelay(Duration.millis(20.0));
            StackPane root = new StackPane(spinner);
            Stage window = show(root);
            spinner.valueProperty().addListener(observable -> root.getChildren().clear());
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            return window;
        });
        try {
            waitPulses(300);
            runFx(() -> assertValue(1, spinner));
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void holdingStopsAtTheLimit() throws Exception {
        RXNumberSpinner spinner = onFx(() -> new RXNumberSpinner(0, 4, 0));
        Stage stage = onFx(() -> {
            spinner.setInitialDelay(Duration.millis(20.0));
            spinner.setRepeatDelay(Duration.millis(20.0));
            Stage window = show(new StackPane(spinner));
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            return window;
        });
        try {
            waitPulses(500);
            runFx(() -> {
                assertValue(4, spinner);
                // The held button is disabled now and never sees its release.
                spinner.setValue(0);
            });
            waitPulses(200);
            runFx(() -> assertValue(0, spinner));
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void aDelayOfZeroTurnsRepeatingOff() throws Exception {
        RXNumberSpinner spinner = onFx(() -> new RXNumberSpinner(null, null, 0));
        Stage stage = onFx(() -> {
            spinner.setInitialDelay(Duration.millis(20.0));
            spinner.setRepeatDelay(Duration.ZERO);
            Stage window = show(new StackPane(spinner));
            mouse(increment(spinner), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY);
            return window;
        });
        try {
            waitPulses(300);
            runFx(() -> assertValue(1, spinner));
        } finally {
            runFx(stage::close);
        }
    }

    // ==================== Layout ====================

    @Test
    void theButtonsAreWhereTheLayoutSays() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 50));
            for (ButtonLayout layout : ButtonLayout.values()) {
                spinner.setButtonLayout(layout);
                relayout(spinner);
                Bounds number = editor(spinner).getBoundsInParent();
                Bounds up = increment(spinner).getBoundsInParent();
                Bounds down = decrement(spinner).getBoundsInParent();
                boolean placed = switch (layout) {
                    case SPLIT_HORIZONTAL -> down.getMaxX() <= number.getMinX() && number.getMaxX() <= up.getMinX();
                    case SPLIT_VERTICAL -> up.getMaxY() <= number.getMinY() && number.getMaxY() <= down.getMinY();
                    case END_HORIZONTAL -> number.getMaxX() <= down.getMinX() && down.getMaxX() <= up.getMinX();
                    case END_VERTICAL -> number.getMaxX() <= up.getMinX() && up.getMaxY() <= down.getMinY();
                    case START_HORIZONTAL -> down.getMaxX() <= up.getMinX() && up.getMaxX() <= number.getMinX();
                    case START_VERTICAL -> up.getMaxX() <= number.getMinX() && up.getMaxY() <= down.getMinY();
                };
                assertTrue(placed, layout + ": number " + number + ", up " + up + ", down " + down);
            }
        });
    }

    @Test
    void theLayoutHasAPseudoClassAndACssProperty() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner());
            assertEquals(Set.of("split-horizontal"), layoutStates(spinner));
            spinner.setStyle("-rx-button-layout: end-vertical;");
            spinner.applyCss();
            assertEquals(ButtonLayout.END_VERTICAL, spinner.getButtonLayout());
            assertEquals(Set.of("end-vertical"), layoutStates(spinner));
            spinner.setStyle(null);
            spinner.setButtonLayout(null);
            assertEquals(Set.of("split-horizontal"), layoutStates(spinner));
        });
    }

    @Test
    void theWidthHasRoomForTheLimits() throws Exception {
        runFx(() -> {
            RXNumberSpinner small = laidOut(new RXNumberSpinner(0, 100, 9));
            double width = small.prefWidth(-1.0);
            small.setValue(100);
            assertEquals(width, small.prefWidth(-1.0));
            assertTrue(laidOut(new RXNumberSpinner(0, 100_000, 9)).prefWidth(-1.0) > width);
            RXNumberSpinner open = laidOut(new RXNumberSpinner(null, null, 9));
            open.setValue(1_000_000);
            assertTrue(open.prefWidth(-1.0) > width, "without limits it grows with the value");
        });
    }

    // ==================== FXML ====================

    @Test
    void fxmlTakesNumbersAsAttributes() throws Exception {
        runFx(() -> {
            String fxml = """
                    <?import io.github.leewyatt.rxcontrols.RXNumberSpinner?>
                    <RXNumberSpinner xmlns:fx="http://javafx.com/fxml" min="0" max="20" step="0.25"
                                     value="1.5" buttonLayout="END_VERTICAL"/>
                    """;
            RXNumberSpinner spinner;
            try {
                spinner = new FXMLLoader().load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            assertEquals(ButtonLayout.END_VERTICAL, spinner.getButtonLayout());
            spinner.increment();
            assertValue(1.75, spinner);
            spinner.setValue(30);
            assertValue(20, spinner);
        });
    }

    // ==================== Accessibility ====================

    @Test
    void tellsAssistiveTechnologyItsNumber() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            spinner.setAccessibleText("Guests");
            assertEquals("Guests 5", spinner.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals(5.0, spinner.queryAccessibleAttribute(AccessibleAttribute.VALUE));
            assertEquals(0.0, spinner.queryAccessibleAttribute(AccessibleAttribute.MIN_VALUE));
            assertEquals(100.0, spinner.queryAccessibleAttribute(AccessibleAttribute.MAX_VALUE));
            assertEquals("5", editor(spinner).queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals("Guests", editor(spinner).queryAccessibleAttribute(AccessibleAttribute.HELP));

            spinner.executeAccessibleAction(AccessibleAction.INCREMENT);
            assertValue(6, spinner);
            decrement(spinner).executeAccessibleAction(AccessibleAction.FIRE);
            assertValue(5, spinner);
            assertFalse(increment(spinner).getAccessibleText().isEmpty());
        });
    }

    // ==================== Skin ====================

    @Test
    void anotherSkinTakesOver() throws Exception {
        runFx(() -> {
            RXNumberSpinner spinner = laidOut(new RXNumberSpinner(0, 100, 5));
            type(spinner, "12");
            spinner.setSkin(new RXNumberSpinnerSkin(spinner) {
            });
            relayout(spinner);
            assertEquals(4, spinner.getChildrenUnmodifiable().size());
            assertEquals("5", editor(spinner).getText());
            press(editor(spinner), KeyCode.UP);
            assertValue(6, spinner);

            spinner.setSkin(null);
            assertEquals(0, spinner.getChildrenUnmodifiable().size());
            spinner.increment();
            assertValue(7, spinner);
        });
    }

    // ==================== Helpers ====================

    private static RXNumberSpinner laidOut(RXNumberSpinner spinner) {
        new Scene(new StackPane(spinner), 400.0, 300.0);
        relayout(spinner);
        return spinner;
    }

    private static void relayout(RXNumberSpinner spinner) {
        spinner.getParent().applyCss();
        spinner.getParent().layout();
    }

    private static TextField editor(RXNumberSpinner spinner) {
        return (TextField) spinner.lookup(".editor");
    }

    private static RXNumberFlow flow(RXNumberSpinner spinner) {
        return (RXNumberFlow) spinner.lookup(".rx-number-flow");
    }

    private static Node increment(RXNumberSpinner spinner) {
        return spinner.lookup(".increment-button");
    }

    private static Node decrement(RXNumberSpinner spinner) {
        return spinner.lookup(".decrement-button");
    }

    // setText() would commit at once, unlike typing.
    private static void type(RXNumberSpinner spinner, String text) {
        TextField editor = editor(spinner);
        editor.selectAll();
        editor.replaceSelection(text);
    }

    private static boolean press(Node node, KeyCode code) {
        KeyEvent event = key(code, false);
        boolean[] handled = {true};
        node.getScene().getRoot().addEventHandler(KeyEvent.KEY_PRESSED, reached -> handled[0] = false);
        node.fireEvent(event);
        return handled[0];
    }

    private static KeyEvent key(KeyCode code, boolean shift) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, false, false, false);
    }

    private static void mouse(Node node, EventType<MouseEvent> type, MouseButton button) {
        boolean pressed = type == MouseEvent.MOUSE_PRESSED;
        Event.fireEvent(node, new MouseEvent(type, 1.0, 1.0, 0.0, 0.0, button, 1,
                false, false, false, false, pressed && button == MouseButton.PRIMARY, false,
                pressed && button == MouseButton.SECONDARY, false, false, true, null));
    }

    private static List<Number> values(RXNumberSpinner spinner) {
        List<Number> values = new ArrayList<>();
        spinner.valueProperty().addListener((observable, before, now) -> values.add(now));
        return values;
    }

    private static List<String> texts(List<Number> values) {
        return values.stream().map(Object::toString).toList();
    }

    private static Set<String> layoutStates(RXNumberSpinner spinner) {
        Set<String> names = new TreeSet<>();
        for (PseudoClass state : spinner.getPseudoClassStates()) {
            if (state.getPseudoClassName().endsWith("-horizontal") || state.getPseudoClassName().endsWith("-vertical")) {
                names.add(state.getPseudoClassName());
            }
        }
        return names;
    }

    private static void assertEditing(RXNumberSpinner spinner, boolean editing) {
        assertEquals(editing, !flow(spinner).isVisible(), "editing");
        assertEquals(editing ? 1.0 : 0.0, editor(spinner).getOpacity(), "editor opacity");
    }

    private static void assertValue(double expected, RXNumberSpinner spinner) {
        assertEquals(0, new BigDecimal(spinner.getValue().toString()).compareTo(BigDecimal.valueOf(expected)),
                "value " + spinner.getValue() + ", expected " + expected);
    }
}
