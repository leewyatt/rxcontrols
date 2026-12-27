package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link RXValidationFeedback} writing into an {@link RXFormItem}: the messages of the
 * inputs of one item together and in order, a message of two inputs once, the messages of
 * the application after them, the pending text, no icon and no hint card for an input
 * whose messages are in an item, and nothing left behind after a dispose.
 */
class RXValidationFormItemTest {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final String REQUIRED = "Choose a date";
    private static final String ORDER = "The end is before the start";
    private static final String LATE = "That is far away";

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

    @Test
    void theInputsOfAnItemShareThePlaceForTheirMessages() throws Exception {
        fx(() -> {
            ObjectProperty<LocalDate> start = new SimpleObjectProperty<>();
            ObjectProperty<LocalDate> end = new SimpleObjectProperty<>();
            DatePicker from = new DatePicker();
            DatePicker to = new DatePicker();
            RXFormItem item = new RXFormItem("Period", new HBox(from, to));
            item.getMessages().add(RXValidationMessage.warning("From the application"));
            RXValidator validator = new RXValidator();
            RXCheck startCheck = validator.check(start).errorIf(value -> value == null, REQUIRED + " to start");
            RXCheck endCheck = validator.check(end).errorIf(value -> value == null, REQUIRED + " to end");
            RXCheck order = validator.check(start, end).errorIf(() -> start.get() != null && end.get() != null
                    && end.get().isBefore(start.get()), ORDER);
            RXCheck late = validator.check(start).rule(value -> value != null && value.getYear() > 3000
                    ? RXValidationMessage.warning(LATE) : null);
            RXValidationFeedback feedback = new RXValidationFeedback()
                    .show(startCheck, from, item)
                    .show(endCheck, to, item)
                    .show(order, from, item)
                    .show(order, to, item)
                    // The same item again keeps the place of the start before the end.
                    .show(late, from, item);
            assertEquals(List.of("From the application"), texts(item), "nothing is revealed yet");

            validator.validate();
            assertEquals(List.of(REQUIRED + " to start", REQUIRED + " to end", "From the application"), texts(item));

            start.set(LocalDate.of(3001, 1, 2));
            end.set(LocalDate.of(3001, 1, 1));
            assertEquals(List.of(ORDER, LATE, "From the application"), texts(item));
            assertTrue(from.getPseudoClassStates().contains(INVALID));
            assertTrue(to.getPseudoClassStates().contains(INVALID));

            end.set(LocalDate.of(3001, 1, 3));
            assertEquals(List.of(LATE, "From the application"), texts(item));

            start.set(null);
            feedback.dispose();
            assertEquals(List.of("From the application"), texts(item));
            assertFalse(from.getPseudoClassStates().contains(INVALID));
        });
    }

    @Test
    void aCheckThatWaitsShowsThePendingText() throws Exception {
        fx(() -> {
            FakeUsernameService service = new FakeUsernameService();
            SignUpForm form = new SignUpForm();
            RXValidator validator = new RXValidator();
            form.install(validator, service);
            form.username.set("Bob");
            TextField field = new TextField();
            RXFormItem item = new RXFormItem("User name", field);
            RXValidationFeedback feedback = new RXValidationFeedback()
                    .pendingText("Checking")
                    .show(form.usernameCheck, field, item);
            validator.validate();
            assertEquals(List.of("Checking"), texts(item));
            assertTrue(messages(item).lookup(".message-line").getPseudoClassStates()
                    .contains(PseudoClass.getPseudoClass("pending")));

            feedback.pendingText(null);
            assertEquals(List.of(), texts(item));
            feedback.dispose();
        });
    }

    @Test
    void anInputWithAnItemHasNoIcon() throws Exception {
        fx(() -> {
            StringProperty name = new SimpleStringProperty("");
            TextField inItem = new TextField();
            TextField plain = new TextField();
            RXFormItem item = new RXFormItem("Name", inItem);
            RXOverlayPane root = new RXOverlayPane(new RXFormPane(item, new RXFormItem("Other", plain)));
            new Scene(root, 400.0, 300.0);
            RXValidator validator = new RXValidator();
            RXCheck check = validator.check(name).errorIf(String::isEmpty, "Required");
            RXValidationFeedback feedback = new RXValidationFeedback().show(check, inItem, item);
            validator.validate();
            assertNull(root.lookup(".validation-icon"));

            feedback.show(check, plain);
            root.applyCss();
            root.layout();
            assertEquals(1, root.lookupAll(".validation-icon").size());
            feedback.dispose();
        });
    }

    @Test
    void thePlaceForTheMessagesCanChange() throws Exception {
        fx(() -> {
            StringProperty name = new SimpleStringProperty("");
            TextField field = new TextField();
            Label label = new Label("Help");
            RXFormItem first = new RXFormItem("Name", field);
            RXFormItem second = new RXFormItem("Name", null);
            RXValidator validator = new RXValidator();
            RXCheck check = validator.check(name).errorIf(String::isEmpty, "Required");
            RXValidationFeedback feedback = new RXValidationFeedback().show(check, field, label);
            validator.validate();
            assertEquals("Required", label.getText());

            feedback.show(check, field, first);
            assertEquals("Help", label.getText());
            assertEquals(List.of("Required"), texts(first));

            feedback.show(check, field, second);
            assertEquals(List.of(), texts(first));
            assertEquals(List.of("Required"), texts(second));

            feedback.show(check, field, label);
            assertEquals(List.of(), texts(second));
            assertEquals("Required", label.getText());
            feedback.dispose();
            assertEquals("Help", label.getText());
        });
    }

    private static Node messages(RXFormItem item) {
        for (Node child : item.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("validation-messages")) {
                return child;
            }
        }
        throw new AssertionError("no messages");
    }

    private static List<String> texts(RXFormItem item) {
        Node messages = messages(item);
        List<String> texts = messages.lookupAll(".message").stream().map(node -> ((Label) node).getText()).toList();
        assertEquals(!texts.isEmpty(), messages.isManaged());
        return texts;
    }

    private static void fx(Runnable action) throws Exception {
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
        if (!done.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("The FX task did not finish");
        }
        if (failure.get() instanceof AssertionError error) {
            throw error;
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
