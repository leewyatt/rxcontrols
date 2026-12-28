package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.bottom;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.help;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.label;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.layout;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.left;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.mark;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.messages;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.right;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.runOnFx;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.top;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the parts of {@link RXFormItem}: its content, what its label belongs to, and its
 * layout outside a form.
 */
public class RXFormItemTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        FormTestSupport.startToolkit();
    }

    @Test
    public void defaults() {
        RXFormItem item = new RXFormItem();

        assertTrue(item.getStyleClass().contains("rx-form-item"));
        assertNull(item.getLabel());
        assertNull(item.getContent());
        assertNull(item.getHelpText());
        assertFalse(item.isRequired());
        assertTrue(item.getMessages().isEmpty());
        for (Node child : item.getChildrenUnmodifiable()) {
            assertFalse(child.isManaged(), child.toString());
            assertFalse(child.isVisible(), child.toString());
        }
    }

    @Test
    public void partsAreShownOnlyWithSomethingToSay() {
        RXFormItem item = new RXFormItem("", new TextField());
        item.setRequired(true);
        item.setHelpText("");
        assertFalse(label(item).isManaged());
        assertFalse(mark(item).isManaged(), "no mark without a label");
        assertFalse(help(item).isManaged());

        item.setLabel("Name");
        item.setHelpText("Help");
        assertTrue(label(item).isManaged());
        assertTrue(mark(item).isManaged());
        assertTrue(help(item).isManaged());

        item.setRequired(false);
        item.setLabel(null);
        item.setHelpText(null);
        assertFalse(label(item).isManaged());
        assertFalse(mark(item).isManaged());
        assertFalse(help(item).isManaged());
    }

    // ==================== Content ====================

    @Test
    public void theContentIsReplaced() {
        TextField first = new TextField();
        TextField second = new TextField();
        RXFormItem item = new RXFormItem("Name", first);
        assertSame(item, first.getParent());

        item.setContent(second);
        assertNull(first.getParent());
        assertSame(item, second.getParent());
        assertSame(second, label(item).getLabelFor());

        item.setContent(null);
        assertNull(second.getParent());
        assertNull(label(item).getLabelFor());
    }

    @Test
    public void aListenerMaySetTheContentAgain() {
        TextField first = new TextField();
        TextField second = new TextField();
        TextField third = new TextField();
        RXFormItem item = new RXFormItem("Name", first);
        first.parentProperty().addListener((observable, oldParent, newParent) -> {
            if (newParent == null) {
                item.setContent(third);
            }
        });

        item.setContent(second);

        assertNull(second.getParent());
        assertSame(item, third.getParent());
        assertSame(third, label(item).getLabelFor());
    }

    @Test
    public void aContentTakenByAnotherParentIsLeftAlone() throws Exception {
        runOnFx(() -> {
            TextField field = new TextField();
            RXFormItem item = new RXFormItem("Name", field);
            layout(item, 300.0);
            Pane other = new Pane(field);
            field.resizeRelocate(7.0, 8.0, 90.0, 25.0);
            layout(item, 200.0);

            assertSame(other, field.getParent());
            assertEquals(7.0, field.getLayoutX());
            assertEquals(90.0, field.getWidth());

            TextField next = new TextField();
            item.setContent(next);
            assertSame(other, field.getParent());
            assertSame(item, next.getParent());
        });
    }

    // ==================== Label Target ====================

    @Test
    public void aLabelLetsGoOfAnInputThatWasMovedAway() throws Exception {
        runOnFx(() -> {
            TextField field = new TextField();
            RXFormItem former = new RXFormItem("Phone", field);
            RXFormItem next = new RXFormItem("Mobile", field);
            layout(new RXFormPane(former, next), 400.0);
            assertNull(label(former).getLabelFor());
            assertSame(field, label(next).getLabelFor());
            assertSame(label(next), field.queryAccessibleAttribute(AccessibleAttribute.LABELED_BY));
        });
    }

    @Test
    public void theLabelBelongsToTheFirstInput() {
        TextField field = new TextField();
        assertSame(field, label(new RXFormItem("Name", field)).getLabelFor());

        RXDatePicker from = new RXDatePicker();
        HBox period = new HBox(new Label("from"), from, new Label("to"), new RXDatePicker());
        assertSame(from, label(new RXFormItem("Period", period)).getLabelFor());

        Button button = new Button("Save");
        RXFormItem unlabeled = new RXFormItem(null, button);
        assertNull(label(unlabeled).getLabelFor(), "a label that is not shown names nothing");
        unlabeled.setLabel("Action");
        assertSame(button, label(unlabeled).getLabelFor());
    }

    @Test
    public void theLabelPassesOverInputsThatAreHidden() throws Exception {
        runOnFx(() -> {
            TextField areaCode = new TextField();
            TextField number = new TextField();
            RXFormItem item = new RXFormItem("Phone", new HBox(areaCode, number));
            TextField other = new TextField();
            RXFormPane form = new RXFormPane(new RXFormItem("Name", other), item);
            layout(form, 500.0);
            assertSame(areaCode, label(item).getLabelFor());

            areaCode.setVisible(false);
            areaCode.setManaged(false);
            form.layout();
            assertSame(number, label(item).getLabelFor());
            areaCode.setVisible(true);
            areaCode.setManaged(true);
            form.layout();
            assertSame(areaCode, label(item).getLabelFor());
        });
    }

    @Test
    public void aClickOnTheLabelFocusesTheInputThatIsShownNow() throws Exception {
        runOnFx(() -> {
            TextField text = new TextField();
            TextField secret = new TextField();
            secret.setVisible(false);
            RXFormItem item = new RXFormItem("Key", new StackPane(secret, text));
            RXFormPane form = new RXFormPane(item);
            layout(form, 400.0);
            click(label(item), MouseButton.PRIMARY);
            assertSame(text, form.getScene().getFocusOwner());

            secret.setVisible(true);
            text.setVisible(false);
            click(label(item), MouseButton.PRIMARY);
            assertSame(secret, form.getScene().getFocusOwner(), "no layout has run since");
        });
    }

    @Test
    public void anInputAddedToTheContentLaterGetsTheLabel() throws Exception {
        runOnFx(() -> {
            HBox box = new HBox();
            RXFormItem item = new RXFormItem("Phones", box);
            layout(item, 300.0);
            assertNull(label(item).getLabelFor());

            TextField phone = new TextField();
            box.getChildren().add(phone);
            layout(item, 300.0);
            assertSame(phone, label(item).getLabelFor());
        });
    }

    @Test
    public void aClickOnTheLabelFocusesTheInput() throws Exception {
        runOnFx(() -> {
            TextField first = new TextField();
            TextField second = new TextField();
            RXFormItem item = new RXFormItem("Name", second);
            Scene scene = new Scene(new HBox(first, item));
            first.requestFocus();
            assertSame(first, scene.getFocusOwner());

            click(label(item), MouseButton.SECONDARY);
            assertSame(first, scene.getFocusOwner());
            click(label(item), MouseButton.PRIMARY);
            assertSame(second, scene.getFocusOwner());
        });
    }

    // ==================== Alone ====================

    @Test
    public void outsideAFormTheLabelIsAboveTheContent() throws Exception {
        runOnFx(() -> {
            TextField field = new TextField();
            RXFormItem item = new RXFormItem("Name", field);
            item.setRequired(true);
            item.setHelpText("Help");
            item.getMessages().add(RXValidationMessage.error("Required"));
            layout(item, 300.0);

            assertEquals(0.0, left(label(item)));
            assertTrue(left(mark(item)) >= right(label(item)));
            assertEquals(bottom(label(item)), top(field), 1.0);
            assertEquals(bottom(field), top(help(item)), 1.0);
            assertEquals(bottom(help(item)), top(messages(item)), 1.0);
            assertEquals(bottom(messages(item)), item.getHeight(), 1.0);
            assertEquals(300.0, field.getWidth());
        });
    }

    @Test
    public void anItemThatLeavesItsFormForgetsItsPlace() throws Exception {
        runOnFx(() -> {
            TextField field = new TextField();
            RXFormItem item = new RXFormItem("Name", field);
            RXFormPane form = new RXFormPane(item);
            layout(form, 500.0);
            assertTrue(left(field) > 0.0);

            form.getChildren().clear();
            layout(item, 500.0);
            assertEquals(0.0, left(field));
        });
    }

    @Test
    public void messagesOfTheApplication() throws Exception {
        runOnFx(() -> {
            RXFormItem item = new RXFormItem("Name", new TextField());
            item.getMessages().setAll(List.of(RXValidationMessage.warning("Unusual"),
                    RXValidationMessage.error("Taken")));
            layout(item, 300.0);

            assertTrue(messages(item).isManaged());
            List<String> texts = messages(item).lookupAll(".message").stream()
                    .map(node -> ((Label) node).getText()).toList();
            assertEquals(List.of("Unusual", "Taken"), texts);

            item.getMessages().clear();
            assertFalse(messages(item).isManaged());
        });
    }

    private static void click(Node target, MouseButton button) {
        MouseEvent event = new MouseEvent(MouseEvent.MOUSE_CLICKED, 1.0, 1.0, 1.0, 1.0, button, 1,
                false, false, false, false, false, false, false, true, false, true,
                new PickResult(target, 1.0, 1.0));
        target.fireEvent(event);
    }
}
