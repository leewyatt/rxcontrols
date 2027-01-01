package io.github.leewyatt.rxcontrols;

import javafx.beans.property.Property;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodHighlight;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.show;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.startToolkit;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.Named.named;

/** Exercises paste, Escape, undo and input method events with the number fields' real skins. */
class NumberFieldInputTest {

    @BeforeAll
    static void start() throws InterruptedException {
        startToolkit();
    }

    private static Stream<Named<Supplier<TextField>>> fields() {
        return Stream.of(
                named("RXDecimalField", RXDecimalField::new),
                named("RXDoubleField", RXDoubleField::new),
                named("RXIntegerField", RXIntegerField::new),
                named("RXLongField", RXLongField::new),
                named("RXMaterialDecimalField", RXMaterialDecimalField::new),
                named("RXMaterialDoubleField", RXMaterialDoubleField::new),
                named("RXMaterialIntegerField", RXMaterialIntegerField::new),
                named("RXMaterialLongField", RXMaterialLongField::new));
    }

    @ParameterizedTest
    @MethodSource("fields")
    void pasteTrimsOnlyTheOutsideOfTheInsertedNumber(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            field.selectRange(2, 4);
            field.replaceSelection(" \t78\r\n");
            assertEquals("127856", field.getText());
            assertEquals(4, field.getCaretPosition());
            field.selectAll();
            field.replaceSelection(" \t\n");
            field.replaceSelection("7 8");
            assertEquals("127856", field.getText());
            field.commitValue();
            assertEquals("127856", field.getText());
            field.selectAll();
            field.replaceSelection("\u00a085\u00a0");
            assertEquals("85", field.getText());
            field.clear();
            assertEquals("", field.getText());
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void escapeRevertsAnEditThenReachesTheParent(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            AtomicInteger escapes = new AtomicInteger();
            field.getParent().addEventHandler(KeyEvent.KEY_PRESSED, e -> escapes.incrementAndGet());
            field.appendText("7");
            escape(field);
            assertEquals("123456", field.getText());
            assertEquals(0, escapes.get());
            escape(field);
            assertEquals(1, escapes.get());
            field.deleteText(0, field.getLength());
            escape(field);
            assertEquals("123456", field.getText());
            assertEquals(1, escapes.get());
            field.clear();
            escape(field);
            assertEquals(2, escapes.get());
            field.setText(null);
            escape(field);
            assertEquals(3, escapes.get());
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void handlersOfTheFieldCanKeepEscapeFromTheParent(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            AtomicInteger captures = new AtomicInteger();
            List<KeyEvent> bubbled = new ArrayList<>();
            field.getParent().addEventFilter(KeyEvent.KEY_PRESSED, e -> captures.incrementAndGet());
            field.getParent().addEventHandler(KeyEvent.KEY_PRESSED, bubbled::add);
            field.setOnKeyPressed(KeyEvent::consume);
            escape(field);
            field.setOnKeyPressed(null);
            EventHandler<KeyEvent> handler = KeyEvent::consume;
            field.addEventHandler(KeyEvent.KEY_PRESSED, handler);
            escape(field);
            assertEquals(List.of(), bubbled);

            field.removeEventHandler(KeyEvent.KEY_PRESSED, handler);
            escape(field);
            assertEquals(3, captures.get());
            assertEquals(1, bubbled.size());
            assertEquals(KeyEvent.KEY_PRESSED, bubbled.get(0).getEventType());
            assertEquals(field, bubbled.get(0).getTarget());
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void rejectedCompositionCannotDeleteDigits(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            for (String committed : List.of("", "你好")) {
                field.selectAll();
                compose(field, "n", "");
                compose(field, "nihao", "");
                compose(field, "", committed);
                assertEquals("123456", field.getText());
                field.positionCaret(2);
                compose(field, "a", "");
                compose(field, "", committed);
                field.commitValue();
                assertEquals("123456", field.getText());
            }
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void committedDigitsStayWhenTheNextCompositionIsRejected(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            field.selectAll();
            compose(field, "12", "");
            compose(field, "n", "12");
            assertEquals("12", field.getText());
            compose(field, "", "");
            assertEquals("12", field.getText());

            compose(field, "n", "3");
            compose(field, "", "4");
            field.commitValue();
            assertEquals("1234", field.getText());
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void numericCompositionStillReplacesTheSelection(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            field.selectRange(2, 4);
            compose(field, "8", "");
            assertEquals("12856", field.getText());
            compose(field, "82", "");
            compose(field, "", "82");
            field.commitValue();
            assertEquals("128256", field.getText());
        });
    }

    @Test
    void localizedSeparatorIsCheckedAgainstTheWholeEdit() throws Exception {
        runFx(() -> {
            RXDecimalField field = createField(RXDecimalField::new);
            DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.GERMANY);
            symbols.setGroupingSeparator('\u202f');
            field.setNumberFormat(new DecimalFormat("#,##0.00", symbols));
            field.selectAll();
            field.replaceSelection(" 1\u202f234,56\n");
            assertEquals("1\u202f234,56", field.getText());
            field.positionCaret(2);
            compose(field, ",", "");
            compose(field, "", "");
            field.commitValue();
            assertEquals(new BigDecimal("1234.56"), field.getValue());
        });
    }

    @Test
    void separatorAtTheEndOfACompositionIsTakenBackWithIt() throws Exception {
        runFx(() -> {
            for (NumberFormat format : List.of(NumberFormat.getNumberInstance(Locale.FRANCE),
                    NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT))) {
                RXDecimalField field = createField(RXDecimalField::new);
                field.setNumberFormat(format);
                field.setValue(new BigDecimal("123"));
                field.positionCaret(1);
                compose(field, "4\u202f", "");
                compose(field, "", "");
                field.commitValue();
                assertEquals(new BigDecimal("123"), field.getValue());
            }
        });
    }

    @Test
    void amountIsReplacedInFrontOfItsCurrency() throws Exception {
        runFx(() -> {
            RXDecimalField field = createField(RXDecimalField::new);
            field.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.FRANCE));
            field.setValue(new BigDecimal("123"));
            field.selectRange(0, field.getText().indexOf('\u20ac'));
            field.replaceSelection("55,00\u00a0");
            field.commitValue();
            assertEquals(new BigDecimal("55.00"), field.getValue());
        });
    }

    @Test
    void escapeRespectsTheFieldsOwnShortcutFilter() throws Exception {
        runFx(() -> {
            RXDecimalField field = createField(RXDecimalField::new);
            AtomicInteger escapes = new AtomicInteger();
            field.getParent().addEventHandler(KeyEvent.KEY_PRESSED, e -> escapes.incrementAndGet());
            field.addEventFilter(KeyEvent.KEY_PRESSED, KeyEvent::consume);
            escape(field);
            assertEquals(0, escapes.get());
        });
    }

    @Test
    void secondCopyOfTheLibraryCreatesFieldsToo() throws Exception {
        String packageName = RXDecimalField.class.getPackageName();
        URL library = RXDecimalField.class.getProtectionDomain().getCodeSource().getLocation();
        try (URLClassLoader loader = new URLClassLoader(new URL[]{library}, RXDecimalField.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!name.startsWith(packageName)) {
                    return super.loadClass(name, resolve);
                }
                Class<?> loaded = findLoadedClass(name);
                return loaded == null ? findClass(name) : loaded;
            }
        }) {
            Object field = onFx(() -> {
                createField(RXDecimalField::new);
                return loader.loadClass(RXDecimalField.class.getName()).getConstructor().newInstance();
            });
            assertNotSame(RXDecimalField.class, field.getClass());
        }
    }

    // ==================== Undo ====================

    @ParameterizedTest
    @MethodSource("fields")
    void undoAndRedoWorkWhileTyping(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            type(field, "9");
            field.undo();
            assertEquals("123456", field.getText());
            field.redo();
            assertEquals("9", field.getText());
            press(field, KeyCode.ENTER);
            // The field never had the focus here, so no event takes it away.
            field.selectAll();
            pressDigits(field, "78");
            field.undo();
            assertEquals("9", field.getText());
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void undoAndRedoLeaveACommittedNumberAlone(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            type(field, "12");
            press(field, KeyCode.ENTER);
            assertUndoKeeps("12", field);

            type(field, "9");
            press(field, KeyCode.ESCAPE);
            assertUndoKeeps("12", field);
            field.deleteText(0, 2);
            press(field, KeyCode.ESCAPE);
            assertUndoKeeps("12", field);
            type(field, "-");
            press(field, KeyCode.ENTER);
            assertUndoKeeps("12", field);
            type(field, "-");
            field.commitValue();
            assertUndoKeeps("12", field);
            type(field, "+5");
            press(field, KeyCode.ENTER);
            assertUndoKeeps("5", field);

            type(field, "9");
            field.undo();
            press(field, KeyCode.ENTER);
            assertUndoKeeps("5", field);
            type(field, "9");
            field.undo();
            press(field, KeyCode.ESCAPE);
            assertUndoKeeps("5", field);
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void undoLeavesANumberFromOutsideAlone(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            TextField source = createField(factory);
            source.setText("77");
            type(field, "9");
            value(field).setValue(value(source).getValue());
            assertUndoKeeps("77", field);
            type(field, "9");
            value(field).setValue(null);
            assertUndoKeeps("", field);
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void textCanBeBoundInTheMiddleOfAnEdit(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            List<String> values = new ArrayList<>();
            value(field).addListener((obs, oldValue, newValue) -> values.add(field.getText()));
            type(field, "9");
            field.textProperty().bind(new SimpleStringProperty("77"));
            assertEquals(List.of("77"), values);
            assertUndoKeeps("77", field);
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void undoWorksWithAListenerThatCommitsEveryText(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            field.textProperty().addListener((obs, oldText, newText) -> field.commitValue());
            for (String typed : List.of("9", "87")) {
                type(field, typed);
                field.undo();
                assertEquals("123456", field.getText());
                assertEquals("123456", value(field).getValue().toString().replace(".0", ""));
            }
            press(field, KeyCode.ENTER);
            assertUndoKeeps("123456", field);
        });
    }

    @ParameterizedTest
    @MethodSource("fields")
    void parsingADraftKeepsItsUndoAndRedo(Supplier<TextField> factory) throws Exception {
        runFx(() -> {
            TextField field = createField(factory);
            StringConverter<?> converter = field.getTextFormatter().getValueConverter();
            type(field, "9");
            converter.fromString(field.getText());
            field.undo();
            assertEquals("123456", field.getText());
            converter.fromString(field.getText());
            field.redo();
            assertEquals("9", field.getText());
        });
    }

    @Test
    void undoEndsWhenTheFieldLosesTheFocus() throws Exception {
        List<TextField> fields = onFx(() -> fields().map(field -> field.getPayload().get()).toList());
        Button other = onFx(Button::new);
        Stage stage = onFx(() -> {
            VBox root = new VBox(other);
            root.getChildren().addAll(fields);
            return show(root);
        });
        try {
            waitPulses(300);
            runFx(() -> {
                for (TextField field : fields) {
                    field.setText("12");
                    field.requestFocus();
                    assumeTrue(field.isFocused(), "the test window did not receive focus");
                    for (String typed : List.of("-", "1234")) {
                        type(field, typed);
                        other.requestFocus();
                        assertUndoKeeps("-".equals(typed) ? "12" : "1234", field);
                        field.requestFocus();
                    }
                    // JavaFX records the last key only after the field has lost the focus.
                    field.textProperty().addListener((obs, oldText, newText) -> {
                        if (newText.isEmpty() || newText.length() == 4) {
                            other.requestFocus();
                        }
                    });
                    type(field, "+567");
                    assertTrue(other.isFocused());
                    field.requestFocus();
                    assertUndoKeeps("567", field);

                    // Undo brings the four digits back, which moves the focus again.
                    field.setText("1234");
                    field.requestFocus();
                    type(field, "9");
                    field.undo();
                    assertTrue(other.isFocused());
                    field.requestFocus();
                    assertUndoKeeps("1234", field);
                }
            });
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void undoEndsWhenAnEditElsewhereBringsTheFocusBack() throws Exception {
        List<TextField> fields = onFx(() -> fields().map(field -> field.getPayload().get()).toList());
        TextField next = onFx(RXIntegerField::new);
        Stage stage = onFx(() -> {
            VBox root = new VBox(next);
            root.getChildren().addAll(fields);
            return show(root);
        });
        try {
            waitPulses(300);
            runFx(() -> {
                for (TextField field : fields) {
                    field.setText("12");
                    field.requestFocus();
                    assumeTrue(field.isFocused(), "the test window did not receive focus");
                    field.textProperty().addListener((obs, oldText, newText) -> {
                        if (field.isFocused() && newText.length() == 2) {
                            next.requestFocus();
                        }
                    });
                    ChangeListener<String> back = (obs, oldText, newText) -> {
                        if (next.isFocused() && newText.isEmpty()) {
                            field.requestFocus();
                        }
                    };
                    next.textProperty().addListener(back);
                    for (Runnable empty : List.<Runnable>of(next::deletePreviousChar, next::undo)) {
                        field.selectAll();
                        pressDigits(field, "09");
                        assertTrue(next.isFocused());
                        pressDigits(next, "7");
                        empty.run();
                        assertTrue(field.isFocused());
                        assertUndoKeeps("9", field);
                    }
                    next.textProperty().removeListener(back);
                }
            });
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void undoWorksInAFieldThatTakesTheFocusBack() throws Exception {
        RXIntegerField field = onFx(() -> new RXIntegerField(99));
        Button other = onFx(Button::new);
        Stage stage = onFx(() -> show(new VBox(field, other)));
        try {
            waitPulses(300);
            runFx(() -> {
                field.requestFocus();
                assumeTrue(field.isFocused(), "the test window did not receive focus");
                field.textProperty().addListener((obs, oldText, newText) -> {
                    if (newText.length() == 2) {
                        other.requestFocus();
                    }
                });
                field.focusedProperty().addListener((obs, wasFocused, focused) -> {
                    if (!focused && field.getValue() > 59) {
                        field.requestFocus();
                    }
                });
                field.selectRange(1, 2);
                pressDigits(field, "8");
                assertTrue(field.isFocused());
                field.undo();
                assertEquals("99", field.getText());
                field.selectAll();
                pressDigits(field, "58");
                assertTrue(other.isFocused());
                assertEquals(58, field.getValue());
            });
        } finally {
            runFx(stage::close);
        }
    }

    @Test
    void undoLeavesAFormattedNumberAlone() throws Exception {
        runFx(() -> {
            RXDecimalField plain = createField(RXDecimalField::new);
            plain.setNumberFormat(NumberFormat.getInstance(Locale.US));
            RXMaterialDecimalField material = createField(RXMaterialDecimalField::new);
            material.setNumberFormat(NumberFormat.getInstance(Locale.US));
            for (TextField field : List.of(plain, material)) {
                type(field, "1234");
                press(field, KeyCode.ENTER);
                assertUndoKeeps("1,234", field);
            }

            type(plain, "9");
            plain.setNumberFormat(new DecimalFormat("0.00E0", DecimalFormatSymbols.getInstance(Locale.US)));
            assertUndoKeeps("1.23E3", plain);
            plain.selectAll();
            plain.replaceSelection("");
            press(plain, KeyCode.ESCAPE);
            assertUndoKeeps("1.23E3", plain);
            assertEquals(new BigDecimal("1234"), plain.getValue());
        });
    }

    @Test
    void endOfAnEditKeepsHiddenDecimalsAndTheSelection() throws Exception {
        runFx(() -> {
            RXDecimalField decimal = createField(RXDecimalField::new);
            decimal.setNumberFormat(new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.US)));
            List<BigDecimal> values = new ArrayList<>();
            decimal.valueProperty().addListener((obs, oldValue, newValue) -> values.add(newValue));
            type(decimal, "9");
            decimal.setValue(new BigDecimal("12.345"));
            assertEquals(decimal.getValue(), decimal.getTextFormatter().getValue());
            for (KeyCode end : List.of(KeyCode.ENTER, KeyCode.ESCAPE)) {
                type(decimal, "-");
                press(decimal, end);
                press(decimal, KeyCode.ENTER);
            }
            assertEquals(List.of(new BigDecimal("12.345")), values);

            RXIntegerField integer = createField(RXIntegerField::new);
            integer.setText("12");
            type(integer, "12");
            integer.selectRange(2, 1);
            press(integer, KeyCode.ENTER);
            assertEquals(2, integer.getAnchor());
            assertEquals(1, integer.getCaretPosition());
            assertUndoKeeps("12", integer);
        });
    }

    @Test
    void newLimitLeavesAnEditAndItsUndoAlone() throws Exception {
        runFx(() -> {
            RXIntegerField field = createField(RXIntegerField::new);
            type(field, "57");
            field.setMin(0);
            assertEquals("57", field.getText());
            field.undo();
            assertEquals("123456", field.getText());
            type(field, "57");
            field.setMax(100);
            assertUndoKeeps("100", field);
        });
    }

    // ==================== Helpers ====================

    // One key after the other, in place of the whole text.
    private static void type(TextField field, String text) {
        field.selectAll();
        for (String key : text.split("")) {
            field.replaceSelection(key);
        }
    }

    private static void pressDigits(TextField field, String digits) {
        for (String digit : digits.split("")) {
            field.fireEvent(new KeyEvent(KeyEvent.KEY_TYPED, digit, "", KeyCode.UNDEFINED,
                    false, false, false, false));
        }
    }

    private static void assertUndoKeeps(String text, TextField field) {
        assertEquals(text, field.getText());
        field.undo();
        assertEquals(text, field.getText(), "after undo");
        field.redo();
        assertEquals(text, field.getText(), "after redo");
    }

    @SuppressWarnings("unchecked")
    private static Property<Object> value(TextField field) {
        try {
            return (Property<Object>) field.getClass().getMethod("valueProperty").invoke(field);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static <T extends TextField> T createField(Supplier<T> factory) {
        T field = factory.get();
        field.setText("123456");
        VBox root = new VBox(field);
        new Scene(root);
        root.applyCss();
        assertNotNull(field.getSkin());
        return field;
    }

    private static void escape(TextField field) {
        press(field, KeyCode.ESCAPE);
    }

    private static void press(TextField field, KeyCode code) {
        field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void compose(TextField field, String composed, String committed) {
        List<InputMethodTextRun> runs = composed.isEmpty() ? List.of()
                : List.of(new InputMethodTextRun(composed, InputMethodHighlight.UNSELECTED_RAW));
        field.fireEvent(new InputMethodEvent(InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                runs, committed, composed.length()));
    }
}
