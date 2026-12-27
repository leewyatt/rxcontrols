package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import javafx.application.Application;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * FXML demo for {@code RXFormPane}: a query bar in a split pane. Drag the divider: the fields go
 * from two columns to one, and the labels move above the inputs. Switch the language or take out
 * the field with the longest label, and the labels line up anew.
 */
public class RXFormPaneFXMLDemo extends Application {

    /** The controller of {@code rx-form-pane-fxml-demo.fxml}. */
    public static final class Controller {

        private static final Map<String, List<String>> LABELS = Map.of(
                "English", List.of("Keyword", "Status", "Created between", "Responsible department"),
                "Deutsch", List.of("Suchbegriff", "Status", "Erstellt zwischen", "Verantwortliche Abteilung"),
                "\u4E2D\u6587", List.of("\u5173\u952E\u5B57", "\u72B6\u6001", "\u521B\u5EFA\u65E5\u671F",
                        "\u8D1F\u8D23\u90E8\u95E8"));

        @FXML
        private RXFormItem keyword;
        @FXML
        private RXFormItem status;
        @FXML
        private RXFormItem created;
        @FXML
        private RXFormItem department;
        @FXML
        private ChoiceBox<String> language;
        @FXML
        private CheckBox departmentShown;

        @FXML
        private void initialize() {
            language.getItems().setAll("English", "Deutsch", "\u4E2D\u6587");
            language.setValue("English");
            language.valueProperty().addListener((observable, oldValue, newValue) -> {
                List<String> labels = LABELS.get(newValue);
                keyword.setLabel(labels.get(0));
                status.setLabel(labels.get(1));
                created.setLabel(labels.get(2));
                department.setLabel(labels.get(3));
            });
            // An item that is not managed takes no space, and its label no longer counts.
            department.visibleProperty().bind(departmentShown.selectedProperty());
            department.managedProperty().bind(departmentShown.selectedProperty());
        }
    }

    @Override
    public void start(Stage stage) throws IOException {
        Parent root = FXMLLoader.load(getClass().getResource("rx-form-pane-fxml-demo.fxml"));
        stage.setScene(new Scene(root, 1000.0, 420.0));
        stage.setTitle("RXFormPane FXML Demo");
        stage.show();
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
