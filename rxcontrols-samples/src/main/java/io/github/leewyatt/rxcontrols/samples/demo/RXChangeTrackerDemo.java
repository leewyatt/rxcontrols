package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.utils.RXChangeTracker;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker.TrackedValue;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

/**
 * Compact demo for {@link RXChangeTracker} on a page that exists already: settings in a
 * {@code GridPane}, with JavaFX controls only. Apply and Reset wait for an edit, the title shows
 * whether there is one, and closing the window asks before it throws an edit away.
 */
public class RXChangeTrackerDemo extends Application {

    private final RXChangeTracker changes = new RXChangeTracker();

    @Override
    public void start(Stage stage) {
        TextField project = new TextField("Harbor bridge");
        ComboBox<String> unit = new ComboBox<>(FXCollections.observableArrayList("Meters", "Feet"));
        unit.setValue("Meters");
        Spinner<Integer> interval = new Spinner<>(1, 60, 10);
        interval.setEditable(true);
        interval.getEditor().setTextFormatter(new TextFormatter<>(
                change -> change.getControlNewText().matches("\\d{0,2}") ? change : null));
        CheckBox backup = new CheckBox("Keep a backup copy");

        changes.track(project.textProperty());
        changes.track(unit);
        // The spinner itself, not its value property: a number that is still being typed counts too.
        TrackedValue<Integer> trackedInterval = changes.track(interval);
        changes.track(backup.selectedProperty());

        Button apply = new Button("Apply");
        apply.setDefaultButton(true);
        apply.disableProperty().bind(changes.dirtyProperty().not());
        apply.setOnAction(event -> {
            // Enter leaves the focus where it is: moving it takes a typed number over.
            apply.requestFocus();
            if (interval.getValue() == null) {
                // The field was emptied.
                trackedInterval.reset();
            }
            changes.accept();
        });
        Button reset = new Button("Reset");
        reset.disableProperty().bind(changes.dirtyProperty().not());
        reset.setOnAction(event -> changes.reset());

        GridPane grid = new GridPane();
        grid.setHgap(12.0);
        grid.setVgap(12.0);
        grid.setPadding(new Insets(24.0));
        grid.addRow(0, new Label("Project"), project);
        grid.addRow(1, new Label("Unit"), unit);
        grid.addRow(2, new Label("Save every (minutes)"), interval);
        grid.add(backup, 1, 3);
        grid.add(new HBox(8.0, apply, reset), 1, 4);

        stage.setOnCloseRequest(event -> {
            if (changes.isDirty()) {
                Alert question = new Alert(AlertType.CONFIRMATION, "Close without applying the changes?",
                        ButtonType.CANCEL, ButtonType.OK);
                question.initOwner(stage);
                if (question.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                    event.consume();
                }
            }
        });
        stage.titleProperty().bind(Bindings.when(changes.dirtyProperty())
                .then("RXChangeTracker Demo (edited)").otherwise("RXChangeTracker Demo"));
        stage.setScene(new Scene(grid, 420.0, 260.0));
        stage.show();
    }

    @Override
    public void stop() {
        changes.dispose();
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
