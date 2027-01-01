package io.github.leewyatt.rxcontrols;

import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodHighlight;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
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
import static io.github.leewyatt.rxcontrols.PulseTestSupport.startToolkit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Named.named;

/** Exercises paste, Escape and input method events with the number fields' real skins. */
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
        field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                false, false, false, false));
    }

    private static void compose(TextField field, String composed, String committed) {
        List<InputMethodTextRun> runs = composed.isEmpty() ? List.of()
                : List.of(new InputMethodTextRun(composed, InputMethodHighlight.UNSELECTED_RAW));
        field.fireEvent(new InputMethodEvent(InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                runs, committed, composed.length()));
    }
}
