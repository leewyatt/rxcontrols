package io.github.leewyatt.rxcontrols;

import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXMLLoader;
import javafx.scene.input.KeyCombination;
import javafx.scene.shape.Circle;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks what a new command holds, that its properties name it as their bean, and that FXML can create it. */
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
        for (Property<?> property : List.of(command.textProperty(), command.sectionProperty(),
                command.graphicProperty(), command.acceleratorProperty(),
                command.disableProperty(), command.onActionProperty())) {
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
    void commandsCanBeWrittenInFxml() throws IOException {
        String fxml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <?import io.github.leewyatt.rxcontrols.RXCommand?>
                <?import java.lang.String?>
                <?import javafx.scene.shape.Circle?>
                <RXCommand xmlns:fx="http://javafx.com/fxml" text="File" section="Application">
                    <keywords>
                        <String fx:value="document"/>
                        <String fx:value="folder"/>
                    </keywords>
                    <graphic>
                        <Circle radius="4"/>
                    </graphic>
                    <children>
                        <RXCommand text="Open" accelerator="Shortcut+O" onAction="#open"/>
                        <RXCommand text="Save" disable="true"/>
                    </children>
                </RXCommand>
                """;
        Controller controller = new Controller();
        FXMLLoader loader = new FXMLLoader();
        loader.setController(controller);
        RXCommand file = loader.load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));

        assertEquals("File", file.getText());
        assertEquals("Application", file.getSection());
        assertEquals(List.of("document", "folder"), file.getKeywords());
        assertInstanceOf(Circle.class, file.getGraphic());
        assertNull(file.getOnAction());
        assertEquals(List.of("Open", "Save"), file.getChildren().stream().map(RXCommand::getText).toList());

        RXCommand open = file.getChildren().get(0);
        assertEquals(KeyCombination.valueOf("Shortcut+O"), open.getAccelerator());
        assertFalse(open.isDisable());
        assertTrue(file.getChildren().get(1).isDisable());
        ActionEvent event = new ActionEvent();
        open.getOnAction().handle(event);
        assertSame(event, controller.opened);
    }

    @Test
    void commandsWithTheSameTextAreDifferent() {
        assertNotEquals(new RXCommand("Dark"), new RXCommand("Dark"));
    }

    /** The controller of the FXML above. FXML calls only public methods of public classes. */
    public static final class Controller {

        private ActionEvent opened;

        public void open(ActionEvent event) {
            opened = event;
        }
    }
}
