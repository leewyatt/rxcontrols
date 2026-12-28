package io.github.leewyatt.rxcontrols.utils;

import io.github.leewyatt.rxcontrols.RXIntegerField;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.Snapshot;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.TrackedValue;
import javafx.application.Platform;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import javafx.util.converter.CurrencyStringConverter;
import javafx.util.converter.IntegerStringConverter;
import javafx.util.converter.NumberStringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXChangeTracker} on inputs that commit what is typed later: typing counts at
 * once, and a reset brings the value and the text back, no matter whether the input was
 * tracked before or after it was shown.
 */
public class RXChangeTrackerInputTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    @Test
    public void typingInASpinner() throws Exception {
        runOnFx(() -> {
            Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
            spinner.setEditable(true);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            show(spinner);
            assertFalse(changes.isDirty(), "shown");

            spinner.getEditor().setText("30");
            assertEquals(28, spinner.getValue());
            assertTrue(changes.isDirty(), "typed");
            spinner.getEditor().setText("28");
            assertFalse(changes.isDirty(), "typed back");
            spinner.getEditor().setText("30");
            changes.reset();
            assertEquals("28", spinner.getEditor().getText());
            assertFalse(changes.isDirty());

            spinner.getEditor().setText("30");
            spinner.commitValue();
            assertEquals(30, spinner.getValue());
            assertTrue(changes.isDirty(), "committed");
            changes.reset();
            assertEquals(28, spinner.getValue());
            assertEquals("28", spinner.getEditor().getText());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aSpinnerWithABoundValueKeepsIt() throws Exception {
        runOnFx(() -> {
            Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            spinner.getValueFactory().valueProperty().bind(new SimpleObjectProperty<>(30));
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals(30, spinner.getValue());
        });
    }

    @Test
    public void typingInADatePicker() throws Exception {
        runOnFx(() -> {
            DatePicker picker = new DatePicker(LocalDate.of(2026, 1, 1));
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<LocalDate> tracked = changes.track(picker);
            assertFalse(changes.isDirty(), "tracked");
            // The skin writes the text of the date only now.
            show(picker);
            assertFalse(changes.isDirty(), "shown");
            StringProperty text = picker.getEditor().textProperty();
            String before = text.get();
            assertFalse(before.isEmpty());

            text.set("2");
            assertTrue(changes.isDirty());
            assertTrue(tracked.isDirty());
            changes.reset();
            assertEquals(before, text.get());

            text.set("");
            assertTrue(changes.isDirty(), "cleared, but the date is still there");
            changes.reset();
            assertEquals(before, text.get());

            picker.setValue(LocalDate.of(2026, 2, 2));
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals(LocalDate.of(2026, 1, 1), picker.getValue());
            assertEquals(before, text.get());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aDatePickerThatIsLockedBeforeTheResetGetsItsTextBack() throws Exception {
        runOnFx(() -> {
            DatePicker picker = new DatePicker(LocalDate.of(2026, 1, 1));
            show(picker);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(picker);
            String before = picker.getEditor().getText();
            picker.getEditor().setText("2");
            picker.setEditable(false);
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals(before, picker.getEditor().getText());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aSpinnerThatIsLockedBeforeTheResetGetsItsTextBack() throws Exception {
        runOnFx(() -> {
            Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
            spinner.setEditable(true);
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            BooleanBinding clean = changes.dirtyProperty().not();
            spinner.getEditor().setText("30");
            assertFalse(clean.get(), "typed");
            spinner.setEditable(false);
            assertTrue(clean.get(), "a locked spinner does not take the text over");
            spinner.setEditable(true);
            assertFalse(clean.get(), "unlocked");

            spinner.setEditable(false);
            changes.reset();
            assertEquals("28", spinner.getEditor().getText());
            spinner.setEditable(true);
            assertTrue(clean.get());
        });
    }

    @Test
    public void aHalfTypedNumberStaysWhenTheSaveIsAnswered() throws Exception {
        runOnFx(() -> {
            for (double stored : new double[] {10.0, 12.0}) {
                FocusedSpinner spinner = new FocusedSpinner(10.0);
                show(spinner);
                RXChangeTracker changes = new RXChangeTracker();
                TrackedValue<Double> tracked = changes.track(spinner);
                Snapshot sent = changes.snapshot();
                spinner.focus(true);
                spinner.getEditor().setText("10.");
                assertTrue(changes.isDirty(), "it reads as 10, but more may follow");

                assertTrue(changes.accept(sent));
                tracked.adopt(stored);
                assertEquals("10.", spinner.getEditor().getText());
                spinner.getEditor().appendText("5");
                spinner.focus(false);
                assertEquals(10.5, spinner.getValue());
                assertTrue(changes.isDirty());
            }
        });
    }

    @Test
    public void anAnswerWithTheSameValueLeavesTheTextAlone() throws Exception {
        runOnFx(() -> {
            FocusedSpinner spinner = new FocusedSpinner(10.0);
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<Double> tracked = changes.track(spinner);
            spinner.getEditor().setText("10.");
            tracked.adopt(10.0);
            assertEquals("10.", spinner.getEditor().getText(), "the window was left while typing");
            tracked.adopt(12.0);
            assertEquals("12", spinner.getEditor().getText());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void theSameNumberInOtherWordsIsNoEditOnceItIsTakenOver() throws Exception {
        runOnFx(() -> {
            FocusedSpinner spinner = new FocusedSpinner(12.5);
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            BooleanBinding clean = changes.dirtyProperty().not();
            spinner.focus(true);
            spinner.getEditor().setText("12.50");
            assertFalse(clean.get(), "typing");
            spinner.focus(false);
            assertEquals(12.5, spinner.getValue());
            assertTrue(clean.get(), "taken over");
            spinner.focus(true);
            assertTrue(clean.get(), "back without typing");
            type(spinner.getEditor(), "12.500");
            assertFalse(clean.get(), "typing again");
            pressEnter(spinner);
            assertEquals("12.500", spinner.getEditor().getText());
            assertTrue(clean.get(), "taken over on Enter");
            spinner.getEditor().appendText("1");
            assertFalse(clean.get(), "typing after Enter");
        });
    }

    @Test
    public void aTakenOverTextFollowsTheAnswerToTheSave() throws Exception {
        runOnFx(() -> {
            for (boolean enter : new boolean[] {false, true}) {
                FocusedSpinner spinner = new FocusedSpinner(12.5);
                show(spinner);
                RXChangeTracker changes = new RXChangeTracker();
                TrackedValue<Double> tracked = changes.track(spinner);
                spinner.focus(true);
                type(spinner.getEditor(), "12.50");
                if (enter) {
                    pressEnter(spinner);
                } else {
                    spinner.focus(false);
                }
                Snapshot sent = changes.snapshot();
                spinner.focus(true);
                assertTrue(changes.accept(sent));
                tracked.adopt(13.0);
                assertEquals(13.0, spinner.getValue());
                assertEquals("13", spinner.getEditor().getText());
                assertFalse(changes.isDirty());
            }
        });
    }

    @Test
    public void typingInATakenOverTextKeepsItFromTheAnswer() throws Exception {
        runOnFx(() -> {
            FocusedSpinner spinner = new FocusedSpinner(10.0);
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<Double> tracked = changes.track(spinner);
            spinner.focus(true);
            type(spinner.getEditor(), "10.");
            spinner.focus(false);
            assertFalse(changes.isDirty());

            spinner.focus(true);
            spinner.getEditor().deletePreviousChar();
            spinner.getEditor().appendText(".");
            assertTrue(changes.isDirty(), "the same text, but a 5 may follow");
            tracked.adopt(12.0);
            assertEquals("10.", spinner.getEditor().getText());

            type(spinner.getEditor(), "12.0");
            tracked.adopt(13.0);
            assertEquals("12.0", spinner.getEditor().getText());
        });
    }

    @Test
    public void aHalfTypedNumberCountsWhenItIsTrackedLater() throws Exception {
        runOnFx(() -> {
            FocusedSpinner spinner = new FocusedSpinner(10.0);
            show(spinner);
            spinner.focus(true);
            type(spinner.getEditor(), "10.");
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            assertTrue(changes.isDirty());
            spinner.focus(false);
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aSpinnerDoesNotHoldATrackerThatIsDisposed() throws Exception {
        AtomicReference<FocusedSpinner> spinner = new AtomicReference<>();
        AtomicReference<WeakReference<RXChangeTracker>> tracker = new AtomicReference<>();
        runOnFx(() -> {
            spinner.set(new FocusedSpinner(12.5));
            show(spinner.get());
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner.get());
            spinner.get().focus(true);
            type(spinner.get().getEditor(), "12.50");
            changes.dispose();
            tracker.set(new WeakReference<>(changes));
        });
        for (int i = 0; i < 50 && tracker.get().get() != null; i++) {
            System.gc();
            Thread.sleep(10L);
        }
        assertNull(tracker.get().get());
        runOnFx(() -> {
            type(spinner.get().getEditor(), "13");
            pressEnter(spinner.get());
            assertEquals(13.0, spinner.get().getValue());
        });
    }

    @Test
    public void aSpinnerThatOnlyOffersChoicesIsNotEditedByItsConverter() throws Exception {
        runOnFx(() -> {
            Spinner<Number> spinner = new Spinner<>(FXCollections.<Number>observableArrayList(1.5, 2.5));
            // JavaFX 17 goes on showing 1.5, which reads as 15 in German.
            spinner.getValueFactory().setConverter(new NumberStringConverter(Locale.GERMANY));
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            assertFalse(changes.isDirty());
            spinner.increment();
            assertTrue(changes.isDirty());
            spinner.decrement();
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aSpinnerThatGotItsConverterLateIsNotEdited() throws Exception {
        runOnFx(() -> {
            for (boolean editable : new boolean[] {false, true}) {
                Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
                spinner.setEditable(editable);
                spinner.getValueFactory().setConverter(new KilogramConverter());
                RXChangeTracker changes = new RXChangeTracker();
                changes.track(spinner);
                show(spinner);
                assertFalse(changes.isDirty(), "JavaFX 17 still shows 28 without the unit");
                spinner.increment();
                assertTrue(changes.isDirty());
                changes.reset();
                assertEquals("28 kg", spinner.getEditor().getText());
                assertFalse(changes.isDirty());
            }
        });
    }

    @Test
    public void aSpinnerWhoseConverterOnlyWritesIsNotEdited() throws Exception {
        runOnFx(() -> {
            Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
            spinner.getValueFactory().setConverter(new KilogramConverter() {
                @Override
                public Integer fromString(String text) {
                    throw new UnsupportedOperationException();
                }
            });
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner);
            show(spinner);
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aDraftInAnInputThatIsTrackedLaterIsReported() throws Exception {
        runOnFx(() -> {
            Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
            spinner.setEditable(true);
            show(spinner);
            spinner.getEditor().setText("30");
            RXChangeTracker changes = new RXChangeTracker();
            BooleanBinding clean = changes.dirtyProperty().not();
            assertTrue(clean.get());

            TrackedValue<Integer> value = changes.track(spinner);
            BooleanBinding valueClean = value.dirtyProperty().not();
            assertFalse(valueClean.get());
            assertFalse(clean.get(), "tracked");
            changes.reset();
            assertTrue(valueClean.get());
            assertTrue(clean.get(), "reset");
        });
    }

    @Test
    public void typingInAComboBox() throws Exception {
        runOnFx(() -> {
            ComboBox<String> comboBox = new ComboBox<>(FXCollections.observableArrayList("A", "B"));
            comboBox.setEditable(true);
            comboBox.setValue("A");
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(comboBox);
            assertFalse(changes.isDirty(), "tracked");
            show(comboBox);
            assertFalse(changes.isDirty(), "shown");

            comboBox.getEditor().setText("C");
            assertTrue(changes.isDirty(), "typed");
            changes.reset();
            assertEquals("A", comboBox.getEditor().getText());
            assertEquals("A", comboBox.getValue());
            assertFalse(changes.isDirty());

            comboBox.getEditor().setText("C");
            comboBox.commitValue();
            assertEquals("C", comboBox.getValue());
            changes.reset();
            assertEquals("A", comboBox.getEditor().getText());
            assertEquals("A", comboBox.getValue());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aComboBoxThatIsNotEditableHasNoText() throws Exception {
        runOnFx(() -> {
            ComboBox<String> comboBox = new ComboBox<>(FXCollections.observableArrayList("A", "B"));
            RXChangeTracker changes = new RXChangeTracker();
            comboBox.setValue("A");
            changes.track(comboBox);
            show(comboBox);
            assertFalse(changes.isDirty());
            comboBox.setValue("B");
            assertTrue(changes.isDirty());
            comboBox.setValue("A");
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aDraftInAComboBoxThatIsLockedIsNoEditUntilItShowsAgain() throws Exception {
        runOnFx(() -> {
            ComboBox<String> comboBox = new ComboBox<>(FXCollections.observableArrayList("A", "B"));
            comboBox.setEditable(true);
            comboBox.setValue("A");
            show(comboBox);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(comboBox);
            BooleanBinding clean = changes.dirtyProperty().not();
            comboBox.getEditor().setText("C");
            assertFalse(clean.get(), "typed");
            comboBox.setEditable(false);
            assertTrue(clean.get(), "locked, it shows its value");
            comboBox.setEditable(true);
            assertEquals("C", comboBox.getEditor().getText());
            assertFalse(clean.get(), "unlocked");

            comboBox.setEditable(false);
            changes.reset();
            comboBox.setEditable(true);
            assertEquals("A", comboBox.getEditor().getText(), "reset while it was locked");
            assertTrue(clean.get());
        });
    }

    @Test
    public void typingDuringASaveStaysAnEdit() throws Exception {
        runOnFx(() -> {
            Spinner<Integer> spinner = new Spinner<>(0, 99, 28);
            spinner.setEditable(true);
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<Integer> tracked = changes.track(spinner);
            spinner.getValueFactory().setValue(30);
            Snapshot sent = changes.snapshot();
            spinner.getEditor().setText("31");

            assertTrue(changes.accept(sent));
            assertTrue(changes.isDirty(), "typed since");
            tracked.adopt(29);
            assertEquals("31", spinner.getEditor().getText());
            changes.reset();
            assertEquals(29, spinner.getValue());
            assertEquals("29", spinner.getEditor().getText());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void typingInANumberField() throws Exception {
        runOnFx(() -> {
            RXIntegerField field = new RXIntegerField(28);
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<Integer> tracked = changes.track(field.valueProperty(), field);
            show(field);
            assertFalse(changes.isDirty(), "shown");

            type(field, "30");
            assertEquals(28, field.getValue());
            assertTrue(changes.isDirty(), "typed");
            changes.reset();
            assertEquals("28", field.getText());
            assertFalse(changes.isDirty());

            type(field, "30");
            field.commitValue();
            assertEquals(30, field.getValue());
            assertTrue(changes.isDirty(), "committed");
            changes.reset();
            assertEquals("28", field.getText());
            assertEquals(28, field.getValue());
            assertFalse(changes.isDirty());

            type(field, "");
            assertTrue(changes.isDirty(), "emptied");
            field.commitValue();
            changes.accept();
            assertNull(tracked.getBaseline());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void whatTheServerStoredReplacesTheNumberAndItsText() throws Exception {
        runOnFx(() -> {
            RXIntegerField field = new RXIntegerField(28);
            show(field);
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<Integer> tracked = changes.track(field.valueProperty(), field);
            type(field, "33");
            field.commitValue();
            Snapshot sent = changes.snapshot();
            assertTrue(changes.accept(sent));
            tracked.adopt(30);
            assertEquals("30", field.getText());
            assertEquals(30, field.getValue());
            assertFalse(changes.isDirty());

            type(field, "17");
            tracked.adopt(15);
            assertEquals("17", field.getText(), "still being typed");
            changes.reset();
            assertEquals("15", field.getText());
            assertEquals(15, field.getValue());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void typingInAFieldWithAFormatter() throws Exception {
        runOnFx(() -> {
            TextFormatter<Integer> formatter = new TextFormatter<>(new IntegerStringConverter(), 7);
            TextField field = new TextField();
            field.setTextFormatter(formatter);
            show(field);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(formatter.valueProperty(), field);

            type(field, "8");
            assertEquals(7, formatter.getValue());
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals("7", field.getText());
            type(field, "8");
            field.commitValue();
            assertEquals(8, formatter.getValue());
            changes.reset();
            assertEquals("7", field.getText());
            assertEquals(7, formatter.getValue());
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void aPriceThatIsReadAgainFromItsTextIsNotEdited() throws Exception {
        runOnFx(() -> {
            TextFormatter<Number> price = new TextFormatter<>(new CurrencyStringConverter(Locale.US), 12.0);
            TextField field = new TextField();
            field.setTextFormatter(price);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(price.valueProperty(), field);
            // Leaving the field does this, too. The converter reads a whole number as a Long.
            field.commitValue();
            assertEquals(12L, price.getValue());
            assertFalse(changes.isDirty());

            type(field, "$12.50");
            field.commitValue();
            assertTrue(changes.isDirty());
            type(field, "$12.00");
            field.commitValue();
            assertFalse(changes.isDirty());
        });
    }

    @Test
    public void theLastDigitOfALongNumberEditedDuringASaveStaysAnEdit() throws Exception {
        runOnFx(() -> {
            BigDecimal stored = new BigDecimal("123456789012345678");
            TextFormatter<Number> number = new TextFormatter<>(new NumberStringConverter(Locale.US, "0"), stored);
            TextField field = new TextField();
            field.setTextFormatter(number);
            show(field);
            RXChangeTracker changes = new RXChangeTracker();
            TrackedValue<Number> value = changes.track(number.valueProperty(), field);
            field.commitValue();
            field.setText("123456789012345678");
            field.commitValue();
            assertFalse(changes.isDirty(), "read again as a Long");

            Snapshot sent = changes.snapshot();
            field.setText("123456789012345679");
            field.commitValue();
            assertTrue(changes.isDirty());
            assertTrue(changes.accept(sent));
            value.adopt(stored);
            assertEquals("123456789012345679", field.getText());
            assertTrue(changes.isDirty());
        });
    }

    @Test
    public void aFieldWithABoundValueKeepsIt() throws Exception {
        runOnFx(() -> {
            RXIntegerField field = new RXIntegerField(28);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(field.valueProperty(), field);
            field.valueProperty().bind(new SimpleObjectProperty<>(30));
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals(30, field.getValue());
            assertEquals("30", field.getText());
        });
    }

    @Test
    public void aFieldWithoutAFormatterCountsByItsValue() throws Exception {
        runOnFx(() -> {
            ObjectProperty<Integer> value = new SimpleObjectProperty<>(7);
            TextField field = new TextField("seven");
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(value, field);
            assertFalse(changes.isDirty());
            field.setText("eight");
            assertFalse(changes.isDirty());
            field.setTextFormatter(new TextFormatter<>(change -> change));
            field.setText("nine");
            assertFalse(changes.isDirty(), "a filter only");
            value.set(8);
            assertTrue(changes.isDirty());
        });
    }

    @Test
    public void aNullValueWithATextOfItsOwn() throws Exception {
        runOnFx(() -> {
            StringConverter<Integer> converter = new StringConverter<>() {
                @Override
                public String toString(Integer number) {
                    return number == null ? "none" : number.toString();
                }

                @Override
                public Integer fromString(String text) {
                    return "none".equals(text) ? null : Integer.valueOf(text);
                }
            };
            TextFormatter<Integer> formatter = new TextFormatter<>(converter, null);
            TextField field = new TextField();
            field.setTextFormatter(formatter);
            assertEquals("none", field.getText());
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(formatter.valueProperty(), field);
            assertFalse(changes.isDirty());
            type(field, "5");
            field.commitValue();
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals("none", field.getText());
            assertFalse(changes.isDirty());
        });
    }

    // Has the focus without a window that has it.
    private static class FocusedSpinner extends Spinner<Double> {

        FocusedSpinner(double value) {
            super(0.0, 100.0, value);
            setEditable(true);
        }

        void focus(boolean focused) {
            setFocused(focused);
        }
    }

    private static class KilogramConverter extends StringConverter<Integer> {

        @Override
        public String toString(Integer value) {
            return value == null ? "" : value + " kg";
        }

        @Override
        public Integer fromString(String text) {
            return Integer.valueOf(text.replace(" kg", ""));
        }
    }

    private static void pressEnter(Spinner<?> spinner) {
        spinner.getEditor().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                false, false, false, false));
    }

    // As the user does: setText would commit at once.
    private static void type(TextField field, String text) {
        field.selectAll();
        field.replaceSelection(text);
    }

    private static void show(Node input) {
        VBox root = new VBox(input);
        new Scene(root, 300.0, 200.0);
        root.applyCss();
        root.layout();
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        Throwable thrown = error.get();
        if (thrown instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (thrown != null) {
            throw new RuntimeException(thrown);
        }
    }
}
