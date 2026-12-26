package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Minimal {@link RXCommandPalette} demo: a text editor whose Edit menu and command palette
 * share one action. "Convert to uppercase" works on the selected text, so both disable it
 * while nothing is selected or the text is read-only. The palette opens with the button or
 * Shortcut+Shift+P, keeps the selection, and gives the focus back before the command runs.
 * Every property of the palette is in
 * {@link io.github.leewyatt.rxcontrols.samples.showcase.RXCommandPaletteShowcase}.
 */
public class RXCommandPaletteDemo extends Application {

    @Override
    public void start(Stage primaryStage) {
        TextArea editor = new TextArea("""
                Select a word, open the command palette and run "Convert to uppercase".
                With nothing selected, the command is listed but cannot be run.""");
        editor.setWrapText(true);
        CheckBox readOnly = new CheckBox("Read-only");
        editor.editableProperty().bind(readOnly.selectedProperty().not());

        // One action and one condition, for the menu and for the palette.
        EventHandler<ActionEvent> toUppercase =
                event -> editor.replaceSelection(editor.getSelectedText().toUpperCase());
        BooleanBinding nothingToConvert = Bindings.createBooleanBinding(
                () -> !editor.isEditable() || editor.getSelection().getLength() == 0,
                editor.editableProperty(), editor.selectionProperty());

        MenuItem uppercaseItem = new MenuItem("Convert to uppercase");
        uppercaseItem.setOnAction(toUppercase);
        uppercaseItem.disableProperty().bind(nothingToConvert);

        RXCommand uppercase = new RXCommand("Convert to uppercase", toUppercase);
        uppercase.getKeywords().addAll("capitals", "caps");
        uppercase.disableProperty().bind(nothingToConvert);

        RXCommand textSize = new RXCommand("Text size");
        textSize.getKeywords().add("font");
        textSize.getChildren().addAll(
                new RXCommand("Normal", event -> editor.setStyle(null)),
                new RXCommand("Large", event -> editor.setStyle("-fx-font-size: 1.5em;")));

        RXCommandPalette palette = new RXCommandPalette();
        palette.getCommands().addAll(
                uppercase,
                new RXCommand("Select all", event -> editor.selectAll()),
                new RXCommand("Toggle read-only", event -> readOnly.setSelected(!readOnly.isSelected())),
                textSize);

        KeyCombination keys = KeyCombination.valueOf("Shortcut+Shift+P");
        Button open = new Button("Commands  " + keys.getDisplayText());
        open.setOnAction(event -> palette.show(editor));

        HBox tools = new HBox(16.0, open, readOnly);
        tools.setAlignment(Pos.CENTER_LEFT);
        tools.setPadding(new Insets(12.0));
        BorderPane page = new BorderPane(editor);
        page.setTop(new VBox(new MenuBar(new Menu("Edit", null, uppercaseItem)), tools));

        Scene scene = new Scene(new RXOverlayPane(page), 760.0, 520.0);
        scene.getAccelerators().put(keys, () -> palette.show(editor));
        primaryStage.setScene(scene);
        primaryStage.setTitle("RXCommandPalette Demo");
        primaryStage.show();
        editor.requestFocus();
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
