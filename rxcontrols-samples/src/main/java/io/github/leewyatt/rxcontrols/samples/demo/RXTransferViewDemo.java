package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXTransferView;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.function.Function;

/** Edits a CSV export template and reopens its saved column order. */
public class RXTransferViewDemo extends Application {

    private static final List<String> FIELDS =
            List.of("id", "name", "email", "phone", "dept", "city", "country", "created");
    private List<String> saved = List.of("email", "name", "dept");

    @Override
    public void start(Stage stage) {
        var columns = new RXTransferView<String, String>(Function.identity());
        columns.setSourceHeaderText("Available fields");
        columns.setTargetHeaderText("Export order");
        columns.setTargetReorderable(true);
        columns.setSearchable(false);
        columns.load(FIELDS, saved);

        Label preview = new Label();
        preview.textProperty().bind(Bindings.createStringBinding(
                () -> String.join(",", columns.getTargetKeys()), columns.targetKeysProperty()));
        preview.setStyle("-fx-font-family: monospace; -fx-font-size: 1.2em;");
        RXButton save = new RXButton("Save template");
        RXButton reopen = new RXButton("Reopen saved template");
        save.setOnAction(event -> saved = columns.getTargetKeys());
        reopen.setOnAction(event -> columns.load(FIELDS, saved));
        HBox commands = new HBox(10, reopen, save);
        commands.setAlignment(Pos.CENTER_RIGHT);

        VBox root = new VBox(16, new Label("CSV header"), preview, columns, commands);
        root.setPadding(new Insets(20));
        VBox.setVgrow(columns, Priority.ALWAYS);
        stage.setScene(new Scene(root, 800, 520));
        stage.setTitle("CSV export template");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
