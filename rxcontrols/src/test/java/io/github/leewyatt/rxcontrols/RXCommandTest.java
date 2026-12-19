package io.github.leewyatt.rxcontrols;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks what a new command holds, and that its properties name it as their bean. */
class RXCommandTest {

    @Test
    void newCommandHoldsOnlyWhatItWasGiven() {
        EventHandler<ActionEvent> handler = event -> {
        };
        RXCommand command = new RXCommand("Open settings", handler);
        assertEquals("Open settings", command.getText());
        assertSame(handler, command.getOnAction());
        assertNull(new RXCommand("Change theme").getOnAction());
        assertNull(command.getSection());
        assertNull(command.getGraphic());
        assertNull(command.getAccelerator());
        assertFalse(command.isDisable());
        assertTrue(command.getKeywords().isEmpty());
        assertTrue(command.getChildren().isEmpty());
        for (var property : List.of(command.textProperty(), command.sectionProperty(), command.graphicProperty(),
                command.acceleratorProperty(), command.disableProperty(), command.onActionProperty())) {
            assertSame(command, property.getBean(), property.getName());
        }
    }

    @Test
    void acceptsNullTextAndABoundDisable() {
        RXCommand command = new RXCommand(null);
        assertNull(command.getText());
        SimpleBooleanProperty readOnly = new SimpleBooleanProperty(true);
        command.disableProperty().bind(readOnly);
        assertTrue(command.isDisable());
        readOnly.set(false);
        assertFalse(command.isDisable());
    }

    @Test
    void commandsWithTheSameTextAreDifferent() {
        assertNotEquals(new RXCommand("Dark"), new RXCommand("Dark"));
    }
}
