package io.github.leewyatt.rxcontrols.utils;

import io.github.leewyatt.rxcontrols.RXIntegerField;
import javafx.application.Platform;
import javafx.beans.property.StringProperty;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Spinner;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXChangeTracker} on inputs that commit what is typed later: with their value
 * and their text tracked, typing counts at once and a reset brings both back.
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
            show(spinner);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(spinner.getValueFactory().valueProperty());
            changes.track(spinner.getEditor().textProperty());

            spinner.getEditor().setText("30");
            assertEquals(28, spinner.getValue());
            assertTrue(changes.isDirty(), "typed");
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
    public void typingInADatePicker() throws Exception {
        runOnFx(() -> {
            DatePicker picker = new DatePicker(LocalDate.of(2026, 1, 1));
            show(picker);
            StringProperty text = picker.getEditor().textProperty();
            String before = text.get();
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(picker.valueProperty());
            changes.track(text);

            text.set("2");
            assertTrue(changes.isDirty());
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
    public void typingInANumberField() throws Exception {
        runOnFx(() -> {
            RXIntegerField field = new RXIntegerField();
            field.setValue(28);
            show(field);
            RXChangeTracker changes = new RXChangeTracker();
            changes.track(field.valueProperty());
            changes.track(field.textProperty());

            field.selectAll();
            field.replaceSelection("30");
            assertTrue(changes.isDirty());
            changes.reset();
            assertEquals("28", field.getText());
            assertEquals(28, field.getValue());
            assertFalse(changes.isDirty());
        });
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
